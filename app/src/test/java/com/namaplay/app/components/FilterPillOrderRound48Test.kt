package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 48, item 1 — reorderable filter pills in Search and Explore.
 *
 * One shared order (the row is the shared GenreFilterSection), each
 * screen showing the subsequence it offers. These tests pin: the
 * default order reproducing every screen's pre-round-48 row, the
 * merge rules (unknown/new pills appended, never dropped; reordering
 * on one screen never moves pills that screen does not show), the
 * stored encoding round-trip, the RTL/LTR drag math (adapted from
 * the playlist-chip math, but with NO pinned first pill), and the
 * TV one-step move.
 */
class FilterPillOrderRound48Test {

    private val d = FilterPillOrder.DEFAULT_ORDER

    // ---- Default order = every screen's old row ----

    @Test
    fun defaultOrderReproducesOldRows() {
        // Phone Search (showAllExtraFilters): sort, content type,
        // genre, collections, platforms, actors, country, year,
        // status, more.
        assertEquals(
            listOf("sort", "content-type", "genre", "collections",
                "platforms", "actors", "country", "year", "status", "more"),
            FilterPillOrder.merge(emptyList(), listOf(
                "sort", "content-type", "genre", "collections", "platforms",
                "actors", "country", "year", "status", "more"))
        )
        // Phone Movies: no content type, no status.
        assertEquals(
            listOf("sort", "genre", "collections", "platforms", "actors",
                "country", "year", "more"),
            FilterPillOrder.merge(emptyList(), listOf(
                "sort", "genre", "collections", "platforms", "actors",
                "country", "year", "more"))
        )
        // TV Movies: extra filters as pills, no status, no more.
        assertEquals(
            listOf("sort", "genre", "collections", "platforms", "actors",
                "country", "year", "imdb", "quality", "language", "duration"),
            FilterPillOrder.merge(emptyList(), listOf(
                "sort", "genre", "collections", "platforms", "actors",
                "country", "year", "imdb", "quality", "language", "duration"))
        )
        // TV Series: status instead of quality/duration.
        assertEquals(
            listOf("sort", "genre", "collections", "platforms", "actors",
                "country", "year", "imdb", "language", "status"),
            FilterPillOrder.merge(emptyList(), listOf(
                "sort", "genre", "collections", "platforms", "actors",
                "country", "year", "imdb", "language", "status"))
        )
        // Country screen wrapper: sort, genre, collections,
        // platforms, actors only.
        assertEquals(
            listOf("sort", "genre", "collections", "platforms", "actors"),
            FilterPillOrder.merge(emptyList(), listOf(
                "sort", "genre", "collections", "platforms", "actors"))
        )
        // The default list itself is every known pill exactly once.
        assertEquals(15, d.size) // round 59: + directors pill
        assertEquals(d.size, d.distinct().size)
    }

    // ---- Merge: stored order wins, nothing dropped ----

    @Test
    fun mergeAppliesStoredOrderToVisibleSubsequence() {
        val stored = listOf("actors", "genre", "sort", "content-type",
            "collections", "platforms", "country", "year", "imdb",
            "quality", "language", "status", "duration", "more")
        // Phone Movies sees its subsequence in the stored order.
        assertEquals(
            listOf("actors", "genre", "sort", "collections", "platforms",
                "country", "year", "more"),
            FilterPillOrder.merge(stored, listOf(
                "sort", "genre", "collections", "platforms", "actors",
                "country", "year", "more"))
        )
    }

    @Test
    fun mergeAppendsNewAndIgnoresUnknownOrDuplicateStoredIds() {
        // A stored order from before a future pill existed: the new
        // pill appends at the end, the rest keep their order.
        assertEquals(
            listOf("genre", "sort", "actors", "future-pill"),
            FilterPillOrder.merge(
                listOf("genre", "sort", "actors"),
                listOf("sort", "genre", "actors", "future-pill"))
        )
        // Unknown ids in the stored order (removed pill, corruption)
        // and duplicates never drop or duplicate a real pill.
        assertEquals(
            listOf("genre", "sort", "actors"),
            FilterPillOrder.merge(
                listOf("gone", "genre", "genre", "sort"),
                listOf("sort", "genre", "actors"))
        )
        assertEquals(
            listOf("sort", "genre"),
            FilterPillOrder.merge(listOf("gone", "also-gone"),
                listOf("sort", "genre"))
        )
    }

    @Test
    fun mergeVisibleIntoStoredKeepsHiddenPillSlots() {
        // Reorder on phone Movies (no content-type/status): those
        // hidden pills keep their slots in the full stored order.
        val visibleMovies = listOf("actors", "sort", "genre",
            "collections", "platforms", "country", "year", "more")
        val stored = FilterPillOrder.mergeVisibleIntoStored(d, visibleMovies)
        assertEquals(
            listOf("actors", "content-type", "sort", "genre",
                "collections", "platforms", "directors", "country", "year",
                "imdb", "quality", "language", "status", "duration", "more"),
            stored
        )
        // And Search then shows content-type still second-ish, with
        // the Movies reorder applied around it.
        assertEquals(
            listOf("actors", "content-type", "sort", "genre",
                "collections", "platforms", "country", "year", "status",
                "more"),
            FilterPillOrder.merge(stored, listOf(
                "sort", "content-type", "genre", "collections",
                "platforms", "actors", "country", "year", "status",
                "more"))
        )
        // Visible ids not in the stored order append at the end.
        assertEquals(
            listOf("sort", "genre", "future-pill"),
            FilterPillOrder.mergeVisibleIntoStored(
                listOf("sort", "genre"),
                listOf("sort", "genre", "future-pill"))
        )
        // Empty stored order: the visible order becomes the order.
        assertEquals(
            visibleMovies,
            FilterPillOrder.mergeVisibleIntoStored(emptyList(), visibleMovies)
        )
    }

