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
        // No shake: Home/Favourites (no extra) vs Discover Live
        // TV tab (40dp help overlay) vs standalone Live TV (40dp
        // actions) place every element at the same x/width, at
        // the 312dp phone pill interior (HeaderOrderRound72Test
        // geometry) and the 880dp TV interior (48dp refresh).
        fun layout(
            width: Float, button: Float,
            extraWidth: Float, extraPreferredX: Float
        ) = HeaderOrderLogic.layout(
            order = HeaderOrderLogic.DEFAULT_ORDER,
            widthPx = width,
            titleReservedPx = width * 0.38f,
            logoPx = 48f,
            buttonPx = button,
            extraWidthPx = extraWidth,
            extraPreferredXPx = extraPreferredX,
            gapPx = 8f
        )
        val phoneNone = layout(312f, 40f, 0f, 0f)
        val phoneOverlay = layout(
            312f, 40f, 40f, 312f - (40f * 2 + 8f) - 8f - 40f)
        val phoneActions = layout(
            312f, 40f, 40f, 312f - (40f * 2 + 8f) - 40f)
        val tvNone = layout(880f, 48f, 0f, 0f)
        val tvRefresh = layout(
            880f, 48f, 48f, 880f - (48f * 2 + 8f) - 48f)
        for ((a, b) in listOf(
            phoneNone to phoneOverlay,
            phoneNone to phoneActions,
            tvNone to tvRefresh
        )) {
            assertEquals(a.positions, b.positions)
            assertEquals(a.widths, b.widths)
        }
    }
}
