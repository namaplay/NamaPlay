package com.namaplay.app.downloads

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 105 (Worker B) — notifications/engine:
 * (1) pause keeps a visible Resume notification, in-app
 *     pauses included (before, only a shade pause left one);
 * (2) swiping the app from Recents keeps the download
 *     running (stopWithTask=false, onTaskRemoved never
 *     cancels active work);
 * (3) the shade updates live, never frozen (periodic
 *     re-post backstop, fallback re-post on any record
 *     change, stale speed/ETA dropped);
 * (4) title/sub-text truncation + bidi (middle-truncated
 *     cleaned title, full title expanded, ETA-only sub-text,
 *     percent · speed · size collapsed order).
 */
class DownloadsNotificationPauseRecentsTest {

    private val faLabels = DownloadNotificationLabels(
        downloading = "در حال دانلود…",
        queued = "در انتظار دانلود…",
        waitingForNetwork = "در انتظار شبکه",
        paused = "دانلود متوقف شد",
        completed = "دانلود کامل شد",
        failed = "دانلود ناموفق بود",
        eta = { "باقی‌مانده: $it" },
        multiple = { "$it دانلود" }
    )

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

    private fun record(
        id: String = "dl-1",
        title: String = "Movie 2026",
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        downloadedBytes: Long = 35L * 1024 * 1024,
        totalBytes: Long = 100L * 1024 * 1024,
        speedBytesPerSec: Long = 1_258_291L,
        etaSeconds: Long = 150L,
        updatedAt: Long = 0L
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
        updatedAt = updatedAt
    )

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    // ---- (4) title truncation / bidi ----

    @Test
    fun shortTitlePassesThroughWithLocalizedDigits() {
        // A Latin original title stays original in FA too,
        // matching the Downloads card; a Persian title's
        // digits localise.
        assertEquals(
            "Movie 2026",
            downloadNotificationTitle("Movie 2026", "fa")
        )
        assertEquals(
            "شکار ۲۰۱۲",
            downloadNotificationTitle("شکار 2012", "fa")
        )
        assertEquals(
            "Movie 2026",
            downloadNotificationTitle("  Movie   2026 ", "en")
        )
    }

    @Test
    fun longTitleMiddleTruncatedKeepingHeadAndTail() {
        val raw = "The Extremely Long Series Title That Goes On " +
            "And On Forever S03E12 1080p"
        val title = downloadNotificationTitle(raw, "en")
        assertTrue(title.length <= DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS)
        assertTrue(title.contains("…"))
        // Head identifies the series, tail keeps episode/quality
        // (the part system end-ellipsis used to eat).
        assertTrue(title.startsWith("The Extremely Long Series"))
        assertTrue(title.endsWith("S03E12 1080p"))
        // Full title survives in the expanded text.
        val content = downloadNotificationContent(
            listOf(record(title = raw)), "en", enLabels
        )!!
        assertEquals(title, content.title)
        assertTrue(content.expandedText.contains(raw))
        assertTrue(content.expandedText.lines()[0].contains('\u2068'))
    }

    @Test
    fun longPersianTitleTruncatedAndDigitsLocalized() {
        val raw = "سریال بسیار طولانی و پرماجرای ایرانی که قسمت‌های " +
            "زیادی دارد فصل 3 قسمت 12"
        val title = downloadNotificationTitle(raw, "fa")
        assertTrue(title.length <= DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS)
        assertTrue(title.contains("…"))
        assertTrue(title.startsWith("سریال بسیار طولانی"))
        // Tail keeps the episode, digits in Persian form.
        assertTrue(title.endsWith("قسمت ۱۲"))
        assertFalse(title.contains("12"))
    }

    @Test
    fun bidiControlsStrippedNewlinesCollapsedZwnjKept() {
        val raw = "Movie\u202Eevil\u2066\n\t2026\u200F می‌شود"
        val full = downloadNotificationFullTitle(raw, "fa")
        assertFalse(full.contains('\u202E'))
        assertFalse(full.contains('\u2066'))
        assertFalse(full.contains('\u200F'))
        assertFalse(full.contains('\n'))
        assertTrue(full.contains("می‌شود")) // ZWNJ untouched
        assertTrue(full.contains("۲۰۲۶"))
    }

