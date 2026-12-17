package com.namaplay.app.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 74, item 5 — searching, then back/Home, then returning to
 * Search still showed the old query and results. The
 * SearchViewModel is hoisted in AppNavigation and outlives the
 * destination; only the × button cleared it.
 *
 * [AppScreens.clearsSearchState] is the pure route decision the
 * AppNavigation destination listener applies: every exit from
 * Search to a section clears (back, bottom-bar/sidebar switch,
 * header logo — they all arrive as Search→section), a fresh entry
 * into Search clears as a backstop, and drill-ins to a result's
 * details or a country story keep the state so Back returns to
 * the results. Search history is not part of the cleared state.
 */
class SearchClearRound74Test {

    private val search = AppScreens.Search.route

    @Test
    fun `leaving search for any section clears`() {
        // Back to the origin, bottom-bar/sidebar taps, header logo,
        // full lists and genre results: every section-level exit.
        for (target in listOf(
            AppScreens.Home.route,
            AppScreens.Discover.route,
            AppScreens.Favorites.route,
            AppScreens.Settings.route,
            AppScreens.Movies.route,
            AppScreens.Series.route,
            AppScreens.LiveTv.route,
            AppScreens.GenreResults.route,
            AppScreens.ThemeSettings.route
        )) {
            assertTrue("search -> $target", AppScreens.clearsSearchState(search, target))
        }
    }

    @Test
    fun `opening a result or country keeps the search for the back return`() {
        for (target in listOf(
            AppScreens.SingleMovie.route,
            AppScreens.SingleSeries.route,
            AppScreens.Country.route
        )) {
            assertFalse("search -> $target", AppScreens.clearsSearchState(search, target))
            assertFalse("$target -> search", AppScreens.clearsSearchState(target, search))
        }
    }

    @Test
    fun `entering search fresh clears any previous visit`() {
        // From a section (the normal entry, and the backstop when
        // stack surgery popped Search unseen: search -> detail ->
        // genre -> Home tab -> search again).
        for (origin in listOf(
            AppScreens.Home.route,
            AppScreens.Discover.route,
            AppScreens.Favorites.route,
            AppScreens.Settings.route,
            AppScreens.GenreResults.route,
            AppScreens.Splash.route
        )) {
            assertTrue("$origin -> search", AppScreens.clearsSearchState(origin, search))
        }
    }

    @Test
    fun `unrelated transitions and recreation never clear`() {
        // No origin (first composition / recreation on Search),
        // Search staying Search, and transitions not involving
        // Search at all.
        assertFalse(AppScreens.clearsSearchState(null, search))
        assertFalse(AppScreens.clearsSearchState(search, search))
        assertFalse(
            AppScreens.clearsSearchState(
                AppScreens.Home.route, AppScreens.Discover.route
            )
        )
        assertFalse(
            AppScreens.clearsSearchState(
                AppScreens.SingleMovie.route, AppScreens.GenreResults.route
            )
        )
        assertFalse(
            AppScreens.clearsSearchState(
                AppScreens.Home.route, AppScreens.SingleSeries.route
            )
        )
    }
}
