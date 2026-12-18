package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 73 (Worker A), item 1 — header long-press drag moved
 * reversed in Persian (RTL).
 *
 * Root cause: the drag/glide values in MainSectionHeader are
 * already PHYSICAL x (HeaderOrderLogic mirrors logical → physical
 * itself), but they were applied with Modifier.offset, which flips
 * its x again in RTL — a double mirror. The logical swap math was
 * correct (HeaderOrderRound72Test), so the element swapped to the
 * right slot while visually travelling opposite the finger. The
 * fix applies the physical delta with Modifier.absoluteOffset.
 *
 * These tests pin the pure drag-target computation the composable
 * renders: for a finger travel of D physical px, the rendered
 * physical x moves by exactly D in BOTH layout directions (the
 * element follows the finger), mirror-image drags in fa/en produce
 * the identical persisted LOGICAL order, and a neighbour's glide
 * target moves away from the dragged element's path.
 *
 * Geometry matches HeaderOrderRound72Test: 312dp pill interior,
 * title reserved 38% = 118.56, logo 48, discs 40, cluster gap 8.
 * Default logical order title, logo, language, theme; logo laid
 * out at logical x 132 (centred, so physical x 132 in both
 * directions), language logical 224, theme logical 272.
 */
class HeaderDragRtlRound73Test {

    private val width = 312f
    private val titleReserved = width * 0.38f
    private val logo = 48f
    private val button = 40f
    private val gap = 8f
    private val eps = 0.01f

    private fun layout(order: List<String>) = HeaderOrderLogic.layout(
        order = order,
        widthPx = width,
        titleReservedPx = titleReserved,
        logoPx = logo,
        buttonPx = button,
        extraWidthPx = 0f,
        extraPreferredXPx = 0f,
        gapPx = gap
    )

    private fun drag(
        order: List<String>,
        dragged: String,
        offsetLogical: Float,
        deltaPhysical: Float,
        isRtl: Boolean
    ) = HeaderOrderLogic.dragStep(
        order = order,
        draggedId = dragged,
        offsetLogicalPx = offsetLogical,
        deltaPhysicalPx = deltaPhysical,
        isRtl = isRtl,
        widthPx = width,
        titleReservedPx = titleReserved,
        logoPx = logo,
        buttonPx = button,
        extraWidthPx = 0f,
        extraPreferredXPx = 0f,
        gapPx = gap
    )

    /** Rendered physical x of [id] in [order] under a logical drag offset. */
    private fun renderedX(
        order: List<String>,
        id: String,
        offsetLogical: Float,
        isRtl: Boolean
    ): Float {
        val result = layout(order)
        return HeaderOrderLogic.renderedPhysicalX(
            logicalX = result.positions.getValue(id),
            elementWidthPx = result.widths.getValue(id),
            totalWidthPx = width,
            offsetLogicalPx = offsetLogical,
            isRtl = isRtl
        )
    }

    @Test
    fun visualOffsetMirrorsOnlyInRtl() {
        assertEquals(30f, HeaderOrderLogic.visualOffsetPhysicalPx(30f, false), eps)
        assertEquals(-30f, HeaderOrderLogic.visualOffsetPhysicalPx(30f, true), eps)
        assertEquals(30f, HeaderOrderLogic.visualOffsetPhysicalPx(-30f, true), eps)
        assertEquals(0f, HeaderOrderLogic.visualOffsetPhysicalPx(0f, true), eps)
    }

    @Test
    fun rtlDragLeftFollowsFingerAndSwapsLikeLtrDragRight() {
        val order = HeaderOrderLogic.DEFAULT_ORDER
        val startX = renderedX(order, "logo", 0f, isRtl = true)
        assertEquals(132f, startX, eps)

        // Persian: language sits physically LEFT of the logo, so a
        // leftward finger drag moves the logo later, past language.
        val rtl = drag(order, "logo", 0f, deltaPhysical = -80f, isRtl = true)
        assertEquals(listOf("title", "language", "logo", "theme"), rtl.order)
        // Rendered x travelled exactly with the finger: 132 - 80.
        assertEquals(
            startX - 80f,
            renderedX(rtl.order, "logo", rtl.offsetLogicalPx, isRtl = true),
            eps
        )

        // English mirror image: rightward drag, identical logical
        // (persisted) order, rendered x 132 + 80.
        val ltr = drag(order, "logo", 0f, deltaPhysical = 80f, isRtl = false)
        assertEquals(rtl.order, ltr.order)
        assertEquals(
            132f + 80f,
            renderedX(ltr.order, "logo", ltr.offsetLogicalPx, isRtl = false),
            eps
        )
    }

