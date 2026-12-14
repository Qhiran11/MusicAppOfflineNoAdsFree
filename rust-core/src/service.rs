// ============================================================================
// QPulse Music — Rust Core Engine (Unified Thread-Safe Application Facade)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use std::collections::HashSet;
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};
use std::time::Instant;

use crate::audio_probe;
use crate::db::Database;
use crate::error::{QPulseError, Result};
use crate::models::{
    AlbumSummary, ArtistSummary, EngineInfo, FolderSummary, LibraryStats, Playlist, QueueState,
    RepeatMode, ScanStats, SearchResults, SortOrder, Track, WaveformData,
};
use crate::queue::QueueManager;
use crate::scanner::{self, SUPPORTED_EXTENSIONS};

pub const ENGINE_NAME: &str = "QPulse Rust Core";
pub const ENGINE_VERSION: &str = env!("CARGO_PKG_VERSION");
pub const AUTHOR_NAME: &str = "Muhammad Qhiran (Qhiran11)";
pub const AUTHOR_EMAIL: &str = "muhammadqhiran@gmail.com";

static GLOBAL_ENGINE: OnceLock<Mutex<Option<QPulseEngine>>> = OnceLock::new();

fn engine_slot() -> &'static Mutex<Option<QPulseEngine>> {
    GLOBAL_ENGINE.get_or_init(|| Mutex::new(None))
}

/// Initializes the process-wide Rust Core singleton backed by SQLite + artwork cache.
pub fn init_global(db_path: PathBuf, artwork_cache_dir: PathBuf) -> Result<EngineInfo> {
    let engine = QPulseEngine::open(db_path, artwork_cache_dir)?;
    let info = engine.engine_info();
    let mut guard = engine_slot().lock().map_err(|_| QPulseError::LockPoisoned)?;
    *guard = Some(engine);
    Ok(info)
}

/// Executes a closure against the initialized global engine.
pub fn with_global<F, T>(f: F) -> Result<T>
where
    F: FnOnce(&mut QPulseEngine) -> Result<T>,
{
    let mut guard = engine_slot().lock().map_err(|_| QPulseError::LockPoisoned)?;
    let engine = guard.as_mut().ok_or(QPulseError::NotInitialized)?;
    f(engine)
}

/// Stateful, self-contained Rust core engine owning SQLite persistence,
/// parallel audio indexing, Symphonia waveform analysis, and playback queue state.
pub struct QPulseEngine {
    db: Database,
    artwork_cache_dir: PathBuf,
    queue: QueueManager,
}

impl QPulseEngine {
    pub fn open(db_path: PathBuf, artwork_cache_dir: PathBuf) -> Result<Self> {
        let db = Database::open(&db_path)?;
        std::fs::create_dir_all(&artwork_cache_dir)?;
        let queue = Self::restore_queue_from_db(&db)?;
        Ok(Self {
            db,
            artwork_cache_dir,
            queue,
        })
    }

    pub fn open_in_memory(artwork_cache_dir: PathBuf) -> Result<Self> {
        let db = Database::open_in_memory()?;
        std::fs::create_dir_all(&artwork_cache_dir)?;
        let queue = QueueManager::default();
        Ok(Self {
            db,
            artwork_cache_dir,
            queue,
        })
    }

    fn restore_queue_from_db(db: &Database) -> Result<QueueManager> {
        let ids = db.load_queue_track_ids()?;
        let current_index = db
            .get_preference("queue_current_index")?
            .and_then(|s| s.parse::<i32>().ok())
            .unwrap_or(0);
        let shuffle_enabled = db
            .get_preference("queue_shuffle")?
            .map(|s| s == "1")
            .unwrap_or(false);
        let repeat_mode = db
            .get_preference("queue_repeat_mode")?
            .map(|s| RepeatMode::from_str_lossy(&s))
            .unwrap_or(RepeatMode::Off);
        let saved_position_ms = db
            .get_preference("queue_saved_position_ms")?
            .and_then(|s| s.parse::<i64>().ok())
            .unwrap_or(0);
        let source_label = db
            .get_preference("queue_source_label")?
            .unwrap_or_else(|| "Pustaka Musik".to_string());

        Ok(QueueManager::restore(
            ids,
            current_index,
            shuffle_enabled,
            repeat_mode,
            saved_position_ms,
            source_label,
        ))
    }

    pub fn engine_info(&self) -> EngineInfo {
        EngineInfo {
            engine_name: ENGINE_NAME.to_string(),
            engine_version: ENGINE_VERSION.to_string(),
            sqlite_version: Database::sqlite_version().to_string(),
            author: AUTHOR_NAME.to_string(),
            author_email: AUTHOR_EMAIL.to_string(),
            supported_formats: SUPPORTED_EXTENSIONS
                .iter()
                .map(|s| s.to_ascii_uppercase())
                .collect(),
            parallel_threads: rayon::current_num_threads(),
        }
    }

