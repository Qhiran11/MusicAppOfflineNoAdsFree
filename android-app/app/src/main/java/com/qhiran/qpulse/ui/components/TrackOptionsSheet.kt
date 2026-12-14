// ============================================================================
// QPulse Music — Track Context Options Bottom Sheet & Playlist Picker
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.ui.theme.QPulseMagenta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    removableFromPlaylistId: Long? = null,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onShowDetails: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    artworkPath = track.artworkPath,
                    contentDescription = track.album,
                    seedKey = "${track.album}_${track.artist}",
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(50.dp),
                    iconSize = 22.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.qualityBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            OptionItem(Icons.Rounded.PlayArrow, "Putar Sekarang") {
                onPlayNow(); onDismiss()
            }
            OptionItem(Icons.Rounded.PlaylistPlay, "Putar Berikutnya") {
                onPlayNext(); onDismiss()
            }
            OptionItem(Icons.AutoMirrored.Rounded.QueueMusic, "Tambah ke Antrian") {
                onAddToQueue(); onDismiss()
            }
            OptionItem(
                icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (track.isFavorite) "Hapus dari Favorit" else "Tandai Favorit",
                tint = if (track.isFavorite) QPulseMagenta else MaterialTheme.colorScheme.onSurface
            ) {
                onToggleFavorite(); onDismiss()
            }
            OptionItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Tambah ke Playlist") {
                onDismiss(); onAddToPlaylist()
            }
            if (removableFromPlaylistId != null && onRemoveFromPlaylist != null) {
                OptionItem(
                    icon = Icons.Rounded.RemoveCircleOutline,
                    label = "Keluarkan dari Playlist Ini",
                    tint = MaterialTheme.colorScheme.error
                ) {
                    onRemoveFromPlaylist(); onDismiss()
                }
            }
            OptionItem(Icons.Rounded.Info, "Info Audio & Metadata File") {
                onDismiss(); onShowDetails()
            }
        }
    }
}

@Composable
private fun OptionItem(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
