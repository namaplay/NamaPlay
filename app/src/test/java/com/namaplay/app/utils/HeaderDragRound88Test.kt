package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 88 — header drag made smooth (long-press pickup,
 * finger tracking, neighbours gliding, no
 * overlap/ghost/clip). Round 90 kept that feel on fixed
 * original slot anchors: the dragged element follows the
 * finger 1:1 by absolute positioning (clamped wholly
 * inside the pill), swaps by HeaderOrderLogic.dragStep,
 * neighbours glide to their slot anchors. This
 * simulates the composable's applyDragDelta verbatim
 * dragging every element to both ends in both languages,
 * from the default and reversed orders, with a short and
 * a maximum-width title. (All-24-permutations fixed
 * slots + drag: HeaderFixedSlotsRound90Test.)
 *
 * Geometry in dp-as-px, 364dp pill interior: title 75
 * (or 38% cap 138.32), logo 48, discs 40, cluster gap 8.
 */
class HeaderDragRound88Test {

    private val width = 364f
    private val clusterGap = 8f
    private val hysteresis = 16f
    private val eps = 0.01f

    private fun widths(titleContent: Float) =
        HeaderOrderLogic.elementWidths(titleContent, 48f, 40f)

    private fun dragAcross(
        start: List<String>, dragged: String, isRtl: Boolean,
        logicalStep: Float, titleContent: Float
    ): List<String> {
        val widths = widths(titleContent)
        var order = start
        val elementWidth = widths.getValue(dragged)
        var physicalX = HeaderOrderLogic.physicalX(
            HeaderOrderLogic.slotStarts(
                order, widths, clusterGap, width).getValue(dragged),
            elementWidth, width, isRtl)
        var lastIndex = order.indexOf(dragged)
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
                "$dragged oscillated back: $order", index >= lastIndex)
            else assertTrue(
                "$dragged oscillated forward: $order", index <= lastIndex)
            lastIndex = index
            assertTrue(
                "$dragged clipped: x=$physicalX order=$order rtl=$isRtl",
                physicalX >= -eps &&
                    physicalX + elementWidth <= width + eps)
        }
        return order
    }

    @Test
    fun everyElementDragsToBothEndsInsidePillWithoutOscillation() {
        val starts = listOf(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.DEFAULT_ORDER.reversed()
        )
        for (titleContent in listOf(75f, width * 0.38f))
            for (start in starts) for (id in HeaderOrderLogic.DEFAULT_ORDER)
                for (rtl in listOf(false, true)) {
                    val atEnd = dragAcross(start, id, rtl, 2f, titleContent)
                    assertEquals(
                        "$id must reach last slot (rtl=$rtl, title=$titleContent)",
                        3, atEnd.indexOf(id))
                    val atStart = dragAcross(atEnd, id, rtl, -2f, titleContent)
                    assertEquals(
                        "$id must reach first slot (rtl=$rtl, title=$titleContent)",
                        0, atStart.indexOf(id))
                }
    }

    @Test
    fun defaultSlotsAreOriginalArrangement() {
        val widths = widths(75f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, clusterGap, width)
        assertEquals(0f, starts.getValue("title"), eps)
        assertEquals((width - 48f) / 2f, starts.getValue("logo"), eps)
        assertEquals(width - 88f, starts.getValue("language"), eps)
        assertEquals(width - 40f, starts.getValue("theme"), eps)
    }

    @Test
    fun extraActionAtOriginalSpotAndSlotsIndependent() {
        // Help ends 8dp before the original cluster,
        // clearing the centred logo; slot geometry does
        // not depend on the extra at all.
        val helpX = HeaderOrderLogic.extraActionLogicalX(
            width, 40f, clusterGap, 40f)
        assertEquals(width - 88f - 8f - 40f, helpX, eps)
        assertTrue(helpX >= (width + 48f) / 2f)
        assertTrue(helpX + 40f <= width - 88f - clusterGap + eps)
    }
}
