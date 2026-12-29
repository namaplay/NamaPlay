package com.namaplay.app

import com.namaplay.app.utils.seekIconSides
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 120: seek pair stays together with controls up;
 * speed card narrower and shorter, logic untouched. */
class PlayerSeekPairSpeedCardTest {
    private fun source(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val c = File(dir, relative)
            if (c.isFile) return c.readText()
            dir = dir.parentFile
        }
        throw AssertionError("$relative not found")
    }

    @Test
    fun seekPair_neitherHidesWhenControlsUp() {
        // Tapping either side, option on, controls up: both.
        assertEquals(setOf(false, true),
            seekIconSides(true, true, true, true))
        assertEquals(setOf(false, true),
            seekIconSides(false, true, true, true))
        // Controls hidden double-tap: only tapped side.
        assertEquals(setOf(true),
            seekIconSides(true, false, true, true))
        assertEquals(setOf(false),
            seekIconSides(false, false, true, true))
        // Option off: no standing pair, one icon on double-tap.
        assertTrue(seekIconSides(null, true, true, false).isEmpty())
        assertEquals(setOf(true),
            seekIconSides(true, true, true, false))
        // Quick seek off: nothing.
        assertTrue(seekIconSides(true, true, false, true).isEmpty())
    }

    @Test
    fun speedCard_narrowerShorterLogicUntouched() {
        val style = source(
            "app/src/main/java/com/namaplay/app/ui/theme/" +
                "PlayerDialogStyle.kt")
        assertTrue(style.contains("widthIn(max = 500.dp)"))
        assertTrue(style.contains("fillMaxWidth(0.86f)"))
        assertFalse(style.contains("620.dp"))
        val player = source(
            "app/src/main/java/com/namaplay/app/" +
                "VideoPlayerActivity.kt")
        val dialog = player.substring(
            player.indexOf("private fun PlayerSpeedDialog"),
            player.indexOf("Round 113 episodes sheet"))
        assertTrue(dialog.contains("headlineSmall"))
        assertTrue(dialog.contains("titleMedium"))
        assertTrue(dialog.contains(".width(64.dp)"))
        assertTrue(dialog.contains("dismissButton = {"))
        // Logic untouched: 0.25..4.0, 14 steps, presets row.
        assertTrue(dialog.contains("PLAYER_SPEED_MIN..PLAYER_SPEED_MAX"))
        assertTrue(dialog.contains("steps = 14"))
        assertTrue(dialog.contains("horizontalScroll"))
    }
}
