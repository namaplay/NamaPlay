package com.namaplay.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 48, items 2+3+4 — the fourth theme colour (card/button surface)
 * and the glassier alpha floors.
 *
 * The pure logic pinned here: effectiveSurfaceColor resolution (custom
 * pick wins, null = style default so existing users see no change),
 * surfaceTint's readability clamp (any pick — all ten presets plus
 * white/black extremes — keeps the fixed per-mode onSurface /
 * onSurfaceVariant text legible in dark and light), alpha preservation
 * (a tinted glass surface stays exactly as translucent as the style
 * surface; DEFAULT stays opaque), and the floor ordering that keeps
 * dialogs more opaque than chrome pills more opaque than cards, with
 * player dialogs above all of them. The Compose surfaces themselves
 * have no UI-test harness in this repo. */
class SurfaceColorRound48Test {

    // ---- effectiveSurfaceColor resolution ----

    @Test fun `no pick means style default surface`() {
        assertNull(ThemeSettings().effectiveSurfaceColor)
    }

    @Test fun `preset pick is the effective surface colour`() {
        val pick = colorOptions[3]
        assertEquals(pick, ThemeSettings(surfaceColor = pick).effectiveSurfaceColor)
    }

    @Test fun `custom pick wins over preset pick`() {
        val custom = Color(0xFF123456)
        val settings = ThemeSettings(surfaceColor = colorOptions[0], customSurfaceColor = custom)
        assertEquals(custom, settings.effectiveSurfaceColor)
    }

    // ---- surfaceTint readability clamp ----

    private val picks = colorOptions + listOf(Color.White, Color.Black, Color.Yellow)

    @Test fun `dark tint keeps white and variant text legible for every pick`() {
        // Style surfaces: DEFAULT dark surface/variant and glass dark surface.
        for (base in listOf(Color(0xFF1E1E1E), Color(0xFF2D2D2D), Color(0x47273249))) {
            for (pick in picks) {
                val tinted = surfaceTint(base, pick, dark = true)
                assertTrue("luminance ceiling for $pick on $base",
                    tinted.luminance() <= 0.15f)
                assertTrue("white text on $tinted from $pick",
                    contrastRatio(Color.White, tinted.copy(alpha = 1f)) >= 4.5f)
                assertTrue("variant text on $tinted from $pick",
                    contrastRatio(Color(0xFFE0E5F2), tinted.copy(alpha = 1f)) >= 4.0f)
            }
        }
    }

    @Test fun `light tint keeps dark and variant text legible for every pick`() {
        for (base in listOf(Color(0xFFFFFBFE), Color(0xFFE7E0EC), Color(0x52F7FAFF))) {
            for (pick in picks) {
                val tinted = surfaceTint(base, pick, dark = false)
                assertTrue("luminance floor for $pick on $base",
                    tinted.luminance() >= 0.49f)
                assertTrue("dark text on $tinted from $pick",
                    contrastRatio(Color(0xFF1C1B1F), tinted.copy(alpha = 1f)) >= 4.5f)
                assertTrue("variant text on $tinted from $pick",
                    contrastRatio(Color(0xFF49454F), tinted.copy(alpha = 1f)) >= 4.0f)
            }
        }
    }

    @Test fun `tint visibly moves the surface toward the pick`() {
        // A gold pick must read as a warm/gold card, not the neutral style
        // surface: red channel well above blue in both modes.
        val darkGold = surfaceTint(Color(0xFF1E1E1E), Color(0xFFFFD700), dark = true)
        assertTrue(darkGold.red > darkGold.blue + 0.15f)
        val lightNavy = surfaceTint(Color(0xFFFFFBFE), Color(0xFF1E3A8A), dark = false)
        assertTrue(lightNavy.blue > lightNavy.red + 0.05f)
    }

    @Test fun `tint preserves the base alpha exactly`() {
        // Glass stays glass, DEFAULT stays opaque.
        assertEquals(0x47 / 255f,
            surfaceTint(Color(0x47273249), Color(0xFFFFD700), dark = true).alpha, 0.001f)
        assertEquals(1f,
            surfaceTint(Color(0xFF1E1E1E), Color(0xFFFFD700), dark = true).alpha, 0.001f)
        assertEquals(0x52 / 255f,
            surfaceTint(Color(0x52F7FAFF), Color(0xFF1E3A8A), dark = false).alpha, 0.001f)
    }

    // ---- round 48 glass floors (items 2+4) ----

    @Test fun `glass floors are ordered cards chrome dialogs player`() {
        assertTrue(GlassCardAlphaFloor < ChromePillAlphaFloor)
        assertTrue(ChromePillAlphaFloor < GlassDialogAlphaFloor)
        val surface = Color(0x47273249)
        // Round 79, item 5: the dialog/sheet floor (0.90) now sits
        // ABOVE the player-dialog fills (0.80/0.82) — sheets sit
        // over readable text, player dialogs over video.
        assertTrue(GlassDialogAlphaFloor >
            playerDialogSurface(VisualStyle.NEON_GLASS, surface).alpha)
        assertTrue(playerDialogSurface(VisualStyle.GLASS, surface).alpha <
            playerDialogSurface(VisualStyle.NEON_GLASS, surface).alpha)
    }

    @Test fun `round 48 floors are glassier than round 47`() {
        // Round 47: cards 0.45, chrome 0.60, dialogs 0.78, player 0.88/0.90.
        assertTrue(GlassCardAlphaFloor < 0.45f)
        assertTrue(ChromePillAlphaFloor < 0.60f)
        // Round 79, item 5 supersedes the round-48 dialog drop:
        // 0.68 let background text read through the font sheet,
        // so the sheet/dialog floor is 0.90 (see GlassSurfaces).
        assertTrue(GlassDialogAlphaFloor >= 0.90f)
        val surface = Color(0x47273249)
        assertTrue(playerDialogSurface(VisualStyle.GLASS, surface).alpha < 0.88f)
        assertTrue(playerDialogSurface(VisualStyle.NEON_GLASS, surface).alpha < 0.90f)
    }

    @Test fun `player dialog surface leaves DEFAULT untouched`() {
        val surface = Color(0xFF1E1E1E)
        assertEquals(surface, playerDialogSurface(VisualStyle.DEFAULT, surface))
    }
}
