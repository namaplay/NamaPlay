package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 113 (slice C): Jason started a download, watched a
 * film, pressed panic/quick-exit — the download notification
 * was gone and the download was stopped/paused on reopen.
 * Root cause was round 112's deliberate parking
 * (shutdownForPanicClose: pauseAllActive + stopService +
 * cancelProgress + a panicShutdown flag gating pump,
 * service re-raise, fallback and paused alerts, and
 * onTaskRemoved answering STOP_SERVICE for panic).
 *
 * Panic is now only a UI task removal, identical in effect
 * to a Recents swipe: downloads continue in their
 * DOWNLOADING/QUEUED state, the foreground service and its
 * notification stay/re-assert, and the process is not
 * killed. These tests pin that contract at every surface
 * that used to enforce the parking.
 */
class PanicDownloadsRound113Test {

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

    private fun mainSource(path: String): String =
        sourceText("app/src/main/java/com/namaplay/app/$path")

    // ---- Task removal decision: panic == Recents swipe ----

    @Test
    fun taskRemoved_activeWorkKeepsRunning_idleStops() {
        assertEquals(
            DownloadTaskRemovedAction.KEEP_RUNNING,
            downloadTaskRemovedAction(hasActiveWork = true)
        )
        assertEquals(
            DownloadTaskRemovedAction.STOP_SERVICE,
            downloadTaskRemovedAction(hasActiveWork = false)
        )
    }

    // ---- No panic-shutdown mechanism survives anywhere ----

    @Test
    fun noPanicShutdownFlagOrParkingEntryPoints() {
        listOf(
            "downloads/DownloadManager.kt",
            "downloads/DownloadService.kt",
            "downloads/DownloadActionReceiver.kt",
            "VideoPlayerActivity.kt",
            "MainActivity.kt",
            "utils/PanicButton.kt"
        ).forEach { path ->
            val src = mainSource(path)
            assertFalse(path, src.contains("panicShutdown"))
            assertFalse(path, src.contains("shutdownForPanicClose"))
            assertFalse(path, src.contains("clearPanicShutdown"))
            assertFalse(path, src.contains("isPanicShutdown"))
        }
    }

    // ---- Panic close: re-assert first, then remove task ----

    @Test
    fun panicClose_reassertsDownloadsBeforeRemovingTask() {
        val player = mainSource("VideoPlayerActivity.kt")
        val start = player.indexOf("private fun panicClose()")
        val end = player.indexOf("// Compose-observable states", start)
        assertTrue(start >= 0 && end > start)
        val body = player.substring(start, end)
        // Position saved, player paused: unchanged.
        assertTrue(body.contains("playWhenReady = false"))
        assertTrue(body.contains("persistPlayback(exoPlayer)"))
        // Downloads force-re-asserted while still foreground,
        // before any finish call.
        val keep = body.indexOf("ensureDownloadsKeepRunning")
        assertTrue(keep >= 0)
        assertTrue(body.contains("forceServiceReassert = true"))
        assertTrue(keep < body.indexOf("finishAffinity()"))
        assertTrue(keep < body.indexOf("finishAndRemoveTask()"))
        // Nothing stops/pauses/clears downloads or the process.
        assertFalse(body.contains("killProcess("))
        assertFalse(body.contains("pauseAllActive"))
        assertFalse(body.contains("stopService"))
        assertFalse(body.contains("cancelProgress"))
    }

    // ---- Manager keep-running path ----

    @Test
    fun ensureDownloadsKeepRunning_pumpsAndForceRaises() {
        val manager = mainSource("downloads/DownloadManager.kt")
        val start = manager.indexOf("fun ensureDownloadsKeepRunning")
        val end = manager.indexOf(
            "fun onDownloadServiceForegroundAsserted", start
        )
        assertTrue(start >= 0 && end > start)
        val body = manager.substring(start, end)
        assertTrue(body.contains("ensureLoaded(context)"))
        assertTrue(body.contains("pump()"))
        assertTrue(body.contains("hasActiveWork()"))
        assertTrue(
            body.contains("ensureDownloadServiceRunning(force = true)")
        )
        // Waiting-only work keeps its notification post.
        assertTrue(body.contains("hasWaitingWork()"))
        assertTrue(body.contains("clearProgressNotificationIfIdle()"))
        assertFalse(body.contains("pauseAllActive"))
        assertFalse(body.contains("stopService"))
        assertFalse(body.contains("cancelProgress"))
        assertFalse(body.contains("DownloadStatus.PAUSED"))
    }

