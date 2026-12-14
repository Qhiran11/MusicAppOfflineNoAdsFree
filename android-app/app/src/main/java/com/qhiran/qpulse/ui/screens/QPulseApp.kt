// ============================================================================
// QPulse Music — Root Compose Application Shell & Navigation Coordinator
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qhiran.qpulse.model.CollectionFilter
import com.qhiran.qpulse.model.Playlist
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.ui.QPulseUiState
import com.qhiran.qpulse.ui.QPulseViewModel
import com.qhiran.qpulse.ui.components.AddToPlaylistDialog
import com.qhiran.qpulse.ui.components.CreateOrRenamePlaylistDialog
import com.qhiran.qpulse.ui.components.EqualizerDialog
import com.qhiran.qpulse.ui.components.MiniPlayerBar
import com.qhiran.qpulse.ui.components.QueueBottomSheet
import com.qhiran.qpulse.ui.components.SearchOverlay
import com.qhiran.qpulse.ui.components.SleepTimerDialog
import com.qhiran.qpulse.ui.components.TrackOptionsSheet
import com.qhiran.qpulse.ui.components.TrackTechInfoDialog

private enum class MainDestination(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Rounded.Home),
    LIBRARY("Pustaka", Icons.Rounded.LibraryMusic),
    PLAYLISTS("Playlist", Icons.AutoMirrored.Rounded.PlaylistPlay),
    SETTINGS("Pengaturan", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QPulseApp(
    uiState: QPulseUiState,
    viewModel: QPulseViewModel,
    onRequestAudioPermission: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    var selectedNavIndex by rememberSaveable { mutableIntStateOf(0) }
    var isNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var isQueueSheetOpen by remember { mutableStateOf(false) }
    var isEqualizerOpen by remember { mutableStateOf(false) }
    var isSleepTimerOpen by remember { mutableStateOf(false) }
    var isCreatePlaylistOpen by remember { mutableStateOf(false) }
    var isSaveQueueDialogOpen by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Natural Android Back handling across overlays
    BackHandler(
        enabled = isNowPlayingOpen || uiState.isSearchOpen || uiState.activeCollection != null
    ) {
        when {
            isNowPlayingOpen -> isNowPlayingOpen = false
            uiState.isSearchOpen -> viewModel.setSearchOpen(false)
            uiState.activeCollection != null -> viewModel.closeCollection()
        }
    }

    val currentTrack = uiState.queueState.currentTrack
    val progress = remember(uiState.playback.positionMs, uiState.playback.durationMs, currentTrack) {
        val dur = (if (uiState.playback.durationMs > 0L) uiState.playback.durationMs else currentTrack?.durationMs ?: 1L)
            .coerceAtLeast(1L)
        (uiState.playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

    val cycleSpeed: () -> Unit = {
        val speeds = listOf(0.75f, 1.0f, 1.15f, 1.25f, 1.5f)
        val curIdx = speeds.indexOfFirst { kotlin.math.abs(it - uiState.playback.playbackSpeed) < 0.05f }
        val nextSpeed = speeds[(curIdx + 1) % speeds.size]
        viewModel.setPlaybackSpeed(nextSpeed)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (uiState.activeCollection == null) {
                    val dest = MainDestination.entries[selectedNavIndex]
                    TopAppBar(
                        title = {
                            Text(
                                text = if (dest == MainDestination.HOME) "QPulse Music" else dest.label,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        actions = {
                            IconButton(onClick = { viewModel.setSearchOpen(true) }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Cari Musik")
                            }
                            IconButton(
                                onClick = { viewModel.scanLocalMusic() },
                                enabled = !uiState.isScanning
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Pindai Musik Lokal")
                            }
                        }
                    )
                }
            },
            bottomBar = {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    if (currentTrack != null) {
                        MiniPlayerBar(
                            track = currentTrack,
                            isPlaying = uiState.playback.isPlaying,
                            progress = progress,
                            backdropColor = uiState.dynamicBackdropColor,
                            onExpand = { isNowPlayingOpen = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::nextTrack,
                            onToggleFavorite = { viewModel.toggleFavorite(currentTrack.id) }
                        )
                    }
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainDestination.entries.forEachIndexed { idx, dest ->
                            val selected = selectedNavIndex == idx && uiState.activeCollection == null
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    viewModel.closeCollection()
                                    selectedNavIndex = idx
                                },
                                icon = {
                                    Icon(imageVector = dest.icon, contentDescription = dest.label)
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            val bottomSpace = 20.dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val activeCol = uiState.activeCollection
                if (activeCol != null) {
                    CollectionDetailScreen(
                        filter = activeCol,
                        tracks = uiState.activeCollectionTracks,
                        currentTrackId = currentTrack?.id,
                        isPlaying = uiState.playback.isPlaying,
                        onBack = viewModel::closeCollection,
                        onPlayTracks = viewModel::playTracks,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onTrackMore = { optionsTrack = it },
                        onRenamePlaylist = { id, curName ->
                            playlistToRename = Playlist(id = id, name = curName)
                        },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                        contentBottomPadding = bottomSpace
                    )
                } else {
                    when (MainDestination.entries[selectedNavIndex]) {
                        MainDestination.HOME -> HomeScreen(
                            uiState = uiState,
                            onRequestPermission = onRequestAudioPermission,
                            onOpenSettings = onOpenAppSettings,
                            onScanMusic = { viewModel.scanLocalMusic() },
                            onShuffleAll = viewModel::shuffleAllTracks,
                            onOpenFavorites = { viewModel.openCollection(CollectionFilter.Favorites) },
                            onOpenQueue = { isQueueSheetOpen = true },
                            onOpenCollection = viewModel::openCollection,
                            onPlayTracks = viewModel::playTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onTrackMore = { optionsTrack = it },
                            contentBottomPadding = bottomSpace
                        )
                        MainDestination.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            onSelectSort = viewModel::setSortOption,
                            onPlayTracks = viewModel::playTracks,
                            onShuffleAll = viewModel::shuffleAllTracks,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onTrackMore = { optionsTrack = it },
                            onOpenCollection = viewModel::openCollection,
                            contentBottomPadding = bottomSpace
                        )
                        MainDestination.PLAYLISTS -> PlaylistsScreen(
                            uiState = uiState,
                            onOpenCollection = viewModel::openCollection,
                            onPlayTracks = viewModel::playTracks,
                            onCreatePlaylistClick = { isCreatePlaylistOpen = true },
                            onRenamePlaylistClick = { playlistToRename = it },
                            onDeletePlaylistClick = viewModel::deletePlaylist,
                            contentBottomPadding = bottomSpace
                        )
                        MainDestination.SETTINGS -> SettingsAboutScreen(
                            uiState = uiState,
                            onScanMusic = { viewModel.scanLocalMusic() },
                            onClearArtworkCache = viewModel::clearArtworkCache,
                            onOpenEqualizer = { isEqualizerOpen = true },
                            onOpenSleepTimer = { isSleepTimerOpen = true },
                            onCycleSpeed = cycleSpeed,
                            onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                            onToggleAmoledBlack = viewModel::setAmoledPureBlack,
                            contentBottomPadding = bottomSpace
                        )
                    }
                }
            }
        }

        // Instant Search Overlay (Rust SQLite FTS5)
        AnimatedVisibility(
            visible = uiState.isSearchOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SearchOverlay(
                query = uiState.searchQuery,
                results = uiState.searchResults,
                currentTrackId = currentTrack?.id,
                isPlaying = uiState.playback.isPlaying,
                onQueryChange = viewModel::updateSearchQuery,
                onClose = { viewModel.setSearchOpen(false) },
                onPlayTrack = { list, idx ->
                    viewModel.playTracks(list, idx, "Hasil Pencarian")
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onTrackMore = { optionsTrack = it },
                onSelectAlbum = { viewModel.openCollection(CollectionFilter.Album(it)) },
                onSelectArtist = { viewModel.openCollection(CollectionFilter.Artist(it)) }
            )
        }

        // Full-Screen Now Playing Sheet
        AnimatedVisibility(
            visible = isNowPlayingOpen && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            if (currentTrack != null) {
                NowPlayingScreen(
                    uiState = uiState,
                    track = currentTrack,
                    onCollapse = { isNowPlayingOpen = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::nextTrack,
                    onPrevious = viewModel::previousTrack,
                    onSeek = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = { viewModel.toggleFavorite(currentTrack.id) },
                    onOpenQueue = { isQueueSheetOpen = true },
                    onOpenEqualizer = { isEqualizerOpen = true },
                    onOpenSleepTimer = { isSleepTimerOpen = true },
                    onCycleSpeed = cycleSpeed,
                    onAddToPlaylist = { addToPlaylistTrack = currentTrack },
                    onShowTrackInfo = { infoTrack = currentTrack }
                )
            }
        }
    }

    // Bottom Sheets & Dialogs
    if (isQueueSheetOpen) {
        QueueBottomSheet(
            queueState = uiState.queueState,
            isPlaying = uiState.playback.isPlaying,
            onDismiss = { isQueueSheetOpen = false },
            onJumpToIndex = viewModel::jumpQueueIndex,
            onMoveItem = viewModel::moveQueueItem,
            onRemoveAt = viewModel::removeFromQueue,
            onClearQueue = viewModel::clearQueue,
            onSaveAsPlaylist = {
                isQueueSheetOpen = false
                isSaveQueueDialogOpen = true
            }
        )
    }

    optionsTrack?.let { track ->
        val activePlaylistId = (uiState.activeCollection as? CollectionFilter.UserPlaylist)?.playlist?.id
        TrackOptionsSheet(
            track = track,
            removableFromPlaylistId = activePlaylistId,
            onDismiss = { optionsTrack = null },
            onPlayNow = { viewModel.playTracks(listOf(track), 0, track.title) },
            onPlayNext = { viewModel.playNextInQueue(track) },
            onAddToQueue = { viewModel.addToQueue(track) },
            onToggleFavorite = { viewModel.toggleFavorite(track.id) },
            onAddToPlaylist = { addToPlaylistTrack = track },
            onRemoveFromPlaylist = activePlaylistId?.let { plId ->
                { viewModel.removeTrackFromPlaylist(plId, track.id) }
            },
            onShowDetails = { infoTrack = track }
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = uiState.playlists,
            onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl.id, track.id, pl.name) },
            onCreateNewPlaylist = { isCreatePlaylistOpen = true },
            onDismiss = { addToPlaylistTrack = null }
        )
    }

    infoTrack?.let { track ->
        TrackTechInfoDialog(
            track = track,
            onDismiss = { infoTrack = null }
        )
    }

    if (isEqualizerOpen) {
        EqualizerDialog(
            activePreset = uiState.playback.equalizerPreset,
            onSelectPreset = viewModel::setEqualizerPreset,
            onDismiss = { isEqualizerOpen = false }
        )
    }

    if (isSleepTimerOpen) {
        SleepTimerDialog(
            remainingSeconds = uiState.playback.sleepTimerRemainingSec,
            onSelectMinutes = viewModel::setSleepTimer,
            onDismiss = { isSleepTimerOpen = false }
        )
    }

    if (isCreatePlaylistOpen) {
        CreateOrRenamePlaylistDialog(
            title = "Buat Playlist Baru",
            confirmLabel = "Buat",
            onConfirm = { name -> viewModel.createPlaylist(name) },
            onDismiss = { isCreatePlaylistOpen = false }
        )
    }

    if (isSaveQueueDialogOpen) {
        CreateOrRenamePlaylistDialog(
            title = "Simpan Antrian sebagai Playlist",
            confirmLabel = "Simpan",
            onConfirm = { name -> viewModel.saveQueueAsPlaylist(name) },
            onDismiss = { isSaveQueueDialogOpen = false }
        )
    }

    playlistToRename?.let { pl ->
        CreateOrRenamePlaylistDialog(
            title = "Ubah Nama Playlist",
            initialName = pl.name,
            confirmLabel = "Simpan",
            onConfirm = { newName -> viewModel.renamePlaylist(pl.id, newName) },
            onDismiss = { playlistToRename = null }
        )
    }
}
