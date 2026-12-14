// ============================================================================
// QPulse Music — Rust Core Engine (Parallel Local Storage Audio Scanner)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use std::collections::{HashMap, HashSet};
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::{Instant, UNIX_EPOCH};

use lofty::file::{AudioFile, FileType, TaggedFileExt};
use lofty::picture::MimeType;
use lofty::probe::Probe;
use lofty::tag::{Accessor, ItemKey};
use rayon::prelude::*;
use walkdir::WalkDir;

use crate::error::Result;
use crate::models::{ScanStats, ScannedTrack};

/// Audio extensions supported by QPulse Music.
pub const SUPPORTED_EXTENSIONS: &[&str] = &[
    "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma", "alac", "aiff", "aif", "wv",
];

const FOLDER_COVER_CANDIDATES: &[&str] = &[
    "cover.jpg",
    "cover.jpeg",
    "cover.png",
    "folder.jpg",
    "folder.jpeg",
    "folder.png",
    "album.jpg",
    "front.jpg",
    "artwork.jpg",
];

pub struct ScanOutput {
    pub upserts: Vec<ScannedTrack>,
    pub removed_paths: Vec<String>,
    pub stats: ScanStats,
}

/// Scans one or more local storage directories in parallel using Rayon,
/// skipping unchanged files via `(file_size, modified_at)` fingerprints,
/// extracting ID3/Vorbis/MP4/FLAC tags and deduplicated embedded album art.
pub fn scan_directories(
    roots: &[String],
    artwork_cache_dir: &Path,
    existing_fingerprints: &HashMap<String, (i64, i64)>,
) -> Result<ScanOutput> {
    let started = Instant::now();
    fs::create_dir_all(artwork_cache_dir)?;

    // Stage 1: Fast filesystem walk to discover candidate audio files.
    let mut discovered: Vec<(PathBuf, i64, i64)> = Vec::new();
    let mut seen_paths: HashSet<String> = HashSet::new();

    for root in roots {
        let root_path = Path::new(root);
        if !root_path.exists() {
            continue;
        }
        for entry in WalkDir::new(root_path)
            .follow_links(false)
            .into_iter()
            .filter_entry(|e| !is_hidden_or_system_dir(e.path()))
            .filter_map(|e| e.ok())
        {
            if !entry.file_type().is_file() {
                continue;
            }
            let path = entry.path();
            if !is_supported_audio(path) {
                continue;
            }
            let meta = match entry.metadata() {
                Ok(m) => m,
                Err(_) => continue,
            };
            let file_size = meta.len() as i64;
            // Ignore empty or tiny placeholder files (< 4 KB)
            if file_size < 4096 {
                continue;
            }
            let modified_at = meta
                .modified()
                .ok()
                .and_then(|t| t.duration_since(UNIX_EPOCH).ok())
                .map(|d| d.as_secs() as i64)
                .unwrap_or(0);

            let normalized = normalize_path(path);
            if seen_paths.insert(normalized) {
                discovered.push((path.to_path_buf(), file_size, modified_at));
            }
        }
    }

    // Stage 2: Incremental diff — only parse files that are new or modified.
    let mut to_parse: Vec<(PathBuf, i64, i64)> = Vec::new();
    let mut unchanged_count = 0usize;

    for (path, size, mtime) in discovered {
        let norm = normalize_path(&path);
        match existing_fingerprints.get(&norm) {
            Some(&(prev_size, prev_mtime)) if prev_size == size && prev_mtime == mtime => {
                unchanged_count += 1;
            }
            _ => to_parse.push((path, size, mtime)),
        }
    }

    // Detect files that were removed from local storage since the previous scan.
    let removed_paths: Vec<String> = existing_fingerprints
        .keys()
        .filter(|path| !seen_paths.contains(*path))
        .cloned()
        .collect();

    // Stage 3: Parallel metadata & artwork extraction across all CPU cores with Rayon.
    let failed_counter = AtomicUsize::new(0);
    let artwork_counter = AtomicUsize::new(0);

    let upserts: Vec<ScannedTrack> = to_parse
        .par_iter()
        .filter_map(|(path, size, mtime)| {
            match extract_metadata(path, *size, *mtime, artwork_cache_dir, &artwork_counter) {
                Some(track) => Some(track),
                None => {
                    failed_counter.fetch_add(1, Ordering::Relaxed);
                    None
                }
            }
        })
        .collect();

    let duration_ms = started.elapsed().as_millis() as u64;
    let scanned_files = seen_paths.len();
    let tracks_per_second = if duration_ms > 0 {
        (scanned_files as f64) / (duration_ms as f64 / 1000.0)
    } else {
        scanned_files as f64 * 1000.0
    };

    Ok(ScanOutput {
        stats: ScanStats {
            scanned_files,
            added_count: 0,   // Populated after DB sync
            updated_count: 0, // Populated after DB sync
            unchanged_count,
            removed_count: removed_paths.len(),
            failed_count: failed_counter.load(Ordering::Relaxed),
            artwork_extracted_count: artwork_counter.load(Ordering::Relaxed),
            duration_ms,
            tracks_per_second: (tracks_per_second * 10.0).round() / 10.0,
        },
        upserts,
        removed_paths,
    })
}