    @Test
    fun pumpAndServiceRaise_haveNoPanicGate() {
        val manager = mainSource("downloads/DownloadManager.kt")
        val pumpStart = manager.indexOf("internal fun pump()")
        val pump = manager.substring(pumpStart, pumpStart + 600)
        assertFalse(pump.contains("panicShutdown"))
        val raiseStart = manager.indexOf(
            "internal fun ensureDownloadServiceRunning"
        )
        val raise = manager.substring(raiseStart, raiseStart + 900)
        assertTrue(raise.contains("if (!hasActiveWork()) return false"))
        assertFalse(raise.contains("panicShutdown"))
    }

    // ---- Service lifecycle ----

    @Test
    fun service_onTaskRemovedKeepsRunningAndReasserts() {
        val service = mainSource("downloads/DownloadService.kt")
        val start = service.indexOf("override fun onTaskRemoved")
        val end = service.indexOf("override fun onDestroy", start)
        assertTrue(start >= 0 && end > start)
        val body = service.substring(start, end)
        assertTrue(body.contains("DownloadTaskRemovedAction.KEEP_RUNNING"))
        assertTrue(body.contains("DownloadManager.pump()"))
        assertTrue(body.contains("refreshProgressNotification(force = true)"))
        // Delayed second re-assert + throttled re-raise.
        assertTrue(body.contains("TASK_REMOVED_REASSERT_MS"))
        assertTrue(body.contains("ensureDownloadServiceRunning"))
        assertFalse(body.contains("pauseAllActive"))
        assertFalse(body.contains("cancelProgress"))
    }

    @Test
    fun service_startsStayStickyAndDestroyHandsToFallback() {
        val service = mainSource("downloads/DownloadService.kt")
        assertFalse(service.contains("START_NOT_STICKY"))
        assertTrue(service.contains("return START_STICKY"))
        val start = service.indexOf("override fun onDestroy")
        val end = service.indexOf(
            "private fun startForegroundCompat", start
        )
        assertTrue(start >= 0 && end > start)
        val body = service.substring(start, end)
        // Active work: fallback post + re-raise. Waiting
        // work: fallback post. Only idle clears the set.
        assertTrue(body.contains("if (DownloadManager.hasActiveWork())"))
        assertTrue(body.contains("activateProgressFallback()"))
        assertTrue(body.contains("ensureDownloadServiceRunning"))
        assertTrue(body.contains("else if (DownloadManager.hasWaitingWork())"))
        assertFalse(body.contains("panicShutdown"))
    }

    @Test
    fun service_pauseAllOnlyForFgsTimeout() {
        val service = mainSource("downloads/DownloadService.kt")
        // Exactly one pauseAllActive: the Android 15 dataSync
        // budget onTimeout, never panic/task removal.
        assertEquals(
            1, service.split("pauseAllActive()").size - 1
        )
        val timeout = service.indexOf("override fun onTimeout")
        val pause = service.indexOf("pauseAllActive()")
        assertTrue(timeout >= 0 && pause > timeout)
        assertTrue(pause < service.indexOf("override fun onTaskRemoved"))
    }

    // ---- Manifest + reopen ----

    @Test
    fun manifest_serviceStopWithTaskFalse() {
        val manifest = sourceText("app/src/main/AndroidManifest.xml")
        val svc = manifest.indexOf(".downloads.DownloadService")
        assertTrue(svc >= 0)
        val block = manifest.substring(svc, svc + 300)
        assertTrue(block.contains("android:stopWithTask=\"false\""))
        assertTrue(
            block.contains("android:foregroundServiceType=\"dataSync\"")
        )
    }

    @Test
    fun reopen_reassertsDownloadsInsteadOfLiftingPanicFlag() {
        val main = mainSource("MainActivity.kt")
        assertTrue(main.contains("ensureDownloadsKeepRunning"))
        assertTrue(main.contains("forceServiceReassert = false"))
        assertFalse(main.contains("clearPanicShutdown"))
    }
}
