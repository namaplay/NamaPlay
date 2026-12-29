package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.namaplay.app.ui.theme.VisualStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Round 80, item 6 — glass header pill too dark/matte after
 * round 79 (Jason's screenshot: dark slate pill on a lighter
 * bluish backdrop; flash itself fixed). Cause: round 79
 * composited the 0.55 pill over the flat page background, but
 * the pill actually sits over the StyleBackdrop gradient band
 * (background lerped 0.30 toward the primary, Theme.kt) plus
 * glow — compositing over flat background discarded that
 * lightening. [headerGlassPillColor] composites over the
 * gradient-band colour instead: lighter/bluer, still fully
 * opaque (round-79 no-flash invariant), DEFAULT exact.
 * Values below are the real Theme.kt schemes with the default
 * periwinkle accent as readableAccent leaves it in each mode.
 */
class HeaderLightenTest {

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance(); val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    private fun assertShade(expected: Color, actual: Color) {
        // 0.02: compositeOver blends in linear space, a few
        // counts off the naive sRGB estimate.
        assertTrue(abs(expected.red - actual.red) < 0.02f)
        assertTrue(abs(expected.green - actual.green) < 0.02f)
        assertTrue(abs(expected.blue - actual.blue) < 0.02f)
    }

    // Dark Glass: surface 0x273249 at the 0.55 chrome floor,
    // background 0x101624, primary ~0xA9B8E8.
    private val darkPill = Color(0xFF273249).copy(alpha = 0.55f)
    private val darkBackground = Color(0xFF101624)
    private val darkPrimary = Color(0xFFA9B8E8)

    // Dark Neon: surface 0x142039, background 0x060919.
    private val neonPill = Color(0xFF142039).copy(alpha = 0.55f)
    private val neonBackground = Color(0xFF060919)

    // Light Glass: surface 0xF7FAFF, background 0xE5EEFA,
    // primary darkened by readableAccent to ~0x3D5A99.
    private val lightPill = Color(0xFFF7FAFF).copy(alpha = 0.55f)
    private val lightBackground = Color(0xFFE5EEFA)
    private val lightPrimary = Color(0xFF3D5A99)

    @Test fun `dark glass pill is lighter and bluer than before`() {
        val previousPill = headerPillBackingColor(darkPill, darkBackground)
        val lightenedPill = headerGlassPillColor(
            darkPill, darkBackground, darkPrimary, VisualStyle.GLASS)
        assertShade(Color(0xFF1D2538), previousPill)
        assertShade(Color(0xFF313B53), lightenedPill)
        assertTrue(lightenedPill.luminance() > previousPill.luminance() * 1.8f)
        assertTrue(lightenedPill.blue > previousPill.blue)
        // Still a step darker than the backdrop band behind it,
        // so the pill reads as matte glass on the backdrop.
        assertTrue(lightenedPill.luminance() < Color(0xFF3E475F).luminance())
    }

    @Test fun `dark neon pill lightens the same way`() {
        val previousPill = headerPillBackingColor(neonPill, neonBackground)
        val lightenedPill = headerGlassPillColor(
            neonPill, neonBackground, darkPrimary,
            VisualStyle.NEON_GLASS)
        assertShade(Color(0xFF0E162B), previousPill)
        assertShade(Color(0xFF242D47), lightenedPill)
        assertTrue(lightenedPill.luminance() > previousPill.luminance())
    }

    @Test fun `light glass pill takes the backdrop tint not near-white`() {
        val previousPill = headerPillBackingColor(lightPill, lightBackground)
        val lightenedPill = headerGlassPillColor(
            lightPill, lightBackground, lightPrimary, VisualStyle.GLASS)
        assertShade(Color(0xFFEFF5FD), previousPill)
        assertShade(Color(0xFFD8E1F0), lightenedPill)
        // Darker/more saturated than round 79, like the real
        // backdrop band in light mode; title stays readable.
        assertTrue(lightenedPill.luminance() < previousPill.luminance())
        assertTrue(contrast(lightPrimary, lightenedPill) >= 4.5f)
    }

    @Test fun `pill stays opaque and invariant under double draw`() {
        for ((pill, background, primary) in listOf(
            Triple(darkPill, darkBackground, darkPrimary),
            Triple(lightPill, lightBackground, lightPrimary)
        )) {
            val body = headerGlassPillColor(
                pill, background, primary, VisualStyle.GLASS)
            assertEquals(1f, body.alpha, 0.001f)
            // Two section headers overlapping / Neon glow pulse
            // behind: opaque over anything is itself.
            for (behind in listOf(Color.White, Color.Black, body)) {
                val drawn = body.compositeOver(behind)
                assertEquals(body.red, drawn.red, 0.001f)
                assertEquals(body.green, drawn.green, 0.001f)
                assertEquals(body.blue, drawn.blue, 0.001f)
            }
        }
    }

    @Test fun `default pill is returned exactly`() {
        val opaque = Color(0xFF1E1E1E)
        val body = headerGlassPillColor(
            opaque, darkBackground, darkPrimary, VisualStyle.DEFAULT)
        assertEquals(opaque.red, body.red, 0.001f)
        assertEquals(opaque.green, body.green, 0.001f)
        assertEquals(opaque.blue, body.blue, 0.001f)
        assertEquals(1f, body.alpha, 0.001f)
    }

    @Test fun `title and glyphs stay readable on the lightened pill`() {
        // Dark Glass default accent: title (full primary, large
        // bold) and the toned language/theme glyph on its disc.
        val body = headerGlassPillColor(
            darkPill, darkBackground, darkPrimary, VisualStyle.GLASS)
        assertTrue(contrast(darkPrimary, body) >= 4.5f)
        val disc = headerDiscColor(Color.White, body)
        val glyph = headerGlyphColor(
            darkPrimary, Color.White, VisualStyle.GLASS, body)
        assertTrue(contrast(glyph, disc) >= 3f)
        // Worst preset accent for the title in light glass is
        // magenta (readableAccent leaves ~0xC70076): still well
        // clear of the 3:1 large-text bar on the tinted pill.
        val magenta = Color(0xFFC70076)
        val lightBody = headerGlassPillColor(
            lightPill, lightBackground, magenta, VisualStyle.GLASS)
        assertTrue(contrast(magenta, lightBody) >= 4f)
    }

    @Test fun `custom background tint flows through the composite`() {
        // A picked background colour reaches the scheme
        // background (backgroundTint) and the backdrop gradient;
        // the pill composite follows it instead of pinning the
        // stock navy.
        val tintedBackground = Color(0xFF241A2E)
        val body = headerGlassPillColor(
            darkPill, tintedBackground, darkPrimary, VisualStyle.GLASS)
        val stock = headerGlassPillColor(
            darkPill, darkBackground, darkPrimary, VisualStyle.GLASS)
        assertTrue(body.red > stock.red)
        assertEquals(1f, body.alpha, 0.001f)
    }
}
