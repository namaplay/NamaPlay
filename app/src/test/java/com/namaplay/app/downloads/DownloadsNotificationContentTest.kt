package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 104 (Worker B) — Jason: after a download starts the
 * notification showed only a percent. Root cause: speed/ETA
 * were appended to ONE collapsed content line with no
 * expanded BigText form, no downloaded/total size and no
 * sub-text, so the percent was all that survived OneUI's
 * collapsed row. These tests pin the rich content (title,
 * percent, size, speed, ETA, state actions), the paused /
 * finished / failed forms, and the 1s refresh throttle.
 */
class DownloadsNotificationContentTest {

    private val enLabels = DownloadNotificationLabels(
        downloading = "Downloading…",
        queued = "Waiting to download…",
        waitingForNetwork = "Waiting for network",
        paused = "Download paused",
        completed = "Download completed",
        failed = "Download failed",
        eta = { "ETA $it" },
        multiple = { "$it downloads" }
    )

    private val faLabels = DownloadNotificationLabels(
        downloading = "در حال دانلود…",
        queued = "در انتظار دانلود…",
        waitingForNetwork = "در انتظار شبکه",
        paused = "دانلود متوقف شد",
        completed = "دانلود کامل شد",
        failed = "دانلود ناموفق بود",
        eta = { "زمان باقی‌مانده: $it" },
        multiple = { "$it دانلود" }
    )

    private fun record(
        id: String = "dl-1",
        title: String = "Movie 2026",
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        downloadedBytes: Long = 35L * 1024 * 1024,
        totalBytes: Long = 100L * 1024 * 1024,
        speedBytesPerSec: Long = 1_258_291L, // 1.2 MB/s
        etaSeconds: Long = 150L,
        waitingForNetwork: Boolean = false,
        errorMessage: String? = null,
        outputPath: String? = null,
        outputSizeBytes: Long = 0L
    ) = DownloadRecord(
        id = id,
        title = title,
        url = "https://example.com/movie.mp4",
        fileName = "movie.mp4",
        mimeType = "video/mp4",
        status = status,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        etaSeconds = etaSeconds,
        waitingForNetwork = waitingForNetwork,
        errorMessage = errorMessage,
        outputPath = outputPath,
        outputSizeBytes = outputSizeBytes
    )

    @Test
    fun `downloading fa shows percent size speed eta and actions`() {
        val content = downloadNotificationContent(
            listOf(record()), "fa", faLabels
        )!!
        assertEquals("Movie 2026", content.title)
        assertEquals(35, content.percent)
        assertFalse(content.indeterminate)
        // Collapsed: percent · downloaded/total · speed, Persian
        // digits and units, size/speed tokens first-strong
        // isolated (U+2068) so the Persian token keeps an RTL
        // base — never LTR-isolated (U+2066), which would flip
        // the Persian unit ahead of its number.
        assertTrue(content.collapsedText.contains("۳۵٪"))
        assertTrue(content.collapsedText.contains("۳۵ مگابایت / ۱۰۰ مگابایت"))
        assertTrue(content.collapsedText.contains("۱٫۲ مگابایت بر ثانیه"))
        assertTrue(content.collapsedText.contains('\u2068'))
        assertFalse(content.collapsedText.contains('\u2066'))
        // Sub-text carries the ETA alone (round 105: status +
        // ETA together truncated the ETA in the header slot;
        // the status moved to the expanded text only).
        assertFalse(content.subText!!.contains("در حال دانلود"))
        assertTrue(content.subText!!.contains("زمان باقی‌مانده:"))
        assertTrue(content.subText!!.contains("۲:۳۰"))
        assertTrue(content.expandedText.contains("در حال دانلود"))
        // Expanded: status+percent / size / speed+ETA lines.
        val lines = content.expandedText.lines()
        assertEquals(3, lines.size)
        assertTrue(lines[0].contains("۳۵٪"))
        assertTrue(lines[1].contains("۳۵ مگابایت / ۱۰۰ مگابایت"))
        assertTrue(lines[2].contains("۱٫۲ مگابایت بر ثانیه"))
        assertTrue(lines[2].contains("۲:۳۰"))
        assertEquals(
            listOf(
                DownloadNotificationActionKind.PAUSE,
                DownloadNotificationActionKind.CANCEL
            ),
            content.actions
        )
    }

    @Test
    fun `downloading en uses latin digits and percent sign`() {
        val content = downloadNotificationContent(
            listOf(record()), "en", enLabels
        )!!
        assertEquals("Movie 2026", content.title)
        assertTrue(content.collapsedText.contains("35%"))
        assertTrue(content.collapsedText.contains("35 MB / 100 MB"))
        assertTrue(content.collapsedText.contains("1.2 MB/s"))
        assertTrue(content.subText!!.contains("ETA"))
        assertTrue(content.subText!!.contains("2:30"))
    }

    @Test
    fun `unknown total is indeterminate with single size`() {
        val content = downloadNotificationContent(
            listOf(record(totalBytes = -1L, etaSeconds = -1L)),
            "en", enLabels
        )!!
        assertNull(content.percent)
        assertTrue(content.indeterminate)
        assertTrue(content.collapsedText.contains("35 MB"))
        assertFalse(content.collapsedText.contains("35 MB /"))
        assertFalse(content.subText!!.contains("ETA"))
    }

