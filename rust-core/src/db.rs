// ============================================================================
// QPulse Music — Rust Core Engine (SQLite + FTS5 Persistence Layer)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use std::collections::HashMap;
use std::path::Path;
use std::time::{SystemTime, UNIX_EPOCH};

use rusqlite::{params, Connection, OptionalExtension, Row};

use crate::error::{QPulseError, Result};
use crate::models::{
    AlbumSummary, ArtistSummary, FolderSummary, LibraryStats, Playlist, RepeatMode, ScannedTrack,
    SortOrder, Track,
};

const CURRENT_SCHEMA_VERSION: i32 = 1;

pub struct Database {
    conn: Connection,
}

impl Database {
    /// Opens (or creates) the SQLite database with aggressive performance pragmas
    /// optimized for mobile flash storage (WAL, NORMAL sync, memory temp store, FTS5).
    pub fn open<P: AsRef<Path>>(db_path: P) -> Result<Self> {
        if let Some(parent) = db_path.as_ref().parent() {
            if !parent.as_os_str().is_empty() {
                std::fs::create_dir_all(parent)?;
            }
        }
        let conn = Connection::open(db_path)?;
        let db = Self { conn };
        db.configure_pragmas()?;
        db.run_migrations()?;
        Ok(db)
    }

    /// Creates an in-memory SQLite database (ideal for automated tests).
    pub fn open_in_memory() -> Result<Self> {
        let conn = Connection::open_in_memory()?;
        let db = Self { conn };
        db.configure_pragmas()?;
        db.run_migrations()?;
        Ok(db)
    }

