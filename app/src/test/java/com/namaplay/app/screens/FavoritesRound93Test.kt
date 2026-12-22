package com.namaplay.app.screens

import com.namaplay.app.screens.FavoritesHeaderLogic.ChipLongPress
import com.namaplay.app.screens.FavoritesHeaderLogic.CollapseState
import com.namaplay.app.screens.FavoritesHeaderLogic.OverflowAction
import com.namaplay.app.screens.FavoritesHeaderLogic.PosterLongPress
import com.namaplay.app.utils.HeaderOrderLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 93 — slim Favourites header: tabs collapse on scroll,
 * overflow menu mapping (no function dropped), bottom
 * selection bar state, chip/poster long-press vs drag-reorder,
 * and the halved header side margin geometry.
 */
class FavoritesRound93Test {

    private val threshold = 48f

    // ---- tabs collapse ----

    @Test
    fun `scroll down past threshold collapses, up restores, top always restores`() {
        var state = CollapseState()
        state = FavoritesHeaderLogic.onScroll(state, 0f, atTop = true, threshold)
        assertFalse(state.collapsed)
        // Steady scroll down.
        state = FavoritesHeaderLogic.onScroll(state, 30f, atTop = false, threshold)
        assertFalse(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(state, 80f, atTop = false, threshold)
        assertTrue(state.collapsed)
        // Small wobble up does not flap it back.
        state = FavoritesHeaderLogic.onScroll(state, 60f, atTop = false, threshold)
        assertTrue(state.collapsed)
        // Real scroll up restores.
        state = FavoritesHeaderLogic.onScroll(state, 5f, atTop = false, threshold)
        assertFalse(state.collapsed)
        // Collapse again, then jump to top restores at once.
        state = FavoritesHeaderLogic.onScroll(state, 200f, atTop = false, threshold)
        assertTrue(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(state, 0f, atTop = true, threshold)
        assertFalse(state.collapsed)
    }

    @Test
    fun `direction change resets accumulation`() {
        var state = CollapseState()
        state = FavoritesHeaderLogic.onScroll(state, 0f, atTop = true, threshold)
        state = FavoritesHeaderLogic.onScroll(state, 40f, atTop = false, threshold)
        state = FavoritesHeaderLogic.onScroll(state, 10f, atTop = false, threshold)
        state = FavoritesHeaderLogic.onScroll(state, 50f, atTop = false, threshold)
        // 40 down, 30 up, 40 down: never 48 in one direction.
        assertFalse(state.collapsed)
    }

    @Test
    fun `scroll position is monotonic across items`() {
        val a = FavoritesHeaderLogic.scrollPositionPx(0, 900)
        val b = FavoritesHeaderLogic.scrollPositionPx(1, 0)
        val c = FavoritesHeaderLogic.scrollPositionPx(1, 50)
        assertTrue(a < b && b < c)
    }

    // ---- overflow menu mapping ----

    @Test
    fun `overflow keeps every toolbar action`() {
        val items = FavoritesHeaderLogic.overflowItems(
            gridView = true, gridColumns = 2, selectionMode = false,
            hasCurrentItems = true, hasAnyFavorites = true
        )
        assertEquals(
            listOf(
                OverflowAction.GRID_VIEW, OverflowAction.LIST_VIEW,
                OverflowAction.COLUMNS_2, OverflowAction.COLUMNS_3,
                OverflowAction.SELECT, OverflowAction.NEW_PLAYLIST,
                OverflowAction.DELETE_ALL
            ),
            items.map { it.action }
        )
        assertTrue(items.all { it.enabled })
        assertTrue(items.first { it.action == OverflowAction.GRID_VIEW }.checked)
        assertTrue(items.first { it.action == OverflowAction.COLUMNS_2 }.checked)
        assertFalse(items.first { it.action == OverflowAction.LIST_VIEW }.checked)
    }

    @Test
    fun `overflow columns disabled in list view, empty states disable select and delete-all`() {
        val list = FavoritesHeaderLogic.overflowItems(
            gridView = false, gridColumns = 3, selectionMode = true,
            hasCurrentItems = false, hasAnyFavorites = false
        )
        assertTrue(list.first { it.action == OverflowAction.LIST_VIEW }.checked)
        assertFalse(list.first { it.action == OverflowAction.COLUMNS_2 }.enabled)
        assertFalse(list.first { it.action == OverflowAction.COLUMNS_3 }.enabled)
        assertFalse(list.first { it.action == OverflowAction.COLUMNS_3 }.checked)
        assertTrue(list.first { it.action == OverflowAction.SELECT }.checked)
        assertFalse(list.first { it.action == OverflowAction.SELECT }.enabled)
        assertFalse(list.first { it.action == OverflowAction.DELETE_ALL }.enabled)
        // New playlist is always available (also the + chip).
        assertTrue(list.first { it.action == OverflowAction.NEW_PLAYLIST }.enabled)
    }

    // ---- bottom selection bar ----

    @Test
    fun `selection bar only in selection mode, delete needs a selection`() {
        val hidden = FavoritesHeaderLogic.selectionBar(false, 3)
        assertFalse(hidden.visible)
        assertFalse(hidden.deleteEnabled)
        val empty = FavoritesHeaderLogic.selectionBar(true, 0)
        assertTrue(empty.visible)
        assertFalse(empty.deleteEnabled)
        assertFalse(empty.moveEnabled)
        val some = FavoritesHeaderLogic.selectionBar(true, 4)
        assertTrue(some.visible)
        assertEquals(4, some.selectedCount)
        assertTrue(some.deleteEnabled)
        assertTrue(some.moveEnabled)
    }

    // ---- long-press vs drag ----

    @Test
    fun `chip long-press opens menu, travel reorders, default chip does nothing`() {
        assertEquals(
            ChipLongPress.MENU,
            FavoritesHeaderLogic.chipLongPress(false, 0f, 18f)
        )
        assertEquals(
            ChipLongPress.MENU,
            FavoritesHeaderLogic.chipLongPress(false, 10f, 18f)
        )
        assertEquals(
            ChipLongPress.REORDER,
            FavoritesHeaderLogic.chipLongPress(false, 80f, 18f)
        )
        assertEquals(
            ChipLongPress.NONE,
            FavoritesHeaderLogic.chipLongPress(true, 0f, 18f)
        )
        assertEquals(
            ChipLongPress.NONE,
            FavoritesHeaderLogic.chipLongPress(true, 80f, 18f)
        )
    }

    @Test
    fun `poster long-press enters selection, travel reorders`() {
        assertEquals(
            PosterLongPress.SELECTION,
            FavoritesHeaderLogic.posterLongPress(0f, 18f)
        )
        assertEquals(
            PosterLongPress.REORDER,
            FavoritesHeaderLogic.posterLongPress(120f, 18f)
        )
    }

    // ---- header side margin ----

    @Test
    fun `phone header side margin halved, tv unchanged`() {
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(isTv = false), 0.001f)
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(isTv = true), 0.001f)
        // Halving widens the pill interior by exactly 16dp on a
        // 412dp phone (8dp inner padding each side unchanged).
        val before = HeaderOrderLogic.interiorWidthPx(412f, 16f, 8f)
        val after = HeaderOrderLogic.interiorWidthPx(
            412f, HeaderOrderLogic.sideMarginDp(isTv = false), 8f
        )
        assertEquals(0f, after - before, 0.001f)
        assertEquals(364f, after, 0.001f)
    }

