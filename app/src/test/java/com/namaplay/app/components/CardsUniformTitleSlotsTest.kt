package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import com.namaplay.app.screens.ChannelCardMetrics
import com.namaplay.app.utils.CardCountryDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 129 — uniform compact card slots (Jason's grid/Home/
 * Live TV screenshots: two-line titles/names made cards taller
 * and pushed the meta/chip below their neighbours').
 *
 * Row-aligned surfaces (CompactPosterCard grid/Home/Similar/
 * Bookmarks/search, ContinueWatchingCard, ChannelCard) reserve
 * a fixed two-line title/name slot at the compact line height
 * (at most 1.28x fontSize since round 130, no extra padding —
 * not the round-125
 * 1.9x balloon), so meta/pill/chip Y is the same on every card
 * in a row, fa/en and at every font size. Round 130: the
 * poster meta reserves one line (a wrapped country grows its
 * own card) and an empty channel category reserves nothing.
 * The placeholder mirrors the real card's slots.
 */
class CardsUniformTitleSlotsTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun mainSource(rel: String): String =
        source("src/main/java/com/namaplay/app/$rel")

    // ---- Pure slot geometry ----

    @Test
    fun titleSlotIsTwoCompactLinesNotBallooned() {
        assertEquals(1, CARD_TITLE_LINES)
        // Grid/CW title bodyMedium 14sp, compact line 17.92sp.
        val titleLine = compactCardLineHeightSp(14f, 20f)
        assertEquals(17.92f, cardTextSlotHeight(titleLine, CARD_TITLE_LINES), 0.001f)
        // Far below round 125's 53.2sp title reserve.
        assertTrue(cardTextSlotHeight(titleLine, CARD_TITLE_LINES) < 53.2f - 10f)
        // Channel name stays one line (Live TV unchanged).
        assertEquals(1, ChannelCardMetrics.NAME_LINES)
        assertEquals(
            15.4f,
            cardTextSlotHeight(15.4f, ChannelCardMetrics.NAME_LINES), 0.001f)
        assertEquals(15.4f, ChannelCardMetrics.nameLineHeight.value, 0.001f)
        // Line factor stays inside the compact 1.25-1.30 band.
        assertTrue(titleLine / 14f in 1.25f..1.30f)
        assertTrue(15.4f / 12f in 1.25f..1.30f)
    }

    @Test
    fun slotScalesLinearlyWithFontScale() {
        // Small / default / large / extra-large / combined
        // app+system scales: slot = 2 compact lines, always.
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.69f)) {
            val line = compactCardLineHeightSp(14f * scale, 20f * scale)
            assertEquals(
                17.92f * scale,
                cardTextSlotHeight(line, CARD_TITLE_LINES),
                0.01f
            )
            val metaLine = compactCardLineHeightSp(11f * scale, 16f * scale)
            assertEquals(
                14.08f * scale,
                cardTextSlotHeight(metaLine, 1, interLineGap = 2f),
                0.01f
            )
        }
    }

    @Test
    fun metaSlotLinesComeFromSettingsAlone() {
        // Round 130: one reserved line whenever anything is
        // shown; a wrapped country grows its own card instead
        // of every card reserving the second line.
        assertEquals(
            1, posterMetaSlotLines(true, CardCountryDisplay.FLAG_AND_NAME))
        assertEquals(
            1, posterMetaSlotLines(true, CardCountryDisplay.NAME_ONLY))
        assertEquals(
            1, posterMetaSlotLines(true, CardCountryDisplay.FLAG_ONLY))
        assertEquals(1, posterMetaSlotLines(true, CardCountryDisplay.NONE))
        assertEquals(
            1, posterMetaSlotLines(false, CardCountryDisplay.FLAG_AND_NAME))
        // Neither: no slot, no gap.
        assertEquals(0, posterMetaSlotLines(false, CardCountryDisplay.NONE))
        assertEquals(2.dp, PosterCardMetrics.metaInterLineGap)
        // Reserved meta slot at fontScale 1.0: one 14.08 line.
        assertEquals(
            14.08f,
            cardTextSlotHeight(
                compactCardLineHeightSp(11f, 16f), 1, interLineGap = 2f),
            0.001f
        )
        // Meta above poster + gaps + two-line title below.
        val info = cardTextSlotHeight(compactCardLineHeightSp(11f, 16f), 1, 2f) +
            PosterCardMetrics.metaPosterGap.value +
            PosterCardMetrics.posterTitleGap.value +
            cardTextSlotHeight(compactCardLineHeightSp(14f, 20f), CARD_TITLE_LINES)
        assertEquals(38.0f, info, 0.01f)
    }

    @Test
    fun categorySlotIsOneCompactLinePlusPadding() {
        // 12.8sp line + 2 x 3dp padding at fontScale 1.0.
        assertEquals(12.8f, ChannelCardMetrics.categoryLineHeight.value, 0.001f)
        assertEquals(3.dp, ChannelCardMetrics.categoryVerticalPadding)
        assertEquals(
            18.8f,
            cardTextSlotHeight(12.8f, 1) +
                ChannelCardMetrics.categoryVerticalPadding.value * 2,
            0.001f
        )
        assertEquals(6.dp, ChannelCardMetrics.logoNameGap)
        assertEquals(2.dp, ChannelCardMetrics.nameCategoryGap)
    }

    // ---- Source invariants per surface ----

    @Test
    fun posterCardReservesTitleAndMetaSlots() {
        val card = mainSource("components/CompactPosterCard.kt")
        assertTrue(card.contains("cardTextSlotHeight(resolvedTitleStyle, CARD_TITLE_LINES)"))
        assertTrue(card.contains("posterMetaSlotLines(showCardYear, countryDisplay)"))
        assertTrue(card.contains("CardTitleReserve(reserveHeight = titleSlotHeight)"))
        assertTrue(card.contains("CardTextSlot(slotHeight = metaSlotHeight)"))
        // Year/country meta above poster, title below.
        assertTrue(
            card.indexOf("CardTitleReserve(reserveHeight = titleSlotHeight)") <
                card.indexOf("Year/country below title"))
        assertTrue(
            card.indexOf("AsyncImage(model = image") <
                card.indexOf("CardTitleReserve(reserveHeight = titleSlotHeight)"))
        assertFalse(card.contains("titleTrailing"))
        // Country wrap behaviour itself is unchanged (round 128).
        assertTrue(card.contains("val wraps = false"))
        assertTrue(card.contains("PosterCardMetrics.metaInterLineGap"))
        // No natural-height info area any more.
        assertFalse(card.contains("no reserved second line"))
    }

    @Test
    fun continueWatchingReservesTitleSlot() {
        val cw = mainSource("components/ContinueWatchingCard.kt")
        assertTrue(cw.contains("CardTitleReserve("))
        assertTrue(cw.contains("cardTextSlotHeight("))
        assertTrue(cw.contains("cwTitleStyle, CARD_TITLE_LINES"))
        // Country meta above poster, no chip on the poster.
        assertTrue(cw.contains("posterMetaSlotLines(showCardYear, countryDisplay)"))
        assertTrue(
            cw.indexOf("AsyncImage(") <
                cw.indexOf("Year + country below title"))
        // Function kept: poster details, pill play, menu, progress.
        assertTrue(cw.contains("onOpenDetails()"))
        assertTrue(cw.contains("CwPressTarget.PLAY_BUTTON"))
    }

    @Test
    fun channelCardReservesNameAndCategorySlots() {
        val live = mainSource("screens/LiveTvScreen.kt")
        assertTrue(live.contains("cardTextSlotHeight(nameStyle, ChannelCardMetrics.NAME_LINES)"))
        assertTrue(live.contains("cardTextSlotHeight(chipStyle, 1)"))
        assertTrue(live.contains("contentAlignment = Alignment.TopCenter"))
        // Category slot reserved from the toggle, not the data.
        assertTrue(live.contains("if (showCategory && channel.group.isNotEmpty()) {"))
        assertFalse(live.contains("showCategory && channel.group.isNotEmpty()) {\n            Spacer"))
        assertFalse(live.contains("natural height"))
    }

    @Test
    fun placeholderMirrorsRealCardSlots() {
        val card = mainSource("components/CompactPosterCard.kt")
        val placeholder = card.substringAfter("fun CompactPosterPlaceholder")
        assertTrue(placeholder.contains("cardTextSlotHeight(titleStyle, CARD_TITLE_LINES)"))
        assertTrue(placeholder.contains("posterMetaSlotLines("))
        assertTrue(placeholder.contains("PosterCardMetrics.metaInterLineGap"))
        assertFalse(placeholder.contains("val infoHeight"))
    }

    @Test
    fun listRowsStayNaturalHeight() {
        // Full-width list rows are not row-aligned: no slot there
        // (worker C compacted them separately this round).
        val list = mainSource("components/ListView.kt")
        assertFalse(list.contains("CardTitleReserve("))
        assertFalse(list.contains("cardTextSlotHeight("))
    }
}
