package com.namaplay.app.components

import com.namaplay.app.screens.FavoriteReorderMath
import com.namaplay.app.utils.HeaderOrderLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Round 80, item 7 — drag edge bug, all reorderables.
 *
 * Jason: dragging the button at the right edge in Persian / left
 * edge in English swaps badly and snaps back; swapping Iran and
 * Azerbaijan in the Search countries row fails and the scroll
 * suddenly jumps before Azerbaijan; many other reorderables the
 * same.
 *
 * Root cause (see DragReorderAnchor): the swap math was already
 * correct, but the lazy container follows the KEY of its first
 * visible item when that item changes index
 * (`updateScrollPositionIfTheFirstItemWasMoved`). The edge item
 * IS the first visible item, so swapping it scrolled the whole
 * row by one pitch, pushed the neighbour off the edge, snapped
 * the dragged item back toward the edge, and left the row
 * scrolled so edge auto-scroll could fight the swap back. A
 * second contributor: edge auto-scroll keyed on finger position
 * only, so an edge pickup dragged inward auto-scrolled against
 * the finger whenever the row was not exactly at its start.
 *
 * These tests pin: the auto-scroll direction gate, a frame-by-
 * frame model of the Iran/Azerbaijan drag (fa + en, with and
 * without the scroll pin), edge swaps in both directions for
 * every drag-math variant (chipStep, playlistChipStep, gridStep,
 * header chipStep), centre continuity (no snap-back) and no
 * oscillation while holding after an edge swap.
 */
class DragEdgeRound80Test {

    // ---- Auto-scroll direction gate ----

    @Test
    fun gateSuppressesAutoScrollAgainstFingerTravel() {
        // Finger picked the edge item up and travelled inward
        // (physical -50 in Persian): a velocity back toward the
        // right/start edge (+, physical) must not fight it.
        assertEquals(
            0f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(900f, -50f)
        )
        // Mirror image in English.
        assertEquals(
            0f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(-900f, 50f)
        )
        // No travel yet (pickup inside the zone): no auto-scroll.
        assertEquals(
            0f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(900f, 0f)
        )
        assertEquals(
            0f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(-900f, Float.NaN)
        )
    }

    @Test
    fun gatePassesAutoScrollWithFingerTravel() {
        // Dragged toward the edge and holding there: displacement
        // stays pointed at the edge, velocity passes unchanged.
        assertEquals(
            900f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(900f, 50f)
        )
        assertEquals(
            -900f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(-900f, -50f)
        )
        assertEquals(
            0f,
            DragEdgeAutoScroll.gatedVelocityPxPerSec(0f, 50f)
        )
    }

    // ---- Iran / Azerbaijan, modelled as the UI drives it ----

    /**
     * Miniature of a reorderable LazyRow: chipStep swaps, edge
     * auto-scroll frames, and the container's first-visible-item
     * anchoring. With [pin] the scroll position is pinned on
     * every order change (the round-80 fix); without it the
     * container follows the anchor key to its new index (the
     * pre-fix behaviour). Uniform 70-wide items, 12 spacing —
     * the Search countries geometry. Scroll is logical px from
     * the row start.
     */
    private class CountryRowModel(
        private val isRtl: Boolean,
        private val pin: Boolean,
        private val gate: Boolean,
        startScroll: Float = 0f
    ) {
        var order = listOf("35", "1", "2", "3", "4", "5", "6", "7")
        var offset = 0f // physical drag offset
        var scroll = startScroll
        private val widths = List(order.size) { 70f }
        private val pitch = 82f
        private val maxScroll = pitch * order.size - 360f

        private fun firstVisibleIndex(): Int =
            (scroll / pitch).toInt().coerceIn(0, order.lastIndex)

        fun applyDelta(deltaPhysical: Float) {
            val anchorIndex = firstVisibleIndex()
            val anchorKey = order[anchorIndex]
            val step = FilterPillOrder.chipStep(
                order, "35", offset + deltaPhysical, widths, 12f, isRtl
            )
            offset = step.offsetX
            if (step.ids != order) {
                order = step.ids
                if (!pin) {
                    // The container follows the anchor item.
                    scroll += (order.indexOf(anchorKey) - anchorIndex) * pitch
                }
                // Pinned: scroll is re-requested unchanged and the
                // anchor key forgotten — nothing moves.
            }
        }

        fun autoScrollFrame(fingerX: Float, fingerStartX: Float) {
            val raw = DragEdgeAutoScroll.velocityPxPerSec(
                fingerXPx = fingerX,
                rowLeftPx = 0f,
                rowRightPx = 360f,
                edgeZonePx = 72f,
                maxSpeedPxPerSec = 950f
            )
            val velocity = if (gate) {
                DragEdgeAutoScroll.gatedVelocityPxPerSec(
                    raw, fingerX - fingerStartX
                )
            } else {
                raw
            }
            if (velocity == 0f) return
            val requested = DragEdgeAutoScroll.scrollDeltaPx(
                velocity, isRtl, 0.016f
            )
            val newScroll = (scroll + requested).coerceIn(0f, maxScroll)
            val consumed = newScroll - scroll
            scroll = newScroll
            val offsetDelta =
                DragEdgeAutoScroll.offsetDeltaPx(velocity, consumed)
            if (offsetDelta != 0f) applyDelta(offsetDelta)
        }

        /** Physical x of the dragged item's centre on screen. */
        fun draggedCenterPhysicalX(): Float {
            val logicalCenter = order.indexOf("35") * pitch + 35f +
                (if (isRtl) -offset else offset) - scroll
            return if (isRtl) 360f - logicalCenter else logicalCenter
        }
    }

