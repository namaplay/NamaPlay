package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Round 77, item 3 — in the glass modes the left side of the
 * header slightly dimmed/brightened during the reorder long-press
 * drag. Causes fixed: the dragged element's opaque backing was
 * the raw scheme surface (a different shade from the 0.55-alpha
 * glass pill, appearing at pickup and vanishing on release), a
 * 12dp drag shadow dimmed the pill around the element, and the
 * language/theme IconButtons' pressed state layer washed over
 * the disc/pill during the hold then faded when the drag
 * cancelled the press. The backing is now [headerPillBackingColor]
 * — the pill's exact resting shade, opaque. No Compose UI-test
 * harness in this repo, so these tests pin the colour arithmetic:
 * opaque, same shade as the resting pill, invariant under
 * double-draw, DEFAULT identical to the old backing, and (the
 * bug) different from the old raw-surface backing in glass. */
class HeaderDragBackingRound77Test {

    // Representative dark-glass values (as HeaderDiscRound67Test):
    // pill surface at the 0.55 chrome floor over a dark page
    // background; light-glass pair for the brightening direction.
    private val darkSurface = Color(0xFF1C2739)
    private val darkBackground = Color(0xFF0F1622)
    private val darkPill = darkSurface.copy(alpha = 0.55f)
    private val lightSurface = Color(0xFFF7FAFF)
    private val lightBackground = Color(0xFFEDF1F8)
    private val lightPill = lightSurface.copy(alpha = 0.55f)

    @Test fun `backing is fully opaque in glass`() {
        assertEquals(1f, headerPillBackingColor(darkPill, darkBackground).alpha, 0.001f)
        assertEquals(1f, headerPillBackingColor(lightPill, lightBackground).alpha, 0.001f)
    }

    @Test fun `backing matches the resting pill shade`() {
        // Resting rendering: translucent pill over the background.
        // The drag backing must be that exact shade, so pickup and
        // release introduce no opacity step.
        for ((pill, background) in listOf(
            darkPill to darkBackground, lightPill to lightBackground)) {
            val resting = pill.compositeOver(background)
            val backing = headerPillBackingColor(pill, background)
            assertTrue(abs(resting.red - backing.red) < 0.001f)
            assertTrue(abs(resting.green - backing.green) < 0.001f)
            assertTrue(abs(resting.blue - backing.blue) < 0.001f)
        }
    }

    @Test fun `backing differs from the old raw surface backing in glass`() {
        // The bug: raw opaque surface is brighter than the resting
        // dark-glass pill (surface at 0.55 over a darker page) and
        // brighter than the resting light-glass pill too — the
        // dim/bright patch Jason saw. The new backing must not
        // equal it in either direction.
        val darkBacking = headerPillBackingColor(darkPill, darkBackground)
        assertTrue(darkBacking.red < darkSurface.red)
        assertTrue(darkBacking.blue < darkSurface.blue)
        val lightBacking = headerPillBackingColor(lightPill, lightBackground)
        assertTrue(lightBacking.red < lightSurface.red)
        assertTrue(lightBacking.blue < lightSurface.blue)
    }

    @Test fun `backing is invariant under double draw`() {
        // Dragged over a neighbour / overlapped frames: an opaque
        // backing composites to itself, so it cannot brighten.
        val backing = headerPillBackingColor(darkPill, darkBackground)
        val doubled = backing.compositeOver(backing)
        assertEquals(backing.red, doubled.red, 0.001f)
        assertEquals(backing.green, doubled.green, 0.001f)
        assertEquals(backing.blue, doubled.blue, 0.001f)
    }

    @Test fun `DEFAULT backing is identical to the old raw surface`() {
        // DEFAULT pill = opaque surface; backing over any
        // background is the surface itself, exactly as before.
        val backing = headerPillBackingColor(darkSurface, darkBackground)
        assertEquals(darkSurface.red, backing.red, 0.001f)
        assertEquals(darkSurface.green, backing.green, 0.001f)
        assertEquals(darkSurface.blue, backing.blue, 0.001f)
        assertEquals(1f, backing.alpha, 0.001f)
    }
}
