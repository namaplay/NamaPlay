package com.namaplay.app.navigation

import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.utils.HapticFeedbackSettings
import com.namaplay.app.utils.SettingsDestination
import com.namaplay.app.utils.SettingsSearchIndex
import com.namaplay.app.utils.SettingsSectionOrderLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 111 (Worker A):
 *  1. Bottom-bar clicks always land on the section root
 *     (Explore etc. from Search / full lists / genre /
 *     Followed series were resurrecting the sub-page via
 *     saveState/restoreState and read as dead clicks).
 *  2. Header dim/shake: section-enter alpha is exactly 1
 *     (round 92's 0.88 dimmed the header inside the
 *     destination layer); the rise stays, counter-translated
 *     for the header as before.
 *  3. Haptic feedback toggle: default on, gate logic,
 *     Advanced placement (after scroll-to-top, phone only),
 *     stored-order migration, Settings search entry.
 * Arrangement / drag / reorder / lens are untouched and
 * covered by their existing tests.
 */
class BottomBarSectionRootTest {

    private fun plan(
        stack: List<String?>,
        current: String?,
        target: String
    ) = AppScreens.sectionNavigationPlan(stack, current, target)

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("source not found: $relative")
    }

    // ---- 1. Bottom clicks land on the root ----

    @Test fun `explore tap from search over explore pops to explore root`() {
        val p = plan(
            listOf("home", "discover", "search"), "search", "discover"
        )
        assertEquals("discover", p.popToRoute)
        assertNull(p.navigateRoute)
    }

    @Test fun `explore tap from full lists pops to explore root`() {
        for (sub in listOf("movies", "series", "live_tv")) {
            val p = plan(listOf("home", "discover", sub), sub, "discover")
            assertEquals(sub, "discover", p.popToRoute)
            assertNull(sub, p.navigateRoute)
        }
    }

    @Test fun `settings tap from followed series pops to settings root`() {
        val p = plan(
            listOf("home", "settings", "settings/followed_series"),
            "settings/followed_series", "settings"
        )
        assertEquals("settings", p.popToRoute)
        assertNull(p.navigateRoute)
    }

    @Test fun `leaving a sub-route for another tab saves only the ancestor root`() {
        // Search over Explore -> Favourites: pop Search first,
        // then a normal tab switch saving Explore's root only,
        // so a later Explore tap can never restore Search.
        val p = plan(
            listOf("home", "discover", "search"), "search", "favorites"
        )
        assertEquals("discover", p.popToRoute)
        assertEquals("favorites", p.navigateRoute)
        assertTrue(p.restoreState)
        assertTrue(p.saveState)
    }

    @Test fun `genre results tap home pops to nearest tab ancestor then home`() {
        val p = plan(
            listOf("home", "favorites", "single_movie/{movieId}", "genre/{genreId}"),
            "genre/{genreId}", "home"
        )
        assertEquals("favorites", p.popToRoute)
        assertEquals("home", p.navigateRoute)
        // Home never restores a saved stack over itself.
        assertFalse(p.restoreState)
        assertTrue(p.saveState)
    }

    @Test fun `tab to tab keeps exact save and restore behaviour`() {
        for (from in AppScreens.screens.map { it.route }) {
            for (to in AppScreens.screens.map { it.route }) {
                if (from == to) continue
                val p = plan(listOf("home", from), from, to)
                assertNull("$from->$to", p.popToRoute)
                assertEquals("$from->$to", to, p.navigateRoute)
                // Default order: Home is the startup anchor,
                // exactly the pre-startup-section plan.
                assertEquals("$from->$to", "home", p.popUpToRoute)
                assertEquals("$from->$to", to != "home", p.restoreState)
                assertTrue("$from->$to", p.saveState)
            }
        }
    }

    @Test fun `same route tap is a no-op`() {
        for (route in AppScreens.screens.map { it.route }) {
            val p = plan(listOf("home", route), route, route)
            assertNull(route, p.popToRoute)
            assertNull(route, p.navigateRoute)
        }
    }

    @Test fun `sub-route with no tab ancestor navigates fresh`() {
        val p = plan(listOf("splash", "search"), "search", "discover")
        assertNull(p.popToRoute)
        assertEquals("discover", p.navigateRoute)
        assertFalse(p.restoreState)
        assertFalse(p.saveState)
        // No section in the stack: no anchor to pop up to.
        assertNull(p.popUpToRoute)
    }

    // ---- Startup section = first in the user's order ----
    // The app opens on that section, so it — not Home by
    // name — is the anchor tab switches pop up to, and it
    // never restores a saved stack over itself.

    @Test fun `every startup section anchors tab switches`() {
        val tabs = AppScreens.screens.map { it.route }
        for (startup in tabs) {
            // Cold start lands on the startup section alone;
            // switching away saves it and restores the target.
            for (to in tabs) {
                if (to == startup) continue
                val away = plan(listOf(startup), startup, to)
                assertEquals("$startup->$to", startup, away.popUpToRoute)
                assertEquals("$startup->$to", to, away.navigateRoute)
                assertTrue("$startup->$to", away.restoreState)
                assertTrue("$startup->$to", away.saveState)
                assertNull("$startup->$to", away.popToRoute)
                // Switching back lands on the startup root:
                // pop up to it, never restore over it (the old
                // Home rule, generalised to every section).
                val back = plan(listOf(startup, to), to, startup)
                assertEquals("$to->$startup", startup, back.popUpToRoute)
                assertEquals("$to->$startup", startup, back.navigateRoute)
                assertFalse("$to->$startup", back.restoreState)
                assertTrue("$to->$startup", back.saveState)
            }
            // Same-section tap at the startup root is a no-op.
            val same = plan(listOf(startup), startup, startup)
            assertNull(startup, same.navigateRoute)
            assertNull(startup, same.popToRoute)
            assertNull(startup, same.popUpToRoute)
        }
    }

    @Test fun `home restores like any section when not startup`() {
        // Discover first in the order: Home is an ordinary
        // section whose saved state restores, and Discover
        // is the anchor that never restores.
        val toHome = plan(listOf("discover", "favorites"), "favorites", "home")
        assertEquals("discover", toHome.popUpToRoute)
        assertTrue(toHome.restoreState)
        val toDiscover = plan(listOf("discover", "home"), "home", "discover")
        assertEquals("discover", toDiscover.popUpToRoute)
        assertFalse(toDiscover.restoreState)
    }

    @Test fun `sub-route switches keep the startup anchor`() {
        // Settings first: Search over Explore, then a tap on
        // Settings pops Search, saves only the Explore root
        // and lands on the Settings root without restoring.
        val p = plan(
            listOf("settings", "discover", "search"), "search", "settings"
        )
        assertEquals("discover", p.popToRoute)
        assertEquals("settings", p.navigateRoute)
        assertEquals("settings", p.popUpToRoute)
        assertFalse(p.restoreState)
        assertTrue(p.saveState)
        // The tapped section is the sub-route's own ancestor:
        // the pop alone lands on its root, anchor untouched.
        val own = plan(
            listOf("settings", "discover", "search"), "search", "discover"
        )
        assertEquals("discover", own.popToRoute)
        assertNull(own.navigateRoute)
        // A deep link over the startup section (series
        // notification) switching to Downloads saves only
        // the startup root, never the detail page.
        val deep = plan(
            listOf("favorites", "single_series/{seriesId}"),
            "single_series/{seriesId}", "downloads"
        )
        assertEquals("favorites", deep.popToRoute)
        assertEquals("downloads", deep.navigateRoute)
        assertEquals("favorites", deep.popUpToRoute)
        assertTrue(deep.restoreState)
        assertTrue(deep.saveState)
    }

    @Test fun `anchor follows the stack not a mid-session reorder`() {
        // The plan reads the anchor from the back stack, so
        // reordering the bar (or importing a backup) during
        // the session cannot move it under the live stack;
        // the new first section anchors the next launch,
        // whose stack starts with it.
        val live = plan(listOf("home", "settings"), "settings", "discover")
        assertEquals("home", live.popUpToRoute)
        assertTrue(live.restoreState)
        val nextLaunch = plan(listOf("settings"), "settings", "discover")
        assertEquals("settings", nextLaunch.popUpToRoute)
        assertTrue(nextLaunch.restoreState)
    }

    @Test fun `splash and section jumps use the startup section`() {
        // Splash lands on the first section of the user's
        // order, not a hard-coded Home; SEE ALL, the header
        // logo and the TV Bookmarks browse action go through
        // the same section navigation as a tab / rail tap,
        // so no duplicate section can stack over another.
        val navigation = sourceText(
            "app/src/main/java/com/namaplay/app/navigation/" +
                "AppNavigation.kt"
        )
        assertTrue(
            navigation.contains(
                "BottomBarSettings.startupRoute(context)"
            )
        )
        assertFalse(
            navigation.contains("navigate(AppScreens.Home.route)")
        )
        assertFalse(
            navigation.contains("navigate(AppScreens.Discover.route)")
        )
        val screens = sourceText(
            "app/src/main/java/com/namaplay/app/navigation/" +
                "AppScreens.kt"
        )
        assertFalse(screens.contains("popUpTo(Home.route)"))
        for (path in listOf(
            "app/src/main/java/com/namaplay/app/components/" +
                "MainSectionHeader.kt",
            "app/src/main/java/com/namaplay/app/screens/" +
                "TvFavoritesContent.kt"
        )) {
            val src = sourceText(path)
            assertFalse(path, src.contains("navigate(AppScreens.Home.route)"))
            assertFalse(path, src.contains("popUpTo(AppScreens.Home.route)"))
            assertTrue(path, src.contains("navigateToSection("))
        }
    }

    // ---- 2. Header dim/shake ----

    @Test fun `section enter alpha is exactly one at every progress`() {
        assertEquals(1f, NamaMotion.SectionEnterStartAlpha, 0f)
        for (i in 0..20) {
            assertEquals(1f, NamaMotion.sectionEnterAlpha(i / 20f), 0f)
        }
        // The softening rise itself is unchanged.
        assertTrue(NamaMotion.SectionEnterRiseDp in 2f..5f)
        assertEquals(
            NamaMotion.SectionEnterRiseDp,
            NamaMotion.sectionRiseOffsetPx(
                0f, NamaMotion.SectionEnterRiseDp
            ),
            0.001f
        )
        assertEquals(0f, NamaMotion.sectionRiseOffsetPx(1f, 12f), 0.001f)
    }

    // ---- 3. Haptic feedback toggle ----

    @Test fun `haptics default on and gate follows the toggle`() {
        assertTrue(HapticFeedbackSettings.DEFAULT_ENABLED)
        assertTrue(HapticFeedbackSettings.shouldPerform(true))
        assertFalse(HapticFeedbackSettings.shouldPerform(false))
    }

    @Test fun `haptic card sits after system bars in advanced phone only`() {
        // Round 112 grouped default: scroll-to-top, hide system
        // bars, then haptics. (The pre-round-111 stored-order
        // migration below still anchors on scroll-to-top.)
        val order = SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        assertEquals(
            order.indexOf("hide-system-bars") + 1,
            order.indexOf("haptic-feedback")
        )
        assertEquals(
            order.indexOf("scroll-to-top") + 2,
            order.indexOf("haptic-feedback")
        )
        val phone = SettingsSectionOrderLogic.visibleOrder(
            order, SettingsSectionOrderLogic.Group.ADVANCED, isTv = false
        )
        val tv = SettingsSectionOrderLogic.visibleOrder(
            order, SettingsSectionOrderLogic.Group.ADVANCED, isTv = true
        )
        assertTrue("haptic-feedback" in phone)
        assertFalse("haptic-feedback" in tv)
    }

    @Test fun `stored order without haptic card migrates after system bars`() {
        val old = SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
            .filter { it != "haptic-feedback" }
        val migrated = SettingsSectionOrderLogic.sanitize(
            old, SettingsSectionOrderLogic.Group.ADVANCED
        )
        assertEquals(
            migrated.indexOf("hide-system-bars") + 1,
            migrated.indexOf("haptic-feedback")
        )
        // And a fresh install reproduces the default exactly.
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            SettingsSectionOrderLogic.sanitize(
                emptyList(),
                SettingsSectionOrderLogic.Group.ADVANCED
            )
        )
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.size,
            migrated.size
        )
        // A stored position is respected exactly.
        val dragged = listOf("haptic-feedback") + old
        assertEquals(
            "haptic-feedback",
            SettingsSectionOrderLogic.sanitize(
                dragged, SettingsSectionOrderLogic.Group.ADVANCED
            ).first()
        )
    }

    @Test fun `haptic setting is searchable in advanced`() {
        val entry = SettingsSearchIndex.ENTRIES
            .first { it.id == "haptic-feedback" }
        assertEquals(SettingsDestination.ADVANCED, entry.destination)
        assertEquals("settings-haptic-feedback", entry.itemKey)
        assertTrue("لرزش" in entry.keywords)
        assertTrue("haptic" in entry.keywords)
        // The item key resolves in the composed phone list.
        assertTrue(
            SettingsSearchIndex.itemIndex(
                "settings-haptic-feedback",
                isTv = false, advancedExpanded = true
            ) >= 0
        )
        assertEquals(
            -1,
            SettingsSearchIndex.itemIndex(
                "settings-haptic-feedback",
                isTv = true, advancedExpanded = true
            )
        )
    }
}
