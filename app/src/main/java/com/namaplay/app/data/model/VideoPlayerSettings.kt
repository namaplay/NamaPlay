package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class VideoPlayerSettings(
    // Round 119: 0 is the "field absent" sentinel for both seek
    // fields (see sanitized). An old settings file / backup that
    // carries only seekTimeSeconds = 5 (written before the
    // quick-seek field existed) must keep 5, not jump to the
    // quick-seek default 10 — and vice versa for a file carrying
    // only quickSeekSeconds. DEFAULT below carries the real 10/10.
    val seekTimeSeconds: Int = 0,
    val progressColor: Int = DEFAULT_PROGRESS_COLOR,
    // Round 24 — playback buffer preset, applied to the ExoPlayer
    // DefaultLoadControl when the player is created. Older saved
    // settings without this field decode to DEFAULT.
    val bufferPreset: BufferPreset = BufferPreset.DEFAULT,
    // Round 102: autoplay next episode (series only).
    val autoplayNextEpisode: Boolean = true,
    // Round 112: extra loudness gain in dB (0 = off), applied to
    // the player's audio session with LoudnessEnhancer.
    val volumeBoostDb: Int = 0,
    // Round 112: night mode — dynamic-range compression
    // (DynamicsProcessing on API 28+, a volume cap below that) so
    // loud scenes do not jump out at low listening volume.
    val nightMode: Boolean = false,
    // Round 112 player-controls concept (own design, persisted):
    /** Double-tap quick seek on/off and its own step (seconds). */
    val quickSeekEnabled: Boolean = true,
    val quickSeekSeconds: Int = 0,
    /**
     * Round 113: after a double-tap quick seek, show the tappable
     * back/forward seek icons (one tap on the video hides them).
     * Off = the seek happens with no icons at all.
     */
    val quickSeekShowIcons: Boolean = true,
    /** Opacity of the player controls overlay, 0.3..1. */
    val controlsOpacity: Float = 1f,
    /** Speed a long press starts at; dragging raises it to 4x. */
    val longPressSpeed: Float = 2f,
    /** Locks subtitle controls in the panel against changes. */
    val subtitleControlsLocked: Boolean = false,
    /** Subtitles rise above the footer while controls show. */
    val subtitleRiseWithControls: Boolean = true,
    /**
     * Round 113: PiP lock — while on, the PiP button in the bottom
     * bar is dimmed and disabled, so Picture-in-Picture cannot be
     * entered at all (not only locked after entering it).
     */
    val pipLockEnabled: Boolean = false,
    /**
     * Adaptive quality cap: maximum video height (480/720/1080/
     * 2160) for adaptive (multi-quality / Live TV) streams;
     * [QUALITY_CAP_AUTO] (0) = no cap. Single-quality files are
     * unaffected.
     */
    val adaptiveQualityCapHeight: Int = 0,
    /** Audio delay in ms; positive plays the sound later. */
    val audioDelayMs: Int = 0,
    /**
     * Prefer software video decoders over hardware ones (for
     * devices whose hardware decoder garbles the picture).
     * Applies from the next playback.
     */
    val preferSoftwareDecoder: Boolean = false,
    /**
     * Repeat the current video from the start instead of
     * auto-playing the next episode.
     */
    val repeatOneEnabled: Boolean = false,
    /**
     * Resume a movie/episode/download from its last watched
     * position. Off = every internal playback starts from the
     * beginning; watch history itself is still recorded and
     * kept exactly as before.
     */
    val resumeFromLastPosition: Boolean = true
) {
    /** Clamp every numeric field to the range the UI offers. */
    fun sanitized(): VideoPlayerSettings {
        // Round 118: the general seek amount and double-tap quick-seek
        // time are one user-facing amount (round 119 removed the
        // duplicate stepper; the one remaining stepper writes both
        // fields). Older builds could store different values (e.g.
        // 15s in one stepper, 5s in the other), so the icons ignored
        // the amount Jason had just changed: when BOTH fields carry
        // a real value, keep the larger stored choice and mirror it
        // to both. Round 119: a 0 field means "absent" (old file /
        // old backup from before that field existed), so the one
        // explicit value wins as-is — an old seekTimeSeconds = 5
        // stays 5 instead of becoming the other field's old
        // default 10. Neither field set = the 10s default.
        val unifiedSeekSeconds = resolveUnifiedSeekSeconds(
            seekTimeSeconds, quickSeekSeconds
        )
        val clean = copy(
            seekTimeSeconds = unifiedSeekSeconds,
            volumeBoostDb = volumeBoostDb.coerceIn(0, VOLUME_BOOST_MAX_DB),
            quickSeekSeconds = unifiedSeekSeconds,
            controlsOpacity = if (controlsOpacity.isFinite()) {
                controlsOpacity.coerceIn(CONTROLS_OPACITY_MIN, 1f)
            } else {
                1f
            },
            longPressSpeed = if (longPressSpeed.isFinite()) {
                longPressSpeed.coerceIn(LONG_PRESS_SPEED_MIN, LONG_PRESS_SPEED_MAX)
            } else {
                2f
            },
            adaptiveQualityCapHeight = adaptiveQualityCapHeight
                .takeIf { it == 0 || it == 480 || it == 720 || it == 1080 || it == 2160 }
                ?: QUALITY_CAP_AUTO,
            audioDelayMs = audioDelayMs
                .coerceIn(AUDIO_DELAY_MIN_MS, AUDIO_DELAY_MAX_MS)
        )
        return if (clean == this) this else clean
    }

    companion object {
        // Older saved settings without a bar color keep the original default.
        const val DEFAULT_PROGRESS_COLOR: Int = -0x99AF5C // #FF6650A4
        const val SEEK_MIN_SECONDS = 5
        const val SEEK_MAX_SECONDS = 60
        const val VOLUME_BOOST_MAX_DB = 10
        const val CONTROLS_OPACITY_MIN = 0.3f
        const val LONG_PRESS_SPEED_MIN = 1.25f
        const val LONG_PRESS_SPEED_MAX = 3.5f
        const val SEEK_DEFAULT_SECONDS = 10
        /** No adaptive quality cap. */
        const val QUALITY_CAP_AUTO = 0
        const val AUDIO_DELAY_MIN_MS = -10_000
        const val AUDIO_DELAY_MAX_MS = 10_000
        const val AUDIO_DELAY_STEP_MS = 250
        val DEFAULT = VideoPlayerSettings(
            seekTimeSeconds = SEEK_DEFAULT_SECONDS,
            quickSeekSeconds = SEEK_DEFAULT_SECONDS
        )

        /**
         * The one seek amount behind the two stored fields.
         * 0/absent in a field never overrides an explicit value
         * in the other; both explicit keeps the larger (round
         * 118); neither explicit is the default. Always clamped
         * to the range the stepper offers.
         */
        fun resolveUnifiedSeekSeconds(
            seekTimeSeconds: Int,
            quickSeekSeconds: Int
        ): Int {
            val explicit = listOf(seekTimeSeconds, quickSeekSeconds)
                .filter { it > 0 }
            val chosen = when {
                explicit.isEmpty() -> SEEK_DEFAULT_SECONDS
                explicit.size == 1 -> explicit.single()
                else -> explicit.max()
            }
            return chosen.coerceIn(SEEK_MIN_SECONDS, SEEK_MAX_SECONDS)
        }
    }
}