    /// Scans local storage directories in parallel, syncs changes into SQLite + FTS5,
    /// prunes missing queue entries, and persists scan benchmark duration.
    pub fn scan_local_storage(&mut self, directories: &[String]) -> Result<ScanStats> {
        let existing = self.db.get_indexed_file_fingerprints()?;
        let mut output = scanner::scan_directories(directories, &self.artwork_cache_dir, &existing)?;

        let (added, updated, removed) = self
            .db
            .sync_scanned_tracks(&output.upserts, &output.removed_paths)?;

        output.stats.added_count = added;
        output.stats.updated_count = updated;
        output.stats.removed_count = removed;

        self.db.set_preference(
            "last_scan_duration_ms",
            &output.stats.duration_ms.to_string(),
        )?;

        if removed > 0 {
            let valid_tracks = self.db.get_all_tracks(SortOrder::TitleAsc)?;
            let valid_ids: HashSet<i64> = valid_tracks.into_iter().map(|t| t.id).collect();
            self.queue.prune_missing(|id| valid_ids.contains(&id));
            self.persist_queue()?;
        }

        Ok(output.stats)
    }

    pub fn get_all_tracks(&self, sort: SortOrder) -> Result<Vec<Track>> {
        self.db.get_all_tracks(sort)
    }

    pub fn get_track_by_id(&self, track_id: i64) -> Result<Option<Track>> {
        self.db.get_track_by_id(track_id)
    }

    pub fn get_favorites(&self) -> Result<Vec<Track>> {
        self.db.get_favorites()
    }

    pub fn toggle_favorite(&self, track_id: i64) -> Result<bool> {
        self.db.toggle_favorite(track_id)
    }

    pub fn record_play(&self, track_id: i64) -> Result<()> {
        self.db.record_track_played(track_id)
    }

    pub fn get_recently_played(&self, limit: i64) -> Result<Vec<Track>> {
        self.db.get_recently_played(limit)
    }

    pub fn get_most_played(&self, limit: i64) -> Result<Vec<Track>> {
        self.db.get_most_played(limit)
    }

    pub fn get_recently_added(&self, limit: i64) -> Result<Vec<Track>> {
        self.db.get_recently_added(limit)
    }

    pub fn get_albums(&self) -> Result<Vec<AlbumSummary>> {
        self.db.get_albums()
    }

    pub fn get_tracks_by_album(&self, album: &str) -> Result<Vec<Track>> {
        self.db.get_tracks_by_album(album)
    }

    pub fn get_artists(&self) -> Result<Vec<ArtistSummary>> {
        self.db.get_artists()
    }

    pub fn get_tracks_by_artist(&self, artist: &str) -> Result<Vec<Track>> {
        self.db.get_tracks_by_artist(artist)
    }

    pub fn get_folders(&self) -> Result<Vec<FolderSummary>> {
        self.db.get_folders()
    }

    pub fn get_tracks_by_folder(&self, folder_path: &str) -> Result<Vec<Track>> {
        self.db.get_tracks_by_folder(folder_path)
    }

    pub fn search(&self, query: &str, limit: i64) -> Result<SearchResults> {
        let started = Instant::now();
        let trimmed = query.trim();
        if trimmed.is_empty() {
            return Ok(SearchResults {
                query: String::new(),
                tracks: Vec::new(),
                albums: Vec::new(),
                artists: Vec::new(),
                query_time_us: 0,
            });
        }

        let tracks = self.db.search_tracks_fts(trimmed, limit)?;
        let q_lower = trimmed.to_ascii_lowercase();
        let albums: Vec<AlbumSummary> = self
            .db
            .get_albums()?
            .into_iter()
            .filter(|a| {
                a.album.to_ascii_lowercase().contains(&q_lower)
                    || a.artist.to_ascii_lowercase().contains(&q_lower)
            })
            .take(12)
            .collect();

        let artists: Vec<ArtistSummary> = self
            .db
            .get_artists()?
            .into_iter()
            .filter(|a| a.artist.to_ascii_lowercase().contains(&q_lower))
            .take(12)
            .collect();

        Ok(SearchResults {
            query: trimmed.to_string(),
            tracks,
            albums,
            artists,
            query_time_us: started.elapsed().as_micros() as u64,
        })
    }

    // ---- Playlists ----

    pub fn create_playlist(&self, name: &str, description: &str) -> Result<Playlist> {
        self.db.create_playlist(name, description)
    }

