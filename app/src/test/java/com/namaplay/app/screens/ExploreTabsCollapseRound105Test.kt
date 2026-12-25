package com.namaplay.app.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 105 follow-up — Explore Movies / Series / TV tab row
 * collapses on scroll down, restores on scroll up / top,
 * like Downloads tabs + search and Favourites tabs + chips.
 */
class ExploreTabsCollapseRound105Test {

    @Test
    fun collapsedOnlyOnPhoneWhenNotDragging() {
        assertTrue(exploreTabsCollapsed(true, isTv = false, draggingTab = false))
        assertFalse(exploreTabsCollapsed(false, isTv = false, draggingTab = false))
        // TV: D-pad focus may sit in the row — never collapse.
        assertFalse(exploreTabsCollapsed(true, isTv = true, draggingTab = false))
        // Mid drag-reorder the row must stay put.
        assertFalse(exploreTabsCollapsed(true, isTv = false, draggingTab = true))
    }

    @Test
    fun sharedHysteresisCollapsesDownRestoresUpAndTop() {
        val threshold = 100f
        var state = FavoritesHeaderLogic.CollapseState()
        // Steady scroll down past the threshold collapses.
        state = FavoritesHeaderLogic.onScroll(state, 0f, atTop = true, threshold)
        state = FavoritesHeaderLogic.onScroll(state, 60f, atTop = false, threshold)
        assertFalse(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(state, 160f, atTop = false, threshold)
        assertTrue(state.collapsed)
        // Small wobble up does not restore…
        state = FavoritesHeaderLogic.onScroll(state, 120f, atTop = false, threshold)
        assertTrue(state.collapsed)
        // …a full threshold of upward travel does.
        state = FavoritesHeaderLogic.onScroll(state, 10f, atTop = false, threshold)
        assertFalse(state.collapsed)
        // Collapse again, then reaching the top always restores.
        state = FavoritesHeaderLogic.onScroll(state, 200f, atTop = false, threshold)
        assertTrue(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(state, 0f, atTop = true, threshold)
        assertFalse(state.collapsed)
    }
}
