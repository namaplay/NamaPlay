package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Compact standard card layout, grid and list alike.
 *
 * Round 125 stretched every title line to 1.9 x fontSize, so the
 * info area ballooned (grid: 76.1dp at fontScale 1.0) with a huge
 * empty area under one-line titles. The reserve is now the two
 * typography lines plus the glyph-overflow allowance once:
 * lineHeight + max(lineHeight, 1.62 x fontSize), where 1.62 is
 * the tallest bundled family's natural glyph line (Gandom
 * 1.611 x, Vazirmatn 1.562 x, Poppins 1.5 x). Same formula fa
 * and en, scaling linearly with the font scale, so cards stay
 * uniform and glyphs never reach the row below at large or
 * extra-large font sizes.
 */
class CardTitleReserveTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun gridInfoAreaIsCompactAtDefaultFont() {
        // bodyMedium title 14sp/20sp, labelSmall year 11sp/16sp.
        val titleReserve = cardTitleReserveHeight(fontSize = 14f, lineHeight = 20f)
        val yearLine = cardMetaLineHeight(fontSize = 11f, lineHeight = 16f)
        assertEquals(42.68f, titleReserve, 0.001f)
        assertEquals(17.82f, yearLine, 0.001f)
        // Whole grid info area: reserve + 2dp gap + year line.
        assertEquals(62.5f, titleReserve + 2f + yearLine, 0.001f)
        // Far below the round-125 balloon (53.2 + 2 + 20.9).
        assertTrue(titleReserve + 2f + yearLine < 76.1f - 10f)
    }

    @Test
    fun listAndContinueWatchingReservesAreCompact() {
        // List rows use titleSmall (14sp/20sp), same as the grid.
        assertEquals(
            42.68f,
            cardTitleReserveHeight(fontSize = 14f, lineHeight = 20f),
            0.001f
        )
        // Continue Watching uses bodySmall (12sp/16sp).
        assertEquals(
            35.44f,
            cardTitleReserveHeight(fontSize = 12f, lineHeight = 16f),
            0.001f
        )
    }

    @Test
    fun reserveScalesWithFontAndAlwaysContainsGlyphs() {
        // Large (1.15x) and extra-large (1.3x) app font sizes,
        // and a combined app+system scale of 1.69x: the reserve
        // grows exactly with the text, and always holds first
        // ascent + one baseline distance + last descent for the
        // tallest bundled glyph line (1.611 x fontSize).
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.69f)) {
            val fontSize = 14f * scale
            val lineHeight = 20f * scale
            val reserve = cardTitleReserveHeight(fontSize, lineHeight)
            assertEquals(42.68f * scale, reserve, 0.01f)
            assertTrue(reserve >= lineHeight + fontSize * 1.611f)
            // But never the round-125 per-line stretch.
            assertTrue(reserve < fontSize * 1.9f * 2f)
            val year = cardMetaLineHeight(11f * scale, 16f * scale)
            assertTrue(year >= 11f * scale * 1.611f)
            assertTrue(year < 11f * scale * 1.9f)
        }
    }

    @Test
    fun generousLineHeightIsNeverShrunk() {
        // A style whose lineHeight already exceeds the natural
        // glyph line keeps its full two lines.
        assertEquals(
            56f,
            cardTitleReserveHeight(fontSize = 14f, lineHeight = 28f),
            0.001f
        )
        assertEquals(
            28f,
            cardMetaLineHeight(fontSize = 14f, lineHeight = 28f),
            0.001f
        )
    }

    @Test
    fun gridAndListBothUseTheCompactReserve() {
        val title = source(
            "src/main/java/com/namaplay/app/components/CardTitleText.kt"
        )
        // No per-line stretch anywhere in the title rendering:
        // the typography lineHeight is kept as designed.
        assertFalse(title.contains("1.9f"))
        assertFalse(title.contains("lineHeight = if"))
        assertTrue(title.contains("CARD_GLYPH_LINE_FACTOR = 1.62f"))
        // Grid card + its placeholder, list row, Continue Watching.
        val grid = source(
            "src/main/java/com/namaplay/app/components/CompactPosterCard.kt"
        )
        assertEquals(
            2,
            grid.split("cardTitleReserveHeight(").size - 1
        )
        assertTrue(grid.contains("val infoHeight = titleReserveHeight + 2.dp + yearLineHeight"))
        assertFalse(grid.contains("titleReserveHeight * 2"))
        listOf(
            "src/main/java/com/namaplay/app/components/ListView.kt",
            "src/main/java/com/namaplay/app/components/ContinueWatchingCard.kt"
        ).forEach { path ->
            val text = source(path)
            assertTrue(path, text.contains("cardTitleReserveHeight("))
            assertTrue(path, text.contains("CardTitleReserve(reserveHeight = titleReserveHeight)"))
        }
    }
}
