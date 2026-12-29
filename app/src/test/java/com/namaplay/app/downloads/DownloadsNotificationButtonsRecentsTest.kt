package com.namaplay.app.downloads

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 107 (Worker A) — dead notification buttons +
 * Recents-swipe kill.
 *
 * Root: every Pause/Resume/Cancel button was a
 * getForegroundService PendingIntent, so each tap had to
 * (re)start the foreground service from the background
 * before it could act — dead for a paused download with
 * no service running, racy against the service's own
 * stops when it was — and a refused startForeground
 * stopped the service under active transfers, leaving a
 * killable process for the Recents swipe.
 *
 * Fix contract pinned here: buttons broadcast to an
 * explicit exported=false receiver with a unique data
 * URI + request code per download+action; the receiver
 * loads records, acts, then raises the service; stops
 * are start-id scoped; refused foreground never stops
 * active work; direct posts never cancel/overwrite the
 * live foreground primary; task-removed re-asserts;
 * sticky/process-death recovery re-queues or parks with
 * a Resume alert; the fallback posts identical buttons.
 */
class DownloadsNotificationButtonsRecentsTest {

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

    private fun receiverSource() = sourceText(
        "app/src/main/java/com/namaplay/app/downloads/" +
            "DownloadActionReceiver.kt"
    )

    // ---- PendingIntent identity (pure) ----

    @Test
    fun actionDataUriIsUniquePerDownloadAndAction() {
        val kinds = DownloadNotificationActionKind.entries
        val uris = mutableSetOf<String>()
        val codes = mutableSetOf<Int>()
        for (id in listOf("a", "b", "c")) {
            for (kind in kinds) {
                uris += downloadActionDataUri(kind, id)
                codes += downloadActionRequestCode(kind, id)
            }
        }
        // 3 downloads x 3 actions: no aliasing, which is
        // what extras-only identity could not guarantee.
        assertEquals(9, uris.size)
        assertEquals(9, codes.size)
        assertNotEquals(
            downloadActionDataUri(
                DownloadNotificationActionKind.PAUSE, "a"
            ),
            downloadActionDataUri(
                DownloadNotificationActionKind.RESUME, "a"
            )
        )
        assertNotEquals(
            downloadActionDataUri(
                DownloadNotificationActionKind.RESUME, "a"
            ),
            downloadActionDataUri(
                DownloadNotificationActionKind.RESUME, "b"
            )
        )
    }

    @Test
    fun actionDataUriRoundTrips() {
        for (kind in DownloadNotificationActionKind.entries) {
            for (id in listOf(
                "550e8400-e29b-41d4-a716-446655440000",
                "id/with/slashes",
                "id with spaces+plus",
                "شناسه-فارسی"
            )) {
                assertEquals(
                    kind to id,
                    parseDownloadActionDataUri(
                        downloadActionDataUri(kind, id)
                    )
                )
            }
        }
    }

    @Test
    fun malformedActionDataUriRejected() {
        assertNull(parseDownloadActionDataUri(null))
        assertNull(parseDownloadActionDataUri(""))
        assertNull(
            parseDownloadActionDataUri("namaplay://downloads/")
        )
        assertNull(
            parseDownloadActionDataUri(
                "namaplay://downloads/action/resume/"
            )
        )
        assertNull(
            parseDownloadActionDataUri(
                "namaplay://downloads/action/explode/abc"
            )
        )
        assertNull(
            parseDownloadActionDataUri(
                "https://example.com/action/resume/abc"
            )
        )
    }

    @Test
    fun actionIntentParsingPrefersUriAndRejectsDisagreement() {
        val uri = downloadActionDataUri(
            DownloadNotificationActionKind.RESUME, "abc"
        )
        // URI alone (extra lost) still resolves.
        assertEquals(
            DownloadNotificationActionKind.RESUME to "abc",
            parseDownloadActionIntent(
                DownloadService.ACTION_RESUME, uri, null
            )
        )
        // Action + extra fallback (no URI) resolves.
        assertEquals(
            DownloadNotificationActionKind.CANCEL to "xyz",
            parseDownloadActionIntent(
                DownloadService.ACTION_CANCEL, null, "xyz"
            )
        )
        // URI/action disagreement is rejected, not guessed.
        assertNull(
            parseDownloadActionIntent(
                DownloadService.ACTION_PAUSE, uri, "abc"
            )
        )
        // Unknown action / missing id rejected.
        assertNull(
            parseDownloadActionIntent(
                "com.example.NOPE", null, "abc"
            )
        )
        assertNull(
            parseDownloadActionIntent(
                DownloadService.ACTION_RESUME, null, null
            )
        )
        assertNull(
            parseDownloadActionIntent(
                DownloadService.ACTION_RESUME, null, "  "
            )
        )
    }

