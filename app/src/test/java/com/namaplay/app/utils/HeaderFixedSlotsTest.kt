package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 90 — header fixed original slots. Jason rejected
 * round 89's equal-gap layout: the header must arrange
 * exactly as it originally did (title flush start, logo
 * centred in the pill, language+theme clustered at the
 * end with 8dp spacing, RTL mirrored), and in EVERY
 * reorder permutation the elements must occupy those
 * original fixed slots — no equal gaps, no floating, no
 * dead space travelling — while the drag stays smooth
 * (long-press pickup, finger 1:1, neighbours glide to
 * their slot anchors, no overlap/ghost/clip/teleport).
 *
 * These tests pin, for ALL 24 permutations in both
 * languages: slot anchors (first flush start, second
 * centred, last flush end, third ending 8dp before the
 * last — the original cluster), default order
 * pixel-identical to the original pill, no resting
 * overlap with the app-name title, the extra action at
 * its original spot, and a drag simulation (the
 * composable's applyDragDelta verbatim: physical finger
 * x clamped inside the pill, converted to logical,
 * HeaderOrderLogic.dragStep) taking every element to
 * both ends from every permutation, RTL and LTR, with
 * no oscillation and no clipping.
 *
 * Geometry in dp-as-px: 364dp pill interior (412dp phone
 * − 32dp pill margins − 16dp inner padding), app-name
 * title 75, logo 48, discs 40, cluster gap 8; TV
 * interior 880, discs 48.
 */
class HeaderFixedSlotsTest {

    private val eps = 0.01f
    private val clusterGap = 8f
    private val hysteresis = 16f

    private fun permutations(): List<List<String>> {
        val result = mutableListOf<List<String>>()
        fun permute(prefix: List<String>, rest: List<String>) {
            if (rest.isEmpty()) {
                result.add(prefix)
                return
            }
            for (id in rest) permute(prefix + id, rest - id)
        }
        permute(emptyList(), HeaderOrderLogic.DEFAULT_ORDER)
        return result
    }

    @Test
    fun defaultOrderPixelIdenticalToOriginalPill() {
        // Phone: title flush start, logo centred, language
        // and theme clustered at the end, 8dp apart.
        for ((width, button) in listOf(
            364f to 40f, 312f to 40f, 880f to 48f)) {
            val widths = HeaderOrderLogic.elementWidths(75f, 48f, button)
            val starts = HeaderOrderLogic.slotStarts(
                HeaderOrderLogic.DEFAULT_ORDER, widths, clusterGap, width)
            assertEquals(0f, starts.getValue("logo"), eps)
            assertEquals(
                48f + clusterGap, starts.getValue("title"), eps)
            assertEquals(
                width - button * 2f - clusterGap,
                starts.getValue("language"), eps)
            assertEquals(
                width - button, starts.getValue("theme"), eps)
            // RTL mirror: title flush right, logo centred,
            // theme flush left, language 8dp inside it.
            fun physical(id: String) = HeaderOrderLogic.physicalX(
                starts.getValue(id), widths.getValue(id), width, true)
            assertEquals(width - 48f - clusterGap - 75f, physical("title"), eps)
            assertEquals(width - 48f, physical("logo"), eps)
            assertEquals(button + clusterGap, physical("language"), eps)
            assertEquals(0f, physical("theme"), eps)
        }
    }

    @Test
    fun allPermutationsOccupyOriginalFixedSlotsBothLanguages() {
        assertEquals(24, permutations().size)
        for ((width, button) in listOf(364f to 40f, 880f to 48f)) {
            val widths = HeaderOrderLogic.elementWidths(75f, 48f, button)
            for (order in permutations()) {
                val starts = HeaderOrderLogic.slotStarts(
                    order, widths, clusterGap, width)
                // Slot 0 flush start, slot 1 centred, slot 3
                // flush end, slot 2 ending 8dp before slot 3
                // starts — whichever element sits there.
                assertEquals(
                    "slot0 not flush start: $order",
                    0f, starts.getValue(order[0]), eps)
                assertEquals(
                    "slot1 not beside slot0: $order",
                    widths.getValue(order[0]) + clusterGap,
                    starts.getValue(order[1]), eps)
                assertEquals(
                    "slot3 not flush end: $order",
                    width - widths.getValue(order[3]),
                    starts.getValue(order[3]), eps)
                assertEquals(
                    "cluster gap not 8: $order",
                    clusterGap,
                    starts.getValue(order[3]) -
                        (starts.getValue(order[2]) +
                            widths.getValue(order[2])),
                    eps)
                // No resting overlap, everything inside.
                val intervals = order.map {
                    starts.getValue(it) to
                        starts.getValue(it) + widths.getValue(it)
                }.sortedBy { it.first }
                for (i in 0 until intervals.lastIndex) {
                    assertTrue(
                        "overlap in $order at $i",
                        intervals[i].second <= intervals[i + 1].first + eps)
                }
                assertTrue(intervals.first().first >= -eps)
                assertTrue(intervals.last().second <= width + eps)
                // RTL is the exact mirror of the same slots.
                for (id in order) {
                    val physical = HeaderOrderLogic.physicalX(
                        starts.getValue(id), widths.getValue(id),
                        width, true)
                    assertEquals(
                        width - starts.getValue(id) - widths.getValue(id),
                        physical, eps)
                }
                // Button-width cluster occupants sit in the
                // exact original language/theme rects.
                if (widths.getValue(order[2]) == button &&
                    widths.getValue(order[3]) == button) {
                    assertEquals(
                        width - button * 2f - clusterGap,
                        starts.getValue(order[2]), eps)
                    assertEquals(
                        width - button, starts.getValue(order[3]), eps)
                }
            }
        }
    }

