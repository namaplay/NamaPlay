package com.namaplay.app.utils

import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.navigation.AppScreens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 100 — Downloads as the fifth bottom-bar tab: default
 * directly before Settings, long-press drag reorder exactly like
 * the other tabs (same FilterPillOrder centre-entry swaps, same
 * persisted BottomBarSettings order the backup carries), and the
 * 5-tab geometry the scrub / liquid-glass lens math reads.
 */
class BottomBarDownloadsRound100Test {

    @Test
    fun downloadsIsDefaultTabDirectlyBeforeSettings() {
        assertEquals(
            listOf("home", "discover", "favorites", "downloads", "settings"),
            BottomBarLogic.DEFAULT_ORDER
        )
        assertEquals(
            AppScreens.screens.map { it.route },
            BottomBarLogic.DEFAULT_ORDER
        )
        assertEquals(
            AppScreens.Downloads,
            AppScreens.sectionForRoute(AppScreens.Downloads.route)
        )
    }

    @Test
    fun preDownloadsStoredOrderInsertsDownloadsBeforeSettings() {
        // The old 4-tab default and a customised old order alike:
        // the user's existing order is kept, Downloads lands
        // directly before Settings wherever Settings sits.
        assertEquals(
            BottomBarLogic.DEFAULT_ORDER,
            BottomBarLogic.sanitizeOrder(
                listOf("home", "discover", "favorites", "settings")
            )
        )
        assertEquals(
            listOf("downloads", "settings", "favorites", "discover", "home"),
            BottomBarLogic.sanitizeOrder(
                listOf("settings", "favorites", "discover", "home")
            )
        )
    }

    @Test
    fun reorderedDownloadsPositionIsRespectedAndBackedUpAsIs() {
        // Once downloads is in the stored/backup order its position
        // wins, even after Settings — sanitize is the exact function
        // both persistence load and backup import run.
        val reordered =
            listOf("home", "settings", "favorites", "discover", "downloads")
        assertEquals(reordered, BottomBarLogic.sanitizeOrder(reordered))
        // Encode/decode is the persisted + backup list form.
        assertEquals(
            reordered,
            FilterPillOrder.decode(FilterPillOrder.encode(reordered))
        )
    }

    @Test
    fun fiveTabsFillTheInnerRowExactly() {
        // Phone pill: 360dp screen, 16dp margins, 6dp side padding.
        val innerWidthDp = 360f - 32f - 12f
        val tabWidth = BottomBarLogic.tabWidthDp(innerWidthDp, 5)
        val rowWidth = tabWidth * 5 +
            BottomBarLogic.TAB_SPACING_DP * 4
        assertEquals(innerWidthDp, rowWidth, 0.001f)
        // 50% bar width: same exact fit, narrower tabs.
        val narrowInner = (360f - 32f) * 0.5f - 12f
        val narrowTab = BottomBarLogic.tabWidthDp(narrowInner, 5)
        assertEquals(
            narrowInner,
            narrowTab * 5 + BottomBarLogic.TAB_SPACING_DP * 4,
            0.001f
        )
        assertTrue(narrowTab > 24f)
        // Degenerate counts never produce a negative width.
        assertEquals(0f, BottomBarLogic.tabWidthDp(innerWidthDp, 0), 0f)
        assertEquals(innerWidthDp, BottomBarLogic.tabWidthDp(innerWidthDp, 1), 0f)
    }

    @Test
    fun scrubAndLensFindTheDownloadsSlotInLtrAndRtl() {
        val widthPx = 316f * 3f // inner row at density 3
        val count = 5
        val downloadsIndex = BottomBarLogic.DEFAULT_ORDER.indexOf("downloads")
        // LTR: downloads is the 4th slot from the left.
        val ltrCenter = BottomBarLogic.lensTabCenterPx(
            downloadsIndex, widthPx, count, isRtl = false
        )
        assertEquals(
            downloadsIndex,
            BottomBarLogic.scrubIndex(ltrCenter, widthPx, count, isRtl = false)
        )
        assertEquals(
            downloadsIndex,
            BottomBarLogic.lensReleaseIndex(
                ltrCenter, widthPx, count, isRtl = false
            )
        )
        // RTL: the same logical tab mirrors to the 2nd slot from
        // the left, and scrub/lens still resolve it.
        val rtlCenter = BottomBarLogic.lensTabCenterPx(
            downloadsIndex, widthPx, count, isRtl = true
        )
        assertEquals(widthPx - ltrCenter, rtlCenter, 0.001f)
        assertEquals(
            downloadsIndex,
            BottomBarLogic.scrubIndex(rtlCenter, widthPx, count, isRtl = true)
        )
        // Lens centre clamps to the end tabs, never off the pill.
        assertEquals(
            widthPx / count / 2f,
            BottomBarLogic.lensCenterClamped(-50f, widthPx, count),
            0.001f
        )
        assertEquals(
            widthPx - widthPx / count / 2f,
            BottomBarLogic.lensCenterClamped(widthPx + 50f, widthPx, count),
            0.001f
        )
    }

