// ============================================================================
// QPulse Music — Domain DTOs & UI Models
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CoreResponse<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    @SerialName("elapsed_us") val elapsedUs: Long = 0L
)

@Serializable
data class Track(
    val id: Long,
    val path: String,
    @SerialName("folder_path") val folderPath: String,
    @SerialName("file_size") val fileSize: Long,
    @SerialName("modified_at") val modifiedAt: Long,
    val title: String,
    val artist: String,
    val album: String,
    @SerialName("album_artist") val albumArtist: String = "",
    val genre: String = "",
    @SerialName("track_number") val trackNumber: Int = 0,
    @SerialName("disc_number") val discNumber: Int = 0,
    val year: Int = 0,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("bitrate_kbps") val bitrateKbps: Int = 0,
    @SerialName("sample_rate_hz") val sampleRateHz: Int = 0,
    val channels: Int = 2,
    val format: String = "AUDIO",
    @SerialName("artwork_path") val artworkPath: String? = null,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("play_count") val playCount: Int = 0,
    @SerialName("last_played_at") val lastPlayedAt: Long? = null,
    @SerialName("added_at") val addedAt: Long = 0L
) {
    val qualityBadge: String
        get() = buildString {
            append(format.uppercase())
            if (bitrateKbps > 0) {
                append(" • ")
                append(bitrateKbps)
                append("k")
            } else if (sampleRateHz > 0) {
                append(" • ")
                append(String.format("%.1f kHz", sampleRateHz / 1000.0))
            }
        }
}

@Serializable
data class AlbumSummary(
    val album: String,
    val artist: String,
    val year: Int = 0,
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("total_duration_ms") val totalDurationMs: Long = 0L,
    @SerialName("artwork_path") val artworkPath: String? = null
)

@Serializable
data class ArtistSummary(
    val artist: String,
    @SerialName("album_count") val albumCount: Int = 0,
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("artwork_path") val artworkPath: String? = null
)

@Serializable
data class FolderSummary(
    @SerialName("folder_path") val folderPath: String,
    @SerialName("folder_name") val folderName: String,
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("total_duration_ms") val totalDurationMs: Long = 0L
)

@Serializable
data class Playlist(
    val id: Long,
    val name: String,
    val description: String = "",
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("total_duration_ms") val totalDurationMs: Long = 0L,
    @SerialName("cover_artwork_path") val coverArtworkPath: String? = null,
    @SerialName("created_at") val createdAt: Long = 0L,
    @SerialName("updated_at") val updatedAt: Long = 0L
)

@Serializable
enum class RepeatMode {
    @SerialName("off") OFF,
    @SerialName("all") ALL,
    @SerialName("one") ONE
}

@Serializable
data class QueueState(
    val items: List<Track> = emptyList(),
    @SerialName("current_index") val currentIndex: Int = -1,
    @SerialName("current_track") val currentTrack: Track? = null,
    @SerialName("shuffle_enabled") val shuffleEnabled: Boolean = false,
    @SerialName("repeat_mode") val repeatMode: RepeatMode = RepeatMode.OFF,
    @SerialName("saved_position_ms") val savedPositionMs: Long = 0L,
    @SerialName("source_label") val sourceLabel: String = "Pustaka Musik"
)

@Serializable
data class ScanStats(
    @SerialName("scanned_files") val scannedFiles: Int = 0,
    @SerialName("added_count") val addedCount: Int = 0,
    @SerialName("updated_count") val updatedCount: Int = 0,
    @SerialName("unchanged_count") val unchangedCount: Int = 0,
    @SerialName("removed_count") val removedCount: Int = 0,
    @SerialName("failed_count") val failedCount: Int = 0,
    @SerialName("artwork_extracted_count") val artworkExtractedCount: Int = 0,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("tracks_per_second") val tracksPerSecond: Double = 0.0
)

@Serializable
data class WaveformData(
    val path: String = "",
    val peaks: List<Float> = emptyList(),
    val codec: String = "",
    @SerialName("sample_rate_hz") val sampleRateHz: Int = 44100,
    val channels: Int = 2,
    @SerialName("bits_per_sample") val bitsPerSample: Int = 16,
    @SerialName("decode_time_ms") val decodeTimeMs: Long = 0L
)

