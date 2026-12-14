# 03 — Database Schema & Persistence Design

**Engine**: SQLite 3 (Embedded via `rusqlite` bundled di dalam Rust Core)  
**Lokasi di Perangkat**: `<app_files_dir>/db/qpulse_library.db`

---

## 1. Optimasi SQLite Pragmas
Setiap koneksi yang dibuka Rust Core langsung menerapkan konfigurasi khusus penyimpanan flash mobile:
- `PRAGMA journal_mode = WAL;` — Membaca & menulis secara konkuren tanpa memblokir UI.
- `PRAGMA synchronous = NORMAL;` — Kecepatan commit tinggi dengan keamanan daya tahan data WAL.
- `PRAGMA foreign_keys = ON;` — Menjamin integritas relasional (cascade delete playlist & antrian).
- `PRAGMA temp_store = MEMORY;` — Sorting & query sementara langsung di RAM.
- `PRAGMA cache_size = -16000;` — Page cache 16 MB.
- `PRAGMA mmap_size = 67108864;` — Memory-mapped I/O hingga 64 MB untuk pembacaan indeks ultra-cepat.

## 2. Diagram Entitas & Relasi

```text
[tracks] 1 <--- * [playlist_tracks] * ---> 1 [playlists]
   |
   +--- 1:1 (trigger sync) ---> [tracks_fts] (FTS5 Virtual Table)
   +--- 1:* ------------------> [playback_queue]
   +--- 1:* ------------------> [play_history]

[app_preferences] (Key-Value persisten: EQ, tema, posisi terakhir, repeat/shuffle)
[schema_migrations] (Versi migrasi skema database)
```

## 3. Rincian Tabel

### `tracks`
Menyimpan seluruh metadata hasil pemindaian Rust `lofty` serta metrik pemutaran:
- Identitas & Fingerprint: `id`, `path` (UNIQUE), `folder_path`, `file_size`, `modified_at`
- Metadata Musik: `title`, `artist`, `album`, `album_artist`, `genre`, `track_number`, `disc_number`, `year`
- Spesifikasi Teknis Audio: `duration_ms`, `bitrate_kbps`, `sample_rate_hz`, `channels`, `format`, `artwork_path`
- Interaksi Pengguna: `is_favorite`, `play_count`, `last_played_at`, `added_at`

### `tracks_fts` (Virtual Table FTS5)
- Tokenizer: `unicode61 remove_diacritics 2` (mendukung pencarian huruf beraksen & prefix).
- Sinkronisasi otomatis melalui 3 SQL triggers (`tracks_ai`, `tracks_ad`, `tracks_au`) dengan pembobotan relevansi `bm25(tracks_fts, 4.0, 2.5, 2.0, 1.0)` (Title > Artist > Album > Genre).

### `playlists` & `playlist_tracks`
- Mendukung playlist kustom tak terbatas dengan urutan `position` eksplisit dan `ON DELETE CASCADE`.

### `playback_queue` & `play_history`
- `playback_queue` menyimpan urutan ID lagu aktif agar aplikasi melanjutkan sesi pemutaran persis dari lagu dan detik terakhir setelah ditutup.
- `play_history` secara otomatis memangkas entri lama dan menjaga 500 riwayat pemutaran terbaru agar ukuran database tetap ramping.