    @Test
    fun rtlDragRightFollowsFingerAndSwapsLikeLtrDragLeft() {
        val order = HeaderOrderLogic.DEFAULT_ORDER

        // Persian: title sits physically RIGHT of the logo, so a
        // rightward drag moves the logo earlier, past the title.
        val rtl = drag(order, "logo", 0f, deltaPhysical = 110f, isRtl = true)
        assertEquals(listOf("logo", "title", "language", "theme"), rtl.order)
        assertEquals(
            132f + 110f,
            renderedX(rtl.order, "logo", rtl.offsetLogicalPx, isRtl = true),
            eps
        )

        val ltr = drag(order, "logo", 0f, deltaPhysical = -110f, isRtl = false)
        assertEquals(rtl.order, ltr.order)
        assertEquals(
            132f - 110f,
            renderedX(ltr.order, "logo", ltr.offsetLogicalPx, isRtl = false),
            eps
        )
    }

    @Test
    fun smallDragWithoutSwapFollowsFingerOneToOne() {
        val order = HeaderOrderLogic.DEFAULT_ORDER

        // Theme disc: RTL physical x 0 (left edge); finger right
        // 20 (toward language, not far enough to swap) → x 20.
        // (Round 87 swaps once the edge passes the neighbour's
        // centre, at 28 of travel for the 48-pitch cluster.)
        val rtlTheme = drag(order, "theme", 0f, 20f, isRtl = true)
        assertEquals(order, rtlTheme.order)
        assertEquals(
            20f,
            renderedX(rtlTheme.order, "theme", rtlTheme.offsetLogicalPx, true),
            eps
        )
        // LTR mirror: theme at x 272, finger left 20 → x 252.
        val ltrTheme = drag(order, "theme", 0f, -20f, isRtl = false)
        assertEquals(order, ltrTheme.order)
        assertEquals(
            272f - 20f,
            renderedX(ltrTheme.order, "theme", ltrTheme.offsetLogicalPx, false),
            eps
        )

        // Title: RTL physical x 312 - 118.56; finger left 30 → -30.
        val rtlTitle = drag(order, "title", 0f, -30f, isRtl = true)
        assertEquals(order, rtlTitle.order)
        assertEquals(
            width - titleReserved - 30f,
            renderedX(rtlTitle.order, "title", rtlTitle.offsetLogicalPx, true),
            eps
        )
        // LTR: title at x 0, finger right 30 → x 30.
        val ltrTitle = drag(order, "title", 0f, 30f, isRtl = false)
        assertEquals(order, ltrTitle.order)
        assertEquals(
            30f,
            renderedX(ltrTitle.order, "title", ltrTitle.offsetLogicalPx, false),
            eps
        )
    }

    @Test
    fun incrementalDragTracksFingerEveryStepInBothDirections() {
        // Real drags arrive as many small deltas; the rendered x
        // must track the cumulative finger travel at every step,
        // including across the mid-drag swap.
        for (isRtl in listOf(true, false)) {
            var order = HeaderOrderLogic.DEFAULT_ORDER
            var offset = 0f
            var expectedX = renderedX(order, "logo", 0f, isRtl)
            val stepDelta = if (isRtl) -10f else 10f
            repeat(8) {
                val step = drag(order, "logo", offset, stepDelta, isRtl)
                order = step.order
                offset = step.offsetLogicalPx
                expectedX += stepDelta
                assertEquals(
                    "isRtl=$isRtl step to $expectedX",
                    expectedX,
                    renderedX(order, "logo", offset, isRtl),
                    eps
                )
            }
            assertEquals(
                listOf("title", "language", "logo", "theme"), order)
        }
    }

    @Test
    fun neighbourGlideTargetMovesAwayFromDragPath() {
        val before = HeaderOrderLogic.DEFAULT_ORDER
        val after = listOf("title", "language", "logo", "theme")

        // RTL: logo dragged physically left past language; language
        // glides physically RIGHT (x 48 → 136), out of its path.
        val rtlBefore = renderedX(before, "language", 0f, isRtl = true)
        val rtlAfter = renderedX(after, "language", 0f, isRtl = true)
        assertEquals(48f, rtlBefore, eps)
        assertEquals(136f, rtlAfter, eps)

        // LTR mirror: language glides physically left (224 → 136).
        val ltrBefore = renderedX(before, "language", 0f, isRtl = false)
        val ltrAfter = renderedX(after, "language", 0f, isRtl = false)
        assertEquals(224f, ltrBefore, eps)
        assertEquals(136f, ltrAfter, eps)
    }
}
