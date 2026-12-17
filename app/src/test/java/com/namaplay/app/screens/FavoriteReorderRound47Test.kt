package com.namaplay.app.screens

import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteGroupOrder
import com.namaplay.app.data.model.FavoriteItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 47, item 4 — Favourites drag-reorder in grid view + Persian (RTL).
 *
 * The bug: the grid card drag used the physical x offset as the logical
 * column delta. In RTL the grid fills right-to-left (index 0 top-right),
 * so a physical LEFT drag must move toward the NEXT index and a physical
 * RIGHT drag toward the PREVIOUS one; the old math did the opposite
 * (left from index 0 targeted -1 and stuck, right swapped with the
 * left-hand neighbour while the card travelled right). These tests pin
 * [FavoriteReorderMath.gridStep] for RTL/LTR, rows, list view and the
 * consumed-offset sign, plus [FavoriteReorderMath.playlistChipStep]
 * («همه» pinned, never displaced) and JSON persistence of both orders.
 */
class FavoriteReorderRound47Test {

    // 2-column phone grid: 100x150 cards, 12px arrangement spacing.
    private fun grid(
        from: Int, dx: Float, dy: Float, rtl: Boolean,
        columns: Int = 2, count: Int = 6
    ) = FavoriteReorderMath.gridStep(
        fromIndex = from, itemCount = count, columns = columns,
        dragOffsetX = dx, dragOffsetY = dy,
        itemWidth = 100f, itemHeight = 150f,
        horizontalSpacing = 12f, verticalSpacing = 12f,
        isRtl = rtl
    )

    // ---- RTL grid: left = next index, right = previous index ----

    @Test
    fun rtlDragLeftFromFirstCardMovesToNextIndex() {
        // Index 0 is top-RIGHT in RTL; its neighbour (index 1) is to the
        // physical left. This was target -1 (stuck) before the fix.
        val step = grid(from = 0, dx = -60f, dy = 0f, rtl = true)
        assertEquals(1, step?.targetIndex)
        // Slot jump is one pitch (100 + 12) to the physical left.
        assertEquals(-112f, step?.consumedX)
        assertEquals(0f, step?.consumedY)
    }

    @Test
    fun rtlDragRightMovesToPreviousIndex() {
        val step = grid(from = 1, dx = 60f, dy = 0f, rtl = true)
        assertEquals(0, step?.targetIndex)
        assertEquals(112f, step?.consumedX)
    }

    @Test
    fun rtlDragRightFromFirstCardCannotLeaveGrid() {
        // Right of index 0 is the grid edge in RTL: no swap.
        assertNull(grid(from = 0, dx = 60f, dy = 0f, rtl = true))
        // Left of the last card in a full row wraps to the next row's
        // first index, exactly as LTR rightward wrap does.
        assertEquals(2, grid(from = 1, dx = -60f, dy = 0f, rtl = true)?.targetIndex)
    }

    @Test
    fun rtlRowChangesAndDiagonal() {
        // Down one row: same column, +2 indices, consumed +162 (150 + 12).
        val down = grid(from = 0, dx = 0f, dy = 90f, rtl = true)
        assertEquals(2, down?.targetIndex)
        assertEquals(162f, down?.consumedY)
        // Up from row 1.
        assertEquals(1, grid(from = 3, dx = 0f, dy = -90f, rtl = true)?.targetIndex)
        // Diagonal left+down from index 0 lands on index 3.
        val diag = grid(from = 0, dx = -60f, dy = 90f, rtl = true)
        assertEquals(3, diag?.targetIndex)
        assertEquals(-112f, diag?.consumedX)
        assertEquals(162f, diag?.consumedY)
    }

    @Test
    fun belowHalfPitchDoesNotSwap() {
        assertNull(grid(from = 0, dx = -40f, dy = 0f, rtl = true))
        assertNull(grid(from = 0, dx = 0f, dy = 60f, rtl = true))
        assertNull(grid(from = 0, dx = 0f, dy = 0f, rtl = false))
    }

