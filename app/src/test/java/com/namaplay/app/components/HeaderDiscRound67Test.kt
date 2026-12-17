package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Round 67, item 5 — the language/theme header buttons flashed
 * dim/bright on bottom-bar section switches. The glyphs are opaque;
 * the translucent 0.08-alpha glass disc behind them double-
 * composited while the outgoing and incoming section header pills
 * overlapped at the identical position during the section cut.
 * The disc is now drawn as the opaque steady-state composite
 * ([headerDiscColor]) when the caller knows the backing colour.
 * There is no Compose UI-test harness in this repo, so these tests
 * pin the colour arithmetic: same shade at rest, fully opaque, and
 * invariant under double-draw. */
class HeaderDiscRound67Test {

    // Representative dark-glass values: near-white onSurface, pill
    // surface at the 0.55 chrome floor over a dark page background.
    private val onSurface = Color(0xFFE0E5F2)
    private val background = Color(0xFF0F1622)
    private val pill = Color(0xFF1C2739).copy(alpha = 0.55f)
    private val backing = pill.compositeOver(background)

    @Test fun `disc colour is fully opaque`() {
        assertEquals(1f, headerDiscColor(onSurface, backing).alpha, 0.001f)
    }

    @Test fun `disc colour matches the old translucent shade at rest`() {
        // Old rendering: onSurface 0.08 over pill over background.
        val oldShade = onSurface.copy(alpha = 0.08f)
            .compositeOver(pill)
            .compositeOver(background)
        val newShade = headerDiscColor(onSurface, backing)
        assertTrue(abs(oldShade.red - newShade.red) < 0.01f)
        assertTrue(abs(oldShade.green - newShade.green) < 0.01f)
        assertTrue(abs(oldShade.blue - newShade.blue) < 0.01f)
    }

    @Test fun `disc colour is invariant under double draw`() {
        // The section-cut overlap draws the disc twice; an opaque
        // disc composites to itself, so no brightening is possible.
        val disc = headerDiscColor(onSurface, backing)
        val doubled = disc.compositeOver(disc)
        assertEquals(disc.red, doubled.red, 0.001f)
        assertEquals(disc.green, doubled.green, 0.001f)
        assertEquals(disc.blue, doubled.blue, 0.001f)
        // The old translucent disc, by contrast, brightened on the
        // second draw — the flash Jason reported.
        val oldDisc = onSurface.copy(alpha = 0.08f)
        val oldDoubled = oldDisc.compositeOver(oldDisc.compositeOver(backing))
        val oldSingle = oldDisc.compositeOver(backing)
        assertTrue(oldDoubled.red > oldSingle.red)
    }
}
