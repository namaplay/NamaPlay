package com.namaplay.app

import com.namaplay.app.utils.seekIconSides
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 116 player corrections: seek icons show/hide with the
 * controls (double-tap alone still shows only the icons),
 * moderate panic disc, episodes between lock and settings,
 * portrait prev/next left/right above the progress bar
 * with spaced bottom buttons,
 * landscape unchanged.
 */
class PlayerSeekVisibilityEpisodesTest {

    private fun player(): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        val relative =
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    @Test
    fun seekIcons_withControlsAndAloneOnDoubleTap() {
        assertTrue(
            seekIconSides(null, true, true, true) ==
                setOf(false, true)
        )
        assertTrue(
            seekIconSides(true, false, true, true) == setOf(true)
        )
        assertTrue(seekIconSides(null, false, true, true).isEmpty())
        val player = player()
        // Auto-hide takes the icons down with the controls.
        assertTrue(
            player.contains("transientSeekForward = null")
        )
        // Double-tap never opens the full controls.
        val quickSeek = player.substring(
            player.indexOf("fun quickSeekBy"),
            player.indexOf(
                "detectTapGestures(",
                player.indexOf("fun quickSeekBy")
            )
        )
        assertFalse(quickSeek.contains("showControls = true"))
    }

    @Test
    fun panic_moderateDisc() {
        val player = player()
        val button = player.substring(
            player.indexOf("private fun PanicCloseButton"),
            player.indexOf("fun VideoPlayerScreen")
        )
        // Round 119: 42dp disc / 22dp X, top and locked.
        assertTrue(button.contains(".size(discSize)"))
        assertTrue(button.contains("= 42.dp"))
        assertTrue(button.contains(".size(22.dp)"))
        assertFalse(button.contains(".size(28.dp)"))
    }

    @Test
    fun episodes_betweenLockAndSettings() {
        val player = player()
        val lock = player.indexOf("Icons.Default.Lock,")
        val episodes = player.indexOf("R.string.player_episode_list")
        val settings = player.indexOf("Icons.Default.Settings,")
        assertTrue(lock in 0 until episodes)
        assertTrue(episodes < settings)
    }

    @Test
    fun portraitPrevNextAboveProgressLandscapeBottom() {
        val player = player()
        // Portrait prev/next left/right above the progress
        // bar, gated on portrait + series, before the seek bar.
        val portraitRow = player.indexOf(
            "if (!isLiveTv && isPortrait && seriesId != null)"
        )
        val seekBar = player.indexOf("PlayerSeekBar(")
        assertTrue(portraitRow in 0 until seekBar)
        assertTrue(
            player.substring(portraitRow, seekBar)
                .contains("Arrangement.SpaceBetween")
        )
        // Bottom row prev/next landscape only.
        assertTrue(
            player.contains("if (!isLiveTv && seriesId != null && !isPortrait)")
        )
        // Portrait bottom buttons: full size, real gaps.
        assertTrue(player.contains("val footerButtonSize = 48.dp"))
        assertTrue(player.contains("isPortrait -> 8.dp"))
    }
}