    // ---- LTR grid unchanged ----

    @Test
    fun ltrGridMathUnchanged() {
        val right = grid(from = 0, dx = 60f, dy = 0f, rtl = false)
        assertEquals(1, right?.targetIndex)
        assertEquals(112f, right?.consumedX)
        val left = grid(from = 1, dx = -60f, dy = 0f, rtl = false)
        assertEquals(0, left?.targetIndex)
        assertEquals(-112f, left?.consumedX)
        assertNull(grid(from = 0, dx = -60f, dy = 0f, rtl = false))
        assertEquals(2, grid(from = 0, dx = 0f, dy = 90f, rtl = false)?.targetIndex)
    }

    // ---- List view: vertical only, either direction ----

    @Test
    fun listViewIgnoresHorizontalDrag() {
        for (rtl in listOf(true, false)) {
            assertNull(grid(from = 1, dx = 200f, dy = 0f, rtl = rtl, columns = 1))
            assertNull(grid(from = 1, dx = -200f, dy = 0f, rtl = rtl, columns = 1))
            val down = grid(from = 1, dx = 200f, dy = 90f, rtl = rtl, columns = 1)
            assertEquals(2, down?.targetIndex)
            assertEquals(0f, down?.consumedX)
            assertEquals(162f, down?.consumedY)
        }
    }

    // ---- Full simulated RTL drag, as the UI drives it ----

    @Test
    fun simulatedRtlDragAcrossRowThenDown() {
        var order = listOf("a", "b", "c", "d")
        var index = 0
        var offsetX = 0f
        var offsetY = 0f
        // Finger moves left in 30px steps, then down: a travels
        // right-to-left across the top row, then to the second row.
        val moves = listOf(-30f to 0f, -30f to 0f, -30f to 0f, -30f to 0f,
            0f to 60f, 0f to 60f)
        for ((dx, dy) in moves) {
            offsetX += dx; offsetY += dy
            val step = grid(index, offsetX, offsetY, rtl = true, count = order.size)
            if (step != null) {
                order = order.toMutableList().apply {
                    add(step.targetIndex, removeAt(index))
                }
                index = step.targetIndex
                offsetX -= step.consumedX
                offsetY -= step.consumedY
            }
        }
        // a swapped past b (left), then dropped below c/d's row start:
        // final order has a last, everything else in original order.
        assertEquals(listOf("b", "c", "d", "a"), order)
        assertEquals(3, index)
    }

    // ---- Playlist chips: pinned «همه», RTL + LTR ----

    private val chipIds = listOf("default", "a", "b", "c")
    private val chipWidths = listOf(60f, 80f, 80f, 80f) // starts 0/72/164/256

    private fun chip(dragged: String, offset: Float, rtl: Boolean) =
        FavoriteReorderMath.playlistChipStep(
            ids = chipIds, draggedId = dragged, offsetX = offset,
            widths = chipWidths, spacing = 12f, isRtl = rtl
        )

    @Test
    fun rtlChipDragLeftMovesLaterRightMovesEarlier() {
        // RTL: later playlists sit further left.
        val later = chip("b", offset = -100f, rtl = true)
        assertEquals(listOf("default", "a", "c", "b"), later.ids)
        assertEquals(-8f, later.offsetX) // -100 + 92 slot shift, stays under finger
        val earlier = chip("b", offset = 100f, rtl = true)
        assertEquals(listOf("default", "b", "a", "c"), earlier.ids)
        assertEquals(8f, earlier.offsetX)
    }

    @Test
    fun ltrChipDragRightMovesLaterLeftMovesEarlier() {
        val later = chip("b", offset = 100f, rtl = false)
        assertEquals(listOf("default", "a", "c", "b"), later.ids)
        assertEquals(8f, later.offsetX)
        val earlier = chip("b", offset = -100f, rtl = false)
        assertEquals(listOf("default", "b", "a", "c"), earlier.ids)
        assertEquals(-8f, earlier.offsetX)
    }

