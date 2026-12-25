package com.namaplay.app.screens

import kotlin.math.abs

/**
 * Round 93 — pure logic for the slimmed Favourites header:
 * segmented tabs + one chips row (search / sort beside it,
 * everything else in the overflow menu), delete only from
 * the bottom selection bar, chip options on long-press, and
 * the header collapsing while scrolling down (round 105:
 * tabs AND chips together, like Downloads' tabs + search).
 * Extracted so
 * every rule is unit-testable without Compose; the screen
 * only renders what these functions decide.
 */
object FavoritesHeaderLogic {

    // ---- All / Movies / Series filter --------------------------

    /**
     * Round 121: the type filter under the tabs, shown in
     * the Last Watched tab only; it filters the
     * playback-history records by their "movie" / "series"
     * type strings.
     */
    enum class TypeFilter { ALL, MOVIES, SERIES }

    fun typeMatches(filter: TypeFilter, type: String): Boolean =
        when (filter) {
            TypeFilter.ALL -> true
            TypeFilter.MOVIES -> type == "movie"
            TypeFilter.SERIES -> type == "series"
        }

    // ---- Header collapse on scroll -----------------------------

    /**
     * Scroll state for the collapsing header rows (tabs +
     * chips).
     * [lastPositionPx] is the previous monotonic scroll
     * position (first-visible index scaled + offset, built by
     * the caller); [accumulatedPx] is the signed distance
     * scrolled in the current direction since the last flip,
     * so small wobbles never toggle the tabs.
     */
    data class CollapseState(
        val collapsed: Boolean = false,
        val accumulatedPx: Float = 0f,
        val lastPositionPx: Float? = null
    )

    /** Distance (dp) of steady scrolling that flips the header. */
    const val COLLAPSE_THRESHOLD_DP = 48f

    /**
     * One scroll sample. At the very top the header always
     * restores. Scrolling down past [thresholdPx] collapses
     * it (round 105: the segmented tabs AND the chips row
     * with its search/sort/overflow discs — and the open
     * search field — together, exactly like Downloads'
     * tabs + search; only the header pill stays); scrolling
     * up past the same threshold restores it. Direction
     * changes reset the accumulation, so a short scroll
     * down then up never leaves the header stuck
     * half-decided.
     */
    fun onScroll(
        state: CollapseState,
        positionPx: Float,
        atTop: Boolean,
        thresholdPx: Float
    ): CollapseState {
        if (atTop) {
            return CollapseState(
                collapsed = false,
                accumulatedPx = 0f,
                lastPositionPx = positionPx
            )
        }
        val last = state.lastPositionPx
            ?: return state.copy(lastPositionPx = positionPx)
        val delta = positionPx - last
        if (delta == 0f) return state.copy(lastPositionPx = positionPx)
        // A direction change starts a fresh accumulation.
        val accumulated = if (
            (delta > 0f) == (state.accumulatedPx > 0f) ||
            state.accumulatedPx == 0f
        ) {
            state.accumulatedPx + delta
        } else {
            delta
        }
        val collapsed = when {
            accumulated >= thresholdPx -> true
            accumulated <= -thresholdPx -> false
            else -> state.collapsed
        }
        return CollapseState(
            collapsed = collapsed,
            // Once flipped, require a full threshold of travel
            // in the other direction to flip back.
            accumulatedPx = if (collapsed != state.collapsed) 0f
                else accumulated.coerceIn(-thresholdPx, thresholdPx),
            lastPositionPx = positionPx
        )
    }

    /**
     * Monotonic scroll position from a lazy container's
     * first-visible index + offset. The index scale only has
     * to exceed any single item's height, so the sign of a
     * delta always matches the scroll direction.
     */
    fun scrollPositionPx(firstVisibleIndex: Int, offsetPx: Int): Float =
        firstVisibleIndex * 100_000f + offsetPx

    /**
     * Round 105: whether the tabs + chips header is actually
     * collapsed right now. One decision for both rows, so
     * they can never split (tabs gone, chips left — the
     * round-93 behaviour Jason sent back).
     * Round 121: in Last Watched (آخرین تماشاها) the tabs
     * AND the All/Movies/Series filter row under them
     * collapse together on scroll down and restore on
     * scroll up / at the top, like the Favourites tabs +
     * chips; only the empty and search-empty states keep
     * the whole header (nothing to scroll, and the search
     * must stay clearable).
     */
    fun headerCollapsed(
        collapseStateCollapsed: Boolean,
        hasContent: Boolean,
        hasDisplayed: Boolean
    ): Boolean = collapseStateCollapsed && hasContent && hasDisplayed