    @Test
    fun iranSwapsWithAzerbaijanInPersianWithoutJump() {
        // Persian: Iran first at the RIGHT edge, centre x=325.
        // Drag left (inward) 120px in small steps, one auto-scroll
        // frame per step, exactly as the UI interleaves them.
        val row = CountryRowModel(isRtl = true, pin = true, gate = true)
        var fingerX = 325f
        val fingerStartX = fingerX
        repeat(60) {
            fingerX -= 2f
            row.applyDelta(-2f)
            row.autoScrollFrame(fingerX, fingerStartX)
            // The row never scrolls and the centre stays under the
            // finger (grabbed at the centre) at every step.
            assertEquals(0f, row.scroll, 0.001f)
            assertEquals(fingerX, row.draggedCenterPhysicalX(), 0.001f)
        }
        assertEquals(listOf("1", "35", "2", "3", "4", "5", "6", "7"), row.order)
        // Holding still after the swap: no swap-back, no drift.
        repeat(30) { row.autoScrollFrame(fingerX, fingerStartX) }
        assertEquals(listOf("1", "35", "2", "3", "4", "5", "6", "7"), row.order)
        assertEquals(0f, row.scroll, 0.001f)
    }

    @Test
    fun iranSwapsWithAzerbaijanInEnglishWithoutJump() {
        // English: Iran first at the LEFT edge, centre x=35.
        val row = CountryRowModel(isRtl = false, pin = true, gate = true)
        var fingerX = 35f
        val fingerStartX = fingerX
        repeat(60) {
            fingerX += 2f
            row.applyDelta(2f)
            row.autoScrollFrame(fingerX, fingerStartX)
            assertEquals(0f, row.scroll, 0.001f)
            assertEquals(fingerX, row.draggedCenterPhysicalX(), 0.001f)
        }
        assertEquals(listOf("1", "35", "2", "3", "4", "5", "6", "7"), row.order)
        repeat(30) { row.autoScrollFrame(fingerX, fingerStartX) }
        assertEquals(listOf("1", "35", "2", "3", "4", "5", "6", "7"), row.order)
    }

    @Test
    fun withoutPinTheAnchorJumpSnapsTheEdgeItemBack() {
        // The pre-fix behaviour, modelled: same Persian drag, no
        // pin. At the swap the row scrolls one pitch (82) and the
        // dragged centre jumps back toward the edge, away from
        // the finger — Jason's snap-back / scroll jump.
        val row = CountryRowModel(isRtl = true, pin = false, gate = false)
        var fingerX = 325f
        var maxCenterError = 0f
        repeat(60) {
            fingerX -= 2f
            row.applyDelta(-2f)
            row.autoScrollFrame(fingerX, 325f)
            maxCenterError = maxOf(
                maxCenterError,
                abs(row.draggedCenterPhysicalX() - fingerX)
            )
        }
        assertTrue("scroll jumped", row.scroll > 0f)
        assertTrue("centre snapped off the finger", maxCenterError > 40f)
    }

