package com.namaplay.app.screens

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.view.KeyEvent as AndroidKeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.goldFocusColor
import com.namaplay.app.components.GenreFilterSection
import com.namaplay.app.components.LanguageIconButton
import com.namaplay.app.components.ThemeModeIconButton
import com.namaplay.app.components.headerIconButtonSpacing
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.IranLionSunFlag
import com.namaplay.app.components.isIranCountryName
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
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.ui.search.SearchViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeTitleDigits
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.EXPLORE_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.ViewMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.NoResultsMessage
import com.namaplay.app.components.ScrollToTopButton
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
// Round 79, item 4 — reorderable Search countries row (shared
// phone/TV composable below, mirroring LiveTvReorderableRow).
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.namaplay.app.components.DragEdgeAutoScroll
import com.namaplay.app.components.pinScrollPositionForReorder
import com.namaplay.app.components.DraggableFilterPill
import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.components.SearchCountryOrder
import com.namaplay.app.components.SearchCountryOrderStore
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.sectionRiseCounter

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    navController: NavController? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val submitFocusRequester = remember { FocusRequester() }
    val isTv = remember(context) { DeviceUtils.isTv(context) }

    // Grid/list presentation, persisted and shared with the other poster
    // screens (see rememberViewMode). Phone path only; TV returns below.
    val (viewMode, onViewModeChange) = rememberViewMode()
    // Round 86, item 1: Search shares Explore's 2/3-column choice
    // (it had only the grid/list toggle, fixed at 3 columns).
    val (gridColumns, onGridColumnsChange) = rememberGridColumns(
        section = GridSection.EXPLORE,
        sectionDefault = EXPLORE_DEFAULT_GRID_COLUMNS,
        wideColumns = DeviceUtils.getGridColumns(context)
    )
    
    // Request focus when the screen is first displayed (mobile only; on TV the
    // native EditText handles its own focus and IME)
    LaunchedEffect(Unit) {
        viewModel.refreshSearchHistory()
        if (!isTv) {
            // The search field is now a lazy header and may not be attached
            // until the first layout frame.
            androidx.compose.runtime.withFrameNanos { }
            try { focusRequester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
    }
    
    if (isTv) {
        TvSearchResultsContent(viewModel, navController, context)
        return
    }

    // Round 9 — poster favourite long-press menu + heart (phone only; the
    // TV path returned above, so this state never exists on TV).
    val posterFavorites = rememberPosterFavorites()
    PosterFavoriteDialogs(posterFavorites)

    val phoneHeader: @Composable () -> Unit = {
    // Round 84, item 1: header block pixel-stable during the
    // section-enter rise, like the main header pill.
    Column(Modifier.fillMaxWidth().sectionRiseCounter()) {
        // Top header with title and theme button (round 57, item 9)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.search),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // Round 44 — same 8dp pair gap as the main header (and the
                // TV search header): the two glass discs are exactly their
                // slot size, so this gap is real and the pair cannot overlap.
                horizontalArrangement = Arrangement.spacedBy(headerIconButtonSpacing)
            ) {
                LanguageIconButton(modifier = Modifier.tvFocusItem("search-language"))
                ThemeModeIconButton(
                    modifier = Modifier.tvFocusItem("search-theme", initial = true))
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Search bar
        if (isTv) {
            // On Android TV, the Compose TextField does not integrate correctly
            // with the TV IME: D-pad events leave the on-screen keyboard and move
            // focus back to the app. A native EditText integrates properly with
            // the leanback keyboard, so we use one via AndroidView on TV.
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvSearchField(
                    query = viewModel.searchQuery,
                    placeholder = stringResource(R.string.search_placeholder),
                    modifier = Modifier.weight(1f),
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onSearch = {
                        if (viewModel.searchQuery.isNotBlank()) viewModel.triggerSearch()
                    }
                )
                IconButton(onClick = {
                    if (viewModel.searchQuery.isNotBlank()) viewModel.triggerSearch()
                }, modifier = Modifier.tvFocusItem("search-submit")
                    .focusRequester(submitFocusRequester).size(48.dp).tvFocusBorder(CircleShape)) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search))
                }
                if (viewModel.searchQuery.isNotEmpty()) {
                    IconButton(onClick = {
                        // The clear button disappears with the query; move focus to
                        // the still-present search action before removing it.
                        submitFocusRequester.requestFocus()
                        viewModel.clearSearch()
                    }, modifier = Modifier.tvFocusItem("search-clear")
                            .size(48.dp).tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            }
        } else {
            TextField(
                value = viewModel.searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .tvFocusBorder(RoundedCornerShape(24.dp)),
                placeholder = { 
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ) 
                },
                leadingIcon = {
                    IconButton(onClick = { 
                        // Trigger search when clicking search icon
                        if (viewModel.searchQuery.isNotEmpty()) {
                            viewModel.triggerSearch()
                            focusManager.clearFocus()
                        }
                    }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                trailingIcon = {
                    if (viewModel.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { 
                            viewModel.clearSearch()
                            focusManager.clearFocus() // Dismiss keyboard when clearing search
                        }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.search_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        // Trigger search when pressing Enter
                        if (viewModel.searchQuery.isNotEmpty()) {
                            viewModel.triggerSearch()
                        }
                        focusManager.clearFocus()
                    }
                ),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    // Round 10: the search field is a glass surface, not a
                    // solid surfaceVariant slab inside the glass page.
                    focusedContainerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                    unfocusedContainerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                ),
                shape = RoundedCornerShape(24.dp),
                singleLine = true
            )
        }
        
        // Round 13 — advanced search: the same Explore filter section
        // as Movies/Series (sort, genre, country, year + "More filters"
        // sheet for min IMDb, quality, language, status, duration), on
        // the search screen itself, under the search bar. The text
        // query and the filters combine with AND in the ViewModel; with
        // no filters active the screen behaves exactly as before (live
        // search, history, recent-search chips below). Active filters
        // show as removable chips with Clear all inside the section.
        // NOTE for the coordinator (GenreFilterComponents is owned by
        // another worker): this passes isMovieScreen = true, so on the
        // mixed movie+series search the quality/duration pickers show
        // and the series-status picker does not. The status predicate
        // and its chip already work (ExploreFilters.matchesPoster +
        // ActiveFilterChips); only the picker entry is gated — see the
        // exact change spec in the round-13 report.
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
            RecentSearchesHeader(
                onClearHistory = { viewModel.clearSearchHistory() },
                modifier = Modifier.padding(top = 16.dp)
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(viewModel.searchHistory, key = { it }) { query ->
                    RecentSearchChip(
                        query = query,
                        focusKey = "search-history-$query",
                        onSearch = {
                            viewModel.updateSearchQuery(query)
                            viewModel.triggerSearch()
                            focusManager.clearFocus()
                        },
                        onRemove = {
                            StorageUtils.removeSearchHistory(context, query)
                            viewModel.refreshSearchHistory()
                        }
                    )
                }
            }
        }

        // Country stories section - only visible when no search has been performed.
        // Round 71, item 7: user can hide this row in Settings →
        // Advanced → Section display (default shown).
        remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
        if (SectionVisibilitySettings.showSearchCountries.value &&
            !viewModel.hasSearched) {
            if (viewModel.isCountriesLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (viewModel.countries.isNotEmpty()) {
                // Round 79, item 4: long-press drag reorder (shared
                // with TV, where MENU / long-OK opens the move menu).
                SearchCountriesRow(
                    countries = viewModel.countries,
                    isTv = false,
                    onCountryClick = { country ->
                        navController?.navigate("country/${country.id}")
                    },
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
    }
    }
    // Round 21 (K): the search field is hoisted OUT of the
    // results/state branch. It used to live inside phoneHeader,
    // which the branch passed into two different lazy layouts
    // (LazyColumn vs SearchResultsGrid) — every keystroke cleared
    // the results, the branch flipped, the TextField node was
    // destroyed and recreated, focus was lost and the keyboard
    // closed. The field now sits in one stable Column slot above
    // the results, so it survives result updates; the keyboard
    // closes only on explicit dismiss (back, clear, submit). The
    // previous results also stay visible while a new query loads.
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) { phoneHeader() }
        if (viewModel.searchResults.isNotEmpty()) {
            // Round 65, item 2: previous results stay visible during
            // a refresh/retry and after a failed one; the failure is
            // an inline row with retry, not the full error screen
            // (that shows only when there is nothing to show).
            if (viewModel.errorMessage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.search_error, viewModel.errorMessage ?: ""
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.triggerSearch() }) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SearchResultsGrid(viewModel.searchResults, navController, context, header = {},
                    onPosterClick = { viewModel.recordSearchHistory() },
                    viewMode = viewMode, onViewModeChange = onViewModeChange,
                    gridColumns = gridColumns, onGridColumnsChange = onGridColumnsChange,
                    posterFavorites = posterFavorites)
            }
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(start=24.dp,end=24.dp,top=16.dp,bottom=bottomBarClearance()+16.dp)
            ) {
        // Search results
        when {
            viewModel.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            viewModel.errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.search_error, viewModel.errorMessage ?: ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.try_again),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.triggerSearch() },
                            modifier = Modifier.tvFocusItem("search-retry")
                                .padding(16.dp).tvFocusBorder(CircleShape)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null,
                                modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
            // Only show "No results found" after a search has been performed
            viewModel.hasSearched && viewModel.searchQuery.isNotEmpty() && !viewModel.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    NoResultsMessage(
                        stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                }
            }
            else -> {
                // Initial state - show search instructions
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.search_title),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.search_hint_text),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
            }
        }
    }
}

