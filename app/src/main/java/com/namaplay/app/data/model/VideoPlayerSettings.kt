package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class VideoPlayerSettings(
    val seekTimeSeconds: Int = 10,
    val progressColor: Int = DEFAULT_PROGRESS_COLOR,
    // Round 24 — playback buffer preset, applied to the ExoPlayer
    // DefaultLoadControl when the player is created. Older saved
    // settings without this field decode to DEFAULT.
    val bufferPreset: BufferPreset = BufferPreset.DEFAULT
) {
    companion object {
        // Older saved settings without a bar color keep the original default.
        const val DEFAULT_PROGRESS_COLOR: Int = -0x99AF5C // #FF6650A4
        val DEFAULT = VideoPlayerSettings()
    }
}
