// ============================================================================
// QPulse Music — Rust Core End-to-End Integration Test Suite
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use std::fs;
use std::path::{Path, PathBuf};

use qpulse_core::models::{RepeatMode, SortOrder};
use qpulse_core::QPulseEngine;

/// Generates a valid 16-bit PCM stereo WAV file with a modulated sine wave
/// so both the Lofty tag/property scanner and Symphonia waveform decoder
/// exercise real audio decoding end-to-end without external fixtures.
fn write_synthetic_wav(path: &Path, freq_hz: f32, duration_secs: f32) {
    let sample_rate: u32 = 22050;
    let num_channels: u16 = 2;
    let bits_per_sample: u16 = 16;
    let total_frames = (sample_rate as f32 * duration_secs) as u32;
    let data_bytes = total_frames * (num_channels as u32) * ((bits_per_sample / 8) as u32);
    let riff_size = 36 + data_bytes;

    let mut buf = Vec::with_capacity((44 + data_bytes) as usize);
    buf.extend_from_slice(b"RIFF");
    buf.extend_from_slice(&riff_size.to_le_bytes());
    buf.extend_from_slice(b"WAVE");
    buf.extend_from_slice(b"fmt ");
    buf.extend_from_slice(&16u32.to_le_bytes()); // PCM chunk size
    buf.extend_from_slice(&1u16.to_le_bytes()); // PCM format
    buf.extend_from_slice(&num_channels.to_le_bytes());
    buf.extend_from_slice(&sample_rate.to_le_bytes());
    let byte_rate = sample_rate * (num_channels as u32) * ((bits_per_sample / 8) as u32);
    buf.extend_from_slice(&byte_rate.to_le_bytes());
    let block_align = num_channels * (bits_per_sample / 8);
    buf.extend_from_slice(&block_align.to_le_bytes());
    buf.extend_from_slice(&bits_per_sample.to_le_bytes());
    buf.extend_from_slice(b"data");
    buf.extend_from_slice(&data_bytes.to_le_bytes());

    for i in 0..total_frames {
        let t = i as f32 / sample_rate as f32;
        let envelope = 0.35 + 0.65 * (t * 2.5).sin().abs();
        let sample = (2.0 * std::f32::consts::PI * freq_hz * t).sin() * envelope;
        let pcm = (sample * 28000.0) as i16;
        buf.extend_from_slice(&pcm.to_le_bytes());
        buf.extend_from_slice(&pcm.to_le_bytes());
    }

    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).unwrap();
    }
    fs::write(path, buf).unwrap();
}

fn temp_test_dir(name: &str) -> PathBuf {
    let dir = std::env::temp_dir().join(format!("qpulse_test_{}_{}", name, std::process::id()));
    let _ = fs::remove_dir_all(&dir);
    fs::create_dir_all(&dir).unwrap();
    dir
}