    @Test
    fun shortTitleNotDuplicatedInExpandedText() {
        val content = downloadNotificationContent(
            listOf(record()), "en", enLabels
        )!!
        assertFalse(content.expandedText.contains("Movie 2026"))
    }

    @Test
    fun pausedAndFinishedTitlesAlsoTruncated() {
        val raw = "The Extremely Long Series Title That Goes On " +
            "And On Forever S03E12 1080p"
        val paused = downloadPausedNotificationContent(
            record(title = raw, status = DownloadStatus.PAUSED),
            "en", enLabels
        )
        assertTrue(
            paused.title.length <= DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS
        )
        assertTrue(paused.expandedText.contains(raw))
        assertEquals(
            listOf(
                DownloadNotificationActionKind.RESUME,
                DownloadNotificationActionKind.CANCEL
            ),
            paused.actions
        )
        val finished = downloadFinishedNotificationContent(
            record(title = raw, status = DownloadStatus.COMPLETED),
            "en", enLabels
        )
        assertTrue(
            finished.title.length <=
                DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS
        )
        assertTrue(finished.expandedText.contains(raw))
    }

    // ---- (4) sub-text / collapsed order ----

    @Test
    fun subTextIsEtaOnlyWhileDownloadingStatusOtherwise() {
        val downloading = downloadNotificationContent(
            listOf(record()), "fa", faLabels
        )!!
        assertTrue(downloading.subText!!.contains("باقی‌مانده:"))
        assertTrue(downloading.subText!!.contains("۲:۳۰"))
        assertFalse(downloading.subText!!.contains("در حال دانلود"))
        // Status still present, in the expanded text.
        assertTrue(downloading.expandedText.contains("در حال دانلود"))

        val queued = downloadNotificationContent(
            listOf(
                record(
                    status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L
                )
            ),
            "fa", faLabels
        )!!
        assertEquals("در انتظار دانلود…", queued.subText)
    }

    @Test
    fun collapsedOrderPercentSpeedSize() {
        val content = downloadNotificationContent(
            listOf(record()), "fa", faLabels
        )!!
        val percentAt = content.collapsedText.indexOf("۳۵٪")
        val speedAt = content.collapsedText.indexOf("۱٫۲ مگابایت بر ثانیه")
        val sizeAt = content.collapsedText.indexOf("۳۵ مگابایت / ۱۰۰ مگابایت")
        assertTrue(percentAt in 0 until speedAt)
        assertTrue(speedAt in 0 until sizeAt)
    }

    // ---- (3) live, not frozen ----

    @Test
    fun staleSpeedEtaDroppedFreshKept() {
        val fresh = record(updatedAt = 10_000L)
        assertTrue(downloadNotificationSpeedEtaFresh(fresh, 12_000L))
        assertFalse(
            downloadNotificationSpeedEtaFresh(
                fresh, 10_000L + DOWNLOAD_NOTIFICATION_STALE_MS + 1
            )
        )
        // No clock / no stamp: legacy behaviour (shown).
        assertTrue(downloadNotificationSpeedEtaFresh(fresh, 0L))
        assertTrue(
            downloadNotificationSpeedEtaFresh(record(), 999_999L)
        )

        val stale = downloadNotificationContent(
            listOf(fresh), "en", enLabels,
            nowMs = 10_000L + DOWNLOAD_NOTIFICATION_STALE_MS + 1
        )!!
        // Percent/size stay (true), frozen speed/ETA go.
        assertTrue(stale.collapsedText.contains("35%"))
        assertTrue(stale.collapsedText.contains("35 MB / 100 MB"))
        assertFalse(stale.collapsedText.contains("MB/s"))
        assertFalse(stale.expandedText.contains("ETA"))
        assertEquals("Downloading…", stale.subText)

        val live = downloadNotificationContent(
            listOf(fresh), "en", enLabels, nowMs = 11_000L
        )!!
        assertTrue(live.collapsedText.contains("1.2 MB/s"))
        assertTrue(live.subText!!.contains("ETA"))
    }