    @Test
    fun actionKindIntentActionMappingRoundTrips() {
        for (kind in DownloadNotificationActionKind.entries) {
            assertEquals(
                kind,
                downloadActionKindForIntentAction(
                    downloadActionIntentAction(kind)
                )
            )
        }
        assertNull(downloadActionKindForIntentAction(null))
        assertNull(
            downloadActionKindForIntentAction(
                DownloadService.ACTION_START
            )
        )
    }

    // ---- Receiver wiring ----

    @Test
    fun receiverIsExplicitNonExportedAndManifestDeclared() {
        val manifest = sourceText("app/src/main/AndroidManifest.xml")
        val receiverDecl = manifest
            .substringAfter(".downloads.DownloadActionReceiver")
            .substringBefore("/>")
        assertTrue(
            receiverDecl.contains("android:exported=\"false\"")
        )
        // Service contract unchanged: stopWithTask=false,
        // dataSync type, non-exported.
        val serviceDecl = manifest
            .substringAfter(".downloads.DownloadService")
            .substringBefore("/>")
        assertTrue(
            serviceDecl.contains("android:stopWithTask=\"false\"")
        )
        assertTrue(
            serviceDecl.contains(
                "android:foregroundServiceType=\"dataSync\""
            )
        )
        assertTrue(
            serviceDecl.contains("android:exported=\"false\"")
        )
        // Permissions the lifecycle depends on stay declared.
        assertTrue(manifest.contains("POST_NOTIFICATIONS"))
        assertTrue(
            manifest.contains("FOREGROUND_SERVICE_DATA_SYNC")
        )
    }

    @Test
    fun receiverLoadsActsThenRaisesService() {
        val receiver = receiverSource()
        val onReceive = receiver
            .substringAfter("override fun onReceive")
            .substringBefore("companion object")
        // Records loaded before the action is judged (the
        // process may exist only for this broadcast).
        assertTrue(
            onReceive.indexOf("ensureLoaded") in
                0 until onReceive.indexOf("DownloadManager.pause")
        )
        for (call in listOf(
            "DownloadManager.pause(context, id)",
            // Round 110: notification Resume re-resolves a
            // stale (404/410) link before resuming, instead
            // of retrying the dead URL.
            "DownloadManager.resumeFromNotification(context, id)",
            "DownloadManager.cancel(context, id)"
        )) {
            assertTrue(call, onReceive.contains(call))
        }
        // Act first, raise the service second (forced,
        // under the notification-tap exemption).
        assertTrue(
            onReceive.indexOf("ensureDownloadServiceRunning") >
                onReceive.indexOf("DownloadManager.cancel")
        )
        assertTrue(onReceive.contains("force = true"))
        // A stale button re-syncs the shade instead of
        // sitting dead.
        assertTrue(
            onReceive.contains(
                "refreshNotificationStateAfterStaleAction"
            )
        )
    }

    @Test
    fun buttonsBroadcastToReceiverNeverForegroundService() {
        val service = serviceSource()
        val actionIntent = service
            .substringAfter("private fun actionIntent")
        assertTrue(actionIntent.contains("PendingIntent.getBroadcast"))
        assertTrue(
            actionIntent.contains("downloadActionRequestCode")
        )
        assertTrue(actionIntent.contains("downloadActionIntent"))
        assertTrue(actionIntent.contains("FLAG_IMMUTABLE"))
        assertFalse(actionIntent.contains("getForegroundService"))
        assertFalse(actionIntent.contains("getService("))
        // One builder for every kind (progress, paused,
        // finished/failed, fallback): applyContent is the
        // only addAction site.
        assertEquals(
            3,
            Regex("builder\\.addAction").findAll(service).count()
        )
        val receiver = receiverSource()
        assertTrue(
            receiver.contains(
                "Intent(context, DownloadActionReceiver::class.java)"
            )
        )
        assertTrue(receiver.contains("downloadActionDataUri"))
    }

    // ---- Service lifecycle ----

    @Test
    fun stopsAreStartIdScoped() {
        val service = serviceSource()
        // No plain unscoped stop call remains in code.
        val codeLines = service.lines().filter {
            val trimmed = it.trim()
            !trimmed.startsWith("//") && !trimmed.startsWith("*")
        }
        assertFalse(
            codeLines.any { it.contains("stopSelf()") }
        )
        assertTrue(service.contains("stopSelf(lastStartId)"))
        assertTrue(service.contains("lastStartId = startId"))
        // Sticky restart recovery retained.
        assertTrue(service.contains("return START_STICKY"))
    }