    @Test
    fun `queued waiting for network shows status not zero size`() {
        val content = downloadNotificationContent(
            listOf(
                record(
                    status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L,
                    waitingForNetwork = true
                )
            ),
            "fa", faLabels
        )!!
        assertEquals("در انتظار شبکه", content.collapsedText)
        assertNull(content.percent)
        assertFalse(content.indeterminate)
        // Round 110: a waiting download also offers Resume
        // (the explicit start-now past the network gate),
        // ahead of Pause/Cancel.
        assertEquals(
            listOf(
                DownloadNotificationActionKind.RESUME,
                DownloadNotificationActionKind.PAUSE,
                DownloadNotificationActionKind.CANCEL
            ),
            content.actions
        )
    }

    @Test
    fun `multiple active downloads counted in expanded text`() {
        val content = downloadNotificationContent(
            listOf(
                record(id = "a"),
                record(id = "b", status = DownloadStatus.QUEUED)
            ),
            "en", enLabels
        )!!
        assertEquals("a", content.recordId)
        assertTrue(content.expandedText.contains("2 downloads"))
    }

    @Test
    fun `no active download means no progress content`() {
        assertNull(
            downloadNotificationContent(
                listOf(record(status = DownloadStatus.PAUSED)),
                "en", enLabels
            )
        )
        assertNull(downloadNotificationContent(emptyList(), "en", enLabels))
    }

    @Test
    fun `paused content offers resume and cancel with size`() {
        val content = downloadPausedNotificationContent(
            record(
                status = DownloadStatus.PAUSED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L
            ),
            "fa", faLabels
        )
        assertEquals(35, content.percent)
        // Round 106 tidy: status in the header sub-text
        // only, collapsed is percent · size.
        assertEquals("دانلود متوقف شد", content.subText)
        assertFalse(content.collapsedText.contains("دانلود متوقف شد"))
        assertTrue(content.collapsedText.contains("۳۵٪"))
        assertTrue(content.collapsedText.contains("۳۵ مگابایت / ۱۰۰ مگابایت"))
        assertEquals(
            listOf(
                DownloadNotificationActionKind.RESUME,
                DownloadNotificationActionKind.CANCEL
            ),
            content.actions
        )
    }

    @Test
    fun `completed content carries final size and save path`() {
        val content = downloadFinishedNotificationContent(
            record(
                status = DownloadStatus.COMPLETED,
                downloadedBytes = 100L * 1024 * 1024,
                outputPath = "Download/NamaPlay/movie.mp4",
                outputSizeBytes = 100L * 1024 * 1024
            ),
            "en", enLabels
        )
        assertEquals(100, content.percent)
        // Round 106 tidy: status header-only, size collapsed,
        // full status line expanded.
        assertEquals("Download completed", content.subText)
        assertFalse(content.collapsedText.contains("Download completed"))
        assertTrue(content.expandedText.contains("Download completed"))
        assertTrue(content.collapsedText.contains("100 MB"))
        assertTrue(
            content.expandedText.contains("Download/NamaPlay/movie.mp4")
        )
        assertTrue(content.actions.isEmpty())
    }

    @Test
    fun `failed content carries reason progress and resume`() {
        val content = downloadFinishedNotificationContent(
            record(
                status = DownloadStatus.FAILED,
                errorMessage = "HTTP 503"
            ),
            "fa", faLabels
        )
        assertEquals("دانلود ناموفق بود", content.subText)
        assertFalse(content.collapsedText.contains("دانلود ناموفق بود"))
        assertTrue(content.expandedText.contains("دانلود ناموفق بود"))
        assertTrue(content.collapsedText.contains("HTTP 503"))
        assertTrue(content.expandedText.contains("۳۵ مگابایت / ۱۰۰ مگابایت"))
        assertEquals(
            listOf(DownloadNotificationActionKind.RESUME),
            content.actions
        )
    }

    @Test
    fun `progress churn throttled to 500ms key change immediate`() {
        val key = "dl-1:DOWNLOADING:1"
        // Same key inside the interval: throttled.
        assertFalse(
            shouldRefreshDownloadNotification(1_000L, 1_499L, key, key)
        )
        // Same key at/after the interval: refresh.
        assertTrue(
            shouldRefreshDownloadNotification(1_000L, 1_500L, key, key)
        )
        // Status/current change: immediate even inside interval.
        assertTrue(
            shouldRefreshDownloadNotification(
                1_000L, 1_100L, key, "dl-1:QUEUED:1"
            )
        )
        assertTrue(
            shouldRefreshDownloadNotification(1_000L, 1_100L, null, key)
        )
    }

    @Test
    fun `refresh key ignores percent but tracks status and count`() {
        val a = downloadNotificationRefreshKey(listOf(record()))
        val b = downloadNotificationRefreshKey(
            listOf(record(downloadedBytes = 60L * 1024 * 1024))
        )
        assertEquals(a, b)
        assertNotEquals(
            a,
            downloadNotificationRefreshKey(
                listOf(record(status = DownloadStatus.QUEUED))
            )
        )
        assertNotEquals(
            a,
            downloadNotificationRefreshKey(
                listOf(
                    record(),
                    record(id = "b", status = DownloadStatus.QUEUED)
                )
            )
        )
    }

    @Test
    fun `paused alert shares per-download id never progress id`() {
        assertEquals(
            downloadFinishedNotificationId("dl-1"),
            downloadPausedNotificationId("dl-1")
        )
        assertNotEquals(
            DownloadNotifications.PROGRESS_NOTIFICATION_ID,
            downloadPausedNotificationId("dl-1")
        )
    }

    @Test
    fun `downloads deep link request and consume`() {
        DownloadsDeepLink.consume()
        assertFalse(DownloadsDeepLink.pendingOpenDownloads.value)
        DownloadsDeepLink.request()
        assertTrue(DownloadsDeepLink.pendingOpenDownloads.value)
        DownloadsDeepLink.consume()
        assertFalse(DownloadsDeepLink.pendingOpenDownloads.value)
    }
}
