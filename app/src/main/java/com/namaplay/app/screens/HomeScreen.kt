package com.namaplay.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.snapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.CompactPosterPlaceholder
import com.namaplay.app.components.ExploreTabOrder
import com.namaplay.app.components.ExploreTabOrderStore
import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.components.pinScrollPositionForReorder
import com.namaplay.app.components.HomePosterCard
import com.namaplay.app.components.PosterRowCardWidthPhone
import com.namaplay.app.components.PosterRowCardWidthTv
import com.namaplay.app.components.PosterFavoriteDialogs
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.data.model.favoriteKey
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.ScrollToTopButton
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.VerticalInsetRoundedShape
import com.namaplay.app.components.goldFocus
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.movies.MoviesViewModel
import com.namaplay.app.ui.series.SeriesViewModel
import com.namaplay.app.ui.theme.GlassCard
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.SmallCardCornerRadius
import com.namaplay.app.ui.theme.SmallCardShape
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.SectionEnterGate
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.theme.glassControlChipBorder
import com.namaplay.app.ui.theme.glassFilterChipColors
import com.namaplay.app.ui.theme.pressScale
import com.namaplay.app.ui.tv.LiveTvViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.HeaderOrderLogic
import com.namaplay.app.utils.StorageUtils
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.MoveEarlierIcon
import com.namaplay.app.components.MoveLaterIcon
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.ui.theme.AppDropdownMenu

/**
 * Discover tabs. Each tab hosts the existing full list screen (with its
 * genre and sort filters) — no list logic is duplicated here.
 */
enum class DiscoverTab { MOVIES, SERIES, LIVE_TV }

/** Posters shown per Home row (the full lists hold the rest). */
private const val HOME_ROW_COUNT = 10

