package com.namaplay.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import com.namaplay.app.data.model.FontSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 73, item 4 — DEFAULT theme, white font colour, grey card titles.
 *
 * Root cause pinned here: the poster/list/Continue-Watching card titles
 * carried no explicit colour, so they inherited the Material Card's
 * default content colour — onSurfaceVariant, the SECONDARY text role.
 * With a font colour picked, Theme.kt derives that role by softening
 * the pick toward the background ([FontManager.fontColorVariant]), so
 * a white pick rendered card titles grey (#B8B8B8 on dark DEFAULT)
 * while primary text (onSurface, the pick's readable shade) was exact
 * white. The fix gives those titles `color = onSurface` explicitly,
 * like the history/followed rows already had; the surfaces below are
 * the exact Theme.kt values the derivation runs against.
 *
 * Boundary that stays: the readable-shade derivation
 * ([FontManager.readableFontColor]) still darkens a white pick on
 * light surfaces (white on #FFFBFE would be invisible) and lightens a
 * black pick on dark ones, and the variant softening still applies to
 * genuinely secondary text (year/meta/captions). Only the title's role
 * was wrong. */
class FontColorCardTitleRound73Test {

    // Theme.kt DEFAULT dark: background / surface / surfaceVariant,
    // plus the primaryContainer composite text can sit on.
    private val defaultDarkSurfaces = listOf(
        Color(0xFF121212),
        Color(0xFF1E1E1E),
        Color(0xFF2D2D2D),
        Color(0xFF8AB4F8).copy(alpha = 0.30f).compositeOver(Color(0xFF1E1E1E))
    )

    // Theme.kt DEFAULT light.
    private val defaultLightSurfaces = listOf(
        Color(0xFFFFFBFE),
        Color(0xFFFFFBFE),
        Color(0xFFE7E0EC)
    )

    // Theme.kt glass dark / neon dark, translucency composited over
    // the background exactly as Theme.kt builds textSurfaces.
    private val glassDarkSurfaces = listOf(
        Color(0xFF101624),
        Color(0x47273249).compositeOver(Color(0xFF101624)),
        Color(0x52384560).compositeOver(Color(0xFF101624))
    )
    private val neonDarkSurfaces = listOf(
        Color(0xFF060919),
        Color(0x47142039).compositeOver(Color(0xFF060919)),
        Color(0x521C2A49).compositeOver(Color(0xFF060919))
    )

    @Test fun `white pick is exact white primary text on dark DEFAULT`() {
        // This is the colour card titles now take via onSurface.
        assertEquals(
            Color.White,
            FontManager.readableFontColor(Color.White, dark = true, defaultDarkSurfaces)
        )
    }

    @Test fun `white pick is exact white primary text on dark glass and neon`() {
        assertEquals(
            Color.White,
            FontManager.readableFontColor(Color.White, dark = true, glassDarkSurfaces)
        )
        assertEquals(
            Color.White,
            FontManager.readableFontColor(Color.White, dark = true, neonDarkSurfaces)
        )
    }

    @Test fun `secondary variant of a white pick stays softened grey on dark DEFAULT`() {
        // The old title colour: softened toward the background, still
        // legible (>= 4.5:1) but visibly grey — correct for year/meta
        // text, wrong for the title. Pinning it so the softening is
        // not "fixed" away for secondary text.
        val variant = FontManager.fontColorVariant(
            Color.White, Color(0xFF121212), defaultDarkSurfaces
        )
        assertNotEquals(Color.White, variant)
        assertEquals(variant.red, variant.green, 0.001f)
        assertEquals(variant.green, variant.blue, 0.001f)
        assertTrue("grey, not white: $variant", variant.red in 0.70f..0.74f)
        assertTrue(defaultDarkSurfaces.all { contrastRatio(variant, it) >= 4.5f })
    }

    @Test fun `white pick on light DEFAULT is darkened only as far as legibility needs`() {
        // Boundary: literal white on the light DEFAULT surfaces would
        // be invisible, so the readable derivation must still apply.
        val readable = FontManager.readableFontColor(
            Color.White, dark = false, defaultLightSurfaces
        )
        assertNotEquals(Color.White, readable)
        assertTrue(defaultLightSurfaces.all { contrastRatio(readable, it) >= 4.5f })
    }

    @Test fun `black pick is exact black on light DEFAULT and lightened on dark`() {
        assertEquals(
            Color.Black,
            FontManager.readableFontColor(Color.Black, dark = false, defaultLightSurfaces)
        )
        val onDark = FontManager.readableFontColor(
            Color.Black, dark = true, defaultDarkSurfaces
        )
        assertNotEquals(Color.Black, onDark)
        assertTrue(defaultDarkSurfaces.all { contrastRatio(onDark, it) >= 4.5f })
    }

    @Test fun `other picks stay legible as primary and secondary text in both modes`() {
        val picks = listOf(
            Color(0xFFFFD700), // gold
            Color(0xFF8AB4F8), // periwinkle
            Color(0xFFE91E63), // pink
            Color(0xFF4CAF50)  // green
        )
        for (pick in picks) {
            for ((dark, surfaces, background) in listOf(
                Triple(true, defaultDarkSurfaces, Color(0xFF121212)),
                Triple(false, defaultLightSurfaces, Color(0xFFFFFBFE)),
                Triple(true, glassDarkSurfaces, Color(0xFF101624))
            )) {
                val readable = FontManager.readableFontColor(pick, dark, surfaces)
                assertTrue(
                    "primary $pick dark=$dark",
                    surfaces.all { contrastRatio(readable, it) >= 4.5f }
                )
                val variant = FontManager.fontColorVariant(readable, background, surfaces)
                assertTrue(
                    "variant $pick dark=$dark",
                    surfaces.all { contrastRatio(variant, it) >= 4.5f }
                )
            }
        }
    }

    @Test fun `stored font colour parsing - unset, none and forced opaque`() {
        assertNull(FontManager.fontColor(FontSettings(fontColorArgb = null)))
        assertNull(
            FontManager.fontColor(
                FontSettings(fontColorArgb = Color.Transparent.toArgb())
            )
        )
        assertEquals(
            Color.White,
            FontManager.fontColor(FontSettings(fontColorArgb = Color.White.toArgb()))
        )
        // A translucent stored value renders opaque, never washed out.
        val translucentWhite = Color.White.copy(alpha = 0.4f).toArgb()
        assertEquals(
            Color.White,
            FontManager.fontColor(FontSettings(fontColorArgb = translucentWhite))
        )
    }
}
