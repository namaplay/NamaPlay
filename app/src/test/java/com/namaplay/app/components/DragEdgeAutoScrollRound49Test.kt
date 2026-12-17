package com.namaplay.app.components

import com.namaplay.app.screens.FavoriteReorderMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Round 49, item 2 — filter-pill drag fix + fast movement.
 *
 * Jason: dragging the Search/Explore pills needed correction and a
 * pill could not be moved quickly left/right by holding and dragging.
 * Root causes: the row scroll was locked during a drag with no edge
 * auto-scroll (a 150dp pill could only travel within the viewport,
 * ~2 neighbours per gesture), and swaps needed a full 158dp pitch of
 * finger travel (centre-crossing). These tests pin the new
 * [DragEdgeAutoScroll] math (edge velocity, RTL/LTR scroll and offset
 * signs, consumed-amount feeding), the earlier swap threshold, fast
 * multi-swap in one event, and — the core regression — a pill
 * travelling the whole row under a STATIONARY finger held at the
 * edge, driven exactly as the UI drives it frame by frame.
 */
class DragEdgeAutoScrollRound49Test {

    // Row 0..1080px (360dp at density 3), 72dp edge zones, 950dp/s max.
    private val rowLeft = 0f
    private val rowRight = 1080f
    private val edgeZone = 216f
    private val maxSpeed = 2850f

    private fun velocity(fingerX: Float) = DragEdgeAutoScroll.velocityPxPerSec(
        fingerX, rowLeft, rowRight, edgeZone, maxSpeed
    )

    // ---- Edge velocity ----

    @Test
    fun velocityZeroInMiddleAndAtZoneBoundary() {
        assertEquals(0f, velocity(540f)) // centre of the row
        assertEquals(0f, velocity(edgeZone)) // inner boundary, left zone
        assertEquals(0f, velocity(rowRight - edgeZone)) // right zone
        assertEquals(0f, velocity(Float.NaN)) // no drag tracked
    }

    @Test
    fun velocitySignIsPhysicalAndRampsToMaxAtEdge() {
        // Near the left edge: negative (reveal content on the left).
        assertTrue(velocity(100f) < 0f)
        // Near the right edge: positive.
        assertTrue(velocity(980f) > 0f)
        // Right at / past the edge: full speed, clamped.
        assertEquals(-maxSpeed, velocity(0f))
        assertEquals(-maxSpeed, velocity(-50f))
        assertEquals(maxSpeed, velocity(rowRight))
        assertEquals(maxSpeed, velocity(rowRight + 50f))
        // Deeper into the zone = faster (monotonic), both sides.
        assertTrue(abs(velocity(20f)) > abs(velocity(100f)))
        assertTrue(abs(velocity(100f)) > abs(velocity(200f)))
        assertTrue(abs(velocity(1060f)) > abs(velocity(980f)))
        assertTrue(abs(velocity(980f)) > abs(velocity(880f)))
        // Inner half of the zone stays slow/controllable (< half max).
        assertTrue(abs(velocity(edgeZone / 2)) < maxSpeed / 2)
    }

    // ---- Scroll / offset signs, RTL and LTR ----

    @Test
    fun scrollDeltaSignFollowsLayoutDirection() {
        val dt = 0.016f
        // Finger at the LEFT edge (physical velocity negative):
        // RTL reveals later pills there -> scrollBy positive (toward
        // the end of the list); LTR reveals earlier -> negative.
        assertTrue(DragEdgeAutoScroll.scrollDeltaPx(-1000f, isRtl = true, dt) > 0f)
        assertTrue(DragEdgeAutoScroll.scrollDeltaPx(-1000f, isRtl = false, dt) < 0f)
        // Finger at the RIGHT edge: the mirror image.
        assertTrue(DragEdgeAutoScroll.scrollDeltaPx(1000f, isRtl = true, dt) < 0f)
        assertTrue(DragEdgeAutoScroll.scrollDeltaPx(1000f, isRtl = false, dt) > 0f)
        // Magnitude is velocity * frame time.
        assertEquals(
            16f,
            DragEdgeAutoScroll.scrollDeltaPx(-1000f, isRtl = true, dt),
            0.001f
        )
    }

