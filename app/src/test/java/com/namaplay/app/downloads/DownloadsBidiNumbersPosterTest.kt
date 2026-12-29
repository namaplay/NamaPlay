package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 103 (Worker A) — Downloads fixes from Jason's
 * screenshots: mixed fa/en numbers (LTR-isolated size/speed
 * tokens with Persian digits, percent sign side), the details
 * sheet's live speed/ETA while downloading, and poster taps
 * opening fullscreen instead of play options.
 */
class DownloadsBidiNumbersPosterTest {

    private fun item(
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        speed: Long? = null,
        eta: Long? = null
    ) = DownloadItem(
        id = "a",
        title = "Film",
        posterUrl = "https://example.com/p.jpg",
        status = status,
        progress = 0.35f,
        downloadedBytes = 0L,
        totalBytes = null,
        speedBytesPerSecond = speed,
        etaSeconds = eta,
        errorMessage = null,
        uri = null
    )

    // ---- Bidi: size / speed tokens ----

    @Test
    fun `size pair is isolated with Persian unit words in fa`() {
        // Jason's screenshot read the pair reversed bare in
        // the RTL fact column; isolated it reads in order —
        // first-strong (RTL base) for the Persian unit words,
        // LTR for English.
        assertEquals(
            "\u2068۵٫۸ مگابایت / ۱۶٫۶ مگابایت\u2069",
            downloadSizePairText("۵٫۸ مگابایت", "۱۶٫۶ مگابایت", "fa")
        )
        assertEquals(
            "\u20665.8 MB / 16.6 MB\u2069",
            downloadSizePairText("5.8 MB", "16.6 MB", "en")
        )
        // Unknown total: the single size, still isolated.
        assertEquals(
            "\u2068۵٫۸ مگابایت\u2069",
            downloadSizePairText("۵٫۸ مگابایت", null, "fa")
        )
        assertEquals(
            "\u2068۵٫۸ مگابایت\u2069",
            downloadSizePairText("۵٫۸ مگابایت", " ", "fa")
        )
        assertEquals(
            "\u2068۱٫۳ گیگابایت\u2069",
            isolatedDownloadSizeText("۱٫۳ گیگابایت", "fa")
        )
        assertEquals(
            "\u20661.3 GB\u2069",
            isolatedDownloadSizeText("1.3 GB", "en")
        )
    }

    @Test
    fun `speed token is Persian per-second in fa and slash-s in en`() {
        assertEquals(
            "\u2068۱٫۲ مگابایت بر ثانیه\u2069",
            downloadSpeedText("۱٫۲ مگابایت", "fa")
        )
        assertEquals(
            "\u20661.2 MB/s\u2069", downloadSpeedText("1.2 MB", "en")
        )
    }

    @Test
    fun `meta segments are first-strong isolated`() {
        // FSI, not LRI: the Persian status segment keeps an
        // RTL base so «۳۵٪» keeps its sign after the digits,
        // and the English segment keeps an LTR base.
        assertEquals(
            "\u2068در حال دانلود · ۳۵٪\u2069",
            joinDownloadMetaParts(
                listOf("در حال دانلود · ۳۵٪")
            )
        )
        assertEquals(
            "\u2068Downloading · 35%\u2069 · " +
                "\u2068\u20661.2 MB/s\u2069\u2069",
            joinDownloadMetaParts(
                listOf(
                    "Downloading · 35%",
                    downloadSpeedText("1.2 MB", "en")
                )
            )
        )
    }

    // ---- Percent / ETA clock ----

    @Test
    fun `percent uses Persian digits and sign in fa only`() {
        assertEquals("۳۵٪", formatDownloadPercent(35, farsi = true))
        assertEquals("۰٪", formatDownloadPercent(0, farsi = true))
        assertEquals("۱۰۰٪", formatDownloadPercent(100, farsi = true))
        assertEquals("35%", formatDownloadPercent(35, farsi = false))
        // Clamped, never a fake over-100 or negative percent.
        assertEquals("۱۰۰٪", formatDownloadPercent(140, farsi = true))
        assertEquals("0%", formatDownloadPercent(-3, farsi = false))
    }

    @Test
    fun `eta clock under and over an hour`() {
        assertEquals("0:09", formatDownloadEtaClock(9))
        assertEquals("2:30", formatDownloadEtaClock(150))
        assertEquals("59:59", formatDownloadEtaClock(3599))
        assertEquals("1:02:30", formatDownloadEtaClock(3750))
        assertEquals("0:00", formatDownloadEtaClock(-5))
    }

    // ---- Details sheet live speed/ETA ----

    @Test
    fun `live speed eta only while downloading and known`() {
        assertTrue(
            downloadShowsLiveSpeedEta(item(speed = 1_200_000L))
        )
        assertTrue(downloadShowsLiveSpeedEta(item(eta = 90L)))
        assertTrue(
            downloadShowsLiveSpeedEta(
                item(speed = 1_200_000L, eta = 90L)
            )
        )
        // Running but the engine knows neither yet: no block
        // of fake zeros.
        assertFalse(downloadShowsLiveSpeedEta(item()))
        assertFalse(
            downloadShowsLiveSpeedEta(item(speed = 0L, eta = 0L))
        )
        // Stale numbers never show once not downloading.
        for (status in DownloadStatus.entries) {
            if (status == DownloadStatus.DOWNLOADING) continue
            assertFalse(
                downloadShowsLiveSpeedEta(
                    item(status, speed = 1_200_000L, eta = 90L)
                )
            )
        }
    }

    // ---- Poster tap opens fullscreen ----

    @Test
    fun `poster tap previews only outside selection with a url`() {
        assertEquals(
            "https://example.com/p.jpg",
            downloadPosterPreviewUrl(
                " https://example.com/p.jpg ",
                selectionMode = false
            )
        )
        // Selection mode: the tap toggles the pick instead.
        assertNull(
            downloadPosterPreviewUrl(
                "https://example.com/p.jpg", selectionMode = true
            )
        )
        // No remote poster (local cache only / none): fall
        // through to the card, no fake viewer.
        assertNull(downloadPosterPreviewUrl(null, false))
        assertNull(downloadPosterPreviewUrl("", false))
        assertNull(downloadPosterPreviewUrl("  ", false))
    }
}
