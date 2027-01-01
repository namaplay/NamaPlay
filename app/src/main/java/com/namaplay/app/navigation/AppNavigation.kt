package com.namaplay.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.screens.CountryScreen
import com.namaplay.app.screens.GenreResultsScreen
import com.namaplay.app.screens.PersonResultsScreen
import com.namaplay.app.screens.DiscoverScreen
import com.namaplay.app.screens.DownloadsScreen
import com.namaplay.app.screens.DiscoverTab
import com.namaplay.app.screens.FavoritesScreen
import com.namaplay.app.screens.HomeScreen
import com.namaplay.app.screens.LiveTvScreen
import com.namaplay.app.screens.MoviesScreen
import com.namaplay.app.screens.SearchScreen
import com.namaplay.app.screens.SeriesScreen
import com.namaplay.app.screens.SettingsScreen
import com.namaplay.app.screens.SingleMovieScreen
import com.namaplay.app.screens.SingleSeriesScreen
import com.namaplay.app.screens.SplashScreen
import com.namaplay.app.screens.settings.FollowedSeriesScreen
import com.namaplay.app.screens.settings.FontSettingsScreen
import com.namaplay.app.screens.settings.PlayerSettingsScreen
import com.namaplay.app.screens.settings.ServerSettingsScreen
import com.namaplay.app.screens.settings.ThemeSettingsScreen
import com.namaplay.app.ui.country.CountryViewModel
import com.namaplay.app.ui.movies.MoviesViewModel
import com.namaplay.app.ui.search.SearchViewModel
import com.namaplay.app.ui.series.SeriesViewModel
import com.namaplay.app.ui.theme.LocalSectionEnterRisePx
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.SectionEnterGate
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.tv.LiveTvViewModel
import com.namaplay.app.utils.BottomBarSettings
import com.namaplay.app.utils.DeviceUtils

/**
 * A back-stack entry is a stable focus key even when two details
 * have the same route pattern.
 *
 * Round 81, item 3 / round 83, items 3+4 — section-switch
 * visibility guard: exactly one section drawn, at full
 * opacity, on every frame of a bottom-bar switch. The
 * NavHost's AnimatedContent keeps the leaving destination
 * composed next to the arriving one for the transition frame
 * even with Enter/Exit None (rounds 65/78), and arriving
 * sections are transparent over the backdrop with translucent
 * glass cards, so the old page showed through for that frame
 * («صفحات کمی روی هم می‌افتند», still in v2.80.0) and the two
 * header pills double-drew; round 81 drew the leaving section
 * at alpha 0 keyed off [currentEntry]. Round 83's recording
 * shows the guard overshooting: [currentEntry]
 * (currentBackStackEntryAsState) updates before AnimatedContent
 * composes the entering destination, so rapid taps/scrubbing
 * produced near-black frames with only the bottom bar drawn —
 * the old section hidden before the new one existed. Each
 * destination now registers itself in [composedEntryIds]
 * while composed, and visibility is decided in the draw phase
 * (AppScreens.sectionDestinationVisible): leaving alpha 0 only
 * once the entering entry is actually composed, exactly one
 * (latest composed) section drawn until then. Still composed
 * either way (scroll/focus/saveState untouched); forward/pop
 * pairs are not instant cuts and keep their sequenced fades
 * with both legs drawn.
 */
