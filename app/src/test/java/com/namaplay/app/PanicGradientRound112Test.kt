package com.namaplay.app

import com.namaplay.app.utils.PanicButton
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 112: the player top-bar panic (quick-exit) icon is
 * separate from, and visually distinct from, its black-circle
 * neighbours — its own gradient disc plus extra separation,
 * in both the top bar and the locked-controls row.
 */
class PanicGradientRound112Test {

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

    @Test
    fun gradientPalette_isDistinctOpaqueAndWarm() {
        val colors = PanicButton.GRADIENT_COLORS_ARGB
        // A real gradient: at least two different stops.
        assertTrue(colors.size >= 2)
        assertEquals(colors.size, colors.toSet().size)
        for (argb in colors) {
            // Fully opaque, and neither the neighbours' black
            // disc nor the white icon colour.
            assertEquals(0xFFL, argb ushr 24)
            assertFalse(argb == 0xFF000000L)
            assertFalse(argb == 0xFFFFFFFFL)
            // Warm (red-dominant) so it reads as quick-exit,
            // not as another neutral control.
            val red = (argb ushr 16) and 0xFF
            val green = (argb ushr 8) and 0xFF
            val blue = argb and 0xFF
            assertTrue(red > green && red > blue)
        }
        assertTrue(PanicButton.EXTRA_SEPARATION_DP > 0)
    }

    @Test
    fun panicButton_usesGradientInTopBarAndLockedRow() {
        val player = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        // One shared gradient button, used at both sites
        // (definition + top bar + locked row).
        assertTrue(player.contains("Brush.linearGradient("))
        assertTrue(
            player.contains("PanicButton.GRADIENT_COLORS_ARGB")
        )
        assertEquals(
            3,
            Regex("PanicCloseButton\\(").findAll(player).count()
        )
        // Extra separation from the neighbours at both sites.
        assertEquals(
            2,
            Regex("PanicButton\\.EXTRA_SEPARATION_DP\\.dp")
                .findAll(player).count()
        )
        // The old discreet black-circle panic disc is gone:
        // the panic content description appears once, inside
        // the shared gradient button.
        assertEquals(
            1,
            Regex("panic_button_close_app").findAll(player).count()
        )
        // Title clearance grew with the separation so a long
        // title still never runs under the panic button
        // (portrait title moved below the row in the round-112
        // census; landscape clearance covers buttons + spacing
        // + extra separation + air).
        // Round 115 reformatted the clearance (episodes button
        // adds its own 56dp); the panic clearance itself is
        // still the first branch.
        val clearance = Regex(
            "end = \\(if \\(panicEnabled\\) \\{\\s*(\\d+)\\.dp"
        ).find(player)
        assertTrue(clearance != null)
        assertTrue(clearance!!.groupValues[1].toInt() >= 176)
    }
}
