package com.namaplay.app

import android.view.KeyEvent
import com.namaplay.app.downloads.DownloadTaskRemovedAction
import com.namaplay.app.downloads.downloadTaskRemovedAction
import com.namaplay.app.utils.AppLockKeyAction
import com.namaplay.app.utils.appLockKeyAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 112 worker A: app-lock bypass (touch fall-through,
 * dialogs above the lock, player/TV keys + focus) and the
 * panic button killing active downloads. Round 113: panic
 * must not stop/pause downloads or clear their notification
 * at all (supersedes the round-112 parking). Plus: Settings
 * app-lock toggle
 * requires authentication before disabling.
 */
class AppLockPanicRound112WorkerATest {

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

    // ---- Locked key policy ----

    @Test
    fun lockedKeys_lockUiKeysPass() {
        listOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER
        ).forEach {
            assertEquals(
                "key $it", AppLockKeyAction.LOCK_UI, appLockKeyAction(it)
            )
        }
    }

    @Test
    fun lockedKeys_backMediaMenuSwallowed() {
        listOf(
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS
        ).forEach {
            assertEquals(
                "key $it", AppLockKeyAction.SWALLOW, appLockKeyAction(it)
            )
        }
    }

    @Test
    fun lockedKeys_volumePassesThrough() {
        assertEquals(
            AppLockKeyAction.PASS_THROUGH,
            appLockKeyAction(KeyEvent.KEYCODE_VOLUME_UP)
        )
        assertEquals(
            AppLockKeyAction.PASS_THROUGH,
            appLockKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN)
        )
    }

    // ---- Gate: touches / focus / semantics / back ----

    @Test
    fun gate_consumesTouchesBlocksFocusAndBack() {
        val gate = mainSource("screens/AppLockScreen.kt")
        // Touch barrier consuming in the Initial pass.
        assertTrue(gate.contains("PointerEventPass.Initial"))
        assertTrue(gate.contains("changes.forEach { it.consume() }"))
        // Content subtree unfocusable + semantics cleared.
        assertTrue(gate.contains("canFocus = !locked"))
        assertTrue(gate.contains("clearAndSetSemantics"))
        // Back swallowed while locked; Unlock takes focus.
        assertTrue(gate.contains("BackHandler {"))
        assertTrue(gate.contains("unlockFocus.requestFocus()"))
    }

    // ---- Dialogs/menus/sheets close when locked ----

    @Test
    fun windowSurfaces_dismissWhenAppLocked() {
        val glass = mainSource("ui/theme/GlassSurfaces.kt")
        val scaled = mainSource("ui/theme/ScaledWindowSurfaces.kt")
        // GlassAlertDialog + GlassDropdownMenu (PlayerAlertDialog
        // delegates to GlassAlertDialog).
        assertEquals(
            2, glass.split("if (dismissWindowWhenAppLocked").size - 1
        )
        // AppAlertDialog + AppDropdownMenu + AppModalBottomSheet
        // + AppDialog.
        assertEquals(
            4, scaled.split("if (dismissWindowWhenAppLocked").size - 1
        )
        // The helper really dismisses (caller state closes),
        // it does not merely hide the window until unlock.
        val appLock = mainSource("utils/AppLock.kt")
        assertTrue(appLock.contains("fun dismissWindowWhenAppLocked"))
        assertTrue(appLock.contains("if (locked) dismiss()"))
    }

    // ---- Player keys blocked while locked ----

    @Test
    fun player_dispatchKeyEventChecksAppLockFirst() {
        val player = mainSource("VideoPlayerActivity.kt")
        val dispatch = player.indexOf("override fun dispatchKeyEvent")
        val lockCheck = player.indexOf("if (AppLock.isLocked)", dispatch)
        val interaction = player.indexOf("markPlayerInteraction()", dispatch)
        assertTrue(dispatch >= 0)
        assertTrue(lockCheck in dispatch until interaction)
        assertTrue(player.contains("appLockKeyAction(event.keyCode)"))
    }

    // ---- Panic: no kill; downloads keep running (round 113) ----

    @Test
    fun panicClose_noProcessKill_keepsDownloadsFinishesTask() {
        val player = mainSource("VideoPlayerActivity.kt")
        val start = player.indexOf("private fun panicClose()")
        val end = player.indexOf("// Compose-observable states", start)
        assertTrue(start >= 0 && end > start)
        val body = player.substring(start, end)
        assertFalse(body.contains("killProcess("))
        // Round 113 supersedes round 112 parking: panic
        // re-asserts downloads, never parks/stops them.
        assertTrue(
            body.contains(
                "DownloadManager.ensureDownloadsKeepRunning"
            )
        )
        assertTrue(body.contains("forceServiceReassert = true"))
        assertFalse(body.contains("shutdownForPanicClose"))
        assertFalse(body.contains("pauseAllActive"))
        assertFalse(body.contains("stopService"))
        assertTrue(body.contains("finishAffinity()"))
        assertTrue(body.contains("finishAndRemoveTask()"))
        // Re-assert before the task finishes, while the
        // activity is still foreground (exempt FGS start).
        assertTrue(
            body.indexOf("ensureDownloadsKeepRunning") <
                body.indexOf("finishAffinity()")
        )
    }

    @Test
    fun panic_noShutdownFlagAnywhereInManagerOrService() {
        val manager = mainSource("downloads/DownloadManager.kt")
        val service = mainSource("downloads/DownloadService.kt")
        listOf(manager, service).forEach { src ->
            assertFalse(src.contains("panicShutdown"))
            assertFalse(src.contains("shutdownForPanicClose"))
            assertFalse(src.contains("clearPanicShutdown"))
        }
        // The keep-running path pumps + force-raises; it
        // never pauses, stops the service or clears posts.
        val start = manager.indexOf(
            "fun ensureDownloadsKeepRunning"
        )
        val end = manager.indexOf(
            "fun onDownloadServiceForegroundAsserted", start
        )
        assertTrue(start >= 0 && end > start)
        val body = manager.substring(start, end)
        assertTrue(body.contains("pump()"))
        assertTrue(
            body.contains("ensureDownloadServiceRunning(force = true)")
        )
        assertFalse(body.contains("pauseAllActive"))
        assertFalse(body.contains("stopService"))
        assertFalse(body.contains("cancelProgress"))
        assertFalse(body.contains("PAUSED"))
    }

    @Test
    fun taskRemoved_panicAndRecentsSwipeKeepRunning() {
        assertEquals(
            DownloadTaskRemovedAction.KEEP_RUNNING,
            downloadTaskRemovedAction(hasActiveWork = true)
        )
        assertEquals(
            DownloadTaskRemovedAction.STOP_SERVICE,
            downloadTaskRemovedAction(hasActiveWork = false)
        )
        val service = mainSource("downloads/DownloadService.kt")
        // No panic exception, no NOT_STICKY answer: every
        // start pumps and stays sticky.
        assertFalse(service.contains("START_NOT_STICKY"))
        assertTrue(service.contains("return START_STICKY"))
    }

    // ---- Settings: disabling app lock requires auth ----

    @Test
    fun settings_disablingAppLockRequiresAuthentication() {
        val settings = mainSource("screens/SettingsScreen.kt")
        val toggle = settings.indexOf("focusKey = \"settings-app-lock\"")
        assertTrue(toggle >= 0)
        val block = settings.substring(toggle, toggle + 4000)
        val auth = block.indexOf("AppLock.authenticate(")
        val disable = block.indexOf(
            "StorageUtils.setAppLockEnabled(\n                                            context, false"
        )
        assertTrue(auth >= 0)
        // The authenticated disable happens inside onSuccess,
        // after the prompt is shown — never before it.
        assertTrue(disable > auth)
        assertTrue(block.contains("onSuccess = {"))
        assertTrue(block.contains("appLockDisableAuthInFlight"))
    }
}
