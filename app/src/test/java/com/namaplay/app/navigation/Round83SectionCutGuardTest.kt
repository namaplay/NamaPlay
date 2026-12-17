package com.namaplay.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 81, item 3 / round 83, items 3+4 — bottom-bar section
 * switching: exactly one section drawn at full opacity on
 * every frame — no overlap frame, no blank frame.
 *
 * Round 81 hid the leaving destination at alpha 0 keyed off
 * the current back-stack entry, because the NavHost's
 * AnimatedContent keeps it composed beside the arriving one
 * for the transition frame and it showed through the arriving
 * section's transparent gaps and glass cards. Round 83's
 * recording shows that guard overshooting: the current entry
 * updates before AnimatedContent composes the entering
 * destination, so rapid taps/scrubbing produced near-black
 * frames with only the bottom bar drawn. Visibility now also
 * takes the composed-entry registry
 * ([AppScreens.sectionDestinationVisible]): leaving alpha 0
 * only once the entering entry is composed, exactly one
 * (latest composed) section drawn until then. This pins the
 * matrix: current entry always drawn, same-level leaving
 * hidden once the entering entry exists, one section kept
 * drawn while it does not, forward/pop pairs keep both legs
 * drawn for their sequenced fades.
 */
class Round83SectionCutGuardTest {

    private val sectionRoutes = listOf(
        AppScreens.Home.route, AppScreens.Discover.route,
        AppScreens.Favorites.route, AppScreens.Settings.route,
        AppScreens.Movies.route, AppScreens.Series.route,
        AppScreens.LiveTv.route, AppScreens.Search.route,
        AppScreens.GenreResults.route
    )

    private val deepRoutes = listOf(
        AppScreens.Splash.route, AppScreens.SingleMovie.route,
        AppScreens.SingleSeries.route, AppScreens.Country.route,
        AppScreens.ThemeSettings.route, AppScreens.PlayerSettings.route,
        AppScreens.ServerSettings.route, AppScreens.FontSettings.route,
        AppScreens.FollowedSeries.route
    )

    @Test
    fun `leaving section hidden once entering section composed`() {
        for (from in sectionRoutes) for (to in sectionRoutes) {
            assertFalse(
                "$from -> $to",
                AppScreens.sectionDestinationVisible(
                    entryId = "leaving", entryRoute = from,
                    currentEntryId = "entering", currentRoute = to,
                    composedEntryIds = listOf("leaving", "entering")
                )
            )
        }
    }

    @Test
    fun `current entry is always drawn`() {
        for (route in sectionRoutes + deepRoutes) {
            // Even before its own registration lands.
            assertTrue(
                route,
                AppScreens.sectionDestinationVisible(
                    entryId = "current", entryRoute = route,
                    currentEntryId = "current", currentRoute = route,
                    composedEntryIds = emptyList()
                )
            )
        }
    }

    @Test
    fun `no blank frame while entering section not composed`() {
        // Round 83 recording: current entry already Home, Home
        // destination not yet composed, Explore still the only
        // composed section — Explore stays drawn at full
        // opacity instead of a near-black frame.
        for (from in sectionRoutes) for (to in sectionRoutes) {
            assertTrue(
                "$from -> $to",
                AppScreens.sectionDestinationVisible(
                    entryId = "leaving", entryRoute = from,
                    currentEntryId = "entering", currentRoute = to,
                    composedEntryIds = listOf("leaving")
                )
            )
        }
    }

    @Test
    fun `rapid hops keep exactly one section drawn`() {
        // A -> B composed, tap C before C composes: B (latest
        // composed) stays drawn, A stays hidden — never two
        // pages, never none.
        val composed = listOf("a", "b")
        assertFalse(
            AppScreens.sectionDestinationVisible(
                entryId = "a", entryRoute = AppScreens.Home.route,
                currentEntryId = "c",
                currentRoute = AppScreens.Favorites.route,
                composedEntryIds = composed
            )
        )
        assertTrue(
            AppScreens.sectionDestinationVisible(
                entryId = "b", entryRoute = AppScreens.Discover.route,
                currentEntryId = "c",
                currentRoute = AppScreens.Favorites.route,
                composedEntryIds = composed
            )
        )
        // Once C composes, B hides too.
        assertFalse(
            AppScreens.sectionDestinationVisible(
                entryId = "b", entryRoute = AppScreens.Discover.route,
                currentEntryId = "c",
                currentRoute = AppScreens.Favorites.route,
                composedEntryIds = composed + "c"
            )
        )
    }

    @Test
    fun `exactly one visible across composed sections`() {
        // Sweep: for every composed set and current entry, the
        // visible section entries count is exactly one whenever
        // the current route is section-level and at least one
        // section is composed (the current entry counts as
        // drawn even if unregistered).
        val ids = listOf("a", "b", "c")
        val routes = listOf(
            AppScreens.Home.route, AppScreens.Discover.route,
            AppScreens.Favorites.route
        )
        for (composedCount in 1..3) {
            val composed = ids.take(composedCount)
            for (currentIndex in ids.indices) {
                // Only composed entries ever ask; an
                // uncomposed current entry draws nothing yet.
                val visible = composed.indices.count { i ->
                    AppScreens.sectionDestinationVisible(
                        entryId = ids[i], entryRoute = routes[i],
                        currentEntryId = ids[currentIndex],
                        currentRoute = routes[currentIndex],
                        composedEntryIds = composed
                    )
                }
                assertEquals(
                    "composed=$composed current=${ids[currentIndex]}",
                    1, visible
                )
            }
        }
    }

    @Test
    fun `forward and pop pairs keep both legs drawn`() {
        // Details / settings sub-pages / splash: sequenced
        // fade-through, never an instant cut, so the leaving
        // destination stays visible while it fades.
        for (deep in deepRoutes) for (section in sectionRoutes) {
            assertTrue(
                "$section -> $deep",
                AppScreens.sectionDestinationVisible(
                    entryId = "leaving", entryRoute = section,
                    currentEntryId = "entering", currentRoute = deep,
                    composedEntryIds = listOf("leaving", "entering")
                )
            )
            assertTrue(
                "$deep -> $section",
                AppScreens.sectionDestinationVisible(
                    entryId = "leaving", entryRoute = deep,
                    currentEntryId = "entering", currentRoute = section,
                    composedEntryIds = listOf("leaving", "entering")
                )
            )
        }
    }

    @Test
    fun `no current entry hides nothing`() {
        // First composition / unknown route: never blank the
        // only destination on screen.
        for (route in sectionRoutes + deepRoutes) {
            assertTrue(
                route,
                AppScreens.sectionDestinationVisible(
                    entryId = "only", entryRoute = route,
                    currentEntryId = null, currentRoute = null,
                    composedEntryIds = listOf("only")
                )
            )
        }
    }
}
