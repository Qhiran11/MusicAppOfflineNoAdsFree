// ============================================================================
// QPulse Music — Settings, Rust Benchmarks & Verified Digital Signature Screen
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qhiran.qpulse.BuildConfig
import com.qhiran.qpulse.R
import com.qhiran.qpulse.model.formatFileSize
import com.qhiran.qpulse.ui.QPulseUiState
import com.qhiran.qpulse.ui.theme.QPulseCyan
import com.qhiran.qpulse.ui.theme.QPulseEmerald
import com.qhiran.qpulse.ui.theme.QPulseViolet

@Composable
fun SettingsAboutScreen(
    uiState: QPulseUiState,
    onScanMusic: () -> Unit,
    onClearArtworkCache: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    contentBottomPadding: Dp
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Local Storage & Rust Engine Scanner
        item {
            SettingsCard(title = "Penyimpanan Lokal & Rust Scanner") {
                val stats = uiState.libraryStats
                val scan = uiState.lastScanStats
                Text(
                    text = "Terindeks: ${stats.totalTracks} lagu • ${stats.totalAlbums} album • ${formatFileSize(stats.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (scan != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Scan terakhir: ${scan.durationMs} ms (${scan.tracksPerSecond} lagu/detik) • ${scan.artworkExtractedCount} cover diekstrak",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onScanMusic,
                        enabled = !uiState.isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isScanning) "Memindai..." else "Pindai Ulang")
                    }
                    OutlinedButton(
                        onClick = onClearArtworkCache,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bersihkan Cache")
                    }
                }
            }
        }

        // 2. Audio & Playback Settings
        item {
            SettingsCard(title = "Audio & Pemutaran") {
                SettingsActionRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Equalizer 5-Band",
                    subtitle = "Preset aktif: ${uiState.playback.equalizerPreset.label}",
                    onClick = onOpenEqualizer
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep Timer",
                    subtitle = if (uiState.playback.sleepTimerRemainingSec > 0) {
                        "Aktif — ${uiState.playback.sleepTimerRemainingSec / 60} menit tersisa"
                    } else {
                        "Nonaktif"
                    },
                    onClick = onOpenSleepTimer
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.Speed,
                    title = "Kecepatan Pemutaran",
                    subtitle = String.format("%.2gx (ketuk untuk ubah)", uiState.playback.playbackSpeed),
                    onClick = onCycleSpeed
                )
            }
        }

        // 3. Appearance
        item {
            SettingsCard(title = "Tampilan & Tema") {
                SettingsSwitchRow(
                    title = "Dynamic Color dari Album Art",
                    subtitle = "Sesuaikan aksen warna UI otomatis mengikuti cover lagu aktif",
                    checked = uiState.dynamicColorEnabled,
                    onCheckedChange = onToggleDynamicColor
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Mode Hitam Pekat AMOLED",
                    subtitle = "Gunakan latar #000000 murni untuk layar OLED hemat daya",
                    checked = uiState.amoledPureBlack,
                    onCheckedChange = onToggleAmoledBlack
                )
            }
        }

        // 4. About App & Verified Cryptographic Digital Signature
        item {
            DigitalSignatureAndAboutCard(uiState = uiState)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DigitalSignatureAndAboutCard(uiState: QPulseUiState) {
    val sig = uiState.signatureStatus
    val engine = uiState.engineInfo
    val verified = sig?.isReleaseSignatureMatch == true

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0E1626),
                        Color(0xFF17132D),
                        Color(0xFF1D1025)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (verified) QPulseEmerald.copy(alpha = 0.55f) else QPulseCyan.copy(alpha = 0.35f),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // App Identity Header with Custom Logo
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.qpulse_brand_logo),
                    contentDescription = "QPulse Music Logo",
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "QPulse Music",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} • Rust Core v${engine.engineVersion} • SQLite ${engine.sqliteVersion}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = QPulseCyan
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // Cryptographic Digital Signature Status Badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = if (verified) QPulseEmerald else QPulseCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (verified) {
                        "Tanda Tangan Digital Release Terverifikasi"
                    } else {
                        "Identitas & Sertifikat Digital Terdaftar"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (verified) QPulseEmerald else QPulseCyan
                )
            }

            SignatureField("Pengembang / Pemilik", sig?.authorName ?: BuildConfig.AUTHOR_SIGNATURE)
            SignatureField("Email Resmi", sig?.authorEmail ?: BuildConfig.AUTHOR_EMAIL)
            SignatureField("Subject DN (X.509)", sig?.subjectDn ?: BuildConfig.SIGNING_OWNER_DN)
            SignatureField("SHA-256 Terdaftar (Release Keystore)", sig?.expectedSha256 ?: BuildConfig.EXPECTED_SIGNING_SHA256, monospace = true)
            if (sig != null) {
                SignatureField(
                    label = if (sig.isDebugBuild) "SHA-256 APK Terpasang (Debug Key)" else "SHA-256 APK Terpasang (Live)",
                    value = sig.actualSha256,
                    monospace = true
                )
                SignatureField("Masa Berlaku Sertifikat", "${sig.validFrom} — ${sig.validUntil}")
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            Text(
                text = "Format Audio Didukung: ${engine.supportedFormats.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
            Text(
                text = "© 2026 Muhammad Qhiran (Qhiran11). Powered by Rust (Lofty + Symphonia + Rayon + SQLite FTS5) & Android Jetpack Compose.",
                style = MaterialTheme.typography.labelSmall,
                color = QPulseViolet.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun SignatureField(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.62f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif
            ),
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}