    // ---- Overflow menu -----------------------------------------

    /** Every action that used to sit in the icon toolbar row
     * and now lives in the overflow (⋮) menu. Search and sort
     * stay visible beside the chips row; nothing is dropped. */
    enum class OverflowAction {
        GRID_VIEW, LIST_VIEW, COLUMNS_2, COLUMNS_3,
        SELECT, NEW_PLAYLIST, DELETE_ALL
    }

    data class OverflowItem(
        val action: OverflowAction,
        val checked: Boolean,
        val enabled: Boolean
    )

    /**
     * The overflow menu, in display order. View mode and
     * column count carry a check on the current choice;
     * columns only apply in grid view (as the old toggle was
     * grid-only), select needs titles on screen, delete-all
     * needs at least one favourite anywhere. New playlist is
     * always available (it also has the + at the end of the
     * chips row).
     */
    fun overflowItems(
        gridView: Boolean,
        gridColumns: Int,
        selectionMode: Boolean,
        hasCurrentItems: Boolean,
        hasAnyFavorites: Boolean
    ): List<OverflowItem> = listOf(
        OverflowItem(OverflowAction.GRID_VIEW, checked = gridView, enabled = true),
        OverflowItem(OverflowAction.LIST_VIEW, checked = !gridView, enabled = true),
        OverflowItem(
            OverflowAction.COLUMNS_2,
            checked = gridView && gridColumns == 2,
            enabled = gridView
        ),
        OverflowItem(
            OverflowAction.COLUMNS_3,
            checked = gridView && gridColumns == 3,
            enabled = gridView
        ),
        OverflowItem(
            OverflowAction.SELECT,
            checked = selectionMode,
            enabled = hasCurrentItems
        ),
        OverflowItem(OverflowAction.NEW_PLAYLIST, checked = false, enabled = true),
        OverflowItem(
            OverflowAction.DELETE_ALL,
            checked = false,
            enabled = hasAnyFavorites
        )
    )

    // ---- Bottom selection bar ----------------------------------

    /** What the bottom selection bar shows. Delete (and move)
     * exist only here, inside selection mode. */
    data class SelectionBarState(
        val visible: Boolean,
        val selectedCount: Int,
        val deleteEnabled: Boolean,
        val moveEnabled: Boolean
    )

    fun selectionBar(selectionMode: Boolean, selectedCount: Int): SelectionBarState =
        SelectionBarState(
            visible = selectionMode,
            selectedCount = selectedCount.coerceAtLeast(0),
            deleteEnabled = selectionMode && selectedCount > 0,
            moveEnabled = selectionMode && selectedCount > 0
        )

    // ---- Long-press vs drag-reorder ----------------------------

    /**
     * Long-press on a poster / playlist chip already owns
     * drag-reorder. A long-press released without travelling
     * is the new gesture (enter selection / open chip
     * options); travelling past [thresholdPx] is a reorder
     * drag, exactly as before.
     */
    fun isLongPressRelease(maxDragDistancePx: Float, thresholdPx: Float): Boolean =
        abs(maxDragDistancePx) < thresholdPx

    enum class ChipLongPress { NONE, MENU, REORDER }

    /** «همه» (the default group) has no rename/delete menu
     * and is pinned first, so its long-press does nothing. */
    fun chipLongPress(
        isDefault: Boolean,
        maxDragDistancePx: Float,
        thresholdPx: Float
    ): ChipLongPress = when {
        isDefault -> ChipLongPress.NONE
        isLongPressRelease(maxDragDistancePx, thresholdPx) -> ChipLongPress.MENU
        else -> ChipLongPress.REORDER
    }

    enum class PosterLongPress { SELECTION, REORDER }

    fun posterLongPress(
        maxDragDistancePx: Float,
        thresholdPx: Float
    ): PosterLongPress =
        if (isLongPressRelease(maxDragDistancePx, thresholdPx)) {
            PosterLongPress.SELECTION
        } else {
            PosterLongPress.REORDER
        }
}