    @Test
    fun offsetDeltaKeepsPillUnderFingerAndStopsAtRowEnd() {
        // Offset grows in the PHYSICAL direction of the finger's edge
        // by the consumed amount, whatever sign scrollBy used.
        assertEquals(-30f, DragEdgeAutoScroll.offsetDeltaPx(-1000f, 30f))
        assertEquals(-30f, DragEdgeAutoScroll.offsetDeltaPx(-1000f, -30f))
        assertEquals(30f, DragEdgeAutoScroll.offsetDeltaPx(1000f, -30f))
        assertEquals(30f, DragEdgeAutoScroll.offsetDeltaPx(1000f, 30f))
        // Row end reached: nothing consumed, no phantom offset fed,
        // so the pill cannot drift from the finger or swap past the end.
        assertEquals(0f, DragEdgeAutoScroll.offsetDeltaPx(-1000f, 0f))
        assertEquals(0f, DragEdgeAutoScroll.offsetDeltaPx(1000f, 0f))
    }

    // ---- Earlier swap threshold (was centre-crossing) ----

    // Four 150-wide pills, 8 spacing: pitch 158, centres 75/233/391/549.
    // Round-49 threshold was centre 30% into the neighbour slot
    // (~128 of travel); round 50 lowered it to 10% (~98 of travel)
    // because at 30% the dragged pill covered most of its neighbour
    // before the neighbour glided aside (see DragOverlapRound50Test).
    private val ids = listOf("sort", "genre", "actors", "more")
    private val widths = listOf(150f, 150f, 150f, 150f)

    private fun chip(dragged: String, offset: Float, rtl: Boolean) =
        FilterPillOrder.chipStep(ids, dragged, offset, widths, 8f, rtl)

    @Test
    fun swapHappensBeforeCentreCrossing() {
        // 130 of travel swaps (centre-crossing needed > 158);
        // 90 still does not (round-50 threshold ~98). RTL and LTR.
        assertEquals(
            listOf("sort", "actors", "genre", "more"),
            chip("genre", offset = -130f, rtl = true).ids
        )
        assertEquals(ids, chip("genre", offset = -90f, rtl = true).ids)
        assertEquals(
            listOf("genre", "sort", "actors", "more"),
            chip("genre", offset = 130f, rtl = true).ids
        )
        assertEquals(
            listOf("sort", "actors", "genre", "more"),
            chip("genre", offset = 130f, rtl = false).ids
        )
        assertEquals(ids, chip("genre", offset = 90f, rtl = false).ids)
        // No oscillation: after swapping at 130, the same offset fed
        // again (finger held still) does not swap back.
        val swapped = chip("genre", offset = -130f, rtl = true)
        val held = FilterPillOrder.chipStep(
            swapped.ids, "genre", swapped.offsetX, widths, 8f, isRtl = true
        )
        assertEquals(swapped.ids, held.ids)
    }

    @Test
    fun playlistChipSwapAlsoEarlier() {
        // Playlist chips share the threshold: b (centre 204) toward c
        // (start 256, width 80) swaps after ~60 of travel (round 50;
        // was ~76), not 92.
        val chipIds = listOf("default", "a", "b", "c")
        val chipWidths = listOf(60f, 80f, 80f, 80f)
        fun playlist(offset: Float, rtl: Boolean) =
            FavoriteReorderMath.playlistChipStep(
                chipIds, "b", offset, chipWidths, 12f, rtl
            )
        assertEquals(
            listOf("default", "a", "c", "b"), playlist(-80f, rtl = true).ids
        )
        assertEquals(chipIds, playlist(-50f, rtl = true).ids)
        assertEquals(
            listOf("default", "a", "c", "b"), playlist(80f, rtl = false).ids
        )
        assertEquals(chipIds, playlist(50f, rtl = false).ids)
    }

    @Test
    fun fastDragMultiSwapsInOneEvent() {
        // One fast flick event crossing three neighbours at once:
        // the step loop swaps through all of them, residual offset
        // keeps the pill under the finger.
        val rtl = chip("sort", offset = -500f, rtl = true)
        assertEquals(listOf("genre", "actors", "more", "sort"), rtl.ids)
        assertEquals(-26f, rtl.offsetX) // -500 + 3 * 158 slot shifts
        val ltr = chip("more", offset = -500f, rtl = false)
        assertEquals(listOf("more", "sort", "genre", "actors"), ltr.ids)
        assertEquals(-26f, ltr.offsetX)
    }

    // ---- Edge auto-scroll carries a pill the full row ----