fn extract_metadata(
    path: &Path,
    file_size: i64,
    modified_at: i64,
    artwork_cache_dir: &Path,
    artwork_counter: &AtomicUsize,
) -> Option<ScannedTrack> {
    let normalized_path = normalize_path(path);
    let folder_path = path
        .parent()
        .map(normalize_path)
        .unwrap_or_default();

    let fallback_title = clean_filename_title(path);
    let ext_format = path
        .extension()
        .and_then(|e| e.to_str())
        .map(|s| s.to_ascii_uppercase())
        .unwrap_or_else(|| "AUDIO".to_string());

    let tagged = Probe::open(path).ok().and_then(|p| p.read().ok());

    let (
        title,
        artist,
        album,
        album_artist,
        genre,
        track_number,
        disc_number,
        year,
        duration_ms,
        bitrate_kbps,
        sample_rate_hz,
        channels,
        format,
        mut artwork_path,
    ) = if let Some(tf) = tagged {
        let props = tf.properties();
        let duration_ms = props.duration().as_millis() as i64;
        let bitrate_kbps = props.audio_bitrate().unwrap_or(0) as i32;
        let sample_rate_hz = props.sample_rate().unwrap_or(0) as i32;
        let channels = props.channels().unwrap_or(2) as i32;
        let format = format_from_file_type(tf.file_type(), &ext_format);

        if let Some(tag) = tf.primary_tag().or_else(|| tf.first_tag()) {
            let title = tag
                .title()
                .map(|s| s.trim().to_string())
                .filter(|s| !s.is_empty())
                .unwrap_or_else(|| fallback_title.clone());
            let artist = tag
                .artist()
                .map(|s| s.trim().to_string())
                .filter(|s| !s.is_empty())
                .unwrap_or_else(|| "Artis Tidak Diketahui".to_string());
            let album = tag
                .album()
                .map(|s| s.trim().to_string())
                .filter(|s| !s.is_empty())
                .unwrap_or_else(|| "Album Tidak Diketahui".to_string());
            let album_artist = tag
                .get_string(&ItemKey::AlbumArtist)
                .map(|s| s.trim().to_string())
                .unwrap_or_default();
            let genre = tag
                .genre()
                .map(|s| s.trim().to_string())
                .unwrap_or_default();
            let track_number = tag.track().unwrap_or(0) as i32;
            let disc_number = tag.disk().unwrap_or(0) as i32;
            let year = tag.year().unwrap_or(0) as i32;

            let art = tag.pictures().first().and_then(|pic| {
                cache_embedded_artwork(pic.data(), pic.mime_type(), artwork_cache_dir, artwork_counter)
            });

            (
                title,
                artist,
                album,
                album_artist,
                genre,
                track_number,
                disc_number,
                year,
                duration_ms,
                bitrate_kbps,
                sample_rate_hz,
                channels,
                format,
                art,
            )
        } else {
            (
                fallback_title,
                "Artis Tidak Diketahui".to_string(),
                "Album Tidak Diketahui".to_string(),
                String::new(),
                String::new(),
                0,
                0,
                0,
                duration_ms,
                bitrate_kbps,
                sample_rate_hz,
                channels,
                format,
                None,
            )
        }
    } else {
        (
            fallback_title,
            "Artis Tidak Diketahui".to_string(),
            "Album Tidak Diketahui".to_string(),
            String::new(),
            String::new(),
            0,
            0,
            0,
            0,
            0,
            0,
            2,
            ext_format,
            None,
        )
    };

    if artwork_path.is_none() {
        artwork_path = find_folder_artwork(path.parent());
    }

    Some(ScannedTrack {
        path: normalized_path,
        folder_path,
        file_size,
        modified_at,
        title,
        artist,
        album,
        album_artist,
        genre,
        track_number,
        disc_number,
        year,
        duration_ms,
        bitrate_kbps,
        sample_rate_hz,
        channels,
        format,
        artwork_path,
    })
}