    // ---- Stored encoding ----

    @Test
    fun encodeDecodeRoundTrip() {
        val order = listOf("actors", "sort", "genre", "more")
        assertEquals("actors,sort,genre,more", FilterPillOrder.encode(order))
        assertEquals(order, FilterPillOrder.decode("actors,sort,genre,more"))
        assertEquals(emptyList<String>(), FilterPillOrder.decode(null))
        assertEquals(emptyList<String>(), FilterPillOrder.decode(""))
        // Tolerant: spaces, blanks, duplicates.
        assertEquals(
            listOf("actors", "sort"),
            FilterPillOrder.decode(" actors , ,sort,actors,")
        )
        // Full default order survives the round-trip (restart).
        assertEquals(d, FilterPillOrder.decode(FilterPillOrder.encode(d)))
    }

    // ---- Drag math: no pinned pill, RTL sign flip ----

    // Four 150-wide pills, 8 spacing: starts 0/158/316/474,
    // centres 75/233/391/549, row end 624.
    private val ids = listOf("sort", "genre", "actors", "more")
    private val widths = listOf(150f, 150f, 150f, 150f)

    private fun chip(dragged: String, offset: Float, rtl: Boolean) =
        FilterPillOrder.chipStep(ids, dragged, offset, widths, 8f, rtl)

    @Test
    fun rtlDragLeftMovesLaterRightMovesEarlier() {
        // RTL: later pills sit further left (index 0 at the right).
        val later = chip("genre", offset = -200f, rtl = true)
        assertEquals(listOf("sort", "actors", "genre", "more"), later.ids)
        assertEquals(-42f, later.offsetX) // -200 + 158 slot shift
        val earlier = chip("genre", offset = 200f, rtl = true)
        assertEquals(listOf("genre", "sort", "actors", "more"), earlier.ids)
        assertEquals(42f, earlier.offsetX)
    }

    @Test
    fun ltrDragRightMovesLaterLeftMovesEarlier() {
        val later = chip("genre", offset = 200f, rtl = false)
        assertEquals(listOf("sort", "actors", "genre", "more"), later.ids)
        assertEquals(42f, later.offsetX)
        val earlier = chip("genre", offset = -200f, rtl = false)
        assertEquals(listOf("genre", "sort", "actors", "more"), earlier.ids)
        assertEquals(-42f, earlier.offsetX)
    }

    @Test
    fun firstPillIsNotPinnedAndBothEndsReachable() {
        // Unlike playlist «همه», Sort can be dragged away from the
        // front, and any pill can reach either end, both directions.
        assertEquals(
            listOf("genre", "actors", "more", "sort"),
            chip("sort", offset = -600f, rtl = true).ids
        )
        assertEquals(
            listOf("genre", "actors", "more", "sort"),
            chip("sort", offset = 600f, rtl = false).ids
        )
        assertEquals(
            listOf("more", "sort", "genre", "actors"),
            chip("more", offset = 600f, rtl = true).ids
        )
        assertEquals(
            listOf("more", "sort", "genre", "actors"),
            chip("more", offset = -600f, rtl = false).ids
        )
    }

    @Test
    fun dragClampsToRowExtentAndSmallDragSwapsNothing() {
        // Centre clamped to the row extent: sort dragged hard right
        // in RTL (toward the row start) stays first, offset clamped
        // so its centre stops at 0 (75 -> 0, physical +75).
        val clamped = chip("sort", offset = 500f, rtl = true)
        assertEquals(ids, clamped.ids)
        assertEquals(75f, clamped.offsetX)
        val clampedLtr = chip("more", offset = 500f, rtl = false)
        assertEquals(ids, clampedLtr.ids)
        assertEquals(75f, clampedLtr.offsetX) // centre 549 -> row end 624
        // Below the neighbour's centre: no swap yet.
        assertEquals(ids, chip("genre", offset = -50f, rtl = true).ids)
        assertEquals(ids, chip("genre", offset = 50f, rtl = false).ids)
        // Unknown pill / bad widths: no-op.
        assertEquals(ids, chip("nope", offset = -200f, rtl = true).ids)
        assertEquals(
            ids,
            FilterPillOrder.chipStep(ids, "genre", -200f,
                listOf(150f, 0f, 150f, 150f), 8f, true).ids
        )
    }

    @Test
    fun simulatedRtlDragAcrossRow() {
        // Finger moves left in 40px steps, as the UI drives it:
        // sort travels right-to-left across the whole row.
        var order = ids
        var offset = 0f
        repeat(12) {
            val step = FilterPillOrder.chipStep(
                order, "sort", offset - 40f, widths, 8f, isRtl = true
            )
            order = step.ids
            offset = step.offsetX
        }
        assertEquals(listOf("genre", "actors", "more", "sort"), order)
    }

    // ---- TV one-step move ----

    @Test
    fun tvMoveEarlierLaterAndBounds() {
        assertEquals(
            listOf("genre", "sort", "actors", "more"),
            FilterPillOrder.move(ids, "genre", -1)
        )
        assertEquals(
            listOf("sort", "actors", "genre", "more"),
            FilterPillOrder.move(ids, "genre", 1)
        )
        // At the bounds (menu hides those items, math is safe anyway).
        assertEquals(ids, FilterPillOrder.move(ids, "sort", -1))
        assertEquals(ids, FilterPillOrder.move(ids, "more", 1))
        assertEquals(ids, FilterPillOrder.move(ids, "nope", 1))
    }
}