/**
 * Native EditText based search field for Android TV.
 *
 * The Compose TextField does not integrate correctly with the leanback IME:
 * while the on-screen keyboard is open, D-pad navigation events escape the
 * keyboard and move focus around the underlying app. A classic EditText
 * participates in the native View focus system, so the TV keyboard keeps
 * D-pad events for itself until the user confirms/dismisses it.
 */
@Composable
internal fun TvSearchField(
    query: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    requestInitialFocus: Boolean = false
) {
    val containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant).toArgb()
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    // The Android TV IME requires a native EditText; use the same fixed gold as Compose focus.
    val focusedStrokeColor = goldFocusColor.toArgb()

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            EditText(ctx).apply {
                hint = placeholder
                setText(query)
                setSelection(query.length)
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT
                imeOptions = EditorInfo.IME_ACTION_SEARCH or
                    EditorInfo.IME_FLAG_NO_EXTRACT_UI
                isFocusable = true
                isFocusableInTouchMode = true
                setTextColor(textColor)
                setHintTextColor(hintColor)
                textSize = 16f
                val density = ctx.resources.displayMetrics.density
                val padH = (20 * density).toInt()
                val padV = (14 * density).toInt()
                setPadding(padH, padV, padH, padV)

                fun buildBackground(focused: Boolean): android.graphics.drawable.Drawable {
                    val base = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = 24 * density
                        setColor(containerColor)
                        if (focused) setStroke((8 * density).toInt(), android.graphics.Color.BLACK)
                    }
                    if (!focused) return base
                    val gold = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = 24 * density
                        setColor(android.graphics.Color.TRANSPARENT)
                        setStroke((2.5f * density).toInt().coerceAtLeast(1), focusedStrokeColor)
                    }
                    // Native Android TV IME fallback: same gold + dark edge, no Compose blur.
                    return android.graphics.drawable.LayerDrawable(arrayOf(base, gold))
                }

                background = buildBackground(false)
                setOnFocusChangeListener { view, hasFocus ->
                    // AndroidView hosts a native focus target, so Compose's input-mode
                    // modifier cannot observe it. Do not draw gold for touch focus.
                    background = buildBackground(hasFocus && !view.isInTouchMode)
                }
                setOnTouchListener { _, event ->
                    if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
                        background = buildBackground(false)
                    }
                    false // Preserve cursor movement and the native TV keyboard.
                }
                setOnKeyListener { _, keyCode, event ->
                    val navigationKey = when (keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_TAB -> true
                        else -> false
                    }
                    if (navigationKey && event.action == AndroidKeyEvent.ACTION_DOWN) {
                        background = buildBackground(true)
                    }
                    false // The EditText/IME still receives the key.
                }

                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?, start: Int, count: Int, after: Int
                    ) {}

                    override fun onTextChanged(
                        s: CharSequence?, start: Int, before: Int, count: Int
                    ) {}

                    override fun afterTextChanged(s: Editable?) {
                        onQueryChange(s?.toString() ?: "")
                    }
                })

                setOnEditorActionListener { _, actionId, keyEvent ->
                    if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                        actionId == EditorInfo.IME_ACTION_DONE ||
                        (keyEvent?.keyCode == AndroidKeyEvent.KEYCODE_ENTER &&
                            keyEvent.action == AndroidKeyEvent.ACTION_UP)) {
                        onSearch()
                        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                            ?.hideSoftInputFromWindow(windowToken, 0)
                        true
                    } else false
                }
                if (requestInitialFocus) post { requestFocus() }
            }
        },
        update = { editText ->
            // Keep the EditText in sync when the query is changed externally
            // (e.g. clear search) without disturbing the cursor while typing.
            if (editText.text.toString() != query) {
                editText.setText(query)
                editText.setSelection(query.length)
            }
        }
    )
}