    /**
     * Drive the UI's frame loop in miniature: finger held stationary
     * at [fingerX], each 16ms frame scrolls the row (consuming at
     * most [scrollBudgetPx] in total, like a real row end) and feeds
     * the consumed scroll into the chip-step offset. Returns the
     * final order and the dragged pill's index after every frame.
     */
    private fun autoScrollDrag(
        startIds: List<String>,
        draggedId: String,
        fingerX: Float,
        isRtl: Boolean,
        frames: Int,
        scrollBudgetPx: Float = Float.MAX_VALUE
    ): Pair<List<String>, List<Int>> {
        var order = startIds
        var offset = 0f
        var budget = scrollBudgetPx
        val indices = mutableListOf(order.indexOf(draggedId))
        val pillWidths = List(startIds.size) { 450f } // 150dp at density 3
        repeat(frames) {
            val v = velocity(fingerX)
            val requested = DragEdgeAutoScroll.scrollDeltaPx(v, isRtl, 0.016f)
            val consumed = requested.coerceIn(-budget, budget)
            budget -= abs(consumed)
            offset += DragEdgeAutoScroll.offsetDeltaPx(v, consumed)
            val step = FilterPillOrder.chipStep(
                order, draggedId, offset, pillWidths, 24f, isRtl
            )
            order = step.ids
            offset = step.offsetX
            indices.add(order.indexOf(draggedId))
        }
        return order to indices
    }

    @Test
    fun rtlStationaryFingerAtLeftEdgeCarriesPillToEnd() {
        // The complaint's core case: Persian/RTL, Sort picked up at
        // the right, finger held at the LEFT edge without moving.
        // Before round 49 this swapped nothing (no finger travel, no
        // scroll); now Sort travels the whole row to the end.
        val start = FilterPillOrder.DEFAULT_ORDER.take(10)
        val (order, indices) = autoScrollDrag(
            start, draggedId = "sort", fingerX = 0f, isRtl = true,
            frames = 200 // ~3.2s at 60fps, more than enough
        )
        assertEquals(start.drop(1) + "sort", order)
        // Index only ever moves later, one neighbour at a time.
        assertTrue(indices.zipWithNext().all { (a, b) -> b == a || b == a + 1 })
        assertEquals(9, indices.last())
        // And it gets there quickly: full row within ~1.5s of frames.
        assertTrue(indices.indexOf(9) in 1..95)
    }

    @Test
    fun rtlStationaryFingerAtRightEdgeCarriesPillToFront() {
        val start = FilterPillOrder.DEFAULT_ORDER.take(10)
        val (order, indices) = autoScrollDrag(
            start, draggedId = start.last(), fingerX = rowRight, isRtl = true,
            frames = 200
        )
        assertEquals(listOf(start.last()) + start.dropLast(1), order)
        assertTrue(indices.zipWithNext().all { (a, b) -> b == a || b == a - 1 })
        assertEquals(0, indices.last())
    }

    @Test
    fun ltrStationaryFingerAtEdgesCarriesPillBothWays() {
        val start = FilterPillOrder.DEFAULT_ORDER.take(10)
        val (toEnd, _) = autoScrollDrag(
            start, draggedId = "sort", fingerX = rowRight, isRtl = false,
            frames = 200
        )
        assertEquals(start.drop(1) + "sort", toEnd)
        val (toFront, _) = autoScrollDrag(
            start, draggedId = start.last(), fingerX = 0f, isRtl = false,
            frames = 200
        )
        assertEquals(listOf(start.last()) + start.dropLast(1), toFront)
    }

    @Test
    fun autoScrollStopsFeedingOffsetWhenRowEndReached() {
        // Only 500px of scroll left in the row: the pill swaps past
        // the one neighbour that fits, then consumption hits zero and
        // the order is stable for the remaining held frames — no
        // phantom travel past what the row actually scrolled.
        val start = FilterPillOrder.DEFAULT_ORDER.take(10)
        val (order, indices) = autoScrollDrag(
            start, draggedId = "sort", fingerX = 0f, isRtl = true,
            frames = 200, scrollBudgetPx = 500f
        )
        assertEquals(1, indices.last()) // one 474px pitch fits in 500px
        assertEquals(start[1], order[0])
        assertEquals("sort", order[1])
        // Stable once the budget is spent.
        assertTrue(indices.takeLast(100).all { it == 1 })
    }

    @Test
    fun fingerInMiddleAutoScrollsNothing() {
        val start = FilterPillOrder.DEFAULT_ORDER.take(10)
        val (order, indices) = autoScrollDrag(
            start, draggedId = "sort", fingerX = 540f, isRtl = true,
            frames = 200
        )
        assertEquals(start, order)
        assertTrue(indices.all { it == 0 })
    }
}
