@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.namaplay.app.data.model

import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Playback buffer presets (round 24).
 *
 * Each preset maps to a real [DefaultLoadControl] handed to the ExoPlayer
 * builder in VideoPlayerActivity, so the choice genuinely changes how much
 * video is buffered ahead, how quickly playback starts after tapping play
 * or after a stall, and how much already-played video is kept in memory
 * for short seeks back. All values are milliseconds.
 *
 * The preset is stored in [VideoPlayerSettings] (video_player_settings.json)
 * and read when the player is created, so a change takes effect from the
 * next video played — it cannot retune a player that is already running.
 *
 * Parameter notes:
 * - minBufferMs: the player tries to keep at least this much buffered
 *   while playing; playback only resumes after a stall once this much is
 *   buffered again when bufferForPlaybackAfterRebufferMs is lower.
 * - maxBufferMs: the player stops downloading ahead once this much is
 *   buffered (caps data use and memory).
 * - bufferForPlaybackMs: how much must be buffered before playback
 *   starts the first time — lower means a faster start.
 * - bufferForPlaybackAfterRebufferMs: how much must be buffered before
 *   playback resumes after a stall — lower resumes sooner, higher stalls
 *   less often.
 * - backBufferDurationMs: how much already-played video is kept, so a
 *   short seek back replays from memory instead of re-downloading.
 */
// Round 81 (item 9, backup audit): tolerant serializer like
// FontType's — an unknown preset name (a backup written by a newer
// version, a hand-edited file) decodes as DEFAULT instead of
// failing the WHOLE backup import / discarding all player settings.
@Serializable(with = BufferPresetSerializer::class)
enum class BufferPreset(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferDurationMs: Int
) {
    /** ExoPlayer's own defaults: a 50 s buffer, 2.5 s to start, 5 s after a stall. */
    DEFAULT(
        minBufferMs = 50_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        backBufferDurationMs = 0
    ),

    /** Starts sooner than Default (1.5 s) with a 30 s buffer: a middle ground. */
    BALANCED(
        minBufferMs = 30_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_000,
        backBufferDurationMs = 0
    ),

    /**
     * Large 120 s buffer and a 30 s back buffer, with a longer wait before
     * starting (5 s) and resuming (10 s), so brief dropouts ride out
     * without stopping playback.
     */
    WEAK(
        minBufferMs = 60_000,
        maxBufferMs = 120_000,
        bufferForPlaybackMs = 5_000,
        bufferForPlaybackAfterRebufferMs = 10_000,
        backBufferDurationMs = 30_000
    ),

    /** Small 15 s buffer so the player stops downloading ahead early. */
    DATA_SAVING(
        minBufferMs = 15_000,
        maxBufferMs = 15_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        backBufferDurationMs = 0
    ),

    /** Near-instant start (1 s) with a 30 s buffer, trusting the connection to refill fast. */
    HIGH_SPEED(
        minBufferMs = 15_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_500,
        backBufferDurationMs = 0
    ),

    /** Keeps 2 minutes of already-played video so short seeks back need no re-download. */
    FREQUENT_SEEKING(
        minBufferMs = 30_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        backBufferDurationMs = 120_000
    );

    /** Builds the real ExoPlayer load control for this preset. */
    fun createLoadControl(): LoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                minBufferMs,
                maxBufferMs,
                bufferForPlaybackMs,
                bufferForPlaybackAfterRebufferMs
            )
            // media3 1.4.1 names it setBackBuffer(durationMs,
            // retainFromKeyframe); false keeps the back buffer from the
            // keyframe before the current position, the usual behaviour.
            .setBackBuffer(backBufferDurationMs, false)
            .build()
}


/** Unknown persisted preset names decode as [BufferPreset.DEFAULT]. */
object BufferPresetSerializer : KSerializer<BufferPreset> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("BufferPreset", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: BufferPreset) =
        encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): BufferPreset {
        val name = decoder.decodeString().trim()
        return BufferPreset.entries.firstOrNull {
            it.name.equals(name, ignoreCase = true)
        } ?: BufferPreset.DEFAULT
    }
}
