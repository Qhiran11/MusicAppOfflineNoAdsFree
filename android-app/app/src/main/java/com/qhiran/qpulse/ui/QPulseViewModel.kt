// ============================================================================
// QPulse Music — Unidirectional StateFlow ViewModel
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.qhiran.qpulse.QPulseApplication
import com.qhiran.qpulse.core.SignatureVerifier
import com.qhiran.qpulse.model.AlbumSummary
import com.qhiran.qpulse.model.ArtistSummary
import com.qhiran.qpulse.model.CollectionFilter
import com.qhiran.qpulse.model.EngineInfo
import com.qhiran.qpulse.model.EqualizerPreset
import com.qhiran.qpulse.model.FolderSummary
import com.qhiran.qpulse.model.LibraryStats
import com.qhiran.qpulse.model.Playlist
import com.qhiran.qpulse.model.QueueState
import com.qhiran.qpulse.model.ScanStats
import com.qhiran.qpulse.model.SearchResults
import com.qhiran.qpulse.model.SignatureStatus
import com.qhiran.qpulse.model.SortOption
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.model.WaveformData
import com.qhiran.qpulse.playback.PlaybackController
import com.qhiran.qpulse.playback.PlaybackSnapshot
import com.qhiran.qpulse.ui.theme.QPulseCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class QPulseUiState(
    val isEngineReady: Boolean = false,
    val hasStoragePermission: Boolean = false,
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val lastScanStats: ScanStats? = null,
    val engineInfo: EngineInfo = EngineInfo(),
    val libraryStats: LibraryStats = LibraryStats(),
    val signatureStatus: SignatureStatus? = null,

    // Library collections
    val sortOption: SortOption = SortOption.TITLE,
    val allTracks: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val mostPlayed: List<Track> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val folders: List<FolderSummary> = emptyList(),
    val playlists: List<Playlist> = emptyList(),

    // Active collection detail screen
    val activeCollection: CollectionFilter? = null,
    val activeCollectionTracks: List<Track> = emptyList(),

    // Search
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: SearchResults = SearchResults(),

    // Playback & Rust Queue
    val queueState: QueueState = QueueState(),
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val currentWaveform: WaveformData = WaveformData(),

    // Visual & Preferences
    val dynamicColorEnabled: Boolean = true,
    val amoledPureBlack: Boolean = false,
    val dynamicAccentColor: Color = QPulseCyan,
    val dynamicBackdropColor: Color = Color(0xFF151E33)
)

class QPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as QPulseApplication).rustRepository

    private val _uiState = MutableStateFlow(
        QPulseUiState(signatureStatus = SignatureVerifier.inspect(application))
    )
    val uiState: StateFlow<QPulseUiState> = _uiState.asStateFlow()

    private val playbackController = PlaybackController(
        context = application,
        scope = viewModelScope,
        onActiveIndexChanged = { newIndex -> handleAutoTransition(newIndex) },
        onPositionCheckpoint = { posMs -> persistPositionQuietly(posMs) }
    )

    private var searchJob: Job? = null
    private var waveformJob: Job? = null
    private var paletteJob: Job? = null
    private var lastAnalyzedPath: String? = null
    private var pendingAutoScan = false

    init {
        viewModelScope.launch {
            playbackController.state.collect { snapshot ->
                _uiState.update { it.copy(playback = snapshot) }
            }
        }
        bootstrapEngine()
    }

    private fun bootstrapEngine() {
        viewModelScope.launch {
            runCatching {
                val info = repo.initialize()
                playbackController.connect()
                val dynamicColorPref = repo.getPreference("dynamic_color")?.let { it == "1" } ?: true
                val amoledPref = repo.getPreference("amoled_black")?.let { it == "1" } ?: false
                val eqPrefId = repo.getPreference("eq_preset") ?: EqualizerPreset.FLAT.id
                val eqPreset = EqualizerPreset.entries.find { it.id == eqPrefId } ?: EqualizerPreset.FLAT
                playbackController.setEqualizerPreset(eqPreset)

                _uiState.update {
                    it.copy(
                        isEngineReady = true,
                        engineInfo = info,
                        dynamicColorEnabled = dynamicColorPref,
                        amoledPureBlack = amoledPref
                    )
                }
                refreshLibrary()
                restoreSavedQueue()

                if (pendingAutoScan && _uiState.value.hasStoragePermission) {
                    pendingAutoScan = false
                    scanLocalMusic(silent = _uiState.value.allTracks.isNotEmpty())
                }
            }.onFailure { err ->
                showMessage("Inisialisasi Rust Core gagal: ${err.message}")
            }
        }
    }

    fun onStoragePermissionChanged(granted: Boolean, triggerAutoScan: Boolean) {
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted && triggerAutoScan) {
            if (_uiState.value.isEngineReady) {
                scanLocalMusic(silent = _uiState.value.allTracks.isNotEmpty())
            } else {
                pendingAutoScan = true
            }
        }
    }

    fun scanLocalMusic(silent: Boolean = false) {
        if (_uiState.value.isScanning || !_uiState.value.isEngineReady) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            runCatching {
                val stats = repo.scanLocalStorage()
                _uiState.update { it.copy(lastScanStats = stats) }
                refreshLibrary()
                if (!silent) {
                    showMessage(
                        "Pindai Rust selesai: ${stats.scannedFiles} lagu (${stats.addedCount} baru) dalam ${stats.durationMs} ms"
                    )
                }
            }.onFailure { err ->
                showMessage("Gagal memindai penyimpanan: ${err.message}")
            }
            _uiState.update { it.copy(isScanning = false) }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            runCatching {
                val sort = _uiState.value.sortOption
                val tracks = repo.getAllTracks(sort)
                val favs = repo.getFavorites()
                val recentPlayed = repo.getRecentlyPlayed(16)
                val mostPlayed = repo.getMostPlayed(16)
                val recentAdded = repo.getRecentlyAdded(16)
                val albums = repo.getAlbums()
                val artists = repo.getArtists()
                val folders = repo.getFolders()
                val playlists = repo.getPlaylists()
                val stats = repo.getLibraryStats()

                _uiState.update {
                    it.copy(
                        allTracks = tracks,
                        favorites = favs,
                        recentlyPlayed = recentPlayed,
                        mostPlayed = mostPlayed,
                        recentlyAdded = recentAdded,
                        albums = albums,
                        artists = artists,
                        folders = folders,
                        playlists = playlists,
                        libraryStats = stats
                    )
                }

                // Refresh active detail collection if open
                _uiState.value.activeCollection?.let { openCollection(it) }
            }
        }
    }

    private suspend fun restoreSavedQueue() {
        runCatching {
            val saved = repo.getQueueState()
            _uiState.update { it.copy(queueState = saved) }
            if (saved.items.isNotEmpty()) {
                playbackController.loadQueue(
                    queueState = saved,
                    playImmediately = false,
                    seekMs = saved.savedPositionMs
                )
                saved.currentTrack?.let { onActiveTrackVisuals(it) }
            }
        }
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
        refreshLibrary()
    }

    // ---- Playback & Queue Actions ----

    fun playTracks(tracks: List<Track>, startIndex: Int, sourceLabel: String) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val ids = tracks.map { it.id }
                val updated = repo.setQueue(ids, startIndex.coerceIn(0, tracks.lastIndex), sourceLabel)
                _uiState.update { it.copy(queueState = updated) }
                playbackController.loadQueue(updated, playImmediately = true, seekMs = 0L)
                updated.currentTrack?.let { track ->
                    repo.recordPlay(track.id)
                    onActiveTrackVisuals(track)
                    refreshHistoryAndStats()
                }
            }.onFailure { err ->
                showMessage("Gagal memutar lagu: ${err.message}")
            }
        }
    }

    fun shuffleAllTracks() {
        val tracks = _uiState.value.allTracks
        if (tracks.isEmpty()) {
            showMessage("Belum ada lagu di pustaka. Pindai penyimpanan terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            runCatching {
                if (!_uiState.value.queueState.shuffleEnabled) {
                    repo.toggleShuffle()
                }
                val startIdx = tracks.indices.random()
                val updated = repo.setQueue(tracks.map { it.id }, startIdx, "Putar Acak Semua")
                _uiState.update { it.copy(queueState = updated) }
                playbackController.loadQueue(updated, playImmediately = true, seekMs = 0L)
                updated.currentTrack?.let { track ->
                    repo.recordPlay(track.id)
                    onActiveTrackVisuals(track)
                    refreshHistoryAndStats()
                }
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.queueState.items.isEmpty() && state.allTracks.isNotEmpty()) {
            playTracks(state.allTracks, 0, "Semua Lagu")
            return
        }
        playbackController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun nextTrack() {
        viewModelScope.launch {
            runCatching {
                val updated = repo.nextTrack(manualSkip = true)
                _uiState.update { it.copy(queueState = updated) }
                if (updated.currentIndex >= 0) {
                    playbackController.jumpToIndex(updated.currentIndex)
                    updated.currentTrack?.let { track ->
                        repo.recordPlay(track.id)
                        onActiveTrackVisuals(track)
                        refreshHistoryAndStats()
                    }
                }
            }
        }
    }

    fun previousTrack() {
        // Real music player UX: if > 3 seconds into song, restart current song first
        if (playbackController.currentPositionMs() > 3000L) {
            playbackController.seekTo(0L)
            return
        }
        viewModelScope.launch {
            runCatching {
                val updated = repo.prevTrack()
                _uiState.update { it.copy(queueState = updated) }
                if (updated.currentIndex >= 0) {
                    playbackController.jumpToIndex(updated.currentIndex)
                    updated.currentTrack?.let { track ->
                        repo.recordPlay(track.id)
                        onActiveTrackVisuals(track)
                        refreshHistoryAndStats()
                    }
                }
            }
        }
    }

    fun jumpQueueIndex(index: Int) {
        viewModelScope.launch {
            runCatching {
                val updated = repo.jumpQueueIndex(index)
                _uiState.update { it.copy(queueState = updated) }
                playbackController.jumpToIndex(updated.currentIndex)
                updated.currentTrack?.let { track ->
                    repo.recordPlay(track.id)
                    onActiveTrackVisuals(track)
                    refreshHistoryAndStats()
                }
            }
        }
    }

    fun playNextInQueue(track: Track) {
        viewModelScope.launch {
            runCatching {
                val wasEmpty = _uiState.value.queueState.items.isEmpty()
                val updated = repo.playNext(track.id)
                _uiState.update { it.copy(queueState = updated) }
                if (wasEmpty) {
                    playbackController.loadQueue(updated, playImmediately = true)
                    onActiveTrackVisuals(track)
                } else {
                    playbackController.syncQueuePreservingPlayback(updated)
                }
                showMessage("\"${track.title}\" akan diputar berikutnya")
            }
        }
    }

    fun addToQueue(track: Track) {
        viewModelScope.launch {
            runCatching {
                val wasEmpty = _uiState.value.queueState.items.isEmpty()
                val updated = repo.addToQueue(track.id)
                _uiState.update { it.copy(queueState = updated) }
                if (wasEmpty) {
                    playbackController.loadQueue(updated, playImmediately = true)
                    onActiveTrackVisuals(track)
                } else {
                    playbackController.syncQueuePreservingPlayback(updated)
                }
                showMessage("\"${track.title}\" ditambahkan ke antrian")
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            runCatching {
                val updated = repo.moveQueueItem(fromIndex, toIndex)
                _uiState.update { it.copy(queueState = updated) }
                playbackController.syncQueuePreservingPlayback(updated)
            }
        }
    }

    fun removeFromQueue(index: Int) {
        viewModelScope.launch {
            runCatching {
                val updated = repo.removeFromQueue(index)
                _uiState.update { it.copy(queueState = updated) }
                playbackController.syncQueuePreservingPlayback(updated)
            }
        }
    }

    fun clearQueue() {
        viewModelScope.launch {
            runCatching {
                val updated = repo.clearQueue()
                _uiState.update { it.copy(queueState = updated, currentWaveform = WaveformData()) }
                playbackController.loadQueue(updated, playImmediately = false)
                showMessage("Antrian dikosongkan")
            }
        }
    }

    fun toggleShuffle() {
        viewModelScope.launch {
            runCatching {
                val updated = repo.toggleShuffle()
                _uiState.update { it.copy(queueState = updated) }
                playbackController.syncQueuePreservingPlayback(updated)
                showMessage(if (updated.shuffleEnabled) "Mode Acak aktif" else "Mode Acak nonaktif")
            }
        }
    }

    fun cycleRepeatMode() {
        viewModelScope.launch {
            runCatching {
                val updated = repo.cycleRepeatMode()
                _uiState.update { it.copy(queueState = updated) }
                playbackController.setRepeatMode(updated.repeatMode)
            }
        }
    }

    private fun handleAutoTransition(newIndex: Int) {
        viewModelScope.launch {
            runCatching {
                val updated = repo.jumpQueueIndex(newIndex)
                _uiState.update { it.copy(queueState = updated) }
                updated.currentTrack?.let { track ->
                    repo.recordPlay(track.id)
                    onActiveTrackVisuals(track)
                    refreshHistoryAndStats()
                }
            }
        }
    }

    private fun persistPositionQuietly(posMs: Long) {
        viewModelScope.launch {
            runCatching { repo.savePosition(posMs) }
        }
    }

    // ---- Favorites & Playlists ----

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            runCatching {
                val nowFav = repo.toggleFavorite(trackId)
                refreshLibrary()
                val updatedQueue = repo.getQueueState()
                _uiState.update { it.copy(queueState = updatedQueue) }
                showMessage(if (nowFav) "Ditambahkan ke Favorit" else "Dihapus dari Favorit")
            }
        }
    }

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch {
            runCatching {
                repo.createPlaylist(name, description)
                refreshLibrary()
                showMessage("Playlist \"$name\" berhasil dibuat")
            }.onFailure { err ->
                showMessage("Gagal membuat playlist: ${err.message}")
            }
        }
    }

    fun saveQueueAsPlaylist(name: String) {
        val queueItems = _uiState.value.queueState.items
        if (queueItems.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val pl = repo.createPlaylist(name, "Disimpan dari antrian pemutaran")
                for (track in queueItems) {
                    repo.addTrackToPlaylist(pl.id, track.id)
                }
                refreshLibrary()
                showMessage("Antrian disimpan ke playlist \"${pl.name}\"")
            }.onFailure { err ->
                showMessage("Gagal menyimpan antrian: ${err.message}")
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            runCatching {
                repo.renamePlaylist(playlistId, newName)
                refreshLibrary()
                showMessage("Nama playlist diperbarui")
            }.onFailure { err ->
                showMessage("Gagal mengganti nama: ${err.message}")
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            runCatching {
                repo.deletePlaylist(playlistId)
                if ((_uiState.value.activeCollection as? CollectionFilter.UserPlaylist)?.playlist?.id == playlistId) {
                    closeCollection()
                }
                refreshLibrary()
                showMessage("Playlist dihapus")
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long, playlistName: String) {
        viewModelScope.launch {
            runCatching {
                repo.addTrackToPlaylist(playlistId, trackId)
                refreshLibrary()
                showMessage("Lagu ditambahkan ke \"$playlistName\"")
            }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            runCatching {
                repo.removeTrackFromPlaylist(playlistId, trackId)
                refreshLibrary()
                showMessage("Lagu dihapus dari playlist")
            }
        }
    }

    // ---- Collections & Search ----

    fun openCollection(filter: CollectionFilter) {
        viewModelScope.launch {
            runCatching {
                val tracks = when (filter) {
                    is CollectionFilter.Album -> repo.getTracksByAlbum(filter.summary.album)
                    is CollectionFilter.Artist -> repo.getTracksByArtist(filter.summary.artist)
                    is CollectionFilter.Folder -> repo.getTracksByFolder(filter.summary.folderPath)
                    is CollectionFilter.UserPlaylist -> repo.getPlaylistTracks(filter.playlist.id)
                    CollectionFilter.Favorites -> repo.getFavorites()
                    CollectionFilter.RecentlyPlayed -> repo.getRecentlyPlayed(50)
                    CollectionFilter.MostPlayed -> repo.getMostPlayed(50)
                }
                _uiState.update {
                    it.copy(
                        activeCollection = filter,
                        activeCollectionTracks = tracks
                    )
                }
            }
        }
    }

    fun closeCollection() {
        _uiState.update {
            it.copy(activeCollection = null, activeCollectionTracks = emptyList())
        }
    }

    fun setSearchOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isSearchOpen = open,
                searchQuery = if (!open) "" else it.searchQuery,
                searchResults = if (!open) SearchResults() else it.searchResults
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = SearchResults()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(80L) // Ultra-responsive debounce for sub-millisecond Rust FTS5
            runCatching {
                val res = repo.search(query, 60)
                _uiState.update { it.copy(searchResults = res) }
            }
        }
    }

    // ---- Audio Effects, Preferences & Dynamic Artwork Palette ----

    fun setEqualizerPreset(preset: EqualizerPreset) {
        playbackController.setEqualizerPreset(preset)
        viewModelScope.launch {
            runCatching { repo.setPreference("eq_preset", preset.id) }
        }
        showMessage("Equalizer: ${preset.label}")
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeed(speed)
    }

    fun setSleepTimer(minutes: Int) {
        playbackController.setSleepTimer(minutes)
        if (minutes > 0) {
            showMessage("Sleep Timer aktif: $minutes menit")
        } else {
            showMessage("Sleep Timer dimatikan")
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                dynamicColorEnabled = enabled,
                dynamicAccentColor = if (!enabled) QPulseCyan else it.dynamicAccentColor,
                dynamicBackdropColor = if (!enabled) Color(0xFF151E33) else it.dynamicBackdropColor
            )
        }
        viewModelScope.launch {
            runCatching { repo.setPreference("dynamic_color", if (enabled) "1" else "0") }
            if (enabled) {
                _uiState.value.queueState.currentTrack?.let { extractPalette(it.artworkPath) }
            }
        }
    }

    fun setAmoledPureBlack(enabled: Boolean) {
        _uiState.update { it.copy(amoledPureBlack = enabled) }
        viewModelScope.launch {
            runCatching { repo.setPreference("amoled_black", if (enabled) "1" else "0") }
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            runCatching {
                val deleted = repo.clearArtworkCache()
                showMessage("$deleted file cache artwork dibersihkan")
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun showMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun refreshHistoryAndStats() {
        viewModelScope.launch {
            runCatching {
                val recent = repo.getRecentlyPlayed(16)
                val most = repo.getMostPlayed(16)
                val stats = repo.getLibraryStats()
                _uiState.update {
                    it.copy(
                        recentlyPlayed = recent,
                        mostPlayed = most,
                        libraryStats = stats
                    )
                }
            }
        }
    }

    private fun onActiveTrackVisuals(track: Track) {
        if (_uiState.value.dynamicColorEnabled) {
            extractPalette(track.artworkPath)
        }
        if (lastAnalyzedPath != track.path) {
            lastAnalyzedPath = track.path
            waveformJob?.cancel()
            waveformJob = viewModelScope.launch {
                runCatching {
                    val wf = repo.analyzeWaveform(track.path, 56)
                    _uiState.update { it.copy(currentWaveform = wf) }
                }
            }
        }
    }

    private fun extractPalette(artworkPath: String?) {
        paletteJob?.cancel()
        if (artworkPath.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    dynamicAccentColor = QPulseCyan,
                    dynamicBackdropColor = Color(0xFF151E33)
                )
            }
            return
        }
        paletteJob = viewModelScope.launch {
            val colors = withContext(Dispatchers.Default) {
                runCatching {
                    val file = File(artworkPath)
                    if (!file.exists()) return@runCatching null
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
                    val palette = Palette.from(bmp).maximumColorCount(12).generate()
                    bmp.recycle()
                    val vibrant = palette.getVibrantColor(0)
                        .takeIf { it != 0 }
                        ?: palette.getLightVibrantColor(0).takeIf { it != 0 }
                        ?: palette.getDominantColor(0)
                    val darkBg = palette.getDarkMutedColor(0)
                        .takeIf { it != 0 }
                        ?: palette.getDarkVibrantColor(0).takeIf { it != 0 }
                        ?: 0xFF151E33.toInt()
                    Pair(
                        if (vibrant != 0) Color(vibrant) else QPulseCyan,
                        Color(darkBg)
                    )
                }.getOrNull()
            }
            if (colors != null) {
                _uiState.update {
                    it.copy(
                        dynamicAccentColor = colors.first,
                        dynamicBackdropColor = colors.second
                    )
                }
            }
        }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
