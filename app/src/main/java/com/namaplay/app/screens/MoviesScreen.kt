package com.namaplay.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import com.namaplay.app.ui.theme.GlassCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.res.stringResource
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.data.model.ConsolidatedPlayback
import com.namaplay.app.data.model.PlaybackMetadataHint
import com.namaplay.app.data.model.continueWatchingGroups
import com.namaplay.app.data.model.detailsSearchQueries
import com.namaplay.app.data.model.matchDetailsPoster
import com.namaplay.app.data.repository.SearchRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.namaplay.app.R
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.components.GenreFilterSection
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.PosterFavoriteDialogs
import com.namaplay.app.components.PosterFavoriteMenu
import com.namaplay.app.components.PosterFavoriteState
import com.namaplay.app.components.PosterListRow
import com.namaplay.app.components.GridColumnsToggle
import com.namaplay.app.components.ViewModeToggle
import com.namaplay.app.components.rememberGridColumns
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.components.rememberViewMode
import com.namaplay.app.components.rememberPosterLayoutScroll
import com.namaplay.app.components.ContinueWatchingCard
import com.namaplay.app.components.CompactPosterPlaceholder
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.ScrollToTopButton
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.ui.movies.MoviesViewModel
import com.namaplay.app.ui.home.HomeBannerViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.EXPLORE_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.ViewMode
import androidx.compose.material.icons.filled.PlayCircle
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.NoResultsMessage
import androidx.compose.material.icons.filled.ExpandMore