#[test]
fn full_music_engine_lifecycle_scanner_fts_queue_playlists_waveform() {
    let root = temp_test_dir("lifecycle");
    let music_dir = root.join("Music");
    let synth_dir = music_dir.join("Synthwave");
    let chill_dir = music_dir.join("LofiChill");
    let art_cache = root.join("art_cache");
    let db_path = root.join("qpulse.db");

    let track1 = synth_dir.join("01 - Midnight Pulse.wav");
    let track2 = synth_dir.join("02 - Neon Horizon.wav");
    let track3 = chill_dir.join("03 - Rainy Jakarta.wav");

    write_synthetic_wav(&track1, 440.0, 1.2);
    write_synthetic_wav(&track2, 523.25, 1.0);
    write_synthetic_wav(&track3, 330.0, 1.4);

    let mut engine = QPulseEngine::open(db_path.clone(), art_cache.clone()).unwrap();

    // 1. Initial parallel scan
    let scan1 = engine
        .scan_local_storage(&[music_dir.to_string_lossy().to_string()])
        .unwrap();
    assert_eq!(scan1.scanned_files, 3);
    assert_eq!(scan1.added_count, 3);
    assert_eq!(scan1.unchanged_count, 0);
    assert_eq!(scan1.removed_count, 0);

    // 2. Incremental re-scan must skip all 3 unchanged files
    let scan2 = engine
        .scan_local_storage(&[music_dir.to_string_lossy().to_string()])
        .unwrap();
    assert_eq!(scan2.scanned_files, 3);
    assert_eq!(scan2.added_count, 0);
    assert_eq!(scan2.unchanged_count, 3);

    // 3. Library queries & folders
    let all_tracks = engine.get_all_tracks(SortOrder::TitleAsc).unwrap();
    assert_eq!(all_tracks.len(), 3);
    assert_eq!(all_tracks[0].title, "Midnight Pulse");
    assert_eq!(all_tracks[1].title, "Neon Horizon");
    assert_eq!(all_tracks[2].title, "Rainy Jakarta");
    assert!(all_tracks[0].duration_ms >= 1000);

    let folders = engine.get_folders().unwrap();
    assert_eq!(folders.len(), 2);

    // 4. Instant FTS5 search
    let search = engine.search("Neon", 20).unwrap();
    assert_eq!(search.tracks.len(), 1);
    assert_eq!(search.tracks[0].title, "Neon Horizon");

    // 5. Favorites & Play History
    let first_id = all_tracks[0].id;
    let second_id = all_tracks[1].id;
    let third_id = all_tracks[2].id;

    assert!(engine.toggle_favorite(first_id).unwrap());
    assert_eq!(engine.get_favorites().unwrap().len(), 1);
    engine.record_play(first_id).unwrap();
    engine.record_play(first_id).unwrap();
    engine.record_play(second_id).unwrap();
    let most_played = engine.get_most_played(5).unwrap();
    assert_eq!(most_played[0].id, first_id);
    assert_eq!(most_played[0].play_count, 2);

    // 6. Playlists CRUD
    let pl = engine
        .create_playlist("Night Drive", "Late night coding beats")
        .unwrap();
    engine.add_track_to_playlist(pl.id, first_id).unwrap();
    engine.add_track_to_playlist(pl.id, third_id).unwrap();
    let pl_tracks = engine.get_playlist_tracks(pl.id).unwrap();
    assert_eq!(pl_tracks.len(), 2);
    assert_eq!(pl_tracks[0].id, first_id);
    assert_eq!(pl_tracks[1].id, third_id);

    engine.rename_playlist(pl.id, "Midnight Coding").unwrap();
    assert_eq!(engine.get_playlists().unwrap()[0].name, "Midnight Coding");

    // 7. Queue state machine: set, next/prev, play-next, move, shuffle/restore, repeat, persistence
    let q = engine
        .set_queue(vec![first_id, second_id, third_id], 0, "Semua Lagu".into())
        .unwrap();
    assert_eq!(q.current_index, 0);
    assert_eq!(q.current_track.as_ref().unwrap().id, first_id);

    let q_next = engine.next_track(true).unwrap();
    assert_eq!(q_next.current_index, 1);
    assert_eq!(q_next.current_track.as_ref().unwrap().id, second_id);

    let q_moved = engine.move_queue_item(2, 0).unwrap();
    assert_eq!(q_moved.items[0].id, third_id);
    assert_eq!(q_moved.current_index, 2); // Locked onto second_id!

    let q_shuf = engine.toggle_shuffle().unwrap();
    assert!(q_shuf.shuffle_enabled);
    assert_eq!(q_shuf.current_index, 0);
    assert_eq!(q_shuf.current_track.as_ref().unwrap().id, second_id);

    let q_unshuf = engine.toggle_shuffle().unwrap();
    assert!(!q_unshuf.shuffle_enabled);
    assert_eq!(q_unshuf.current_track.as_ref().unwrap().id, second_id);

    let q_rep1 = engine.cycle_repeat_mode().unwrap();
    assert_eq!(q_rep1.repeat_mode, RepeatMode::All);
    let q_rep2 = engine.cycle_repeat_mode().unwrap();
    assert_eq!(q_rep2.repeat_mode, RepeatMode::One);

    engine.save_playback_position(42_500).unwrap();

    // Reopen engine from disk to verify full SQLite persistence of queue & position!
    drop(engine);
    let mut reopened = QPulseEngine::open(db_path.clone(), art_cache.clone()).unwrap();
    let restored = reopened.get_queue_state().unwrap();
    assert_eq!(restored.items.len(), 3);
    assert_eq!(restored.saved_position_ms, 42_500);
    assert_eq!(restored.repeat_mode, RepeatMode::One);

    // 8. Symphonia pure-Rust waveform peak extraction
    let wf = reopened
        .analyze_waveform(&track1.to_string_lossy(), 48)
        .unwrap();
    assert_eq!(wf.peaks.len(), 48);
    assert_eq!(wf.sample_rate_hz, 22050);
    assert_eq!(wf.channels, 2);
    assert!(wf.peaks.iter().all(|&p| (0.10..=1.0).contains(&p)));

    // 9. Deleted file pruning on rescan
    fs::remove_file(&track2).unwrap();
    let scan3 = reopened
        .scan_local_storage(&[music_dir.to_string_lossy().to_string()])
        .unwrap();
    assert_eq!(scan3.removed_count, 1);
    assert_eq!(reopened.get_all_tracks(SortOrder::TitleAsc).unwrap().len(), 2);

    // 10. Library stats & Author digital signature metadata
    let stats = reopened.get_library_stats().unwrap();
    assert_eq!(stats.total_tracks, 2);
    assert_eq!(stats.total_favorites, 1);
    assert!(stats.author_signature.contains("Muhammad Qhiran"));

    let _ = fs::remove_dir_all(&root);
}