    @Test
    fun edgePickupDraggedInwardDoesNotAutoScrollAgainstSwap() {
        // Row scrolled 164 (two pitches), Iran modelled as the
        // first visible item at the right edge in Persian. The
        // pickup finger is inside the edge zone; dragging inward
        // must not auto-scroll back toward the start (the gate),
        // and the swap with the neighbour still lands.
        val row = CountryRowModel(
            isRtl = true, pin = true, gate = true, startScroll = 164f
        )
        // Reorder the model so "35" is first visible at scroll 164:
        // index 2. (applyDelta drags "35" wherever it sits.)
        row.order = listOf("2", "3", "35", "1", "4", "5", "6", "7")
        var fingerX = 340f
        repeat(40) {
            fingerX -= 2f
            row.applyDelta(-2f)
            row.autoScrollFrame(fingerX, 340f)
            assertEquals(164f, row.scroll, 0.001f)
        }
        assertEquals(listOf("2", "3", "1", "35", "4", "5", "6", "7"), row.order)
    }

    // ---- Edge swaps, every drag-math variant, both directions ----

    // Four 150-wide pills, 8 spacing (filter pills / bottom bar /
    // Explore tabs / Live TV geometry class).
    private val pillIds = listOf("a", "b", "c", "d")
    private val pillWidths = listOf(150f, 150f, 150f, 150f)

    private fun chip(dragged: String, offset: Float, rtl: Boolean) =
        FilterPillOrder.chipStep(pillIds, dragged, offset, pillWidths, 8f, rtl)

    @Test
    fun firstItemSwapsWithNeighbourBothLanguages() {
        // Travel needed: 75 + 8 + 15 = 98. 110 swaps, 90 does not.
        assertEquals(listOf("b", "a", "c", "d"), chip("a", -110f, true).ids)
        assertEquals(pillIds, chip("a", -90f, true).ids)
        assertEquals(listOf("b", "a", "c", "d"), chip("a", 110f, false).ids)
        assertEquals(pillIds, chip("a", 90f, false).ids)
        // Centre continuity: residual offset keeps the centre
        // exactly where the finger put it (no snap-back), and
        // holding still does not swap back.
        val swapped = chip("a", -110f, true)
        assertEquals(48f, swapped.offsetX, 0.001f) // -110 + 158 pitch
        val held = FilterPillOrder.chipStep(
            swapped.ids, "a", swapped.offsetX, pillWidths, 8f, true
        )
        assertEquals(swapped.ids, held.ids)
        assertEquals(swapped.offsetX, held.offsetX, 0.001f)
    }

    @Test
    fun secondItemSwapsIntoFirstSlotBothLanguages() {
        // Dragging the neighbour toward the edge item displaces
        // the anchor too — same pin, same math.
        assertEquals(listOf("b", "a", "c", "d"), chip("b", 110f, true).ids)
        assertEquals(listOf("b", "a", "c", "d"), chip("b", -110f, false).ids)
    }

    @Test
    fun lastItemSwapsWithNeighbourBothLanguages() {
        assertEquals(listOf("a", "b", "d", "c"), chip("d", 110f, true).ids)
        assertEquals(listOf("a", "b", "d", "c"), chip("d", -110f, false).ids)
        // And the second-last into the last slot.
        assertEquals(listOf("a", "b", "d", "c"), chip("c", -110f, true).ids)
        assertEquals(listOf("a", "b", "d", "c"), chip("c", 110f, false).ids)
        // Pushing the last item further out clamps, never swaps
        // past the end or wraps.
        assertEquals(pillIds, chip("d", -400f, true).ids)
        assertEquals(pillIds, chip("d", 400f, false).ids)
        assertEquals(pillIds, chip("a", 400f, true).ids)
        assertEquals(pillIds, chip("a", -400f, false).ids)
    }