/**
 * Home (Stremio-style landing section): search bar on top, Continue
 * Watching rows, Popular – Movie / Popular – Series rows and a Live TV row.
 * Every row has a SEE ALL link into Discover; tapping a poster opens the
 * same details screen as the full lists, and tapping the search bar opens
 * the full Search screen. The familiar NamaPlay theme and header are kept:
 * this is a layout/navigation restructure, not a rebrand.
 *
 * "Popular" is the existing default feed: the app has no separate popular
 * endpoint, so the rows show the first items of the Movies/Series lists in
 * their default (server-created) order, using the shared ViewModels — the
 * same data the full lists show first.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    moviesViewModel: MoviesViewModel = viewModel(),
    seriesViewModel: SeriesViewModel = viewModel(),
    liveTvViewModel: LiveTvViewModel = viewModel(),
    navController: NavController? = null,
    onSeeAll: (DiscoverTab) -> Unit = {}
) {
    val context = LocalContext.current
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val movies = moviesViewModel.movies
    val series = seriesViewModel.series
    val channels = liveTvViewModel.channels

    // The ViewModels also load in init; reload only if a list came back empty
    // (e.g. the first load failed while Home was already showing).
    LaunchedEffect(Unit) {
        if (moviesViewModel.movies.isEmpty()) moviesViewModel.loadMovies()
        if (seriesViewModel.series.isEmpty()) seriesViewModel.loadSeries()
    }

    // Round 9 — poster favourite long-press menu + heart on the Home rows.
    // Phone only: TV has no long-press gesture and the heart would be a
    // spurious focus stop inside every card, so TV passes no menu.
    val posterFavorites = rememberPosterFavorites()
    if (!isTv) PosterFavoriteDialogs(posterFavorites)

    val popularMovies = remember(movies) { movies.distinctBy { it.id }.take(HOME_ROW_COUNT) }
    val popularSeries = remember(series) { series.distinctBy { it.id }.take(HOME_ROW_COUNT) }
    val tvChannels = remember(channels) { channels.distinctBy { it.favoriteKey }.take(HOME_ROW_COUNT) }
    // Round 58, item 10: wider row cards (was 170/140dp).
    val posterWidth = if (isTv) PosterRowCardWidthTv else PosterRowCardWidthPhone
    val channelWidth = if (isTv) 200.dp else 170.dp

    // Round 25 — shared Home carousel geometry: every row snaps, so a
    // flung row settles on a card edge instead of stopping mid-card.
    // The 16dp side padding is unchanged, so the next card still
    // peeks at the row edge. Snap only affects fling gestures; TV
    // D-pad focus scrolling is untouched.
    // Round 59, item 4: gaps 10dp → 12dp, matching the Continue
    // Watching rows above (they were 12dp, these 10dp — two rhythms
    // on one screen), and the snap settle is now the shared spring
    // (NamaMotion.snapSpring via rememberRowSnapFling) instead of the
    // library default, so rows glide onto the edge with the same
    // feel as the banner pager. Round 62: cards appear instantly
    // (stagger deleted, Motion.kt); entranceIndex is now inert.
    val homeRowPadding = PaddingValues(horizontal = 16.dp)
    val homeRowSpacing = Arrangement.spacedBy(12.dp)
    val moviesRowState = rememberLazyListState()
    val seriesRowState = rememberLazyListState()
    val tvRowState = rememberLazyListState()
    val moviesRowFling = rememberRowSnapFling(moviesRowState)
    val seriesRowFling = rememberRowSnapFling(seriesRowState)
    val tvRowFling = rememberRowSnapFling(tvRowState)

    // Round 65 (item 3): the header pill is PINNED above the
    // scrolling content, exactly like Explore's and Favourites'.
    // It used to live inside this scroll column — the only
    // section header that scrolled away — so switching sections
    // from a scrolled Home made the pill jump between absent /
    // half-scrolled and its pinned position on the other
    // sections, and even unscrolled it was the one header whose
    // position depended on scroll state. Now all three section
    // headers sit at the identical pinned position and swap in
    // place on the section cut (AppNavigation). Everything below
    // the pill scrolls exactly as before.
    // Round 77, item 2: the scroll state is hoisted so the
    // scroll-to-top disc can overlay the section (Box below);
    // it hides itself on TV and when the setting is off.
    val homeScrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        MainSectionHeader(
            title = stringResource(R.string.app_name),
            navController = navController,
            actions = {
                // TV-only button (renders nothing on phones, like on the list screens).
                TvRefreshButton(onClick = {
                    moviesViewModel.refresh()
                    seriesViewModel.refresh()
                    liveTvViewModel.retry()
                })
            }
        )

        Column(
            modifier = Modifier.weight(1f).verticalScroll(homeScrollState)
        ) {
        // Search bar: a shortcut, not a field — tapping opens full Search.
        HomeSearchBar(navController = navController)

        // Continue Watching, movies then series. Each section hides itself
        // when it has nothing unfinished, and keeps its own long-press menu
        // (reuse, not a copy). When both have items there are two rows both
        // titled "Continue Watching" — the section has no header override.
        ContinueWatchingSection(type = "movie", navController = navController, header = "${stringResource(R.string.continue_watching)} — ${stringResource(R.string.movies)}")
        ContinueWatchingSection(type = "series", navController = navController, header = "${stringResource(R.string.continue_watching)} — ${stringResource(R.string.series)}")

        // Popular – Movie
        if (popularMovies.isNotEmpty() || moviesViewModel.isLoading ||
            moviesViewModel.errorMessage != null
        ) {
            HomeSectionHeader(
                title = stringResource(R.string.popular_movies),
                icon = Icons.Default.LocalMovies,
                focusKey = "home-see-all-movies",
                onSeeAll = { onSeeAll(DiscoverTab.MOVIES) }
            )
            when {
                popularMovies.isNotEmpty() -> {
                    LazyRow(
                        state = moviesRowState,
                        flingBehavior = moviesRowFling,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = homeRowPadding,
                        horizontalArrangement = homeRowSpacing
                    ) {
                        itemsIndexed(popularMovies, key = { _, it -> it.id }) { index, movie ->
                            Box(Modifier.width(posterWidth)) {
                                HomePosterCard(
                                    title = movie.title, image = movie.image,
                                    imdb = movie.imdb, year = movie.year,
                                    typeLabel = stringResource(R.string.card_movie),
                                    entranceIndex = index,
                                    favoriteMenu = if (isTv) null
                                        else posterFavorites.menuFor(movie),
                                    isFavorite = posterFavorites
                                        .isFavorite(movie),
                                    showBookmarkBadge = true,
                                    focusKey = "movie-${movie.id}",
                                    faTitle = movie.faTitle, countries = movie.country,
                                    onClick = {
                                        StorageUtils.saveMovieToFile(context, movie)
                                        navController?.navigate("single_movie/${movie.id}")
                                    })
                            }
                        }
                    }
                }
                moviesViewModel.isLoading -> {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = homeRowPadding,
                        horizontalArrangement = homeRowSpacing
                    ) {
                        items(3) {
                            CompactPosterPlaceholder(
                                Modifier.width(posterWidth),
                                innerPadding = 6.dp
                            )
                        }
                    }
                }
                else -> {
                    HomeRowError(
                        message = moviesViewModel.errorMessage,
                        onRetry = moviesViewModel::retry
                    )
                }
            }
        }

        // Popular – Series
        if (popularSeries.isNotEmpty() || seriesViewModel.isLoading ||
            seriesViewModel.errorMessage != null
        ) {
            HomeSectionHeader(
                title = stringResource(R.string.popular_series),
                icon = Icons.Default.Tv,
                focusKey = "home-see-all-series",
                onSeeAll = { onSeeAll(DiscoverTab.SERIES) }
            )
            when {
                popularSeries.isNotEmpty() -> {
                    LazyRow(
                        state = seriesRowState,
                        flingBehavior = seriesRowFling,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = homeRowPadding,
                        horizontalArrangement = homeRowSpacing
                    ) {
                        itemsIndexed(popularSeries, key = { _, it -> it.id }) { index, entry ->
                            Box(Modifier.width(posterWidth)) {
                                HomePosterCard(
                                    title = entry.title, image = entry.image,
                                    imdb = entry.imdb, year = entry.year,
                                    typeLabel = stringResource(R.string.card_series),
                                    entranceIndex = index,
                                    favoriteMenu = if (isTv) null
                                        else posterFavorites.menuFor(entry),
                                    isFavorite = posterFavorites
                                        .isFavorite(entry),
                                    showBookmarkBadge = true,
                                    focusKey = "series-${entry.id}",
                                    faTitle = entry.faTitle, countries = entry.country,
                                    onClick = {
                                        StorageUtils.saveSeriesToFile(context, entry)
                                        navController?.navigate("single_series/${entry.id}")
                                    })
                            }
                        }
                    }
                }
                seriesViewModel.isLoading -> {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = homeRowPadding,
                        horizontalArrangement = homeRowSpacing
                    ) {
                        items(3) {
                            CompactPosterPlaceholder(
                                Modifier.width(posterWidth),
                                innerPadding = 6.dp
                            )
                        }
                    }
                }
                else -> {
                    HomeRowError(
                        message = seriesViewModel.errorMessage,
                        onRetry = seriesViewModel::retry
                    )
                }
            }
        }

        // Live TV (default Persian playlist; same source as the full TV list).
        if (tvChannels.isNotEmpty() || liveTvViewModel.isLoading) {
            HomeSectionHeader(
                title = stringResource(R.string.live_tv),
                icon = Icons.Default.LiveTv,
                focusKey = "home-see-all-tv",
                onSeeAll = { onSeeAll(DiscoverTab.LIVE_TV) }
            )
            if (tvChannels.isNotEmpty()) {
                LazyRow(
                    state = tvRowState,
                    flingBehavior = tvRowFling,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = homeRowPadding,
                    horizontalArrangement = homeRowSpacing
                ) {
                    itemsIndexed(tvChannels, key = { _, it -> it.favoriteKey }) { index, channel ->
                        Box(Modifier.width(channelWidth)) {
                            ChannelCard(
                                channel = channel,
                                showCountryFlag = false,
                                isFavorite = liveTvViewModel.favoriteKeys.contains(channel.favoriteKey),
                                onToggleFavorite = { liveTvViewModel.toggleFavorite(channel) },
                                onClick = {
                                    VideoPlayerActivity.startLiveTv(
                                        context, channel.url,
                                        channel.userAgent, channel.referer,
                                        channelName = channel.name,
                                        channels = tvChannels,
                                        channelIndex = index
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp + bottomBarClearance()))
        }
    }
    ScrollToTopButton(homeScrollState)
    }
}

/**
 * Round 59, item 4 — Home row snap fling on the shared motion spring
 * (NamaMotion.snapSpring): the decay carries the fling's real
 * velocity and the spring settles the row onto a card edge with no
 * visible bounce, the same feel as the banner pager. Snap position
 * is the library default (start), exactly as rememberSnapFlingBehavior
 * behaved before — only the settle physics changed.
 */