    @Test
    fun `all header orders still fit the widened interior`() {
        val width = HeaderOrderLogic.interiorWidthPx(412f, 8f, 8f)
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        fun permutations(prefix: List<String>, rest: List<String>): List<List<String>> =
            if (rest.isEmpty()) listOf(prefix)
            else rest.flatMap { permutations(prefix + it, rest - it) }
        val orders = permutations(emptyList(), HeaderOrderLogic.DEFAULT_ORDER)
        assertEquals(24, orders.size)
        for (order in orders) {
            val starts = HeaderOrderLogic.slotStarts(order, widths, 8f, width)
            for (isRtl in listOf(true, false)) {
                for (id in order) {
                    val x = HeaderOrderLogic.physicalX(
                        starts.getValue(id), widths.getValue(id), width, isRtl
                    )
                    assertTrue(
                        "$id off-pill: order=$order rtl=$isRtl x=$x",
                        x >= -0.01f && x + widths.getValue(id) <= width + 0.01f
                    )
                }
            }
        }
        // Default order: title flush start, logo centred,
        // language/theme cluster flush end with 8dp gap.
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, width
        )
        assertEquals(0f, starts.getValue(HeaderOrderLogic.TITLE), 0.001f)
        assertEquals(
            width / 2f,
            starts.getValue(HeaderOrderLogic.LOGO) + 24f, 0.001f
        )
        assertEquals(
            width,
            starts.getValue(HeaderOrderLogic.THEME) + 40f, 0.001f
        )
        assertEquals(
            starts.getValue(HeaderOrderLogic.THEME) - 8f - 40f,
            starts.getValue(HeaderOrderLogic.LANGUAGE), 0.001f
        )
    }
}
