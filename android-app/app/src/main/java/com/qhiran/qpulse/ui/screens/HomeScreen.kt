// ============================================================================
// QPulse Music — Home Screen (Dashboard, Quick Actions & Rust Telemetry)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qhiran.qpulse.R
import com.qhiran.qpulse.model.CollectionFilter
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.model.formatDuration
import com.qhiran.qpulse.ui.QPulseUiState
import com.qhiran.qpulse.ui.components.AlbumArtwork
import com.qhiran.qpulse.ui.components.TrackRow
import com.qhiran.qpulse.ui.theme.QPulseCyan
import com.qhiran.qpulse.ui.theme.QPulseMagenta
import com.qhiran.qpulse.ui.theme.QPulseViolet
import java.util.Calendar

@Composable
fun HomeScreen(
    uiState: QPulseUiState,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onScanMusic: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCollection: (CollectionFilter) -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMore: (Track) -> Unit,
    contentBottomPadding: androidx.compose.ui.unit.Dp
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat Pagi"
            in 11..14 -> "Selamat Siang"
            in 15..18 -> "Selamat Sore"
            else -> "Selamat Malam"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = contentBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.qpulse_brand_logo),
                    contentDescription = "QPulse Logo",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "QPulse Rust Audio Engine • Offline Hi-Fi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Permission Onboarding Card if not yet granted
        if (!uiState.hasStoragePermission) {
            item {
                PermissionCard(
                    onRequestPermission = onRequestPermission,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        // Quick Actions 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Putar Acak",
                        subtitle = "${uiState.libraryStats.totalTracks} lagu",
                        icon = Icons.Rounded.Shuffle,
                        accent = QPulseCyan,
                        onClick = onShuffleAll,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Favorit",
                        subtitle = "${uiState.libraryStats.totalFavorites} disukai",
                        icon = Icons.Rounded.Favorite,
                        accent = QPulseMagenta,
                        onClick = onOpenFavorites,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = if (uiState.isScanning) "Memindai..." else "Pindai Musik",
                        subtitle = if (uiState.lastScanStats != null) {
                            "${uiState.lastScanStats.durationMs} ms"
                        } else {
                            "Storage Lokal"
                        },
                        icon = Icons.Rounded.Refresh,
                        accent = QPulseViolet,
                        isBusy = uiState.isScanning,
                        onClick = onScanMusic,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Antrian",
                        subtitle = "${uiState.queueState.items.size} lagu aktif",
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        accent = Color(0xFF00E676),
                        onClick = onOpenQueue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recently Played Carousel
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Baru Diputar",
                    actionLabel = "Lihat Semua",
                    onAction = { onOpenCollection(CollectionFilter.RecentlyPlayed) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                TrackCarousel(
                    tracks = uiState.recentlyPlayed,
                    onClickTrack = { idx ->
                        onPlayTracks(uiState.recentlyPlayed, idx, "Baru Diputar")
                    }
                )
            }
        }

        // Most Played Carousel
        if (uiState.mostPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Paling Sering Diputar",
                    actionLabel = "Lihat Semua",
                    onAction = { onOpenCollection(CollectionFilter.MostPlayed) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                TrackCarousel(
                    tracks = uiState.mostPlayed,
                    onClickTrack = { idx ->
                        onPlayTracks(uiState.mostPlayed, idx, "Sering Diputar")
                    }
                )
            }
        }

        // Recently Added Quick List
        if (uiState.recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Baru Ditambahkan",
                    actionLabel = "Putar Semua",
                    onAction = { onPlayTracks(uiState.recentlyAdded, 0, "Baru Ditambahkan") }
                )
            }
            itemsIndexed(uiState.recentlyAdded.take(8), key = { _, t -> "recent_${t.id}" }) { idx, track ->
                TrackRow(
                    track = track,
                    isCurrent = uiState.queueState.currentTrack?.id == track.id,
                    isPlaying = uiState.playback.isPlaying,
                    onClick = { onPlayTracks(uiState.recentlyAdded, idx, "Baru Ditambahkan") },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onMoreClick = { onTrackMore(track) }
                )
            }
        } else if (uiState.hasStoragePermission && !uiState.isScanning) {
            item {
                EmptyLibraryBanner(onScanMusic = onScanMusic)
            }
        }

        // Rust Core Engine Telemetry Card
        item {
            RustTelemetryCard(uiState = uiState)
        }
    }
}

@Composable
private fun PermissionCard(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Izin Akses Musik Lokal",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "QPulse memerlukan izin membaca file audio di penyimpanan lokal Anda agar Rust Scanner dapat mengindeks lagu, album, dan cover secara instan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onRequestPermission) {
                    Text("Izinkan Akses")
                }
                OutlinedButton(onClick = onOpenSettings) {
                    Text("Pengaturan")
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TrackCarousel(
    tracks: List<Track>,
    onClickTrack: (Int) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(tracks, key = { _, t -> "card_${t.id}" }) { idx, track ->
            Column(
                modifier = Modifier
                    .width(138.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onClickTrack(idx) }
                    .padding(10.dp)
            ) {
                Box(modifier = Modifier.size(118.dp)) {
                    AlbumArtwork(
                        artworkPath = track.artworkPath,
                        contentDescription = track.album,
                        seedKey = "${track.album}_${track.artist}",
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxSize(),
                        iconSize = 36.dp
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Putar",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryBanner(onScanMusic: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Pustaka Musik Masih Kosong",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Simpan file MP3, FLAC, WAV, M4A, atau OGG ke folder Music atau Download lalu tekan tombol pindai.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onScanMusic) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pindai Penyimpanan Lokal")
            }
        }
    }
}

@Composable
private fun RustTelemetryCard(uiState: QPulseUiState) {
    val stats = uiState.libraryStats
    val engine = uiState.engineInfo
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0E1D2F),
                        Color(0xFF181632),
                        Color(0xFF23132B)
                    )
                )
            )
            .border(1.dp, QPulseCyan.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = QPulseCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${engine.engineName} v${engine.engineVersion}",
                    style = MaterialTheme.typography.titleMedium,
                    color = QPulseCyan
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryMetric("Lagu", stats.totalTracks.toString())
                TelemetryMetric("Album", stats.totalAlbums.toString())
                TelemetryMetric("Durasi", formatDuration(stats.totalDurationMs))
                TelemetryMetric("Thread", "${engine.parallelThreads}x")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "SQLite ${engine.sqliteVersion} FTS5 • Scan terakhir: ${stats.lastScanDurationMs} ms",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f)
            )
        }
    }
}

@Composable
private fun TelemetryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}
