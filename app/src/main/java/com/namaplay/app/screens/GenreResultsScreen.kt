package com.namaplay.app.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.PosterFavoriteDialogs
import com.namaplay.app.components.PosterFavoriteState
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.components.PosterListRow
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.GridColumnsToggle
import com.namaplay.app.components.ViewModeToggle
import com.namaplay.app.components.rememberGridColumns
import com.namaplay.app.components.rememberViewMode
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.utils.EXPLORE_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.glassControlChipBorder
import com.namaplay.app.ui.theme.sectionRiseCounter
import com.namaplay.app.ui.theme.glassFilterChipColors
import com.namaplay.app.ui.movies.MoviesViewModel
import com.namaplay.app.ui.series.SeriesViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreResultsScreen(
    genreId: Int,
    navController: NavController? = null
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val moviesViewModel: MoviesViewModel = viewModel()
    val seriesViewModel: SeriesViewModel = viewModel()

    var genreTitle by remember(genreId) { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(GenreResultsTab.MOVIES) }
    val (viewMode, onViewModeChange) = rememberViewMode()
    // Round 86 sweep: Genre results share Explore's 2/3 columns.
    val (gridColumns, onGridColumnsChange) = rememberGridColumns(
        section = GridSection.EXPLORE,
        sectionDefault = EXPLORE_DEFAULT_GRID_COLUMNS,
        wideColumns = DeviceUtils.getGridColumns(context)
    )
    // Round 49 (item 4): genre results had no long-press menu at all,
    // so a series here could not be followed (or favourited) without
    // opening it. Same shared poster menu as Search/Explore — favourite
    // toggle plus, for series, follow/unfollow. Phone only: on TV this
    // screen keeps no poster menu (follow is hidden on TV anyway).
    val isTv = DeviceUtils.isTv(context)
    val posterFavorites = rememberPosterFavorites()
    if (!isTv) PosterFavoriteDialogs(posterFavorites)

    // Both view models start loading with genre 0 in init; selectGenre
    // cancels that load and reloads filtered by this genre id. The title
    // comes from the same genre list, matched by id.
    LaunchedEffect(genreId) {
        // Round 85, item 1: «چینی ژاپنی» (37) is removed from the
        // UI entirely — a restored back-stack entry for it leaves
        // gracefully instead of showing its results/title.
        if (GenreTranslations.isHiddenGenreId(genreId)) {
            navController?.popBackStack()
            return@LaunchedEffect
        }
        moviesViewModel.selectGenre(genreId)
        seriesViewModel.selectGenre(genreId)
        try {
            val resolved = GenreRepository(context).getGenres()
                .find { it.id == genreId }
            if (resolved != null && GenreTranslations.isHiddenGenre(resolved)) {
                navController?.popBackStack()
                return@LaunchedEffect
            }
            genreTitle = resolved?.title
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            // Title stays null -> header falls back to "All Genres";
            // the movie/series lists still load (they do not need it).
        }
    }

    val displayTitle = genreTitle?.let { GenreTranslations.displayGenre(it, language) }
        ?: stringResource(R.string.genre_all)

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
                modifier = Modifier.tvFocusItem("genre-back", initial = true)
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
            Icon(
                imageVector = genreTitle?.let { genreChipIcon(it) }
                    ?: Icons.Default.MovieFilter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp).size(24.dp)
            )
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
                    .padding(start = 16.dp)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GenreResultsTab.values().forEach { tab ->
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
                            maxLines = 1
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
        }

        // Reset scroll position when switching tabs.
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
                    posterFavorites = if (isTv) null else posterFavorites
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
                    posterFavorites = if (isTv) null else posterFavorites
                )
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
    posterFavorites: PosterFavoriteState? = null
) {
    val context = LocalContext.current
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
                            favoriteMenu = posterFavorites?.let { favorites ->
                                item.movie?.let { favorites.menuFor(it) }
                                    ?: item.series?.let { favorites.menuFor(it) }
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
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, top = 16.dp, end = 16.dp,
                        bottom = 16.dp + bottomClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            favoriteMenu = posterFavorites?.let { favorites ->
                                item.movie?.let { favorites.menuFor(it) }
                                    ?: item.series?.let { favorites.menuFor(it) }
                            }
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