@Composable
private fun TvDestination(
    entry: NavBackStackEntry,
    currentEntry: NavBackStackEntry?,
    sectionEnterGate: SectionEnterGate,
    composedEntryIds: SnapshotStateList<String>,
    content: @Composable () -> Unit
) {
    // Registration runs in the apply phase, before this
    // destination's first draw, so the draw-phase visibility
    // read below already sees the entering entry composed on
    // the swap frame — and does not see it in any earlier
    // frame, which is what keeps the leaving section drawn
    // (no blank flash) until the swap actually happens.
    DisposableEffect(entry.id) {
        if (entry.id !in composedEntryIds) composedEntryIds.add(entry.id)
        onDispose { composedEntryIds.remove(entry.id) }
    }
    // Round 82, item 2 / round 83, items 3+4: the entering
    // section's rise lives on this layer (see
    // SectionEnterGate) — rise ONLY, alpha exactly 1: round
    // 82's fade from 0.40 washed the whole entering section
    // grey/dim over the dark backdrop. Progress and the
    // composed registry are read in the draw phase, so the
    // animation invalidates only drawing — no recomposition
    // per frame — and the leaving destination is alpha 0 for
    // the whole enter once the entering one is composed:
    // zero overlap, zero dim, header drawn once.
    val risePx = with(LocalDensity.current) {
        NamaMotion.SectionEnterRiseDp.dp.toPx()
    }
    val currentEntryId = currentEntry?.id
    val currentRoute = currentEntry?.destination?.route
    // Round 84, item 1: this layer wraps the WHOLE destination,
    // header included, so the round-83 rise displaced the
    // header pill down by the full 6dp on every switch and
    // travelled it back up — the header shake/vibration in
    // Jason's recording (pill top edge y=52 resting, y=59 on
    // switch frames, 480-wide). The rise itself stays (round
    // 83's alpha-1 softening of the content), but the exact
    // offset this layer applies is published through
    // LocalSectionEnterRisePx and every section header
    // counter-translates by its negative
    // (Modifier.sectionRiseCounter), so the header's net
    // offset is 0 on every frame — pixel-stable across
    // sections, themes and languages, rapid taps and scrubbing
    // included, because both layers read the same gate
    // progress in the draw phase. One lambda, used by both
    // sides, so they can never disagree.
    val riseOffsetPx: () -> Float = {
        val visible = AppScreens.sectionDestinationVisible(
            entryId = entry.id,
            entryRoute = entry.destination.route,
            currentEntryId = currentEntryId,
            currentRoute = currentRoute,
            composedEntryIds = composedEntryIds
        )
        // Rise only on the entering (current) section:
        // a leaving section kept drawn for the frame
        // before the entering one composes never moves.
        if (visible && entry.id == currentEntryId)
            NamaMotion.sectionRiseOffsetPx(
                sectionEnterGate.progressFor(entry.id), risePx)
        else 0f
    }
    CompositionLocalProvider(
        LocalTvFocusEntry provides entry.id,
        LocalSectionEnterRisePx provides riseOffsetPx
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val visible = AppScreens.sectionDestinationVisible(
                    entryId = entry.id,
                    entryRoute = entry.destination.route,
                    currentEntryId = currentEntryId,
                    currentRoute = currentRoute,
                    composedEntryIds = composedEntryIds
                )
                alpha = when {
                    !visible -> 0f
                    entry.id == currentEntryId ->
                        NamaMotion.sectionEnterAlpha(
                            sectionEnterGate.progressFor(entry.id))
                    else -> 1f
                }
                translationY = riseOffsetPx()
                // Fade-through depth without alpha: the
                // entering section settles from 98.5% scale
                // along the rise (alpha stays exactly 1).
                val enterScale = if (visible &&
                    entry.id == currentEntryId
                ) NamaMotion.sectionEnterScale(
                    sectionEnterGate.progressFor(entry.id)
                ) else 1f
                scaleX = enterScale
                scaleY = enterScale
            }
        ) { content() }
    }
}

