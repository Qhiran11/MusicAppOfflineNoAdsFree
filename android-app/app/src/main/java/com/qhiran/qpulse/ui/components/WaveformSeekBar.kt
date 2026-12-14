// ============================================================================
// QPulse Music — Interactive Rust Symphonia Waveform SeekBar
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun WaveformSeekBar(
    progress: Float,
    peaks: List<Float>,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeStartColor: Color = MaterialTheme.colorScheme.primary,
    activeEndColor: Color = MaterialTheme.colorScheme.secondary,
    inactiveColor: Color = Color.White.copy(alpha = 0.18f)
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(progress) }

    val effectiveProgress = if (isDragging) dragProgress else progress.coerceIn(0f, 1f)

    val bars = remember(peaks) {
        if (peaks.size >= 16) {
            peaks
        } else {
            List(56) { i ->
                val t = (i / 56f) * PI.toFloat() * 6f
                (0.22f + 0.55f * abs(sin(t)) + 0.18f * abs(sin(t * 0.43f))).coerceIn(0.14f, 0.95f)
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeek(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeek(dragProgress)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
    ) {
        val barCount = bars.size
        val slotWidth = size.width / barCount
        val barWidth = (slotWidth * 0.56f).coerceIn(2.5f, 8f)
        val centerY = size.height / 2f
        val maxBarHeight = size.height * 0.84f
        val activeBrush = Brush.horizontalGradient(listOf(activeStartColor, activeEndColor))
        val progressX = effectiveProgress * size.width

        bars.forEachIndexed { idx, amp ->
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            val h = (amp.coerceIn(0.10f, 1f) * maxBarHeight).coerceAtLeast(6f)
            val top = centerY - h / 2f
            val isPlayed = (x + barWidth * 0.5f) <= progressX

            if (isPlayed) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        // Glowing playhead marker
        val headX = progressX.coerceIn(2f, size.width - 2f)
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(headX, size.height * 0.08f),
            end = Offset(headX, size.height * 0.92f),
            strokeWidth = if (isDragging) 4.5f else 3f
        )
    }
}
