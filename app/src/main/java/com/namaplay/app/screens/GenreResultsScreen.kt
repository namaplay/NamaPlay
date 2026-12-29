package com.namaplay.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.FullscreenImageViewer
import com.namaplay.app.components.PosterFavoriteDialogs
import com.namaplay.app.components.PosterFavoriteState
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.components.PosterListRow
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.GridColumnsToggle
import com.namaplay.app.components.ViewModeToggle
import com.namaplay.app.components.rememberGridColumns
import com.namaplay.app.components.rememberViewMode
import com.namaplay.app.components.PosterLayoutScroll
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.sortIcon
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Series
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.PersonPhotoRepository
import com.namaplay.app.data.repository.personPhotoDisplayUrl
import com.namaplay.app.data.repository.personPhotoLargerUrl
import com.namaplay.app.data.repository.personPhotoThumbnailUrl
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.utils.DownloadImageKind
import com.namaplay.app.utils.EXPLORE_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.navigation.CreditKind
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.personResultsFilters
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.glassControlChipBorder
import com.namaplay.app.ui.theme.sectionRiseCounter
import com.namaplay.app.ui.theme.glassFilterChipColors
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.movies.MoviesViewModel
import com.namaplay.app.ui.series.SeriesViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeTitleDigits
import com.namaplay.app.utils.ViewMode
import androidx.compose.material.icons.filled.MovieFilter
import com.namaplay.app.components.genreChipIcon
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.components.NoResultsMessage
import androidx.compose.material.icons.filled.ExpandMore

/**
 * Results for one genre, opened by tapping a genre chip on a movie or
 * series details page (round 9, e.g. "مستند" / Documentary).
 *
 * How it works:
 * - The route carries only the genre id (`genre/{genreId}`). The display
 *   title is resolved here from [GenreRepository] (the same `/api/genre/all`
 *   list the Explore filter uses) and translated with the existing
 *   [GenreTranslations] map, so no Persian title ever travels in the route
 *   and nothing needs URI-encoding.
 * - Filtering uses the genre id, never the title: both view models call
 *   the same repository calls the Explore filter uses —
 *   `MovieRepository.getMovieBatch(page, genreId, …)` and
 *   `SeriesRepository.getSeries(page, genreId, …)` — which pass the id to
 *   `/api/movie/by/filtres/{genreId}/…` and `/api/serie/by/filtres/…`.
 *   No new API was invented.
 * - The two view models are created here with `viewModel()`, so they are
 *   scoped to this destination's back-stack entry and isolated from the
 *   shared Movies/Series view models in [com.namaplay.app.navigation.AppNavigation]:
 *   opening a genre never changes the Explore filter state, and leaving
 *   the screen drops the genre state.
 * - Movies and series are separate tabs (FilterChips, same pattern as
 *   Discover), not one combined list: a combined list would interleave two
 *   independent paged feeds and could not page either one correctly.
 * - Tapping an item navigates to `single_movie/{id}` /
 *   `single_series/{id}`, exactly as MoviesScreen / SeriesScreen do —
 *   and, like them, it FIRST saves the full item with
 *   [StorageUtils.saveMovieToFile] / [StorageUtils.saveSeriesToFile].
 *   The details screens load ONLY from that file
 *   (SingleMovieScreen / SingleSeriesScreen call
 *   `loadMovieFromFile` / `loadSeriesFromFile`, no network fallback),
 *   so navigating without saving was the round-14 bug: every tap
 *   landed on "movie not found" / "series not found" unless the same
 *   id happened to have been saved by another screen earlier. The
 *   full [Movie]/[Series] is carried through [GenreResultItem] for
 *   this — the stripped display fields alone (no description, genres,
 *   sources, country, cover) would save a broken details page.
 * - Grid/list presentation reuses the shared [rememberViewMode] /
 *   [ViewModeToggle] / [PosterListRow] from the other poster screens, so
 *   the user's grid/list preference carries over.
 * - Round 24 — bottom clearance: the floating pill IS overlaid on this
 *   screen (round 66: GenreResults now declares showBottomBar = true
 *   honestly; before, it arrived through MainActivity's old fallback
 *   mapping of the unmatched `genre/{genreId}` route to Home), so
 *   LocalBottomBarVisible is true here (Oscar 2023 screenshot: the
 *   pill over the third poster row). The grid/list had only 16dp
 *   bottom padding + an 8dp trailing spacer, so the last row could
 *   never scroll clear of the 70dp pill. [GenreResultsContent] adds
 *   bottomBarClearance() (70dp while overlaid, 0.dp otherwise, e.g.
 *   TV) to the bottom content padding of both branches, exactly as
 *   the round-23 bar screens do.
 *
 * Not verified on a real device.
 *
 * Round 130 — the same dedicated filtered-grid screen type also
 * serves person results ([PersonResultsScreen]): tapping a
 * cast/crew card on a details page opens this screen with the
 * person's name as the title (back returns to the details page),
 * Movies/Series tabs BOTH filtered by that person (the tab
 * matching the details screen's type opens first), and ONE sort
 * chip beside the tabs in the same row (slice A; round 132 had
 * the five sort chips there, overflowing the row — now the one
 * chip shows the current sort and opens a menu with all five
 * full labels). It is NOT Explore: the view models are the same
 * fresh, destination-scoped pair, so Explore's filters and tab
 * are never touched. The sort (round 130, both variants) applies
 * one sort to both tabs through the view models' own
 * selectFilterType — the Explore sort set and labels, nothing
 * invented.
 */