/**
 * Round 65 — NO overlap, NO header pulse (see Motion.kt for the
 * specs and the full reasoning). Round 64's fade-through still
 * had a crossover where both sections were visible at once,
 * and the two in-screen header pills crossfading read as the
 * header trembling on every section tap / bottom-bar scrub:
 *
 *  - Section switch (bottom-bar / sidebar tabs): INSTANT CUT,
 *    in all four transition slots. Tab navigation reaches the
 *    NavHost as a push in one direction and as a pop in the
 *    other (popUpTo(Home) returning from Explore/Favourites/
 *    Settings, the header logo's navigate Home), so the
 *    tab↔tab cut must live in enter/exit AND popEnter/popExit
 *    or half the switches would still fade. A cut has zero
 *    both-screens-visible frames and zero backdrop dip, the
 *    header pill swaps in place at alpha 1 (its position is
 *    pixel-identical on Home/Explore/Favourites — all pinned),
 *    and rapid taps/scrubs have nothing to stack or ghost
 *    (round-60 guards in BottomNavigation still prevent
 *    duplicate navigation). The disc glide in the bar is the
 *    motion feedback.
 *  - Forward to details/settings/search/settings sub-pages:
 *    fully sequenced fade-through — the old screen is gone in
 *    50ms ([NamaMotion.screenExit], no parallax), only then
 *    does the new one fade + rise 3% ([NamaMotion.screenEnter],
 *    delay = exit duration). Never both visible; total 170ms.
 *  - Back (pop): exact sequenced reverse, quicker — the top
 *    screen fades and sinks 3% in 80ms ([NamaMotion.popExit]),
 *    only then the screen underneath fades in
 *    ([NamaMotion.popEnter]). Total 160ms.
 *  - Splash → startup section (first in the user's bar order,
 *    Home by default): splash cuts out, the section fades in —
 *    no logo ghost over the arriving rows.
 *  - TV: section switches cut like the phone's; forward/pop
 *    keep the sequenced fades without rise/sink, so D-pad
 *    focus restore never chases a moving target. Reduced
 *    motion: instant cut everywhere.
 *
 * Round 66 (items 1+5) — Jason still saw a slight delay, rare
 * overlap and a header sparkle. Two residual causes:
 *  - The cut only applied tab↔tab. The bar is also overlaid on
 *    Search / the full lists / genre results, and tapping a tab
 *    from one of those (or opening/closing Search from Home) ran
 *    the sequenced fade: 50ms before the new section started,
 *    then fade+rise — the delay, and a frame where both screens
 *    could be faintly visible. Same-level now means any pair of
 *    section-level routes ([AppScreens.isInstantCut]).
 *  - ExitTransition.None leaves the leaving screen at alpha 1
 *    for the frame AnimatedContent keeps it composed while the
 *    new screen is already at alpha 1 on top of it. Through the
 *    glass styles' translucent surfaces (and around the cards)
 *    the old section showed through for that frame — the rare
 *    overlap — and the two identical header pills double-drew
 *    their border/shadow/glyphs: the sparkle. The leaving leg
 *    of a cut is now fadeOut(snap()): alpha 0 on the first
 *    frame, so the old screen can never be seen under the new
 *    one, however fast taps/scrubs arrive. Enter stays None
 *    (alpha 1 immediately, no dip). Reduced-motion and splash
 *    exits get the same snap fade for the same reason.
 *
 * Round 78 (item 4) — the round-66 reasoning above was wrong,
 * and Jason's recording proves it frame by frame: on a section
 * switch BOTH sections are fully visible at alpha 1 for exactly
 * one frame (e.g. the Settings "Server" card drawn over the
 * Favourites header pill, logo and discs readable through it),
 * then the arriving section alone at its resting shade. Two
 * stacked translucent glass layers are brighter than one, so
 * that single frame is the header dim/bright pulse that
 * survived rounds 65–77. A snap fade is still an animation:
 * AnimatedContent keeps the leaving destination composed
 * alongside the arriving one for the transition frame, and the
 * Animatable only reaches alpha 0 after that frame has drawn.
 * The codebase already knew this — Discover's tab content was
 * changed to a plain swap in round 66 for exactly this reason
 * (HomeScreen.kt) — but the NavHost cut kept the snap fade.
 * The leaving leg of a cut is therefore ExitTransition.None:
 * with neither leg animating there is no transition frame at
 * all and only the target destination is composed, the NavHost
 * equivalent of Discover's plain swap. (ExitTransition.None
 * only leaves the old screen under the new one when the ENTER
 * leg animates; a cut's enter leg is already None.) Splash
 * exit and reduced-motion exits get the same None: splash
 * cuts out and Home fades in over the background, no ghost
 * frame; reduced motion is a true instant cut everywhere.
 * Forward/pop sequenced fades are unchanged — their delay
 * sequencing already keeps the two screens from sharing a
 * frame, and the leaving leg there must stay composed while
 * it fades.
 *
 * Round 79 (item 2): Jason reports the header flash WORSE in
 * glass after the round-78 change, so the transition was
 * re-diagnosed layer by layer instead of retuned again. The
 * cut itself stays (Enter None + Exit None = instant, zero
 * overlap frames by construction), but it was never the whole
 * mechanism: the header pill body was still translucent
 * (surface @0.55), so ANY frame where two section headers
 * overlap, or the arriving header sits over different
 * content/backdrop, composites to a different — brighter/
 * whiter — shade, and the Neon backdrop glow pulse modulated
 * it continuously through the 45% showing through. Rounds
 * 67/68/77 made the discs, glyphs and drag backing opaque
 * composites; the pill body was the remaining translucent
 * layer. It now takes the same opaque resting shade
 * (MainSectionHeader), the title and Discover help button no
 * longer fade (no animated alpha on the header path), and
 * header geometry is identical across sections (slot anchors;
 * pinned at the same position on Home/Discover/Favourites).
 * With shade and geometry invariant per header instance, no
 * frame sequence of this cut can dim, brighten or shake the
 * header. Hoisting one header out of the NavHost was
 * considered and not done: Favourites' title and Discover's
 * help action are destination state, Settings/details have no
 * pill, and TV headers are part of the D-pad focus graph —
 * the invariant-instance fix removes the mechanism without
 * that plumbing risk.
 *
 * Round 81 (item 3): Jason still sees the pages slightly overlap
 * on bottom-bar switches in v2.80.0, so the round-78 assumption
 * (None/None = no transition frame, only the target composed)
 * does not hold for the NavHost's AnimatedContent: the leaving
 * destination stays composed beside the arriving one for the
 * transition frame, and through the arriving section's
 * transparent backdrop gaps and translucent glass cards the old
 * page is visible for that frame. The cut specs above are
 * unchanged; TvDestination now also draws the leaving section
 * at alpha 0 for exactly that frame (still composed, so state
 * and saveState are untouched), driven by the same
 * currentBackStackEntryAsState update that swaps the target.
 * Only the current section can ever be visible, however fast
 * taps or scrubbing arrive, and the header pill — opaque since
 * round 79 — is drawn exactly once. Forward/pop sequenced
 * fades are not instant cuts and are untouched.
 *
 * Round 82 (item 2): the bare cut read too fast/dry/flashy,
 * so the ENTERING section softened — fade from alpha 0.40 +
 * a small rise. Round 83 (items 3+4): Jason's screenshot/
 * recording reject the fade — the entering section starts
 * washed grey/dim over the dark backdrop, and the round-81
 * guard added near-black blank frames when it hid the
 * leaving section before the entering one composed. The
 * entering section now softens with the rise ONLY (alpha
 * exactly 1 every frame, SectionEnterGate on the
 * TvDestination layer), and the leaving section is alpha 0
 * only once the entering entry is composed (registry in
 * TvDestination), exactly one section drawn until then.
 * Everything the cut guaranteed is kept: NavHost enter/exit
 * stay None/None, zero overlap/ghosting, header pill drawn
 * exactly once at full opacity — no double-draw, no dim, no
 * blank frame, no shake. The gate arms synchronously in
 * composition so the swap frame already draws at the rise
 * start, and mid-flight switches (rapid taps, scrub hops)
 * continue from the current progress instead of jumping
 * back, so scrubbing cannot pulse. TV and reduced motion
 * keep the instant cut; forward/pop/splash are untouched.
 */