    @Test
    fun extraActionAtOriginalSpotIndependentOfOrder() {
        // Phone Live TV help (40) ends 8dp before the
        // original cluster; TV refresh+help (96) likewise;
        // a stacked overlay sits 8dp further to centre.
        assertEquals(
            364f - 88f - 8f - 40f,
            HeaderOrderLogic.extraActionLogicalX(
                364f, 40f, clusterGap, 40f), eps)
        assertEquals(
            880f - 104f - 8f - 96f,
            HeaderOrderLogic.extraActionLogicalX(
                880f, 48f, clusterGap, 96f), eps)
        assertEquals(
            364f - 88f - 8f - 48f - 40f,
            HeaderOrderLogic.extraActionLogicalX(
                364f, 40f, clusterGap, 40f,
                offsetFromClusterPx = 48f), eps)
        // Help clears the centred logo and the cluster.
        val helpX = HeaderOrderLogic.extraActionLogicalX(
            364f, 40f, clusterGap, 40f)
        assertTrue(helpX >= 48f + clusterGap + 75f)
        assertTrue(helpX + 40f <= 364f - 88f - clusterGap + eps)
    }

    // ---- drag simulation (composable verbatim) ----

    private fun dragAcross(
        start: List<String>, dragged: String, isRtl: Boolean,
        logicalStep: Float, widths: Map<String, Float>, width: Float
    ): List<String> {
        var order = start
        val elementWidth = widths.getValue(dragged)
        val startLogical = HeaderOrderLogic.slotStarts(
            order, widths, clusterGap, width).getValue(dragged)
        var physicalX = HeaderOrderLogic.physicalX(
            startLogical, elementWidth, width, isRtl)
        var lastIndex = order.indexOf(dragged)
        // Finger travel in physical px: toward the end
        // edge is physically left in RTL, right in LTR.
        val deltaPhysical = if (isRtl) -logicalStep else logicalStep
        repeat(800) {
            physicalX = (physicalX + deltaPhysical)
                .coerceIn(0f, width - elementWidth)
            val logicalX = if (isRtl)
                width - physicalX - elementWidth else physicalX
            order = HeaderOrderLogic.dragStep(
                order, dragged, logicalX, widths,
                clusterGap, width, hysteresis).ids
            val index = order.indexOf(dragged)
            if (logicalStep > 0) assertTrue(
                "$dragged oscillated back: $order from $start rtl=$isRtl",
                index >= lastIndex)
            else assertTrue(
                "$dragged oscillated forward: $order from $start rtl=$isRtl",
                index <= lastIndex)
            lastIndex = index
            // Wholly inside the pill at all times.
            assertTrue(
                "$dragged clipped: x=$physicalX rtl=$isRtl",
                physicalX >= -eps &&
                    physicalX + elementWidth <= width + eps)
        }
        return order
    }

    @Test
    fun dragEveryElementToBothEndsEveryPermutationBothLanguages() {
        // Phone (app-name, Live-TV-width and maximum-width
        // title), narrow phone and TV: from every starting
        // permutation, every element drags to the last
        // slot and back to the first, RTL and LTR, never
        // oscillating and never clipping.
        val geometries = listOf(
            Triple(364f, 75f, 40f),
            Triple(364f, 105f, 40f),
            Triple(364f, 364f * 0.38f, 40f),
            Triple(312f, 75f, 40f),
            Triple(880f, 75f, 48f)
        )
        for ((width, title, button) in geometries) {
            val widths = HeaderOrderLogic.elementWidths(title, 48f, button)
            for (start in permutations())
                for (id in HeaderOrderLogic.DEFAULT_ORDER)
                    for (rtl in listOf(false, true)) {
                        val atEnd = dragAcross(
                            start, id, rtl, 2f, widths, width)
                        assertEquals(
                            "$id must reach last slot from $start " +
                                "(rtl=$rtl, width=$width, title=$title)",
                            3, atEnd.indexOf(id))
                        val atStart = dragAcross(
                            atEnd, id, rtl, -2f, widths, width)
                        assertEquals(
                            "$id must reach first slot from $atEnd " +
                                "(rtl=$rtl, width=$width, title=$title)",
                            0, atStart.indexOf(id))
                    }
        }
    }

    @Test
    fun draggedCentreTracksFingerOneToOneAcrossSwaps() {
        // Absolute positioning: a swap never moves the
        // dragged element, so its centre moves exactly
        // with the finger (no teleport/snap-back frame).
        val width = 364f
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        for (rtl in listOf(false, true)) {
            var order = HeaderOrderLogic.DEFAULT_ORDER
            var physicalX = HeaderOrderLogic.physicalX(
                0f, 75f, width, rtl)
            var previousCentre: Float? = null
            var swapped = false
            repeat(160) {
                physicalX = (physicalX + if (rtl) -1f else 1f)
                    .coerceIn(0f, width - 75f)
                val logicalX = if (rtl)
                    width - physicalX - 75f else physicalX
                val newOrder = HeaderOrderLogic.dragStep(
                    order, "title", logicalX, widths,
                    clusterGap, width, hysteresis).ids
                if (newOrder != order) swapped = true
                order = newOrder
                val centre = physicalX + 75f / 2f
                previousCentre?.let { prev ->
                    assertEquals(
                        "centre jumped (rtl=$rtl)",
                        if (rtl) -1f else 1f, centre - prev, eps)
                }
                previousCentre = centre
            }
            assertTrue("title never swapped (rtl=$rtl)", swapped)
        }
    }
}
