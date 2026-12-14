// ============================================================================
// QPulse Music — Asynchronous Coroutines Repository for Rust Core Engine
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.core

import android.content.Context
import android.os.Environment
import com.qhiran.qpulse.model.AlbumSummary
import com.qhiran.qpulse.model.ArtistSummary
import com.qhiran.qpulse.model.CoreResponse
import com.qhiran.qpulse.model.EngineInfo
import com.qhiran.qpulse.model.FolderSummary
import com.qhiran.qpulse.model.LibraryStats
import com.qhiran.qpulse.model.Playlist
import com.qhiran.qpulse.model.QueueState
import com.qhiran.qpulse.model.ScanStats
import com.qhiran.qpulse.model.SearchResults
import com.qhiran.qpulse.model.SortOption
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.model.WaveformData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class RustCoreRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private inline fun <reified T> decode(rawJson: String): T {
        val envelope = json.decodeFromString<CoreResponse<T>>(rawJson)
        if (!envelope.ok || envelope.data == null) {
            throw IllegalStateException(envelope.error ?: "Unknown Rust core error")
        }
        return envelope.data
    }

    private inline fun <reified T> decodeNullable(rawJson: String): T? {
        val envelope = json.decodeFromString<CoreResponse<T?>>(rawJson)
        if (!envelope.ok) {
            throw IllegalStateException(envelope.error ?: "Unknown Rust core error")
        }
        return envelope.data
    }

    suspend fun initialize(): EngineInfo = withContext(Dispatchers.IO) {
        val dbFile = File(context.filesDir, "db/qpulse_library.db")
        val artDir = File(context.cacheDir, "artwork_cache")
        dbFile.parentFile?.mkdirs()
        artDir.mkdirs()
        decode(RustCoreBridge.nativeInit(dbFile.absolutePath, artDir.absolutePath))
    }

    suspend fun getEngineInfo(): EngineInfo = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeEngineInfo())
    }

    fun defaultMusicDirectories(): List<String> {
        val candidates = linkedSetOf<String>()
        val extRoot = Environment.getExternalStorageDirectory()
        val standardFolders = listOf(
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_PODCASTS,
            Environment.DIRECTORY_AUDIOBOOKS,
            "Audio",
            "Songs"
        )
        for (folder in standardFolders) {
            val dir = File(extRoot, folder)
            if (dir.exists() && dir.canRead()) {
                candidates += dir.absolutePath
            }
        }
        if (candidates.isEmpty() && extRoot.exists()) {
            candidates += extRoot.absolutePath
        }
        return candidates.toList()
    }

    suspend fun scanLocalStorage(directories: List<String> = defaultMusicDirectories()): ScanStats =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(directories)
            decode(RustCoreBridge.nativeScanDirectories(payload))
        }

    suspend fun getAllTracks(sort: SortOption = SortOption.TITLE): List<Track> =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeGetAllTracks(sort.key))
        }

    suspend fun getFavorites(): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetFavorites())
    }

    suspend fun toggleFavorite(trackId: Long): Boolean = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeToggleFavorite(trackId))
    }

    suspend fun recordPlay(trackId: Long): Boolean = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeRecordPlay(trackId))
    }

    suspend fun getRecentlyPlayed(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetRecentlyPlayed(limit))
    }

    suspend fun getMostPlayed(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetMostPlayed(limit))
    }

    suspend fun getRecentlyAdded(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetRecentlyAdded(limit))
    }

    suspend fun getAlbums(): List<AlbumSummary> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetAlbums())
    }

    suspend fun getTracksByAlbum(album: String): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetTracksByAlbum(album))
    }

    suspend fun getArtists(): List<ArtistSummary> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetArtists())
    }

    suspend fun getTracksByArtist(artist: String): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetTracksByArtist(artist))
    }

    suspend fun getFolders(): List<FolderSummary> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetFolders())
    }

    suspend fun getTracksByFolder(folderPath: String): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetTracksByFolder(folderPath))
    }

    suspend fun search(query: String, limit: Int = 50): SearchResults = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeSearch(query, limit))
    }

    suspend fun getPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetPlaylists())
    }

    suspend fun createPlaylist(name: String, description: String = ""): Playlist =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeCreatePlaylist(name, description))
        }

    suspend fun renamePlaylist(playlistId: Long, newName: String): Boolean =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeRenamePlaylist(playlistId, newName))
        }

    suspend fun deletePlaylist(playlistId: Long): Boolean = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeDeletePlaylist(playlistId))
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Boolean =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeAddTrackToPlaylist(playlistId, trackId))
        }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long): Boolean =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeRemoveTrackFromPlaylist(playlistId, trackId))
        }

    suspend fun getPlaylistTracks(playlistId: Long): List<Track> = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetPlaylistTracks(playlistId))
    }

    suspend fun getQueueState(): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetQueueState())
    }

    suspend fun setQueue(trackIds: List<Long>, startIndex: Int, sourceLabel: String): QueueState =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeSetQueue(trackIds.toLongArray(), startIndex, sourceLabel))
        }

    suspend fun playNext(trackId: Long): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativePlayNext(trackId))
    }

    suspend fun addToQueue(trackId: Long): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeAddToQueue(trackId))
    }

    suspend fun moveQueueItem(fromIndex: Int, toIndex: Int): QueueState =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeMoveQueueItem(fromIndex, toIndex))
        }

    suspend fun removeFromQueue(index: Int): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeRemoveFromQueue(index))
    }

    suspend fun clearQueue(): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeClearQueue())
    }

    suspend fun jumpQueueIndex(index: Int): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeJumpQueueIndex(index))
    }

    suspend fun nextTrack(manualSkip: Boolean): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeNextTrack(manualSkip))
    }

    suspend fun prevTrack(): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativePrevTrack())
    }

    suspend fun toggleShuffle(): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeToggleShuffle())
    }

    suspend fun cycleRepeatMode(): QueueState = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeCycleRepeatMode())
    }

    suspend fun savePosition(positionMs: Long): Boolean = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeSavePosition(positionMs))
    }

    suspend fun analyzeWaveform(audioPath: String, bars: Int = 56): WaveformData =
        withContext(Dispatchers.IO) {
            decode(RustCoreBridge.nativeAnalyzeWaveform(audioPath, bars))
        }

    suspend fun getLibraryStats(): LibraryStats = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeGetLibraryStats())
    }

    suspend fun setPreference(key: String, value: String): Boolean = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeSetPreference(key, value))
    }

    suspend fun getPreference(key: String): String? = withContext(Dispatchers.IO) {
        decodeNullable(RustCoreBridge.nativeGetPreference(key))
    }

    suspend fun clearArtworkCache(): Int = withContext(Dispatchers.IO) {
        decode(RustCoreBridge.nativeClearArtworkCache())
    }
}