/** True when both ends are section-level routes (tabs, full
 * lists, Search, genre results) — a same-level switch that cuts. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isSectionSwitch(): Boolean =
    AppScreens.isInstantCut(
        initialState.destination.route, targetState.destination.route
    )

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enterFor(
    reducedMotion: Boolean, isTv: Boolean
): EnterTransition {
    if (reducedMotion || isSectionSwitch()) return EnterTransition.None
    if (initialState.destination.route == AppScreens.Splash.route) {
        return fadeIn(NamaMotion.fadeSpring())
    }
    // Forward: sequenced fade + slight rise, both legs on one
    // spec whose delay keeps it invisible until the old screen
    // has fully left. TV: fade only.
    return if (isTv) {
        fadeIn(NamaMotion.screenEnter())
    } else {
        fadeIn(NamaMotion.screenEnter()) +
            slideInVertically(NamaMotion.screenEnter()) {
                it * 3 / 100
            }
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exitFor(
    reducedMotion: Boolean
): ExitTransition {
    // Round 78 (item 4): a cut's leaving leg is NO transition,
    // never a snap fade. fadeOut(snap()) still runs an
    // animation, so AnimatedContent composed the leaving
    // section at alpha 1 alongside the arriving one for one
    // frame — the double-drawn glass header dim/bright in
    // Jason's recording. With enter also None, no transition
    // frame exists and only the target is composed.
    if (reducedMotion || isSectionSwitch()) return ExitTransition.None
    // Splash cuts out under the startup section's fade-in
    // (None, same reason: a snap fade ghosted the splash
    // under the arriving section for a frame);
    // every other leaving screen only fades, quickly, and
    // never moves — no parallax, so it cannot bleed over the
    // incoming screen.
    if (initialState.destination.route == AppScreens.Splash.route) {
        return ExitTransition.None
    }
    return fadeOut(NamaMotion.screenExit())
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnterFor(
    reducedMotion: Boolean
): EnterTransition {
    // Tab↔tab pops (returning Home via popUpTo, logo tap) cut
    // exactly like tab↔tab pushes — see the header comment.
    if (reducedMotion || isSectionSwitch()) return EnterTransition.None
    // Screen underneath: plain fade-in, delayed until the top
    // screen has fully left; it never moved on the way in, so
    // it does not move on the way back either. TV: same fade.
    return fadeIn(NamaMotion.popEnter())
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExitFor(
    reducedMotion: Boolean, isTv: Boolean
): ExitTransition {
    // Round 78 (item 4): cut = no exit transition at all (see
    // exitFor) — a snap fade double-drew both sections for one
    // frame, the header dim/bright pulse.
    if (reducedMotion || isSectionSwitch()) return ExitTransition.None
    // Exact reverse of the forward rise, quicker: fade + 3%
    // sink. TV: fade only.
    return if (isTv) {
        fadeOut(NamaMotion.popExit())
    } else {
        fadeOut(NamaMotion.popExit()) +
            slideOutVertically(NamaMotion.popExit()) { it * 3 / 100 }
    }
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    onThemeSettingsChanged: (ThemeSettings) -> Unit = {},
    onFontSettingsChanged: (FontSettings) -> Unit = {}
) {
    val context = LocalContext.current
    // ViewModels are shared across destinations so filtering and server failover survive Back.
    val moviesViewModel = viewModel<MoviesViewModel>()
    val seriesViewModel = viewModel<SeriesViewModel>()
    val searchViewModel = viewModel<SearchViewModel>()
    val countryViewModel = viewModel<CountryViewModel>()
    val liveTvViewModel = viewModel<LiveTvViewModel>()
    // Which Discover tab a Home SEE ALL link asked for. Hoisted here so the
    // tab survives the Home -> Discover navigation (no route argument).
    var discoverTab by remember { mutableStateOf(DiscoverTab.MOVIES) }

    // Round 130: a cast/crew card tap navigates to the dedicated
    // person-results destination below (same screen type as genre
    // results), never to Explore — the hoisted Explore view models
    // and the Discover tab are not touched by it.

    // Round 81, item 3 / round 83, items 3+4: the current entry
    // plus the composed-entry registry drive the leaving-
    // destination alpha guard in TvDestination (see there). It is
    // read here, above the NavHost, so a section switch recomposes
    // the destinations with the new current entry; the registry
    // keeps exactly one section drawn until the arriving section
    // is composed, then hides the leaving one.
    val currentEntry by navController.currentBackStackEntryAsState()

    val reducedMotion = rememberReducedMotion()
    val isTv = remember(context) { DeviceUtils.isTv(context) }

    // Round 82, item 2 / round 83, items 3+4: entering-section
    // rise gate (see SectionEnterGate; alpha always 1 since
    // round 83). onEntry runs synchronously here, above the
    // NavHost, in the same composition that swaps the
    // AnimatedContent target, so the arriving section's first
    // frame already draws at the rise start; the effect then
    // animates the progress to rest. A new entry cancels and
    // re-arms, continuing from the current progress.
    // composedEntryIds is the round-83 registry TvDestination
    // uses to hide the leaving section only once the entering
    // one is composed (no blank flash frame).
    val sectionEnterGate = remember { SectionEnterGate() }
    val composedEntryIds = remember { mutableStateListOf<String>() }
    sectionEnterGate.onEntry(
        key = currentEntry?.id,
        route = currentEntry?.destination?.route,
        enabled = !reducedMotion && !isTv,
        isSectionSwitch = AppScreens::isInstantCut
    )
    LaunchedEffect(currentEntry?.id) { sectionEnterGate.run() }

    // Round 74 (item 5): leaving Search clears it. The hoisted
    // SearchViewModel outlives the destination, so without this
    // the old query/results/filters greeted every return. One
    // destination listener covers every exit path at once —
    // system back, bottom-bar/sidebar switch, header logo — plus
    // the fresh-entry backstop for stack surgery that pops Search
    // unseen (see AppScreens.clearsSearchState; drill-ins to
    // details/country keep the state for the Back return, and
    // search history is never touched). The previous route is
    // seeded with the CURRENT destination, so a recreation
    // (rotation, language/theme change) while on Search is not
    // mistaken for leaving it.
    DisposableEffect(navController, searchViewModel) {
        var previousRoute = navController.currentDestination?.route
        val listener = androidx.navigation.NavController
            .OnDestinationChangedListener { _, destination, _ ->
                val route = destination.route
                if (AppScreens.clearsSearchState(previousRoute, route)) {
                    searchViewModel.clearSearchOnExit()
                }
                previousRoute = route
            }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    NavHost(
        navController = navController,
        startDestination = AppScreens.Splash.route,
        enterTransition = { enterFor(reducedMotion, isTv) },
        exitTransition = { exitFor(reducedMotion) },
        popEnterTransition = { popEnterFor(reducedMotion) },
        popExitTransition = { popExitFor(reducedMotion, isTv) }
    ) {
        composable(AppScreens.Splash.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            SplashScreen(onTimeout = {
                // One path for TV and phone: splash leaves the stack
                // atomically with the startup section's entry (the
                // old phone branch popped first, then navigated — a
                // second timeout or a recomposition in between could
                // navigate twice or land on an empty stack). Back
                // must never return to splash.
                // The startup section is the first section of the
                // user's bottom-bar / sidebar order (Home in the
                // default order): reordering another section to
                // the front opens the app on it, and it becomes
                // this session's navigation anchor (see
                // AppScreens.sectionNavigationPlan). The app-lock
                // overlay covers splash and landing alike, so a
                // locked launch still reveals nothing until unlock;
                // deep links queued during splash are consumed by
                // MainScreen only after this landing, as before.
                navController.navigate(
                    BottomBarSettings.startupRoute(context)
                ) {
                    popUpTo(AppScreens.Splash.route) { inclusive = true }
                    launchSingleTop = true
                }
            }, backgroundColor = MaterialTheme.colorScheme.background)
        } }
        composable(AppScreens.Home.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            HomeScreen(
                moviesViewModel = moviesViewModel,
                seriesViewModel = seriesViewModel,
                liveTvViewModel = liveTvViewModel,
                navController = navController,
                onSeeAll = { tab ->
                    discoverTab = tab
                    // Section navigation, not a plain push: when
                    // Discover is the startup section (first in
                    // the user's order) Home sits over it, and a
                    // plain push would stack a second Discover
                    // over Home — a multi-section stack a later
                    // tab switch could save and restore onto the
                    // wrong section. This lands on the Discover
                    // root with Home's state saved, exactly like
                    // tapping the Discover tab / rail item.
                    AppScreens.navigateToSection(
                        navController, AppScreens.Discover.route
                    )
                }
            )
        } }
        composable(AppScreens.Discover.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            DiscoverScreen(
                initialTab = discoverTab,
                onTabSelected = { discoverTab = it },
                moviesViewModel = moviesViewModel,
                seriesViewModel = seriesViewModel,
                liveTvViewModel = liveTvViewModel,
                navController = navController
            )
        } }
        composable(AppScreens.Movies.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            MoviesScreen(viewModel = moviesViewModel, navController = navController)
        } }
        composable(AppScreens.Series.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            SeriesScreen(viewModel = seriesViewModel, navController = navController)
        } }
        composable(AppScreens.Search.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            SearchScreen(viewModel = searchViewModel, navController = navController)
        } }
        composable(AppScreens.LiveTv.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            LiveTvScreen(viewModel = liveTvViewModel, navController = navController)
        } }
        composable(AppScreens.Downloads.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            DownloadsScreen(navController)
        } }
        composable(AppScreens.Settings.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            SettingsScreen(onThemeSettingsChanged, onFontSettingsChanged, navController)
        } }
        composable(AppScreens.Favorites.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            FavoritesScreen(navController)
        } }
        composable(AppScreens.ThemeSettings.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            ThemeSettingsScreen(navController, onThemeSettingsChanged)
        } }
        composable(AppScreens.PlayerSettings.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            PlayerSettingsScreen(navController)
        } }
        composable(AppScreens.ServerSettings.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            ServerSettingsScreen(navController)
        } }
        composable(AppScreens.FontSettings.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            FontSettingsScreen(navController, onFontSettingsChanged)
        } }
        composable(AppScreens.FollowedSeries.route) { entry -> TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
            FollowedSeriesScreen(navController)
        } }
        composable(AppScreens.SingleMovie.route,
            arguments = listOf(navArgument("movieId") { defaultValue = "0" })) { entry ->
            TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
                SingleMovieScreen(entry.arguments?.getString("movieId")?.toIntOrNull() ?: 0, navController)
            }
        }
        composable(AppScreens.SingleSeries.route,
            arguments = listOf(navArgument("seriesId") { defaultValue = "0" })) { entry ->
            TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
                SingleSeriesScreen(entry.arguments?.getString("seriesId")?.toIntOrNull() ?: 0, navController)
            }
        }
        composable(AppScreens.Country.route,
            arguments = listOf(navArgument("countryId") { defaultValue = "0" })) { entry ->
            TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
                CountryScreen(entry.arguments?.getString("countryId")?.toIntOrNull() ?: 0,
                    viewModel = countryViewModel, navController = navController)
            }
        }
        composable(AppScreens.GenreResults.route,
            arguments = listOf(navArgument("genreId") { defaultValue = "0" })) { entry ->
            TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
                GenreResultsScreen(
                    entry.arguments?.getString("genreId")?.toIntOrNull() ?: 0,
                    navController = navController
                )
            }
        }
        composable(AppScreens.PersonResults.route,
            arguments = listOf(
                navArgument("kind") { defaultValue = CreditKind.ACTOR.name },
                navArgument("isSeries") { defaultValue = "false" },
                navArgument("name") { defaultValue = "" }
            )) { entry ->
            TvDestination(entry, currentEntry, sectionEnterGate, composedEntryIds) {
                PersonResultsScreen(
                    name = entry.arguments?.getString("name").orEmpty(),
                    kind = runCatching {
                        CreditKind.valueOf(
                            entry.arguments?.getString("kind").orEmpty()
                        )
                    }.getOrDefault(CreditKind.ACTOR),
                    isSeries = entry.arguments?.getString("isSeries") == "true",
                    navController = navController
                )
            }
        }
    }
}