/**
 * Round 71, item 1 — «جستجوهای اخیر» heading + clear-history action,
 * shared by the phone search screen and the TV search content (same
 * package) so the two can never drift.
 *
 * Root cause of Jason's shot: the old row was an unweighted
 * SpaceBetween row. The heading took its intrinsic width first, the
 * TextButton got only what was left, and its long label
 * («پاک کردن تاریخچه جستجو» / "Clear search history", labelLarge
 * plus icon plus the button's default content padding) did not fit
 * beside the heading on a phone, so it wrapped to two lines and
 * crowded/overlapped the heading.
 *
 * Fix, no string-resource change (worker C owns strings this round):
 * the visible action label is the existing shorter string
 * [R.string.clear_all] («پاک کردن همه» / "Clear All") — unambiguous
 * next to the Recent-searches heading and the trash icon — while the
 * full [R.string.search_history_clear] stays as the button's
 * content description. The heading is weighted, so it (never the
 * action) ellipsises first at large font scales / narrow widths; the
 * action is compact (8dp horizontal content padding) and its label
 * is single-line, so the row can never wrap or overlap again in fa
 * or en, phone or TV.
 */
@Composable
fun RecentSearchesHeader(
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    clearModifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionHeading(
            text = stringResource(R.string.search_recent),
            icon = Icons.Default.History,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = onClearHistory,
            modifier = clearModifier
                .tvFocusItem("search-history-clear")
                .tvFocusBorder(CircleShape),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = stringResource(R.string.search_history_clear),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.clear_all),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Recent-search chip with its own small × to delete just this query.
 * Tapping the chip body searches; the × is a separate small tap target
 * (its own focus stop on TV) that only removes the entry. Shared by the
 * phone search screen and the TV search content (same package).
 */
@Composable
fun RecentSearchChip(
    query: String,
    focusKey: String,
    onSearch: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onSearch,
        shape = RoundedCornerShape(16.dp),
        // Round 10: a recent-search chip is a small glass pill, not a
        // solid surfaceVariant slab.
        color = glassFill(MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.tvFocusItem(focusKey).tvFocusBorder(RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp)
        ) {
            Icon(Icons.Default.History, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                // Display only: a Persian query's digits render
                // Persian («شکار ۲۰۱۲»); tapping/removing still
                // uses the raw stored query, and a Latin query
                // («1917») stays exactly as typed.
                text = query.localizeTitleDigits(
                    LanguageUtils.getSavedLanguage(LocalContext.current)
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(24.dp)
                    .tvFocusItem("$focusKey-remove")
                    .tvFocusBorder(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Round 79, item 4 — the Search countries (کشورها) flag row under
 * the filters, reorderable like the filter pills / Live TV
 * category chips: long-press drag on phones (neighbours glide via
 * animateItem + NamaMotion.placementSpring, edge auto-scroll while
 * the finger is held near a row edge, RTL-correct through
 * [FilterPillOrder.chipStep]), MENU / long-OK «انتقال به قبل/بعد»
 * move menu on TV — both through the shared [DraggableFilterPill]
 * wrapper. Release persists immediately, cancel reverts, a plain
 * tap still opens the country. Phone (SearchScreen) and TV
 * (TvSearchResultsContent) render this same row over the one
 * stored order ([SearchCountryOrderStore], backed up in
 * BackupUtils), so the two surfaces cannot drift. Default order
 * is Iran first, then catalogue order ([SearchCountryOrder]).
 *
 * Every item is exactly 70dp wide (the label's fixed width; the
 * flag disc is 60dp), so a not-yet-composed country — most of the
 * ~85-country row is off-screen — still has an exact width for
 * the drag math, as the 150dp filter pills do.
 */
@Composable
internal fun SearchCountriesRow(
    countries: List<Country>,
    isTv: Boolean,
    onCountryClick: (Country) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var storedOrder by remember {
        mutableStateOf(SearchCountryOrderStore.load(context))
    }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val itemWidths = remember { mutableStateMapOf<String, Int>() }
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }
    val fallbackWidthPx = with(LocalDensity.current) { 70.dp.toPx() }

    val defaultCountries = remember(countries) {
        SearchCountryOrder.defaultCountries(countries)
    }
    val countriesById = remember(defaultCountries) {
        defaultCountries.associateBy { it.id.toString() }
    }
    val visibleIds = if (draggingId != null) dragOrder
        else SearchCountryOrder.orderedCountries(storedOrder, countries)
            .map { it.id.toString() }
    val latestVisibleIds = rememberUpdatedState(visibleIds)

    // Re-read on resume (the filter-pill rule), so a reorder from
    // the other surface or a backup import is picked up even if
    // this row stayed composed in the back stack.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && draggingId == null) {
                storedOrder = SearchCountryOrderStore.load(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun persistVisibleOrder(visible: List<String>) {
        val newStored = SearchCountryOrder.foldVisibleIntoStored(
            storedOrder, visible,
            defaultCountries.map { it.id.toString() })
        storedOrder = newStored
        SearchCountryOrderStore.save(context, newStored)
    }

    // Edge auto-scroll while dragging, as the filter pills
    // (DragEdgeAutoScroll): holding the finger near a row edge
    // scrolls the row under it, the consumed scroll feeding the
    // same drag-offset path as finger movement, so one held
    // gesture can carry a country the full ~85-country row.
    val rowState = rememberLazyListState()
    var rowLeftPx by remember { mutableFloatStateOf(0f) }
    var rowRightPx by remember { mutableFloatStateOf(0f) }
    var dragFingerXPx by remember { mutableFloatStateOf(Float.NaN) }
    // Round 80, item 7: finger x at pickup, for the auto-scroll
    // direction gate (DragEdgeAutoScroll.gatedVelocityPxPerSec) —
    // Iran sits at the edge, so its pickup finger is already in
    // the edge zone and dragging it inward must not auto-scroll
    // back against the swap.
    var dragFingerStartXPx by remember { mutableFloatStateOf(Float.NaN) }
    val edgeZonePx = with(LocalDensity.current) {
        DragEdgeAutoScroll.EDGE_ZONE_DP.dp.toPx()
    }
    val autoScrollMaxPxPerSec = with(LocalDensity.current) {
        DragEdgeAutoScroll.MAX_SPEED_DP_PER_SEC.dp.toPx()
    }
    fun applyDragDelta(itemId: String, deltaX: Float) {
        val list = dragOrder
        val widths = list.map { itemWidths[it]?.toFloat() ?: fallbackWidthPx }
        val step = FilterPillOrder.chipStep(
            ids = list,
            draggedId = itemId,
            offsetX = dragOffsetX + deltaX,
            widths = widths,
            spacing = spacingPx,
            isRtl = isRtlLayout
        )
        dragOffsetX = step.offsetX
        if (step.ids != list) {
            dragOrder = step.ids
            // Round 80, item 7: the edge country IS the first
            // visible item; without pinning, the LazyRow follows
            // it to its new index, the row jumps one pitch and
            // Azerbaijan is pushed off the edge (DragReorderAnchor).
            rowState.pinScrollPositionForReorder()
        }
    }
    LaunchedEffect(draggingId) {
        val itemId = draggingId ?: return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val frameNanos = withFrameNanos { it }
            val frameSeconds = ((frameNanos - lastFrameNanos) / 1_000_000_000f)
                .coerceIn(0f, 0.05f)
            lastFrameNanos = frameNanos
            if (draggingId != itemId) break
            val velocity = DragEdgeAutoScroll.gatedVelocityPxPerSec(
                DragEdgeAutoScroll.velocityPxPerSec(
                    fingerXPx = dragFingerXPx,
                    rowLeftPx = rowLeftPx,
                    rowRightPx = rowRightPx,
                    edgeZonePx = edgeZonePx,
                    maxSpeedPxPerSec = autoScrollMaxPxPerSec
                ),
                netFingerDisplacementPx = dragFingerXPx - dragFingerStartXPx
            )
            if (velocity == 0f) continue
            val consumed = rowState.scrollBy(
                DragEdgeAutoScroll.scrollDeltaPx(velocity, isRtlLayout, frameSeconds)
            )
            val offsetDelta = DragEdgeAutoScroll.offsetDeltaPx(velocity, consumed)
            if (offsetDelta != 0f) applyDragDelta(itemId, offsetDelta)
        }
    }

    LazyRow(
        state = rowState,
        modifier = modifier.fillMaxWidth()
            .onGloballyPositioned { coords ->
                val left = coords.positionInWindow().x
                rowLeftPx = left
                rowRightPx = left + coords.size.width
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = draggingId == null
    ) {
        items(visibleIds, key = { it }) { countryId ->
            val country = countriesById[countryId] ?: return@items
            val isDragging = draggingId == countryId
            DraggableFilterPill(
                pillId = countryId,
                isTv = isTv,
                isDragging = isDragging,
                dragOffsetX = if (isDragging) dragOffsetX else 0f,
                canMoveEarlier = visibleIds.indexOf(countryId) > 0,
                canMoveLater = visibleIds.indexOf(countryId) <
                    visibleIds.lastIndex,
                onMove = { delta ->
                    persistVisibleOrder(
                        FilterPillOrder.move(visibleIds, countryId, delta))
                },
                onDragStart = { fingerXPx ->
                    dragOrder = latestVisibleIds.value
                    dragOffsetX = 0f
                    dragFingerXPx = fingerXPx
                    dragFingerStartXPx = fingerXPx
                    draggingId = countryId
                },
                onDrag = { dragAmountX ->
                    dragFingerXPx += dragAmountX
                    applyDragDelta(countryId, dragAmountX)
                },
                onDragEnd = {
                    persistVisibleOrder(dragOrder)
                    draggingId = null
                    dragOffsetX = 0f
                    dragFingerXPx = Float.NaN
                    dragFingerStartXPx = Float.NaN
                },
                onDragCancel = {
                    // visibleIds falls back to the stored order
                    // once draggingId clears: revert.
                    draggingId = null
                    dragOffsetX = 0f
                    dragFingerXPx = Float.NaN
                    dragFingerStartXPx = Float.NaN
                    // Round 80, item 7: the revert can move the
                    // first visible country too — pin (see
                    // DragReorderAnchor).
                    rowState.pinScrollPositionForReorder()
                },
                onWidthMeasured = { itemWidths[countryId] = it },
                // The item is a flag disc + label, not a pill: no
                // opaque backing slab while dragging (see
                // DraggableFilterPill.showDragBacking); the shadow
                // follows the item's 12dp focus-border shape.
                backingShape = RoundedCornerShape(12.dp),
                showDragBacking = false,
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = if (isDragging) null
                        else NamaMotion.placementSpring(),
                    fadeOutSpec = null
                )
            ) {
                CountryStoryItem(
                    country = country,
                    onClick = { onCountryClick(country) }
                )
            }
        }
    }
}

@Composable
fun CountryStoryItem(
    country: com.namaplay.app.data.model.Country,
    onClick: () -> Unit
) {
    // Round 20: the API country list carries Persian titles only, so
    // the flag row showed Persian names (آذربایجان، آرژانتین، ...) even
    // in EN locale. Localise through CountryNames — the same helper the
    // filter dropdowns already use (round 13) — so EN shows English
    // names and FA keeps the Persian titles.
    val displayName = CountryNames.displayCountry(
        country.title, LanguageUtils.getSavedLanguage(LocalContext.current)
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.tvFocusItem("search-country-${country.id}")
            .tvBringIntoViewOnFocus().tvFocusBorder(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                // Round 10: the flag disc ring is the single glass fill,
                // not a solid surfaceVariant disc.
                .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)),
            contentAlignment = Alignment.Center
        ) {
            // Round 67, item 1: Iran never uses the server flag image
            // (Islamic Republic emblem) — the bundled Lion and Sun
            // flag, same 56dp circle and crop as every other flag.
            if (country.id == 35 || isIranCountryName(country.title)) {
                IranLionSunFlag(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                    contentDescription = displayName
                )
            } else {
                Image(
                    painter = rememberAsyncImagePainter(
                        ImageRequest.Builder(LocalContext.current)
                            .data(country.image)
                            .crossfade(true)
                            .build()
                    ),
                    contentDescription = displayName,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(70.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SearchResultsGrid(
    posters: List<Poster>,
    navController: NavController?,
    context: Context,
    header: @Composable () -> Unit = {},
    onPosterClick: () -> Unit = {},
    viewMode: ViewMode = ViewMode.GRID,
    onViewModeChange: (ViewMode) -> Unit = {},
    gridColumns: Int? = null,
    onGridColumnsChange: (Int) -> Unit = {},
    posterFavorites: PosterFavoriteState? = null
) {
    val columns = gridColumns ?: DeviceUtils.getGridColumns(LocalContext.current)
    // API pages can repeat a title. Keep each focus target and lazy key unique.
    val uniquePosters = remember(posters) { posters.distinctBy { "${it.type}:${it.id}" } }
    // Round 138, item 2: grid/list + 2/3 switches keep the first
    // visible item instead of jumping to the top (see
    // PosterLayoutScroll). The holder sits above the list branch
    // so neither lazy state is disposed by a toggle; headerItems
    // = 2 (the header slot + the toggle row, both layouts).
    val layoutScroll = rememberPosterLayoutScroll(headerItems = 2)
    val switchViewMode: (ViewMode) -> Unit = { target ->
        layoutScroll.switchViewMode(viewMode, target, onViewModeChange)
    }
    val switchGridColumns: (Int) -> Unit = { target ->
        layoutScroll.switchGridColumns(
            viewMode, columns, target, onGridColumnsChange)
    }
    layoutScroll.RestoreEffect(viewMode, columns)
    if (viewMode == ViewMode.LIST) {
        SearchResultsList(posters = uniquePosters, navController = navController,
            context = context, header = header, onPosterClick = onPosterClick,
            viewMode = viewMode, onViewModeChange = switchViewMode,
            posterFavorites = posterFavorites,
            listState = layoutScroll.listState)
        return
    }
    // Round 77, item 2: scroll-to-top disc overlay reads gridState.
    val gridState = layoutScroll.gridState
    Box(modifier = Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        // Round 54, item 1: bottom = navigation-bar clearance, so the
        // last row scrolls clear of the system buttons while posters
        // draw behind the colourless bar (see bottomBarClearance).
        contentPadding = PaddingValues(bottom = bottomBarClearance()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        // Round 128, item 7: 16dp grid row gap.
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        // Grid/list switch, at the top of the results next to the search bar.
        item(key = "view-mode", span = { GridItemSpan(maxLineSpan) }) {
            ViewModeToggleRow(current = viewMode, onChange = switchViewMode,
                gridColumns = columns, onGridColumnsChange = switchGridColumns)
        }
        items(uniquePosters, key = { "${it.type}:${it.id}" }) { poster ->
            PosterItem(
                poster = poster,
                favoriteMenu = posterFavorites?.menuFor(poster),
                onClick = {
                    onPosterClick()
                    if (poster.isMovie()) {
                        // Save movie to storage and navigate to single movie screen
                        StorageUtils.saveMovieToFile(context, poster.toMovie())
                        navController?.navigate("single_movie/${poster.id}")
                    } else if (poster.isSeries()) {
                        // Save series to storage and navigate to single series screen
                        StorageUtils.saveSeriesToFile(context, poster.toSeries())
                        navController?.navigate("single_series/${poster.id}")
                    }
                }
            )
        }
    }
    ScrollToTopButton(gridState)
    }
}

/** Grid/list switch row, right-aligned at the top of the results. */
@Composable
private fun ViewModeToggleRow(
    current: ViewMode, onChange: (ViewMode) -> Unit,
    gridColumns: Int? = null, onGridColumnsChange: (Int) -> Unit = {}
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically) {
        // Round 86, item 1: 2/3 columns next to grid/list, grid only,
        // exactly like Explore/Favourites.
        if (current == ViewMode.GRID && gridColumns != null) {
            GridColumnsToggle(current = gridColumns, onChange = onGridColumnsChange)
        }
        ViewModeToggle(current = current, onChange = onChange)
    }
}

/**
 * List presentation of the same search results [SearchResultsGrid] shows:
 * same items, same onClick navigation, only the layout differs (a
 * [LazyColumn] of [PosterListRow] instead of a poster grid). Search has no
 * paging, so there is no load-more behaviour to mirror.
 */
@Composable
fun SearchResultsList(
    posters: List<Poster>,
    navController: NavController?,
    context: Context,
    header: @Composable () -> Unit = {},
    onPosterClick: () -> Unit = {},
    viewMode: ViewMode = ViewMode.GRID,
    onViewModeChange: (ViewMode) -> Unit = {},
    posterFavorites: PosterFavoriteState? = null,
    // Round 138, item 2: hoisted above the grid/list branch by
    // SearchResultsGrid (PosterLayoutScroll) so a toggle keeps scroll.
    listState: LazyListState = rememberLazyListState()
) {
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        // Round 54, item 1: navigation-bar clearance (see grid above).
        contentPadding = PaddingValues(bottom = bottomBarClearance()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") { header() }
        item(key = "view-mode") {
            ViewModeToggleRow(current = viewMode, onChange = onViewModeChange)
        }
        items(posters, key = { "${it.type}:${it.id}" }) { poster ->
            PosterListRow(
                title = poster.title, image = poster.image, imdb = poster.imdb,
                year = poster.year,
                // A series' duration field is a season count, not a runtime.
                duration = if (poster.isMovie()) poster.duration else null,
                typeLabel = stringResource(
                    if (poster.isMovie()) R.string.card_movie else R.string.card_series),
                onClick = {
                    onPosterClick()
                    if (poster.isMovie()) {
                        StorageUtils.saveMovieToFile(context, poster.toMovie())
                        navController?.navigate("single_movie/${poster.id}")
                    } else if (poster.isSeries()) {
                        StorageUtils.saveSeriesToFile(context, poster.toSeries())
                        navController?.navigate("single_series/${poster.id}")
                    }
                },
                faTitle = poster.faTitle, countries = poster.country,
                genres = poster.genres,
                favoriteMenu = posterFavorites?.menuFor(poster),
                showBookmarkBadge = true,
                // Movies only: a series row never probes a
                // runtime into its season-count slot.
                durationProbeSources = if (poster.isMovie()) {
                    poster.sources
                } else {
                    emptyList()
                },
                durationProbeKey = if (poster.isMovie()) {
                    "movie:${poster.id}"
                } else {
                    null
                }
            )
        }
    }
    ScrollToTopButton(listState)
    }
}

@Composable
fun PosterItem(
    poster: Poster,
    onClick: () -> Unit,
    favoriteMenu: PosterFavoriteMenu? = null,
    isFavorite: Boolean = false
) {
    CompactPosterCard(
        title = poster.title, image = poster.image, imdb = poster.imdb,
        year = poster.year,
        typeLabel = stringResource(if (poster.isMovie()) R.string.card_movie else R.string.card_series),
        onClick = onClick, focusKey = "search-${poster.type}-${poster.id}", faTitle = poster.faTitle,
        favoriteMenu = favoriteMenu, countries = poster.country,
        isFavorite = isFavorite,
        showBookmarkBadge = true
    )
}
