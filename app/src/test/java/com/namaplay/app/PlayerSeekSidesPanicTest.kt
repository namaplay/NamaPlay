package com.namaplay.app

import com.namaplay.app.utils.seekIconSides
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 117: panic disc (42dp/22dp X since round 119); seek icons
 * at the reference distance from centre; round 120: with
 * controls up both stay when one is tapped, controls hidden
 * a double-tap shows only the tapped side, option off still
 * shows that one side (off removes the standing pair).
 */
class PlayerSeekSidesPanicTest {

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
    fun seekSides_enabledPairStaysWhenOneTapped() {
        assertEquals(
            setOf(false, true),
            seekIconSides(null, true, true, true)
        )
        assertEquals(
            setOf(false, true),
            seekIconSides(true, true, true, true)
        )
        assertEquals(
            setOf(false, true),
            seekIconSides(false, true, true, true)
        )
        assertEquals(
            setOf(true), seekIconSides(true, false, true, true)
        )
    }

    @Test
    fun seekSides_disabledStillOneIconOnDoubleTap() {
        assertTrue(seekIconSides(null, true, true, false).isEmpty())
        assertEquals(
            setOf(false), seekIconSides(false, false, true, false)
        )
        assertEquals(
            setOf(true), seekIconSides(true, true, true, false)
        )
        assertTrue(seekIconSides(true, true, false, false).isEmpty())
    }

    @Test
    fun panic_sameSizeAsNeighbours() {
        val player = player()
        val button = player.substring(
            player.indexOf("private fun PanicCloseButton"),
            player.indexOf("fun VideoPlayerScreen")
        )
        // Round 119: 42dp disc / 22dp X in the 48dp target,
        // one default for top + locked (no 48dp override).
        assertTrue(button.contains(".size(48.dp)"))
        assertTrue(button.contains(".size(discSize)"))
        assertTrue(button.contains("= 42.dp"))
        assertTrue(button.contains(".size(22.dp)"))
        assertFalse(player.contains("discSize = 48.dp"))
        assertFalse(button.contains(".size(28.dp)"))
    }

    @Test
    fun seekIcons_referenceDistanceFromCentre() {
        val player = player()
        val section = player.substring(
            player.indexOf("val seekSides"),
            player.indexOf("While locked, only a small lock icon")
        )
        assertTrue(section.contains("0.22f"))
        assertTrue(section.contains("0.78f"))
        assertTrue(section.contains("absoluteOffset"))
        assertFalse(section.contains("padding(horizontal = 24.dp)"))
        // Only the computed sides are drawn.
        assertTrue(section.contains(".filter { it in seekSides }"))
    }

    @Test
    fun quickSeek_alwaysRaisesTappedSideOnly() {
        val player = player()
        val quickSeek = player.substring(
            player.indexOf("fun quickSeekBy"),
            player.indexOf(
                "detectTapGestures(",
                player.indexOf("fun quickSeekBy")
            )
        )
        assertTrue(quickSeek.contains("transientSeekForward = forward"))
        assertTrue(quickSeek.contains("showSeekIcons = true"))
        // Feedback is not gated on the standing-icons option.
        assertFalse(quickSeek.contains("quickSeekShowIcons"))
        assertFalse(quickSeek.contains("showControls = true"))
    }
}
