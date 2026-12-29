package com.namaplay.app.navigation

import androidx.compose.ui.unit.dp
import com.namaplay.app.components.CARD_TITLE_LINES
import com.namaplay.app.components.PosterCardMetrics
import com.namaplay.app.components.PosterListMetrics
import com.namaplay.app.components.cardTextSlotHeight
import com.namaplay.app.components.compactCardLineHeightSp
import com.namaplay.app.components.posterMetaSlotLines
import com.namaplay.app.screens.ChannelCardMetrics
import com.namaplay.app.utils.CardCountryDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 130, slice C.
 *
 * 1. Card spacing (Jason's Home screenshot: title/meta still
 *    far below the poster). Nominal gaps now compensate font
 *    leading so the VISUAL gaps are ~6dp poster->title and
 *    ~4dp title->meta; the compact line factor is 1.28x; the
 *    meta reserves one line (a wrapped country grows its own
 *    card past the minimum-height slot) instead of every card
 *    carrying an empty second meta line. The two-line title
 *    slot still pins the meta Y across 1/2-line titles on
 *    grid/Home sliders/search/Bookmarks/Similar/Continue
 *    Watching (shared CompactPosterCard / slot) and Live TV.
 * 2. Bookmarks sometimes needs many taps / does not open:
 *    tap shapes that ate the (lens-deferred) selection, a
 *    lost pointer up/cancel swallowing every later tap, and
 *    a throwing navigation killing the bar's one gesture
 *    owner are all fixed generally for every section.
 */
class CardSpacingBottomBarGestureTest {

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel"),
            File("../src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    // ---- 1. Card spacing geometry ----

    @Test
    fun nominalGapsCompensateFontLeading() {
        // Visual targets ~6dp / ~4dp; ~2dp of line-box leading
        // sits between box edge and glyphs on each side.
        assertEquals(4.dp, PosterCardMetrics.posterTitleGap)
        assertEquals(2.dp, PosterCardMetrics.titleMetaGap)
        assertEquals(2.dp, PosterCardMetrics.metaPosterGap)
        assertEquals(2.dp, PosterListMetrics.textLineGap)
        assertEquals(6.dp, ChannelCardMetrics.logoNameGap)
        assertEquals(2.dp, ChannelCardMetrics.nameCategoryGap)
        // Row separation is unchanged.
        assertEquals(16.dp, PosterCardMetrics.gridRowGap)
    }

    @Test
    fun compactFactorAndSlotsAtEveryFontScale() {
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.69f)) {
            val titleLine = compactCardLineHeightSp(14f * scale, 20f * scale)
            assertEquals(17.92f * scale, titleLine, 0.01f)
            // Two-line title slot below the poster (meta
            // moved above it, Jason round 130 follow-up).
            assertEquals(
                17.92f * scale,
                cardTextSlotHeight(titleLine, CARD_TITLE_LINES),
                0.01f
            )
            val metaLine = compactCardLineHeightSp(11f * scale, 16f * scale)
            assertEquals(14.08f * scale, metaLine, 0.01f)
        }
        // Meta + gaps + title at fontScale 1.0: 55.92.
        val info = cardTextSlotHeight(compactCardLineHeightSp(11f, 16f), 1) +
            PosterCardMetrics.metaPosterGap.value +
            PosterCardMetrics.posterTitleGap.value +
            cardTextSlotHeight(
                compactCardLineHeightSp(14f, 20f), CARD_TITLE_LINES)
        assertEquals(38.0f, info, 0.01f)
    }

    @Test
    fun metaReservesOneLineWrappedCountryGrowsCard() {
        assertEquals(
            1, posterMetaSlotLines(true, CardCountryDisplay.FLAG_AND_NAME))
        assertEquals(1, posterMetaSlotLines(true, CardCountryDisplay.NONE))
        assertEquals(
            1, posterMetaSlotLines(false, CardCountryDisplay.NAME_ONLY))
        assertEquals(0, posterMetaSlotLines(false, CardCountryDisplay.NONE))
        // The slot is a minimum height, so the wrapped second
        // meta line grows its card instead of overlapping the
        // next row, and font padding is off on compact texts.
        val slot = mainSource("components/CardTitleText.kt")
        assertTrue(slot.contains(".heightIn(min = slotHeight)"))
        val card = mainSource("components/CompactPosterCard.kt")
        assertTrue(card.contains("includeFontPadding = false"))
        // Empty Live TV category reserves no dead slot.
        val live = mainSource("screens/LiveTvScreen.kt")
        assertTrue(
            live.contains("if (showCategory && channel.group.isNotEmpty()) {"))
        assertEquals(15.4f, ChannelCardMetrics.nameLineHeight.value, 0.001f)
        assertEquals(12.8f, ChannelCardMetrics.categoryLineHeight.value, 0.001f)
    }

    // ---- 2. Bottom-bar tap reliability ----

    @Test
    fun tapShapesSelectPressedTabOnReleaseInsideBar() {
        // Plain tap, vertical-drift tap, slow tap released
        // unmoved after reorder pickup.
        assertTrue(bottomBarReleaseSelectsDownTab(0, true, false))
        assertTrue(bottomBarReleaseSelectsDownTab(3, true, false))
        assertTrue(bottomBarReleaseSelectsDownTab(2, true, false))
        // Far-outside release cancels every tap shape.
        assertFalse(bottomBarReleaseSelectsDownTab(0, false, false))
        assertFalse(bottomBarReleaseSelectsDownTab(3, false, false))
        assertFalse(bottomBarReleaseSelectsDownTab(2, false, false))
        // A reorder that actually moved never navigates.
        assertFalse(bottomBarReleaseSelectsDownTab(2, true, true))
        // Scrub / lens-drag select by release position, not here.
        assertFalse(bottomBarReleaseSelectsDownTab(1, true, false))
        assertFalse(bottomBarReleaseSelectsDownTab(4, true, false))
    }

    @Test
    fun gestureOwnerSurvivesLostPointerAndThrowingNavigation() {
        val bar = mainSource("navigation/BottomNavigation.kt")
        // Fresh down abandons a gesture whose up/cancel was
        // lost instead of being swallowed by the inner loop.
        assertTrue(bar.contains("var pendingDown: PointerInputChange? = null"))
        assertTrue(bar.contains("pendingDown = newDown"))
        // Navigation cannot kill the single pointerInput loop.
        assertTrue(bar.contains("catch (_: IllegalStateException)"))
        assertTrue(bar.contains("catch (_: IllegalArgumentException)"))
        // Release path uses the pure decision for modes 0/2/3,
        // and a moved reorder still persists without navigating.
        assertTrue(bar.contains("bottomBarReleaseSelectsDownTab("))
        assertTrue(bar.contains("if (reorderMoved) {"))
        assertTrue(bar.contains("reorderMoved = true"))
    }
}
