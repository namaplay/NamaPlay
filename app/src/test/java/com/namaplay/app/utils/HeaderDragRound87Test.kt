package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 87 — header drag recording: elements covered each other,
 * a neighbour was sliced into a ghost, and the title/logo clipped
 * outside the pill. Drag math must use the title's measured text
 * width (not its 38% reserved span), clamp the whole element
 * inside the pill, and swap before a neighbour is covered —
 * without oscillating, in either direction or language.
 */
class HeaderDragRound87Test {

    private val width = 312f
    private val titleReserved = width * 0.38f
    private val titleContent = 62f
    private val logo = 48f
    private val button = 40f
    private val gap = 8f

    private fun effWidth(order: List<String>, id: String): Float {
        val layout = HeaderOrderLogic.layout(
            order, width, titleReserved, logo, button, 0f, 0f, gap)
        val reserved = layout.widths.getValue(id)
        return if (id == HeaderOrderLogic.TITLE)
            minOf(reserved, titleContent) else reserved
    }

    private fun effX(order: List<String>, id: String): Float {
        val layout = HeaderOrderLogic.layout(
            order, width, titleReserved, logo, button, 0f, 0f, gap)
        val reserved = layout.widths.getValue(id)
        val eff = effWidth(order, id)
        val align = when (order.indexOf(id)) {
            0 -> 0f
            3 -> reserved - eff
            else -> (reserved - eff) / 2f
        }
        return layout.positions.getValue(id) + align
    }

    private fun dragAcross(
        start: List<String>, dragged: String, isRtl: Boolean,
        logicalStep: Float
    ): List<String> {
        var order = start
        var offset = 0f
        var lastIndex = order.indexOf(dragged)
        repeat(400) {
            val step = HeaderOrderLogic.dragStep(
                order = order, draggedId = dragged,
                offsetLogicalPx = offset,
                deltaPhysicalPx = if (isRtl) -logicalStep else logicalStep,
                isRtl = isRtl, widthPx = width,
                titleReservedPx = titleReserved, logoPx = logo,
                buttonPx = button, extraWidthPx = 0f,
                extraPreferredXPx = 0f, gapPx = gap,
                titleContentPx = titleContent
            )
            order = step.order
            offset = step.offsetLogicalPx
            val visualX = effX(order, dragged) + offset
            assertTrue(
                "$dragged clipped start: x=$visualX order=$order",
                visualX >= -0.01f)
            assertTrue(
                "$dragged clipped end: x=$visualX order=$order",
                visualX + effWidth(order, dragged) <= width + 0.01f)
            val index = order.indexOf(dragged)
            if (logicalStep > 0) assertTrue(
                "$dragged oscillated back: $order", index >= lastIndex)
            else assertTrue(
                "$dragged oscillated forward: $order", index <= lastIndex)
            lastIndex = index
        }
        return order
    }

    @Test
    fun everyElementDragsToBothEndsInsidePillWithoutOscillation() {
        val starts = listOf(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.DEFAULT_ORDER.reversed()
        )
        for (start in starts) for (id in HeaderOrderLogic.DEFAULT_ORDER)
            for (rtl in listOf(false, true)) {
                val atEnd = dragAcross(start, id, rtl, 2f)
                assertEquals("$id must reach last slot", 3, atEnd.indexOf(id))
                val atStart = dragAcross(atEnd, id, rtl, -2f)
                assertEquals("$id must reach first slot", 0, atStart.indexOf(id))
            }
    }

    @Test
    fun wideTitleSwapsBeforeCoveringDisc() {
        // Title in slot 1, language disc in slot 2: dragging the
        // title toward the disc swaps while its leading edge is
        // still short of the disc's far edge (not fully covering).
        var order = listOf("logo", "title", "language", "theme")
        var offset = 0f
        var swappedAtLeadingEdge = Float.NaN
        repeat(200) {
            if (swappedAtLeadingEdge.isNaN()) {
                val step = HeaderOrderLogic.dragStep(
                    order, "title", offset, 1f, false, width,
                    titleReserved, logo, button, 0f, 0f, gap, titleContent)
                if (step.order != order) {
                    swappedAtLeadingEdge =
                        effX(order, "title") + offset + 1f + titleContent
                    val discFarEdge = effX(order, "language") + button
                    assertTrue(
                        "swapped only after covering disc: " +
                            "$swappedAtLeadingEdge >= $discFarEdge",
                        swappedAtLeadingEdge < discFarEdge)
                }
                order = step.order; offset = step.offsetLogicalPx
            }
        }
        assertTrue("title never swapped", !swappedAtLeadingEdge.isNaN())
    }
}
