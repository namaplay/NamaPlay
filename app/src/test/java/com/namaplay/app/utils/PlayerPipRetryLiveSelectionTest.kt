package com.namaplay.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Round 110 — player PiP audio stop, auto-retry budget reset,
 * live playback behind the window, and distinct Live TV
 * country/category selection remembering. The lifecycle wiring
 * lives in the Activity/ViewModel (Android), so it is pinned by
 * source census like the other round tests; the reset rule
 * itself is pure.
 */
class PlayerPipRetryLiveSelectionTest {

    @Test
    fun `auto retry budget resets only after sustained playing`() {
        assertFalse(PlaybackSupport.shouldResetAutoRetry(0, 60_000L))
        assertFalse(
            PlaybackSupport.shouldResetAutoRetry(
                2, PlaybackSupport.AUTO_RETRY_RESET_PLAYING_MS - 1
            )
        )
        assertTrue(
            PlaybackSupport.shouldResetAutoRetry(
                2, PlaybackSupport.AUTO_RETRY_RESET_PLAYING_MS
            )
        )
        assertTrue(PlaybackSupport.shouldResetAutoRetry(1, 3_600_000L))
    }

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        fail("$relative not found")
        error("unreachable")
    }

    @Test
    fun `pip dismiss stops audio via onStop and retry stays gated`() {
        val player = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        // onStop (PiP dismissed / window gone) pauses + persists.
        val onStop = player.substringAfter("override fun onStop()")
            .substringBefore("override fun onPictureInPictureModeChanged")
        assertTrue(onStop.contains("playWhenReady = false"))
        assertTrue(onStop.contains("persistPlayback"))
        assertTrue(onStop.contains("playerForegroundState.value = false"))
        // Entering PiP still keeps playing (onPause guard intact).
        assertTrue(player.contains("Build.VERSION.SDK_INT < Build.VERSION_CODES.N ||\n            !isInPictureInPictureMode"))
        // Auto-retry cannot resurrect audio behind the window.
        assertTrue(player.contains("if (!playerForeground) return@LaunchedEffect"))
        // Sustained-playing reset + fresh budget per source.
        assertTrue(player.contains("shouldResetAutoRetry"))
        assertTrue(player.contains("remember(effectiveVideoUrl, sourceType)"))
    }

    @Test
    fun `country and category selections remembered distinctly`() {
        val viewModel = sourceText(
            "app/src/main/java/com/namaplay/app/ui/tv/LiveTvViewModel.kt"
        )
        assertTrue(viewModel.contains("var selectedCountry"))
        assertTrue(viewModel.contains("var selectedCategory"))
        assertTrue(viewModel.contains("selectedCountry = country"))
        assertTrue(viewModel.contains("selectedCategory = category"))
        // Favourite URL refresh is wired into playlist loads.
        assertTrue(viewModel.contains("refreshFavoriteChannels("))
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/LiveTvScreen.kt"
        )
        assertTrue(screen.contains("selectedItem = viewModel.selectedCountry"))
        assertTrue(screen.contains("viewModel.selectedCategory"))
    }
}
