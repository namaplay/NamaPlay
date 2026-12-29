package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Compact uniform card slots, row-aligned surfaces (round 129).
 *
 * Round 125 stretched every title line to 1.9 x fontSize, so the
 * info area ballooned (grid: 76.1dp at fontScale 1.0) with a huge
 * empty area under one-line titles. Round 128 then removed the
 * reserve entirely, so two-line titles made cards taller and
 * pushed the meta below their neighbours'. The slot is now
 * exactly two compact lines (line height at most 1.28 x
 * fontSize, no extra padding, no glyph allowance — the gaps
 * gaps around the slot absorb glyph overflow), the same fa and
 * en, scaling linearly with the font scale.
 */
class CardTitleReserveTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun gridInfoAreaIsCompactAtDefaultFont() {
        // bodyMedium title 14sp -> compact line 17.92sp, slot 2x.
        val titleSlot = cardTextSlotHeight(
            compactCardLineHeightSp(14f, 20f), CARD_TITLE_LINES)
        // labelSmall meta 11sp -> compact line 14.08sp; round
        // 130 reserves ONE meta line (a wrapped country grows
        // its own card past the minimum-height slot).
        val metaSlot = cardTextSlotHeight(
            compactCardLineHeightSp(11f, 16f), 1, interLineGap = 2f)
        assertEquals(17.92f, titleSlot, 0.001f)
        assertEquals(14.08f, metaSlot, 0.001f)
        // Meta above poster + gaps + two-line title below:
        // 14.08 + 2 + 4 + 35.84.
        assertEquals(38.0f, metaSlot + 2f + 4f + titleSlot, 0.01f)
        // Title slot far below the round-125 balloon (53.2sp).
        assertTrue(titleSlot < 53.2f - 10f)
    }

    @Test
    fun channelAndContinueWatchingSlotsAreCompact() {
        // Continue Watching uses the grid title style (14sp).
        assertEquals(
            17.92f,
            cardTextSlotHeight(
                compactCardLineHeightSp(14f, 20f), CARD_TITLE_LINES),
            0.001f
        )
        // Channel name stays one line: bodySmall 12sp at 15.4sp.
        assertEquals(15.4f, cardTextSlotHeight(15.4f, 1), 0.001f)
    }

    @Test
    fun slotScalesWithFontAndStaysCompact() {
        // Large (1.15x) and extra-large (1.3x) app font sizes,
        // and a combined app+system scale of 1.69x: the slot
        // grows exactly with the text and never reaches the
        // round-125 per-line stretch.
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.69f)) {
            val line = compactCardLineHeightSp(14f * scale, 20f * scale)
            val slot = cardTextSlotHeight(line, CARD_TITLE_LINES)
            assertEquals(17.92f * scale, slot, 0.01f)
            assertTrue(slot < 14f * scale * 1.9f * 2f)
            val metaLine = compactCardLineHeightSp(11f * scale, 16f * scale)
            assertEquals(
                14.08f * scale,
                cardTextSlotHeight(metaLine, 1, interLineGap = 2f),
                0.01f
            )
        }
    }

    @Test
    fun alreadyTightLineHeightIsNeverStretched() {
        // A style whose lineHeight is already tighter than the
        // 1.28x cap keeps it; the slot is just lines x that.
        assertEquals(15f, compactCardLineHeightSp(12f, 15f), 0.001f)
        assertEquals(
            15f,
            cardTextSlotHeight(
                compactCardLineHeightSp(12f, 15f), CARD_TITLE_LINES),
            0.001f
        )
        // One-line slot (channel category) adds no inter-line gap.
        assertEquals(12.8f, cardTextSlotHeight(12.8f, 1, interLineGap = 2f), 0.001f)
    }

    @Test
    fun rowAlignedSurfacesUseTheCompactSlotListRowsDoNot() {
        val title = source(
            "src/main/java/com/namaplay/app/components/CardTitleText.kt"
        )
        // No per-line stretch anywhere in the title rendering.
        assertFalse(title.contains("1.9f"))
        assertFalse(title.contains("lineHeight = if"))
        assertTrue(title.contains("CARD_TITLE_LINES = 1"))
        assertTrue(title.contains("fun CardTextSlot("))
        // Grid card + placeholder and Continue Watching reserve
        // the slot (round 129).
        val grid = source(
            "src/main/java/com/namaplay/app/components/CompactPosterCard.kt"
        )
        assertTrue(grid.contains("CardTitleReserve("))
        assertTrue(grid.contains("cardTextSlotHeight("))
        assertFalse(grid.contains("val infoHeight"))
        assertTrue(grid.contains("val posterTitleGap = 4.dp"))
        assertTrue(grid.contains("val titleMetaGap = 2.dp"))
        assertTrue(grid.contains("val metaPosterGap = 2.dp"))
        // Meta line sits above the poster, title below it.
        assertTrue(
            grid.indexOf("CardTitleReserve(reserveHeight = titleSlotHeight)") <
                grid.indexOf("Year/country below title"))
        assertTrue(
            grid.indexOf("AsyncImage(model = image") <
                grid.indexOf("CardTitleReserve(reserveHeight = titleSlotHeight)"))
        val cw = source(
            "src/main/java/com/namaplay/app/components/ContinueWatchingCard.kt"
        )
        assertTrue(cw.contains("CardTitleReserve("))
        // Full-width list rows are not row-aligned: no slot.
        val list = source(
            "src/main/java/com/namaplay/app/components/ListView.kt"
        )
        assertFalse(list.contains("CardTitleReserve("))
        assertFalse(list.contains("cardTextSlotHeight("))
    }
}
