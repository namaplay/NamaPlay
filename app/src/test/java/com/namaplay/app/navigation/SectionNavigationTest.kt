package com.namaplay.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 66, items 1+5+6 — section switching.
 *
 * Jason reported (1) a slight delay and rare page overlap when
 * switching sections from the bottom bar, (5) the header
 * sparkling/flashing on the switch, and (6) tapping search on
 * Home moving the bar's selection to Explore until search closed.
 *
 * What is testable without a UI harness is the route logic behind
 * all three: which route pairs are same-level instant cuts (the
 * NavHost gives those a snap-fade exit so the leaving screen is
 * invisible on frame one — no overlap, no double-drawn header),
 * which routes keep the bar overlaid, and which section Search
 * selects for each origin. The touch-down navigation itself is a
 * gesture property with no harness in this repo.
 */
class SectionNavigationTest {

    // ---- Item 6: Search keeps its origin section selected. ----

    @Test
    fun `search from home keeps home selected`() {
        assertEquals(
            AppScreens.Home,
            AppScreens.sectionForRoute(
                AppScreens.Search.route, AppScreens.Home.route
            )
        )
    }

    @Test
    fun `search from discover keeps discover selected`() {
        assertEquals(
            AppScreens.Discover,
            AppScreens.sectionForRoute(
                AppScreens.Search.route, AppScreens.Discover.route
            )
        )
    }

    @Test
    fun `search from a full list keeps discover selected`() {
        // The lists are Discover's content; search opened over one
        // is still an Explore visit.
        for (origin in listOf(
            AppScreens.Movies.route,
            AppScreens.Series.route,
            AppScreens.LiveTv.route
        )) {
            assertEquals(
                AppScreens.Discover,
                AppScreens.sectionForRoute(AppScreens.Search.route, origin)
            )
        }
    }

    @Test
    fun `search with no usable origin defaults to home`() {
        // Deep link / cold entry, splash underneath, or Search
        // somehow underneath itself: Home is Search's entry point.
        for (origin in listOf(
            null, AppScreens.Splash.route, AppScreens.Search.route
        )) {
            assertEquals(
                AppScreens.Home,
                AppScreens.sectionForRoute(AppScreens.Search.route, origin)
            )
        }
    }

    @Test
    fun `search from favorites or settings keeps that section`() {
        assertEquals(
            AppScreens.Favorites,
            AppScreens.sectionForRoute(
                AppScreens.Search.route, AppScreens.Favorites.route
            )
        )
        assertEquals(
            AppScreens.Settings,
            AppScreens.sectionForRoute(
                AppScreens.Search.route, AppScreens.Settings.route
            )
        )
    }

    @Test
    fun `non-search sections ignore the origin`() {
        assertEquals(
            AppScreens.Discover,
            AppScreens.sectionForRoute(
                AppScreens.Movies.route, AppScreens.Home.route
            )
        )
        assertEquals(
            AppScreens.Favorites,
            AppScreens.sectionForRoute(
                AppScreens.Favorites.route, AppScreens.Home.route
            )
        )
        assertEquals(
            AppScreens.Settings,
            AppScreens.sectionForRoute(
                AppScreens.ThemeSettings.route, AppScreens.Home.route
            )
        )
        assertEquals(
            AppScreens.Home,
            AppScreens.sectionForRoute(
                AppScreens.SingleMovie.route, AppScreens.Discover.route
            )
        )
    }

    // ---- Items 1+5: same-level switches are instant cuts. ----

    @Test
    fun `tab to tab is an instant cut in both directions`() {
        val tabs = AppScreens.screens.map { it.route }
        for (from in tabs) for (to in tabs) {
            assertTrue("$from -> $to", AppScreens.isInstantCut(from, to))
        }
    }

