// ============================================================================
// QPulse Music — Playback Controller (Media3 + Rust Queue Synchronization)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.qhiran.qpulse.model.EqualizerPreset
import com.qhiran.qpulse.model.QueueState
import com.qhiran.qpulse.model.RepeatMode
import com.qhiran.qpulse.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.FLAT,
    val sleepTimerRemainingSec: Int = 0
)

class PlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onActiveIndexChanged: (Int) -> Unit,
    private val onPositionCheckpoint: (Long) -> Unit
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var suppressTransitionCallback = false

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    suspend fun connect() {
        if (mediaController != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, QPulsePlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        val ctrl = future.await()
        mediaController = ctrl

        ctrl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update {
                    it.copy(
                        isPlaying = isPlaying,
                        durationMs = ctrl.duration.coerceAtLeast(0L)
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = ctrl.duration.coerceAtLeast(0L)) }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!suppressTransitionCallback) {
                    val idx = ctrl.currentMediaItemIndex
                    if (idx >= 0) {
                        onActiveIndexChanged(idx)
                    }
                }
                _state.update {
                    it.copy(
                        positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                        durationMs = ctrl.duration.coerceAtLeast(0L)
                    )
                }
            }
        })

        startPositionTicker()
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            isPlaying = ctrl.isPlaying,
                            positionMs = pos,
                            durationMs = if (dur > 0) dur else it.durationMs
                        )
                    }
                    tickCount++
                    if (ctrl.isPlaying && tickCount % 10 == 0) {
                        onPositionCheckpoint(pos)
                    }
                }
                delay(250L)
            }
        }
    }

    fun loadQueue(queueState: QueueState, playImmediately: Boolean, seekMs: Long = 0L) {
        val ctrl = mediaController ?: return
        val items = queueState.items.map { track -> trackToMediaItem(track) }

        suppressTransitionCallback = true
        try {
            if (items.isEmpty()) {
                ctrl.stop()
                ctrl.clearMediaItems()
                _state.update { it.copy(isPlaying = false, positionMs = 0L, durationMs = 0L) }
                return
            }
            val startIdx = queueState.currentIndex.coerceIn(0, items.lastIndex)
            ctrl.setMediaItems(items, startIdx, seekMs.coerceAtLeast(0L))
            ctrl.repeatMode = mapRepeatMode(queueState.repeatMode)
            ctrl.prepare()
            if (playImmediately) {
                ctrl.play()
            }
            val activeDuration = queueState.items[startIdx].durationMs
            _state.update {
                it.copy(
                    positionMs = seekMs.coerceAtLeast(0L),
                    durationMs = activeDuration
                )
            }
        } finally {
            suppressTransitionCallback = false
        }
    }

    /**
     * Updates the media queue items around the currently playing track without interrupting
     * audio playback (used when toggling shuffle, Play Next, Add to Queue, or Reordering).
     */
    fun syncQueuePreservingPlayback(queueState: QueueState) {
        val ctrl = mediaController ?: return
        val currentPos = ctrl.currentPosition.coerceAtLeast(0L)
        val wasPlaying = ctrl.isPlaying
        val currentMediaId = ctrl.currentMediaItem?.mediaId
        val targetTrack = queueState.currentTrack

        if (targetTrack != null && currentMediaId == targetTrack.id.toString()) {
            // Keep uninterrupted playback while updating items around current position
            loadQueue(queueState, playImmediately = wasPlaying, seekMs = currentPos)
        } else {
            loadQueue(queueState, playImmediately = wasPlaying, seekMs = 0L)
        }
    }

    fun togglePlayPause() {
        val ctrl = mediaController ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
            onPositionCheckpoint(ctrl.currentPosition.coerceAtLeast(0L))
        } else {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            ctrl.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = mediaController ?: return
        val safe = positionMs.coerceAtLeast(0L)
        ctrl.seekTo(safe)
        _state.update { it.copy(positionMs = safe) }
        onPositionCheckpoint(safe)
    }

    fun jumpToIndex(index: Int) {
        val ctrl = mediaController ?: return
        if (index in 0 until ctrl.mediaItemCount) {
            suppressTransitionCallback = true
            try {
                ctrl.seekTo(index, 0L)
                ctrl.prepare()
                ctrl.play()
            } finally {
                suppressTransitionCallback = false
            }
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        mediaController?.repeatMode = mapRepeatMode(mode)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        _state.update { it.copy(equalizerPreset = preset) }
        val ctrl = mediaController ?: return
        val args = Bundle().apply {
            putString(QPulsePlaybackService.EXTRA_EQ_PRESET_ID, preset.id)
        }
        ctrl.sendCustomCommand(
            SessionCommand(QPulsePlaybackService.ACTION_SET_EQ_PRESET, Bundle.EMPTY),
            args
        )
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        val totalSec = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) {
                mediaController?.pause()
            }
        }
    }

    fun currentPositionMs(): Long = mediaController?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun release() {
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun trackToMediaItem(track: Track): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre)
        track.artworkPath?.let { artPath ->
            val artFile = File(artPath)
            if (artFile.exists()) {
                metadataBuilder.setArtworkUri(Uri.fromFile(artFile))
            }
        }
        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.fromFile(File(track.path)))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun mapRepeatMode(mode: RepeatMode): Int = when (mode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }
}