    pub fn sqlite_version() -> &'static str {
        rusqlite::version()
    }

    fn configure_pragmas(&self) -> Result<()> {
        self.conn.execute_batch(
            "
            PRAGMA journal_mode = WAL;
            PRAGMA synchronous = NORMAL;
            PRAGMA foreign_keys = ON;
            PRAGMA temp_store = MEMORY;
            PRAGMA cache_size = -16000;
            PRAGMA mmap_size = 67108864;
            PRAGMA busy_timeout = 5000;
            ",
        )?;
        Ok(())
    }

    fn run_migrations(&self) -> Result<()> {
        self.conn.execute_batch(
            "
            CREATE TABLE IF NOT EXISTS schema_migrations (
                version INTEGER PRIMARY KEY,
                applied_at INTEGER NOT NULL
            );
            ",
        )?;

        let current_version: i32 = self
            .conn
            .query_row(
                "SELECT COALESCE(MAX(version), 0) FROM schema_migrations",
                [],
                |row| row.get(0),
            )?;

        if current_version < 1 {
            self.apply_v1_schema()?;
        }

        if current_version < CURRENT_SCHEMA_VERSION {
            self.conn.execute(
                "INSERT OR REPLACE INTO schema_migrations (version, applied_at) VALUES (?1, ?2)",
                params![CURRENT_SCHEMA_VERSION, now_unix_ms()],
            )?;
        }

        Ok(())
    }

    fn apply_v1_schema(&self) -> Result<()> {
        self.conn.execute_batch(
            "
            CREATE TABLE IF NOT EXISTS tracks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                path TEXT NOT NULL UNIQUE,
                folder_path TEXT NOT NULL,
                file_size INTEGER NOT NULL DEFAULT 0,
                modified_at INTEGER NOT NULL DEFAULT 0,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT NOT NULL,
                album_artist TEXT NOT NULL DEFAULT '',
                genre TEXT NOT NULL DEFAULT '',
                track_number INTEGER NOT NULL DEFAULT 0,
                disc_number INTEGER NOT NULL DEFAULT 0,
                year INTEGER NOT NULL DEFAULT 0,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                bitrate_kbps INTEGER NOT NULL DEFAULT 0,
                sample_rate_hz INTEGER NOT NULL DEFAULT 0,
                channels INTEGER NOT NULL DEFAULT 2,
                format TEXT NOT NULL DEFAULT 'AUDIO',
                artwork_path TEXT,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                play_count INTEGER NOT NULL DEFAULT 0,
                last_played_at INTEGER,
                added_at INTEGER NOT NULL
            );

            CREATE INDEX IF NOT EXISTS idx_tracks_title ON tracks(LOWER(title));
            CREATE INDEX IF NOT EXISTS idx_tracks_artist ON tracks(LOWER(artist));
            CREATE INDEX IF NOT EXISTS idx_tracks_album ON tracks(LOWER(album));
            CREATE INDEX IF NOT EXISTS idx_tracks_folder ON tracks(folder_path);
            CREATE INDEX IF NOT EXISTS idx_tracks_favorite ON tracks(is_favorite) WHERE is_favorite = 1;
            CREATE INDEX IF NOT EXISTS idx_tracks_play_count ON tracks(play_count DESC);
            CREATE INDEX IF NOT EXISTS idx_tracks_last_played ON tracks(last_played_at DESC);

            -- Full-Text Search (FTS5) virtual table for instant sub-millisecond library search
            CREATE VIRTUAL TABLE IF NOT EXISTS tracks_fts USING fts5(
                title,
                artist,
                album,
                genre,
                content='tracks',
                content_rowid='id',
                tokenize='unicode61 remove_diacritics 2'
            );

            CREATE TRIGGER IF NOT EXISTS tracks_ai AFTER INSERT ON tracks BEGIN
                INSERT INTO tracks_fts(rowid, title, artist, album, genre)
                VALUES (new.id, new.title, new.artist, new.album, new.genre);
            END;

            CREATE TRIGGER IF NOT EXISTS tracks_ad AFTER DELETE ON tracks BEGIN
                INSERT INTO tracks_fts(tracks_fts, rowid, title, artist, album, genre)
                VALUES ('delete', old.id, old.title, old.artist, old.album, old.genre);
            END;

            CREATE TRIGGER IF NOT EXISTS tracks_au AFTER UPDATE ON tracks BEGIN
                INSERT INTO tracks_fts(tracks_fts, rowid, title, artist, album, genre)
                VALUES ('delete', old.id, old.title, old.artist, old.album, old.genre);
                INSERT INTO tracks_fts(rowid, title, artist, album, genre)
                VALUES (new.id, new.title, new.artist, new.album, new.genre);
            END;

            CREATE TABLE IF NOT EXISTS playlists (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                description TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            );

            CREATE TABLE IF NOT EXISTS playlist_tracks (
                playlist_id INTEGER NOT NULL,
                track_id INTEGER NOT NULL,
                position INTEGER NOT NULL,
                added_at INTEGER NOT NULL,
                PRIMARY KEY (playlist_id, track_id),
                FOREIGN KEY (playlist_id) REFERENCES playlists(id) ON DELETE CASCADE,
                FOREIGN KEY (track_id) REFERENCES tracks(id) ON DELETE CASCADE
            );

            CREATE INDEX IF NOT EXISTS idx_playlist_tracks_order
                ON playlist_tracks(playlist_id, position ASC);

            CREATE TABLE IF NOT EXISTS playback_queue (
                position INTEGER PRIMARY KEY,
                track_id INTEGER NOT NULL,
                FOREIGN KEY (track_id) REFERENCES tracks(id) ON DELETE CASCADE
            );

            CREATE TABLE IF NOT EXISTS play_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                track_id INTEGER NOT NULL,
                played_at INTEGER NOT NULL,
                FOREIGN KEY (track_id) REFERENCES tracks(id) ON DELETE CASCADE
            );

            CREATE INDEX IF NOT EXISTS idx_play_history_time ON play_history(played_at DESC);

            CREATE TABLE IF NOT EXISTS app_preferences (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );
            ",
        )?;
        Ok(())
    }

    /// Returns map of `path -> (file_size, modified_at)` for fast incremental diffing.
    pub fn get_indexed_file_fingerprints(&self) -> Result<HashMap<String, (i64, i64)>> {
        let mut stmt = self
            .conn
            .prepare("SELECT path, file_size, modified_at FROM tracks")?;
        let rows = stmt.query_map([], |row| {
            Ok((
                row.get::<_, String>(0)?,
                (row.get::<_, i64>(1)?, row.get::<_, i64>(2)?),
            ))
        })?;

        let mut map = HashMap::new();
        for item in rows {
            let (path, fp) = item?;
            map.insert(path, fp);
        }
        Ok(map)
    }

    /// Batch upserts scanned tracks and removes stale paths in a single atomic transaction.
    pub fn sync_scanned_tracks(
        &mut self,
        upserts: &[ScannedTrack],
        removed_paths: &[String],
    ) -> Result<(usize, usize, usize)> {
        let tx = self.conn.transaction()?;
        let now = now_unix_ms();
        let mut added = 0usize;
        let mut updated = 0usize;

        {
            let mut exists_stmt = tx.prepare_cached("SELECT id FROM tracks WHERE path = ?1")?;
            let mut insert_stmt = tx.prepare_cached(
                "INSERT INTO tracks (
                    path, folder_path, file_size, modified_at,
                    title, artist, album, album_artist, genre,
                    track_number, disc_number, year, duration_ms,
                    bitrate_kbps, sample_rate_hz, channels, format,
                    artwork_path, added_at
                ) VALUES (
                    ?1, ?2, ?3, ?4,
                    ?5, ?6, ?7, ?8, ?9,
                    ?10, ?11, ?12, ?13,
                    ?14, ?15, ?16, ?17,
                    ?18, ?19
                )",
            )?;
            let mut update_stmt = tx.prepare_cached(
                "UPDATE tracks SET
                    folder_path = ?2, file_size = ?3, modified_at = ?4,
                    title = ?5, artist = ?6, album = ?7, album_artist = ?8, genre = ?9,
                    track_number = ?10, disc_number = ?11, year = ?12, duration_ms = ?13,
                    bitrate_kbps = ?14, sample_rate_hz = ?15, channels = ?16, format = ?17,
                    artwork_path = ?18
                WHERE path = ?1",
            )?;

            for t in upserts {
                let existing: Option<i64> = exists_stmt
                    .query_row(params![&t.path], |r| r.get(0))
                    .optional()?;
                if existing.is_some() {
                    update_stmt.execute(params![
                        &t.path,
                        &t.folder_path,
                        t.file_size,
                        t.modified_at,
                        &t.title,
                        &t.artist,
                        &t.album,
                        &t.album_artist,
                        &t.genre,
                        t.track_number,
                        t.disc_number,
                        t.year,
                        t.duration_ms,
                        t.bitrate_kbps,
                        t.sample_rate_hz,
                        t.channels,
                        &t.format,
                        &t.artwork_path,
                    ])?;
                    updated += 1;
                } else {
                    insert_stmt.execute(params![
                        &t.path,
                        &t.folder_path,
                        t.file_size,
                        t.modified_at,
                        &t.title,
                        &t.artist,
                        &t.album,
                        &t.album_artist,
                        &t.genre,
                        t.track_number,
                        t.disc_number,
                        t.year,
                        t.duration_ms,
                        t.bitrate_kbps,
                        t.sample_rate_hz,
                        t.channels,
                        &t.format,
                        &t.artwork_path,
                        now,
                    ])?;
                    added += 1;
                }
            }
        }

        let mut removed = 0usize;
        if !removed_paths.is_empty() {
            let mut delete_stmt = tx.prepare_cached("DELETE FROM tracks WHERE path = ?1")?;
            for path in removed_paths {
                removed += delete_stmt.execute(params![path])?;
            }
        }

        tx.commit()?;
        Ok((added, updated, removed))
    }

    pub fn get_all_tracks(&self, sort: SortOrder) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks ORDER BY {}",
            TRACK_COLUMNS,
            sort.sql_order_clause()
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map([], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_track_by_id(&self, track_id: i64) -> Result<Option<Track>> {
        let sql = format!("SELECT {} FROM tracks WHERE id = ?1", TRACK_COLUMNS);
        self.conn
            .query_row(&sql, params![track_id], map_track_row)
            .optional()
            .map_err(QPulseError::from)
    }

    pub fn get_tracks_by_ids(&self, ids: &[i64]) -> Result<Vec<Track>> {
        if ids.is_empty() {
            return Ok(Vec::new());
        }
        let placeholders = vec!["?"; ids.len()].join(",");
        let sql = format!(
            "SELECT {} FROM tracks WHERE id IN ({})",
            TRACK_COLUMNS, placeholders
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let params_iter = rusqlite::params_from_iter(ids.iter());
        let rows = stmt.query_map(params_iter, map_track_row)?;
        let mut by_id: HashMap<i64, Track> = HashMap::with_capacity(ids.len());
        for row in rows {
            let track = row?;
            by_id.insert(track.id, track);
        }
        // Preserve caller-supplied ordering (crucial for queue & playlists).
        Ok(ids
            .iter()
            .filter_map(|id| by_id.get(id).cloned())
            .collect())
    }

    pub fn get_favorites(&self) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE is_favorite = 1 ORDER BY LOWER(title) ASC",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map([], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn toggle_favorite(&self, track_id: i64) -> Result<bool> {
        let affected = self.conn.execute(
            "UPDATE tracks SET is_favorite = CASE WHEN is_favorite = 1 THEN 0 ELSE 1 END WHERE id = ?1",
            params![track_id],
        )?;
        if affected == 0 {
            return Err(QPulseError::NotFound(format!("Track id {}", track_id)));
        }
        let is_fav: i32 = self.conn.query_row(
            "SELECT is_favorite FROM tracks WHERE id = ?1",
            params![track_id],
            |r| r.get(0),
        )?;
        Ok(is_fav == 1)
    }

    pub fn record_track_played(&self, track_id: i64) -> Result<()> {
        let now = now_unix_ms();
        self.conn.execute(
            "UPDATE tracks SET play_count = play_count + 1, last_played_at = ?2 WHERE id = ?1",
            params![track_id, now],
        )?;
        self.conn.execute(
            "INSERT INTO play_history (track_id, played_at) VALUES (?1, ?2)",
            params![track_id, now],
        )?;
        // Keep history lean (latest 500 plays)
        self.conn.execute(
            "DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY played_at DESC LIMIT 500)",
            [],
        )?;
        Ok(())
    }

    pub fn get_recently_played(&self, limit: i64) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE last_played_at IS NOT NULL ORDER BY last_played_at DESC LIMIT ?1",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![limit], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_most_played(&self, limit: i64) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE play_count > 0 ORDER BY play_count DESC, last_played_at DESC LIMIT ?1",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![limit], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_recently_added(&self, limit: i64) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks ORDER BY added_at DESC, id DESC LIMIT ?1",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![limit], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_albums(&self) -> Result<Vec<AlbumSummary>> {
        let mut stmt = self.conn.prepare(
            "SELECT
                album,
                COALESCE(NULLIF(album_artist, ''), artist) AS primary_artist,
                MAX(year) AS max_year,
                COUNT(*) AS track_count,
                SUM(duration_ms) AS total_duration_ms,
                MAX(artwork_path) AS artwork_path
             FROM tracks
             GROUP BY LOWER(album)
             ORDER BY LOWER(album) ASC",
        )?;
        let rows = stmt.query_map([], |row| {
            Ok(AlbumSummary {
                album: row.get(0)?,
                artist: row.get(1)?,
                year: row.get(2)?,
                track_count: row.get(3)?,
                total_duration_ms: row.get(4)?,
                artwork_path: row.get(5)?,
            })
        })?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_tracks_by_album(&self, album: &str) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE LOWER(album) = LOWER(?1) ORDER BY disc_number ASC, track_number ASC, LOWER(title) ASC",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![album], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_artists(&self) -> Result<Vec<ArtistSummary>> {
        let mut stmt = self.conn.prepare(
            "SELECT
                artist,
                COUNT(DISTINCT LOWER(album)) AS album_count,
                COUNT(*) AS track_count,
                MAX(artwork_path) AS artwork_path
             FROM tracks
             GROUP BY LOWER(artist)
             ORDER BY LOWER(artist) ASC",
        )?;
        let rows = stmt.query_map([], |row| {
            Ok(ArtistSummary {
                artist: row.get(0)?,
                album_count: row.get(1)?,
                track_count: row.get(2)?,
                artwork_path: row.get(3)?,
            })
        })?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_tracks_by_artist(&self, artist: &str) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE LOWER(artist) = LOWER(?1) ORDER BY LOWER(album) ASC, disc_number ASC, track_number ASC, LOWER(title) ASC",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![artist], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_folders(&self) -> Result<Vec<FolderSummary>> {
        let mut stmt = self.conn.prepare(
            "SELECT
                folder_path,
                COUNT(*) AS track_count,
                SUM(duration_ms) AS total_duration_ms
             FROM tracks
             GROUP BY folder_path
             ORDER BY LOWER(folder_path) ASC",
        )?;
        let rows = stmt.query_map([], |row| {
            let folder_path: String = row.get(0)?;
            let folder_name = Path::new(&folder_path)
                .file_name()
                .and_then(|s| s.to_str())
                .filter(|s| !s.is_empty())
                .unwrap_or(&folder_path)
                .to_string();
            Ok(FolderSummary {
                folder_path,
                folder_name,
                track_count: row.get(1)?,
                total_duration_ms: row.get(2)?,
            })
        })?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn get_tracks_by_folder(&self, folder_path: &str) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks WHERE folder_path = ?1 ORDER BY LOWER(title) ASC",
            TRACK_COLUMNS
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![folder_path], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    /// Ultra-fast full-text search using SQLite FTS5 prefix tokens with automatic fallback.
    pub fn search_tracks_fts(&self, raw_query: &str, limit: i64) -> Result<Vec<Track>> {
        let cleaned = sanitize_fts_query(raw_query);
        if cleaned.is_empty() {
            return Ok(Vec::new());
        }

        let sql = format!(
            "SELECT {} FROM tracks t
             INNER JOIN tracks_fts fts ON t.id = fts.rowid
             WHERE tracks_fts MATCH ?1
             ORDER BY bm25(tracks_fts, 4.0, 2.5, 2.0, 1.0), LOWER(t.title) ASC
             LIMIT ?2",
            TRACK_COLUMNS_ALIASED
        );

        let fts_result = (|| -> Result<Vec<Track>> {
            let mut stmt = self.conn.prepare(&sql)?;
            let rows = stmt.query_map(params![&cleaned, limit], map_track_row)?;
            rows.collect::<std::result::Result<Vec<_>, _>>()
                .map_err(QPulseError::from)
        })();

        match fts_result {
            Ok(tracks) if !tracks.is_empty() => Ok(tracks),
            _ => {
                // Substring fallback (e.g. searching mid-word or special characters)
                let like = format!("%{}%", raw_query.trim());
                let fallback_sql = format!(
                    "SELECT {} FROM tracks
                     WHERE title LIKE ?1 OR artist LIKE ?1 OR album LIKE ?1 OR genre LIKE ?1
                     ORDER BY LOWER(title) ASC
                     LIMIT ?2",
                    TRACK_COLUMNS
                );
                let mut stmt = self.conn.prepare(&fallback_sql)?;
                let rows = stmt.query_map(params![&like, limit], map_track_row)?;
                rows.collect::<std::result::Result<Vec<_>, _>>()
                    .map_err(QPulseError::from)
            }
        }
    }

    // ---- Playlists CRUD ----

    pub fn create_playlist(&self, name: &str, description: &str) -> Result<Playlist> {
        let trimmed = name.trim();
        if trimmed.is_empty() {
            return Err(QPulseError::InvalidInput("Playlist name cannot be empty".into()));
        }
        let now = now_unix_ms();
        self.conn.execute(
            "INSERT INTO playlists (name, description, created_at, updated_at) VALUES (?1, ?2, ?3, ?4)",
            params![trimmed, description.trim(), now, now],
        )?;
        let id = self.conn.last_insert_rowid();
        Ok(Playlist {
            id,
            name: trimmed.to_string(),
            description: description.trim().to_string(),
            track_count: 0,
            total_duration_ms: 0,
            cover_artwork_path: None,
            created_at: now,
            updated_at: now,
        })
    }

    pub fn rename_playlist(&self, playlist_id: i64, new_name: &str) -> Result<()> {
        let trimmed = new_name.trim();
        if trimmed.is_empty() {
            return Err(QPulseError::InvalidInput("Playlist name cannot be empty".into()));
        }
        let affected = self.conn.execute(
            "UPDATE playlists SET name = ?2, updated_at = ?3 WHERE id = ?1",
            params![playlist_id, trimmed, now_unix_ms()],
        )?;
        if affected == 0 {
            return Err(QPulseError::NotFound(format!("Playlist id {}", playlist_id)));
        }
        Ok(())
    }

    pub fn delete_playlist(&self, playlist_id: i64) -> Result<()> {
        self.conn
            .execute("DELETE FROM playlists WHERE id = ?1", params![playlist_id])?;
        Ok(())
    }

    pub fn get_playlists(&self) -> Result<Vec<Playlist>> {
        let mut stmt = self.conn.prepare(
            "SELECT
                p.id,
                p.name,
                p.description,
                COUNT(pt.track_id) AS track_count,
                COALESCE(SUM(t.duration_ms), 0) AS total_duration_ms,
                MAX(t.artwork_path) AS cover_artwork_path,
                p.created_at,
                p.updated_at
             FROM playlists p
             LEFT JOIN playlist_tracks pt ON p.id = pt.playlist_id
             LEFT JOIN tracks t ON pt.track_id = t.id
             GROUP BY p.id
             ORDER BY p.updated_at DESC, LOWER(p.name) ASC",
        )?;
        let rows = stmt.query_map([], |row| {
            Ok(Playlist {
                id: row.get(0)?,
                name: row.get(1)?,
                description: row.get(2)?,
                track_count: row.get(3)?,
                total_duration_ms: row.get(4)?,
                cover_artwork_path: row.get(5)?,
                created_at: row.get(6)?,
                updated_at: row.get(7)?,
            })
        })?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn add_track_to_playlist(&self, playlist_id: i64, track_id: i64) -> Result<()> {
        let next_pos: i64 = self.conn.query_row(
            "SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlist_id = ?1",
            params![playlist_id],
            |r| r.get(0),
        )?;
        let now = now_unix_ms();
        self.conn.execute(
            "INSERT OR IGNORE INTO playlist_tracks (playlist_id, track_id, position, added_at) VALUES (?1, ?2, ?3, ?4)",
            params![playlist_id, track_id, next_pos, now],
        )?;
        self.conn.execute(
            "UPDATE playlists SET updated_at = ?2 WHERE id = ?1",
            params![playlist_id, now],
        )?;
        Ok(())
    }

    pub fn remove_track_from_playlist(&self, playlist_id: i64, track_id: i64) -> Result<()> {
        self.conn.execute(
            "DELETE FROM playlist_tracks WHERE playlist_id = ?1 AND track_id = ?2",
            params![playlist_id, track_id],
        )?;
        self.conn.execute(
            "UPDATE playlists SET updated_at = ?2 WHERE id = ?1",
            params![playlist_id, now_unix_ms()],
        )?;
        Ok(())
    }

    pub fn get_playlist_tracks(&self, playlist_id: i64) -> Result<Vec<Track>> {
        let sql = format!(
            "SELECT {} FROM tracks t
             INNER JOIN playlist_tracks pt ON t.id = pt.track_id
             WHERE pt.playlist_id = ?1
             ORDER BY pt.position ASC",
            TRACK_COLUMNS_ALIASED
        );
        let mut stmt = self.conn.prepare(&sql)?;
        let rows = stmt.query_map(params![playlist_id], map_track_row)?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    // ---- Queue & Preferences Persistence ----

    pub fn save_queue_snapshot(
        &mut self,
        track_ids: &[i64],
        current_index: i32,
        shuffle_enabled: bool,
        repeat_mode: RepeatMode,
        saved_position_ms: i64,
        source_label: &str,
    ) -> Result<()> {
        let tx = self.conn.transaction()?;
        tx.execute("DELETE FROM playback_queue", [])?;
        {
            let mut stmt = tx.prepare_cached(
                "INSERT INTO playback_queue (position, track_id) VALUES (?1, ?2)",
            )?;
            for (idx, track_id) in track_ids.iter().enumerate() {
                stmt.execute(params![idx as i64, track_id])?;
            }
        }
        let prefs = [
            ("queue_current_index", current_index.to_string()),
            ("queue_shuffle", if shuffle_enabled { "1" } else { "0" }.to_string()),
            ("queue_repeat_mode", repeat_mode.as_str().to_string()),
            ("queue_saved_position_ms", saved_position_ms.to_string()),
            ("queue_source_label", source_label.to_string()),
        ];
        {
            let mut pref_stmt = tx.prepare_cached(
                "INSERT OR REPLACE INTO app_preferences (key, value) VALUES (?1, ?2)",
            )?;
            for (k, v) in prefs {
                pref_stmt.execute(params![k, v])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    pub fn load_queue_track_ids(&self) -> Result<Vec<i64>> {
        let mut stmt = self
            .conn
            .prepare("SELECT track_id FROM playback_queue ORDER BY position ASC")?;
        let rows = stmt.query_map([], |r| r.get::<_, i64>(0))?;
        rows.collect::<std::result::Result<Vec<_>, _>>()
            .map_err(QPulseError::from)
    }

    pub fn set_preference(&self, key: &str, value: &str) -> Result<()> {
        self.conn.execute(
            "INSERT OR REPLACE INTO app_preferences (key, value) VALUES (?1, ?2)",
            params![key, value],
        )?;
        Ok(())
    }

    pub fn get_preference(&self, key: &str) -> Result<Option<String>> {
        self.conn
            .query_row(
                "SELECT value FROM app_preferences WHERE key = ?1",
                params![key],
                |r| r.get(0),
            )
            .optional()
            .map_err(QPulseError::from)
    }

    pub fn get_library_stats(&self, engine_version: &str) -> Result<LibraryStats> {
        let (total_tracks, total_albums, total_artists, total_favorites, total_duration_ms, total_size_bytes): (i64, i64, i64, i64, i64, i64) =
            self.conn.query_row(
                "SELECT
                    COUNT(*),
                    COUNT(DISTINCT LOWER(album)),
                    COUNT(DISTINCT LOWER(artist)),
                    COALESCE(SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END), 0),
                    COALESCE(SUM(duration_ms), 0),
                    COALESCE(SUM(file_size), 0)
                 FROM tracks",
                [],
                |row| {
                    Ok((
                        row.get(0)?,
                        row.get(1)?,
                        row.get(2)?,
                        row.get(3)?,
                        row.get(4)?,
                        row.get(5)?,
                    ))
                },
            )?;

        let total_playlists: i64 =
            self.conn
                .query_row("SELECT COUNT(*) FROM playlists", [], |r| r.get(0))?;

        let last_scan_duration_ms = self
            .get_preference("last_scan_duration_ms")?
            .and_then(|s| s.parse::<i64>().ok())
            .unwrap_or(0);

        Ok(LibraryStats {
            total_tracks,
            total_albums,
            total_artists,
            total_playlists,
            total_favorites,
            total_duration_ms,
            total_size_bytes,
            last_scan_duration_ms,
            engine_name: "QPulse Rust Core".to_string(),
            engine_version: engine_version.to_string(),
            author_signature: "Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>".to_string(),
        })
    }
}

const TRACK_COLUMNS: &str = "id, path, folder_path, file_size, modified_at, title, artist, album, album_artist, genre, track_number, disc_number, year, duration_ms, bitrate_kbps, sample_rate_hz, channels, format, artwork_path, is_favorite, play_count, last_played_at, added_at";

const TRACK_COLUMNS_ALIASED: &str = "t.id, t.path, t.folder_path, t.file_size, t.modified_at, t.title, t.artist, t.album, t.album_artist, t.genre, t.track_number, t.disc_number, t.year, t.duration_ms, t.bitrate_kbps, t.sample_rate_hz, t.channels, t.format, t.artwork_path, t.is_favorite, t.play_count, t.last_played_at, t.added_at";

fn map_track_row(row: &Row<'_>) -> rusqlite::Result<Track> {
    Ok(Track {
        id: row.get(0)?,
        path: row.get(1)?,
        folder_path: row.get(2)?,
        file_size: row.get(3)?,
        modified_at: row.get(4)?,
        title: row.get(5)?,
        artist: row.get(6)?,
        album: row.get(7)?,
        album_artist: row.get(8)?,
        genre: row.get(9)?,
        track_number: row.get(10)?,
        disc_number: row.get(11)?,
        year: row.get(12)?,
        duration_ms: row.get(13)?,
        bitrate_kbps: row.get(14)?,
        sample_rate_hz: row.get(15)?,
        channels: row.get(16)?,
        format: row.get(17)?,
        artwork_path: row.get(18)?,
        is_favorite: row.get::<_, i32>(19)? == 1,
        play_count: row.get(20)?,
        last_played_at: row.get(21)?,
        added_at: row.get(22)?,
    })
}

/// Converts arbitrary user search input into a safe FTS5 prefix query (`tok1* tok2*`).
fn sanitize_fts_query(raw: &str) -> String {
    raw.split_whitespace()
        .filter_map(|token| {
            let clean: String = token
                .chars()
                .filter(|c| c.is_alphanumeric() || *c == '_' || *c == '-')
                .collect();
            if clean.is_empty() {
                None
            } else {
                Some(format!("\"{}\"*", clean))
            }
        })
        .collect::<Vec<_>>()
        .join(" ")
}

pub fn now_unix_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}
