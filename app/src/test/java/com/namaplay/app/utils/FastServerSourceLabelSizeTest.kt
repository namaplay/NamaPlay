package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.repository.withDescriptionSizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A fast-server link («سرور سریع») must show its quality and
 * its size on movie and series surfaces alike: the numeric
 * quality from the label, or reliably from the URL when the
 * label names only the server; the size from the description
 * when it matches, otherwise the exact probed size. Nothing
 * is invented when neither witness exists.
 */
class FastServerSourceLabelSizeTest {

    @Test
    fun fastServerLabelGainsReliableUrlQuality() {
        val source = Source(
            1, "(سرور سریع)", "mkv",
            "https://files.example/movie.720p.mkv"
        )
        assertEquals(
            "(سرور سریع) · ۷۲۰",
            formatSourceQualityLabel(source, "fa")
        )
        assertEquals(
            "(سرور سریع) · 720",
            formatSourceQualityLabel(source, "en")
        )
    }

    @Test
    fun fastServerLabelWithNumberUnchanged() {
        val source = Source(
            1, "720 (سرور سریع)", "mkv",
            "https://files.example/movie.1080p.mkv"
        )
        // The label's own number wins; the URL never overrides it.
        assertEquals(
            "۷۲۰ (سرور سریع)",
            formatSourceQualityLabel(source, "fa")
        )
    }

    @Test
    fun fastServerQualityNeverInvented() {
        fun label(url: String) = formatSourceQualityLabel(
            Source(1, "(سرور سریع)", "mkv", url), "fa"
        )
        assertEquals("(سرور سریع)", label("https://x/2024/movie.mkv"))
        assertEquals("(سرور سریع)", label("https://x/720/movie.mkv"))
        assertEquals(
            "(سرور سریع)",
            label("https://x/movie.mkv?quality=720p")
        )
        assertEquals(
            "(سرور سریع)",
            label("https://x/720p/movie-1080p.mkv")
        )
    }

    @Test
    fun sizelessMovieFastServerProbesExactSize() {
        val fastServer = Source(
            1, "(سرور سریع)", "mkv", "https://x/movie.720p.mkv"
        )
        val numberedFastServer = Source(
            2, "720 (سرور سریع)", "mkv", "https://x/movie.720p.mkv"
        )
        // Movie context: the case that showed no size at all.
        assertTrue(
            shouldProbeExactSize(fastServer, episodeContext = false)
        )
        assertTrue(
            shouldProbeExactSize(
                numberedFastServer, episodeContext = false
            )
        )
        // Series context keeps probing, as before.
        assertTrue(
            shouldProbeExactSize(fastServer, episodeContext = true)
        )
        // A source with its own exact size is not re-probed.
        val sized = fastServer.copy(size = 700L * 1024 * 1024)
        assertFalse(
            shouldProbeExactSize(sized, episodeContext = false)
        )
        assertFalse(
            shouldProbeExactSize(sized, episodeContext = true)
        )
    }

    @Test
    fun fastServerMatchesDescriptionSizeByQuality() {
        val description =
            "حجم:\nکیفیت 480 (400 مگابایت)\nکیفیت 720 (900 مگابایت)"
        val sources = listOf(
            Source(1, "480 زیرنویس", "mkv", "https://x/m-480.mkv"),
            Source(
                2, "720 (سرور سریع)", "mkv", "https://x/m-720.mkv"
            )
        ).withDescriptionSizes(description)
        assertEquals(
            "900 MB", CacheUtils.formatSourceSize(sources[1], "en")
        )
    }
}
