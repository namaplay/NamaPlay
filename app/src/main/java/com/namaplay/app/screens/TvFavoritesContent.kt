package com.namaplay.app.screens

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.namaplay.app.components.LocalTvGridRow
import com.namaplay.app.components.LocalTvGridRowTracker
import com.namaplay.app.components.TvGridRowTracker
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.LibraryTabButton
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteGroupOrder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FavoritesSort
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.LocalSidebarFocusRequester
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.localizeDigits
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlaylistPlay
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.MoveEarlierIcon
import com.namaplay.app.components.MoveLaterIcon
import com.namaplay.app.components.favoritesSortIcon
import com.namaplay.app.components.DialogTitle

/** TV-only library: header, switcher, groups and cards share ONE scrolling grid. */
@Composable
internal fun TvFavoritesContent(
    navController: NavController,
    favorites: List<FavoriteItem>,
    groups: List<FavoriteGroup>,
    // Round 74 (item 1): live chip counts (member ids that still
    // exist as favourites), derived in FavoritesScreen — the raw
    // stored ids kept counting deleted titles.
    playlistCounts: Map<String, Int>,
    selectedGroup: FavoriteGroup?,
    showHistory: Boolean,
    moveDialogOpen: Boolean,
    gridState: LazyGridState,
    historyState: LazyListState,
    restoreEmptyFocus: Boolean,
    restoreGroupFocus: Boolean,
    onEmptyRestored: () -> Unit,
    onGroupRestored: () -> Unit,
    // Round 75 (item 2): Favourites title search, state owned by
    // FavoritesScreen (transient, shared with phone). [favorites]
    // arrives already filtered; [hasUnfilteredFavorites] tells
    // "no matches" apart from "no favourites in this playlist".
    searchQuery: String,
    searchOpen: Boolean,
    hasUnfilteredFavorites: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpenChange: (Boolean) -> Unit,
    onTabSelected: (Boolean) -> Unit,
    onGroupSelected: (FavoriteGroup) -> Unit,
    onCreateGroup: () -> Unit,
    onDeleteAll: () -> Unit,
    onRenameGroup: (FavoriteGroup) -> Unit,
    onDeleteGroup: (FavoriteGroup) -> Unit,
    onMoveToGroup: (FavoriteItem) -> Unit,
    // Round 65 (item 5): pin/unpin from the card ⋮ menu (MENU / held OK).
    onTogglePin: (FavoriteItem) -> Unit,
    onFavoritesChanged: (List<FavoriteItem>) -> Unit,
    onGroupsReordered: (List<FavoriteGroup>) -> Unit,
    // Favorites sort + multi-select (state lives in FavoritesScreen).
    favoritesSort: FavoritesSort,
    onSortSelected: (FavoritesSort) -> Unit,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    onToggleSelectionMode: () -> Unit,
    onToggleSelect: (FavoriteItem) -> Unit,
    onExitSelection: () -> Unit,
    onRemoveSelected: () -> Unit,
    onMoveSelectedToGroup: () -> Unit
) {
    val context = LocalContext.current
    val columns = DeviceUtils.getGridColumns(context)
    val scrollSpace = rememberTvFocusScrollSpace()
    val scope = rememberCoroutineScope()
    val tracker = remember { TvGridRowTracker(scope) }
    val sidebar = LocalSidebarFocusRequester.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val headerFocus = remember { FocusRequester() }
    val favoritesTab = remember { FocusRequester() }
    val historyTab = remember { FocusRequester() }
    val groupFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }
    val cardRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var pendingCardKey by remember { mutableStateOf<String?>(null) }
    var pendingIndex by remember { mutableIntStateOf(0) }
    var removeCandidate by remember { mutableStateOf<FavoriteItem?>(null) }
    var previousTab by remember { mutableStateOf(showHistory) }

    // A switched-away lazy tab can be parked deep in its content, so its tab
    // button is not composed yet. On an actual tab change, reveal that real
    // action before requesting focus. A screen reload does not reset scroll.
    LaunchedEffect(showHistory) {
        if (previousTab != showHistory) {
            previousTab = showHistory
            if (showHistory) historyState.scrollToItem(0) else gridState.scrollToItem(1)
        }
        withFrameNanos { }
        try {
            (if (showHistory) historyTab else favoritesTab).requestFocus()
        } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
    }

    LaunchedEffect(restoreGroupFocus, restoreEmptyFocus, groups, favorites, selectedGroup, showHistory) {
        if (showHistory) return@LaunchedEffect
        if (restoreGroupFocus && groups.isNotEmpty()) {
            gridState.scrollToItem(2)
            withFrameNanos { }
            try { groupFocus.requestFocus() } catch (_: IllegalStateException) {
                try { favoritesTab.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            }
            onGroupRestored()
        }
        if (restoreEmptyFocus && favorites.isEmpty()) {
            gridState.scrollToItem(3)
            withFrameNanos { }
            try { firstCardFocus.requestFocus() } catch (_: IllegalStateException) {
                try { favoritesTab.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            }
            onEmptyRestored()
        }
    }

    // Keep the same card after a menu/dialog closes; if that card was removed or
    // left the selected group, focus its nearest remaining neighbour. Preserve
    // the current scroll position unless that neighbour is genuinely offscreen.
    LaunchedEffect(pendingCardKey, favorites, moveDialogOpen, removeCandidate, showHistory) {
        val wanted = pendingCardKey ?: return@LaunchedEffect
        if (showHistory || moveDialogOpen || removeCandidate != null) return@LaunchedEffect
        if (favorites.isEmpty()) {
            gridState.scrollToItem(3) // Full-width empty action after header/tabs/groups.
            withFrameNanos { }
            try { firstCardFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            pendingCardKey = null
            return@LaunchedEffect
        }
        val index = favorites.indexOfFirst { favoriteKey(it) == wanted }
            .takeIf { it >= 0 } ?: pendingIndex.coerceIn(0, favorites.lastIndex)
        val target = favoriteKey(favorites[index])
        if (gridState.layoutInfo.visibleItemsInfo.none { it.key == target }) {
            gridState.scrollToItem(index + 3)
        }
        repeat(4) {
            withFrameNanos { }
            val requester = cardRequesters[target]
            if (requester != null) {
                try {
                    requester.requestFocus()
                    pendingCardKey = null
                    return@LaunchedEffect
                } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            }
        }
    }

    if (removeCandidate != null) {
        val item = removeCandidate!!
        AlertDialog(
            onDismissRequest = { removeCandidate = null },
            title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
            text = { Text(stringResource(R.string.remove_favorite_confirm, TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), item.title, item.faTitle))) },
            confirmButton = {
                TextButton(modifier = Modifier.tvFocusBorder(CircleShape), onClick = {
                    StorageUtils.removeFavorite(context, item.id, item.type)
                    val updated = if (selectedGroup != null && !selectedGroup.isDefault)
                        StorageUtils.getFavoritesInGroup(context, selectedGroup.id)
                    else StorageUtils.loadAllFavorites(context)
                    onFavoritesChanged(updated)
                    removeCandidate = null
                    android.widget.Toast.makeText(context, context.getString(R.string.removed_from_favorites),
                        android.widget.Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removeCandidate = null },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    CompositionLocalProvider(LocalTvGridRowTracker provides tracker) {
    Column(Modifier.fillMaxSize()) {
    if (TV_PIN_HEADER) TvPinnedHeader {
        TvFavoritesMainHeader(navController, selectedGroup, showHistory, headerFocus)
    }
    if (showHistory) {
        LastWatchedPanel(
            modifier = Modifier.weight(1f).fillMaxSize().clipToBounds(),
            tvListState = historyState,
            tvHeader = { downTarget ->
                TvFavoritesHeaderAndTabs(
                    navController, selectedGroup, hasUnfilteredFavorites, showHistory,
                    favoritesTab, historyTab, downTarget,
                    onTabSelected, onCreateGroup, onDeleteAll, if (TV_PIN_HEADER) headerFocus else null
                )
            },
            tvTabFocus = historyTab,
            // Section navigation (not a plain push): Home may
            // already sit under Bookmarks, or Bookmarks may be
            // the startup section — either way this lands on
            // the Home root without stacking a duplicate
            // section a later rail switch could restore onto
            // the wrong section.
            tvEmptyAction = {
                AppScreens.navigateToSection(
                    navController, AppScreens.Home.route
                )
            },
            // Round 47, item 6: MENU / held OK in آخرین تماشاها → details.
            onOpenDetails = { entry ->
                navController.navigate(
                    if (entry.type == "movie") "single_movie/${entry.contentId}"
                    else "single_series/${entry.contentId}"
                )
            }
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.weight(1f).fillMaxSize().clipToBounds(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 32.dp, bottom = scrollSpace.bottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp) // Round 128, item 7: 16dp row gap
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.tvResetGridRowOnFocus()) {
                    TvFavoritesHeader(navController, selectedGroup, hasUnfilteredFavorites,
                        showHistory = false, onCreateGroup, onDeleteAll,
                        if (TV_PIN_HEADER) headerFocus else null,
                        searchQuery = searchQuery, searchOpen = searchOpen,
                        onSearchQueryChange = onSearchQueryChange,
                        onSearchOpenChange = onSearchOpenChange,
                        favoritesSort = favoritesSort, onSortSelected = onSortSelected,
                        selectionMode = selectionMode, selectedCount = selectedKeys.size,
                        onToggleSelectionMode = onToggleSelectionMode,
                        onRemoveSelected = onRemoveSelected,
                        onMoveSelectedToGroup = onMoveSelectedToGroup,
                        onExitSelection = onExitSelection)
                }
            }
            item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.tvResetGridRowOnFocus()) {
                    TvFavoritesTabs(showHistory = false, favoritesTab, historyTab,
                        if (groups.isNotEmpty()) groupFocus else firstCardFocus, onTabSelected)
                }
            }
            item(key = "groups", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.tvResetGridRowOnFocus()) {
                    TvFavoriteGroups(groups, playlistCounts, selectedGroup, favoritesTab, groupFocus, firstCardFocus,
                        onGroupSelected, onRenameGroup, onDeleteGroup, onGroupsReordered)
                }
            }
            if (favorites.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center) {
                        if (searchQuery.isNotBlank() && hasUnfilteredFavorites) {
                            // Round 75 (item 2): favourites exist
                            // but none match the search — distinct
                            // from empty favourites, and the clear
                            // action is the focusable way out.
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    stringResource(
                                        R.string.favorites_search_no_results),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    stringResource(
                                        R.string.favorites_search_no_results_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                                TextButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.focusRequester(firstCardFocus)
                                        .focusProperties {
                                            up = if (groups.isNotEmpty()) groupFocus
                                                else favoritesTab
                                            if (sidebar != null) {
                                                if (isRtl) right = sidebar
                                                else left = sidebar
                                            }
                                        }
                                        .tvFocusItem("favorites-search-clear")
                                        .tvBringIntoViewOnFocus()
                                        .tvFocusBorder(CircleShape)
                                        .padding(top = 12.dp)
                                ) {
                                    Icon(Icons.Default.Close,
                                        contentDescription = null)
                                    Text(stringResource(R.string.search_clear),
                                        modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        } else {
                            // Same section navigation as the
                            // history empty action above.
                            TextButton(onClick = {
                                AppScreens.navigateToSection(
                                    navController, AppScreens.Home.route
                                )
                            },
                                modifier = Modifier.focusRequester(firstCardFocus)
                                    .focusProperties {
                                        up = if (groups.isNotEmpty()) groupFocus else favoritesTab
                                        if (sidebar != null) {
                                            if (isRtl) right = sidebar else left = sidebar
                                        }
                                    }
                                    .tvFocusItem("favorites-empty")
                                    .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                                Icon(Icons.Default.Bookmark, contentDescription = null)
                                Text(stringResource(R.string.browse_movies),
                                    modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(favorites, key = { _, item -> favoriteKey(item) }) { index, favorite ->
                    val key = favoriteKey(favorite)
                    val requester = remember(key, index == 0) {
                        if (index == 0) firstCardFocus else FocusRequester()
                    }
                    DisposableEffect(key, requester) {
                        cardRequesters[key] = requester
                        onDispose { if (cardRequesters[key] === requester) cardRequesters.remove(key) }
                    }
                    CompositionLocalProvider(LocalTvGridRow provides index / columns) {
                    FavoriteItemCard(
                        favorite = favorite,
                        modifier = Modifier.tvPinFocusedRow(gridState, scrollSpace, index, columns, headerItems = 3)
                            .focusProperties {
                            if (index < columns) {
                                up = if (groups.isNotEmpty()) groupFocus else favoritesTab
                            }
                            if (index % columns == 0 && sidebar != null) {
                                if (isRtl) right = sidebar else left = sidebar
                            }
                        },
                        cardFocusRequester = requester,
                        thinTvFocus = true,
                        selected = favoriteKey(favorite) in selectedKeys,
                        onClick = {
                            if (selectionMode) {
                                onToggleSelect(favorite)
                            } else {
                                StorageUtils.saveFavoriteToDatabase(context, favorite)
                                when (favorite.type) {
                                    "movie" -> navController.navigate(AppScreens.SingleMovie.route.replace("{movieId}", favorite.id.toString()))
                                    "series" -> navController.navigate(AppScreens.SingleSeries.route.replace("{seriesId}", favorite.id.toString()))
                                }
                            }
                        },
                        onDelete = {
                            pendingCardKey = key
                            pendingIndex = index
                            removeCandidate = favorite
                        },
                        onMoveToGroup = { item ->
                            pendingCardKey = key
                            pendingIndex = index
                            onMoveToGroup(item)
                        },
                        onTogglePin = { item ->
                            // Pinning moves the card to the top block;
                            // pendingCardKey keeps focus on this same
                            // card in its new slot (see the effect
                            // above).
                            pendingCardKey = key
                            pendingIndex = index
                            onTogglePin(item)
                        }
                    )
                    }
                }
            }
        }
    }
    }
    }
}

internal fun favoriteKey(item: FavoriteItem): String = "${item.type}:${item.id}"

@Composable
internal fun TvFavoritesHeaderAndTabs(
    navController: NavController, selectedGroup: FavoriteGroup?, hasFavorites: Boolean,
    showHistory: Boolean, favoritesTab: FocusRequester, historyTab: FocusRequester,
    downTarget: FocusRequester?, onTabSelected: (Boolean) -> Unit,
    onCreateGroup: () -> Unit, onDeleteAll: () -> Unit,
    headerFocus: FocusRequester? = null,
    // Selection/sort are inert in the history view; defaults keep that call site unchanged.
    favoritesSort: FavoritesSort = FavoritesSort.CUSTOM,
    onSortSelected: (FavoritesSort) -> Unit = {},
    selectionMode: Boolean = false,
    selectedCount: Int = 0,
    onToggleSelectionMode: () -> Unit = {},
    onRemoveSelected: () -> Unit = {},
    onMoveSelectedToGroup: () -> Unit = {},
    onExitSelection: () -> Unit = {}
) {
    TvFavoritesHeader(navController, selectedGroup, hasFavorites, showHistory,
        onCreateGroup, onDeleteAll, headerFocus,
        favoritesSort = favoritesSort, onSortSelected = onSortSelected,
        selectionMode = selectionMode, selectedCount = selectedCount,
        onToggleSelectionMode = onToggleSelectionMode,
        onRemoveSelected = onRemoveSelected,
        onMoveSelectedToGroup = onMoveSelectedToGroup,
        onExitSelection = onExitSelection)
    TvFavoritesTabs(showHistory, favoritesTab, historyTab, downTarget, onTabSelected, headerFocus)
}

@Composable
private fun TvFavoritesMainHeader(navController: NavController, selectedGroup: FavoriteGroup?,
    showHistory: Boolean, logoFocus: FocusRequester? = null) {
    MainSectionHeader(
        // Round 69, item 6: same selected-playlist title as phone.
        title = favoritesHeaderTitle(
            showHistory = showHistory,
            selectedGroup = selectedGroup,
            historyTitle = stringResource(R.string.last_watched),
            allTitle = stringResource(R.string.favorites_all)
        ),
        navController = navController, logoFocusRequester = logoFocus
    )
}

@Composable
private fun TvFavoritesHeader(
    navController: NavController, selectedGroup: FavoriteGroup?, hasFavorites: Boolean,
    showHistory: Boolean, onCreateGroup: () -> Unit, onDeleteAll: () -> Unit,
    headerFocus: FocusRequester? = null,
    // Round 75 (item 2): search is inert in the history view;
    // defaults keep that call site unchanged.
    searchQuery: String = "",
    searchOpen: Boolean = false,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchOpenChange: (Boolean) -> Unit = {},
    favoritesSort: FavoritesSort = FavoritesSort.CUSTOM,
    onSortSelected: (FavoritesSort) -> Unit = {},
    selectionMode: Boolean = false,
    selectedCount: Int = 0,
    onToggleSelectionMode: () -> Unit = {},
    onRemoveSelected: () -> Unit = {},
    onMoveSelectedToGroup: () -> Unit = {},
    onExitSelection: () -> Unit = {}
) {
    // Round 75 (item 2): focus the search field only on the tap
    // that opens it. The header is a lazy-grid item, so a plain
    // requestInitialFocus=true would re-steal focus from a card
    // every time the header recomposes after scrolling; this
    // one-shot flag is consumed by the field's first composition
    // and resets with the header, so a recomposed header never
    // grabs focus on its own.
    var searchFocusPending by remember { mutableStateOf(false) }
    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocusPending = false
    }
    if (!TV_PIN_HEADER) TvFavoritesMainHeader(navController, selectedGroup, showHistory)
    if (!showHistory) {
        Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End) {
            val createInteraction = remember { MutableInteractionSource() }
            val createFocused by createInteraction.collectIsFocusedAsState()
            IconButton(onClick = onCreateGroup, interactionSource = createInteraction,
                modifier = Modifier.focusProperties { if (headerFocus != null) up = headerFocus }
                    .tvFocusItem("favorite-create").size(48.dp).tvBringIntoViewOnFocus()
                    .settingsFocusBorder(createFocused, CircleShape)) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.create_playlist),
                    tint = MaterialTheme.colorScheme.primary)
            }
            if (hasFavorites || searchQuery.isNotEmpty()) {
                // Round 75 (item 2): search toggle — opens the
                // native field row below; tapping again closes it
                // and clears the query (parent owns the state).
                val searchInteraction = remember { MutableInteractionSource() }
                val searchFocused by searchInteraction.collectIsFocusedAsState()
                IconButton(
                    onClick = {
                        if (!searchOpen) searchFocusPending = true
                        onSearchOpenChange(!searchOpen)
                    },
                    interactionSource = searchInteraction,
                    modifier = Modifier.focusProperties { if (headerFocus != null) up = headerFocus }
                        .tvFocusItem("favorite-search").size(48.dp).tvBringIntoViewOnFocus()
                        .settingsFocusBorder(searchFocused, CircleShape)) {
                    Icon(Icons.Default.Search,
                        contentDescription = stringResource(R.string.favorites_search),
                        tint = if (searchOpen || searchQuery.isNotBlank())
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (hasFavorites) {
                // Multi-select mode toggle.
                val selectInteraction = remember { MutableInteractionSource() }
                val selectFocused by selectInteraction.collectIsFocusedAsState()
                IconButton(onClick = onToggleSelectionMode, interactionSource = selectInteraction,
                    modifier = Modifier.focusProperties { if (headerFocus != null) up = headerFocus }
                        .tvFocusItem("favorite-select").size(48.dp).tvBringIntoViewOnFocus()
                        .settingsFocusBorder(selectFocused, CircleShape)) {
                    Icon(Icons.Default.CheckCircle,
                        contentDescription = stringResource(R.string.favorites_select),
                        tint = if (selectionMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // Sort: Custom (manual) / Newest added / Oldest added.
                var showSortMenu by remember { mutableStateOf(false) }
                Box {
                    val sortInteraction = remember { MutableInteractionSource() }
                    val sortFocused by sortInteraction.collectIsFocusedAsState()
                    IconButton(onClick = { showSortMenu = true }, interactionSource = sortInteraction,
                        modifier = Modifier.focusProperties { if (headerFocus != null) up = headerFocus }
                            .tvFocusItem("favorite-sort").size(48.dp).tvBringIntoViewOnFocus()
                            .settingsFocusBorder(sortFocused, CircleShape)) {
                        Icon(Icons.Default.Sort,
                            contentDescription = stringResource(R.string.favorites_sort),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    DropdownMenu(expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_custom)) },
                            leadingIcon = {
                                MenuActionIcon(favoritesSortIcon(FavoritesSort.CUSTOM))
                            },
                            modifier = Modifier.tvFocusBorder(),
                            onClick = { onSortSelected(FavoritesSort.CUSTOM); showSortMenu = false })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_newest_added)) },
                            leadingIcon = {
                                MenuActionIcon(favoritesSortIcon(FavoritesSort.NEWEST))
                            },
                            modifier = Modifier.tvFocusBorder(),
                            onClick = { onSortSelected(FavoritesSort.NEWEST); showSortMenu = false })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_oldest_added)) },
                            leadingIcon = {
                                MenuActionIcon(favoritesSortIcon(FavoritesSort.OLDEST))
                            },
                            modifier = Modifier.tvFocusBorder(),
                            onClick = { onSortSelected(FavoritesSort.OLDEST); showSortMenu = false })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_rating_low)) },
                            leadingIcon = {
                                MenuActionIcon(favoritesSortIcon(FavoritesSort.RATING_LOW))
                            },
                            modifier = Modifier.tvFocusBorder(),
                            onClick = { onSortSelected(FavoritesSort.RATING_LOW); showSortMenu = false })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_rating_high)) },
                            leadingIcon = {
                                MenuActionIcon(favoritesSortIcon(FavoritesSort.RATING_HIGH))
                            },
                            modifier = Modifier.tvFocusBorder(),
                            onClick = { onSortSelected(FavoritesSort.RATING_HIGH); showSortMenu = false })
                    }
                }
                val deleteInteraction = remember { MutableInteractionSource() }
                val deleteFocused by deleteInteraction.collectIsFocusedAsState()
                IconButton(onClick = onDeleteAll, interactionSource = deleteInteraction,
                    modifier = Modifier.focusProperties { if (headerFocus != null) up = headerFocus }
                        .tvFocusItem("favorite-delete-all").size(48.dp).tvBringIntoViewOnFocus()
                        .settingsFocusBorder(deleteFocused, CircleShape)) {
                    Icon(Icons.Default.Delete,
                        contentDescription = stringResource(R.string.delete_all_favorites),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        // Round 75 (item 2): the search field, only while open —
        // the native TvSearchField (leanback IME-safe, as in TV
        // Search / Live TV), filtering live as the query changes,
        // with a clear button while a query is typed. It lives
        // inside the header grid item, so grid item indices (and
        // every focus target below) are unchanged.
        if (searchOpen) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TvSearchField(
                    query = searchQuery,
                    placeholder = stringResource(R.string.favorites_search_hint),
                    modifier = Modifier.weight(1f),
                    onQueryChange = onSearchQueryChange,
                    onSearch = {},
                    requestInitialFocus = searchFocusPending
                )
                if (searchQuery.isNotEmpty()) {
                    val clearInteraction = remember { MutableInteractionSource() }
                    val clearFocused by clearInteraction.collectIsFocusedAsState()
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        interactionSource = clearInteraction,
                        modifier = Modifier.tvFocusItem("favorite-search-clear")
                            .size(48.dp).tvBringIntoViewOnFocus()
                            .settingsFocusBorder(clearFocused, CircleShape)) {
                        Icon(Icons.Default.Close,
                            contentDescription = stringResource(R.string.search_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        // Multi-select action bar (count + Remove / Move to playlist / Done).
        // The count is capped to one ellipsised line so it can never
        // squeeze the action buttons off-screen (phone had that exact
        // overflow: the count collapsed and Done was pushed out, 54573).
        if (selectionMode) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.favorites_selected_count, selectedCount)
                    .localizeDigits(LanguageUtils.getSavedLanguage(LocalContext.current)),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onRemoveSelected, enabled = selectedCount > 0,
                    modifier = Modifier.tvFocusItem("favorite-selection-remove").tvFocusBorder(CircleShape)) {
                    Icon(Icons.Default.Delete, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.favorite_delete))
                }
                TextButton(onClick = onMoveSelectedToGroup, enabled = selectedCount > 0,
                    modifier = Modifier.tvFocusItem("favorite-selection-move").tvFocusBorder(CircleShape)) {
                    Icon(Icons.Default.PlaylistPlay, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.favorite_move_playlist))
                }
                TextButton(onClick = onExitSelection,
                    modifier = Modifier.tvFocusItem("favorite-selection-done").tvFocusBorder(CircleShape)) {
                    Icon(Icons.Default.Check, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.favorites_done))
                }
            }
        }
        }
    }
}

