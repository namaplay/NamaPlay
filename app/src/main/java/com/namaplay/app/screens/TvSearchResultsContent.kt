package com.namaplay.app.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.namaplay.app.components.LocalTvGridRow
import com.namaplay.app.components.LocalTvGridRowTracker
import com.namaplay.app.components.TvGridRowTracker
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.GenreFilterSection
import com.namaplay.app.components.LanguageIconButton
import com.namaplay.app.components.ThemeModeIconButton
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.search.SearchViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.StorageUtils
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.components.NoResultsMessage
import com.namaplay.app.components.rememberPosterFavorites

/** TV search header/stories/results use one keyed grid, not a fixed header above it. */
@Composable
internal fun TvSearchResultsContent(viewModel: SearchViewModel,
    navController: NavController?, context: Context
) {
    val posterFavorites = rememberPosterFavorites()
    val state = rememberLazyGridState()
    val scrollSpace = rememberTvFocusScrollSpace()
    val submitFocus = remember { FocusRequester() }
    val posters = viewModel.searchResults.distinctBy { "${it.type}:${it.id}" }
    val columns = DeviceUtils.getGridColumns(context)
    val scope = rememberCoroutineScope()
    val tracker = remember { TvGridRowTracker(scope) }
    CompositionLocalProvider(LocalTvGridRowTracker provides tracker) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 32.dp, bottom = scrollSpace.bottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp) // Round 128, item 7: 16dp row gap
    ) {
        item(key = "search-controls", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.tvResetGridRowOnFocus()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.search),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageIconButton(modifier = Modifier.tvFocusItem("search-language"))
                        ThemeModeIconButton(
                            modifier = Modifier.tvFocusItem("search-theme", initial = true))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TvSearchField(
                        query = viewModel.searchQuery,
                        placeholder = stringResource(R.string.search_placeholder),
                        modifier = Modifier.weight(1f),
                        onQueryChange = viewModel::updateSearchQuery,
                        onSearch = { if (viewModel.searchQuery.isNotBlank()) viewModel.triggerSearch() }
                    )
                    IconButton(onClick = {
                        if (viewModel.searchQuery.isNotBlank()) viewModel.triggerSearch()
                    }, modifier = Modifier.tvFocusItem("search-submit")
                        .focusRequester(submitFocus).size(48.dp)
                        .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search))
                    }
                    if (viewModel.searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            submitFocus.requestFocus()
                            viewModel.clearSearch()
                        }, modifier = Modifier.tvFocusItem("search-clear")
                            .size(48.dp).tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                            Icon(Icons.Default.Clear,
                                contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                }
                // Round 13 — advanced search (TV): the same Explore
                // filter section as Movies/Series, rendered as D-pad
                // dropdown pills on TV (bottom sheets are phone-only).
                // Same coordinator note as SearchScreen: isMovieScreen
                // = true shows quality/duration; the series-status
                // picker needs the GenreFilterComponents change in the
                // round-13 report. The query + filters combine with AND
                // in the ViewModel; with no filters this is the old
                // live search, history and recent-search chips.
                GenreFilterSection(
                    genres = viewModel.genres,
                    filters = viewModel.filters,
                    countries = viewModel.countries,
                    isMovieScreen = true,
                    showAllExtraFilters = true,
                    onFiltersChanged = viewModel::updateFilters
                )
                // Recent searches - only when the query is empty and history is enabled
                if (viewModel.searchQuery.isEmpty() && viewModel.isSearchHistoryEnabled &&
                    viewModel.searchHistory.isNotEmpty()) {
                    // Round 71, item 1: shared heading + clear
                    // action (see RecentSearchesHeader); the TV
                    // bring-into-view focus behaviour is kept via
                    // clearModifier.
                    RecentSearchesHeader(
                        onClearHistory = { viewModel.clearSearchHistory() },
                        modifier = Modifier.padding(top = 16.dp),
                        clearModifier = Modifier.tvBringIntoViewOnFocus()
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(viewModel.searchHistory, key = { it }) { query ->
                            RecentSearchChip(
                                query = query,
                                focusKey = "search-history-$query",
                                onSearch = {
                                    viewModel.updateSearchQuery(query)
                                    viewModel.triggerSearch()
                                },
                                onRemove = {
                                    StorageUtils.removeSearchHistory(context, query)
                                    viewModel.refreshSearchHistory()
                                },
                                modifier = Modifier.tvBringIntoViewOnFocus()
                            )
                        }
                    }
                }
                // Round 71, item 7: user can hide this row in
                // Settings → Advanced → Section display (default shown).
                remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
                if (SectionVisibilitySettings.showSearchCountries.value &&
                    !viewModel.hasSearched) {
                    if (viewModel.isCountriesLoading) {
                        CircularProgressIndicator(Modifier.padding(vertical = 16.dp).size(24.dp))
                    } else if (viewModel.countries.isNotEmpty()) {
                        // Round 79, item 4: the shared reorderable
                        // countries row; on TV MENU / long-OK opens
                        // the «انتقال به قبل/بعد» move menu.
                        SearchCountriesRow(
                            countries = viewModel.countries,
                            isTv = true,
                            onCountryClick = { country ->
                                navController?.navigate("country/${country.id}")
                            },
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }
                }
            }
        }
        // Round 65, item 2: previous results stay visible during a
        // refresh/retry and after a failed one (inline error above
        // them); loading/full error show only with nothing to show.
        if (viewModel.errorMessage != null && posters.isNotEmpty()) {
            item(key = "search-error-inline", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(
                            R.string.search_error, viewModel.errorMessage ?: ""
                        ),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = viewModel::triggerSearch,
                        modifier = Modifier.tvFocusItem("search-retry")
                            .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
        when {
            viewModel.isLoading && posters.isEmpty() -> item(key = "search-loading",
                span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(48.dp))
                }
            }
            viewModel.errorMessage != null && posters.isEmpty() -> item(key = "search-error",
                span = { GridItemSpan(maxLineSpan) }) {
                val message = viewModel.errorMessage ?: ""
                Column(Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.search_error, message),
                        color = MaterialTheme.colorScheme.error)
                    Button(onClick = viewModel::triggerSearch,
                        modifier = Modifier.tvFocusItem("search-retry")
                            .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            posters.isNotEmpty() -> itemsIndexed(posters,
                key = { _, poster -> "${poster.type}:${poster.id}" }) { index, poster ->
                CompositionLocalProvider(LocalTvGridRow provides index / columns) {
                Box(Modifier.tvPinFocusedRow(state, scrollSpace, index, columns, headerItems = 1)) {
                    PosterItem(poster,
                        isFavorite = posterFavorites.isFavorite(poster),
                        onClick = {
                        viewModel.recordSearchHistory()
                        if (poster.isMovie()) {
                            StorageUtils.saveMovieToFile(context, poster.toMovie())
                            navController?.navigate("single_movie/${poster.id}")
                        } else if (poster.isSeries()) {
                            StorageUtils.saveSeriesToFile(context, poster.toSeries())
                            navController?.navigate("single_series/${poster.id}")
                        }
                    })
                }
                }
            }
            else -> item(key = "search-empty", span = { GridItemSpan(maxLineSpan) }) {
                NoResultsMessage(
                    stringResource(if (viewModel.hasSearched && viewModel.searchQuery.isNotEmpty())
                        R.string.no_results_found else R.string.search_hint_text),
                    modifier = Modifier.fillMaxWidth().padding(24.dp))
            }
        }
    }
    }
}