    @Test
    fun periodicTickAndFallbackKeepShadeLive() {
        val service = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadService.kt"
        )
        // Periodic backstop re-posts while active, and one bad
        // refresh cannot kill the collector.
        val periodic = service.substringAfter("Round 105: the same tick")
        assertTrue(periodic.contains("refreshProgressNotification"))
        assertTrue(service.contains("Progress notification refresh failed"))
        // Title bidi-isolated at build time, no header timestamp.
        assertTrue(service.contains("bidiIsolate(content.title)"))
        assertTrue(service.contains("setShowWhen(false)"))

        val manager = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadManager.kt"
        )
        // Fallback post rides every record update, throttled
        // with immediate key changes.
        assertTrue(manager.contains("maybePostFallbackProgress()"))
        assertTrue(
            manager.contains("shouldRefreshDownloadNotification(")
        )
    }

    // ---- (1) pause keeps Resume visible ----

    @Test
    fun everyPausePathPostsPausedNotification() {
        val manager = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadManager.kt"
        )
        // Every path that lands PAUSED posts: queued
        // (no-job) pause, running-job pause landing
        // (handleControl), an uncommanded stop
        // (handleControlOrPause, round 106), and a late
        // pause settled after the job landed
        // (settlePendingControl, round 110); pause-all goes
        // through pause() too. (Process-death parking posts
        // via postPausedNotification(it), checked in round
        // 107.)
        assertEquals(
            4,
            manager.split("postPausedNotification(id)").size - 1
        )
        assertTrue(manager.contains("DownloadNotifications.postPaused"))
        // Bulk delete / clear-completed clear standing alerts.
        assertTrue(
            manager.split("cancelRecordAlert").size - 1 >= 5
        )

        val service = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadService.kt"
        )
        // Paused notification is ongoing, tap does not dismiss
        // the only Resume; shade-only bookkeeping is gone.
        val postPaused = service.substringAfter("fun postPaused")
            .substringBefore("fun cancelRecordAlert")
        assertTrue(postPaused.contains("setOngoing(true)"))
        assertTrue(postPaused.contains("setAutoCancel(false)"))
        assertFalse(service.contains("pausedNotificationForId"))
    }

    // ---- (2) swipe from Recents ----

    @Test
    fun taskRemovedKeepsActiveWorkStopsOnlyWhenIdle() {
        assertEquals(
            DownloadTaskRemovedAction.KEEP_RUNNING,
            downloadTaskRemovedAction(hasActiveWork = true)
        )
        assertEquals(
            DownloadTaskRemovedAction.STOP_SERVICE,
            downloadTaskRemovedAction(hasActiveWork = false)
        )
    }

    @Test
    fun manifestAndServiceNeverCancelOnTaskRemoved() {
        val manifest = sourceText("app/src/main/AndroidManifest.xml")
        val serviceDecl = manifest.substringAfter(".downloads.DownloadService")
            .substringBefore("/>")
        assertTrue(serviceDecl.contains("android:stopWithTask=\"false\""))
        assertTrue(
            serviceDecl.contains("foregroundServiceType=\"dataSync\"")
        )

        val service = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadService.kt"
        )
        val onTaskRemoved = service.substringAfter("override fun onTaskRemoved")
            .substringBefore("override fun onDestroy")
        // Keep-running branch re-asserts foreground + pump and
        // cancels/pauses nothing.
        assertTrue(onTaskRemoved.contains("KEEP_RUNNING"))
        assertTrue(onTaskRemoved.contains("refreshProgressNotification"))
        assertTrue(onTaskRemoved.contains("DownloadManager.pump()"))
        assertFalse(onTaskRemoved.contains("DownloadManager.cancel"))
        assertFalse(onTaskRemoved.contains("DownloadManager.pause"))
        assertFalse(onTaskRemoved.contains("pauseAllActive"))
    }

    @Test
    fun shortEtaStringExistsInBothLanguages() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        assertTrue(en.contains("name=\"download_notif_eta\""))
        assertTrue(fa.contains("name=\"download_notif_eta\""))
        assertTrue(fa.contains("باقی‌مانده: %1\$s"))
    }
}
