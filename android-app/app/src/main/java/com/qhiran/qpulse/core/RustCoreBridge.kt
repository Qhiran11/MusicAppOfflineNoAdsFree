// ============================================================================
// QPulse Music — Native JNI Bridge to `libqpulse_core.so` (Rust)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.core

import com.qhiran.qpulse.BuildConfig

object RustCoreBridge {

    @Volatile
    private var loaded: Boolean = false

    init {
        try {
            System.loadLibrary(BuildConfig.RUST_CORE_LIB)
            loaded = true
        } catch (t: Throwable) {
            loaded = false
            throw UnsatisfiedLinkError(
                "Gagal memuat native library Rust (${BuildConfig.RUST_CORE_LIB}): ${t.message}"
            )
        }
    }

    fun isLoaded(): Boolean = loaded

    external fun nativeInit(dbPath: String, artworkCacheDir: String): String
    external fun nativeEngineInfo(): String
    external fun nativeScanDirectories(directoriesJson: String): String

    external fun nativeGetAllTracks(sortOrder: String): String
    external fun nativeGetFavorites(): String
    external fun nativeToggleFavorite(trackId: Long): String
    external fun nativeRecordPlay(trackId: Long): String
    external fun nativeGetRecentlyPlayed(limit: Int): String
    external fun nativeGetMostPlayed(limit: Int): String
    external fun nativeGetRecentlyAdded(limit: Int): String

    external fun nativeGetAlbums(): String
    external fun nativeGetTracksByAlbum(album: String): String
    external fun nativeGetArtists(): String
    external fun nativeGetTracksByArtist(artist: String): String
    external fun nativeGetFolders(): String
    external fun nativeGetTracksByFolder(folderPath: String): String
    external fun nativeSearch(query: String, limit: Int): String

    external fun nativeGetPlaylists(): String
    external fun nativeCreatePlaylist(name: String, description: String): String
    external fun nativeRenamePlaylist(playlistId: Long, newName: String): String
    external fun nativeDeletePlaylist(playlistId: Long): String
    external fun nativeAddTrackToPlaylist(playlistId: Long, trackId: Long): String
    external fun nativeRemoveTrackFromPlaylist(playlistId: Long, trackId: Long): String
    external fun nativeGetPlaylistTracks(playlistId: Long): String

    external fun nativeGetQueueState(): String
    external fun nativeSetQueue(trackIds: LongArray, startIndex: Int, sourceLabel: String): String
    external fun nativePlayNext(trackId: Long): String
    external fun nativeAddToQueue(trackId: Long): String
    external fun nativeMoveQueueItem(fromIndex: Int, toIndex: Int): String
    external fun nativeRemoveFromQueue(index: Int): String
    external fun nativeClearQueue(): String
    external fun nativeJumpQueueIndex(index: Int): String
    external fun nativeNextTrack(manualSkip: Boolean): String
    external fun nativePrevTrack(): String
    external fun nativeToggleShuffle(): String
    external fun nativeCycleRepeatMode(): String
    external fun nativeSavePosition(positionMs: Long): String

    external fun nativeAnalyzeWaveform(audioPath: String, bars: Int): String
    external fun nativeGetLibraryStats(): String
    external fun nativeSetPreference(key: String, value: String): String
    external fun nativeGetPreference(key: String): String
    external fun nativeClearArtworkCache(): String
}
