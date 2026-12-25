package com.namaplay.app.utils

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import android.util.Log

/**
 * Round 112 — volume boost and night mode on the player's audio
 * session.
 *
 * Boost is a real [LoudnessEnhancer] gain (dB -> millibels).
 * Night mode is real dynamic-range compression via
 * [DynamicsProcessing] (multiband compressor + limiter, API 28+):
 * quiet dialogue is lifted and loud peaks are pulled down, which
 * is what "night mode" means on a TV. Below API 28 there is no
 * platform compressor to attach, so the caller caps the player
 * volume instead (see [nightModeUsesVolumeCap]) — the setting
 * still does something audible rather than being decorative.
 *
 * Effects attach to the ExoPlayer audio session id; when the
 * session changes (new player) the old effects are released first.
 * Every call is guarded: an OEM audio stack that refuses an effect
 * must never break playback.
 */
class PlayerAudioEffects {
    private var loudness: LoudnessEnhancer? = null
    private var dynamics: DynamicsProcessing? = null
    private var sessionId: Int = 0

    fun apply(audioSessionId: Int, boostDb: Int, nightMode: Boolean) {
        if (audioSessionId == 0) {
            release()
            return
        }
        if (audioSessionId != sessionId) {
            release()
            sessionId = audioSessionId
        }
        applyBoost(boostDb)
        applyNightMode(nightMode)
    }

    private fun applyBoost(boostDb: Int) {
        try {
            if (boostDb <= 0) {
                loudness?.enabled = false
                return
            }
            val effect = loudness ?: LoudnessEnhancer(sessionId).also { loudness = it }
            effect.setTargetGain(boostDb.coerceIn(0, 10) * 100)
            effect.enabled = true
        } catch (e: Exception) {
            Log.w(TAG, "Volume boost unavailable: ${e.javaClass.simpleName}")
            try { loudness?.release() } catch (_: Exception) { /* already gone */ }
            loudness = null
        }
    }

    private fun applyNightMode(nightMode: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        try {
            if (!nightMode) {
                dynamics?.enabled = false
                return
            }
            val effect = dynamics ?: createDynamics(sessionId).also { dynamics = it }
            effect.enabled = true
        } catch (e: Exception) {
            Log.w(TAG, "Night mode unavailable: ${e.javaClass.simpleName}")
            try { dynamics?.release() } catch (_: Exception) { /* already gone */ }
            dynamics = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamics(sessionId: Int): DynamicsProcessing {
        // One full-range compressor band + limiter: threshold low
        // enough that dialogue sits above it, ratio firm enough
        // that explosions stop jumping out, make-up gain so the
        // overall level does not just get quieter.
        val band = DynamicsProcessing.MbcBand(
            true, 20_000f, 5f, 120f, 3f, -28f, 6f, -60f, 1f, 0f, 4f
        )
        val mbc = DynamicsProcessing.Mbc(true, true, 1)
        mbc.setBand(0, band)
        val limiter = DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -9f, 0f)
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2, false, 0, true, 1, false, 0, true
        )
            .setMbcAllChannelsTo(mbc)
            .setLimiterAllChannelsTo(limiter)
            .build()
        return DynamicsProcessing(0, sessionId, config)
    }

    fun release() {
        try { loudness?.release() } catch (_: Exception) { /* already gone */ }
        try { dynamics?.release() } catch (_: Exception) { /* already gone */ }
        loudness = null
        dynamics = null
        sessionId = 0
    }

    companion object {
        private const val TAG = "PlayerAudioEffects"

        /** Pre-API-28 fallback: cap player volume in night mode. */
        fun nightModeUsesVolumeCap(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P

        const val NIGHT_VOLUME_CAP = 0.7f
    }
}