@Composable
fun GenreResultsScreen(
    genreId: Int,
    navController: NavController? = null
) {
    FilteredResultsScreen(
        filter = ResultsFilter.Genre(genreId),
        initialTab = GenreResultsTab.MOVIES,
        navController = navController
    )
}

/**
 * Round 130 — one person's filmography, opened by tapping a
 * cast/crew card. Same screen as [GenreResultsScreen] (see the
 * file KDoc): [name] is the title in its original script, both
 * tabs filter by that person, [isSeries] only picks the opening
 * tab. A blank name (a restored entry without its argument)
 * leaves gracefully instead of showing an unfiltered catalogue.
 */
@Composable
fun PersonResultsScreen(
    name: String,
    kind: CreditKind,
    isSeries: Boolean,
    navController: NavController? = null
) {
    if (name.isBlank()) {
        LaunchedEffect(Unit) { navController?.popBackStack() }
        return
    }
    FilteredResultsScreen(
        filter = ResultsFilter.Person(name.trim(), kind),
        initialTab = if (isSeries) {
            GenreResultsTab.SERIES
        } else {
            GenreResultsTab.MOVIES
        },
        navController = navController
    )
}

/** What the shared results screen is filtered by. */
private sealed interface ResultsFilter {
    data class Genre(val genreId: Int) : ResultsFilter
    data class Person(val name: String, val kind: CreditKind) : ResultsFilter
}

/**
 * Round 134, item 8: the Movies / Series tabs + sort row
 * collapses while scrolling down and restores on scroll
 * up / at the top, exactly like Bookmarks' tabs + chips,
 * Downloads' tabs + search and Explore's tab row (Jason
 * asked for the same here, genre and person results
 * alike — this screen serves both). Never collapsed on
 * TV, where D-pad focus may sit in the row.
 */
