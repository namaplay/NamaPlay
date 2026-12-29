package com.namaplay.app.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import com.namaplay.app.utils.ViewMode
import kotlin.math.roundToInt

/**
 * Round 138, item 2 — switching grid/list or 2/3 columns must keep
 * the scroll position instead of jumping back to the top.
 *
 * ROOT CAUSE: every poster screen composed its grid and its list as
 * alternative branches, and each branch created its OWN
 * [LazyGridState] / [LazyListState] inside itself (MovieGrid /
 * MovieList and their Series / Country / Search / Genre twins).
 * Tapping the toggle disposed the visible branch, so the other
 * branch started from a brand-new state at item 0 — the carousel,
 * filters and first posters again, however far down the user was.
 * Favourites hoisted both states (round 77), so each view kept its
 * own position, but the FIRST switch still landed at the top of
 * the other view because the two positions were never synced.
 * The 2/3 column switch kept the grid state, but the raw pixel
 * offset was carried into rows of a different height, so the
 * first visible row landed at a different fraction of itself.
 *
 * FIX: one [PosterLayoutScroll] per screen, created ABOVE the
 * grid/list branch, owns both lazy states so neither is disposed
 * by a toggle. The toggle callbacks go through
 * [PosterLayoutScroll.switchViewMode] /
 * [PosterLayoutScroll.switchGridColumns], which capture the first
 * visible item BEFORE the mode changes and synchronously
 * `requestScrollToItem` it on the target state in the same event
 * handler (the DragReorderAnchor pattern), so the new layout's
 * first measure already sits at the anchor — there is no frame at
 * the top to flash. [PosterLayoutScroll.RestoreEffect] then
 * applies the within-item offset once the target item is measured.
 *
 * The anchor is a lazy-item index, which means the same thing in
 * both layouts on every wired screen: the header items before the
 * posters are identical in grid and list (Explore/Country 1,
 * Search 2, Genre/Favourites 0 — [headerItems]), so poster N is
 * lazy index headerItems + N either way. A header anchor restores
 * its exact pixel offset (the header is the same composable at
 * the same width in both layouts — this is the common Explore
 * case, where the toggle itself sits in the header). A poster
 * anchor restores the same FRACTION of the item scrolled past,
 * because a grid row, a 2-column row, a 3-column row and a list
 * row all have different heights: carrying raw pixels across
 * would skip most of a list row or barely dent a 2-column row.
 * Phase one requests the anchor index at offset 0 (never past
 * it, so the anchor item is always on screen); phase two, in
 * [PosterLayoutScroll.RestoreEffect], scrolls to the fractional
 * offset as soon as the target item's measured height is known.
 *
 * A mode/column change that did not come through the wrappers
 * (rememberViewMode / rememberGridColumns re-reading the shared
 * Explore choice on resume after it was changed on another
 * screen) is caught by the same effect: it captures from the
 * previous layout's state — which retains its index/offset even
 * while detached — and restores into the new one the same way.
 */
data class PosterScrollAnchor(
    /** Lazy-item index of the first visible item (header items included). */
    val index: Int,
    /** Pixels of that item already scrolled past the top. */
    val offsetPx: Int,
    /** Measured height of that item when captured; 0 when unknown. */
    val itemHeightPx: Int,
    /** Lazy items before the first poster, identical in grid and list. */
    val headerItems: Int
) {
    /** True when the anchor is a header item, not a poster. */
    val isHeader: Boolean get() = index < headerItems

    /** Poster number of the anchor (0-based); negative for a header. */
    val posterIndex: Int get() = index - headerItems

    /**
     * Fraction of the anchor item scrolled past, in [0, 1).
     * Headers report 0: they restore by exact pixels instead.
     * Unknown height (detached state) also reports 0, so the
     * restore lands on the item itself rather than guessing.
     */
    fun offsetFraction(): Float {
        if (isHeader || itemHeightPx <= 0) return 0f
        return (offsetPx.toFloat() / itemHeightPx).coerceIn(0f, MAX_FRACTION)
    }

    /**
     * Offset for the synchronous phase-one request, before the
     * target layout has measured anything: exact for a header,
     * 0 for a poster (the fractional part follows in phase two,
     * and 0 can never scroll the anchor item off screen).
     */
    fun initialRestoreOffsetPx(): Int =
        if (isHeader) offsetPx.coerceAtLeast(0) else 0

    /**
     * Final offset once the target item's height is measured:
     * exact pixels for a header, the same fraction of the target
     * item for a poster, always keeping the anchor item itself
     * at least partly visible.
     */
    fun restoreOffsetPx(targetItemHeightPx: Int): Int {
        if (isHeader) return offsetPx.coerceAtLeast(0)
        if (targetItemHeightPx <= 0) return 0
        return (offsetFraction() * targetItemHeightPx).roundToInt()
            .coerceIn(0, targetItemHeightPx - 1)
    }

    private companion object {
        /** Just under 1: the anchor item must stay the first visible. */
        const val MAX_FRACTION = 0.99f
    }
}

