// ============================================================================
// QPulse Music — Rust Core Engine (Domain Models & DTOs)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use serde::{Deserialize, Serialize};

/// Canonical audio track entity stored in SQLite and exposed to Android UI.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct Track {
    pub id: i64,
    pub path: String,
    pub folder_path: String,
    pub file_size: i64,
    pub modified_at: i64,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub album_artist: String,
    pub genre: String,
    pub track_number: i32,
    pub disc_number: i32,
    pub year: i32,
    pub duration_ms: i64,
    pub bitrate_kbps: i32,
    pub sample_rate_hz: i32,
    pub channels: i32,
    pub format: String,
    pub artwork_path: Option<String>,
    pub is_favorite: bool,
    pub play_count: i32,
    pub last_played_at: Option<i64>,
    pub added_at: i64,
}

/// New or updated track metadata produced by the parallel local storage scanner.
#[derive(Debug, Clone)]
pub struct ScannedTrack {
    pub path: String,
    pub folder_path: String,
    pub file_size: i64,
    pub modified_at: i64,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub album_artist: String,
    pub genre: String,
    pub track_number: i32,
    pub disc_number: i32,
    pub year: i32,
    pub duration_ms: i64,
    pub bitrate_kbps: i32,
    pub sample_rate_hz: i32,
    pub channels: i32,
    pub format: String,
    pub artwork_path: Option<String>,
}

/// Album grouping summary for the Albums grid.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AlbumSummary {
    pub album: String,
    pub artist: String,
    pub year: i32,
    pub track_count: i32,
    pub total_duration_ms: i64,
    pub artwork_path: Option<String>,
}

/// Artist grouping summary for the Artists tab.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ArtistSummary {
    pub artist: String,
    pub album_count: i32,
    pub track_count: i32,
    pub artwork_path: Option<String>,
}

/// Local storage folder grouping summary for offline folder browsing.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FolderSummary {
    pub folder_path: String,
    pub folder_name: String,
    pub track_count: i32,
    pub total_duration_ms: i64,
}

/// User-created playlist metadata.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Playlist {
    pub id: i64,
    pub name: String,
    pub description: String,
    pub track_count: i32,
    pub total_duration_ms: i64,
    pub cover_artwork_path: Option<String>,
    pub created_at: i64,
    pub updated_at: i64,
}

/// Sorting order supported by track queries.
#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "snake_case")]
pub enum SortOrder {
    TitleAsc,
    ArtistAsc,
    AlbumAsc,
    RecentlyAdded,
    DurationDesc,
    MostPlayed,
}

impl SortOrder {
    pub fn from_str_lossy(value: &str) -> Self {
        match value.trim().to_ascii_lowercase().as_str() {
            "artist_asc" | "artist" => Self::ArtistAsc,
            "album_asc" | "album" => Self::AlbumAsc,
            "recently_added" | "recent" => Self::RecentlyAdded,
            "duration_desc" | "duration" => Self::DurationDesc,
            "most_played" | "popular" => Self::MostPlayed,
            _ => Self::TitleAsc,
        }
    }

    pub fn sql_order_clause(self) -> &'static str {
        match self {
            Self::TitleAsc => "LOWER(title) ASC, LOWER(artist) ASC",
            Self::ArtistAsc => "LOWER(artist) ASC, LOWER(album) ASC, track_number ASC",
            Self::AlbumAsc => "LOWER(album) ASC, disc_number ASC, track_number ASC",
            Self::RecentlyAdded => "added_at DESC, id DESC",
            Self::DurationDesc => "duration_ms DESC, LOWER(title) ASC",
            Self::MostPlayed => "play_count DESC, last_played_at DESC, LOWER(title) ASC",
        }
    }
}

/// Repeat mode managed by the deterministic Rust Queue Engine.
#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "snake_case")]
pub enum RepeatMode {
    Off,
    All,
    One,
}

impl RepeatMode {
    pub fn next(self) -> Self {
        match self {
            Self::Off => Self::All,
            Self::All => Self::One,
            Self::One => Self::Off,
        }
    }

    pub fn as_str(self) -> &'static str {
        match self {
            Self::Off => "off",
            Self::All => "all",
            Self::One => "one",
        }
    }

    pub fn from_str_lossy(value: &str) -> Self {
        match value.trim().to_ascii_lowercase().as_str() {
            "all" => Self::All,
            "one" => Self::One,
            _ => Self::Off,
        }
    }
}

/// Complete snapshot of the active playback queue synced with the Android UI.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct QueueState {
    pub items: Vec<Track>,
    pub current_index: i32,
    pub current_track: Option<Track>,
    pub shuffle_enabled: bool,
    pub repeat_mode: RepeatMode,
    pub saved_position_ms: i64,
    pub source_label: String,
}

/// Benchmark telemetry produced after each Rust parallel storage scan.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ScanStats {
    pub scanned_files: usize,
    pub added_count: usize,
    pub updated_count: usize,
    pub unchanged_count: usize,
    pub removed_count: usize,
    pub failed_count: usize,
    pub artwork_extracted_count: usize,
    pub duration_ms: u64,
    pub tracks_per_second: f64,
}

/// Symphonia-decoded audio waveform envelope & exact engineering specs.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct WaveformData {
    pub path: String,
    pub peaks: Vec<f32>,
    pub codec: String,
    pub sample_rate_hz: u32,
    pub channels: u32,
    pub bits_per_sample: u32,
    pub decode_time_ms: u64,
}

/// Aggregate library statistics and engine metadata for Home & Settings screens.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct LibraryStats {
    pub total_tracks: i64,
    pub total_albums: i64,
    pub total_artists: i64,
    pub total_playlists: i64,
    pub total_favorites: i64,
    pub total_duration_ms: i64,
    pub total_size_bytes: i64,
    pub last_scan_duration_ms: i64,
    pub engine_name: String,
    pub engine_version: String,
    pub author_signature: String,
}

/// Combined instant search payload powered by SQLite FTS5.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SearchResults {
    pub query: String,
    pub tracks: Vec<Track>,
    pub albums: Vec<AlbumSummary>,
    pub artists: Vec<ArtistSummary>,
    pub query_time_us: u64,
}

/// Engine identity & cryptographic build provenance exposed to Android About screen.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct EngineInfo {
    pub engine_name: String,
    pub engine_version: String,
    pub sqlite_version: String,
    pub author: String,
    pub author_email: String,
    pub supported_formats: Vec<String>,
    pub parallel_threads: usize,
}
