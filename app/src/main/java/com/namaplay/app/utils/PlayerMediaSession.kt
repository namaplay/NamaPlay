package com.namaplay.app.utils

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.util.Log

/**
 * Round 112 — a platform [MediaSession] for the player.
 *
 * Before this the player had no media session at all: headset /
 * Bluetooth buttons, the system media controls and Android TV
 * media keys had nothing to talk to (only the activity's own key
 * handling, and only while it was focused). The session publishes
 * title + playback state/position and routes play, pause, seek
 * and next-episode commands back into the player. Unplugging
 * headphones already pauses via ExoPlayer's
 * setHandleAudioBecomingNoisy(true); the session is the missing
 * half (buttons + system UI), not a replacement for it.
 *
 * The platform session is used instead of media3-session so no
 * new dependency is needed for one activity.
 */
class PlayerMediaSession(
    context: Context,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onSeekTo: (Long) -> Unit,
    private val onNext: () -> Unit,
    private val onPrevious: () -> Unit = {},
    private val onStop: () -> Unit
) {
    private val session: MediaSession? = try {
        MediaSession(context, "NamaPlayPlayer").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = this@PlayerMediaSession.onPlay()
                override fun onPause() = this@PlayerMediaSession.onPause()
                override fun onSeekTo(pos: Long) = this@PlayerMediaSession.onSeekTo(pos)
                override fun onSkipToNext() = this@PlayerMediaSession.onNext()
                override fun onSkipToPrevious() = this@PlayerMediaSession.onPrevious()
                override fun onStop() = this@PlayerMediaSession.onStop()
            })
            @Suppress("DEPRECATION")
            setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            isActive = true
        }
    } catch (e: Exception) {
        Log.w(TAG, "MediaSession unavailable: ${e.javaClass.simpleName}")
        null
    }

    fun setTitle(title: String?, subtitle: String?, durationMs: Long) {
        val active = session ?: return
        try {
            active.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title.orEmpty())
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, subtitle.orEmpty())
                    .putLong(
                        MediaMetadata.METADATA_KEY_DURATION,
                        durationMs.coerceAtLeast(0L)
                    )
                    .build()
            )
        } catch (_: Exception) { /* metadata is best-effort */ }
    }

    fun updateState(
        playing: Boolean, positionMs: Long, speed: Float,
        hasNext: Boolean, hasPrevious: Boolean = false
    ) {
        val active = session ?: return
        try {
            // Round 119: next and previous are independent — the
            // previous action used to ride on hasNext, so on the
            // last episode the headset previous button was dead
            // even though a previous episode existed.
            val actions = mediaSessionActions(hasNext, hasPrevious)
            active.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(
                        if (playing) PlaybackState.STATE_PLAYING
                        else PlaybackState.STATE_PAUSED,
                        positionMs.coerceAtLeast(0L),
                        if (playing) speed else 0f
                    )
                    .build()
            )
        } catch (_: Exception) { /* state is best-effort */ }
    }

    fun release() {
        try {
            session?.isActive = false
            session?.release()
        } catch (_: Exception) { /* already gone */ }
    }

    companion object {
        private const val TAG = "PlayerMediaSession"
    }
}

/**
 * Transport actions published to headset / Bluetooth / system
 * media UI. Skip-to-next and skip-to-previous are gated on
 * their own episode existing, never on each other (round 119:
 * previous stayed enabled on the last episode).
 */
fun mediaSessionActions(hasNext: Boolean, hasPrevious: Boolean): Long {
    var actions = PlaybackState.ACTION_PLAY or
        PlaybackState.ACTION_PAUSE or
        PlaybackState.ACTION_PLAY_PAUSE or
        PlaybackState.ACTION_SEEK_TO or
        PlaybackState.ACTION_STOP
    if (hasNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
    if (hasPrevious) {
        actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
    }
    return actions
}
