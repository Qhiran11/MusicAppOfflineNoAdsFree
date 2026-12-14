// ============================================================================
// QPulse Music — High-Speed Album Artwork & Stylized Emblem Fallback
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlin.math.abs

private val FallbackGradients = listOf(
    listOf(Color(0xFF0E293B), Color(0xFF1F163D), Color(0xFF3A1236)),
    listOf(Color(0xFF0A2A2F), Color(0xFF132645), Color(0xFF281948)),
    listOf(Color(0xFF26163C), Color(0xFF16213E), Color(0xFF0D2E3B)),
    listOf(Color(0xFF311530), Color(0xFF1C1B3A), Color(0xFF0F2537)),
    listOf(Color(0xFF12263A), Color(0xFF1B3A4B), Color(0xFF272640))
)

@Composable
fun AlbumArtwork(
    artworkPath: String?,
    contentDescription: String?,
    seedKey: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    iconSize: Dp = 24.dp
) {
    val gradient = remember(seedKey) {
        val idx = abs(seedKey.hashCode()) % FallbackGradients.size
        FallbackGradients[idx]
    }
    val file = remember(artworkPath) {
        artworkPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center
    ) {
        if (file != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(file)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { FallbackMusicGlyph(iconSize) },
                error = { FallbackMusicGlyph(iconSize) }
            )
        } else {
            FallbackMusicGlyph(iconSize)
        }
    }
}

@Composable
private fun FallbackMusicGlyph(iconSize: Dp) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.55f),
        modifier = Modifier.size(iconSize)
    )
}