@Composable
private fun rememberRowSnapFling(state: LazyListState): FlingBehavior {
    val decay = rememberSplineBasedDecay<Float>()
    return remember(state, decay) {
        snapFlingBehavior(
            snapLayoutInfoProvider = SnapLayoutInfoProvider(state),
            decayAnimationSpec = decay,
            snapAnimationSpec = NamaMotion.snapSpring()
        )
    }
}

/**
 * Round 105 follow-up: the Explore Movies / Series / TV tab
 * row collapses while scrolling down and restores on scroll
 * up / at the top, exactly like Downloads' tabs + search and
 * Favourites' tabs + chips (Jason asked for the same here).
 * Never collapsed on TV (D-pad focus may sit in the row) and
 * never mid drag-reorder (the row being dragged must stay).
 */
internal fun exploreTabsCollapsed(
    collapseStateCollapsed: Boolean,
    isTv: Boolean,
    draggingTab: Boolean
): Boolean = collapseStateCollapsed && !isTv && !draggingTab

/**
 * Discover: the full Movies / Series / Live TV lists behind one route, as
 * tabs. Each tab is the existing list screen (banner, Continue Watching,
 * genre chips, sort dropdown, pagination), so nothing reachable before is
 * lost — the lists moved here from the bottom bar. The route stays
 * "discover" while switching tabs, so the bottom bar keeps Discover
 * highlighted; [initialTab] is what a Home SEE ALL link asked for.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiscoverScreen(
    initialTab: DiscoverTab = DiscoverTab.MOVIES,
    onTabSelected: (DiscoverTab) -> Unit = {},
    moviesViewModel: MoviesViewModel = viewModel(),
    seriesViewModel: SeriesViewModel = viewModel(),
    liveTvViewModel: LiveTvViewModel = viewModel(),
    navController: NavController? = null
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    // Follow a SEE ALL request that arrives while this destination is alive.
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    // Screenshot 4 (round 32): the Movies / Series / Live TV chips sat
    // ABOVE the NamaPlay header pill, flush against the top edge. The
    // header pill is the app chrome and comes first on every other screen
    // (Home, the standalone lists), so on phones Discover renders one
    // shared header above the chips and the nested screens hide their own
    // (showHeader = false) — header, then chips, then the list. TV is
    // untouched: its pinned headers and D-pad focus graph stay as they
    // are, chips first as before. The header is pinned (the
    // nested list scrolls in the Box below); round 105
    // follow-up the chips collapse on scroll down and restore
    // on scroll up, like Downloads/Favourites — the header
    // pill itself never moves.
    // The Live TV VPN-help button lives in LiveTvScreen's own header on
    // its standalone route; hosted here the header is hoisted, so the
    // button lives in the hoisted header on the Live TV tab and opens the
    // dialog owned by LiveTvScreen.
    val context = LocalContext.current
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    var showLiveTvHelp by remember { mutableStateOf(false) }
    // Round 82, item 2 / round 83, items 3+4: Explore tab
    // switches soften like section switches (SectionEnterGate),
    // applied to the tab-content layer below only — the header
    // and chips stay at alpha 1 and never move. Round 83
    // removes the fade half: the arriving list drew washed
    // grey/dim at the fade's start alpha (Jason's Explore
    // screenshot — header full-bright, carousel/filters/cards
    // ~0.46x), so the content layer now rises only, alpha
    // exactly 1. Armed synchronously here so the arriving
    // list's first frame already draws at the rise start;
    // rapid tab taps continue from the current progress instead
    // of jumping back. TV / reduced motion keep the plain swap.
    val tabEnterGate = remember { SectionEnterGate() }
    val tabReducedMotion = rememberReducedMotion()
    tabEnterGate.onEntry(
        key = selectedTab.name,
        route = selectedTab.name,
        enabled = !isTv && !tabReducedMotion,
        isSectionSwitch = { _, _ -> true }
    )
    LaunchedEffect(selectedTab) { tabEnterGate.run() }
    val tabEnterRisePx = with(LocalDensity.current) {
        NamaMotion.SectionEnterRiseDp.dp.toPx()
    }

    // Round 56, item 6 — reorderable Explore tabs. The stored order
    // holds tab ids (ExploreTabOrder); sanitize() guarantees all
    // three tabs exactly once whatever was stored/restored. While a
    // phone drag is in flight the row renders dragTabOrder (release
    // persists it, cancel falls back to the stored order); on TV the
    // MENU / long-OK move menu persists immediately. Same pattern
    // and drag math as the round-48 filter pills.
    var tabOrder by remember {
        mutableStateOf(ExploreTabOrder.sanitize(ExploreTabOrderStore.load(context)))
    }
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragTabOrder by remember { mutableStateOf(tabOrder) }
    var tabDragOffsetX by remember { mutableFloatStateOf(0f) }
    val tabWidths = remember { mutableMapOf<String, Int>() }
    // Round 80, item 7: explicit state only so an edge swap can
    // pin the scroll position (DragReorderAnchor); the row still
    // never scrolls.
    val tabRowState = rememberLazyListState()
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tabSpacingPx = with(LocalDensity.current) { 8.dp.toPx() }

    // Round 105 follow-up: tab row collapses on scroll down,
    // restores on scroll up (same 48dp hysteresis as
    // Favourites/Downloads). The nested lists own their scroll
    // states, so Discover only OBSERVES their deltas through a
    // nested-scroll connection on the content Box below —
    // consuming nothing, so scrolling, flings and
    // pull-to-refresh are untouched. Position is synthetic
    // (accumulated travel): FavoritesHeaderLogic only needs
    // signed deltas + an at-top signal, and upward travel past
    // the threshold restores before the top is reached.
    // Switching tabs always restores the row.
    var tabsCollapse by remember {
        mutableStateOf(FavoritesHeaderLogic.CollapseState())
    }
    var tabsScrollPositionPx by remember { mutableFloatStateOf(0f) }
    val tabsCollapseThresholdPx = with(LocalDensity.current) {
        FavoritesHeaderLogic.COLLAPSE_THRESHOLD_DP.dp.toPx()
    }
    LaunchedEffect(selectedTab) {
        tabsCollapse = FavoritesHeaderLogic.CollapseState()
        tabsScrollPositionPx = 0f
    }
    val tabsCollapseConnection = remember(tabsCollapseThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y != 0f) {
                    // available.y < 0 while scrolling down
                    // through content (nested-scroll convention).
                    tabsScrollPositionPx =
                        (tabsScrollPositionPx - available.y)
                            .coerceAtLeast(0f)
                    tabsCollapse = FavoritesHeaderLogic.onScroll(
                        state = tabsCollapse,
                        positionPx = tabsScrollPositionPx,
                        atTop = tabsScrollPositionPx == 0f,
                        thresholdPx = tabsCollapseThresholdPx
                    )
                }
                return Offset.Zero
            }
        }
    }

    val visibleTabOrder = if (draggingTabId != null) dragTabOrder else tabOrder

    fun persistTabOrder(ids: List<String>) {
        val clean = ExploreTabOrder.sanitize(ids)
        tabOrder = clean
        ExploreTabOrderStore.save(context, clean)
    }

    Column(Modifier.fillMaxSize()) {
        if (!isTv) {
            MainSectionHeader(
                title = stringResource(R.string.app_name),
                navController = navController,
                // Round 65 (item 3): the Live TV help button is an
                // overlay action, not a row action — in the row it
                // shifted the language/theme icons 40dp sideways
                // whenever the تلویزیون tab was entered or left
                // (including leaving Explore for Home/Favourites),
                // part of the header tremble. In the overlay gap
                // it fades in place and nothing else moves.

            )
        }
        // Round 56, item 6: the tab chips render in the user's
        // stored order (visibleTabOrder) and are reorderable —
        // long-press drag on phones, MENU / long-OK
        // «انتقال به قبل/بعد» menu on TV (see DraggableDiscoverTab).
        // LazyRow (was Row) only so neighbours glide aside via
        // animateItem like the filter pills; scrolling is disabled
        // (three chips always fit) and the chips stay centred
        // (round 35), so arrangement and the D-pad focus graph
        // (tvFocusItem ids) are unchanged.
        // Round 105 follow-up: collapse/restore animation
        // identical to Downloads/Favourites (220ms expand +
        // fade, 220/180 shrink + fade; none under reduced
        // motion). The header pill above never moves.
        AnimatedVisibility(
            visible = !exploreTabsCollapsed(
                collapseStateCollapsed = tabsCollapse.collapsed,
                isTv = isTv,
                draggingTab = draggingTabId != null
            ),
            enter = if (tabReducedMotion) {
                EnterTransition.None
            } else {
                expandVertically(tween(220)) + fadeIn(tween(220))
            },
            exit = if (tabReducedMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(tween(220)) + fadeOut(tween(180))
            }
        ) {
        LazyRow(
            state = tabRowState,
            modifier = Modifier.fillMaxWidth()
                // Round 94, item 4: phone top padding 8dp → 0
                // (the hoisted header's 8dp bottom margin plus
                // the chip's own 8dp top inset already separate
                // the tab pills from the header: visible gap
                // 24dp → 16dp). Bottom padding and the 16dp
                // side padding are unchanged; TV keeps its
                // 8dp top padding (no hoisted header there).
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = HeaderOrderLogic
                        .exploreTabRowTopPaddingDp(isTv).dp,
                    bottom = 8.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            userScrollEnabled = false
        ) {
            items(visibleTabOrder, key = { it }) { tabId ->
                val tab = when (tabId) {
                    ExploreTabOrder.SERIES -> DiscoverTab.SERIES
                    ExploreTabOrder.LIVE_TV -> DiscoverTab.LIVE_TV
                    else -> DiscoverTab.MOVIES
                }
                val selected = tab == selectedTab
                val isDraggingTab = draggingTabId == tabId
                DraggableDiscoverTab(
                    isTv = isTv,
                    isDragging = isDraggingTab,
                    dragOffsetX = if (isDraggingTab) tabDragOffsetX else 0f,
                    canMoveEarlier = visibleTabOrder.indexOf(tabId) > 0,
                    canMoveLater = visibleTabOrder.indexOf(tabId) <
                        visibleTabOrder.lastIndex,
                    onMove = { delta ->
                        persistTabOrder(
                            FilterPillOrder.move(visibleTabOrder, tabId, delta)
                        )
                    },
                    onDragStart = {
                        dragTabOrder = tabOrder
                        tabDragOffsetX = 0f
                        draggingTabId = tabId
                    },
                    onDrag = { dragAmountX ->
                        val widths = dragTabOrder.map {
                            (tabWidths[it] ?: 0).toFloat()
                        }
                        val step = FilterPillOrder.chipStep(
                            ids = dragTabOrder,
                            draggedId = tabId,
                            offsetX = tabDragOffsetX + dragAmountX,
                            widths = widths,
                            spacing = tabSpacingPx,
                            isRtl = isRtlLayout
                        )
                        val orderChanged = step.ids != dragTabOrder
                        dragTabOrder = step.ids
                        tabDragOffsetX = step.offsetX
                        // Round 80, item 7: swapping the first tab
                        // must not let the LazyRow follow it and
                        // jump the centred row (DragReorderAnchor).
                        if (orderChanged) {
                            tabRowState.pinScrollPositionForReorder()
                        }
                    },
                    onDragEnd = {
                        persistTabOrder(dragTabOrder)
                        draggingTabId = null
                        tabDragOffsetX = 0f
                    },
                    onDragCancel = {
                        // visibleTabOrder falls back to the stored
                        // order once draggingTabId clears: revert.
                        draggingTabId = null
                        tabDragOffsetX = 0f
                        // Round 80, item 7: pin through the revert
                        // too (DragReorderAnchor).
                        tabRowState.pinScrollPositionForReorder()
                    },
                    onWidthMeasured = { tabWidths[tabId] = it },
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = if (isDraggingTab) null else NamaMotion.placementSpring(),
                        fadeOutSpec = null
                    )
                ) {
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedTab = tab
                            onTabSelected(tab)
                        },
                        label = {
                            Text(
                                stringResource(
                                    when (tab) {
                                        DiscoverTab.MOVIES -> R.string.movies
                                        DiscoverTab.SERIES -> R.string.series
                                        DiscoverTab.LIVE_TV -> R.string.live_tv
                                    }
                                ),
                                maxLines = 1
                            )
                        },
                        // Round 11 — no highlight fill in glass styles
                        // (see glassFilterChipColors); DEFAULT keeps
                        // the Material default exactly.
                        colors = glassFilterChipColors(),
                        border = glassControlChipBorder(selected),
                        // Round 69 (item 8): type icon on all three
                        // Explore tabs (فیلم‌ها/سریال‌ها/تلویزیون),
                        // selected state carried by the chip colours
                        // — same pattern as the round-68 genre tabs.
                        leadingIcon = {
                            Icon(
                                when (tab) {
                                    DiscoverTab.MOVIES -> Icons.Default.LocalMovies
                                    DiscoverTab.SERIES -> Icons.Default.Tv
                                    DiscoverTab.LIVE_TV -> Icons.Default.LiveTv
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .tvFocusItem("discover-tab-${tab.name}")
                            .tvBringIntoViewOnFocus()
                            .tvFocusBorder(SmallCardShape)
                    )
                }
            }
        }
        }
        // Round 65 (item 1): tab content INSTANT CUT — the same
        // language as the NavHost section switch (Motion.kt).
        // Round 66 (items 1+5): plain swap, no AnimatedContent
        // at all. Even with snap fades AnimatedContent keeps the
        // leaving list composed alongside the arriving one for
        // the transition frame; a plain when() composes exactly
        // one list, so overlap is impossible by construction and
        // the switch pays no transition machinery. Per-tab
        // rememberSaveable state (scroll, filters) is preserved
        // through the same SaveableStateHolder AnimatedContent
        // used internally, keyed by tab. The header and chips
        // above never move, the chip selection still animates,
        // and D-pad focus on TV never chases fading content.
        // Round 82 (item 2) / round 83 (items 3+4): the plain
        // swap stays (exactly one list composed, zero overlap);
        // only the arriving list softens — small rise ONLY on
        // this content layer via tabEnterGate, alpha exactly 1
        // (round 82's fade washed the list grey/dim), header
        // and chips untouched and still.
        val tabStateHolder = rememberSaveableStateHolder()
        Box(
            Modifier.weight(1f)
                // Round 105 follow-up: observe-only (phone);
                // TV never collapses the tab row.
                .then(
                    if (isTv) Modifier
                    else Modifier.nestedScroll(tabsCollapseConnection)
                )
                .graphicsLayer {
                alpha = NamaMotion.sectionEnterAlpha(
                    tabEnterGate.progressFor(selectedTab.name))
                translationY =
                    (1f - tabEnterGate.progressFor(selectedTab.name)) *
                        tabEnterRisePx
            }
        ) {
            tabStateHolder.SaveableStateProvider(selectedTab) {
                Box(Modifier.fillMaxSize()) {
                    when (selectedTab) {
                        DiscoverTab.MOVIES -> MoviesScreen(
                            viewModel = moviesViewModel, navController = navController,
                            showHeader = isTv
                        )
                        DiscoverTab.SERIES -> SeriesScreen(
                            viewModel = seriesViewModel, navController = navController,
                            showHeader = isTv
                        )
                        DiscoverTab.LIVE_TV -> LiveTvScreen(
                            viewModel = liveTvViewModel, navController = navController,
                            showHeader = isTv,
                            helpDialogOpen = showLiveTvHelp,
                            onHelpDialogDismiss = { showLiveTvHelp = false }
                        )
                    }
                }
            }
        }
    }
}

/** Tappable search shortcut at the top of Home; opens the full Search
 * screen. Same design as the Settings search bar: a 28dp pill with
 * the glass surface fill and an outlineVariant border (primary
 * while focused). */