    @Test
    fun pinnedAllChipNeverDisplaced() {
        // Dragging the first playlist hard toward «همه» may pull it over
        // the pinned chip (centre clamped to the row extent) but never
        // swaps with or displaces it; «همه» stays first.
        val rtl = chip("a", offset = 500f, rtl = true)
        assertEquals(chipIds, rtl.ids)
        assertEquals(112f, rtl.offsetX) // centre 112 -> row start 0
        val ltr = chip("a", offset = -500f, rtl = false)
        assertEquals(chipIds, ltr.ids)
        assertEquals(-112f, ltr.offsetX)
        // «همه» itself has no drag: dragging it is a no-op.
        assertEquals(chipIds, chip("default", offset = -200f, rtl = true).ids)
        assertEquals(chipIds, chip("default", offset = 200f, rtl = false).ids)
        // Dragging the last chip past the end clamps its centre to the
        // row end (336); order unchanged.
        val end = chip("c", offset = -500f, rtl = true)
        assertEquals(chipIds, end.ids)
        assertEquals(-40f, end.offsetX)
    }

    @Test
    fun chipCanReachFirstAndLastSlots() {
        // Regression: the old clamp stopped the centre exactly at the
        // slot-1 / last centre, so an equal-width chip could never swap
        // into those slots.
        assertEquals(
            listOf("default", "c", "a", "b"),
            chip("c", offset = 250f, rtl = true).ids
        )
        assertEquals(
            listOf("default", "b", "c", "a"),
            chip("a", offset = -250f, rtl = true).ids
        )
        assertEquals(
            listOf("default", "c", "a", "b"),
            chip("c", offset = -250f, rtl = false).ids
        )
    }

    // ---- Persistence: dragged order survives the JSON round-trip ----

    @Test
    fun gridDraggedFavoritesOrderPersists() {
        fun item(id: Int) = FavoriteItem(
            id = id, type = "movie", title = "t$id", description = "",
            year = 2000, imdb = 0.0, rating = 0.0, duration = null,
            image = "", cover = "", genres = emptyList(), country = emptyList()
        )
        // RTL drag of the first card left, then down (as simulated above),
        // then saveAllFavorites' JSON encode/decode on restart.
        var favorites = listOf(item(1), item(2), item(3), item(4))
        favorites = favorites.toMutableList().apply { add(1, removeAt(0)) }
        favorites = favorites.toMutableList().apply { add(3, removeAt(1)) }
        val restored = Json.decodeFromString<List<FavoriteItem>>(
            Json.encodeToString(favorites)
        )
        assertEquals(listOf(2, 3, 4, 1), restored.map { it.id })
    }

    @Test
    fun chipDraggedPlaylistOrderPersists() {
        val groups = listOf(
            FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
            FavoriteGroup(id = "a", name = "اکشن"),
            FavoriteGroup(id = "b", name = "کمدی"),
            FavoriteGroup(id = "c", name = "درام")
        )
        val step = chip("c", offset = 250f, rtl = true) // drag c to the front
        assertEquals(listOf("default", "c", "a", "b"), step.ids)
        val byId = groups.associateBy { it.id }
        val reordered = step.ids.mapNotNull { byId[it] }
        val restored = FavoriteGroupOrder.normalize(
            Json.decodeFromString<List<FavoriteGroup>>(Json.encodeToString(reordered))
        )
        assertEquals(listOf("default", "c", "a", "b"), restored.map { it.id })
        // Backup merge keeps the dragged order too (round 46 contract).
        val merged = FavoriteGroupOrder.mergeForBackup(groups, restored)
        assertEquals(listOf("default", "c", "a", "b"), merged.groups.map { it.id })
    }
}