    @Test
    fun playlistChipNextToPinnedAndLastSwapBothLanguages() {
        val ids = listOf("default", "a", "b", "c")
        val widths = listOf(60f, 80f, 80f, 80f)
        fun step(dragged: String, offset: Float, rtl: Boolean) =
            FavoriteReorderMath.playlistChipStep(ids, dragged, offset, widths, 12f, rtl)
        // "a" sits next to pinned «همه» at the edge; dragging it
        // later swaps with "b", «همه» never moves.
        assertEquals(
            listOf("default", "b", "a", "c"), step("a", -80f, true).ids
        )
        assertEquals(
            listOf("default", "b", "a", "c"), step("a", 80f, false).ids
        )
        // Last chip toward its neighbour, both languages.
        assertEquals(
            listOf("default", "a", "c", "b"), step("c", 80f, true).ids
        )
        assertEquals(
            listOf("default", "a", "c", "b"), step("c", -80f, false).ids
        )
    }

    @Test
    fun favouritesGridFirstAndLastCardSwapBothLanguages() {
        // 2-column grid, 160x220 cards, 10 spacing.
        fun grid(from: Int, dx: Float, dy: Float, rtl: Boolean) =
            FavoriteReorderMath.gridStep(
                fromIndex = from, itemCount = 6, columns = 2,
                dragOffsetX = dx, dragOffsetY = dy,
                itemWidth = 160f, itemHeight = 220f,
                horizontalSpacing = 10f, verticalSpacing = 10f,
                isRtl = rtl
            )
        // First card (top-right in Persian, top-left in English)
        // swaps with its row neighbour.
        assertEquals(1, grid(0, -100f, 0f, true)?.targetIndex)
        assertEquals(1, grid(0, 100f, 0f, false)?.targetIndex)
        // Last card swaps back toward its neighbour.
        assertEquals(4, grid(5, 100f, 0f, true)?.targetIndex)
        assertEquals(4, grid(5, -100f, 0f, false)?.targetIndex)
        // First card pushed out of the grid: no swap.
        assertEquals(null, grid(0, 100f, 0f, true))
        assertEquals(null, grid(0, -100f, 0f, false))
        // List view (1 column): first row down, last row up.
        fun list(from: Int, dy: Float) = FavoriteReorderMath.gridStep(
            fromIndex = from, itemCount = 6, columns = 1,
            dragOffsetX = 0f, dragOffsetY = dy,
            itemWidth = 320f, itemHeight = 96f,
            horizontalSpacing = 0f, verticalSpacing = 12f,
            isRtl = true
        )
        assertEquals(1, list(0, 60f)?.targetIndex)
        assertEquals(4, list(5, -60f)?.targetIndex)
    }

    @Test
    fun headerEdgeElementsSwapBothLanguages() {
        // Round 90: header elements sit in fixed original
        // slots (no lazy container, so no scroll anchor to
        // pin); edge swaps are HeaderOrderLogic.dragStep
        // over the slot anchors. Pin the edge swaps anyway:
        // title at the start edge past the logo, theme at
        // the end edge past language, fa + en, with the
        // dragged element exactly under the finger (no
        // snap-back).
        val width = 312f
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        fun drag(dragged: String, deltaPhysical: Float, rtl: Boolean):
            Pair<List<String>, Float> {
            val elementWidth = widths.getValue(dragged)
            val startPhysical = HeaderOrderLogic.physicalX(
                HeaderOrderLogic.slotStarts(
                    HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, width
                ).getValue(dragged),
                elementWidth, width, rtl)
            val physicalX = (startPhysical + deltaPhysical)
                .coerceIn(0f, width - elementWidth)
            val logicalX = if (rtl)
                width - physicalX - elementWidth else physicalX
            val step = HeaderOrderLogic.dragStep(
                HeaderOrderLogic.DEFAULT_ORDER, dragged, logicalX,
                widths, 8f, width, 16f)
            return step.ids to physicalX
        }
        // Title inward: physically left in Persian, right in English.
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            drag("title", -90f, true).first
        )
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            drag("title", 90f, false).first
        )
        // Theme inward: physically right in Persian (theme sits
        // at the left edge), left in English.
        assertEquals(
            listOf("title", "logo", "theme", "language"),
            drag("theme", 70f, true).first
        )
        assertEquals(
            listOf("title", "logo", "theme", "language"),
            drag("theme", -70f, false).first
        )
        // Finger continuity for the title swap (English):
        // rendered x is exactly start x + finger travel.
        assertEquals(90f, drag("title", 90f, false).second, 0.01f)
    }
}
