package com.namaplay.app.downloads

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 106 (Worker A) — per-download progress
 * notifications: 2–3 concurrent downloads each get their
 * own notification (distinct allocated id, own
 * title/percent/actions) instead of one shared post for
 * the first; pause/cancel/resume show their transitional
 * state immediately; cleanup removes exactly the landed
 * download's post; the no-service fallback posts the same
 * set; background/Recents re-asserts the whole set.
 */
class DownloadsPerDownloadNotificationsTest {

    private val enLabels = DownloadNotificationLabels(
        downloading = "Downloading…",
        queued = "Waiting to download…",
        waitingForNetwork = "Waiting for network",
        paused = "Download paused",
        completed = "Download completed",
        failed = "Download failed",
        eta = { "ETA $it" },
        multiple = { "$it downloads" },
        cancelled = "Cancelled"
    )

    private val faLabels = DownloadNotificationLabels(
        downloading = "در حال دانلود…",
        queued = "در انتظار دانلود…",
        waitingForNetwork = "در انتظار شبکه",
        paused = "بارگیری متوقف شد",
        completed = "دانلود کامل شد",
        failed = "دانلود ناموفق بود",
        eta = { "باقی‌مانده: $it" },
        multiple = { "$it دانلود" },
        cancelled = "لغوشده"
    )

