package com.namaplay.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Default colours plan:
 *  - fresh primary stays indigo #4F46E5, fresh secondary becomes
 *    slate #536878, and every saved primary/secondary choice is
 *    preserved exactly (no migration, no rewrite);
 *  - DEFAULT is a neutral slate family in dark and light, with a
 *    neutral outline pair;
 *  - the surfaceContainer family and secondaryContainer are
 *    derived from those neutral surfaces in DEFAULT, so Material's
 *    lavender baseline tones no longer leak in;
 *  - Glass and Neon Glass palettes are unchanged.
 */
class DefaultColoursTest {

    // ---- Fresh defaults, saved choices preserved ----

    @Test fun `fresh primary is indigo and fresh secondary is slate`() {
        assertEquals(Color(0xFF4F46E5), defaultPrimaryColor)
        assertEquals(Color(0xFF536878), defaultSecondaryColor)
        assertEquals(defaultPrimaryColor, ThemeSettings().primaryColor)
        assertEquals(defaultSecondaryColor, ThemeSettings().secondaryColor)
    }

    @Test fun `absent stored colours resolve to fresh indigo and slate`() {
        var persisted = false
        val (primary, secondary) = normalizeStoredThemeColors(null, null) { _, _ ->
            persisted = true
        }
        assertEquals(Color(0xFF4F46E5), primary)
        assertEquals(Color(0xFF536878), secondary)
        assertFalse("fresh defaults need no rewrite", persisted)
    }

    @Test fun `saved secondary choices are preserved exactly`() {
        // The old fresh secondary (indigo), the former periwinkle,
        // and an arbitrary custom pick all survive untouched.
        for (saved in listOf(
            Color(0xFF4F46E5), Color(0xFF838FDA), Color(0xFF123456)
        )) {
            var persisted = false
            val (primary, secondary) = normalizeStoredThemeColors(
                saved.toArgb(), saved.toArgb()) { _, _ -> persisted = true }
            assertEquals(saved, primary)
            assertEquals(saved, secondary)
            assertFalse("saved $saved must not be rewritten", persisted)
        }
    }

    // ---- DEFAULT neutral slate palette ----

    @Test fun `default dark palette is the neutral slate family`() {
        val palette = stylePalette(VisualStyle.DEFAULT, dark = true)
        assertEquals(Color(0xFF0B0E13), palette.background)
        assertEquals(Color(0xFF1C2534), palette.surface)
        assertEquals(Color(0xFF2A3548), palette.surfaceVariant)
        assertEquals(Color(0xFFC7D0DE), palette.onSurfaceVariant)
        assertEquals(Color(0xFF475569), palette.outline)
        assertEquals(Color(0xFF2E3A4D), palette.outlineVariant)
    }

    @Test fun `default light palette is the neutral slate family`() {
        val palette = stylePalette(VisualStyle.DEFAULT, dark = false)
        assertEquals(Color(0xFFF7F9FC), palette.background)
        assertEquals(Color(0xFFFFFFFF), palette.surface)
        assertEquals(Color(0xFFE9EEF5), palette.surfaceVariant)
        assertEquals(Color(0xFF475569), palette.onSurfaceVariant)
        assertEquals(Color(0xFF94A3B8), palette.outline)
        assertEquals(Color(0xFFD9E1EC), palette.outlineVariant)
    }

    @Test fun `default variant text is legible on every default surface`() {
        for (dark in listOf(true, false)) {
            val palette = stylePalette(VisualStyle.DEFAULT, dark)
            for (surface in listOf(
                palette.background, palette.surface, palette.surfaceVariant
            )) {
                assertTrue(
                    "variant text on $surface (dark=$dark)",
                    contrastRatio(palette.onSurfaceVariant, surface) >= 4.5f)
            }
        }
    }

    // ---- Derived containers: neutral, no lavender leak ----

    private fun assertNeutralSlate(color: Color, role: String) {
        // Slate family: blue >= green >= red. Material's lavender
        // baseline tones have red > green, which is the leak.
        assertTrue("$role $color is neutral slate",
            color.blue >= color.green && color.green >= color.red)
    }

    @Test fun `default containers derive neutrally in dark and light`() {
        for (dark in listOf(true, false)) {
            val palette = stylePalette(VisualStyle.DEFAULT, dark)
            val containers = derivedContainerColors(
                palette.background, palette.surface,
                palette.surfaceVariant, dark)
            // The anchor roles are the palette surfaces themselves.
            assertEquals(palette.surface, containers.surfaceContainer)
            assertEquals(palette.surfaceVariant, containers.surfaceContainerHigh)
            assertEquals(palette.surfaceVariant, containers.surfaceBright)
            assertEquals(palette.surfaceVariant, containers.secondaryContainer)
            // Every derived role stays in the neutral slate family
            // and fully opaque in DEFAULT.
            val roles = listOf(
                "surfaceContainerLowest" to containers.surfaceContainerLowest,
                "surfaceContainerLow" to containers.surfaceContainerLow,
                "surfaceContainer" to containers.surfaceContainer,
                "surfaceContainerHigh" to containers.surfaceContainerHigh,
                "surfaceContainerHighest" to containers.surfaceContainerHighest,
                "surfaceBright" to containers.surfaceBright,
                "surfaceDim" to containers.surfaceDim,
                "secondaryContainer" to containers.secondaryContainer
            )
            for ((role, color) in roles) {
                assertNeutralSlate(color, "$role (dark=$dark)")
                assertEquals("$role alpha (dark=$dark)", 1f, color.alpha, 0.001f)
            }
            // Elevation order: lowest sits between background and
            // surface, highest steps past the variant away from the
            // background (lighter in dark, darker in light).
            assertTrue(
                "lowest between background and surface (dark=$dark)",
                contrastRatio(
                    containers.surfaceContainerLowest, palette.background) <=
                    contrastRatio(palette.surface, palette.background))
            if (dark) {
                assertTrue(containers.surfaceContainerHighest.red >
                    palette.surfaceVariant.red)
            } else {
                assertTrue(containers.surfaceContainerHighest.red <
                    palette.surfaceVariant.red)
            }
        }
    }

