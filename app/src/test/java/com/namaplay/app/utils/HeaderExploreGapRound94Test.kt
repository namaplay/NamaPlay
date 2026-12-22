package com.namaplay.app.utils

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 94, items 4+5.
 *
 * Item 4 — Explore phone tab row: top padding 8dp → 0.
 * The hoisted header already leaves its 8dp bottom margin
 * above the row and each tab chip draws its 32dp pill
 * centred in a 48dp touch box (8dp inset above the drawn
 * pill), so the visible header-to-tab-pill gap was
 * 8 + 8 + 8 = 24dp and is now 8 + 0 + 8 = 16dp. TV has
 * no hoisted header above the row and keeps 8dp.
 *
 * Item 5 — header height pinned: 58dp pill + 8dp margin
 * above and below (74dp occupied), phone and TV, every
 * section/order, from the single HeaderOrderLogic
 * constants MainSectionHeader actually uses. The round-93
 * 8dp phone side margin (16dp TV) and the long-press
 * drag are unchanged.
 */
class HeaderExploreGapRound94Test {

    private val eps = 0.001f

    // ---- item 4: Explore tab row top padding ----

    @Test
    fun exploreTabRowTopPaddingPhoneZeroTvUnchanged() {
        assertEquals(
            0f,
            HeaderOrderLogic.exploreTabRowTopPaddingDp(isTv = false),
            eps
        )
        assertEquals(
            8f,
            HeaderOrderLogic.exploreTabRowTopPaddingDp(isTv = true),
            eps
        )
    }

    @Test
    fun exploreHeaderToTabChipGapIs16dpOnPhone() {
        // 8dp header bottom margin + 0dp row top padding +
        // 8dp chip inset = 16dp (was 24dp with 8dp padding).
        assertEquals(
            16f, HeaderOrderLogic.exploreHeaderToTabChipGapDp(), eps)
        val oldGap = HeaderOrderLogic.VERTICAL_MARGIN_DP + 8f +
            HeaderOrderLogic.EXPLORE_TAB_CHIP_TOP_INSET_DP
        assertEquals(24f, oldGap, eps)
        assertEquals(
            8f, oldGap - HeaderOrderLogic.exploreHeaderToTabChipGapDp(),
            eps
        )
    }

    // ---- item 5: pinned header height ----

    @Test
    fun headerHeightPinned58Plus8Vertical() {
        assertEquals(58f, HeaderOrderLogic.PILL_HEIGHT_DP, eps)
        assertEquals(8f, HeaderOrderLogic.VERTICAL_MARGIN_DP, eps)
        assertEquals(74f, HeaderOrderLogic.totalHeightDp(), eps)
        assertEquals(
            HeaderOrderLogic.PILL_HEIGHT_DP +
                2f * HeaderOrderLogic.VERTICAL_MARGIN_DP,
            HeaderOrderLogic.totalHeightDp(), eps
        )
    }

    @Test
    fun headerSideMarginsAndInnerPaddingUnchanged() {
        // Round 93: 8dp phone side margin, 16dp TV; the
        // pill's 8dp inner horizontal padding is untouched,
        // so a 412dp phone keeps its 380dp pill interior
        // and the original slot arrangement still fits.
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(false), eps)
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(true), eps)
        assertEquals(
            8f, HeaderOrderLogic.INNER_HORIZONTAL_PADDING_DP, eps)
        val interior = HeaderOrderLogic.interiorWidthPx(
            412f,
            HeaderOrderLogic.sideMarginDp(isTv = false),
            HeaderOrderLogic.INNER_HORIZONTAL_PADDING_DP
        )
        assertEquals(364f, interior, eps)
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, interior)
        assertEquals(0f, starts.getValue(HeaderOrderLogic.TITLE), eps)
        assertEquals(
            interior / 2f,
            starts.getValue(HeaderOrderLogic.LOGO) + 24f, eps
        )
        assertEquals(
            interior,
            starts.getValue(HeaderOrderLogic.THEME) + 40f, eps
        )
    }

    // ---- source guards: the composables use the pins ----

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue(
            "$relative not found from ${File("").absolutePath}",
            source != null
        )
        return source!!.readText()
    }

    @Test
    fun mainSectionHeaderUsesPinnedGeometryAndKeepsDrag() {
        val text = sourceText(
            "app/src/main/java/com/namaplay/app/" +
                "components/MainSectionHeader.kt"
        )
        // Vertical margin, pill height (Surface + content
        // box) and inner padding all come from the pinned
        // constants; side margin still via sideMarginDp.
        assertTrue(
            text.contains(
                "vertical = HeaderOrderLogic.VERTICAL_MARGIN_DP.dp"))
        assertEquals(
            2,
            text.split(
                ".height(HeaderOrderLogic.PILL_HEIGHT_DP.dp)"
            ).size - 1
        )
        assertTrue(
            text.contains(
                "HeaderOrderLogic.INNER_HORIZONTAL_PADDING_DP.dp"))
        assertTrue(
            text.contains(
                "horizontal = HeaderOrderLogic.sideMarginDp(isTv).dp"))
        // No stray hard-coded height that could drift.
        assertTrue(!text.contains(".height(58.dp)"))
        // Long-press drag reorder is still wired.
        assertTrue(text.contains("detectDragGesturesAfterLongPress"))
    }

    @Test
    fun exploreTabRowUsesPhoneZeroTopPadding() {
        val text = sourceText(
            "app/src/main/java/com/namaplay/app/" +
                "screens/HomeScreen.kt"
        )
        val tabRow = text.substringAfter("state = tabRowState,")
            .substringBefore("horizontalArrangement")
        assertTrue(
            tabRow.contains(
                "top = HeaderOrderLogic\n" +
                    "                        .exploreTabRowTopPaddingDp(isTv).dp"))
        // Side and bottom padding unchanged.
        assertTrue(tabRow.contains("start = 16.dp"))
        assertTrue(tabRow.contains("end = 16.dp"))
        assertTrue(tabRow.contains("bottom = 8.dp"))
        assertTrue(!tabRow.contains("vertical = 8.dp"))
    }
}