    private fun record(
        id: String,
        title: String = "Movie $id",
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        downloadedBytes: Long = 35L * 1024 * 1024,
        totalBytes: Long = 100L * 1024 * 1024,
        speedBytesPerSec: Long = 1_258_291L,
        etaSeconds: Long = 150L,
        createdAt: Long = 0L,
        waitingForNetwork: Boolean = false
    ) = DownloadRecord(
        id = id,
        title = title,
        url = "https://example.com/$id.mp4",
        fileName = "$id.mp4",
        mimeType = "video/mp4",
        status = status,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        etaSeconds = etaSeconds,
        createdAt = createdAt,
        waitingForNetwork = waitingForNetwork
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

    private fun serviceSource() = sourceText(
        "app/src/main/java/com/namaplay/app/downloads/" +
            "DownloadService.kt"
    )

    private fun managerSource() = sourceText(
        "app/src/main/java/com/namaplay/app/downloads/" +
            "DownloadManager.kt"
    )

    // ---- 2–3 concurrent: one post each ----

    @Test
    fun threeConcurrentDownloadsEachGetOwnContent() {
        val contents = downloadProgressNotificationContents(
            listOf(
                record("c", createdAt = 300L, downloadedBytes = 90L * 1024 * 1024),
                record("a", createdAt = 100L),
                record("b", createdAt = 200L, downloadedBytes = 10L * 1024 * 1024)
            ),
            "en", enLabels
        )
        // Shade order is oldest first (stable primary),
        // whatever the records list order is.
        assertEquals(listOf("a", "b", "c"), contents.map { it.recordId })
        assertEquals(listOf(35, 10, 90), contents.map { it.percent })
        for (content in contents) {
            assertEquals(
                listOf(
                    DownloadNotificationActionKind.PAUSE,
                    DownloadNotificationActionKind.CANCEL
                ),
                content.actions
            )
            assertTrue(content.title.contains(content.recordId))
            assertTrue(content.collapsedText.contains("MB/s"))
        }
        // No count line: every active download speaks for
        // itself now.
        for (content in contents) {
            assertFalse(content.expandedText.contains("3 downloads"))
        }
    }

    @Test
    fun twoConcurrentFaContentsLocalizedPerDownload() {
        val contents = downloadProgressNotificationContents(
            listOf(
                record("a", title = "Film A 2026", createdAt = 1L),
                record(
                    "b", title = "Film B 2026", createdAt = 2L,
                    downloadedBytes = 50L * 1024 * 1024
                )
            ),
            "fa", faLabels
        )
        assertEquals(2, contents.size)
        assertTrue(contents[0].collapsedText.contains("۳۵٪"))
        assertTrue(contents[1].collapsedText.contains("۵۰٪"))
        assertTrue(contents[0].subText!!.contains("باقی‌مانده:"))
        assertTrue(contents[1].subText!!.contains("باقی‌مانده:"))
    }

    @Test
    fun queuedBehindLimitPostedWithResume() {
        // Round 110: waiting queued downloads get their own
        // post (with Resume) beside the running ones, up to
        // the cap — before they had no shade presence.
        val contents = downloadProgressNotificationContents(
            listOf(
                record("a", createdAt = 1L),
                record("b", createdAt = 2L),
                record("c", createdAt = 3L),
                record(
                    "d", status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L, createdAt = 4L
                ),
                record(
                    "e", status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L, createdAt = 5L
                )
            ),
            "en", enLabels
        )
        assertEquals(
            listOf("a", "b", "c", "d", "e"),
            contents.map { it.recordId }
        )
        // Every active download speaks for itself: no count
        // line, and the queued posts offer Resume.
        assertFalse(contents[0].expandedText.contains("5 downloads"))
        for (queued in contents.drop(3)) {
            assertTrue(
                DownloadNotificationActionKind.RESUME in queued.actions
            )
        }
    }

    @Test
    fun firstQueuedPostedWhenNothingDownloading() {
        val contents = downloadProgressNotificationContents(
            listOf(
                record(
                    "b", status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L, totalBytes = -1L,
                    speedBytesPerSec = 0L, etaSeconds = -1L,
                    createdAt = 2L
                ),
                record(
                    "a", status = DownloadStatus.QUEUED,
                    downloadedBytes = 0L, totalBytes = -1L,
                    speedBytesPerSec = 0L, etaSeconds = -1L,
                    createdAt = 1L, waitingForNetwork = true
                )
            ),
            "en", enLabels
        )
        // Round 110: both waiting downloads post, oldest
        // first, each resumable from the shade.
        assertEquals(listOf("a", "b"), contents.map { it.recordId })
        assertEquals("Waiting for network", contents[0].collapsedText)
        assertFalse(contents[0].expandedText.contains("2 downloads"))
    }

    @Test
    fun noActiveDownloadsNoProgressContents() {
        assertTrue(
            downloadProgressNotificationContents(
                listOf(record("a", status = DownloadStatus.PAUSED)),
                "en", enLabels
            ).isEmpty()
        )
        assertTrue(
            downloadProgressNotificationContents(
                emptyList(), "en", enLabels
            ).isEmpty()
        )
    }

    @Test
    fun progressSetCapped() {
        val records = (1..10).map {
            record("dl-$it", createdAt = it.toLong())
        }
        val contents = downloadProgressNotificationContents(
            records, "en", enLabels
        )
        assertEquals(
            DOWNLOAD_PROGRESS_NOTIFICATION_MAX, contents.size
        )
        assertTrue(contents[0].expandedText.contains("10 downloads"))
    }

    // ---- Distinct ids ----

    @Test
    fun concurrentIdsDistinctStableAndOutsideAlertRange() {
        val assignments = mutableMapOf<String, Int>()
        val ids = listOf("a", "b", "c").map { recordId ->
            val id = downloadProgressNotificationId(
                recordId, assignments
            )!!
            assignments[recordId] = id
            id
        }
        assertEquals(3, ids.toSet().size)
        for (id in ids) {
            assertNotEquals(
                DownloadNotifications.PROGRESS_NOTIFICATION_ID, id
            )
            assertTrue(
                id < DownloadNotifications.PROGRESS_NOTIFICATION_ID
            )
            // Never a paused/finished alert id.
            assertNotEquals(downloadFinishedNotificationId("a"), id)
            assertNotEquals(downloadPausedNotificationId("b"), id)
        }
        // Stable while assigned: re-asking keeps the id, so
        // ticks/transitions update the same post in place.
        assertEquals(
            ids[1],
            downloadProgressNotificationId("b", assignments)
        )
        // A released slot is reusable by the next download,
        // and only then.
        assignments.remove("b")
        assertEquals(
            ids[1],
            downloadProgressNotificationId("d", assignments)
        )
    }

    @Test
    fun idPoolExhaustionNeverSharesAnId() {
        val assignments = mutableMapOf<String, Int>()
        var allocated = 0
        while (true) {
            val id = downloadProgressNotificationId(
                "dl-$allocated", assignments
            ) ?: break
            assertFalse(id in assignments.values)
            assignments["dl-$allocated"] = id
            allocated++
        }
        assertTrue(allocated >= DOWNLOAD_PROGRESS_NOTIFICATION_MAX)
        assertNull(
            downloadProgressNotificationId("one-more", assignments)
        )
    }

    // ---- Immediate transitional states ----

    @Test
    fun pausingReadsPausedAtOnceWithCancelOnly() {
        val contents = downloadProgressNotificationContents(
            listOf(record("a", createdAt = 1L), record("b", createdAt = 2L)),
            "fa", faLabels,
            transitional = mapOf(
                "a" to DownloadTransitionalState.PAUSING
            )
        )
        val pausing = contents.first { it.recordId == "a" }
        assertEquals("بارگیری متوقف شد", pausing.subText)
        // Tidy: status header-only, not repeated collapsed.
        assertFalse(pausing.collapsedText.contains("بارگیری متوقف شد"))
        assertTrue(pausing.expandedText.contains("بارگیری متوقف شد"))
        assertTrue(pausing.collapsedText.contains("۳۵٪"))
        // No live-looking speed/ETA, no Pause to tap again;
        // Cancel remains honest.
        assertFalse(pausing.collapsedText.contains("بر ثانیه"))
        assertFalse(pausing.expandedText.contains("باقی‌مانده"))
        assertEquals(
            listOf(DownloadNotificationActionKind.CANCEL),
            pausing.actions
        )
        assertFalse(pausing.indeterminate)
        // The other download is untouched.
        val other = contents.first { it.recordId == "b" }
        assertTrue(
            other.collapsedText.contains("مگابایت بر ثانیه")
        )
        assertEquals(
            listOf(
                DownloadNotificationActionKind.PAUSE,
                DownloadNotificationActionKind.CANCEL
            ),
            other.actions
        )
    }

    @Test
    fun cancellingReadsCancelledAtOnceWithNoActions() {
        val content = downloadProgressNotificationContents(
            listOf(record("a")),
            "en", enLabels,
            transitional = mapOf(
                "a" to DownloadTransitionalState.CANCELLING
            )
        ).single()
        assertEquals("Cancelled", content.subText)
        assertFalse(content.collapsedText.contains("Cancelled"))
        assertTrue(content.expandedText.contains("Cancelled"))
        assertTrue(content.actions.isEmpty())
        assertFalse(content.collapsedText.contains("MB/s"))
    }

    @Test
    fun resumingQueuedBehindLimitIsVisibleAtOnce() {
        val contents = downloadProgressNotificationContents(
            listOf(
                record("a", createdAt = 1L),
                record("b", createdAt = 2L),
                record("c", createdAt = 3L),
                record(
                    "d", status = DownloadStatus.QUEUED,
                    speedBytesPerSec = 0L, etaSeconds = -1L,
                    createdAt = 4L
                )
            ),
            "en", enLabels,
            transitional = mapOf(
                "d" to DownloadTransitionalState.RESUMING
            )
        )
        assertEquals(
            listOf("a", "b", "c", "d"), contents.map { it.recordId }
        )
        val resuming = contents.last()
        assertEquals("Waiting to download…", resuming.subText)
        assertTrue(resuming.collapsedText.contains("35%"))
        assertEquals(
            listOf(
                DownloadNotificationActionKind.PAUSE,
                DownloadNotificationActionKind.CANCEL
            ),
            resuming.actions
        )
    }

    @Test
    fun landedTransitionalStatesAreIgnored() {
        // PAUSING on a PAUSED record: no progress post at
        // all (the paused alert owns the shade).
        assertTrue(
            downloadProgressNotificationContents(
                listOf(record("a", status = DownloadStatus.PAUSED)),
                "en", enLabels,
                transitional = mapOf(
                    "a" to DownloadTransitionalState.PAUSING
                )
            ).isEmpty()
        )
        // RESUMING on a DOWNLOADING record: live content.
        val downloading = downloadProgressNotificationContents(
            listOf(record("a")),
            "en", enLabels,
            transitional = mapOf(
                "a" to DownloadTransitionalState.RESUMING
            )
        ).single()
        assertTrue(downloading.collapsedText.contains("MB/s"))
        assertTrue(downloading.subText!!.contains("ETA"))
        // CANCELLING on a CANCELLED record: nothing.
        assertTrue(
            downloadProgressNotificationContents(
                listOf(record("a", status = DownloadStatus.CANCELLED)),
                "en", enLabels,
                transitional = mapOf(
                    "a" to DownloadTransitionalState.CANCELLING
                )
            ).isEmpty()
        )
    }

    @Test
    fun refreshKeyTracksEveryDownloadAndTransition() {
        val two = listOf(
            record("a", createdAt = 1L),
            record("b", createdAt = 2L)
        )
        val key = downloadNotificationRefreshKey(two)
        // Percent churn alone: same key (500ms cadence).
        assertEquals(
            key,
            downloadNotificationRefreshKey(
                listOf(
                    record(
                        "a", createdAt = 1L,
                        downloadedBytes = 60L * 1024 * 1024
                    ),
                    record("b", createdAt = 2L)
                )
            )
        )
        // Second download pausing / a pause tap on the
        // first / a third arriving: immediate re-sync.
        assertNotEquals(
            key,
            downloadNotificationRefreshKey(
                listOf(
                    record("a", createdAt = 1L),
                    record(
                        "b", status = DownloadStatus.QUEUED,
                        createdAt = 2L
                    )
                )
            )
        )
        assertNotEquals(
            key,
            downloadNotificationRefreshKey(
                two,
                mapOf("a" to DownloadTransitionalState.PAUSING)
            )
        )
        assertNotEquals(
            key,
            downloadNotificationRefreshKey(
                two + record("c", createdAt = 3L)
            )
        )
    }

    // ---- Wiring: service / manager / fallback / cleanup ----

    @Test
    fun serviceForegroundsPrimaryAndSyncsChildren() {
        val service = serviceSource()
        // One sync builds the set; startForeground asserts
        // the primary's own id (not a shared summary id),
        // stale ids cancel only after that assertion.
        assertTrue(service.contains("syncProgressNotifications("))
        assertTrue(service.contains("sync.primaryNotificationId"))
        val refresh = service.substringAfter(
            "private fun refreshProgressNotification"
        ).substringBefore("override fun onStartCommand")
        assertTrue(
            refresh.indexOf("startForegroundCompat(") in
                0 until refresh.indexOf(
                    "cancelProgressNotificationIds("
                )
        )
        assertTrue(refresh.contains("deferStaleCancellation = true"))
        // Shade actions act first, clean up on success.
        // Round 110: Resume goes through
        // resumeFromNotification so a stale (404/410) link
        // is refreshed before the download restarts.
        assertTrue(
            service.contains(
                "if (DownloadManager.resumeFromNotification(this, it))"
            )
        )
        assertTrue(
            service.contains("if (DownloadManager.cancel(it))")
        )
    }

    @Test
    fun managerMarksTransitionalAndPushesImmediately() {
        val manager = managerSource()
        for (state in listOf("PAUSING", "CANCELLING", "RESUMING")) {
            assertTrue(
                state,
                manager.contains(
                    "DownloadTransitionalState.$state"
                )
            )
        }
        assertTrue(manager.contains("markTransitional("))
        assertTrue(manager.contains("pushProgressNotificationsNow("))
        // Pause/cancel of a running job push before the job
        // is cancelled, so the shade never waits on the
        // socket unwinding.
        val pause = manager.substringAfter("fun pause(id: String)")
            .substringBefore("private fun postPausedNotification")
        assertTrue(
            pause.indexOf("PAUSING") in
                0 until pause.indexOf("job.cancel()")
        )
        val cancel = manager.substringAfter("fun cancel(id: String)")
            .substringBefore("fun retry(context: Context")
        assertTrue(
            cancel.indexOf("CANCELLING") in
                0 until cancel.lastIndexOf("job.cancel()")
        )
    }

    @Test
    fun cleanupRemovesExactlyTheLandedDownloadsPost() {
        val service = serviceSource()
        val manager = managerSource()
        // Paused/finished landings take their own progress
        // post down; delete/bulk-delete/clear-completed and
        // cancel-landing do the same per record.
        assertTrue(service.contains("cancelProgressFor(context, record.id)"))
        assertTrue(manager.contains("cancelProgressFor(ctx, id)"))
        assertTrue(manager.contains("cancelProgressFor(ctx, record.id)"))
        assertTrue(manager.contains("cancelProgressFor(ctx, it.id)"))
        // Idle/stop paths cancel the whole set (children
        // included), never the paused/finished alerts.
        assertTrue(service.contains("cancelProgress(this@DownloadService)"))
        assertTrue(manager.contains("clearProgressNotificationIfIdle()"))
        val cancelProgress = service
            .substringAfter("fun cancelProgress(context: Context)")
            .substringBefore("Round 104: paused notification")
        assertTrue(cancelProgress.contains("PROGRESS_ID_POOL_BASE"))
        assertFalse(cancelProgress.contains("downloadFinishedNotificationId"))
        assertFalse(cancelProgress.contains("downloadPausedNotificationId"))
    }

    @Test
    fun fallbackPostsSameSetAndHandsOver() {
        val service = serviceSource()
        val manager = managerSource()
        // Fallback = the same sync, primary posted directly
        // under its per-download id.
        val fallback = service
            .substringAfter("fun postProgressFallback")
            .substringBefore("Remove every progress post")
        assertTrue(fallback.contains("syncProgressNotifications("))
        assertTrue(fallback.contains("sync.primaryNotificationId"))
        // Service loss while work continues hands over to
        // the fallback instead of stranding/freezing posts.
        assertTrue(manager.contains("fun activateProgressFallback()"))
        assertTrue(service.contains("activateProgressFallback()"))
        val onDestroy = service.substringAfter("override fun onDestroy")
            .substringBefore("private fun startForegroundCompat")
        assertTrue(onDestroy.contains("hasActiveWork()"))
        assertTrue(onDestroy.contains("activateProgressFallback()"))
        assertTrue(onDestroy.contains("cancelProgress(this)"))
        // Fallback ticks trail like the service's, and its
        // key covers transitional states.
        assertTrue(manager.contains("trailingFallbackJob"))
        assertTrue(manager.contains("transitionalSnapshot()"))
    }

    @Test
    fun backgroundAndRecentsReassertWholeSet() {
        val service = serviceSource()
        val onTaskRemoved = service
            .substringAfter("override fun onTaskRemoved")
            .substringBefore("override fun onDestroy")
        assertTrue(onTaskRemoved.contains("KEEP_RUNNING"))
        assertTrue(
            onTaskRemoved.contains(
                "refreshProgressNotification(force = true)"
            )
        )
        assertFalse(onTaskRemoved.contains("DownloadManager.cancel"))
        assertFalse(onTaskRemoved.contains("DownloadManager.pause"))
        // Periodic backstop still re-posts while active.
        val periodic = service.substringAfter("Round 105: the same tick")
        assertTrue(periodic.contains("refreshProgressNotification"))
        // Manifest contract unchanged (round 105).
        val manifest = sourceText("app/src/main/AndroidManifest.xml")
        val serviceDecl = manifest
            .substringAfter(".downloads.DownloadService")
            .substringBefore("/>")
        assertTrue(serviceDecl.contains("android:stopWithTask=\"false\""))
    }

    // ---- Notification text tidy (fa/en) ----

    @Test
    fun notificationTextTidyFaEn() {
        // Status word appears once in the header slot;
        // collapsed lines carry numbers, expanded the full
        // status line — in both languages.
        for ((language, labels, pausedWord) in listOf(
            Triple("en", enLabels, "Download paused"),
            Triple("fa", faLabels, "بارگیری متوقف شد")
        )) {
            val paused = downloadPausedNotificationContent(
                record("a", status = DownloadStatus.PAUSED),
                language, labels
            )
            assertEquals(pausedWord, paused.subText)
            assertFalse(paused.collapsedText.contains(pausedWord))
            assertTrue(paused.expandedText.contains(pausedWord))
        }
        // Count line says what it counts (active, queued
        // included) in both locales; channel description
        // is a plain noun phrase in English too.
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText(
            "app/src/main/res/values-fa/strings.xml"
        )
        assertTrue(en.contains("%1\$d active downloads"))
        assertTrue(fa.contains("%1\$d بارگیری فعال"))
        assertTrue(
            en.contains(
                "<string name=\"downloads_channel_desc\">" +
                    "Download progress in NamaPlay</string>"
            )
        )
        // Every notification string exists in both locales.
        for (name in listOf(
            "downloads_channel_name",
            "downloads_channel_desc",
            "downloads_finished_channel_name",
            "downloads_finished_channel_desc",
            "download_notif_downloading",
            "download_notif_queued",
            "download_notif_multiple",
            "download_notif_completed",
            "download_notif_failed",
            "download_notif_paused",
            "download_notif_eta",
            "download_action_pause",
            "download_action_resume",
            "download_action_cancel"
        )) {
            assertTrue(name, en.contains("name=\"$name\""))
            assertTrue(name, fa.contains("name=\"$name\""))
        }
    }
}