    @Test fun `default dark derived containers match the slate steps`() {
        val palette = stylePalette(VisualStyle.DEFAULT, dark = true)
        val containers = derivedContainerColors(
            palette.background, palette.surface, palette.surfaceVariant,
            dark = true)
        // Lerps of #1C2534 toward #0B0E13 / #2A3548 toward white,
        // pinned to the 8-bit step.
        assertColorClose(Color(0xFF161D28), containers.surfaceContainerLowest)
        assertColorClose(Color(0xFF19212E), containers.surfaceContainerLow)
        assertColorClose(Color(0xFF3B4557), containers.surfaceContainerHighest)
    }

    @Test fun `default light derived containers match the slate steps`() {
        val palette = stylePalette(VisualStyle.DEFAULT, dark = false)
        val containers = derivedContainerColors(
            palette.background, palette.surface, palette.surfaceVariant,
            dark = false)
        assertColorClose(Color(0xFFFCFDFE), containers.surfaceContainerLowest)
        assertColorClose(Color(0xFFFEFEFE), containers.surfaceContainerLow)
        assertColorClose(Color(0xFFD6DBE1), containers.surfaceContainerHighest)
    }

    // ---- Glass / Neon unchanged ----

    @Test fun `glass palettes are unchanged in dark and light`() {
        val dark = stylePalette(VisualStyle.GLASS, dark = true)
        assertEquals(Color(0xFF101624), dark.background)
        assertEquals(Color(0x47273249), dark.surface)
        assertEquals(Color(0x52384560), dark.surfaceVariant)
        assertEquals(Color(0xFFE0E5F2), dark.onSurfaceVariant)
        assertNull(dark.outline)
        assertNull(dark.outlineVariant)

        val light = stylePalette(VisualStyle.GLASS, dark = false)
        assertEquals(Color(0xFFE5EEFA), light.background)
        assertEquals(Color(0x52F7FAFF), light.surface)
        assertEquals(Color(0x5CDAE7F5), light.surfaceVariant)
        assertEquals(Color(0xFF3E475A), light.onSurfaceVariant)
        assertNull(light.outline)
        assertNull(light.outlineVariant)
    }

    @Test fun `neon palettes are unchanged in dark and light`() {
        val dark = stylePalette(VisualStyle.NEON_GLASS, dark = true)
        assertEquals(Color(0xFF060919), dark.background)
        assertEquals(Color(0x47142039), dark.surface)
        assertEquals(Color(0x521C2A49), dark.surfaceVariant)
        assertEquals(Color(0xFFE0E5F2), dark.onSurfaceVariant)
        assertNull(dark.outline)
        assertNull(dark.outlineVariant)

        val light = stylePalette(VisualStyle.NEON_GLASS, dark = false)
        assertEquals(Color(0xFFEAF0FF), light.background)
        assertEquals(Color(0x52F2F5FF), light.surface)
        assertEquals(Color(0x5CDCE3F9), light.surfaceVariant)
        assertEquals(Color(0xFF39415A), light.onSurfaceVariant)
        assertNull(light.outline)
        assertNull(light.outlineVariant)
    }

    @Test fun `glass container derivation keeps the glass alpha`() {
        // Round-48 behaviour, preserved: containers derived from the
        // translucent glass surfaces stay exactly as translucent.
        for (style in listOf(VisualStyle.GLASS, VisualStyle.NEON_GLASS)) {
            for (dark in listOf(true, false)) {
                val palette = stylePalette(style, dark)
                val containers = derivedContainerColors(
                    palette.background, palette.surface,
                    palette.surfaceVariant, dark)
                assertEquals(palette.surface.alpha,
                    containers.surfaceContainerLowest.alpha, 0.001f)
                assertEquals(palette.surface, containers.surfaceContainer)
                assertEquals(palette.surfaceVariant,
                    containers.surfaceContainerHigh)
            }
        }
    }

    // Compose lerp interpolates in linear colour space, so derived
    // steps land a few 8-bit steps from the naive sRGB lerp; pin
    // them within a small per-channel tolerance instead of exact.
    private fun assertColorClose(expected: Color, actual: Color) {
        val e = expected.toArgb(); val a = actual.toArgb()
        for (shift in listOf(16, 8, 0)) {
            val diff = kotlin.math.abs(((e shr shift) and 0xFF) - ((a shr shift) and 0xFF))
            assertTrue("channel diff $diff for $actual vs $expected", diff <= 6)
        }
        assertEquals(expected.alpha, actual.alpha, 0.001f)
    }
}