    pub fn rename_playlist(&self, playlist_id: i64, new_name: &str) -> Result<()> {
        self.db.rename_playlist(playlist_id, new_name)
    }

    pub fn delete_playlist(&self, playlist_id: i64) -> Result<()> {
        self.db.delete_playlist(playlist_id)
    }

    pub fn get_playlists(&self) -> Result<Vec<Playlist>> {
        self.db.get_playlists()
    }

    pub fn add_track_to_playlist(&self, playlist_id: i64, track_id: i64) -> Result<()> {
        self.db.add_track_to_playlist(playlist_id, track_id)
    }

    pub fn remove_track_from_playlist(&self, playlist_id: i64, track_id: i64) -> Result<()> {
        self.db.remove_track_from_playlist(playlist_id, track_id)
    }

    pub fn get_playlist_tracks(&self, playlist_id: i64) -> Result<Vec<Track>> {
        self.db.get_playlist_tracks(playlist_id)
    }

    // ---- Queue & Playback State ----

    pub fn get_queue_state(&self) -> Result<QueueState> {
        let items = self.db.get_tracks_by_ids(self.queue.active_ids())?;
        let current_index = if items.is_empty() {
            -1
        } else {
            self.queue
                .current_index()
                .clamp(0, (items.len() as i32) - 1)
        };
        let current_track = if current_index >= 0 {
            items.get(current_index as usize).cloned()
        } else {
            None
        };

        Ok(QueueState {
            items,
            current_index,
            current_track,
            shuffle_enabled: self.queue.shuffle_enabled(),
            repeat_mode: self.queue.repeat_mode(),
            saved_position_ms: self.queue.saved_position_ms(),
            source_label: self.queue.source_label().to_string(),
        })
    }

    pub fn set_queue(
        &mut self,
        track_ids: Vec<i64>,
        start_index: usize,
        source_label: String,
    ) -> Result<QueueState> {
        self.queue.set_queue(track_ids, start_index, source_label);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn play_next(&mut self, track_id: i64) -> Result<QueueState> {
        self.queue.play_next(track_id);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn add_to_queue(&mut self, track_id: i64) -> Result<QueueState> {
        self.queue.add_to_queue(track_id);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn move_queue_item(&mut self, from_index: usize, to_index: usize) -> Result<QueueState> {
        self.queue.move_item(from_index, to_index);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn remove_from_queue(&mut self, index: usize) -> Result<QueueState> {
        self.queue.remove_at(index);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn clear_queue(&mut self) -> Result<QueueState> {
        self.queue.clear();
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn jump_queue_index(&mut self, index: usize) -> Result<QueueState> {
        self.queue.jump_to(index);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn next_track(&mut self, manual_skip: bool) -> Result<QueueState> {
        self.queue.next_track(manual_skip);
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn prev_track(&mut self) -> Result<QueueState> {
        self.queue.prev_track();
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn toggle_shuffle(&mut self) -> Result<QueueState> {
        self.queue.toggle_shuffle();
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn cycle_repeat_mode(&mut self) -> Result<QueueState> {
        self.queue.cycle_repeat_mode();
        self.persist_queue()?;
        self.get_queue_state()
    }

    pub fn save_playback_position(&mut self, position_ms: i64) -> Result<()> {
        self.queue.set_saved_position_ms(position_ms);
        self.db
            .set_preference("queue_saved_position_ms", &position_ms.max(0).to_string())
    }

    fn persist_queue(&mut self) -> Result<()> {
        self.db.save_queue_snapshot(
            self.queue.active_ids(),
            self.queue.current_index(),
            self.queue.shuffle_enabled(),
            self.queue.repeat_mode(),
            self.queue.saved_position_ms(),
            self.queue.source_label(),
        )
    }

    // ---- Symphonia Audio Waveform & Stats ----

    pub fn analyze_waveform(&self, path: &str, bars: usize) -> Result<WaveformData> {
        audio_probe::analyze_waveform(path, bars)
    }

    pub fn get_library_stats(&self) -> Result<LibraryStats> {
        self.db.get_library_stats(ENGINE_VERSION)
    }

    pub fn set_preference(&self, key: &str, value: &str) -> Result<()> {
        self.db.set_preference(key, value)
    }

    pub fn get_preference(&self, key: &str) -> Result<Option<String>> {
        self.db.get_preference(key)
    }

    pub fn clear_artwork_cache(&self) -> Result<usize> {
        let mut removed = 0usize;
        if self.artwork_cache_dir.exists() {
            for entry in std::fs::read_dir(&self.artwork_cache_dir)? {
                let entry = entry?;
                if entry.path().is_file() && std::fs::remove_file(entry.path()).is_ok() {
                    removed += 1;
                }
            }
        }
        Ok(removed)
    }
}