@Composable
fun MoviesScreen(
    viewModel: MoviesViewModel = viewModel(),
    navController: NavController? = null,
    // Screenshot 4 (round 32): Discover used to put its Movies / Series /
    // Live TV chips ABOVE this header pill, flush against the top edge.
    // Discover now renders one shared header above the chips and hides the
    // nested screens' own headers (phone only; TV keeps its pinned
    // headers). Standalone routes keep the default true.
    showHeader: Boolean = true
) {
    val bannerViewModel: HomeBannerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val movies = viewModel.movies
    val isLoading = viewModel.isLoading
    val isLoadingMore = viewModel.isLoadingMore
    val canLoadMore = viewModel.canLoadMore
    val needsManualLoadMore = viewModel.needsManualLoadMore
    val errorMessage = viewModel.errorMessage
    val genres = viewModel.genres

    LaunchedEffect(Unit) {
        if (movies.isEmpty()) {
            viewModel.loadMovies()
        }
    }
    
    val context = LocalContext.current
    // TV: the section bar is pinned; banner, filters and cards share the grid.
    if (DeviceUtils.isTv(LocalContext.current)) {
        val posterFavorites = rememberPosterFavorites()
        val sortFocus = remember { FocusRequester() }
        val headerFocus = remember { FocusRequester() }
        val displayMovies = movies.distinctBy { it.id }
        TvPosterGrid(
            screenKey = "movies", posters = displayMovies, key = { "movie:${it.id}" },
            headerDownFocus = sortFocus,
            pinnedHeader = {
                MainSectionHeader(logoFocusRequester = headerFocus,
                    title = stringResource(R.string.app_name),
                    navController = navController, actions = {
                        TvRefreshButton(onClick = { viewModel.refresh(); bannerViewModel.load() })
                    })
            },
            header = {
                HomeBanner(navController = navController, viewModel = bannerViewModel,
                    typeFilter = "movie")
                // Round 80, item 9: no Continue Watching row in Explore; Home keeps it.
                GenreFilterSection(
                    genres = genres, filters = viewModel.filters,
                    countries = viewModel.countries, isMovieScreen = true,
                    onFiltersChanged = viewModel::updateFilters,
                    sortFocusRequester = sortFocus,
                    headerFocusRequester = if (TV_PIN_HEADER) headerFocus else null)
            },
            card = { movie -> MovieItem(movie, onClick = {
                StorageUtils.saveMovieToFile(context, movie)
                navController?.navigate("single_movie/${movie.id}")
            }, isFavorite = posterFavorites.isFavorite(movie)) },
            empty = {
                when {
                    isLoading -> ModernCircularProgressIndicator()
                    errorMessage != null -> ErrorScreen(errorMessage, onRetry = viewModel::retry)
                    else -> NoResultsMessage(stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onBackground)
                }
            },
            footer = {
                if (isLoadingMore) ModernCircularProgressIndicator()
                if (errorMessage != null && displayMovies.isNotEmpty())
                    ErrorItem(errorMessage, onRetry = viewModel::retry)
                if (errorMessage == null && !isLoading && !isLoadingMore &&
                    (displayMovies.isEmpty() || needsManualLoadMore) && canLoadMore) {
                    Button(onClick = viewModel::loadMoreMovies,
                        modifier = Modifier.tvFocusItem("movies-next-batch")
                            .tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.ExpandMore, contentDescription = null,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.load_more_results))
                    }
                }
            },
            shouldLoadMore = { index -> canLoadMore && !needsManualLoadMore &&
                !isLoading && !isLoadingMore && index == displayMovies.lastIndex },
            onLoadMore = viewModel::loadMoreMovies
        )
        return
    }

    // Grid/list presentation, persisted for the Explore section
    // (round 59, item 1: shared by Movies/Series/Search/Country/
    // Genre, independent of Favourites). Phone path only; TV above.
    val (viewMode, applyViewModeChange) = rememberViewMode(GridSection.EXPLORE)
    // 2/3 grid column choice for Explore (default 3 here, the
    // pre-existing Explore look; wide screens keep getGridColumns).
    val (gridColumns, applyGridColumnsChange) = rememberGridColumns(
        section = GridSection.EXPLORE,
        sectionDefault = EXPLORE_DEFAULT_GRID_COLUMNS,
        wideColumns = DeviceUtils.getGridColumns(context)
    )

    // Round 138, item 2: grid/list + 2/3 switches keep the first
    // visible item instead of jumping to the top (see
    // PosterLayoutScroll). The holder sits above the grid/list
    // branch so neither lazy state is disposed by a toggle.
    val layoutScroll = rememberPosterLayoutScroll(headerItems = 1)
    val onViewModeChange: (ViewMode) -> Unit = { target ->
        layoutScroll.switchViewMode(viewMode, target, applyViewModeChange)
    }
    val onGridColumnsChange: (Int) -> Unit = { target ->
        layoutScroll.switchGridColumns(
            viewMode, gridColumns, target, applyGridColumnsChange)
    }
    layoutScroll.RestoreEffect(viewMode, gridColumns)
    // The loading/error branch replaces the grid/list; fresh
    // results start at the top, as when the lazy states lived
    // inside those branches and were disposed with them.
    val layoutReset = (isLoading || errorMessage != null) && movies.isEmpty()
    LaunchedEffect(layoutReset) { if (layoutReset) layoutScroll.reset() }

    // Round 9 — poster favourite long-press menu + heart (phone only; the
    // TV path returned above, so this state never exists on TV).
    val posterFavorites = rememberPosterFavorites()
    PosterFavoriteDialogs(posterFavorites)

    val phoneHeader: @Composable () -> Unit = {
        Column {
        if (showHeader) {
        MainSectionHeader(title = stringResource(R.string.app_name), navController = navController,
            actions = {
                TvRefreshButton(onClick = { viewModel.refresh(); bannerViewModel.load() })
            })
        }

        // Featured movies carousel: movie slides only (series live on SeriesScreen).
        HomeBanner(navController = navController, viewModel = bannerViewModel,
            typeFilter = "movie")

        // Round 80, item 9: no Continue Watching row in Explore; Home keeps it.

        // Genre filter section
        GenreFilterSection(
            genres = genres,
            filters = viewModel.filters,
            countries = viewModel.countries,
            isMovieScreen = true,
            onFiltersChanged = viewModel::updateFilters,
            // Round 137: grid/list + columns opposite the
            // «فیلترها» heading, same row (was a row below the
            // filter pills).
            headerTrailing = {
                if (viewMode == ViewMode.GRID) {
                    GridColumnsToggle(
                        current = gridColumns,
                        onChange = onGridColumnsChange
                    )
                }
                ViewModeToggle(
                    current = viewMode,
                    onChange = onViewModeChange
                )
            }
        )


        }
    }
    when {
            isLoading && movies.isEmpty() -> {
                // Show modern loading animation when initial movies are loading
                LoadingScreen(header = phoneHeader, columns = gridColumns)
            }
            errorMessage != null && movies.isEmpty() -> {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    phoneHeader()
                ErrorScreen(
                    errorMessage = errorMessage,
                    onRetry = { viewModel.retry() }
                )
                // Round 23 — same scroll clearance as the grids below: the
                // footer band is gone, so the error content must still
                // scroll clear of the floating pill on bar screens.
                Spacer(Modifier.height(bottomBarClearance()))
                }
            }
            else -> {
                if (viewMode == ViewMode.LIST) {
                    MovieList(
                        header = phoneHeader,
                        movies = movies,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        canLoadMore = canLoadMore,
                        needsManualLoadMore = needsManualLoadMore,
                        errorMessage = errorMessage,
                        onRetry = { viewModel.retry() },
                        onRefresh = { viewModel.refresh(); bannerViewModel.load() },
                        onLoadMore = { viewModel.loadMoreMovies() },
                        navController = navController,
                        posterFavorites = posterFavorites,
                        listState = layoutScroll.listState
                    )
                } else {
                    MovieGrid(
                        columns = gridColumns,
                        header = phoneHeader,
                        movies = movies,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        canLoadMore = canLoadMore,
                        needsManualLoadMore = needsManualLoadMore,
                        errorMessage = errorMessage,
                        onRetry = { viewModel.retry() },
                        onRefresh = { viewModel.refresh(); bannerViewModel.load() },
                        onLoadMore = { viewModel.loadMoreMovies() },
                        navController = navController,
                        posterFavorites = posterFavorites,
                        gridState = layoutScroll.gridState
                    )
                }
            }
        }
}

