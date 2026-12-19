package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 73 — header drag in Persian moved reversed to the
 * finger. Round 90's fixed-slot drag keeps the physical
 * finger x as the rendered x in both languages (logical
 * conversion only for the swap decision), so a physical
 * travel moves the dragged element by exactly that
 * travel in RTL and LTR and swaps mirror each other.
 *
 * Geometry in dp-as-px, 364dp pill interior: title 75,
 * logo 48, discs 40, cluster gap 8.
 */
class HeaderDragRtlRound73Test {

    private val width = 364f
    private val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
    private val clusterGap = 8f
    private val hysteresis = 16f
    private val eps = 0.01f

    /** Drag [dragged] by physical steps; returns order to physical x. */
    private fun drag(
        dragged: String, steps: Int, deltaPhysical: Float, isRtl: Boolean
    ): Pair<List<String>, Float> {
        var order = HeaderOrderLogic.DEFAULT_ORDER
        val elementWidth = widths.getValue(dragged)
        var physicalX = HeaderOrderLogic.physicalX(
            HeaderOrderLogic.slotStarts(
                order, widths, clusterGap, width).getValue(dragged),
            elementWidth, width, isRtl)
        repeat(steps) {
            physicalX = (physicalX + deltaPhysical)
                .coerceIn(0f, width - elementWidth)
            val logicalX = if (isRtl)
                width - physicalX - elementWidth else physicalX
            order = HeaderOrderLogic.dragStep(
                order, dragged, logicalX, widths,
                clusterGap, width, hysteresis).ids
        }
        return order to physicalX
    }

    private fun startPhysicalX(id: String, isRtl: Boolean): Float =
        HeaderOrderLogic.physicalX(
            HeaderOrderLogic.slotStarts(
                HeaderOrderLogic.DEFAULT_ORDER, widths,
                clusterGap, width).getValue(id),
            widths.getValue(id), width, isRtl)

    @Test
    fun rtlDragLeftFollowsFingerAndSwapsLikeLtrDragRight() {
        for (rtl in listOf(false, true)) {
            val (order, physicalX) =
                drag("title", 100, if (rtl) -1f else 1f, rtl)
            assertEquals(
                listOf("logo", "title", "language", "theme"), order)
            assertEquals(
                if (rtl) -100f else 100f,
                physicalX - startPhysicalX("title", rtl), eps)
        }
    }

    @Test
    fun rtlDragRightFollowsFingerAndSwapsLikeLtrDragLeft() {
        for (rtl in listOf(false, true)) {
            val (order, physicalX) =
                drag("theme", 90, if (rtl) 1f else -1f, rtl)
            assertEquals(
                listOf("title", "logo", "theme", "language"), order)
            assertEquals(
                if (rtl) 90f else -90f,
                physicalX - startPhysicalX("theme", rtl), eps)
        }
    }

    @Test
    fun smallDragWithoutSwapFollowsFingerOneToOne() {
        for (rtl in listOf(false, true)) {
            val (order, physicalX) =
                drag("logo", 1, if (rtl) -20f else 20f, rtl)
            assertEquals(HeaderOrderLogic.DEFAULT_ORDER, order)
            assertEquals(
                if (rtl) -20f else 20f,
                physicalX - startPhysicalX("logo", rtl), eps)
        }
    }

    @Test
    fun neighbourSlotMovesAwayFromDragPath() {
        // After the title swaps past the logo, the logo's
        // slot is the start slot — behind the dragged
        // title, so its glide travels away from the drag
        // direction, never through the title.
        val (order, _) = drag("title", 1, 100f, false)
        val starts = HeaderOrderLogic.slotStarts(
            order, widths, clusterGap, width)
        assertEquals(0f, starts.getValue("logo"), eps)
        assertTrue(starts.getValue("title") > starts.getValue("logo"))
    }
}
