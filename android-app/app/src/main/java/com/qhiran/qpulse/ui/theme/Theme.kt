// ============================================================================
// QPulse Music — Dynamic Album-Art AMOLED Material 3 Theme
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Composable
fun QPulseTheme(
    accentSeedColor: Color = QPulseCyan,
    pureBlackAmoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val animatedAccent by animateColorAsState(
        targetValue = accentSeedColor,
        animationSpec = tween(durationMillis = 450),
        label = "dynamicAccent"
    )

    val bg = if (pureBlackAmoled) QPulsePureBlack else QPulseObsidian
    val surface = if (pureBlackAmoled) Color(0xFF0A0C10) else QPulseSurface
    val surfaceVariant = if (pureBlackAmoled) Color(0xFF131720) else QPulseSurfaceElevated
    val onPrimary = if (animatedAccent.luminance() > 0.45f) Color(0xFF050810) else Color.White

    val colorScheme = darkColorScheme(
        primary = animatedAccent,
        onPrimary = onPrimary,
        primaryContainer = animatedAccent.copy(alpha = 0.20f),
        onPrimaryContainer = QPulseTextPrimary,
        secondary = QPulseViolet,
        onSecondary = Color.White,
        secondaryContainer = QPulseViolet.copy(alpha = 0.22f),
        onSecondaryContainer = QPulseTextPrimary,
        tertiary = QPulseMagenta,
        onTertiary = Color.White,
        background = bg,
        onBackground = QPulseTextPrimary,
        surface = surface,
        onSurface = QPulseTextPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = QPulseTextSecondary,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surface,
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = QPulseSurfaceCard,
        surfaceContainerHighest = Color(0xFF242B3E),
        outline = QPulseOutline,
        outlineVariant = QPulseOutline.copy(alpha = 0.55f)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = QPulseTypography,
        content = content
    )
}
