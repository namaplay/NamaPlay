package com.namaplay.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import com.namaplay.app.R

sealed class AppScreens(
    val route: String,
    @StringRes val resourceId: Int,
    val icon: ImageVector? = null,
    val showBottomBar: Boolean = true
) {
    data object Splash : AppScreens(
        route = "splash",
        resourceId = R.string.app_name,
        showBottomBar = false
    )

    // Home merges Search, Movies, Series and Live TV into one landing
    // section (Stremio-style): search bar, Continue Watching, Popular rows.
    data object Home : AppScreens(
        route = "home",
        resourceId = R.string.home,
        icon = Icons.Default.Home
    )

    // Discover hosts the full Movies / Series / Live TV lists (with their
    // genre and sort filters) as tabs, reusing the existing list screens.
    data object Discover : AppScreens(
        route = "discover",
        resourceId = R.string.discover,
        icon = Icons.Default.GridView
    )

    // Full lists. They are no longer bottom-bar tabs: Home rows link to
    // them through Discover (SEE ALL). The routes stay registered for
    // deep links and for the Favorites empty-state "browse" action.
    // Round 66: the floating bar stays overlaid on these section-level
    // routes (as it already was in practice through MainActivity's old
    // fallback mapping — genre results even grew bottom clearance for
    // it), now declared here instead of arriving by accident. Detail
    // and settings sub-pages still hide it.
    data object Movies : AppScreens(
        route = "movies",
        resourceId = R.string.movies,
        icon = Icons.Default.Movie,
        showBottomBar = true
    )

    data object Series : AppScreens(
        route = "series",
        resourceId = R.string.series,
        icon = Icons.Default.Tv,
        showBottomBar = true
    )

    data object Search : AppScreens(
        route = "search",
        resourceId = R.string.search,
        icon = Icons.Default.Search,
        showBottomBar = true
    )

    data object LiveTv : AppScreens(
        route = "live_tv",
        resourceId = R.string.live_tv,
        icon = Icons.Default.LiveTv,
        showBottomBar = true
    )

    // Round 100: in-app downloads. Phone: bottom-bar tab directly
    // before Settings in the default order; TV: sidebar item in the
    // same place (both follow the one stored BottomBarSettings order,
    // so the user can still move it — see BottomBarLogic).
    data object Downloads : AppScreens(
        route = "downloads",
        resourceId = R.string.downloads,
        icon = Icons.Default.Download,
        showBottomBar = true
    )

    // Phone: bottom-bar tab. TV: dedicated sidebar item. (Round 57,
    // item 9: the header gear became a theme-cycle button.)
    data object Settings : AppScreens(
        route = "settings",
        resourceId = R.string.settings,
        icon = Icons.Default.Settings,
        showBottomBar = true
    )

    data object SingleMovie : AppScreens(
        route = "single_movie/{movieId}",
        resourceId = R.string.movie_details,
        icon = Icons.Default.Movie,
        showBottomBar = false
    )
    
    data object SingleSeries : AppScreens(
        route = "single_series/{seriesId}",
        resourceId = R.string.series_details,
        icon = Icons.Default.Tv,
        showBottomBar = false
    )

    data object Favorites : AppScreens(
        route = "favorites",
        resourceId = R.string.favorites,
        icon = Icons.Default.Bookmark,
        showBottomBar = true
    )

    // ---- Settings sub-pages ----
    // Each settings category is a real page (instead of an inline drop-down)
    // so it can be operated comfortably with an Android TV remote.
    data object ThemeSettings : AppScreens(
        route = "settings/theme",
        resourceId = R.string.theme_settings,
        icon = Icons.Default.FormatColorFill,
        showBottomBar = false
    )

    data object PlayerSettings : AppScreens(
        route = "settings/player",
        resourceId = R.string.video_player_settings,
        icon = Icons.Default.SmartDisplay,
        showBottomBar = false
    )

    data object ServerSettings : AppScreens(
        route = "settings/server",
        resourceId = R.string.server_settings,
        icon = Icons.Default.Dns,
        showBottomBar = false
    )

    data object FontSettings : AppScreens(
        route = "settings/font",
        resourceId = R.string.font_settings,
        icon = Icons.Default.TextFields,
        showBottomBar = false
    )

    // Round 48 (item 5): followed series for new-episode notifications
    // (phone only — the Settings entry is hidden on TV).
    data object FollowedSeries : AppScreens(
        route = "settings/followed_series",
        resourceId = R.string.followed_series_title,
        icon = Icons.Default.Notifications,
        // Round 66: bar was visible here in practice (old fallback);
        // keep it — never remove UI Jason did not ask to remove.
        showBottomBar = true
    )
    
    data object Country : AppScreens(
        route = "country/{countryId}",
        resourceId = R.string.country,
        showBottomBar = false
    )

    // Genre results, opened by tapping a genre chip on a movie/series
    // details page (round 9). Only the genre id travels in the route: the
    // display title is resolved inside the screen from the genre list, so
    // Persian titles (spaces, "+", …) never need URI-encoding. Filtering
    // uses the id, never the title. The bottom bar stays overlaid
    // (round 66: declared, as it already was in practice).
    data object GenreResults : AppScreens(
        route = "genre/{genreId}",
        resourceId = R.string.genre_all,
        showBottomBar = true
    )

    // Round 130: person results, opened by tapping a cast/crew
    // card on a details page. The same dedicated filtered-grid
    // screen type as genre results (title + back, Movies/Series
    // tabs, sorts) — NOT Explore. The name travels percent-
    // encoded in the route (see PersonResults.kt); the bottom
    // bar stays overlaid, exactly like genre results.
    data object PersonResults : AppScreens(
        route = "person/{kind}/{isSeries}/{name}",
        resourceId = R.string.cast_crew_label,
        showBottomBar = true
    )

    companion object {
        // Bottom bar (phone) and sidebar (TV) share the same five
        // sections: Home, Discover, Favorites, Downloads (round 100,
        // before Settings), Settings. The old Movies / Series /
        // Live TV / Search tabs live inside Home + Discover now.
        // Lazy: a nested object (e.g. Home) can trigger this
        // companion's init while that object is still initialising;
        // an eager list would capture it as null (round 66 test
        // caught forRoute NPE-ing on exactly that).
        val screens by lazy { listOf(Home, Discover, Favorites, Downloads, Settings) }
        val sidebarScreens get() = screens

        private val all by lazy { listOf(
            Splash, Home, Discover, Movies, Series, Search, LiveTv,
            Downloads, Settings, SingleMovie, SingleSeries, Favorites,
            ThemeSettings, PlayerSettings, ServerSettings, FontSettings,
            FollowedSeries, Country, GenreResults, PersonResults
        ) }

        /** The screen declaring [route], or null for an unknown route.
         * Round 66: MainActivity resolves the bottom bar through this
         * instead of a hand-written when-block whose fallback mapped
         * every unlisted route (search, the full lists, genre results
         * — and, by accident, followed series) to Home. Bar visibility
         * is now exactly each screen's declared [showBottomBar]. */
        fun forRoute(route: String?): AppScreens? =
            all.firstOrNull { it.route == route }

        /**
         * Section-level routes: the five tabs plus the full lists,
         * Search and genre results, which keep the floating bar /
         * TV sidebar selection. Moving between any two of these is a
         * same-level switch and must be an instant cut (round 66,
         * items 1+5): before, only tab↔tab cut, so tapping a tab
         * from Search / a full list / genre results ran the sequenced
         * forward fade — a 50ms delay before the new section even
         * started, then a fade+rise during which the two screens
         * could share a frame (the residual delay/overlap). Detail
         * pages and settings sub-pages are NOT section-level: they
         * keep the sequenced fade-through.
         */
        fun isSectionLevelRoute(route: String?): Boolean = when (route) {
            Home.route, Discover.route, Favorites.route, Downloads.route,
            Settings.route,
            Movies.route, Series.route, LiveTv.route, Search.route,
            GenreResults.route, PersonResults.route -> true
            else -> false
        }

        /** True when a navigation between these routes is a same-level
         * switch that must cut instantly with zero overlap. */
        fun isInstantCut(initialRoute: String?, targetRoute: String?): Boolean =
            isSectionLevelRoute(initialRoute) && isSectionLevelRoute(targetRoute)

        /**
         * Round 81, item 3 / round 83, items 3+4 — exactly one
         * section drawn during a bottom-bar switch: no overlap
         * frame, no blank frame.
         *
         * Rounds 65/78 gave section switches Enter/Exit None in
         * the NavHost, yet Jason still saw the pages slightly
         * overlap in v2.80.0: the NavHost's AnimatedContent
         * keeps the initial destination composed alongside the
         * target for the transition frame even when neither leg
         * animates, and arriving sections are mostly transparent
         * over the backdrop with translucent glass cards — so
         * the leaving page showed through the gaps and cards
         * for that frame, and the two header pills double-drew.
         * Round 81 hid the leaving destination at alpha 0 keyed
         * off currentBackStackEntryAsState. Round 83's
         * recording shows that guard's own defect: the current
         * entry updates BEFORE AnimatedContent composes the
         * entering destination, so under rapid taps/scrubbing
         * the old section vanished a frame (or two) before the
         * new one existed on screen — near-black frames with
         * only the bottom bar drawn, the flash half of the
         * dim/flash Jason rejects.
         *
         * AppNavigation therefore tracks which destination
         * entries are actually composed ([composedEntryIds],
         * in composition order) and asks this for each: the
         * current entry always draws; forward/pop pairs
         * (details, settings sub-pages, splash) are not instant
         * cuts and keep both legs drawn for their sequenced
         * fades; on a same-level cut, once the entering entry
         * is composed every other section entry is alpha 0
         * (round 81, no overlap, header drawn once), and until
         * it composes exactly one section — the latest composed
         * — stays drawn at full opacity (round 83, no blank
         * frame). Hidden entries stay composed (state, focus
         * and saveState untouched) and draw again the moment
         * they are current.
         */
        fun sectionDestinationVisible(
            entryId: String,
            entryRoute: String?,
            currentEntryId: String?,
            currentRoute: String?,
            composedEntryIds: List<String>
        ): Boolean = when {
            entryId == currentEntryId -> true
            !isInstantCut(entryRoute, currentRoute) -> true
            currentEntryId != null &&
                currentEntryId in composedEntryIds -> false
            else -> entryId == composedEntryIds.lastOrNull()
        }

        /**
         * Round 74 (item 5) — leaving Search clears it.
         *
         * The SearchViewModel is hoisted in AppNavigation, so the
         * query/results/filters survived every exit: search, go
         * back or tap Home, return to Search and the old query and
         * results were still there. Search state now resets when
         * the visit ends, on every exit path — system back,
         * bottom-bar / sidebar switch, header logo, any other
         * section-level destination — and, as a backstop for stack
         * surgery that pops Search without a Search→section
         * transition ever being seen (Search → detail → genre →
         * Home tab), on a fresh entry into Search too.
         *
         * Drill-ins are not leaving: opening a result (movie /
         * series details) or a country story keeps the state, so
         * Back from there returns to the results. Only a return
         * from one of those keeps it; entering Search from
         * anywhere else is a new visit and starts fresh. Search
         * history is not part of this state and is never cleared
         * here.
         */
        fun clearsSearchState(fromRoute: String?, toRoute: String?): Boolean {
            // Drill-in destinations: the visit continues underneath.
            val drillIns = setOf(SingleMovie.route, SingleSeries.route, Country.route)
            return when {
                // Leaving Search for a section (back, tab switch,
                // logo, full list, genre results): visit over.
                fromRoute == Search.route && toRoute != Search.route &&
                    toRoute !in drillIns -> true
                // Fresh entry into Search from anywhere except a
                // drill-in return: a new visit, never a resurrection
                // of the previous one. (No origin = first composition
                // / recreation, where the state is already fresh or
                // still legitimately on screen.)
                toRoute == Search.route && fromRoute != null &&
                    fromRoute != Search.route && fromRoute !in drillIns -> true
                else -> false
            }
        }

        /**
         * Keep the parent section highlighted while visiting a detail
         * or settings page.
         *
         * Round 66, item 6 — Search belongs to wherever it was opened
         * from: [originRoute] is the back-stack entry underneath
         * Search. Search opened from Home keeps Home selected for the
         * whole visit (before, Search always mapped to Discover, so
         * tapping the Home search bar moved the bar's selection to
         * Explore and closing search moved it back); opened from
         * Discover it keeps Discover. No origin (deep link, splash
         * underneath) defaults to Home, Search's only entry point
         * today. Closing Search pops back to the origin, so the
         * selection never has to move at all.
         */
        fun sectionForRoute(
            route: String?,
            originRoute: String? = null
        ): AppScreens = when {
            route == Discover.route -> Discover
            // The full lists belong to Discover now.
            route == Movies.route || route == Series.route ||
                route == LiveTv.route -> Discover
            route == Search.route -> when {
                originRoute == null || originRoute == Search.route ||
                    originRoute == Splash.route -> Home
                else -> sectionForRoute(originRoute)
            }
            route == Favorites.route -> Favorites
            route == Downloads.route -> Downloads
            route == Settings.route || route?.startsWith("settings/") == true -> Settings
            // Details and country results are reached from Home (rows, search bar).
            else -> Home
        }

        /**
         * Round 111 (Worker A) — a bottom-bar / sidebar tap must
         * always land on the tapped section's ROOT.
         *
         * The old selectTab always ran navigate(target,
         * restoreState = target != Home, popUpTo(Home) {
         * saveState = true }). From a bar-visible sub-route
         * (Search, the full Movies/Series/Live TV lists, genre
         * results, Followed series) that saved the whole
         * sub-stack under its section root, so a later tap on
         * that section restored the sub-page instead of the
         * section — Explore (etc.) looked like a dead click,
         * and tapping Explore while already over it in Search
         * restored Search over itself.
         *
         * Plan: same route = no-op; tab root to tab root keeps
         * the exact old save/restore behaviour (scroll and
         * filters survive); from a sub-route, first pop back
         * to the nearest tab-root ancestor (discarding only
         * the sub-route), then navigate as a normal tab switch
         * so only the ancestor root is saved. If the tapped
         * section IS that ancestor, the pop alone lands on its
         * root with its state intact. With no tab ancestor
         * (cold/deep entry) navigate fresh with no save/restore,
         * so no sub-stack can ever be resurrected.
         *
         * The anchor the switch pops up to is no longer Home
         * by name: the app opens on the first section of the
         * user's bottom-bar / sidebar order (BottomBarLogic
         * .startupRoute), so the anchor is the bottom-most
         * section in the actual back stack — the startup
         * section this session landed on. Reading it from the
         * stack (never from the current order) is what keeps
         * a mid-session reorder, bottom-bar reset or backup
         * import from moving the anchor under a live stack,
         * and a process-death restore keeps the anchor its
         * restored stack started with; the new first section
         * takes over on the next launch. The anchor itself
         * never restores a saved stack (popping to it IS
         * landing on it — the old Home rule, generalised);
         * every other section restores exactly as before.
         * With the default order the anchor is Home and every
         * plan is identical to the pre-startup-section one.
         */
        data class SectionNavigationPlan(
            val popToRoute: String? = null,
            val navigateRoute: String? = null,
            val restoreState: Boolean = false,
            val saveState: Boolean = false,
            /** The startup-section anchor to pop up to, or null
             * when the stack holds no section yet (cold/deep
             * entry: navigate fresh, pop nothing). */
            val popUpToRoute: String? = null
        )

        fun sectionNavigationPlan(
            backStackRoutes: List<String?>,
            currentRoute: String?,
            targetRoute: String
        ): SectionNavigationPlan {
            if (currentRoute == targetRoute) return SectionNavigationPlan()
            val tabRoutes = screens.map { it.route }.toSet()
            // The session's startup section: the bottom-most
            // section in the stack (see above). Null only when
            // no section has been entered yet.
            val anchor = backStackRoutes.firstOrNull { it in tabRoutes }
            if (currentRoute in tabRoutes || currentRoute == null) {
                return SectionNavigationPlan(
                    navigateRoute = targetRoute,
                    restoreState = anchor != null && targetRoute != anchor,
                    saveState = anchor != null,
                    popUpToRoute = anchor
                )
            }
            val ancestor = backStackRoutes.dropLast(1)
                .lastOrNull { it in tabRoutes }
            return when {
                ancestor == targetRoute ->
                    SectionNavigationPlan(popToRoute = targetRoute)
                ancestor != null -> SectionNavigationPlan(
                    popToRoute = ancestor,
                    navigateRoute = targetRoute,
                    restoreState = targetRoute != anchor,
                    saveState = true,
                    popUpToRoute = anchor
                )
                else -> SectionNavigationPlan(navigateRoute = targetRoute)
            }
        }

        /** Execute [sectionNavigationPlan] against [navController]. */
        // NavController has no public API for the full back stack;
        // currentBackStack is read-only here and only routes are used.
        @android.annotation.SuppressLint("RestrictedApi")
        fun navigateToSection(navController: NavController, targetRoute: String) {
            val plan = sectionNavigationPlan(
                backStackRoutes = navController.currentBackStack.value
                    .map { it.destination.route },
                currentRoute = navController.currentDestination?.route,
                targetRoute = targetRoute
            )
            plan.popToRoute?.let { navController.popBackStack(it, false) }
            plan.navigateRoute?.let { route ->
                navController.navigate(route) {
                    launchSingleTop = true
                    restoreState = plan.restoreState
                    // Pop up to this session's startup section
                    // (the plan's anchor), never a hard-coded
                    // Home that may not be in the stack at all
                    // when another section is first in the
                    // user's order. No anchor (cold/deep entry)
                    // pops nothing.
                    plan.popUpToRoute?.let { anchor ->
                        popUpTo(anchor) { saveState = plan.saveState }
                    }
                }
            }
        }
    }
}
