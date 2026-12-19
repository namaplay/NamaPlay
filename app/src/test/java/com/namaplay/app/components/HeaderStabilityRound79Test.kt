package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.namaplay.app.utils.HeaderOrderLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Round 79, item 2 — header dim/bright/flash/shake in glass on
 * bottom-bar switches, worse after round 78's ExitTransition.None.
 * Layer inventory (see AppNavigation): the cut is instant, but the
 * header PILL BODY was still translucent (surface @0.55) — the
 * last translucent header layer after rounds 67/68/77 made discs,
 * glyphs and drag backing opaque. Any overlapping-headers frame
 * double-composites it brighter/whiter, and the Neon backdrop
 * glow pulse modulated it through the 45% showing through.
 *
 * The pill body now takes [headerPillBackingColor] — its opaque
 * resting shade. These tests pin: same shade at rest, fully
 * opaque, invariant under double-draw and under any backdrop
 * behind it, DEFAULT unchanged; and header element geometry
 * identical with/without a section's extra action at phone and
 * TV widths (no shake between sections).
 */
class HeaderStabilityRound79Test {

    // Representative dark-glass values (HeaderDiscRound67Test).
    private val background = Color(0xFF0F1622)
    private val pill = Color(0xFF1C2739).copy(alpha = 0.55f)

    // Representative light-glass values: near-white pill surface
    // at the 0.55 floor over a pale page background — the
    // "white/bright" case.
    private val lightBackground = Color(0xFFF4F6FB)
    private val lightPill = Color(0xFFFFFFFF).copy(alpha = 0.55f)

    @Test fun `pill body is fully opaque in glass`() {
        assertEquals(
            1f, headerPillBackingColor(pill, background).alpha, 0.001f)
        assertEquals(
            1f,
            headerPillBackingColor(lightPill, lightBackground).alpha,
            0.001f)
    }

    @Test fun `pill shade at rest is unchanged`() {
        // Old rendering over the flat page background.
        val oldShade = pill.compositeOver(background)
        val newShade = headerPillBackingColor(pill, background)
        assertTrue(abs(oldShade.red - newShade.red) < 0.001f)
        assertTrue(abs(oldShade.green - newShade.green) < 0.001f)
        assertTrue(abs(oldShade.blue - newShade.blue) < 0.001f)
    }

    @Test fun `pill is invariant under double draw`() {
        // Two section headers overlapping for a frame: opaque
        // over opaque is itself — no brightening possible.
        val body = headerPillBackingColor(pill, background)
        val doubled = body.compositeOver(body)
        assertEquals(body.red, doubled.red, 0.001f)
        assertEquals(body.green, doubled.green, 0.001f)
        assertEquals(body.blue, doubled.blue, 0.001f)
        // The old translucent body brightened on the second draw,
        // most visibly in light glass (toward white).
        val oldDoubled = lightPill.compositeOver(
            lightPill.compositeOver(lightBackground))
        val oldSingle = lightPill.compositeOver(lightBackground)
        assertTrue(oldDoubled.red > oldSingle.red)
        val newLight = headerPillBackingColor(lightPill, lightBackground)
        assertEquals(
            newLight.red, newLight.compositeOver(newLight).red, 0.001f)
    }

    @Test fun `pill is invariant over any backdrop`() {
        // Neon glow pulse / arriving content behind the pill can
        // no longer modulate its shade.
        val body = headerPillBackingColor(pill, background)
        for (behind in listOf(
            Color.White, Color.Black, Color(0xFFFFD54F), background)) {
            val drawn = body.compositeOver(behind)
            assertEquals(body.red, drawn.red, 0.001f)
            assertEquals(body.green, drawn.green, 0.001f)
            assertEquals(body.blue, drawn.blue, 0.001f)
        }
    }

    @Test fun `default opaque pill is unchanged`() {
        // DEFAULT: pillColor is the opaque surface; compositing
        // it over the background returns it exactly.
        val opaque = Color(0xFF1C2739)
        val body = headerPillBackingColor(opaque, background)
        assertEquals(opaque.red, body.red, 0.001f)
        assertEquals(opaque.green, body.green, 0.001f)
        assertEquals(opaque.blue, body.blue, 0.001f)
        assertEquals(1f, body.alpha, 0.001f)
    }

    @Test fun `element geometry identical with and without extra action`() {
        // No shake: Home/Favourites (no extra) vs Discover
        // Live TV tab (40dp help overlay) vs standalone Live
        // TV (40dp actions) place every element at the same
        // x/width, at the 312dp phone pill interior and the
        // 880dp TV interior (48dp refresh). Round 90: the
        // original fixed slots (title flush start, logo
        // centred, language+theme 8dp cluster at the end),
        // and the extra action is a fixed overlay at its
        // original spot before the cluster, so the slot
        // geometry does not depend on it at all.
        for ((width, button) in listOf(312f to 40f, 880f to 48f)) {
            val widths = HeaderOrderLogic.elementWidths(75f, 48f, button)
            val starts = HeaderOrderLogic.slotStarts(
                HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, width)
            assertEquals(0f, starts.getValue("title"), 0.01f)
            assertEquals(
                (width - 48f) / 2f, starts.getValue("logo"), 0.01f)
            assertEquals(
                width - button * 2f - 8f,
                starts.getValue("language"), 0.01f)
            assertEquals(
                width - button, starts.getValue("theme"), 0.01f)
            // Extra spot is a fixed logical x ending 8dp
            // before the original cluster (stacked overlay
            // 8dp further toward the centre).
            val actionsX = HeaderOrderLogic.extraActionLogicalX(
                width, button, 8f, button)
            assertEquals(
                starts.getValue("language") - 8f - button,
                actionsX, 0.01f)
            val overlayX = HeaderOrderLogic.extraActionLogicalX(
                width, button, 8f, button,
                offsetFromClusterPx = button + 8f)
            assertEquals(actionsX - button - 8f, overlayX, 0.01f)
        }
    }
}