@Serializable
data class LibraryStats(
    @SerialName("total_tracks") val totalTracks: Long = 0L,
    @SerialName("total_albums") val totalAlbums: Long = 0L,
    @SerialName("total_artists") val totalArtists: Long = 0L,
    @SerialName("total_playlists") val totalPlaylists: Long = 0L,
    @SerialName("total_favorites") val totalFavorites: Long = 0L,
    @SerialName("total_duration_ms") val totalDurationMs: Long = 0L,
    @SerialName("total_size_bytes") val totalSizeBytes: Long = 0L,
    @SerialName("last_scan_duration_ms") val lastScanDurationMs: Long = 0L,
    @SerialName("engine_name") val engineName: String = "QPulse Rust Core",
    @SerialName("engine_version") val engineVersion: String = "1.0.0",
    @SerialName("author_signature") val authorSignature: String = "Muhammad Qhiran (Qhiran11)"
)

@Serializable
data class SearchResults(
    val query: String = "",
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    @SerialName("query_time_us") val queryTimeUs: Long = 0L
)

@Serializable
data class EngineInfo(
    @SerialName("engine_name") val engineName: String = "QPulse Rust Core",
    @SerialName("engine_version") val engineVersion: String = "1.0.0",
    @SerialName("sqlite_version") val sqliteVersion: String = "",
    val author: String = "Muhammad Qhiran (Qhiran11)",
    @SerialName("author_email") val authorEmail: String = "muhammadqhiran@gmail.com",
    @SerialName("supported_formats") val supportedFormats: List<String> = emptyList(),
    @SerialName("parallel_threads") val parallelThreads: Int = 4
)

enum class SortOption(val key: String, val label: String) {
    TITLE("title_asc", "Judul (A–Z)"),
    ARTIST("artist_asc", "Artis"),
    ALBUM("album_asc", "Album"),
    RECENT("recently_added", "Terbaru"),
    DURATION("duration_desc", "Durasi"),
    MOST_PLAYED("most_played", "Sering Diputar")
}

enum class EqualizerPreset(
    val id: String,
    val label: String,
    val description: String,
    val bandGainsDb: List<Int> // 5 bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz in millibels / 100
) {
    FLAT("flat", "Flat", "Respon frekuensi netral asli", listOf(0, 0, 0, 0, 0)),
    BASS_BOOST("bass_boost", "Bass Boost", "Low-end punchy & dalam", listOf(6, 4, 0, 1, 2)),
    VOCAL("vocal", "Vocal Clarity", "Vokal jernih di tengah", listOf(-2, 1, 5, 4, 1)),
    ROCK("rock", "Rock & Metal", "Gitar tajam & drum bertenaga", listOf(5, 2, -1, 3, 5)),
    ELECTRONIC("electronic", "Electronic", "Sub-bass & treble berkilau", listOf(6, 3, 0, 2, 5)),
    ACOUSTIC("acoustic", "Acoustic", "Hangat untuk instrumen akustik", listOf(2, 3, 2, 3, 2))
}

data class SignatureStatus(
    val authorName: String,
    val authorEmail: String,
    val expectedSha256: String,
    val actualSha256: String,
    val actualSha1: String,
    val subjectDn: String,
    val issuerDn: String,
    val validFrom: String,
    val validUntil: String,
    val isReleaseSignatureMatch: Boolean,
    val isDebugBuild: Boolean
)

sealed interface CollectionFilter {
    data class Album(val summary: AlbumSummary) : CollectionFilter
    data class Artist(val summary: ArtistSummary) : CollectionFilter
    data class Folder(val summary: FolderSummary) : CollectionFilter
    data class UserPlaylist(val playlist: Playlist) : CollectionFilter
    data object Favorites : CollectionFilter
    data object RecentlyPlayed : CollectionFilter
    data object MostPlayed : CollectionFilter
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}