/// Content-deduplicated artwork writer using fast 64-bit FNV-1a hashing.
/// Multiple tracks sharing identical embedded album art reuse the exact same file.
fn cache_embedded_artwork(
    bytes: &[u8],
    mime: Option<&MimeType>,
    cache_dir: &Path,
    counter: &AtomicUsize,
) -> Option<String> {
    if bytes.is_empty() || bytes.len() > 8 * 1024 * 1024 {
        return None;
    }
    let ext = match mime {
        Some(MimeType::Png) => "png",
        Some(MimeType::Gif) => "gif",
        Some(MimeType::Bmp) => "bmp",
        Some(MimeType::Unknown(s)) if s.contains("webp") => "webp",
        _ => "jpg",
    };
    let hash = fnv1a_64(bytes);
    let filename = format!("art_{:016x}.{}", hash, ext);
    let dest = cache_dir.join(filename);
    if !dest.exists() {
        if fs::write(&dest, bytes).is_ok() {
            counter.fetch_add(1, Ordering::Relaxed);
        } else {
            return None;
        }
    }
    Some(normalize_path(&dest))
}

fn find_folder_artwork(folder: Option<&Path>) -> Option<String> {
    let dir = folder?;
    for name in FOLDER_COVER_CANDIDATES {
        let candidate = dir.join(name);
        if candidate.is_file() {
            return Some(normalize_path(&candidate));
        }
    }
    None
}

fn is_supported_audio(path: &Path) -> bool {
    path.extension()
        .and_then(|e| e.to_str())
        .map(|ext| {
            let lower = ext.to_ascii_lowercase();
            SUPPORTED_EXTENSIONS.iter().any(|&s| s == lower)
        })
        .unwrap_or(false)
}

fn is_hidden_or_system_dir(path: &Path) -> bool {
    let name = match path.file_name().and_then(|n| n.to_str()) {
        Some(n) => n,
        None => return false,
    };
    if name.starts_with('.') {
        return true;
    }
    // Skip Android system / ringtone / notification noise directories when scanning root storage
    matches!(
        name.to_ascii_lowercase().as_str(),
        "android" | "ringtones" | "notifications" | "alarms" | "dcim" | "lost.dir"
    )
}

fn clean_filename_title(path: &Path) -> String {
    let stem = path
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or("Unknown Track")
        .trim();

    // Strip common leading track numbers like "01 - Title" or "02. Title"
    let trimmed = stem
        .trim_start_matches(|c: char| c.is_ascii_digit())
        .trim_start_matches(['.', '-', '_', ' ']);

    if trimmed.is_empty() {
        stem.to_string()
    } else {
        trimmed.replace('_', " ")
    }
}

fn format_from_file_type(ft: FileType, fallback: &str) -> String {
    match ft {
        FileType::Mpeg => "MP3".to_string(),
        FileType::Flac => "FLAC".to_string(),
        FileType::Mp4 => "M4A".to_string(),
        FileType::Opus => "OPUS".to_string(),
        FileType::Vorbis => "OGG".to_string(),
        FileType::Wav => "WAV".to_string(),
        FileType::Aiff => "AIFF".to_string(),
        FileType::Aac => "AAC".to_string(),
        FileType::WavPack => "WV".to_string(),
        _ => fallback.to_string(),
    }
}

fn fnv1a_64(data: &[u8]) -> u64 {
    let mut hash: u64 = 0xcbf29ce484222325;
    for &byte in data {
        hash ^= byte as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    hash
}

fn normalize_path(path: &Path) -> String {
    path.to_string_lossy().replace('\\', "/")
}