    @Test
    fun `bar routes to tabs cut instead of fading`() {
        // The round-65 residual: tapping a tab from Search / a full
        // list / genre results ran the sequenced fade (delay +
        // possible shared frame). Opening and closing Search from
        // Home is a same-level switch too.
        val barRoutes = listOf(
            AppScreens.Search.route, AppScreens.Movies.route,
            AppScreens.Series.route, AppScreens.LiveTv.route,
            AppScreens.GenreResults.route, AppScreens.PersonResults.route
        )
        val tabs = AppScreens.screens.map { it.route }
        for (bar in barRoutes) for (tab in tabs) {
            assertTrue("$bar -> $tab", AppScreens.isInstantCut(bar, tab))
            assertTrue("$tab -> $bar", AppScreens.isInstantCut(tab, bar))
        }
    }

    @Test
    fun `detail and settings sub-pages keep the sequenced fade`() {
        val deep = listOf(
            AppScreens.SingleMovie.route, AppScreens.SingleSeries.route,
            AppScreens.Country.route, AppScreens.ThemeSettings.route,
            AppScreens.PlayerSettings.route, AppScreens.ServerSettings.route,
            AppScreens.FontSettings.route, AppScreens.FollowedSeries.route,
            AppScreens.Splash.route
        )
        val tabs = AppScreens.screens.map { it.route }
        for (route in deep) {
            assertFalse(route, AppScreens.isSectionLevelRoute(route))
            for (tab in tabs) {
                assertFalse("$tab -> $route", AppScreens.isInstantCut(tab, route))
                assertFalse("$route -> $tab", AppScreens.isInstantCut(route, tab))
            }
        }
        assertFalse(AppScreens.isInstantCut(null, AppScreens.Home.route))
        assertFalse(AppScreens.isInstantCut(AppScreens.Home.route, null))
        assertFalse(AppScreens.isSectionLevelRoute(null))
        assertFalse(AppScreens.isSectionLevelRoute("no_such_route"))
    }

    // ---- Bar visibility is declared, not a fallback accident. ----

    @Test
    fun `bottom bar visibility follows the declared screen`() {
        // Visible: the five tabs (Downloads since round 100) plus
        // the section-level routes the bar already floated over
        // (search included — item 6 is about its selection, with
        // the bar on screen).
        for (screen in listOf(
            AppScreens.Home, AppScreens.Discover, AppScreens.Favorites,
            AppScreens.Downloads, AppScreens.Settings,
            AppScreens.Movies, AppScreens.Series,
            AppScreens.Search, AppScreens.LiveTv, AppScreens.GenreResults,
            AppScreens.PersonResults
        )) {
            assertTrue(
                screen.route,
                AppScreens.forRoute(screen.route)?.showBottomBar == true
            )
            assertTrue(screen.route, AppScreens.isSectionLevelRoute(screen.route))
        }
        // Followed series: bar visible as it was in practice
        // (never remove UI unasked), though not section-level.
        assertTrue(
            AppScreens.FollowedSeries.route,
            AppScreens.forRoute(AppScreens.FollowedSeries.route)?.showBottomBar == true
        )
        // Hidden: splash, details, country, settings sub-pages.
        for (screen in listOf(
            AppScreens.Splash, AppScreens.SingleMovie,
            AppScreens.SingleSeries, AppScreens.Country,
            AppScreens.ThemeSettings, AppScreens.PlayerSettings,
            AppScreens.ServerSettings, AppScreens.FontSettings
        )) {
            assertTrue(
                screen.route,
                AppScreens.forRoute(screen.route)?.showBottomBar == false
            )
        }
        assertNull(AppScreens.forRoute(null))
        assertNull(AppScreens.forRoute("no_such_route"))
    }

    @Test
    fun `every declared route resolves to its own screen`() {
        val routes = listOf(
            AppScreens.Splash, AppScreens.Home, AppScreens.Discover,
            AppScreens.Movies, AppScreens.Series, AppScreens.Search,
            AppScreens.LiveTv, AppScreens.Settings, AppScreens.SingleMovie,
            AppScreens.SingleSeries, AppScreens.Favorites,
            AppScreens.ThemeSettings, AppScreens.PlayerSettings,
            AppScreens.ServerSettings, AppScreens.FontSettings,
            AppScreens.FollowedSeries, AppScreens.Country,
            AppScreens.GenreResults, AppScreens.PersonResults
        )
        for (screen in routes) {
            assertEquals(screen, AppScreens.forRoute(screen.route))
        }
    }
}