/**
 * Owns the grid + list scroll states of one poster screen and
 * carries the first visible item across grid/list and 2/3-column
 * switches. Create via [rememberPosterLayoutScroll] above the
 * grid/list branch, pass [gridState] / [listState] into the two
 * lazy layouts, route the toggle callbacks through
 * [switchViewMode] / [switchGridColumns], and call
 * [RestoreEffect] once per screen.
 */
class PosterLayoutScroll(
    val headerItems: Int,
    val gridState: LazyGridState = LazyGridState(),
    val listState: LazyListState = LazyListState()
) {
    /** A captured anchor waiting for its target layout to measure. */
    private class PendingRestore(
        val anchor: PosterScrollAnchor,
        val targetMode: ViewMode,
        /** Target column count for a 2/3 switch; null for a mode switch. */
        val targetColumns: Int?
    ) {
        fun matches(mode: ViewMode, columns: Int): Boolean =
            targetMode == mode && (targetColumns == null || targetColumns == columns)
    }

    private var pending: PendingRestore? = null

    /** Layout the effect last saw; null until its first run. */
    private var lastLayout: Pair<ViewMode, Int>? = null

    private fun capture(mode: ViewMode): PosterScrollAnchor = when (mode) {
        ViewMode.GRID -> PosterScrollAnchor(
            index = gridState.firstVisibleItemIndex,
            offsetPx = gridState.firstVisibleItemScrollOffset,
            itemHeightPx = gridState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == gridState.firstVisibleItemIndex }
                ?.size?.height ?: 0,
            headerItems = headerItems
        )
        ViewMode.LIST -> PosterScrollAnchor(
            index = listState.firstVisibleItemIndex,
            offsetPx = listState.firstVisibleItemScrollOffset,
            itemHeightPx = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == listState.firstVisibleItemIndex }
                ?.size ?: 0,
            headerItems = headerItems
        )
    }

    @OptIn(ExperimentalFoundationApi::class)
    private fun requestAnchor(anchor: PosterScrollAnchor, targetMode: ViewMode) {
        val offset = anchor.initialRestoreOffsetPx()
        when (targetMode) {
            ViewMode.GRID -> gridState.requestScrollToItem(anchor.index, offset)
            ViewMode.LIST -> listState.requestScrollToItem(anchor.index, offset)
        }
    }

    /**
     * Grid/list toggle: capture the first visible item from the
     * current layout, apply the persisted mode change, then
     * request the same item on the other layout — all in the tap
     * handler, before any measure of the new layout can run.
     * Tapping the mode already shown (Favourites overflow) is a
     * plain apply with no scroll request.
     */
    fun switchViewMode(
        current: ViewMode,
        target: ViewMode,
        apply: (ViewMode) -> Unit
    ) {
        if (target == current) {
            apply(target)
            return
        }
        val anchor = capture(current)
        apply(target)
        requestAnchor(anchor, target)
        pending = PendingRestore(anchor, target, targetColumns = null)
    }

    /**
     * 2/3-column toggle (grid only; the control hides in list
     * view): same capture/request on the grid state itself, so
     * the first visible row keeps its item and its scrolled
     * fraction at the new row height. Picking the count already
     * in effect (Favourites overflow) never moves the scroll.
     */
    fun switchGridColumns(
        currentMode: ViewMode,
        currentColumns: Int,
        targetColumns: Int,
        apply: (Int) -> Unit
    ) {
        if (currentMode != ViewMode.GRID || targetColumns == currentColumns) {
            apply(targetColumns)
            return
        }
        val anchor = capture(ViewMode.GRID)
        apply(targetColumns)
        requestAnchor(anchor, ViewMode.GRID)
        pending = PendingRestore(anchor, ViewMode.GRID, targetColumns)
    }

    /**
     * Back to the top, forgetting any pending restore. Screens
     * whose loading/error branch used to dispose the lazy states
     * (Explore, Country, Genre) call this when that branch shows,
     * keeping the old fresh-results-at-the-top behaviour.
     */
    @OptIn(ExperimentalFoundationApi::class)
    fun reset() {
        pending = null
        gridState.requestScrollToItem(0, 0)
        listState.requestScrollToItem(0, 0)
    }

    /**
     * Phase two of a switch, plus the catch for changes that
     * bypassed the wrappers (the shared Explore choice re-read
     * on resume). Runs after the new layout composes; waits a
     * few frames for the anchor item to be measured, then
     * scrolls to its fractional offset. Gives up quietly when
     * the anchor never appears (results shrank, loading branch,
     * or the user already scrolled away) — phase one has still
     * landed on the anchor index, never the top.
     */
    @Composable
    fun RestoreEffect(viewMode: ViewMode, gridColumns: Int) {
        LaunchedEffect(viewMode, gridColumns) {
            val restore = pending
            pending = null
            val previous = lastLayout
            lastLayout = viewMode to gridColumns
            when {
                restore != null && restore.matches(viewMode, gridColumns) ->
                    applyFraction(restore.anchor, viewMode)
                previous != null && previous != (viewMode to gridColumns) &&
                    (previous.first != viewMode || viewMode == ViewMode.GRID) -> {
                    // External change (resume re-read): the previous
                    // layout's state still holds its position.
                    val anchor = capture(previous.first)
                    requestAnchor(anchor, viewMode)
                    applyFraction(anchor, viewMode)
                }
            }
        }
    }

    private suspend fun applyFraction(anchor: PosterScrollAnchor, mode: ViewMode) {
        // Header anchors restored exactly in phase one, and a
        // zero fraction needs no second scroll.
        if (anchor.isHeader || anchor.offsetFraction() == 0f) return
        repeat(MAX_WAIT_FRAMES) {
            withFrameNanos { }
            val targetHeight = when (mode) {
                ViewMode.GRID -> gridState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == anchor.index }?.size?.height
                ViewMode.LIST -> listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == anchor.index }?.size
            }
            if (targetHeight != null && targetHeight > 0) {
                val offset = anchor.restoreOffsetPx(targetHeight)
                if (offset > 0) {
                    when (mode) {
                        ViewMode.GRID -> gridState.scrollToItem(anchor.index, offset)
                        ViewMode.LIST -> listState.scrollToItem(anchor.index, offset)
                    }
                }
                return
            }
        }
    }

    private companion object {
        /** ~10 frames is plenty for the new layout's first measure. */
        const val MAX_WAIT_FRAMES = 10
    }
}

/**
 * Remembers one [PosterLayoutScroll] for a poster screen.
 * [headerItems] is the number of lazy items before the first
 * poster, identical in the grid and the list. Existing hoisted
 * states (Favourites, round 77) can be passed in so their other
 * readers (scroll-to-top disc, header collapse) keep working.
 */
@Composable
fun rememberPosterLayoutScroll(
    headerItems: Int,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState()
): PosterLayoutScroll = remember(headerItems, gridState, listState) {
    PosterLayoutScroll(headerItems, gridState, listState)
}