@Composable
private fun HomeSearchBar(navController: NavController?) {
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(28.dp)
    GlassCard(
        onClick = { navController?.navigate(AppScreens.Search.route) },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(
                width = 1.dp,
                color = if (isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = shape
            )
            .tvFocusItem("home-search")
            .pressScale(interaction, pressedScale = 0.98f)
            .tvBringIntoViewOnFocus()
            .goldFocus(isFocused, shape, scaleOnFocus = false),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surface)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.search_placeholder),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Row title on the left, SEE ALL link on the right (Stremio-style).
 * Round 25: SEE ALL is a pill now (glass fill + the plain faint glass
 * border, no highlight — round 12 rules), so it reads as one tappable
 * control instead of loose text + chevron, and the header gets a little
 * more air (16dp top / 8dp bottom). The title itself is deliberately
 * unchanged (titleMedium, bold, primary): the Continue Watching headers
 * on this screen live in MoviesScreen.kt, out of scope for this round,
 * and two different header styles on one screen would look worse than
 * the current consistent one. */
@Composable
private fun HomeSectionHeader(
    title: String,
    // Round 69 (item 8): «فیلم‌ها»/«سریال‌ها»/«تلویزیون» heading
    // icon, same icons as the Explore tabs and round-68 content
    // types. Title style itself unchanged.
    icon: ImageVector,
    focusKey: String,
    onSeeAll: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onSeeAll != null) {
            val seeAllInteraction = remember { MutableInteractionSource() }
            TextButton(
                onClick = onSeeAll,
                interactionSource = seeAllInteraction,
                // Round 47 cleanup: background/border/focus ring and the
                // button's own shape/ripple are now all the same pill
                // (was 20dp drawn shapes around a full-pill button).
                shape = PillShape,
                // Round 135: text only, no frame/background
                // (Jason approved) on every home row.
                modifier = Modifier.tvFocusItem(focusKey)
                    .pressScale(seeAllInteraction)
                    .tvFocusBorder(PillShape),
                contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Text(
                    stringResource(R.string.see_all),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Small inline error + retry for a Home row whose first load failed. */
@Composable
private fun HomeRowError(message: String?, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            message ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Button(
            onClick = onRetry,
            shape = PillShape,
            modifier = Modifier.tvFocusItem("home-row-retry").tvFocusBorder(PillShape),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.retry))
        }
    }
}

/**
 * Round 56, item 6 — reorder wrapper for one Explore tab chip,
 * mirroring DraggableFilterPill (round 48): on phones a long press
 * picks the chip up (haptic, slight scale + shadow, follows the
 * finger via graphicsLayer) and neighbours swap as its centre
 * enters their slot ([FilterPillOrder.chipStep], RTL-aware). A
 * plain tap never starts the drag detector, so tapping still
 * switches tab. Release persists, cancel reverts — both in the
 * caller, which owns the order state.
 *
 * On TV there is no drag: MENU or long-OK on the focused chip opens
 * the same «انتقال به قبل/بعد» move menu the filter pills and
 * playlists use, moving the tab one step and persisting
 * immediately. The long-OK repeat and its KeyUp are consumed so
 * the tab never switches after the menu; a short OK still switches
 * as before.
 */
@Composable
private fun DraggableDiscoverTab(
    isTv: Boolean,
    isDragging: Boolean,
    dragOffsetX: Float,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onMove: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onWidthMeasured: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showMoveMenu by remember { mutableStateOf(false) }
    var tabHasFocus by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .onSizeChanged { onWidthMeasured(it.width) }
            // Above every neighbour (including one mid-glide via
            // animateItem), so the dragged chip travels ON TOP.
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationX = if (isDragging) dragOffsetX else 0f
                val scale = if (isDragging) 1.06f else 1f
                scaleX = scale
                scaleY = scale
                shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                // Round 57, item 7: the shadow outline is the
                // visible chip, not this wrapper box. A Material
                // FilterChip measures 48dp tall (minimum touch
                // target) but draws its 32dp pill centred in that
                // box, so a plain SmallCardShape cast the shadow
                // of the full 48dp slot — the taller dark frame
                // above/below the button in Jason's screenshot.
                // Inset by (48-32)/2 = 8dp top and bottom.
                shape = VerticalInsetRoundedShape(
                    verticalInset = 8.dp,
                    cornerRadius = SmallCardCornerRadius
                )
                clip = false
            }
            .onFocusChanged { tabHasFocus = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (!isTv) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val isOk = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                    code == android.view.KeyEvent.KEYCODE_ENTER
                if (event.type == KeyEventType.KeyUp && isOk && consumedLongPress) {
                    consumedLongPress = false
                    return@onPreviewKeyEvent true // Never switch tab after long OK.
                }
                if (!tabHasFocus) return@onPreviewKeyEvent false
                when {
                    code == android.view.KeyEvent.KEYCODE_MENU -> {
                        if (event.type == KeyEventType.KeyDown) showMoveMenu = true
                        true
                    }
                    isOk -> {
                        if (event.type == KeyEventType.KeyDown &&
                            event.nativeKeyEvent.repeatCount > 0) {
                            consumedLongPress = true
                            showMoveMenu = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .pointerInput(isTv) {
                // TV reorders from the MENU / long-OK menu above.
                if (isTv) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDragStart()
                    },
                    onDragCancel = onDragCancel,
                    onDragEnd = onDragEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x)
                    }
                )
            }
    ) {
        // Round 50 lesson: in glass styles the chip fill is
        // translucent, so while dragging an opaque matte backing
        // (scheme surface at full alpha — same hue, no highlight)
        // sits exactly behind the chip; the neighbour's label
        // cannot show through it. In DEFAULT the chip is already
        // opaque and the backing is never visible.
        // Round 57, item 7: "exactly behind the chip" needs the
        // 8dp vertical inset — this wrapper is the chip's 48dp
        // touch-target box while the drawn pill is 32dp centred
        // in it, so a plain matchParentSize backing painted an
        // opaque box 8dp taller than the button on both sides
        // (the extra frames in Jason's screenshot; the filter
        // pills never had this because their Card is exactly
        // pill-sized). Same inset as the shadow shape above.
        if (isDragging) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(vertical = 8.dp)
                    .background(
                        MaterialTheme.colorScheme.surface.copy(alpha = 1f),
                        SmallCardShape
                    )
            )
        }
        content()
        if (isTv) {
            AppDropdownMenu(
                expanded = showMoveMenu,
                onDismissRequest = { showMoveMenu = false }
            ) {
                if (canMoveEarlier) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_move_earlier)) },
                        leadingIcon = { MenuActionIcon(MoveEarlierIcon) },
                        modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                        onClick = {
                            showMoveMenu = false
                            onMove(-1)
                        }
                    )
                }
                if (canMoveLater) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_move_later)) },
                        leadingIcon = { MenuActionIcon(MoveLaterIcon) },
                        modifier = (if (canMoveEarlier) Modifier
                            else Modifier.tvDialogInitialFocus()).tvFocusBorder(),
                        onClick = {
                            showMoveMenu = false
                            onMove(1)
                        }
                    )
                }
            }
        }
    }
}