@Composable
private fun TvFavoritesTabs(
    showHistory: Boolean, favoritesTab: FocusRequester, historyTab: FocusRequester,
    downTarget: FocusRequester?, onTabSelected: (Boolean) -> Unit,
    headerFocus: FocusRequester? = null
) {
    val sidebar = LocalSidebarFocusRequester.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(Modifier.fillMaxWidth().focusGroup().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LibraryTabButton(
            text = stringResource(R.string.favorites), selected = !showHistory,
            icon = Icons.Default.Bookmark,
            onClick = { onTabSelected(false) },
            modifier = Modifier.focusRequester(favoritesTab)
                .focusProperties {
                    if (downTarget != null) down = downTarget
                    if (headerFocus != null) up = headerFocus
                    if (sidebar != null) {
                        if (isRtl) right = sidebar else left = sidebar
                    }
                }
                .tvFocusItem("favorite-tab-playlists", initial = !showHistory)
                .tvBringIntoViewOnFocus()
        )
        LibraryTabButton(
            text = stringResource(R.string.last_watched), selected = showHistory,
            icon = Icons.Default.History,
            onClick = { onTabSelected(true) },
            modifier = Modifier.focusRequester(historyTab)
                .focusProperties {
                    if (downTarget != null) down = downTarget
                    if (headerFocus != null) up = headerFocus
                }
                .tvFocusItem("favorite-tab-history", initial = showHistory)
                .tvBringIntoViewOnFocus()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvFavoriteGroups(
    groups: List<FavoriteGroup>, playlistCounts: Map<String, Int>,
    selectedGroup: FavoriteGroup?,
    favoritesTab: FocusRequester, groupFocus: FocusRequester, firstCard: FocusRequester,
    onGroupSelected: (FavoriteGroup) -> Unit,
    onRenameGroup: (FavoriteGroup) -> Unit, onDeleteGroup: (FavoriteGroup) -> Unit,
    onGroupsReordered: (List<FavoriteGroup>) -> Unit
) {
    val context = LocalContext.current
    val sidebar = LocalSidebarFocusRequester.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Card(modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bookmark, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.playlists), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 8.dp).weight(1f))
            }
            LazyRow(Modifier.fillMaxWidth().focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(groups, key = { it.id }) { group ->
                    // Round 63 (item 3): the 4dp vertical breathing
                    // room lives on this wrapper, not on the chip
                    // Card — on the Card it sat inside the glass
                    // border / focus ring GlassCard appends, so both
                    // outlined a box 4dp taller than the fill top
                    // and bottom (same class as the phone chips).
                    Box(Modifier.padding(vertical = 4.dp)) {
                        var showGroupMenu by remember { mutableStateOf(false) }
                        val interaction = remember(group.id) { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        val groupRequester = if (selectedGroup?.id == group.id ||
                            selectedGroup == null && groups.firstOrNull()?.id == group.id)
                            Modifier.focusRequester(groupFocus) else Modifier
                        // Round 63 (item 3): clickable Surface's
                        // 48dp minimumInteractiveComponentSize sits
                        // between the caller's modifier and the fill,
                        // so the glass border outlined a taller box
                        // than the chip (worst on «همه», no ⋮). Off
                        // here; the Row's heightIn below keeps one
                        // exact height for every chip.
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                        ) {
                        Card(onClick = { onGroupSelected(group) }, interactionSource = interaction,
                            modifier = groupRequester
                                .focusProperties {
                                    up = favoritesTab; down = firstCard
                                    if (sidebar != null && groups.firstOrNull()?.id == group.id) {
                                        if (isRtl) right = sidebar else left = sidebar
                                    }
                                }
                                .tvFocusItem("favorite-group-${group.id}")
                                .tvBringIntoViewOnFocus()
                                .settingsFocusBorder(focused, RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            // Round 36 (C): NO elevation — the selected
                            // chip's container is the translucent
                            // primaryContainer (0.30 dark / 0.20 light in
                            // DEFAULT), and the 4dp elevation drew the
                            // white strip + black halo behind its text.
                            // Unselected was already 0dp.
                            // Round 63: elevation now actually
                            // passed as 0 (it was only this comment
                            // before, so DEFAULT still drew the 1dp
                            // card shadow around the chip).
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = 0.dp),
                            colors = if (selectedGroup?.id == group.id)
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary)
                            else CardDefaults.cardColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        ) {
                            Row(Modifier.heightIn(min = 56.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                // Round 63 (item 4): full-strength
                                // name, deliberately muted count —
                                // same colours as the phone chips,
                                // so name and number never read as
                                // one colour when unselected.
                                Text(
                                    group.displayName(),
                                    fontWeight = if (selectedGroup?.id == group.id)
                                        FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selectedGroup?.id == group.id)
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                // Round 74 (item 1): live count,
                                // as on the phone chips. Round 75
                                // (item 1): «همه» shows its total
                                // too (chipCounts), same style.
                                Text(
                                    text = (playlistCounts[group.id] ?: 0)
                                        .toString()
                                        .localizeDigits(
                                            LanguageUtils.getSavedLanguage(context)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedGroup?.id == group.id)
                                        MaterialTheme.colorScheme.primary
                                            .copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme
                                        .onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.padding(start = 6.dp, end = 2.dp)
                                )
                                if (!group.isDefault) {
                                    IconButton(onClick = { showGroupMenu = true },
                                        modifier = Modifier
                                            .focusProperties { up = favoritesTab; down = firstCard }
                                            .tvFocusItem("favorite-group-menu-${group.id}")
                                            .size(48.dp).tvFocusBorder(RoundedCornerShape(8.dp))) {
                                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.favorite_more_options),
                                            modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        } // LocalMinimumInteractiveComponentSize off (round 63)
                        DropdownMenu(expanded = showGroupMenu,
                            onDismissRequest = { showGroupMenu = false }) {
                            // Round 46 — remote-feasible playlist reorder:
                            // move one step earlier/later from the ⋮ menu
                            // (phone uses long-press drag). «همه» has no
                            // menu and stays pinned first; the move items
                            // hide at the bounds. Focus stays on this
                            // chip's keyed menu button as it shifts slot.
                            val groupIndex = groups.indexOfFirst { it.id == group.id }
                            if (!group.isDefault && groupIndex > 1) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playlist_move_earlier)) },
                                    leadingIcon = { MenuActionIcon(MoveEarlierIcon) },
                                    modifier = Modifier.tvFocusBorder(),
                                    onClick = {
                                        showGroupMenu = false
                                        val moved = FavoriteGroupOrder.move(
                                            groups, groupIndex, groupIndex - 1
                                        )
                                        StorageUtils.saveAllFavoriteGroups(context, moved)
                                        onGroupsReordered(moved)
                                    })
                            }
                            if (!group.isDefault && groupIndex in 1 until groups.lastIndex) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playlist_move_later)) },
                                    leadingIcon = { MenuActionIcon(MoveLaterIcon) },
                                    modifier = Modifier.tvFocusBorder(),
                                    onClick = {
                                        showGroupMenu = false
                                        val moved = FavoriteGroupOrder.move(
                                            groups, groupIndex, groupIndex + 1
                                        )
                                        StorageUtils.saveAllFavoriteGroups(context, moved)
                                        onGroupsReordered(moved)
                                    })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.rename)) },
                                leadingIcon = { MenuActionIcon(Icons.Default.Edit) },
                                modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                                onClick = { showGroupMenu = false; onRenameGroup(group) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = {
                                    MenuActionIcon(Icons.Default.Delete, destructive = true)
                                },
                                modifier = Modifier.tvFocusBorder(),
                                onClick = { showGroupMenu = false; onDeleteGroup(group) })
                        }
                    }
                }
            }
        }
    }
}