    @Test
    fun lensDiameterFitsFiveTabPhoneBar() {
        val innerWidthDp = 360f - 32f - 12f
        val tabWidth = BottomBarLogic.tabWidthDp(innerWidthDp, 5)
        val diameter = BottomBarLogic.lensDiameterDp(58, tabWidth)
        // Tab-bound on a phone (not the 1.45x-height bound), and
        // never wider than ~one tab, so neighbours stay readable.
        assertEquals(tabWidth * 1.08f, diameter, 0.001f)
        assertTrue(diameter <= BottomBarLogic.LENS_MAX_DIAMETER_DP)
        // Magnification peaks centred and hands over one tab away.
        assertEquals(
            BottomBarLogic.LENS_MAX_MAGNIFICATION,
            BottomBarLogic.lensMagnification(0f, tabWidth),
            0.001f
        )
        assertEquals(
            1f,
            BottomBarLogic.lensMagnification(tabWidth, tabWidth),
            0.001f
        )
    }

    @Test
    fun dragReorderMovesDownloadsLikeEveryOtherTab() {
        // The exact centre-entry swap math the bar gesture runs,
        // with the real 5-tab widths: dragging Downloads one slot
        // right swaps it past Settings; dragging back restores it.
        val innerWidthPx = 316f * 3f
        val tabWidthPx = BottomBarLogic.tabWidthDp(316f, 5) * 3f
        val widths = List(5) { tabWidthPx }
        val spacingPx = BottomBarLogic.TAB_SPACING_DP * 3f
        val stepRight = FilterPillOrder.chipStep(
            ids = BottomBarLogic.DEFAULT_ORDER,
            draggedId = "downloads",
            offsetX = tabWidthPx, // one full slot towards Settings
            widths = widths,
            spacing = spacingPx,
            isRtl = false
        )
        assertEquals(
            listOf("home", "discover", "favorites", "settings", "downloads"),
            stepRight.ids
        )
        // RTL: the same physical drag is the opposite logical move.
        val stepRtl = FilterPillOrder.chipStep(
            ids = BottomBarLogic.DEFAULT_ORDER,
            draggedId = "downloads",
            offsetX = -tabWidthPx,
            widths = widths,
            spacing = spacingPx,
            isRtl = true
        )
        assertEquals(stepRight.ids, stepRtl.ids)
        // The swapped order persists/backup-sanitizes unchanged.
        assertEquals(
            stepRight.ids, BottomBarLogic.sanitizeOrder(stepRight.ids)
        )
        assertTrue(innerWidthPx > 0f)
    }

    @Test
    fun autoLabelsAccountForFiveTabs() {
        // Portrait phone inner row: selected-only. Wide bar with
        // five tabs at/above the per-tab threshold: all labels.
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 316f, 5)
        )
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 500f, 5)
        )
    }

    @Test
    fun `five tabs correct at height and width extremes`() {
        // Heights 48..150: icon + label always fit, disc radius
        // never exceeds half height, lens capped.
        for (height in listOf(48, 58, 100, 150)) {
            val icon = BottomBarLogic.iconSizeDp(height)
            assertTrue(icon + 15 <= height)
            for (shape in BottomBarShape.entries) {
                assertTrue(
                    BottomBarLogic.discCornerRadiusDp(shape, height) <=
                        height / 2f
                )
            }
            assertTrue(
                BottomBarLogic.lensDiameterDp(height, 65f) <=
                    BottomBarLogic.LENS_MAX_DIAMETER_DP
            )
        }
        assertEquals(48, BottomBarLogic.clampHeightDp(10))
        assertEquals(150, BottomBarLogic.clampHeightDp(999))
        assertEquals(50, BottomBarLogic.clampWidthPercent(10))
        assertEquals(100, BottomBarLogic.clampWidthPercent(999))
        // Widths 50%..100% of a 360dp phone (328dp available):
        // tabs + gaps fill the inner row exactly at every width.
        for (percent in listOf(50, 70, 100)) {
            val inner = 328f * percent / 100f - 12f
            val tab = BottomBarLogic.tabWidthDp(inner, 5)
            assertEquals(
                inner, tab * 5 + BottomBarLogic.TAB_SPACING_DP * 4, 0.01f
            )
            // Scrub finds Downloads (index 3) at its centre, RTL too.
            val centre = inner * 3.5f / 5f
            assertEquals(
                3, BottomBarLogic.scrubIndex(centre, inner, 5, false)
            )
            assertEquals(
                1, BottomBarLogic.scrubIndex(centre, inner, 5, true)
            )
            // Lens centre clamps inside the row.
            val clamped = BottomBarLogic.lensCenterClamped(
                -50f, inner, 5
            )
            assertEquals(inner / 10f, clamped, 0.01f)
        }
    }

    @Test
    fun `label modes at five tabs narrow and wide`() {
        // 50% width (~152dp inner): LABELED falls back to the
        // selected label (five labels cannot fit); AUTO too.
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.LABELED, 152f, 5
            )
        )
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.AUTO, 316f, 5
            )
        )
        // Full phone width: LABELED shows all; wide bar AUTO all.
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.LABELED, 316f, 5
            )
        )
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.AUTO, 520f, 5
            )
        )
        assertEquals(
            BottomBarEffectiveLabels.NONE,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.UNLABELED, 520f, 5
            )
        )
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(
                BottomBarLabelMode.SELECTED, 520f, 5
            )
        )
    }
}
