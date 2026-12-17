package com.namaplay.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 76, item 6 — black font pick renders pale/grey.
 *
 * On dark surfaces a black pick must lighten (black on #121212 is
 * invisible), but container text previously reused that global
 * pale shade even on light containers where exact black is
 * readable, and font-settings content (preview digits, row
 * values, chip labels) used the softened onSurfaceVariant grey —
 * the round-73 white class mirrored. Container roles now derive
 * against their own container ([FontManager.readableFontColorOn])
 * and that content uses the primary text role. Surfaces below are
 * the exact Theme.kt values.
 */
class FontColorBlackRound76Test {

    // Theme.kt DEFAULT light: background/surface, surfaceVariant,
    // primaryContainer (primary @ 0.20 over surface).
    private val lightSurface = Color(0xFFFFFBFE)
    private val lightPrimaryContainer =
        Color(0xFF6650A4).copy(alpha = 0.20f).compositeOver(lightSurface)

    // Theme.kt DEFAULT dark + glass dark surfaces.
    private val darkSurface = Color(0xFF1E1E1E)
    private val darkPrimaryContainer =
        Color(0xFF8AB4F8).copy(alpha = 0.30f).compositeOver(darkSurface)
    private val glassDarkSurface =
        Color(0x47273249).compositeOver(Color(0xFF101624))

    @Test
    fun `black pick is exact black on light containers`() {
        assertEquals(
            Color.Black,
            FontManager.readableFontColorOn(Color.Black, lightPrimaryContainer)
        )
        assertEquals(
            Color.Black,
            FontManager.readableFontColorOn(Color.Black, lightSurface)
        )
        assertEquals(
            Color.Black,
            FontManager.readableFontColorOn(Color.Black, Color(0xFFE7E0EC))
        )
    }

    @Test
    fun `white pick is exact white on dark containers`() {
        assertEquals(
            Color.White,
            FontManager.readableFontColorOn(Color.White, darkPrimaryContainer)
        )
        assertEquals(
            Color.White,
            FontManager.readableFontColorOn(Color.White, glassDarkSurface)
        )
    }

    @Test
    fun `black pick on dark container is legible where global shade was not`() {
        // The global shade only had to clear the dark background
        // family; on the lighter primaryContainer composite it
        // fell under 4.5:1. Deriving against the container itself
        // restores legibility there (a paler shade on that one
        // surface, exact black on light ones — test above).
        val global = FontManager.readableFontColor(
            Color.Black, dark = true,
            listOf(Color(0xFF121212), darkSurface, Color(0xFF2D2D2D))
        )
        assertTrue(contrastRatio(global, darkPrimaryContainer) < 4.5f)
        val onContainer =
            FontManager.readableFontColorOn(Color.Black, darkPrimaryContainer)
        assertNotEquals(Color.Black, onContainer)
        assertTrue(contrastRatio(onContainer, darkPrimaryContainer) >= 4.5f)
    }

    @Test
    fun `black pick still lightens on dark background - boundary`() {
        // Literal black on the dark background would be invisible;
        // the readable derivation must still apply there.
        val readable = FontManager.readableFontColorOn(Color.Black, Color(0xFF121212))
        assertNotEquals(Color.Black, readable)
        assertTrue(contrastRatio(readable, Color(0xFF121212)) >= 4.5f)
    }

    @Test
    fun `coloured picks stay legible on containers in both modes`() {
        val picks = listOf(
            Color(0xFFFFD700), Color(0xFF8AB4F8),
            Color(0xFFE91E63), Color(0xFF4CAF50)
        )
        val containers = listOf(
            lightPrimaryContainer, darkPrimaryContainer, glassDarkSurface
        )
        for (pick in picks) for (container in containers) {
            val readable = FontManager.readableFontColorOn(pick, container)
            assertTrue(
                "pick $pick on $container -> $readable",
                contrastRatio(readable, container) >= 4.5f
            )
        }
    }
}