    @Test
    fun refusedForegroundNeverStopsActiveWork() {
        val service = serviceSource()
        val compat = service
            .substringAfter("private fun startForegroundCompat")
            .substringBefore("private fun acquireWakeLock")
        assertTrue(compat.contains("activateProgressFallback()"))
        assertFalse(compat.contains("stopSelf"))
        assertTrue(compat.contains("setForegroundPrimary"))
        assertTrue(
            compat.contains("onDownloadServiceForegroundAsserted")
        )
        // Idle-only stop after a refused assertion in onCreate.
        assertTrue(
            service.contains(
                "if (!foreground && !DownloadManager.hasActiveWork())"
            )
        )
    }

    @Test
    fun directPostsNeverCancelOrOverwriteForegroundPrimary() {
        val service = serviceSource()
        val cancelIds = service
            .substringAfter("fun cancelProgressNotificationIds")
            .substringBefore("fun cancelProgressFor")
        assertTrue(cancelIds.contains("foregroundPrimaryId"))
        val fallback = service
            .substringAfter("fun postProgressFallback")
            .substringBefore("Remove every progress post")
        assertTrue(fallback.contains("serviceOwnsPrimary"))
        assertTrue(fallback.contains("if (serviceOwnsPrimary)"))
        // Manager push respects service ownership and
        // re-raises the service to re-assert the primary.
        val manager = managerSource()
        val push = manager
            .substringAfter("private fun pushProgressNotificationsNow")
            .substringBefore(
                "refreshNotificationStateAfterStaleAction"
            )
        assertTrue(push.contains("serviceOwnsPrimary"))
        assertTrue(
            push.contains("ensureDownloadServiceRunning(force = true)")
        )
    }

    @Test
    fun taskRemovedReassertsAndNeverEndsTransfer() {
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
        assertTrue(onTaskRemoved.contains("DownloadManager.pump()"))
        // Delayed second assertion + throttled re-raise.
        assertTrue(onTaskRemoved.contains("TASK_REMOVED_REASSERT_MS"))
        assertTrue(
            onTaskRemoved.contains("ensureDownloadServiceRunning")
        )
        assertFalse(onTaskRemoved.contains("DownloadManager.cancel"))
        assertFalse(onTaskRemoved.contains("DownloadManager.pause"))
        assertFalse(onTaskRemoved.contains("pauseAllActive"))
    }

    @Test
    fun destroyUnderActiveWorkHandsOverAndReRaises() {
        val service = serviceSource()
        val onDestroy = service
            .substringAfter("override fun onDestroy")
            .substringBefore("private fun startForegroundCompat")
        assertTrue(onDestroy.contains("clearForegroundPrimary()"))
        assertTrue(onDestroy.contains("hasActiveWork()"))
        assertTrue(onDestroy.contains("activateProgressFallback()"))
        assertTrue(
            onDestroy.contains("ensureDownloadServiceRunning")
        )
        assertTrue(onDestroy.contains("cancelProgress(this)"))
    }

    // ---- Manager raise / recovery ----

    @Test
    fun serviceRaiseIsThrottledUnlessForced() {
        val manager = managerSource()
        val ensure = manager
            .substringAfter("fun ensureDownloadServiceRunning")
            .substringBefore("private fun raiseDownloadService")
        assertTrue(ensure.contains("hasActiveWork()"))
        assertTrue(ensure.contains("SERVICE_RAISE_MIN_INTERVAL_MS"))
        assertTrue(ensure.contains("!force"))
        val raise = manager
            .substringAfter("private fun raiseDownloadService")
            .substringBefore("// ---- Engine ----")
        assertTrue(raise.contains("startForegroundService"))
        assertTrue(raise.contains("activateProgressFallback()"))
        // Fallback ticks retry the raise (bridge, not home).
        val fallbackTick = manager
            .substringAfter("private fun maybePostFallbackProgress")
            .substringBefore("pauseAllActive")
        assertTrue(
            fallbackTick.contains(
                "ensureDownloadServiceRunning(force = false)"
            )
        )
    }

    @Test
    fun processDeathRecoveryParksWithResumeAlert() {
        val manager = managerSource()
        val ensureLoaded = manager
            .substringAfter("fun ensureLoaded(context: Context)")
            .substringBefore("fun onSettingsChanged")
        assertTrue(ensureLoaded.contains("parkedOnLoad"))
        assertTrue(
            ensureLoaded.contains("postPausedNotification(it)")
        )
        // Auto-resume path still starts recovered work.
        assertTrue(ensureLoaded.contains("startWorkAndService()"))
    }

    @Test
    fun staleActionRefreshClearsOnlyMismatchedAlert() {
        val manager = managerSource()
        val stale = manager
            .substringAfter(
                "fun refreshNotificationStateAfterStaleAction"
            )
            .substringBefore("private fun maybePostFallbackProgress")
        assertTrue(stale.contains("cancelRecordAlert"))
        assertTrue(stale.contains("DownloadStatus.PAUSED"))
        assertTrue(stale.contains("DownloadStatus.FAILED"))
        assertTrue(stale.contains("pushProgressNotificationsNow"))
    }
}
