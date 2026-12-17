package com.namaplay.app.components

import com.namaplay.app.screens.FavoriteReorderMath
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 50, item 2 — filter-pill / playlist-chip drag overlap.
 *
 * Jason's recording: dragging a filter pill in RTL, the pills sat on
 * top of each other with both labels showing through (مرتب‌سازی over
 * همهٔ ژانرها). Two causes: the glass pill fill is translucent (fixed
 * in the UI with an opaque backing behind the dragged pill/chip —
 * not unit-testable here), and the swap threshold (centre 30% into
 * the neighbour's slot) meant a 150dp pill covered ~80% of its
 * neighbour before the neighbour glided aside. The threshold is now
 * 10%: the neighbour starts gliding after ~98dp of travel, while the
 * reverse threshold still sits ~38dp behind the swap point so swaps
 * cannot oscillate. These tests pin the earlier swap, the hysteresis
 * and the RTL/LTR symmetry for both copies of the math (filter pills
 * and playlist chips).
 */
class DragOverlapRound50Test {

    // Four 150-wide pills, 8 spacing: starts 0/158/316/474,
    // centres 75/233/391/549. Genre (index 1) swapping later needs
    // its centre past 316 + 0.10*150 = 331, i.e. 98 of travel.
    private val pillIds = listOf("sort", "genre", "actors", "more")
    private val pillWidths = listOf(150f, 150f, 150f, 150f)

    private fun pill(offset: Float, rtl: Boolean) =
        FilterPillOrder.chipStep(pillIds, "genre", offset, pillWidths, 8f, rtl)

    @Test
    fun pillNeighbourGlidesAsideEarlyLtrAndRtl() {
        // Just short of the threshold: no swap yet, either direction.
        assertEquals(pillIds, pill(97f, rtl = false).ids)
        assertEquals(pillIds, pill(-97f, rtl = true).ids)
        // Just past it (~98dp travel, was ~128dp at round 49's 0.30):
        // swapped, offset reduced by the 158 slot shift so the pill
        // stays under the finger.
        val ltr = pill(99f, rtl = false)
        assertEquals(listOf("sort", "actors", "genre", "more"), ltr.ids)
        assertEquals(-59f, ltr.offsetX)
        val rtl = pill(-99f, rtl = true)
        assertEquals(listOf("sort", "actors", "genre", "more"), rtl.ids)
        assertEquals(59f, rtl.offsetX)
    }

    @Test
    fun pillSwapDoesNotOscillateOnSmallReverse() {
        // Swap later (LTR), then drag back 30: still swapped (the
        // reverse threshold is ~38 behind the swap point).
        val swapped = pill(99f, rtl = false)
        val back30 = FilterPillOrder.chipStep(
            swapped.ids, "genre", swapped.offsetX - 30f, pillWidths, 8f, false
        )
        assertEquals(listOf("sort", "actors", "genre", "more"), back30.ids)
        // Drag back 50 in total: swaps back to the original order.
        val back50 = FilterPillOrder.chipStep(
            swapped.ids, "genre", swapped.offsetX - 50f, pillWidths, 8f, false
        )
        assertEquals(pillIds, back50.ids)
        // Same in RTL (physical signs mirrored).
        val swappedRtl = pill(-99f, rtl = true)
        val back30Rtl = FilterPillOrder.chipStep(
            swappedRtl.ids, "genre", swappedRtl.offsetX + 30f,
            pillWidths, 8f, true
        )
        assertEquals(listOf("sort", "actors", "genre", "more"), back30Rtl.ids)
        val back50Rtl = FilterPillOrder.chipStep(
            swappedRtl.ids, "genre", swappedRtl.offsetX + 50f,
            pillWidths, 8f, true
        )
        assertEquals(pillIds, back50Rtl.ids)
    }

    @Test
    fun pillIncrementalDragSwapsOncePerNeighbour() {
        // Drive it like the UI: 10px finger steps, RTL, genre dragged
        // left across two neighbours. Order must change exactly twice
        // (no flip-flopping) and end two slots later.
        var order = pillIds
        var offset = 0f
        var changes = 0
        repeat(30) {
            val step = FilterPillOrder.chipStep(
                order, "genre", offset - 10f, pillWidths, 8f, isRtl = true
            )
            if (step.ids != order) changes++
            order = step.ids
            offset = step.offsetX
        }
        assertEquals(listOf("sort", "actors", "more", "genre"), order)
        assertEquals(2, changes)
    }

    // Playlist chips: pinned «همه» + three 80-wide chips, 12 spacing:
    // starts 0/72/164/256, centres 30/112/204/296. Chip b (index 2)
    // swapping later needs its centre past 256 + 0.10*80 = 264, i.e.
    // 60 of travel (was 76 at 0.30).
    private val chipIds = listOf("default", "a", "b", "c")
    private val chipWidths = listOf(60f, 80f, 80f, 80f)

    private fun chip(offset: Float, rtl: Boolean) =
        FavoriteReorderMath.playlistChipStep(
            chipIds, "b", offset, chipWidths, 12f, rtl
        )

    @Test
    fun playlistNeighbourGlidesAsideEarlyLtrAndRtl() {
        assertEquals(chipIds, chip(59f, rtl = false).ids)
        assertEquals(chipIds, chip(-59f, rtl = true).ids)
        val ltr = chip(61f, rtl = false)
        assertEquals(listOf("default", "a", "c", "b"), ltr.ids)
        assertEquals(-31f, ltr.offsetX) // 61 - 92 slot shift
        val rtl = chip(-61f, rtl = true)
        assertEquals(listOf("default", "a", "c", "b"), rtl.ids)
        assertEquals(31f, rtl.offsetX)
    }

    @Test
    fun playlistSwapDoesNotOscillateOnSmallReverse() {
        // Reverse threshold sits 12 + 2*0.10*80 = 28 behind the swap
        // point: back 20 keeps the swap, back 40 undoes it.
        val swapped = chip(61f, rtl = false)
        val back20 = FavoriteReorderMath.playlistChipStep(
            swapped.ids, "b", swapped.offsetX - 20f, chipWidths, 12f, false
        )
        assertEquals(listOf("default", "a", "c", "b"), back20.ids)
        val back40 = FavoriteReorderMath.playlistChipStep(
            swapped.ids, "b", swapped.offsetX - 40f, chipWidths, 12f, false
        )
        assertEquals(chipIds, back40.ids)
        // RTL mirror.
        val swappedRtl = chip(-61f, rtl = true)
        val back20Rtl = FavoriteReorderMath.playlistChipStep(
            swappedRtl.ids, "b", swappedRtl.offsetX + 20f,
            chipWidths, 12f, true
        )
        assertEquals(listOf("default", "a", "c", "b"), back20Rtl.ids)
        val back40Rtl = FavoriteReorderMath.playlistChipStep(
            swappedRtl.ids, "b", swappedRtl.offsetX + 40f,
            chipWidths, 12f, true
        )
        assertEquals(chipIds, back40Rtl.ids)
    }
}
