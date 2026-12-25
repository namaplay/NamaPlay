package com.namaplay.app.utils

import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import java.util.Locale

/** The catalogue's Source.type can identify a stream whose URL has no file extension. */
internal object PlaybackSupport {
    const val MAX_AUTO_RETRIES = 2

    /**
     * Round 110: sustained actual playing that earns the
     * auto-retry budget back. The counter used to reset only on
     * a manual retry tap, so two drops early in a film left a
     * later drop — after an hour of clean playback — with no
     * auto-retry at all. Resetting on STATE_READY alone would
     * let a flapping stream retry forever, so the reset needs
     * this much continuous playing.
     */
    const val AUTO_RETRY_RESET_PLAYING_MS = 30_000L

    fun shouldResetAutoRetry(
        autoRetryCount: Int,
        continuousPlayingMs: Long
    ): Boolean = autoRetryCount > 0 &&
        continuousPlayingMs >= AUTO_RETRY_RESET_PLAYING_MS

    fun mimeType(sourceType: String?): String? = when (
        sourceType?.trim()?.substringBefore(';')?.lowercase(Locale.ROOT)
    ) {
        "hls", "m3u8", "application/x-mpegurl", "application/vnd.apple.mpegurl" ->
            MimeTypes.APPLICATION_M3U8
        "dash", "mpd", "application/dash+xml" -> MimeTypes.APPLICATION_MPD
        else -> null // Let Media3 infer MP4, MKV, and other progressive formats from the URL.
    }

    /** Only transient network/server errors are worth retrying automatically. */
    fun shouldAutoRetry(errorCode: Int, httpStatus: Int?): Boolean = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_TIMEOUT,
        // Round 123: a long Live TV pause falls behind the
        // live window; re-preparing rejoins the live edge
        // (prepareMediaAgain), so this recovers by itself.
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> true
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            httpStatus == 408 || httpStatus == 429 || (httpStatus != null && httpStatus >= 500)
        else -> false // Not-found, denied, cleartext, decoding/format errors need user action.
    }
}
