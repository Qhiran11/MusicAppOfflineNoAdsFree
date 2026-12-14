// ============================================================================
// QPulse Music — Rust Core Engine (Panic-Safe Android JNI Bridge)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
//
// Maps Kotlin external declarations in `com.qhiran.qpulse.core.RustCoreBridge`
// directly onto the Rust QPulseEngine with structured JSON responses.
// ============================================================================

#![cfg(target_os = "android")]

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;
use std::time::Instant;

use jni::objects::{JClass, JLongArray, JString};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_TRUE};
use jni::JNIEnv;
use serde::Serialize;

use crate::error::CoreResponse;
use crate::models::SortOrder;
use crate::service;

fn init_android_logging() {
    android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("QPulseRustCore"),
    );
}

fn read_jstring(env: &mut JNIEnv, input: JString) -> std::result::Result<String, String> {
    env.get_string(&input)
        .map(|s| s.into())
        .map_err(|e| format!("Failed reading JNI string: {}", e))
}

fn to_jstring(env: &mut JNIEnv, text: &str) -> jstring {
    match env.new_string(text) {
        Ok(js) => js.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn respond<T, F>(env: &mut JNIEnv, op: F) -> jstring
where
    T: Serialize,
    F: FnOnce() -> crate::error::Result<T>,
{
    let started = Instant::now();
    let json = match catch_unwind(AssertUnwindSafe(op)) {
        Ok(Ok(value)) => CoreResponse::success(value, started.elapsed().as_micros() as u64),
        Ok(Err(err)) => {
            log::error!("QPulseCore error: {}", err);
            CoreResponse::<()>::failure(err, started.elapsed().as_micros() as u64)
        }
        Err(_) => {
            log::error!("QPulseCore caught unexpected panic across JNI boundary");
            CoreResponse::<()>::failure("Internal native engine panic", started.elapsed().as_micros() as u64)
        }
    };
    to_jstring(env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    db_path: JString,
    artwork_cache_dir: JString,
) -> jstring {
    init_android_logging();
    let db = match read_jstring(&mut env, db_path) {
        Ok(s) => PathBuf::from(s),
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    let art = match read_jstring(&mut env, artwork_cache_dir) {
        Ok(s) => PathBuf::from(s),
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || service::init_global(db, art))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeEngineInfo(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| Ok(e.engine_info())))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeScanDirectories(
    mut env: JNIEnv,
    _class: JClass,
    directories_json: JString,
) -> jstring {
    let raw = match read_jstring(&mut env, directories_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        let dirs: Vec<String> = serde_json::from_str(&raw)?;
        service::with_global(|e| e.scan_local_storage(&dirs))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetAllTracks(
    mut env: JNIEnv,
    _class: JClass,
    sort_order: JString,
) -> jstring {
    let sort_str = read_jstring(&mut env, sort_order).unwrap_or_default();
    let sort = SortOrder::from_str_lossy(&sort_str);
    respond(&mut env, || service::with_global(|e| e.get_all_tracks(sort)))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetFavorites(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_favorites()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeToggleFavorite(
    mut env: JNIEnv,
    _class: JClass,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.toggle_favorite(track_id))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeRecordPlay(
    mut env: JNIEnv,
    _class: JClass,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.record_play(track_id)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetRecentlyPlayed(
    mut env: JNIEnv,
    _class: JClass,
    limit: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.get_recently_played(limit as i64))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetMostPlayed(
    mut env: JNIEnv,
    _class: JClass,
    limit: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.get_most_played(limit as i64))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetRecentlyAdded(
    mut env: JNIEnv,
    _class: JClass,
    limit: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.get_recently_added(limit as i64))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetAlbums(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_albums()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetTracksByAlbum(
    mut env: JNIEnv,
    _class: JClass,
    album: JString,
) -> jstring {
    let album_name = match read_jstring(&mut env, album) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| e.get_tracks_by_album(&album_name))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetArtists(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_artists()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetTracksByArtist(
    mut env: JNIEnv,
    _class: JClass,
    artist: JString,
) -> jstring {
    let artist_name = match read_jstring(&mut env, artist) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| e.get_tracks_by_artist(&artist_name))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetFolders(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_folders()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetTracksByFolder(
    mut env: JNIEnv,
    _class: JClass,
    folder_path: JString,
) -> jstring {
    let folder = match read_jstring(&mut env, folder_path) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| e.get_tracks_by_folder(&folder))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeSearch(
    mut env: JNIEnv,
    _class: JClass,
    query: JString,
    limit: jint,
) -> jstring {
    let q = read_jstring(&mut env, query).unwrap_or_default();
    respond(&mut env, || {
        service::with_global(|e| e.search(&q, limit as i64))
    })
}

// ---- Playlists ----

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetPlaylists(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_playlists()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeCreatePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    name: JString,
    description: JString,
) -> jstring {
    let n = match read_jstring(&mut env, name) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    let d = read_jstring(&mut env, description).unwrap_or_default();
    respond(&mut env, || {
        service::with_global(|e| e.create_playlist(&n, &d))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeRenamePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_id: jlong,
    new_name: JString,
) -> jstring {
    let n = match read_jstring(&mut env, new_name) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| {
            e.rename_playlist(playlist_id, &n)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeDeletePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.delete_playlist(playlist_id)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeAddTrackToPlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_id: jlong,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.add_track_to_playlist(playlist_id, track_id)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeRemoveTrackFromPlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_id: jlong,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.remove_track_from_playlist(playlist_id, track_id)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetPlaylistTracks(
    mut env: JNIEnv,
    _class: JClass,
    playlist_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.get_playlist_tracks(playlist_id))
    })
}

// ---- Queue ----

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetQueueState(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_queue_state()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeSetQueue(
    mut env: JNIEnv,
    _class: JClass,
    track_ids: JLongArray,
    start_index: jint,
    source_label: JString,
) -> jstring {
    let label = read_jstring(&mut env, source_label).unwrap_or_default();
    let len = match env.get_array_length(&track_ids) {
        Ok(l) => l as usize,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    let mut ids = vec![0i64; len];
    if len > 0 {
        if let Err(e) = env.get_long_array_region(&track_ids, 0, &mut ids) {
            return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0));
        }
    }
    respond(&mut env, || {
        service::with_global(|e| e.set_queue(ids, start_index.max(0) as usize, label))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativePlayNext(
    mut env: JNIEnv,
    _class: JClass,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.play_next(track_id))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeAddToQueue(
    mut env: JNIEnv,
    _class: JClass,
    track_id: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.add_to_queue(track_id))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeMoveQueueItem(
    mut env: JNIEnv,
    _class: JClass,
    from_index: jint,
    to_index: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.move_queue_item(from_index.max(0) as usize, to_index.max(0) as usize)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeRemoveFromQueue(
    mut env: JNIEnv,
    _class: JClass,
    index: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.remove_from_queue(index.max(0) as usize))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeClearQueue(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.clear_queue()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeJumpQueueIndex(
    mut env: JNIEnv,
    _class: JClass,
    index: jint,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.jump_queue_index(index.max(0) as usize))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeNextTrack(
    mut env: JNIEnv,
    _class: JClass,
    manual_skip: jboolean,
) -> jstring {
    let manual = manual_skip == JNI_TRUE;
    respond(&mut env, || {
        service::with_global(|e| e.next_track(manual))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativePrevTrack(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.prev_track()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeToggleShuffle(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.toggle_shuffle()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeCycleRepeatMode(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.cycle_repeat_mode())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeSavePosition(
    mut env: JNIEnv,
    _class: JClass,
    position_ms: jlong,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| {
            e.save_playback_position(position_ms)?;
            Ok(true)
        })
    })
}

// ---- Waveform, Telemetry, Preferences ----

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeAnalyzeWaveform(
    mut env: JNIEnv,
    _class: JClass,
    audio_path: JString,
    bars: jint,
) -> jstring {
    let path = match read_jstring(&mut env, audio_path) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| e.analyze_waveform(&path, bars.clamp(16, 128) as usize))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetLibraryStats(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || service::with_global(|e| e.get_library_stats()))
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeSetPreference(
    mut env: JNIEnv,
    _class: JClass,
    key: JString,
    value: JString,
) -> jstring {
    let k = match read_jstring(&mut env, key) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    let v = read_jstring(&mut env, value).unwrap_or_default();
    respond(&mut env, || {
        service::with_global(|e| {
            e.set_preference(&k, &v)?;
            Ok(true)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeGetPreference(
    mut env: JNIEnv,
    _class: JClass,
    key: JString,
) -> jstring {
    let k = match read_jstring(&mut env, key) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, &CoreResponse::<()>::failure(e, 0)),
    };
    respond(&mut env, || {
        service::with_global(|e| e.get_preference(&k))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_qhiran_qpulse_core_RustCoreBridge_nativeClearArtworkCache(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    respond(&mut env, || {
        service::with_global(|e| e.clear_artwork_cache())
    })
}
