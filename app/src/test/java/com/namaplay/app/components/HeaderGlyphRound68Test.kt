package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.namaplay.app.ui.theme.VisualStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Round 68, item 1 — Jason: in the glass modes the language/theme
 * header icons became a bit too saturated/bold («کمی پر رنگ شده
 * اند») after the round-67 opaque disc. The glyph tint is now
 * toned in glass styles only ([headerGlyphColor]): primary at
 * [GlassHeaderGlyphAlpha] over the disc, composited opaque when
 * the disc backing is known so the round-67 no-flash invariant
 * (double-draw cannot change it) still holds. DEFAULT is full
 * primary, unchanged. No Compose UI-test harness in this repo, so
 * these tests pin the colour arithmetic. */
class HeaderGlyphRound68Test {

    // Representative dark-glass values (as HeaderDiscRound67Test):
    // a saturated accent, near-white onSurface, pill at the 0.55
    // chrome floor over a dark page background.
    private val primary = Color(0xFF26AF9C)
    private val onSurface = Color(0xFFE0E5F2)
    private val background = Color(0xFF0F1622)
    private val backing = Color(0xFF1C2739).copy(alpha = 0.55f)
        .compositeOver(background)

    @Test fun `DEFAULT keeps full primary exactly`() {
        for (backingOrNull in listOf(backing, null)) {
            assertEquals(primary, headerGlyphColor(
                primary, onSurface, VisualStyle.DEFAULT, backingOrNull))
        }
    }

    @Test fun `glass glyph with known backing is opaque and toned toward the disc`() {
        val disc = headerDiscColor(onSurface, backing)
        for (style in listOf(VisualStyle.GLASS, VisualStyle.NEON_GLASS)) {
            val glyph = headerGlyphColor(primary, onSurface, style, backing)
            assertEquals(1f, glyph.alpha, 0.001f)
            // Exactly primary at GlassHeaderGlyphAlpha over the disc:
            // every channel moved from primary toward the disc, none
            // past it, and the move is the stated fraction.
            val expected = primary.copy(alpha = GlassHeaderGlyphAlpha)
                .compositeOver(disc)
            assertTrue(abs(expected.red - glyph.red) < 0.001f)
            assertTrue(abs(expected.green - glyph.green) < 0.001f)
            assertTrue(abs(expected.blue - glyph.blue) < 0.001f)
            assertTrue(glyph != primary)
        }
    }

    @Test fun `glass glyph is invariant under double draw - no flash regression`() {
        // The section-cut overlap draws the header twice; an opaque
        // glyph composites to itself, so it cannot brighten or
        // saturate for a frame (the round-67 flash class).
        val glyph = headerGlyphColor(
            primary, onSurface, VisualStyle.GLASS, backing)
        val doubled = glyph.compositeOver(glyph)
        assertEquals(glyph.red, doubled.red, 0.001f)
        assertEquals(glyph.green, doubled.green, 0.001f)
        assertEquals(glyph.blue, doubled.blue, 0.001f)
    }

    @Test fun `glass glyph without backing is primary at the toned alpha`() {
        // Search headers: no known backing, plain alpha tint.
        for (style in listOf(VisualStyle.GLASS, VisualStyle.NEON_GLASS)) {
            val glyph = headerGlyphColor(primary, onSurface, style, null)
            assertEquals(GlassHeaderGlyphAlpha, glyph.alpha, 0.001f)
            assertEquals(primary.red, glyph.red, 0.001f)
            assertEquals(primary.green, glyph.green, 0.001f)
            assertEquals(primary.blue, glyph.blue, 0.001f)
        }
    }

    @Test fun `tone is a step, not a washout`() {
        // «کمی» — a bit: clearly toned, still mostly the accent.
        assertTrue(GlassHeaderGlyphAlpha in 0.70f..0.90f)
    }
}