@Composable
fun LoadingScreen(header: @Composable () -> Unit = {}, columns: Int? = null) {
    // Round 58, item 9: shimmer grid matches the chosen column count.
    val columns = columns ?: DeviceUtils.getGridColumns(LocalContext.current)
    LazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
        // Round 23 — the pill clearance lives in the scroll content now
        // (the MainActivity viewport clip that made the footer band is
        // gone): the shimmer grid scrolls under the pill, and its last
        // row still clears it on bar screens.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
            bottom = 16.dp + bottomBarClearance()),
        // Round 58, item 10: 10dp gaps (was 12) — slightly wider cells.
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        item(key = "loading-title", span = { GridItemSpan(maxLineSpan) }) {
            Text(stringResource(R.string.loading_movies), style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp),
                fontWeight = FontWeight.Bold)
        }
        items(6) { ShimmerMovieItem() }
    }
}

@Composable
fun ShimmerMovieItem() { CompactPosterPlaceholder() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieGrid(
    columns: Int? = null,
    movies: List<Movie>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    needsManualLoadMore: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    navController: NavController? = null,
    header: @Composable () -> Unit = {},
    posterFavorites: PosterFavoriteState? = null,
    // Round 138, item 2: hoisted above the grid/list branch by
    // the screen (PosterLayoutScroll) so a toggle keeps scroll.
    gridState: LazyGridState = rememberLazyGridState()
) {
    val moviesList = movies.distinctBy { it.id }
    val context = LocalContext.current
    
    // Round 58, item 9: shared 2/3 choice from the screen (null keeps
    // the device default for any other caller).
    val columns = columns ?: DeviceUtils.getGridColumns(LocalContext.current)
    // Round 77, item 2: scroll-to-top disc overlay reads gridState.
    PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        // Round 23 — bottom clearance for the floating pill, inside the
        // scroll content (see LoadingScreen above).
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
            bottom = 16.dp + bottomBarClearance()),
        // Round 58, item 10: 10dp gaps (was 12) — slightly wider cells.
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        itemsIndexed(moviesList, key = { _, movie -> movie.id }) { index, movie ->
            MovieItem(
                movie = movie,
                favoriteMenu = posterFavorites?.menuFor(movie),
                onClick = {
                    // Save movie to storage
                    StorageUtils.saveMovieToFile(context, movie)
                    // Navigate to single movie screen
                    navController?.navigate("single_movie/${movie.id}")
                }
            )
            
            // Load more when we're near the end of the list
            if (canLoadMore && !needsManualLoadMore && index >= moviesList.size - 3) {
                LaunchedEffect(Unit) { onLoadMore() }
            }
        }
        
        if (isLoadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Modern animated loading indicator
                    ModernCircularProgressIndicator()
                }
            }
        }
        
        if (errorMessage != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ErrorItem(errorMessage = errorMessage, onRetry = onRetry)
            }
        }
        // Five raw pages may all be promotions. Let the user fetch the next
        // bounded batch; never mistake that for the end of the catalogue.
        if (errorMessage == null && !isLoading && !isLoadingMore &&
            (moviesList.isEmpty() || needsManualLoadMore)) {
            item(key = "movies-next-batch", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (moviesList.isEmpty()) NoResultsMessage(stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onSurface)
                    if (canLoadMore) Button(onClick = onLoadMore,
                        modifier = Modifier.tvFocusItem("movies-next-batch").tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.ExpandMore, contentDescription = null,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.load_more_results))
                    }
                }
            }
        }

        // Add a small spacer at the bottom to avoid excessive padding
        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
    ScrollToTopButton(gridState)
    }
}

