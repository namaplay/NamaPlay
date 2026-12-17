package com.namaplay.app.ui.theme

import com.namaplay.app.data.model.AppFont
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 79, item 5 — font sheet tofu + transparency.
 *
 * Tofu: Jason's screenshot shows □ for the em dash in the Shabnam
 * preview («نما‌پلی □ فیلم و سریال»). Census of the bundled TTFs
 * (fontTools cmap over — – · • … × → ← « » “ ” ‘ ’ ٫ ٬ ۰-۹ ٠-٩
 * 0-9 % ٪ / - . , ، ؛ ؟ ! ( ) + : ★ ✓ ZWNJ ـ NBSP € $): Shabnam
 * has no U+2014 in ANY weight (and no U+2013 except Medium);
 * Samim/Sahel/Shabnam/Gandom lack ×; all Persian families lack
 * → ← ★ ✓; all English families have — – · and digits but lack
 * the Persian digits/punctuation, and Nunito/Poppins lack → ←.
 * The dash inherits the Arabic script run, whose system fallback
 * has no U+2014 either, so it rendered as tofu instead of
 * falling back. [glyphFallbackChain] is the policy FontManager
 * chains behind every bundled primary (previews, typography,
 * subtitles); these tests pin it.
 *
 * Transparency: the font sheet already used the shared
 * glassDialogColor floor (0.68) like every other sheet/dialog —
 * the floor itself let ~22% of scrim-dimmed background text
 * through, readable behind the sheet rows. The floor is now
 * 0.90 for the whole sheet/dialog class.
 */
class FontGlyphFallbackRound79Test {

    @Test
    fun `shabnam falls back to vazirmatn then system sans`() {
        // Vazirmatn is the one bundled family with — – · × and
        // both digit sets; system sans covers → ← ★ ✓.
        assertEquals(
            listOf(
                AppFont.Persian(FontType.VAZIRMATN),
                AppFont.English(EnglishFontType.DEFAULT)
            ),
            glyphFallbackChain(AppFont.Persian(FontType.SHABNAM))
        )
    }

    @Test
    fun `every non-vazirmatn persian family gets the same chain`() {
        for (type in listOf(
            FontType.SAMIM, FontType.SHABNAM, FontType.SAHEL, FontType.GANDOM
        )) {
            val chain = glyphFallbackChain(AppFont.Persian(type))
            assertEquals(AppFont.Persian(FontType.VAZIRMATN), chain.first())
            assertEquals(
                AppFont.English(EnglishFontType.DEFAULT), chain.last()
            )
        }
    }

    @Test
    fun `vazirmatn only needs system sans behind it`() {
        assertEquals(
            listOf(AppFont.English(EnglishFontType.DEFAULT)),
            glyphFallbackChain(AppFont.Persian(FontType.VAZIRMATN))
        )
    }

    @Test
    fun `english families fall back to system sans only`() {
        // Chaining Vazirmatn behind an English primary would
        // silently switch Persian text from the system Arabic
        // font to Vazirmatn when no Persian font is chosen.
        for (type in EnglishFontType.entries) {
            if (type == EnglishFontType.DEFAULT) continue
            assertEquals(
                listOf(AppFont.English(EnglishFontType.DEFAULT)),
                glyphFallbackChain(AppFont.English(type))
            )
        }
    }

    @Test
    fun `system default primaries need no chain`() {
        assertTrue(
            glyphFallbackChain(AppFont.Persian(FontType.DEFAULT)).isEmpty()
        )
        assertTrue(
            glyphFallbackChain(AppFont.English(EnglishFontType.DEFAULT)).isEmpty()
        )
    }

    @Test
    fun `sheet dialog floor keeps background text unreadable`() {
        assertTrue(GlassDialogAlphaFloor >= 0.90f)
        // Material3's default sheet scrim dims the background by
        // 0.32; what survives through the fill must stay a faint
        // ghost (the round-67 menu bar is at most ~6% with no
        // scrim at all), never readable words behind sheet rows.
        val showThrough = (1f - GlassDialogAlphaFloor) * (1f - 0.32f)
        assertTrue(showThrough <= 0.07f)
        // Menus have no scrim, so their floor stays above this one.
        assertTrue(GlassMenuAlphaFloor > GlassDialogAlphaFloor)
    }
}