internal fun resultsTabsCollapsed(
    collapseStateCollapsed: Boolean,
    isTv: Boolean
): Boolean = collapseStateCollapsed && !isTv

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilteredResultsScreen(
    filter: ResultsFilter,
    initialTab: GenreResultsTab,
    navController: NavController? = null
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val moviesViewModel: MoviesViewModel = viewModel()
    val seriesViewModel: SeriesViewModel = viewModel()

    var genreTitle by remember(filter) { mutableStateOf<String?>(null) }
    // Round 130: the person's round photo beside their name
    // in the header (same exact-match photo source as the
    // cast/crew cards); null until/if it resolves — the
    // Person icon is the fallback, never a fake face.
    var personPhotoUrl by remember(filter) {
        mutableStateOf<String?>(null)
    }
    // Round 132 (slice C): tapping the round header photo
    // (only when one resolved) opens it fullscreen in the
    // shared poster viewer; no photo = the Person icon stays
    // a plain, non-clickable fallback.
    var showPersonPhotoFullscreen by remember(filter) {
        mutableStateOf(false)
    }
    LaunchedEffect(filter) {
        if (filter is ResultsFilter.Person) {
            personPhotoUrl = PersonPhotoRepository
                .resolve(context, listOf(filter.name))[filter.name]
        }
    }
    var selectedTab by remember(filter) { mutableStateOf(initialTab) }
    var selectedSort by remember(filter) {
        mutableStateOf(FilterType.DEFAULT)
    }
    var showSortMenu by remember(filter) { mutableStateOf(false) }
    // The apply effect below reads the CURRENT sort, so a sort
    // tapped before the effect runs is not reset by it.
    val currentSort by rememberUpdatedState(selectedSort)
    val (viewMode, applyViewModeChange) = rememberViewMode()
    // Round 86 sweep: Genre results share Explore's 2/3 columns.
    val (gridColumns, applyGridColumnsChange) = rememberGridColumns(
        section = GridSection.EXPLORE,
        sectionDefault = EXPLORE_DEFAULT_GRID_COLUMNS,
        wideColumns = DeviceUtils.getGridColumns(context)
    )
    // Round 138, item 2: grid/list + 2/3 switches keep the first
    // visible item instead of jumping to the top (see
    // PosterLayoutScroll). Keyed by filter + tab so switching
    // either still starts at the top, as the key(selectedTab)
    // content reset always has; no header items precede the
    // posters here, in either layout.
    val layoutScroll = remember(filter, selectedTab) {
        PosterLayoutScroll(headerItems = 0)
    }
    val onViewModeChange: (ViewMode) -> Unit = { target ->
        layoutScroll.switchViewMode(viewMode, target, applyViewModeChange)
    }
    val onGridColumnsChange: (Int) -> Unit = { target ->
        layoutScroll.switchGridColumns(
            viewMode, gridColumns, target, applyGridColumnsChange)
    }
    layoutScroll.RestoreEffect(viewMode, gridColumns)
    // Round 49 (item 4): genre results had no long-press menu at all,
    // so a series here could not be followed (or favourited) without
    // opening it. Same shared poster menu as Search/Explore — favourite
    // toggle plus, for series, follow/unfollow. Phone only: on TV this
    // screen keeps no poster menu (follow is hidden on TV anyway).
    val isTv = DeviceUtils.isTv(context)
    val posterFavorites = rememberPosterFavorites()
    if (!isTv) PosterFavoriteDialogs(posterFavorites)

    // Round 134, item 8: tabs + sort row collapse on
    // scroll down, restore on scroll up / at the top
    // (same 48dp hysteresis as Bookmarks/Downloads/
    // Explore). The grid/list below owns its scroll
    // state, so this only OBSERVES deltas through a
    // nested-scroll connection on the content Box —
    // consuming nothing, so scrolling, flings and
    // pull-to-refresh are untouched. Position is
    // synthetic (accumulated travel): the logic only
    // needs signed deltas + an at-top signal, and upward
    // travel past the threshold restores before the top
    // is reached. Switching tab (or filter) always
    // restores the row.
    var tabsCollapse by remember(filter) {
        mutableStateOf(FavoritesHeaderLogic.CollapseState())
    }
    var tabsScrollPositionPx by remember(filter) {
        mutableFloatStateOf(0f)
    }
    val tabsCollapseThresholdPx = with(LocalDensity.current) {
        FavoritesHeaderLogic.COLLAPSE_THRESHOLD_DP.dp.toPx()
    }
    val tabsReducedMotion = rememberReducedMotion()
    LaunchedEffect(selectedTab) {
        tabsCollapse = FavoritesHeaderLogic.CollapseState()
        tabsScrollPositionPx = 0f
    }
    val tabsCollapseConnection = remember(
        tabsCollapseThresholdPx
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y != 0f) {
                    // available.y < 0 while scrolling down
                    // through content (nested-scroll
                    // convention).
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

    // Both view models start loading with genre 0 in init; selectGenre
    // cancels that load and reloads filtered by this genre id. The title
    // comes from the same genre list, matched by id.
    LaunchedEffect(filter) {
        when (filter) {
            is ResultsFilter.Genre -> {
                // Round 85, item 1: «چینی ژاپنی» (37) is removed
                // from the UI entirely — a restored back-stack
                // entry for it leaves gracefully instead of
                // showing its results/title.
                if (GenreTranslations.isHiddenGenreId(filter.genreId)) {
                    navController?.popBackStack()
                    return@LaunchedEffect
                }
                moviesViewModel.selectGenre(filter.genreId)
                seriesViewModel.selectGenre(filter.genreId)
                try {
                    val resolved = GenreRepository(context).getGenres()
                        .find { it.id == filter.genreId }
                    if (resolved != null &&
                        GenreTranslations.isHiddenGenre(resolved)
                    ) {
                        navController?.popBackStack()
                        return@LaunchedEffect
                    }
                    genreTitle = resolved?.title
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    // Title stays null -> header falls back to
                    // "All Genres"; the movie/series lists still
                    // load (they do not need it).
                }
            }
            is ResultsFilter.Person -> {
                // Both tabs filtered by exactly this person (the
                // name search behind the actor/director filter);
                // nothing else narrows the filmography.
                val filters = personResultsFilters(filter.name, filter.kind)
                    .copy(sort = currentSort)
                moviesViewModel.updateFilters(filters)
                seriesViewModel.updateFilters(filters)
            }
        }
    }

    // Display form only: a Persian-script person/genre name
    // localises its digits, a Latin name stays original; the
    // filter itself keeps matching on the raw name.
    val displayTitle = when (filter) {
        is ResultsFilter.Person -> filter.name.localizeTitleDigits(language)
        is ResultsFilter.Genre ->
            genreTitle?.let {
                GenreTranslations.displayGenre(it, language)
                    .localizeTitleDigits(language)
            } ?: stringResource(R.string.genre_all)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Round 84, item 1: header pixel-stable during
                // the section-enter rise, like the main pill.
                .sectionRiseCounter()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { navController?.popBackStack() },
                modifier = Modifier.tvFocusItem("results-back", initial = true)
                    .tvFocusBorder(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            // Round 69 (item 11): the genre/collection icon beside
            // its results title, same mapping as chips/filters.
            // Round 130: a person instead gets their round
            // photo beside the name (40dp circle, centre crop);
            // while it loads, when none resolves, or if the
            // image itself fails, the Person icon on a faint
            // circle stands in — same slot either way, so the
            // name never jumps.
            // Round 132 (slice C): the header shows the same
            // shared bounded thumbnail as the cast card (one
            // cached download, decode sized to the 40dp box),
            // and tapping it — only when a photo exists —
            // opens the fullscreen viewer below; with no
            // photo the icon circle is not clickable at all.
            if (filter is ResultsFilter.Person) {
                val density = LocalDensity.current
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme
                                .onSurfaceVariant.copy(alpha = 0.18f)
                        )
                        .then(
                            if (personPhotoUrl != null) {
                                Modifier
                                    .tvFocusItem("person-photo")
                                    .tvFocusBorder(CircleShape)
                                    .clickable(role = Role.Button) {
                                        showPersonPhotoFullscreen = true
                                    }
                            } else Modifier
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    personPhotoUrl?.let { photoUrl ->
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(personPhotoThumbnailUrl(photoUrl))
                                .size(
                                    with(density) {
                                        40.dp.roundToPx()
                                    },
                                    with(density) {
                                        40.dp.roundToPx()
                                    }
                                )
                                .memoryCachePolicy(
                                    CachePolicy.ENABLED
                                )
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(true)
                                .build(),
                            contentDescription = stringResource(
                                R.string.person_photo_of, filter.name.localizeTitleDigits(language)
                            ),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = genreTitle?.let { genreChipIcon(it) }
                        ?: Icons.Default.MovieFilter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp).size(24.dp)
                )
            }
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                // "Most Downloaded" was clipped to just "Most" (round
                // 16): one line at headlineSmall needs ~190dp but the
                // title slot between the back button and the view
                // toggle is only ~184dp wide at 360dp, and the default
                // overflow clips instead of ellipsising. Two lines at
                // titleLarge lets it wrap in full, and Ellipsis covers
                // longer titles like "Best of the Last 5 Months".
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (filter is ResultsFilter.Person) {
                            12.dp
                        } else {
                            16.dp
                        }
                    )
            )
            TvRefreshButton(onClick = {
                if (selectedTab == GenreResultsTab.MOVIES) moviesViewModel.refresh()
                else seriesViewModel.refresh()
            })
            if (viewMode == ViewMode.GRID) {
                GridColumnsToggle(current = gridColumns, onChange = onGridColumnsChange)
            }
            ViewModeToggle(current = viewMode, onChange = onViewModeChange)
        }

        // Round 132 (slice C): the person photo fullscreen —
        // the exact shared poster viewer (pinch zoom/pan,
        // double-tap, tap/swipe/Back/X to close, download /
        // copy-link / share), fed the larger variant only now
        // that the user asked for it. Person results only,
        // and only while a photo exists.
        if (filter is ResultsFilter.Person &&
            showPersonPhotoFullscreen
        ) {
            personPhotoUrl?.let { photoUrl ->
                FullscreenImageViewer(
                    // Round 137: bounded display quality like
                    // posters (500px / TVMaze medium), never
                    // the original; download/copy/share offer
                    // smaller vs higher quality with real
                    // probed sizes.
                    imageUrl = personPhotoDisplayUrl(photoUrl),
                    smallerImageUrl =
                        personPhotoThumbnailUrl(photoUrl),
                    largerImageUrl =
                        personPhotoLargerUrl(photoUrl),
                    title = filter.name,
                    onClose = { showPersonPhotoFullscreen = false },
                    // Round 132, item 4: download/share/copy
                    // text names تصویر دست‌اندرکاران, not poster.
                    kind = DownloadImageKind.CAST_CREW
                )
            }
        }

        // Slice A (Jason, person screen shot): the five sort
        // chips overflowed this row and were cut at the edge,
        // pushing the Movies/Series tabs out of sight. Now ONE
        // sort chip sits beside the tabs in the same row: it
        // shows the current sort's full label with its icon
        // and a dropdown arrow, and tapping it opens a menu
        // with all five sorts at their full labels (the
        // Explore sort set, labels and icons, one sort applied
        // to BOTH tabs through the view models' own
        // selectFilterType — server feed order for genre
        // results; the client-side search-result order for a
        // person, client-side as in Explore). Every chip keeps
        // its intrinsic width inside the LazyRow (no weight, no
        // fixed width) and every label — chip and menu alike —
        // is one non-wrapping line, so a label is never
        // truncated or ellipsised in fa/en at any font size:
        // at large font scales the row simply scrolls further
        // and the menu widens to its longest label.
        // Round 134, item 8: collapse/restore animation
        // identical to Bookmarks/Downloads/Explore (220ms
        // expand + fade, 220/180 shrink + fade; none under
        // reduced motion). The title header above never
        // moves.
        AnimatedVisibility(
            visible = !resultsTabsCollapsed(
                collapseStateCollapsed = tabsCollapse.collapsed,
                isTv = isTv
            ),
            enter = if (tabsReducedMotion) {
                EnterTransition.None
            } else {
                expandVertically(tween(220)) + fadeIn(tween(220))
            },
            exit = if (tabsReducedMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(tween(220)) + fadeOut(tween(180))
            }
        ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                GenreResultsTab.values().toList(),
                key = { "tab-${it.name}" }
            ) { tab ->
                val selected = tab == selectedTab
                FilterChip(
                    colors = glassFilterChipColors(),
                    // Round 77, item 1: shared matte chip border, like
                    // the Discover tabs (DEFAULT unchanged).
                    border = glassControlChipBorder(selected = selected),
                    selected = selected,
                    onClick = { selectedTab = tab },
                    label = {
                        Text(
                            stringResource(
                                when (tab) {
                                    GenreResultsTab.MOVIES -> R.string.movies
                                    GenreResultsTab.SERIES -> R.string.series
                                }
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    // Round 68: type icon on both tabs (selected state
                    // is carried by the chip colours).
                    leadingIcon = {
                        Icon(
                            when (tab) {
                                GenreResultsTab.MOVIES -> Icons.Default.LocalMovies
                                GenreResultsTab.SERIES -> Icons.Default.Tv
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .tvFocusItem("genre-tab-${tab.name}")
                        .tvFocusBorder(RoundedCornerShape(16.dp))
                )
            }
            // Slim divider so the two groups (type tabs vs sort)
            // stay readable inside the one row.
            item(key = "tabs-sort-divider") {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(
                            MaterialTheme.colorScheme
                                .onSurfaceVariant.copy(alpha = 0.35f)
                        )
                )
            }
            item(key = "results-sort") {
                // The ONE sort chip: highlighted only while a
                // non-default sort is active (the Downloads
                // status-button rule); the current sort stays
                // readable on the chip either way.
                val sortActive = selectedSort != FilterType.DEFAULT
                Box {
                    FilterChip(
                        colors = glassFilterChipColors(),
                        border = glassControlChipBorder(
                            selected = sortActive
                        ),
                        selected = sortActive,
                        onClick = { showSortMenu = true },
                        label = {
                            Text(
                                stringResource(
                                    when (selectedSort) {
                                        FilterType.DEFAULT ->
                                            R.string.sort_default
                                        FilterType.BY_YEAR ->
                                            R.string.sort_by_year
                                        FilterType.BY_IMDB ->
                                            R.string.sort_by_imdb
                                        FilterType.NEWEST ->
                                            R.string.sort_newest
                                        FilterType.OLDEST ->
                                            R.string.sort_oldest
                                    }
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = {
                            Icon(
                                sortIcon(selectedSort),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Default.ExpandMore,
                                contentDescription = stringResource(
                                    R.string.filters_sort_options
                                ),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .tvFocusItem("results-sort")
                            .tvFocusBorder(RoundedCornerShape(16.dp))
                    )
                    GlassDropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        listOf(
                            FilterType.DEFAULT to R.string.sort_default,
                            FilterType.BY_YEAR to R.string.sort_by_year,
                            FilterType.BY_IMDB to R.string.sort_by_imdb,
                            FilterType.NEWEST to R.string.sort_newest,
                            FilterType.OLDEST to R.string.sort_oldest
                        ).forEach { (sort, labelRes) ->
                            val selected = sort == selectedSort
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(labelRes),
                                        // Full label, never
                                        // truncated: the menu
                                        // widens to fit it.
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme
                                                .primary
                                        } else {
                                            MaterialTheme.colorScheme
                                                .onSurface
                                        }
                                    )
                                },
                                leadingIcon = {
                                    MenuActionIcon(
                                        sortIcon(sort),
                                        selected = selected
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme
                                                .colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                modifier = (if (selected) {
                                    Modifier.tvDialogInitialFocus()
                                } else Modifier).tvFocusBorder(),
                                onClick = {
                                    selectedSort = sort
                                    moviesViewModel
                                        .selectFilterType(sort)
                                    seriesViewModel
                                        .selectFilterType(sort)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        }

        // Reset scroll position when switching tabs.
        // Round 134, item 8: the content Box only observes
        // scroll deltas for the tabs + sort row collapse.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(tabsCollapseConnection)
        ) {
        key(selectedTab) {
            if (selectedTab == GenreResultsTab.MOVIES) {
                GenreResultsContent(
                    items = moviesViewModel.movies.map { movie ->
                        GenreResultItem(
                            id = movie.id, title = movie.title, image = movie.image,
                            imdb = movie.imdb, year = movie.year,
                            duration = movie.duration, isMovie = true,
                            faTitle = movie.faTitle, movie = movie
                        )
                    },
                    isLoading = moviesViewModel.isLoading,
                    isLoadingMore = moviesViewModel.isLoadingMore,
                    canLoadMore = moviesViewModel.canLoadMore,
                    needsManualLoadMore = moviesViewModel.needsManualLoadMore,
                    errorMessage = moviesViewModel.errorMessage,
                    viewMode = viewMode,
                    gridColumns = gridColumns,
                    onRefresh = moviesViewModel::refresh,
                    onLoadMore = moviesViewModel::loadMoreMovies,
                    onRetry = moviesViewModel::retry,
                    navController = navController,
                    posterFavorites = posterFavorites,
                    layoutScroll = layoutScroll
                )
            } else {
                GenreResultsContent(
                    items = seriesViewModel.series.map { series ->
                        GenreResultItem(
                            id = series.id, title = series.title, image = series.image,
                            imdb = series.imdb, year = series.year,
                            // A series' duration field is a season count,
                            // not a runtime (see CountryScreen).
                            duration = null, isMovie = false,
                            faTitle = series.faTitle, series = series
                        )
                    },
                    isLoading = seriesViewModel.isLoading,
                    isLoadingMore = seriesViewModel.isLoadingMore,
                    canLoadMore = seriesViewModel.canLoadMore,
                    needsManualLoadMore = seriesViewModel.needsManualLoadMore,
                    errorMessage = seriesViewModel.errorMessage,
                    viewMode = viewMode,
                    gridColumns = gridColumns,
                    onRefresh = seriesViewModel::refresh,
                    onLoadMore = seriesViewModel::loadMoreSeries,
                    onRetry = seriesViewModel::retry,
                    navController = navController,
                    posterFavorites = posterFavorites,
                    layoutScroll = layoutScroll
                )
            }
        }
        }
    }
}

private enum class GenreResultsTab { MOVIES, SERIES }

/** One row of either feed, so the grid/list code is written once.
 * The full [movie]/[series] is kept (only one is ever non-null) so a
 * tap can save it before navigating — see the file KDoc. */
private data class GenreResultItem(
    val id: Int,
    val title: String,
    val image: String,
    val imdb: Double,
    val year: Int,
    val duration: String?,
    val isMovie: Boolean,
    val faTitle: String?,
    val movie: Movie? = null,
    val series: Series? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenreResultsContent(
    items: List<GenreResultItem>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    needsManualLoadMore: Boolean,
    errorMessage: String?,
    viewMode: ViewMode,
    gridColumns: Int? = null,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    navController: NavController?,
    posterFavorites: PosterFavoriteState? = null,
    // Round 138, item 2: grid/list scroll holder from the screen.
    layoutScroll: PosterLayoutScroll = remember { PosterLayoutScroll(headerItems = 0) }
) {
    val context = LocalContext.current
    val isTv = DeviceUtils.isTv(context)
    // Round 24 — see the file KDoc: the pill is overlaid on this
    // screen (MainActivity falls back to Home for this route), so the
    // last row needs the same in-content clearance as the bar screens.
    val bottomClearance = bottomBarClearance()
    val onItemClick: (GenreResultItem) -> Unit = { item ->
        // Save FIRST, then navigate: the details screens load only from
        // this file (no network fallback). Without the save every tap
        // showed "movie/series not found" — the round-14 bug. This is
        // the same order MoviesScreen / SeriesScreen / SearchScreen /
        // CountryScreen / HomeScreen already use.
        if (item.isMovie) {
            item.movie?.let { StorageUtils.saveMovieToFile(context, it) }
            navController?.navigate("single_movie/${item.id}")
        } else {
            item.series?.let { StorageUtils.saveSeriesToFile(context, it) }
            navController?.navigate("single_series/${item.id}")
        }
    }

    // Round 138, item 2: the loading/error branch replaces the
    // grid/list; fresh results start at the top, as when the
    // lazy states lived inside those branches.
    val layoutReset = (isLoading || errorMessage != null) && items.isEmpty()
    LaunchedEffect(layoutReset) { if (layoutReset) layoutScroll.reset() }

    when {
        isLoading && items.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.loading_content),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
        errorMessage != null && items.isEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.tvFocusItem("genre-retry").tvFocusBorder(CircleShape)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null,
                        modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.retry))
                }
            }
        }
        viewMode == ViewMode.LIST -> {
            PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = layoutScroll.listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, top = 16.dp, end = 16.dp,
                        bottom = 16.dp + bottomClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    lazyItemsIndexed(items, key = { _, item ->
                        "${if (item.isMovie) "movie" else "series"}:${item.id}"
                    }) { index, item ->
                        PosterListRow(
                            title = item.title, image = item.image, imdb = item.imdb,
                            year = item.year, duration = item.duration,
                            typeLabel = stringResource(
                                if (item.isMovie) R.string.card_movie else R.string.card_series),
                            onClick = { onItemClick(item) },
                            faTitle = item.faTitle,
                            countries = item.movie?.country ?: item.series?.country
                                ?: emptyList(),
                            genres = item.movie?.genres ?: item.series?.genres
                                ?: emptyList(),
                            favoriteMenu = if (isTv) null else
                                posterFavorites?.let { favorites ->
                                    item.movie?.let { favorites.menuFor(it) }
                                        ?: item.series?.let {
                                            favorites.menuFor(it)
                                        }
                                },
                            isFavorite = posterFavorites?.let { favorites ->
                                item.movie?.let { favorites.isFavorite(it) }
                                    ?: item.series?.let {
                                        favorites.isFavorite(it)
                                    }
                            } ?: false,
                            showBookmarkBadge = true,
                            durationProbeSources = item.movie?.sources
                                ?: emptyList(),
                            durationProbeKey = item.movie?.let {
                                "movie:${it.id}"
                            }
                        )
                        if (canLoadMore && !needsManualLoadMore && index >= items.size - 3) {
                            LaunchedEffect(Unit) { onLoadMore() }
                        }
                    }
                    if (isLoadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    if (errorMessage != null) {
                        item {
                            GenreResultsErrorItem(errorMessage, onRetry)
                        }
                    }
                    if (errorMessage == null && !isLoading && !isLoadingMore &&
                        (items.isEmpty() || needsManualLoadMore)) {
                        item(key = "genre-next-batch") {
                            GenreResultsEmptyOrMore(
                                isEmpty = items.isEmpty(),
                                canLoadMore = canLoadMore,
                                onLoadMore = onLoadMore
                            )
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
        else -> {
            val columns = gridColumns ?: DeviceUtils.getGridColumns(LocalContext.current)
            PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = layoutScroll.gridState,
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, top = 16.dp, end = 16.dp,
                        bottom = 16.dp + bottomClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    // Round 128, item 7: 16dp grid row gap.
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    itemsIndexed(items, key = { _, item ->
                        "${if (item.isMovie) "movie" else "series"}:${item.id}"
                    }) { index, item ->
                        CompactPosterCard(
                            title = item.title, image = item.image, imdb = item.imdb,
                            year = item.year,
                            typeLabel = stringResource(
                                if (item.isMovie) R.string.card_movie else R.string.card_series),
                            onClick = { onItemClick(item) },
                            focusKey = "genre-${if (item.isMovie) "movie" else "series"}-${item.id}",
                            faTitle = item.faTitle,
                            countries = item.movie?.country ?: item.series?.country
                                ?: emptyList(),
                            favoriteMenu = if (isTv) null else
                                posterFavorites?.let { favorites ->
                                    item.movie?.let { favorites.menuFor(it) }
                                        ?: item.series?.let {
                                            favorites.menuFor(it)
                                        }
                                },
                            isFavorite = posterFavorites?.let { favorites ->
                                item.movie?.let { favorites.isFavorite(it) }
                                    ?: item.series?.let {
                                        favorites.isFavorite(it)
                                    }
                            } ?: false,
                            showBookmarkBadge = true
                        )
                        if (canLoadMore && !needsManualLoadMore && index >= items.size - 3) {
                            LaunchedEffect(Unit) { onLoadMore() }
                        }
                    }
                    if (isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    if (errorMessage != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            GenreResultsErrorItem(errorMessage, onRetry)
                        }
                    }
                    if (errorMessage == null && !isLoading && !isLoadingMore &&
                        (items.isEmpty() || needsManualLoadMore)) {
                        item(key = "genre-next-batch", span = { GridItemSpan(maxLineSpan) }) {
                            GenreResultsEmptyOrMore(
                                isEmpty = items.isEmpty(),
                                canLoadMore = canLoadMore,
                                onLoadMore = onLoadMore
                            )
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreResultsEmptyOrMore(
    isEmpty: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isEmpty) {
            NoResultsMessage(
                stringResource(R.string.no_results_found),
                color = MaterialTheme.colorScheme.onSurface
                )
        }
        if (canLoadMore) {
            Button(
                onClick = onLoadMore,
                modifier = Modifier.tvFocusItem("genre-next-batch").tvFocusBorder(CircleShape)
            ) {
                Icon(Icons.Default.ExpandMore, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.load_more_results))
            }
        }
    }
}

@Composable
private fun GenreResultsErrorItem(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.tvFocusItem("genre-load-more-retry").tvFocusBorder(CircleShape)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.retry))
        }
    }
}
