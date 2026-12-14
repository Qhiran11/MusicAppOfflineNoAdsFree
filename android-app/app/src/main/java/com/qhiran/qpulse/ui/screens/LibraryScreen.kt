// ============================================================================
// QPulse Music — Library Screen (Songs, Albums, Artists, Folders & Details)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qhiran.qpulse.model.AlbumSummary
import com.qhiran.qpulse.model.ArtistSummary
import com.qhiran.qpulse.model.CollectionFilter
import com.qhiran.qpulse.model.FolderSummary
import com.qhiran.qpulse.model.SortOption
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.model.formatDuration
import com.qhiran.qpulse.ui.QPulseUiState
import com.qhiran.qpulse.ui.components.AlbumArtwork
import com.qhiran.qpulse.ui.components.TrackRow

@Composable
fun LibraryScreen(
    uiState: QPulseUiState,
    onSelectSort: (SortOption) -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenCollection: (CollectionFilter) -> Unit,
    contentBottomPadding: Dp
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Lagu", "Album", "Artis", "Folder")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> SongsTab(
                tracks = uiState.allTracks,
                sortOption = uiState.sortOption,
                currentTrackId = uiState.queueState.currentTrack?.id,
                isPlaying = uiState.playback.isPlaying,
                onSelectSort = onSelectSort,
                onShuffleAll = onShuffleAll,
                onPlayTrack = { idx -> onPlayTracks(uiState.allTracks, idx, "Semua Lagu") },
                onToggleFavorite = onToggleFavorite,
                onTrackMore = onTrackMore,
                contentBottomPadding = contentBottomPadding
            )
            1 -> AlbumsTab(
                albums = uiState.albums,
                onSelectAlbum = { onOpenCollection(CollectionFilter.Album(it)) },
                contentBottomPadding = contentBottomPadding
            )
            2 -> ArtistsTab(
                artists = uiState.artists,
                onSelectArtist = { onOpenCollection(CollectionFilter.Artist(it)) },
                contentBottomPadding = contentBottomPadding
            )
            3 -> FoldersTab(
                folders = uiState.folders,
                onSelectFolder = { onOpenCollection(CollectionFilter.Folder(it)) },
                contentBottomPadding = contentBottomPadding
            )
        }
    }
}

@Composable
private fun SongsTab(
    tracks: List<Track>,
    sortOption: SortOption,
    currentTrackId: Long?,
    isPlaying: Boolean,
    onSelectSort: (SortOption) -> Unit,
    onShuffleAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMore: (Track) -> Unit,
    contentBottomPadding: Dp
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilledTonalButton(
                onClick = onShuffleAll,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Acak (${tracks.size})")
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { sortMenuOpen = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Urutkan",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sortOption.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false }
                ) {
                    SortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSelectSort(option)
                            }
                        )
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            EmptyTabState("Belum ada lagu terindeks")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    bottom = contentBottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onPlayTrack(idx) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onMoreClick = { onTrackMore(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumsTab(
    albums: List<AlbumSummary>,
    onSelectAlbum: (AlbumSummary) -> Unit,
    contentBottomPadding: Dp
) {
    if (albums.isEmpty()) {
        EmptyTabState("Belum ada album terdeteksi")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 12.dp,
            bottom = contentBottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums, key = { it.album }) { album ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onSelectAlbum(album) }
                    .padding(10.dp)
            ) {
                AlbumArtwork(
                    artworkPath = album.artworkPath,
                    contentDescription = album.album,
                    seedKey = "${album.album}_${album.artist}",
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    iconSize = 40.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = album.album,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${album.artist} • ${album.trackCount} lagu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(
    artists: List<ArtistSummary>,
    onSelectArtist: (ArtistSummary) -> Unit,
    contentBottomPadding: Dp
) {
    if (artists.isEmpty()) {
        EmptyTabState("Belum ada artis terdeteksi")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 10.dp,
            bottom = contentBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(artists, key = { it.artist }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onSelectArtist(artist) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    artworkPath = artist.artworkPath,
                    contentDescription = artist.artist,
                    seedKey = artist.artist,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp),
                    iconSize = 22.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.artist,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.albumCount} album • ${artist.trackCount} lagu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersTab(
    folders: List<FolderSummary>,
    onSelectFolder: (FolderSummary) -> Unit,
    contentBottomPadding: Dp
) {
    if (folders.isEmpty()) {
        EmptyTabState("Belum ada folder musik terdeteksi")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 10.dp,
            bottom = contentBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(folders, key = { it.folderPath }) { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onSelectFolder(folder) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.folderName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${folder.trackCount} lagu • ${formatDuration(folder.totalDurationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = folder.folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    filter: CollectionFilter,
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMore: (Track) -> Unit,
    onRenamePlaylist: ((Long, String) -> Unit)? = null,
    onDeletePlaylist: ((Long) -> Unit)? = null,
    contentBottomPadding: Dp
) {
    val (title, subtitle, artwork) = when (filter) {
        is CollectionFilter.Album -> Triple(
            filter.summary.album,
            "${filter.summary.artist} • ${tracks.size} lagu",
            filter.summary.artworkPath
        )
        is CollectionFilter.Artist -> Triple(
            filter.summary.artist,
            "${filter.summary.albumCount} album • ${tracks.size} lagu",
            filter.summary.artworkPath
        )
        is CollectionFilter.Folder -> Triple(
            filter.summary.folderName,
            filter.summary.folderPath,
            tracks.firstOrNull { it.artworkPath != null }?.artworkPath
        )
        is CollectionFilter.UserPlaylist -> Triple(
            filter.playlist.name,
            "${tracks.size} lagu • Playlist Kustom",
            filter.playlist.coverArtworkPath ?: tracks.firstOrNull { it.artworkPath != null }?.artworkPath
        )
        CollectionFilter.Favorites -> Triple(
            "Lagu Favorit",
            "${tracks.size} lagu yang Anda sukai",
            tracks.firstOrNull { it.artworkPath != null }?.artworkPath
        )
        CollectionFilter.RecentlyPlayed -> Triple(
            "Baru Diputar",
            "${tracks.size} riwayat pemutaran terbaru",
            tracks.firstOrNull { it.artworkPath != null }?.artworkPath
        )
        CollectionFilter.MostPlayed -> Triple(
            "Paling Sering Diputar",
            "${tracks.size} lagu teratas Anda",
            tracks.firstOrNull { it.artworkPath != null }?.artworkPath
        )
    }

    val totalDuration = tracks.sumOf { it.durationMs }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentBottomPadding)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali"
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (filter is CollectionFilter.UserPlaylist) {
                                IconButton(onClick = {
                                    onRenamePlaylist?.invoke(filter.playlist.id, filter.playlist.name)
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Ubah Nama")
                                }
                                IconButton(onClick = {
                                    onDeletePlaylist?.invoke(filter.playlist.id)
                                }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Hapus Playlist",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AlbumArtwork(
                                artworkPath = artwork,
                                contentDescription = title,
                                seedKey = title,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.size(110.dp),
                                iconSize = 40.dp
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Total durasi: ${formatDuration(totalDuration)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks, 0, title) },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Putar Semua")
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (tracks.isNotEmpty()) {
                                        onPlayTracks(tracks.shuffled(), 0, "$title (Acak)")
                                    }
                                },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Acak")
                            }
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                item { EmptyTabState("Belum ada lagu di koleksi ini") }
            } else {
                itemsIndexed(tracks, key = { _, t -> "col_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onPlayTracks(tracks, idx, title) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTabState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