/**
 * List presentation of the same movies [MovieGrid] shows: same items, same
 * onClick navigation and same paging/loading behaviour, only the layout
 * differs (a [LazyColumn] of [PosterListRow] instead of a poster grid).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieList(
    movies: List<Movie>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    needsManualLoadMore: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    navController: NavController? = null,
    header: @Composable () -> Unit = {},
    posterFavorites: PosterFavoriteState? = null,
    // Round 138, item 2: see MovieGrid.
    listState: LazyListState = rememberLazyListState()
) {
    val moviesList = movies.distinctBy { it.id }
    val context = LocalContext.current

    PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Round 23 — bottom clearance for the floating pill, inside
            // the scroll content (see MovieGrid above).
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
                bottom = 16.dp + bottomBarClearance()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") { header() }
            lazyItemsIndexed(moviesList, key = { _, movie -> movie.id }) { index, movie ->
                PosterListRow(
                    title = movie.title, image = movie.image, imdb = movie.imdb,
                    year = movie.year, duration = movie.duration,
                    typeLabel = stringResource(R.string.card_movie),
                    onClick = {
                        StorageUtils.saveMovieToFile(context, movie)
                        navController?.navigate("single_movie/${movie.id}")
                    },
                    faTitle = movie.faTitle, countries = movie.country,
                    genres = movie.genres,
                    favoriteMenu = posterFavorites?.menuFor(movie),
                    showBookmarkBadge = true,
                    durationProbeSources = movie.sources,
                    durationProbeKey = "movie:${movie.id}"
                )

                // Load more when we're near the end of the list
                if (canLoadMore && !needsManualLoadMore && index >= moviesList.size - 3) {
                    LaunchedEffect(Unit) { onLoadMore() }
                }
            }

            if (isLoadingMore) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ModernCircularProgressIndicator()
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    ErrorItem(errorMessage = errorMessage, onRetry = onRetry)
                }
            }
            // Five raw pages may all be promotions. Let the user fetch the next
            // bounded batch; never mistake that for the end of the catalogue.
            if (errorMessage == null && !isLoading && !isLoadingMore &&
                (moviesList.isEmpty() || needsManualLoadMore)) {
                item(key = "movies-next-batch") {
                    Column(Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        if (moviesList.isEmpty()) NoResultsMessage(stringResource(R.string.no_results_found),
                            color = MaterialTheme.colorScheme.onSurface)
                        if (canLoadMore) Button(onClick = onLoadMore,
                            modifier = Modifier.tvFocusItem("movies-next-batch").tvFocusBorder(CircleShape)) {
                            Icon(Icons.Default.ExpandMore, contentDescription = null,
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.load_more_results))
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        ScrollToTopButton(listState)
    }
}

@Composable
fun ModernCircularProgressIndicator() {
    val transition = rememberInfiniteTransition(label = "progress")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1000,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        ), label = "progress_anim"
    )
    
    // Add rotation animation for a more dynamic effect
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 2000,
                easing = androidx.compose.animation.core.LinearEasing
            )
        ), label = "rotation_anim"
    )
    
    CircularProgressIndicator(
        progress = progress,
        modifier = Modifier
            .size(48.dp)
            .rotate(rotation), // Add rotation
        strokeWidth = 4.dp,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun MovieItem(
    movie: Movie,
    onClick: () -> Unit,
    favoriteMenu: PosterFavoriteMenu? = null,
    isFavorite: Boolean = false
) {
    CompactPosterCard(
        title = movie.title, image = movie.image, imdb = movie.imdb,
        year = movie.year, typeLabel = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.card_movie),
        onClick = onClick, focusKey = "movie-${movie.id}", faTitle = movie.faTitle,
        favoriteMenu = favoriteMenu, countries = movie.country,
        isFavorite = isFavorite,
        showBookmarkBadge = true
    )
}

@Composable
fun ErrorScreen(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.failed_load_movies),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        Button(
            onClick = onRetry,
            modifier = Modifier.tvFocusItem("movies-retry").padding(top = 8.dp).tvFocusBorder(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(com.namaplay.app.R.string.retry))
        }
    }
}

@Composable
fun ErrorItem(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.failed_load_more_movies),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Button(
                onClick = onRetry,
                modifier = Modifier.tvFocusItem("movies-load-more-retry").tvFocusBorder(CircleShape),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onErrorContainer,
                    contentColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(com.namaplay.app.R.string.retry))
            }
        }
    }
}
/**
 * Continue Watching: unfinished playback for one catalogue type (one card
 * per series since round 79, item 7). Round 80, item 9: shown on Home
 * only — Explore Movies/Series no longer embed it. Round 80, items
 * 3/4/5 standard taps: poster opens details, the ادامهٔ پخش pill
 * resumes directly through the existing history path
 * (VideoPlayerActivity.startFromHistory), which also restores position;
 * long-press (touch) — or MENU / long OK on TV — opens the menu with
 * "Remove from Continue Watching" (per-episode delete choice) and
 * "Open details". The card itself is
 * [com.namaplay.app.components.ContinueWatchingCard]: the long-press
 * lives on the card's own combinedClickable, never on a wrapper around
 * a clickable card (that is what silently broke it in round 2 — see
 * the card's KDoc for the root cause).
 */
