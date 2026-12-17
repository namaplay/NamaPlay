package com.namaplay.app.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState

/**
 * Round 80, item 7 — the drag edge bug (Jason: dragging the button
 * at the right edge in Persian / left edge in English swaps badly
 * and snaps back; swapping Iran and Azerbaijan in the Search
 * countries row fails and the scroll suddenly jumps before
 * Azerbaijan; many other reorderables the same).
 *
 * ROOT CAUSE — not the swap math. [FilterPillOrder.chipStep] and
 * its siblings compute the swap and the residual offset correctly
 * in logical coordinates (unit-tested since rounds 47–50, Iran
 * past Azerbaijan included). The jump comes from the lazy
 * container itself: `LazyListState` / `LazyGridState` remember
 * the KEY of the first visible item, and when that item moves to
 * a different index they follow it
 * (`updateScrollPositionIfTheFirstItemWasMoved`), shifting the
 * whole content by one slot pitch so the anchor item stays where
 * it was on screen. That is the right behaviour when items are
 * inserted above the viewport, and exactly wrong mid-drag:
 *
 * - The item at the start edge (right in Persian, left in
 *   English) IS the first visible item, so swapping it with its
 *   neighbour moves the anchor: the row scrolls by one pitch,
 *   the neighbour is pushed off the edge ("scroll jumps before
 *   Azerbaijan"), and the dragged item's slot lands back at the
 *   edge while the finger has already travelled inward — the
 *   item snaps back under the finger.
 * - The row is now scrolled one pitch away from its start, so
 *   the finger — still inside the start edge zone — suddenly
 *   CAN edge-auto-scroll back toward the start
 *   ([DragEdgeAutoScroll]), feeding a reverse offset that pushes
 *   the dragged centre back over the reverse swap threshold:
 *   it swaps back, the anchor jumps again, and the pair
 *   oscillates instead of swapping.
 * - The same happens in every lazy reorderable whenever a swap
 *   moves the first visible item, dragged or displaced: filter
 *   pills, Search countries, Live TV browse/category rows,
 *   playlist chips (once scrolled), Explore tabs, bottom-bar
 *   tabs, and the Favourites grid/list. Middle-of-row swaps
 *   never move the anchor, which is why only edge swaps broke.
 *
 * FIX: after each drag-order change, pin the scroll position to
 * the index/offset it already had. `requestScrollToItem` with
 * the current first-visible index/offset both re-requests that
 * exact position for the next measure AND forgets the remembered
 * anchor key, so the measure places the new order under the
 * unchanged scroll position: the neighbour glides into the edge
 * slot, the dragged item stays under the finger, and the row
 * does not move. Call it synchronously in the same event handler
 * that changed the order, after the order state update, so no
 * measure can run in between and re-record the anchor.
 *
 * The header elements are the one reorderable NOT affected:
 * MainSectionHeader lays its four elements out with a custom
 * slot-anchor layout, not a lazy container, so nothing follows
 * a moved element there (its edge swaps are pinned by tests).
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListState.pinScrollPositionForReorder() {
    requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)
}

/** Grid twin of [pinScrollPositionForReorder] (Favourites grid). */
@OptIn(ExperimentalFoundationApi::class)
internal fun LazyGridState.pinScrollPositionForReorder() {
    requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)
}
