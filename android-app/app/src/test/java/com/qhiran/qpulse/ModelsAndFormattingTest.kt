// ============================================================================
// QPulse Music — Android JVM Unit Tests (Models, DTO Deserialization & Formatters)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse

import com.qhiran.qpulse.model.CoreResponse
import com.qhiran.qpulse.model.QueueState
import com.qhiran.qpulse.model.RepeatMode
import com.qhiran.qpulse.model.Track
import com.qhiran.qpulse.model.formatDuration
import com.qhiran.qpulse.model.formatFileSize
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsAndFormattingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun formatDuration_formatsMinutesAndHoursAccurately() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:09", formatDuration(9_000))
        assertEquals("3:45", formatDuration(225_000))
        assertEquals("1:02:05", formatDuration(3_725_000))
    }

    @Test
    fun formatFileSize_formatsBytesKbMbGb() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("10 KB", formatFileSize(10_240))
        assertEquals("4.5 MB", formatFileSize((4.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun rustCoreQueueEnvelope_deserializesCleanly() {
        val sampleJson = """
            {
              "ok": true,
              "elapsed_us": 142,
              "data": {
                "items": [
                  {
                    "id": 7,
                    "path": "/storage/emulated/0/Music/Pulse.flac",
                    "folder_path": "/storage/emulated/0/Music",
                    "file_size": 24500000,
                    "modified_at": 1730000000,
                    "title": "Midnight Pulse",
                    "artist": "Qhiran11",
                    "album": "AMOLED Sessions",
                    "duration_ms": 214000,
                    "bitrate_kbps": 1024,
                    "sample_rate_hz": 44100,
                    "channels": 2,
                    "format": "FLAC",
                    "is_favorite": true,
                    "play_count": 5,
                    "added_at": 1730000000
                  }
                ],
                "current_index": 0,
                "shuffle_enabled": true,
                "repeat_mode": "one",
                "saved_position_ms": 12000,
                "source_label": "Semua Lagu"
              }
            }
        """.trimIndent()

        val decoded = json.decodeFromString<CoreResponse<QueueState>>(sampleJson)
        assertTrue(decoded.ok)
        assertEquals(142L, decoded.elapsedUs)
        val queue = decoded.data!!
        assertEquals(1, queue.items.size)
        assertEquals(RepeatMode.ONE, queue.repeatMode)
        assertTrue(queue.shuffleEnabled)
        val track: Track = queue.items[0]
        assertEquals("FLAC • 1024k", track.qualityBadge)
    }
}
