package com.namaplay.app

import com.namaplay.app.data.model.VideoPlayerSettings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 118 player corrections from Jason's screenshots. */
class PlayerSeekAmountSpeedAutoplayTest {

    private fun source(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        throw AssertionError("$relative not found")
    }

    @Test
    fun seekAmount_generalAndQuickSeekAreUnified() {
        val fromGeneral = VideoPlayerSettings(
            seekTimeSeconds = 15,
            quickSeekSeconds = 5
        ).sanitized()
        assertEquals(15, fromGeneral.seekTimeSeconds)
        assertEquals(15, fromGeneral.quickSeekSeconds)

        val fromQuick = VideoPlayerSettings(
            seekTimeSeconds = 5,
            quickSeekSeconds = 15
        ).sanitized()
        assertEquals(15, fromQuick.seekTimeSeconds)
        assertEquals(15, fromQuick.quickSeekSeconds)
    }

    @Test
    fun seekIcons_hideAfterOneAndHalfSeconds() {
        val player = source(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        val effect = player.substring(
            player.indexOf("LaunchedEffect(seekIconsInteraction)"),
            player.indexOf("fun subtitleFileName")
        )
        assertTrue(effect.contains("delay(1_500L)"))
        assertFalse(effect.contains("delay(3_000L)"))
    }

    @Test
    fun panic_renderedDiscMatchesNeighbours() {
        val player = source(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        val button = player.substring(
            player.indexOf("private fun PanicCloseButton"),
            player.indexOf("fun VideoPlayerScreen")
        )
        // Round 119 supersedes the 48dp disc: 42dp / 22dp X,
        // locked call site uses the same default.
        assertTrue(button.contains("= 42.dp"))
        assertTrue(button.contains(".size(22.dp)"))
        assertFalse(player.contains("discSize = 48.dp"))
        assertFalse(player.contains("discSize = 40.dp"))
    }

    @Test
    fun speedDialog_wideAndCompact() {
        val player = source(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        val dialog = player.substring(
            player.indexOf("private fun PlayerSpeedDialog"),
            player.indexOf("private fun EpisodesBottomSheet")
        )
        assertTrue(dialog.contains("wide = true"))
        assertTrue(dialog.contains("headlineSmall"))
        assertFalse(dialog.contains("displaySmall"))
        val style = source(
            "app/src/main/java/com/namaplay/app/ui/theme/PlayerDialogStyle.kt"
        )
        assertTrue(style.contains("widthIn(max = 500.dp)"))
        assertTrue(style.contains("fillMaxWidth(0.86f)"))
    }

    @Test
    fun autoplay_hasSeparatePanelCard() {
        val panel = source(
            "app/src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )
        val playback = panel.substring(
            panel.indexOf("private fun PlaybackTab"),
            panel.indexOf("PanelSectionLabel(stringResource(R.string.player_sleep_timer)")
        )
        assertTrue(playback.contains("autoplay has its own card"))
        // Speed, autoplay, repeat-one and resume cards.
        assertEquals(
            4,
            Regex("PanelCard \\{").findAll(playback).count()
        )
        assertTrue(
            playback.indexOf("PanelToggleRow") >
                playback.indexOf("autoplay has its own card")
        )
    }
}