@Composable
fun ContinueWatchingSection(type: String, navController: NavController? = null, header: String? = null) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var records by remember(type) { mutableStateOf(unfinishedPlayback(context, type)) }

    // The player is a separate Activity: refresh when it closes, not just on first open.
    DisposableEffect(owner, context, type) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) records = unfinishedPlayback(context, type)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    // Existing records saved before year capture heal locally
    // on read (sibling/bookmark/followed/details cache — see
    // StorageUtils). A title known nowhere locally still has
    // no year beside its country; look it up in the catalogue
    // by title, match by id + type exactly as the details
    // screens do, and persist the healed year/countries
    // without touching position or order — no replay. Keyed
    // by the missing ids, so a title the catalogue cannot
    // find is not re-searched on every resume; failure
    // (offline/server down) leaves the card as it was.
    val missingYearIds = records
        .filter { it.representative.year <= 0 }
        .map { it.representative.contentId }
    LaunchedEffect(type, missingYearIds) {
        if (missingYearIds.isEmpty()) return@LaunchedEffect
        val missing = records
            .map { it.representative }
            .filter { it.year <= 0 }
        val hints = withContext(Dispatchers.IO) {
            val found = mutableListOf<PlaybackMetadataHint>()
            for (entry in missing) {
                for (query in detailsSearchQueries(
                    entry.title, entry.faTitle
                )) {
                    val poster = try {
                        matchDetailsPoster(
                            SearchRepository(context)
                                .search(query).posters,
                            entry.contentId, entry.type
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    } ?: continue
                    if (poster.year > 0 || poster.country.isNotEmpty()) {
                        // Re-seed the details cache too, like
                        // the details screens' own refresh.
                        if (entry.type == "movie") {
                            StorageUtils.saveMovieToFile(
                                context, poster.toMovie()
                            )
                        } else {
                            StorageUtils.saveSeriesToFile(
                                context, poster.toSeries()
                            )
                        }
                        found += PlaybackMetadataHint(
                            type = entry.type,
                            contentId = entry.contentId,
                            faTitle = poster.faTitle,
                            year = poster.year,
                            countries = poster.country
                        )
                    }
                    break
                }
            }
            found
        }
        if (hints.isNotEmpty() &&
            StorageUtils.applyPlaybackMetadataHints(context, hints)
        ) {
            records = unfinishedPlayback(context, type)
        }
    }

    if (records.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        // Round 69 (item 8 sweep): Continue Watching heading icon.
        SectionHeading(
            text = header ?: stringResource(R.string.continue_watching),
            icon = Icons.Default.PlayCircle,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(records, key = { it.groupKey }) { group ->
                val entry = group.representative
                ContinueWatchingCard(
                    entry = entry,
                    groupEpisodes = group.episodes,
                    onResume = { VideoPlayerActivity.startFromHistory(context, entry) },
                    onOpenDetails = {
                        navController?.navigate(
                            if (entry.type == "movie") "single_movie/${entry.contentId}"
                            else "single_series/${entry.contentId}"
                        )
                    },
                    onRemoved = {
                        // Round 80, item 1: a subset delete may leave
                        // the title in the row with a new resume
                        // episode — reload instead of dropping the card.
                        records = unfinishedPlayback(context, type)
                    },
                    focusKey = "continue-${entry.type}-${entry.contentId}",
                    // Round 58, item 10: wider row cards (was 120dp).
                    modifier = Modifier.width(130.dp)
                )
            }
        }
    }
}

/**
 * Round 80, item 5: one card per title with a started, unfinished
 * resume episode (most recently active unfinished). Consolidation
 * covers every record of the type first, so finished episodes stay
 * known to the card (delete-choice list) instead of being filtered
 * away unseen. See continueWatchingGroups.
 */
private fun unfinishedPlayback(context: Context, type: String): List<ConsolidatedPlayback> =
    continueWatchingGroups(StorageUtils.loadPlaybackHistory(context), type)
