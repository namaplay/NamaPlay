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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.components.GenreFilterSection
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.CompactPosterPlaceholder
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
import com.namaplay.app.data.model.Series
import com.namaplay.app.ui.series.SeriesViewModel
import com.namaplay.app.ui.home.HomeBannerViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.EXPLORE_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.ViewMode
import com.namaplay.app.components.NoResultsMessage

@Composable
fun SeriesScreen(
    viewModel: SeriesViewModel = viewModel(),
    navController: NavController? = null,
    // Screenshot 4 (round 32): same as MoviesScreen — Discover renders one
    // shared header above the tab chips and hides the nested headers on
    // phones; standalone routes keep the default true.
    showHeader: Boolean = true
) {
    val series = viewModel.series
    val isLoading = viewModel.isLoading
    val isLoadingMore = viewModel.isLoadingMore
    val errorMessage = viewModel.errorMessage
    val genres = viewModel.genres
    // Featured carousel (series slides only); its own ViewModel like MoviesScreen.
    val bannerViewModel: HomeBannerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

    LaunchedEffect(Unit) {
        if (series.isEmpty()) {
            viewModel.loadSeries()
        }
    }
    
    // TV: pin the section bar while the filters and cards scroll together.
    if (DeviceUtils.isTv(LocalContext.current)) {
        val posterFavorites = rememberPosterFavorites()
        val context = LocalContext.current
        val sortFocus = remember { FocusRequester() }
        val headerFocus = remember { FocusRequester() }
        val displaySeries = series.distinctBy { it.id }
        TvPosterGrid(
            screenKey = "series", posters = displaySeries, key = { "series:${it.id}" },
            headerDownFocus = sortFocus,
            pinnedHeader = {
                MainSectionHeader(logoFocusRequester = headerFocus,
                    title = stringResource(com.namaplay.app.R.string.app_name),
                    navController = navController,
                    actions = { TvRefreshButton(onClick = { viewModel.refresh(); bannerViewModel.load() }) })
            },
            header = {
                // Featured series carousel: series slides only.
                HomeBanner(navController = navController, viewModel = bannerViewModel,
                    typeFilter = "series")
                // Round 80, item 9: no Continue Watching row in Explore; Home keeps it.
                GenreFilterSection(
                    genres = genres, filters = viewModel.filters,
                    countries = viewModel.countries, isMovieScreen = false,
                    onFiltersChanged = viewModel::updateFilters,
                    sortFocusRequester = sortFocus,
                    headerFocusRequester = if (TV_PIN_HEADER) headerFocus else null)
            },
            card = { entry -> SeriesItem(entry, onClick = {
                StorageUtils.saveSeriesToFile(context, entry)
                navController?.navigate("single_series/${entry.id}")
            }, isFavorite = posterFavorites.isFavorite(entry)) },
            empty = {
                when {
                    isLoading -> ModernCircularProgressIndicatorSeries()
                    errorMessage != null -> ErrorScreenSeries(errorMessage, onRetry = viewModel::retry)
                    else -> NoResultsMessage(stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onBackground)
                }
            },
            footer = {
                if (isLoadingMore) ModernCircularProgressIndicatorSeries()
                if (errorMessage != null && displaySeries.isNotEmpty())
                    ErrorItemSeries(errorMessage, onRetry = viewModel::retry)
            },
            shouldLoadMore = { index -> !isLoading && !isLoadingMore &&
                index == displaySeries.lastIndex },
            onLoadMore = viewModel::loadMoreSeries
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
        wideColumns = DeviceUtils.getGridColumns(LocalContext.current)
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
    val layoutReset = (isLoading || errorMessage != null) && series.isEmpty()
    LaunchedEffect(layoutReset) { if (layoutReset) layoutScroll.reset() }

    // Round 9 — poster favourite long-press menu + heart (phone only; the
    // TV path returned above, so this state never exists on TV).
    val posterFavorites = rememberPosterFavorites()
    PosterFavoriteDialogs(posterFavorites)

    val phoneHeader: @Composable () -> Unit = {
        Column {
        if (showHeader) {
        MainSectionHeader(title = stringResource(com.namaplay.app.R.string.app_name),
            navController = navController, actions = {
                TvRefreshButton(onClick = { viewModel.refresh(); bannerViewModel.load() })
            })
        }

        // Featured series carousel: series slides only.
        HomeBanner(navController = navController, viewModel = bannerViewModel,
            typeFilter = "series")

        // Round 80, item 9: no Continue Watching row in Explore; Home keeps it.
        GenreFilterSection(
            genres = genres,
            filters = viewModel.filters,
            countries = viewModel.countries,
            isMovieScreen = false,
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
            isLoading && series.isEmpty() -> {
                // Show modern loading animation when initial series are loading
                LoadingScreenSeries(header = phoneHeader, columns = gridColumns)
            }
            errorMessage != null && series.isEmpty() -> {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    phoneHeader()
                ErrorScreenSeries(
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
                    SeriesList(
                        header = phoneHeader,
                        series = series,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        errorMessage = errorMessage,
                        onRetry = { viewModel.retry() },
                        onRefresh = { viewModel.refresh(); bannerViewModel.load() },
                        onLoadMore = { viewModel.loadMoreSeries() },
                        navController = navController,
                        posterFavorites = posterFavorites,
                        listState = layoutScroll.listState
                    )
                } else {
                    SeriesGrid(
                        columns = gridColumns,
                        header = phoneHeader,
                        series = series,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        errorMessage = errorMessage,
                        onRetry = { viewModel.retry() },
                        onRefresh = { viewModel.refresh(); bannerViewModel.load() },
                        onLoadMore = { viewModel.loadMoreSeries() },
                        navController = navController,
                        posterFavorites = posterFavorites,
                        gridState = layoutScroll.gridState
                    )
                }
            }
        }
}

@Composable
fun LoadingScreenSeries(header: @Composable () -> Unit = {}, columns: Int? = null) {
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
            Text(stringResource(R.string.loading_series), style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp),
                fontWeight = FontWeight.Bold)
        }
        items(6) { ShimmerSeriesItem() }
    }
}

@Composable
fun ShimmerSeriesItem() { CompactPosterPlaceholder() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesGrid(
    columns: Int? = null,
    series: List<Series>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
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
    val seriesList = series.distinctBy { it.id }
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
        // scroll content (see LoadingScreenSeries above).
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
            bottom = 16.dp + bottomBarClearance()),
        // Round 58, item 10: 10dp gaps (was 12) — slightly wider cells.
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        // Round 128, item 7: 16dp grid row gap.
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        itemsIndexed(seriesList, key = { _, seriesItem -> seriesItem.id }) { index, seriesItem ->
            SeriesItem(
                series = seriesItem,
                favoriteMenu = posterFavorites?.menuFor(seriesItem),
                onClick = {
                    // Save series to storage
                    StorageUtils.saveSeriesToFile(context, seriesItem)
                    // Navigate to single series screen
                    navController?.navigate("single_series/${seriesItem.id}")
                }
            )
            
            // Load more when we're near the end of the list
            if (index >= seriesList.size - 3) {
                LaunchedEffect(Unit) {
                    onLoadMore()
                }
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
                    ModernCircularProgressIndicatorSeries()
                }
            }
        }
        
        if (errorMessage != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ErrorItemSeries(
                    errorMessage = errorMessage,
                    onRetry = onRetry
                )
            }
        }

        // Empty catalogue (not an error, not loading): say so instead of a blank grid.
        if (errorMessage == null && !isLoading && !isLoadingMore && seriesList.isEmpty()) {
            item(key = "series-empty", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    NoResultsMessage(stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onSurface)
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
 * List presentation of the same series [SeriesGrid] shows: same items, same
 * onClick navigation and same paging/loading behaviour, only the layout
 * differs (a [LazyColumn] of [PosterListRow] instead of a poster grid).
 * No duration is shown: a series' duration field is a season count
 * (e.g. "1 فصل"), not a runtime.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesList(
    series: List<Series>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    navController: NavController? = null,
    header: @Composable () -> Unit = {},
    posterFavorites: PosterFavoriteState? = null,
    // Round 138, item 2: see SeriesGrid.
    listState: LazyListState = rememberLazyListState()
) {
    val seriesList = series.distinctBy { it.id }
    val context = LocalContext.current

    PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Round 23 — bottom clearance for the floating pill, inside
            // the scroll content (see SeriesGrid above).
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
                bottom = 16.dp + bottomBarClearance()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") { header() }
            lazyItemsIndexed(seriesList, key = { _, seriesItem -> seriesItem.id }) { index, seriesItem ->
                PosterListRow(
                    title = seriesItem.title, image = seriesItem.image,
                    imdb = seriesItem.imdb, year = seriesItem.year,
                    typeLabel = stringResource(R.string.card_series),
                    onClick = {
                        StorageUtils.saveSeriesToFile(context, seriesItem)
                        navController?.navigate("single_series/${seriesItem.id}")
                    },
                    faTitle = seriesItem.faTitle, countries = seriesItem.country,
                    genres = seriesItem.genres,
                    favoriteMenu = posterFavorites?.menuFor(seriesItem),
                    showBookmarkBadge = true
                )

                // Load more when we're near the end of the list
                if (index >= seriesList.size - 3) {
                    LaunchedEffect(Unit) {
                        onLoadMore()
                    }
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
                        ModernCircularProgressIndicatorSeries()
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    ErrorItemSeries(
                        errorMessage = errorMessage,
                        onRetry = onRetry
                    )
                }
            }

            // Empty catalogue (not an error, not loading): say so instead of a blank list.
            if (errorMessage == null && !isLoading && !isLoadingMore && seriesList.isEmpty()) {
                item(key = "series-empty") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        NoResultsMessage(stringResource(R.string.no_results_found),
                            color = MaterialTheme.colorScheme.onSurface)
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
fun ModernCircularProgressIndicatorSeries() {
    val transition = rememberInfiniteTransition(label = "progress")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1000,
                easing = FastOutSlowInEasing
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
                easing = LinearEasing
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
fun SeriesItem(
    series: Series,
    onClick: () -> Unit,
    favoriteMenu: PosterFavoriteMenu? = null,
    isFavorite: Boolean = false
) {
    CompactPosterCard(
        title = series.title, image = series.image, imdb = series.imdb,
        year = series.year, typeLabel = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.card_series),
        onClick = onClick, focusKey = "series-${series.id}", faTitle = series.faTitle,
        favoriteMenu = favoriteMenu, countries = series.country,
        isFavorite = isFavorite,
        showBookmarkBadge = true
    )
}

@Composable
fun ErrorScreenSeries(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.failed_load_series),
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
            modifier = Modifier.tvFocusItem("series-retry").padding(top = 8.dp).tvFocusBorder(CircleShape)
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
fun ErrorItemSeries(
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
                text = androidx.compose.ui.res.stringResource(com.namaplay.app.R.string.failed_load_more_series),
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
                modifier = Modifier.tvFocusItem("series-load-more-retry").tvFocusBorder(CircleShape),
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