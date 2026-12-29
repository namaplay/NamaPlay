package com.namaplay.app.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin as PushPinOutlined
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.CardDefaults
import com.namaplay.app.ui.theme.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.ScrollToTopButton
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.DragEdgeAutoScroll
import com.namaplay.app.components.pinScrollPositionForReorder
import com.namaplay.app.components.VerticalInsetRoundedShape
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.glassControlColor
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.components.PosterListRow
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.SeriesFollowTarget
import com.namaplay.app.notifications.SeriesFollowToggle
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.components.rememberGridColumns
import com.namaplay.app.components.rememberViewMode
import com.namaplay.app.components.rememberPosterLayoutScroll
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.FAVORITES_DEFAULT_GRID_COLUMNS
import com.namaplay.app.utils.GridSection
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteGroupOrder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FavoritesSort
import com.namaplay.app.data.model.filterFavoritesByTitle
import com.namaplay.app.data.model.reorderFavoritesForDrag
import com.namaplay.app.data.model.sortFavorites
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.ViewMode
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeTitleDigits
import java.util.UUID
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.favoritesSortIcon
import com.namaplay.app.components.DialogTitle
import androidx.compose.material.icons.filled.Refresh

/**
 * Display name of a playlist (round 6). The built-in "Favorites" group is
 * stored in favorite_groups.json under the English name "Favorites", and its
 * stable key is its id ("default"), not its name — so the stored name must
 * never be shown directly: in FA locale it rendered as hardcoded English
 * "Favorites" in the screen header and in the playlists-card chip
 * (screenshot 54620). The default group shows the localized
 * R.string.favorites ("علاقه‌مندی‌ها" in FA); user-created playlists show
 * their own name unchanged. Every place that displays a group name goes
 * through here.
 */
@Composable
fun FavoriteGroup.displayName(): String =
    if (isDefault) stringResource(R.string.favorites)
    // Display only: a Persian playlist name's digits render
    // Persian; the stored name (rename field, matching) is raw.
    else name.localizeTitleDigits(
        LanguageUtils.getSavedLanguage(LocalContext.current)
    )

/**
 * Round 69, item 6 — Favourites header title: the selected
 * playlist's name, «همه»/All for the default (all-favourites)
 * group — matching its chip — instead of always
 * «علاقه‌مندی‌ها». The history tab keeps its own title. A null
 * selection (no group loaded yet) reads as All, the view that is
 * actually shown. Pure, so the selection is unit-tested; the
 * header pill itself is unchanged (fixed height, title crossfade),
 * so switching playlists cannot shake or flash it.
 */
fun favoritesHeaderTitle(
    showHistory: Boolean,
    selectedGroup: FavoriteGroup?,
    historyTitle: String,
    allTitle: String
): String = when {
    showHistory -> historyTitle
    selectedGroup == null || selectedGroup.isDefault -> allTitle
    else -> selectedGroup.name
}

/** Localised label of the current favourites sort (menu + meta line). */
@Composable
fun favoritesSortLabel(sort: FavoritesSort): String = stringResource(
    when (sort) {
        FavoritesSort.CUSTOM -> R.string.favorites_sort_custom
        FavoritesSort.NEWEST -> R.string.favorites_sort_newest_added
        FavoritesSort.OLDEST -> R.string.favorites_sort_oldest_added
        FavoritesSort.RATING_LOW -> R.string.favorites_sort_rating_low
        FavoritesSort.RATING_HIGH -> R.string.favorites_sort_rating_high
    }
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(navController: NavController) {
    val context = LocalContext.current
    var showHistory by rememberSaveable { mutableStateOf(false) }
    // Only the TV route remembers the active playlist across destination reloads.
    var tvSelectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    // Round 60 (item 4): load synchronously for the FIRST frame. The
    // old emptyList() start + LaunchedEffect load rendered the
    // playlists card with «۰» and no chips (and the empty state)
    // until the effect ran — visible whenever the main thread was
    // busy, on every entry to the section (screenshot 3). The file
    // reads already ran on the main thread in that effect, so this
    // costs nothing extra; it only removes the unloaded frame.
    // groups therefore always holds at least «همه» (normalize), and
    // a 0 count can never render. On TV the remembered playlist is
    // restored the same way, so a deep grid is never measured
    // against a temporary empty list either.
    var groups by remember {
        mutableStateOf(StorageUtils.loadAllFavoriteGroups(context))
    }
    var selectedGroup by remember {
        mutableStateOf(
            (if (DeviceUtils.isTv(context))
                groups.firstOrNull { it.id == tvSelectedGroupId } else null)
                ?: groups.firstOrNull { it.isDefault } ?: groups.firstOrNull()
        )
    }
    var favorites by remember {
        mutableStateOf(
            if (selectedGroup != null && !selectedGroup!!.isDefault)
                StorageUtils.getFavoritesInGroup(context, selectedGroup!!.id)
            else StorageUtils.loadAllFavorites(context)
        )
    }
    // "N selected" counts render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(context)
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showMoveToGroupDialog by remember { mutableStateOf(false) }
    var focusEmptyAfterClear by remember { mutableStateOf(false) }
    var focusGroupAfterDelete by remember { mutableStateOf(false) }
    // Multi-select (item 1): selection mode + the selected "type:id" keys.
    var selectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Sort: manual drag order / added date / rating (round 59,
    // item 8). One global choice for the whole section («همه» and
    // every playlist), persisted across restarts and in backups.
    // Sorting only reorders the display; the stored manual order
    // is untouched, so returning to manual restores it exactly.
    var favoritesSort by remember { mutableStateOf(StorageUtils.getFavoritesSort(context)) }
    // Grid/list view + 2/3 columns: this section's OWN persisted
    // choices (round 59, item 1) — picking here no longer changes
    // Explore, and Explore picks no longer change Favourites.
    // Default 2 columns here (the round-8 Favourites look); wide
    // screens keep 3, TV keeps 6 via its own content.
    val (viewMode, applyViewModeChange) = rememberViewMode(GridSection.FAVORITES)
    val (gridColumns, applyGridColumnsChange) = rememberGridColumns(
        section = GridSection.FAVORITES,
        sectionDefault = FAVORITES_DEFAULT_GRID_COLUMNS,
        wideColumns = 3
    )
    var showRemoveSelectedDialog by remember { mutableStateOf(false) }
    // Move-to-playlist dialog now works on a list (1 item from a card menu,
    // or all selected items from multi-select).
    var moveItems by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    // Round 75 (item 2): Favourites title search. Transient by
    // design — plain remember (not saveable, never persisted), so
    // leaving the section clears it; switching to Last Watched
    // clears it too (search is Favourites-only, never CW/history).
    // It filters whichever playlist is selected («همه» included)
    // and stays applied across playlist switches until cleared.
    var favoritesSearchQuery by remember { mutableStateOf("") }
    var favoritesSearchOpen by remember { mutableStateOf(false) }
    // Round 121: All / Movies / Series filter under the tabs,
    // Last Watched tab only (Jason clarified: not in the
    // Favourites tab). Transient (plain remember).
    var typeFilter by remember {
        mutableStateOf(FavoritesHeaderLogic.TypeFilter.ALL)
    }
    val favoritesSearchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun closeFavoritesSearch() {
        favoritesSearchQuery = ""
        favoritesSearchOpen = false
        focusManager.clearFocus()
    }
    // Focus the slim field as it expands (phone; TV uses the
    // native field's own initial focus). Keyed on the open flag
    // only, so a header branch switch (empty <-> populated) while
    // searching never re-pops the keyboard.
    LaunchedEffect(favoritesSearchOpen) {
        if (favoritesSearchOpen && !DeviceUtils.isTv(context)) {
            withFrameNanos { }
            try { favoritesSearchFocus.requestFocus() }
            catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
    }
    // Display order: the manual (drag) order is the file order; date sorts
    // only reorder the displayed list (see sortFavorites). Pinned titles
    // (round 65, item 5) always lead the display, in «همه» and in every
    // playlist; manual drag is clamped inside each pin group
    // (reorderFavoritesForDrag), so a drag can never break pinned-first.
    // Round 75 (item 2): search filters AFTER sorting, so the
    // active sort and pinned-first order survive filtering exactly.
    val displayedFavorites = remember(
        favorites, favoritesSort, favoritesSearchQuery
    ) {
        filterFavoritesByTitle(
            sortFavorites(favorites, favoritesSort),
            favoritesSearchQuery
        )
    }
    // Round 74 (item 1): chip counts derived from the LIVE
    // favourites (all of them, not the playlist subset on screen),
    // never the raw stored member ids — a deleted title stops
    // counting immediately, including memberships orphaned before
    // the delete paths learned to prune. Recomputed whenever the
    // shown list or the playlists change, i.e. after every delete.
    // Round 75 (item 1): chipCounts also gives «همه» its total
    // (every favourite), derived the same live way.
    val playlistCounts = remember(groups, favorites) {
        FavoriteGroupOrder.chipCounts(
            groups, StorageUtils.loadAllFavorites(context)
        )
    }
    // Drag reorder is only safe in the "All favorites" view: in a playlist
    // view `favorites` is a subset, and saving it would drop the rest.
    // Round 75 (item 2): also never while searching — displayed
    // indices are filtered indices, so a drag would reorder the
    // wrong titles in the stored list.
    val canReorder = (selectedGroup == null || selectedGroup!!.isDefault) &&
        favoritesSearchQuery.isBlank()
    fun exitSelection() {
        selectionMode = false
        selectedKeys = emptySet()
    }
    fun toggleSelect(item: FavoriteItem) {
        val key = favoriteKey(item)
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
        if (selectedKeys.isEmpty()) selectionMode = false
    }
    /**
     * Round 93 (item 3): long-press a poster enters selection
     * with that title selected; long-pressing while already
     * selecting toggles the title (the tap behaviour).
     */
    fun longPressSelect(item: FavoriteItem) {
        if (!selectionMode) {
            selectionMode = true
            selectedKeys = setOf(favoriteKey(item))
        } else {
            toggleSelect(item)
        }
    }
    /** Bulk remove (safe in any view: reloads the full file first). */
    fun removeSelected() {
        val full = StorageUtils.loadAllFavorites(context)
            .filterNot { favoriteKey(it) in selectedKeys }
        // Round 63 (item 1): the one whole-file write allowed to drop
        // titles — every other saveAllFavorites preserves on-disk
        // favourites missing from the in-memory list.
        StorageUtils.saveAllFavorites(context, full, allowDroppingKeys = selectedKeys)
        // Round 74 (item 1): the bulk remove pruned the deleted
        // titles' membership on disk; reload the playlists so the
        // chips reset in this same frame, not on the next entry.
        groups = StorageUtils.loadAllFavoriteGroups(context)
        favorites = if (selectedGroup != null && !selectedGroup!!.isDefault)
            StorageUtils.getFavoritesInGroup(context, selectedGroup!!.id) else full
        exitSelection()
    }
    /**
     * Pin/unpin one title (round 65, item 5) from its card ⋮ menu —
     * grid, list and TV all land here. The write goes through the
     * full file (safe in a playlist view, guards intact), then the
     * current view reloads so the card moves to/from the pinned
     * block at the top immediately.
     */
    fun togglePin(item: FavoriteItem) {
        StorageUtils.toggleFavoritePinned(context, item.id, item.type)
        favorites = if (selectedGroup != null && !selectedGroup!!.isDefault)
            StorageUtils.getFavoritesInGroup(context, selectedGroup!!.id)
        else StorageUtils.loadAllFavorites(context)
    }
    
    // Saved across tab switches; keys keep the first visible TV card stable on reload.
    val tvGridState = rememberLazyGridState()
    val tvHistoryState = rememberLazyListState()
    // Round 77, item 2: phone grid/list states hoisted for the
    // scroll-to-top disc overlay (also keeps each view's scroll
    // position across a grid/list switch).
    val phoneFavGridState = rememberLazyGridState()
    val phoneFavListState = rememberLazyListState()
    // Round 121: hoisted so the Last Watched scroll drives
    // the same tabs+filter collapse as the favourites lists.
    val phoneHistoryListState = rememberLazyListState()
    // Round 138, item 2: grid/list + 2/3 switches keep the first
    // visible item instead of jumping to the top (see
    // PosterLayoutScroll). Wraps the round-77 hoisted states
    // above, so the scroll-to-top disc and header collapse keep
    // reading them; no header items precede the posters here.
    val layoutScroll = rememberPosterLayoutScroll(
        headerItems = 0,
        gridState = phoneFavGridState,
        listState = phoneFavListState
    )
    val onViewModeChange: (ViewMode) -> Unit = { target ->
        layoutScroll.switchViewMode(viewMode, target, applyViewModeChange)
    }
    val onGridColumnsChange: (Int) -> Unit = { target ->
        layoutScroll.switchGridColumns(
            viewMode, gridColumns, target, applyGridColumnsChange)
    }
    layoutScroll.RestoreEffect(viewMode, gridColumns)

    // Round 93 (item 5) + round 105: the segmented tabs
    // AND the chips row (with search / sort / overflow, and
    // the open search field) collapse together while
    // scrolling down and restore on scroll up / at the
    // top, like Downloads' tabs + search; only the header
    // pill stays pinned and never moves. Hysteresis lives
    // in FavoritesHeaderLogic.onScroll so small wobbles
    // cannot flap the header, and headerCollapsed is the
    // one decision every row reads. Phone only in effect
    // (TV has its own content); round 121 the history tab
    // collapses the same way, and only the empty states
    // always show the whole header.
    var tabsCollapse by remember {
        mutableStateOf(FavoritesHeaderLogic.CollapseState())
    }
    val tabsCollapseThresholdPx = with(LocalDensity.current) {
        FavoritesHeaderLogic.COLLAPSE_THRESHOLD_DP.dp.toPx()
    }
    // Round 121: switching tab or type filter starts with
    // the whole header shown; the new list then collapses
    // it again as it scrolls down.
    LaunchedEffect(showHistory, typeFilter) {
        tabsCollapse = FavoritesHeaderLogic.CollapseState()
    }
    LaunchedEffect(viewMode, showHistory) {
        snapshotFlow {
            when {
                showHistory ->
                    phoneHistoryListState.firstVisibleItemIndex to
                        phoneHistoryListState.firstVisibleItemScrollOffset
                viewMode == ViewMode.LIST ->
                    phoneFavListState.firstVisibleItemIndex to
                        phoneFavListState.firstVisibleItemScrollOffset
                else ->
                    phoneFavGridState.firstVisibleItemIndex to
                        phoneFavGridState.firstVisibleItemScrollOffset
            }
        }.collect { (index, offset) ->
            tabsCollapse = FavoritesHeaderLogic.onScroll(
                state = tabsCollapse,
                positionPx = FavoritesHeaderLogic.scrollPositionPx(index, offset),
                atTop = index == 0 && offset == 0,
                thresholdPx = tabsCollapseThresholdPx
            )
        }
    }

    // Round 60 (item 4): initial data is loaded synchronously above;
    // keep the TV remembered-playlist id in step with the restored
    // selection (the old LaunchedEffect load did this).
    LaunchedEffect(Unit) {
        if (DeviceUtils.isTv(context)) tvSelectedGroupId = selectedGroup?.id
    }
    
    // Confirmation dialog for deleting all favorites
    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { DialogTitle(stringResource(R.string.delete_all_favorites), Icons.Default.Delete, destructive = true) },
            text = { Text(stringResource(R.string.delete_all_favorites_message)) },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        StorageUtils.clearAllFavorites(context)
                        // Round 74 (item 1): delete-all emptied every
                        // playlist's membership; reload so the chips
                        // reset to ۰ now (the playlists themselves
                        // stay, so the playlists-count badge is
                        // unchanged). Selection stays where it was.
                        groups = StorageUtils.loadAllFavoriteGroups(context)
                        selectedGroup = groups.firstOrNull {
                            it.id == selectedGroup?.id
                        } ?: groups.firstOrNull { it.isDefault }
                        favorites = emptyList()
                        if (DeviceUtils.isTv(context)) focusEmptyAfterClear = true
                        showDeleteAllDialog = false
                        // Show toast
                        android.widget.Toast.makeText(context, context.getString(R.string.all_favorites_deleted), android.widget.Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAllDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Dialog for creating a new group
    if (showCreateGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        
        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            title = { DialogTitle(stringResource(R.string.create_playlist), Icons.Default.PlaylistPlay) },
            text = {
                if (DeviceUtils.isTv(context)) {
                    TvSearchField(query = groupName,
                        placeholder = stringResource(R.string.playlist_name_hint),
                        onQueryChange = { groupName = it },
                        onSearch = {}, requestInitialFocus = true)
                } else OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text(stringResource(R.string.playlist_name_hint)) },
                    modifier = Modifier.tvDialogInitialFocus().fillMaxWidth()
                        .tvFocusBorder(RoundedCornerShape(12.dp)),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)),
                    singleLine = true, // Prevent new lines
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (groupName.isNotBlank()) {
                                // Check if group with same name already exists
                                val existingGroup = groups.find { 
                                    it.name.equals(groupName, ignoreCase = true) && !it.isDefault
                                }
                                
                                if (existingGroup == null) {
                                    val newGroup = FavoriteGroup(
                                        id = UUID.randomUUID().toString(),
                                        name = groupName,
                                        isDefault = false
                                    )
                                    StorageUtils.saveFavoriteGroup(context, newGroup)
                                    groups = StorageUtils.loadAllFavoriteGroups(context)
                                    showCreateGroupDialog = false
                                    groupName = ""
                                    // Show success message
                                    android.widget.Toast.makeText(
                                        context, 
                                        context.getString(R.string.playlist_created), 
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    // Show error message
                                    android.widget.Toast.makeText(
                                        context, 
                                        context.getString(R.string.playlist_name_exists), 
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        if (groupName.isNotBlank()) {
                            // Check if group with same name already exists
                            val existingGroup = groups.find { 
                                it.name.equals(groupName, ignoreCase = true) && !it.isDefault
                            }
                            
                            if (existingGroup == null) {
                                val newGroup = FavoriteGroup(
                                    id = UUID.randomUUID().toString(),
                                    name = groupName,
                                    isDefault = false
                                )
                                StorageUtils.saveFavoriteGroup(context, newGroup)
                                groups = StorageUtils.loadAllFavoriteGroups(context)
                                showCreateGroupDialog = false
                                groupName = ""
                                // Show success message
                                android.widget.Toast.makeText(
                                    context, 
                                    context.getString(R.string.playlist_created), 
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                // Show error message
                                android.widget.Toast.makeText(
                                    context, 
                                    context.getString(R.string.playlist_name_exists), 
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    enabled = groupName.isNotBlank()
                ) {
                    Text(stringResource(R.string.create))
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = { showCreateGroupDialog = false }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Dialog for renaming a group
    var showRenameGroupDialog by remember { mutableStateOf(false) }
    var groupToRename by remember { mutableStateOf<FavoriteGroup?>(null) }
    var newGroupName by remember { mutableStateOf("") }
    
    if (showRenameGroupDialog && groupToRename != null) {
        AlertDialog(
            onDismissRequest = { showRenameGroupDialog = false },
            title = { DialogTitle(stringResource(R.string.rename_playlist), Icons.Default.Edit) },
            text = {
                if (DeviceUtils.isTv(context)) {
                    TvSearchField(query = newGroupName,
                        placeholder = stringResource(R.string.playlist_new_name_hint),
                        onQueryChange = { newGroupName = it },
                        onSearch = {}, requestInitialFocus = true)
                } else OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    label = { Text(stringResource(R.string.playlist_new_name_hint)) },
                    modifier = Modifier.tvDialogInitialFocus().fillMaxWidth()
                        .tvFocusBorder(RoundedCornerShape(12.dp)),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (newGroupName.isNotBlank() && groupToRename != null) {
                                // Check if another group with same name already exists
                                val existingGroup = groups.find { 
                                    it.id != groupToRename!!.id && 
                                    it.name.equals(newGroupName, ignoreCase = true) && 
                                    !it.isDefault
                                }
                                
                                if (existingGroup == null) {
                                    val updatedGroup = groupToRename!!.copy(name = newGroupName)
                                    StorageUtils.saveFavoriteGroup(context, updatedGroup)
                                    groups = StorageUtils.loadAllFavoriteGroups(context)
                                    if (DeviceUtils.isTv(context) && selectedGroup?.id == updatedGroup.id)
                                        selectedGroup = groups.firstOrNull { it.id == updatedGroup.id }
                                    showRenameGroupDialog = false
                                    groupToRename = null
                                    newGroupName = ""
                                    // Show success message
                                    android.widget.Toast.makeText(
                                        context, 
                                        context.getString(R.string.playlist_renamed), 
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    // Show error message
                                    android.widget.Toast.makeText(
                                        context, 
                                        context.getString(R.string.playlist_name_exists), 
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        if (newGroupName.isNotBlank() && groupToRename != null) {
                            // Check if another group with same name already exists
                            val existingGroup = groups.find { 
                                it.id != groupToRename!!.id && 
                                it.name.equals(newGroupName, ignoreCase = true) && 
                                !it.isDefault
                            }
                            
                            if (existingGroup == null) {
                                val updatedGroup = groupToRename!!.copy(name = newGroupName)
                                StorageUtils.saveFavoriteGroup(context, updatedGroup)
                                groups = StorageUtils.loadAllFavoriteGroups(context)
                                if (DeviceUtils.isTv(context) && selectedGroup?.id == updatedGroup.id)
                                    selectedGroup = groups.firstOrNull { it.id == updatedGroup.id }
                                showRenameGroupDialog = false
                                groupToRename = null
                                newGroupName = ""
                                // Show success message
                                android.widget.Toast.makeText(
                                    context, 
                                    context.getString(R.string.playlist_renamed), 
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                // Show error message
                                android.widget.Toast.makeText(
                                    context, 
                                    context.getString(R.string.playlist_name_exists), 
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    enabled = newGroupName.isNotBlank()
                ) {
                    Text(stringResource(R.string.rename))
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = { 
                        showRenameGroupDialog = false
                        groupToRename = null
                        newGroupName = ""
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Dialog for deleting a group
    var showDeleteGroupDialog by remember { mutableStateOf(false) }
    var groupToDelete by remember { mutableStateOf<FavoriteGroup?>(null) }
    
    if (showDeleteGroupDialog && groupToDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteGroupDialog = false },
            title = { DialogTitle(stringResource(R.string.delete_playlist), Icons.Default.Delete, destructive = true) },
            text = { 
                Text(stringResource(R.string.delete_playlist_message, groupToDelete!!.name.localizeTitleDigits(language))) 
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        if (groupToDelete != null) {
                            StorageUtils.removeFavoriteGroup(context, groupToDelete!!.id)
                            groups = StorageUtils.loadAllFavoriteGroups(context)
                            if (DeviceUtils.isTv(context)) focusGroupAfterDelete = true
                            
                            // If the deleted group was the selected group, switch to default
                            if (selectedGroup?.id == groupToDelete!!.id) {
                                selectedGroup = groups.firstOrNull { it.isDefault }
                                if (DeviceUtils.isTv(context)) tvSelectedGroupId = selectedGroup?.id
                                favorites = StorageUtils.loadAllFavorites(context)
                            }
                            
                            showDeleteGroupDialog = false
                            groupToDelete = null
                            // Show success message
                            android.widget.Toast.makeText(
                                context, 
                                context.getString(R.string.playlist_deleted), 
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showDeleteGroupDialog = false
                        groupToDelete = null
                    },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Dialog for moving item(s) to groups (multi-select)
    if (showMoveToGroupDialog && moveItems.isNotEmpty()) {
        val itemsToMove = moveItems
        var selectedGroups by remember { mutableStateOf<List<String>>(emptyList()) }

        // Initialize with the playlists that contain ALL items being moved.
        LaunchedEffect(itemsToMove) {
            val common = groups.filter { !it.isDefault }.filter { group ->
                itemsToMove.all { StorageUtils.isFavoriteInGroup(context, group.id, it.id, it.type) }
            }
            selectedGroups = common.map { it.id }
        }
        
        AlertDialog(
            onDismissRequest = { showMoveToGroupDialog = false },
            title = { DialogTitle(stringResource(R.string.select_playlists), Icons.Default.PlaylistPlay) },
            text = {
                LazyColumn {
                    items(groups.filter { !it.isDefault }, key = { it.id }) { group ->
                        val isChecked = selectedGroups.contains(group.id)
                        Row(
                            modifier = Modifier.fillMaxWidth().tvFocusBorder(RoundedCornerShape(0.dp))
                                .clickable {
                                    selectedGroups = if (isChecked)
                                        selectedGroups.filter { it != group.id }
                                    else selectedGroups + group.id
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // The row is the only focus target; OK on the checkbox toggles the row.
                            androidx.compose.material3.Checkbox(checked = isChecked,
                                onCheckedChange = null)
                            Icon(Icons.Default.PlaylistPlay, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp).size(18.dp))
                            Text(
                                text = group.name.localizeTitleDigits(language),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        // Update group memberships for every item being moved:
                        // checked playlists gain all of them, unchecked ones lose them.
                        groups.filter { !it.isDefault }.forEach { group ->
                            itemsToMove.forEach { item ->
                                if (selectedGroups.contains(group.id)) {
                                    // Add to group if not already there
                                    if (!StorageUtils.isFavoriteInGroup(context, group.id, item.id, item.type)) {
                                        StorageUtils.addFavoriteToGroup(context, group.id, item.id, item.type)
                                    }
                                } else {
                                    // Remove from group if it was there
                                    if (StorageUtils.isFavoriteInGroup(context, group.id, item.id, item.type)) {
                                        StorageUtils.removeFavoriteFromGroup(context, group.id, item.id, item.type)
                                    }
                                }
                            }
                        }

                        // Refresh data
                        groups = StorageUtils.loadAllFavoriteGroups(context)
                        favorites = if (selectedGroup != null && !selectedGroup!!.isDefault) {
                            StorageUtils.getFavoritesInGroup(context, selectedGroup!!.id)
                        } else {
                            StorageUtils.loadAllFavorites(context)
                        }

                        // Multi-select ends after the move.
                        exitSelection()
                        showMoveToGroupDialog = false
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMoveToGroupDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Confirmation dialog for removing all selected favorites at once.
    if (showRemoveSelectedDialog && selectedKeys.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showRemoveSelectedDialog = false },
            title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
            text = { Text(stringResource(R.string.favorites_remove_selected, selectedKeys.size)
                .localizeDigits(language)) },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tvFocusBorder(CircleShape),
                    onClick = {
                        removeSelected()
                        showRemoveSelectedDialog = false
                        android.widget.Toast.makeText(context, context.getString(R.string.removed_from_favorites),
                            android.widget.Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveSelectedDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Data is loaded synchronously above (round 60, item 4), so
    // there is no loading frame to show on phone or TV.
    if (DeviceUtils.isTv(context)) {
        TvFavoritesContent(
            navController = navController, favorites = displayedFavorites, groups = groups,
            playlistCounts = playlistCounts,
            selectedGroup = selectedGroup, showHistory = showHistory,
            moveDialogOpen = showMoveToGroupDialog,
            gridState = tvGridState, historyState = tvHistoryState,
            restoreEmptyFocus = focusEmptyAfterClear,
            restoreGroupFocus = focusGroupAfterDelete,
            onEmptyRestored = { focusEmptyAfterClear = false },
            onGroupRestored = { focusGroupAfterDelete = false },
            // Round 75 (item 2): search state lives here so phone
            // and TV filter identically; hasUnfilteredFavorites
            // lets TV tell "no matches" from "no favourites".
            searchQuery = favoritesSearchQuery,
            searchOpen = favoritesSearchOpen,
            hasUnfilteredFavorites = favorites.isNotEmpty(),
            onSearchQueryChange = { favoritesSearchQuery = it },
            onSearchOpenChange = { open ->
                if (open) favoritesSearchOpen = true else closeFavoritesSearch()
            },
            onTabSelected = {
                // Search never carries into Last Watched.
                if (it) closeFavoritesSearch()
                showHistory = it
            },
            onGroupSelected = { group ->
                selectedGroup = group
                tvSelectedGroupId = group.id
                // Round 63 (item 1): switching re-reads the playlists
                // so chips/counts always match disk and any earlier
                // in-memory loss heals on the next tap — but a
                // default-only fresh read never wipes held playlists.
                groups = FavoriteGroupOrder.groupsAfterSwitch(
                    groups, StorageUtils.loadAllFavoriteGroups(context)
                )
                favorites = if (group.isDefault) StorageUtils.loadAllFavorites(context)
                    else StorageUtils.getFavoritesInGroup(context, group.id)
            },
            onCreateGroup = { showCreateGroupDialog = true },
            onDeleteAll = { showDeleteAllDialog = true },
            onRenameGroup = { group ->
                groupToRename = group
                newGroupName = group.name
                showRenameGroupDialog = true
            },
            onDeleteGroup = { group ->
                groupToDelete = group
                showDeleteGroupDialog = true
            },
            onMoveToGroup = { item ->
                moveItems = listOf(item)
                showMoveToGroupDialog = true
            },
            onTogglePin = { togglePin(it) },
            onFavoritesChanged = { favorites = it },
            onGroupsReordered = { groups = it },
            favoritesSort = favoritesSort,
            onSortSelected = { sort ->
                favoritesSort = sort
                StorageUtils.setFavoritesSort(context, sort)
            },
            selectionMode = selectionMode,
            selectedKeys = selectedKeys,
            onToggleSelectionMode = {
                selectionMode = !selectionMode
                if (!selectionMode) selectedKeys = emptySet()
            },
            onToggleSelect = { toggleSelect(it) },
            onExitSelection = { exitSelection() },
            onRemoveSelected = { showRemoveSelectedDialog = true },
            onMoveSelectedToGroup = {
                moveItems = favorites.filter { favoriteKey(it) in selectedKeys }
                showMoveToGroupDialog = true
            }
        )
    } else {
        // Round 61 (item 1): the header area was five stacked blocks
        // (header pill, two-row toolbar card, tabs pill, count/hint
        // lines, playlists card) taking over half the screen. It is
        // now: header pill + slim tabs here, ONE icon toolbar row and
        // ONE playlist chip strip in playlistHeader below. No function
        // was removed — see the toolbar/strip comments there.
        // onClearHistory is non-null only from LastWatchedPanel while
        // history records exist: it opens that panel's existing
        // clear confirmation. Bookmarks passes null (playlistHeader),
        // so no trash disc ever appears there.
        val commonHeader: @Composable (onClearHistory: (() -> Unit)?) -> Unit =
            { onClearHistory ->
            Column {
                AnimatedVisibility(
                    visible = true,
                    // Round 62: header is always visible; no entrance
                    // animation (was 300ms fade+slide on first frame).
                    enter = EnterTransition.None,
                    exit = ExitTransition.None
                ) {
                    MainSectionHeader(
                        // Round 69, item 6: selected playlist name
                        // («همه» for All), not always «علاقه‌مندی‌ها».
                        title = favoritesHeaderTitle(
                            showHistory = showHistory,
                            selectedGroup = selectedGroup,
                            historyTitle = stringResource(R.string.last_watched),
                            allTitle = stringResource(R.string.favorites_all)
                        ).localizeTitleDigits(language),
                        navController = navController
                    )
                }
                // Segmented pill switcher (round 59, item 4).
                // Round 93 (items 1+5) + round 105: low tabs
                // (34dp in a 2dp-padded pill, active tab
                // filled as before) that collapse on scroll
                // down and restore on scroll up / at the top
                // TOGETHER with the chips row below (same
                // headerCollapsed decision, same animation);
                // the header pill never moves. Side padding
                // matches the header pill's halved 8dp margin
                // so the rows align. History and the empty
                // states always show the whole header.
                val tabsCollapsed = FavoritesHeaderLogic
                    .headerCollapsed(
                        collapseStateCollapsed = tabsCollapse.collapsed,
                        // History records live in the panel; its
                        // list simply cannot scroll (hence cannot
                        // collapse) while it is empty/short, and
                        // shrinking to the top restores the header.
                        hasContent = showHistory || favorites.isNotEmpty(),
                        hasDisplayed = showHistory ||
                            displayedFavorites.isNotEmpty()
                    )
                val tabsReducedMotion = rememberReducedMotion()
                AnimatedVisibility(
                    visible = !tabsCollapsed,
                    enter = if (tabsReducedMotion) EnterTransition.None
                        else expandVertically(tween(220)) + fadeIn(tween(220)),
                    exit = if (tabsReducedMotion) ExitTransition.None
                        else shrinkVertically(tween(220)) + fadeOut(tween(180))
                ) {
                Column {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 4.dp)
                        .clip(PillShape)
                        .background(chromePillColor())
                        .glassChrome(PillShape)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactLibraryTab(
                        text = stringResource(R.string.favorites), selected = !showHistory,
                        icon = Icons.Default.Bookmark,
                        onClick = { showHistory = false },
                        modifier = Modifier.tvFocusItem("favorite-tab-playlists").weight(1f)
                    )
                    CompactLibraryTab(
                        text = stringResource(R.string.last_watched), selected = showHistory,
                        icon = Icons.Default.History,
                        // Round 75 (item 2): search is
                        // Favourites-only; it never carries into
                        // Last Watched (and is gone on return).
                        onClick = {
                            closeFavoritesSearch()
                            showHistory = true
                        },
                        modifier = Modifier.tvFocusItem("favorite-tab-history").weight(1f)
                    )
                }
                // Round 121: All / Movies / Series filter,
                // directly under the tabs, same segmented
                // pill, Last Watched tab only; inside the
                // same AnimatedVisibility so tabs and
                // filter hide on scroll down and restore
                // together on scroll up / at the top.
                if (showHistory) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 4.dp)
                        .clip(PillShape)
                        .background(chromePillColor())
                        .glassChrome(PillShape)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactLibraryTab(
                        text = stringResource(R.string.library_filter_all),
                        selected = typeFilter ==
                            FavoritesHeaderLogic.TypeFilter.ALL,
                        icon = Icons.Default.GridView,
                        onClick = {
                            typeFilter = FavoritesHeaderLogic.TypeFilter.ALL
                        },
                        modifier = Modifier
                            .tvFocusItem("favorite-filter-all").weight(1f)
                    )
                    CompactLibraryTab(
                        text = stringResource(R.string.library_filter_movies),
                        selected = typeFilter ==
                            FavoritesHeaderLogic.TypeFilter.MOVIES,
                        icon = Icons.Default.Movie,
                        onClick = {
                            typeFilter = FavoritesHeaderLogic.TypeFilter.MOVIES
                        },
                        modifier = Modifier
                            .tvFocusItem("favorite-filter-movies").weight(1f)
                    )
                    CompactLibraryTab(
                        text = stringResource(R.string.library_filter_series),
                        selected = typeFilter ==
                            FavoritesHeaderLogic.TypeFilter.SERIES,
                        icon = Icons.Default.Tv,
                        onClick = {
                            typeFilter = FavoritesHeaderLogic.TypeFilter.SERIES
                        },
                        modifier = Modifier
                            .tvFocusItem("favorite-filter-series").weight(1f)
                    )
                    // Compact trash disc at the END of the filter row
                    // (logical end: fa left, en right), same 34dp
                    // height as the tabs, replacing the old full-width
                    // «پاک کردن آخرین تماشاها» pill row under it.
                    // Last Watched only, and only while records exist
                    // (the panel passes null otherwise); tap opens the
                    // existing confirmation dialog in the panel.
                    onClearHistory?.let { clearHistory ->
                        FavoritesIconAction(
                            icon = Icons.Default.Delete,
                            contentDescription = stringResource(
                                R.string.history_clear_all),
                            danger = true,
                            size = 34.dp,
                            focusId = "history-clear",
                            onClick = clearHistory
                        )
                    }
                }
                }
                }
                }
            }
        }
        val playlistHeader: @Composable () -> Unit = {
            // Round 46 — playlist chip drag reorder (phone). Long-press a
            // non-default chip and drag horizontally; «همه» (default) has no
            // drag detector and stays pinned first. Math is in physical
            // pixels with the sign flipped for RTL: slot positions are
            // computed in logical (index) order from measured chip widths,
            // and a physical drag delta is negated in RTL, where a later
            // index sits further LEFT. Neighbours swap one at a time as
            // the dragged chip's centre enters their slot (round 49:
            // earlier than centre-crossing), and the offset is
            // reduced by the slot shift so the chip stays under the finger
            // (same pattern as DraggableFavoriteItem). Release persists the
            // whole order; cancel reverts to the pre-drag order. Selection
            // is by group id, so the selected playlist stays selected.
            var draggingGroupId by remember { mutableStateOf<String?>(null) }
            var playlistDragOffsetX by remember { mutableStateOf(0f) }
            var playlistOrderBeforeDrag by remember {
                mutableStateOf<List<FavoriteGroup>>(emptyList())
            }
            var playlistDragOrder by remember {
                mutableStateOf<List<FavoriteGroup>>(emptyList())
            }
            val playlistChipWidths = remember { mutableStateMapOf<String, Int>() }
            val latestGroups = rememberUpdatedState(groups)
            val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
            // Must match the LazyRow's 6dp chip spacing (round 93).
            val playlistChipSpacingPx = with(LocalDensity.current) { 6.dp.toPx() }
            val playlistHaptic = LocalHapticFeedback.current
            // Round 49, item 2 — edge auto-scroll for the playlist
            // chips, same mechanism as the filter pills
            // (DragEdgeAutoScroll): holding the finger near a row edge
            // scrolls the row under it and feeds the consumed scroll
            // into the drag offset, so a chip can travel the full row
            // in one gesture instead of only as far as the finger can
            // move on screen. Finger window x is integrated from drag
            // deltas (NaN = no drag tracked); drag logic only, the
            // header layout/widths are untouched.
            val playlistRowState = rememberLazyListState()
            var playlistRowLeftPx by remember { mutableFloatStateOf(0f) }
            var playlistRowRightPx by remember { mutableFloatStateOf(0f) }
            var playlistDragFingerXPx by remember { mutableFloatStateOf(Float.NaN) }
            // Round 80, item 7: finger x at pickup, for the
            // auto-scroll direction gate
            // (DragEdgeAutoScroll.gatedVelocityPxPerSec).
            var playlistDragFingerStartXPx by remember {
                mutableFloatStateOf(Float.NaN)
            }
            val playlistEdgeZonePx = with(LocalDensity.current) {
                DragEdgeAutoScroll.EDGE_ZONE_DP.dp.toPx()
            }
            val playlistAutoScrollMaxPxPerSec = with(LocalDensity.current) {
                DragEdgeAutoScroll.MAX_SPEED_DP_PER_SEC.dp.toPx()
            }
            // One drag-offset step, from the finger or from edge
            // auto-scroll (extracted from the chip's onDrag).
            fun applyPlaylistDragDelta(groupId: String, deltaX: Float) {
                val list = playlistDragOrder
                if (list.indexOfFirst { it.id == groupId } <= 0) return
                // Round 47: the swap math lives in
                // FavoriteReorderMath (unit-tested, RTL included);
                // this only maps ids back to groups. Null widths = a
                // chip was never composed/measured: keep accumulating
                // the offset (the chip stays under the finger, and
                // edge auto-scroll composes/measures the off-screen
                // chips, after which the accumulated offset swaps
                // through them in one catch-up step).
                val widths = list.map { playlistChipWidths[it.id]?.toFloat() }
                if (widths.any { it == null || it <= 0f }) {
                    playlistDragOffsetX += deltaX
                    return
                }
                val step = FavoriteReorderMath.playlistChipStep(
                    ids = list.map { it.id },
                    draggedId = groupId,
                    offsetX = playlistDragOffsetX + deltaX,
                    widths = widths.filterNotNull(),
                    spacing = playlistChipSpacingPx,
                    isRtl = isRtlLayout
                )
                playlistDragOffsetX = step.offsetX
                if (step.ids != list.map { it.id }) {
                    val byId = list.associateBy { it.id }
                    val reordered = step.ids.mapNotNull { byId[it] }
                    if (reordered.size == list.size) {
                        playlistDragOrder = reordered
                        groups = reordered
                        // Round 80, item 7: keep the row still when
                        // the swap moves the first visible chip
                        // (scrolled row, edge swap) — see
                        // DragReorderAnchor.
                        playlistRowState.pinScrollPositionForReorder()
                    }
                }
            }
            LaunchedEffect(draggingGroupId) {
                val groupId = draggingGroupId ?: return@LaunchedEffect
                var lastFrameNanos = withFrameNanos { it }
                while (true) {
                    val frameNanos = withFrameNanos { it }
                    val frameSeconds =
                        ((frameNanos - lastFrameNanos) / 1_000_000_000f)
                            .coerceIn(0f, 0.05f)
                    lastFrameNanos = frameNanos
                    if (draggingGroupId != groupId) break
                    val velocity = DragEdgeAutoScroll.gatedVelocityPxPerSec(
                        DragEdgeAutoScroll.velocityPxPerSec(
                            fingerXPx = playlistDragFingerXPx,
                            rowLeftPx = playlistRowLeftPx,
                            rowRightPx = playlistRowRightPx,
                            edgeZonePx = playlistEdgeZonePx,
                            maxSpeedPxPerSec = playlistAutoScrollMaxPxPerSec
                        ),
                        netFingerDisplacementPx = playlistDragFingerXPx -
                            playlistDragFingerStartXPx
                    )
                    if (velocity == 0f) continue
                    // Programmatic scroll: the locked
                    // userScrollEnabled does not block scrollBy.
                    val consumed = playlistRowState.scrollBy(
                        DragEdgeAutoScroll.scrollDeltaPx(
                            velocity, isRtlLayout, frameSeconds
                        )
                    )
                    val offsetDelta =
                        DragEdgeAutoScroll.offsetDeltaPx(velocity, consumed)
                    if (offsetDelta != 0f) {
                        applyPlaylistDragDelta(groupId, offsetDelta)
                    }
                }
            }
            Column {
                commonHeader(null)
                // Round 93 (items 2+3): the icon toolbar row is
                // GONE (Jason: three header rows were too tall).
                // Search and sort stay visible as discs beside
                // the chips row below; every other toolbar
                // action — grid/list, 2/3 columns, select, new
                // playlist, delete-all — lives in the overflow
                // (⋮) menu, mapped by
                // FavoritesHeaderLogic.overflowItems so no
                // function is dropped. Delete of selected
                // titles exists only in the bottom selection
                // bar (selection mode); delete-all keeps its
                // confirmation dialog. Discs keep their round-60
                // fills (search open / non-manual sort /
                // selection mode fill their disc) and focus ids.
                val favoritesSearchDisc: @Composable () -> Unit = {
                    FavoritesIconAction(
                        icon = Icons.Default.Search,
                        contentDescription = stringResource(
                            R.string.favorites_search),
                        selected = favoritesSearchOpen ||
                            favoritesSearchQuery.isNotBlank(),
                        focusId = "favorite-search"
                    ) {
                        if (favoritesSearchOpen) closeFavoritesSearch()
                        else favoritesSearchOpen = true
                    }
                }
                val favoritesSortDisc: @Composable () -> Unit = {
                    var showSortMenu by remember { mutableStateOf(false) }
                    Box {
                        FavoritesIconAction(
                            icon = Icons.Default.Sort,
                            contentDescription = if (favoritesSort != FavoritesSort.CUSTOM)
                                favoritesSortLabel(favoritesSort)
                            else stringResource(R.string.favorites_sort),
                            selected = favoritesSort != FavoritesSort.CUSTOM,
                            focusId = "favorite-sort"
                        ) { showSortMenu = true }
                        DropdownMenu(expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }) {
                            listOf(
                                FavoritesSort.CUSTOM to R.string.favorites_sort_custom,
                                FavoritesSort.NEWEST to R.string.favorites_sort_newest_added,
                                FavoritesSort.OLDEST to R.string.favorites_sort_oldest_added,
                                FavoritesSort.RATING_LOW to R.string.favorites_sort_rating_low,
                                FavoritesSort.RATING_HIGH to R.string.favorites_sort_rating_high,
                            ).forEach { (sort, labelRes) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(labelRes)) },
                                    // Round 69 (item 9): sort icon
                                    // per row; the selected check
                                    // moves to the trailing slot.
                                    leadingIcon = {
                                        MenuActionIcon(
                                            favoritesSortIcon(sort),
                                            selected = favoritesSort == sort
                                        )
                                    },
                                    trailingIcon = if (favoritesSort == sort) {
                                        {
                                            Icon(Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp))
                                        }
                                    } else null,
                                    modifier = Modifier.tvFocusBorder(),
                                    onClick = {
                                        favoritesSort = sort
                                        StorageUtils.setFavoritesSort(context, sort)
                                        showSortMenu = false
                                    })
                            }
                        }
                    }
                }
                val favoritesOverflowDisc: @Composable () -> Unit = {
                    var showOverflowMenu by remember { mutableStateOf(false) }
                    Box {
                        FavoritesIconAction(
                            icon = Icons.Default.MoreVert,
                            contentDescription = stringResource(
                                R.string.favorite_more_options),
                            selected = selectionMode,
                            focusId = "favorite-overflow"
                        ) { showOverflowMenu = true }
                        DropdownMenu(expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }) {
                            FavoritesHeaderLogic.overflowItems(
                                gridView = viewMode == ViewMode.GRID,
                                gridColumns = gridColumns,
                                selectionMode = selectionMode,
                                hasCurrentItems = favorites.isNotEmpty(),
                                hasAnyFavorites =
                                    (playlistCounts.values.maxOrNull() ?: 0) > 0
                            ).forEach { item ->
                                val label = when (item.action) {
                                    FavoritesHeaderLogic.OverflowAction.GRID_VIEW ->
                                        stringResource(R.string.view_grid)
                                    FavoritesHeaderLogic.OverflowAction.LIST_VIEW ->
                                        stringResource(R.string.view_list)
                                    FavoritesHeaderLogic.OverflowAction.COLUMNS_2 ->
                                        stringResource(
                                            R.string.grid_columns_count,
                                            "2".localizeDigits(language))
                                    FavoritesHeaderLogic.OverflowAction.COLUMNS_3 ->
                                        stringResource(
                                            R.string.grid_columns_count,
                                            "3".localizeDigits(language))
                                    FavoritesHeaderLogic.OverflowAction.SELECT ->
                                        stringResource(R.string.favorites_select)
                                    FavoritesHeaderLogic.OverflowAction.NEW_PLAYLIST ->
                                        stringResource(R.string.playlist_new)
                                    FavoritesHeaderLogic.OverflowAction.DELETE_ALL ->
                                        stringResource(
                                            R.string.favorites_delete_all_short)
                                }
                                val icon = when (item.action) {
                                    FavoritesHeaderLogic.OverflowAction.GRID_VIEW ->
                                        Icons.Default.GridView
                                    FavoritesHeaderLogic.OverflowAction.LIST_VIEW ->
                                        Icons.Default.List
                                    FavoritesHeaderLogic.OverflowAction.COLUMNS_2,
                                    FavoritesHeaderLogic.OverflowAction.COLUMNS_3 ->
                                        Icons.Default.GridView
                                    FavoritesHeaderLogic.OverflowAction.SELECT ->
                                        Icons.Default.CheckCircle
                                    FavoritesHeaderLogic.OverflowAction.NEW_PLAYLIST ->
                                        Icons.Default.Add
                                    FavoritesHeaderLogic.OverflowAction.DELETE_ALL ->
                                        Icons.Default.Delete
                                }
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = {
                                        MenuActionIcon(
                                            icon,
                                            destructive = item.action ==
                                                FavoritesHeaderLogic.OverflowAction.DELETE_ALL,
                                            selected = item.checked
                                        )
                                    },
                                    trailingIcon = if (item.checked) {
                                        {
                                            Icon(Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp))
                                        }
                                    } else null,
                                    enabled = item.enabled,
                                    modifier = Modifier.tvFocusBorder(),
                                    onClick = {
                                        showOverflowMenu = false
                                        when (item.action) {
                                            FavoritesHeaderLogic.OverflowAction.GRID_VIEW ->
                                                onViewModeChange(ViewMode.GRID)
                                            FavoritesHeaderLogic.OverflowAction.LIST_VIEW ->
                                                onViewModeChange(ViewMode.LIST)
                                            FavoritesHeaderLogic.OverflowAction.COLUMNS_2 ->
                                                onGridColumnsChange(2)
                                            FavoritesHeaderLogic.OverflowAction.COLUMNS_3 ->
                                                onGridColumnsChange(3)
                                            FavoritesHeaderLogic.OverflowAction.SELECT -> {
                                                selectionMode = !selectionMode
                                                if (!selectionMode) {
                                                    selectedKeys = emptySet()
                                                }
                                            }
                                            FavoritesHeaderLogic.OverflowAction.NEW_PLAYLIST ->
                                                showCreateGroupDialog = true
                                            FavoritesHeaderLogic.OverflowAction.DELETE_ALL ->
                                                showDeleteAllDialog = true
                                        }
                                    })
                            }
                        }
                    }
                }
                // Round 105: the chips row (search / sort /
                // overflow discs beside it) and the open
                // search field collapse TOGETHER with the
                // tabs above — one headerCollapsed decision,
                // the same expand/shrink + fade — and restore
                // on scroll up / at the top, like Downloads'
                // tabs + search. Only the header pill stays.
                // (Round 93 collapsed the tabs alone and left
                // the chips pinned; Jason sent that back.)
                val chipsCollapsed = FavoritesHeaderLogic
                    .headerCollapsed(
                        collapseStateCollapsed = tabsCollapse.collapsed,
                        hasContent = favorites.isNotEmpty(),
                        hasDisplayed = displayedFavorites.isNotEmpty()
                    )
                val chipsReducedMotion = rememberReducedMotion()
                AnimatedVisibility(
                    visible = !chipsCollapsed,
                    enter = if (chipsReducedMotion) EnterTransition.None
                        else expandVertically(tween(220)) + fadeIn(tween(220)),
                    exit = if (chipsReducedMotion) ExitTransition.None
                        else shrinkVertically(tween(220)) + fadeOut(tween(180))
                ) {
                Column {
                // Round 93 (items 2+4): ONE chips row under the
                // tabs — playlists-count badge (including «همه»,
                // so never ۰, behaviour preserved), lower chips
                // (34dp, no per-chip ⋮: rename/delete open on
                // long-press, long-press+drag still reorders),
                // the + (new playlist) at the end of the
                // scrollable chips, then search / sort / overflow
                // discs beside the row. Side padding matches the
                // header pill's halved 8dp margin.
                Row(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val playlistsCountLabel = stringResource(
                        R.string.playlists_count, groups.size).localizeDigits(language)
                    Row(
                        Modifier.height(34.dp)
                            .clip(PillShape)
                            .background(glassFill(
                                MaterialTheme.colorScheme.surfaceVariant))
                            .semantics { contentDescription = playlistsCountLabel }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = groups.size.toString().localizeDigits(language),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Display groups as selectable chips. While a chip is
                    // being dragged the row itself does not scroll from
                    // touch, so the drag never fights the LazyRow (the
                    // drag detector also consumes every move); round 49
                    // adds deliberate edge auto-scroll (above) so a chip
                    // can be carried the full row in one gesture.
                    val playlistFadePx = with(LocalDensity.current) {
                        24.dp.toPx()
                    }
                    androidx.compose.foundation.lazy.LazyRow(
                        state = playlistRowState,
                        modifier = Modifier.weight(1f)
                            // Round 93 (item 4): edge fade on the
                            // scrollable side(s) only, so a cut-off
                            // chip reads as scrollable, not clipped.
                            .horizontalEdgeFade(
                                // Physical edges: in RTL the
                                // logical start sits at the right.
                                fadeStart = if (isRtlLayout)
                                    playlistRowState.canScrollForward
                                    else playlistRowState.canScrollBackward,
                                fadeEnd = if (isRtlLayout)
                                    playlistRowState.canScrollBackward
                                    else playlistRowState.canScrollForward,
                                fadeWidthPx = playlistFadePx
                            )
                            .onGloballyPositioned { coords ->
                                val left = coords.positionInWindow().x
                                playlistRowLeftPx = left
                                playlistRowRightPx = left + coords.size.width
                            },
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                        userScrollEnabled = draggingGroupId == null
                    ) {
                        items(groups, key = { it.id }) { group ->
                            val isDraggingChip = draggingGroupId == group.id
                            // Round 49: chip window x, read at drag
                            // start to report the finger's window x
                            // for edge auto-scroll.
                            var chipWindowXPx by remember {
                                mutableFloatStateOf(Float.NaN)
                            }
                            // Round 93 (item 4): no per-chip ⋮ —
                            // rename/delete open on a long-press
                            // released without travelling; a
                            // long-press that travels is the
                            // existing drag-reorder. Travel is the
                            // finger's total path in this gesture.
                            var showGroupMenu by remember {
                                mutableStateOf(false)
                            }
                            var chipTravelPx by remember {
                                mutableFloatStateOf(0f)
                            }
                            val chipLongPressThresholdPx =
                                with(LocalDensity.current) { 18.dp.toPx() }
                            Box(
                                Modifier
                                    // Neighbours glide into their new slot;
                                    // the dragged chip gets no placement
                                    // animation (its offset adjustment
                                    // already keeps it under the finger).
                                    // 120ms (round 49, was 200) so the
                                    // glide keeps up with fast swaps.
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = if (isDraggingChip) null else tween(120),
                                        fadeOutSpec = null
                                    )
                                    .onGloballyPositioned {
                                        chipWindowXPx = it.positionInWindow().x
                                    }
                                    .onSizeChanged { playlistChipWidths[group.id] = it.width }
                                    // Round 50: well above neighbours
                                    // (including one mid-glide), so the
                                    // dragged chip travels on top.
                                    .zIndex(if (isDraggingChip) 10f else 0f)
                                    .graphicsLayer {
                                        translationX =
                                            if (isDraggingChip) playlistDragOffsetX else 0f
                                        val scale = if (isDraggingChip) 1.06f else 1f
                                        scaleX = scale
                                        scaleY = scale
                                        shadowElevation =
                                            if (isDraggingChip) 12.dp.toPx() else 0f
                                        // Round 57, item 7 (same class
                                        // as the Explore tabs): the
                                        // chip Card sits inside 2dp of
                                        // vertical padding, so the
                                        // shadow outline insets by
                                        // that 2dp — a plain
                                        // RoundedCornerShape cast the
                                        // shadow of the taller slot,
                                        // a dark frame above/below
                                        // the chip (the backing below
                                        // already inset correctly).
                                        // Round 62 (item 3): the
                                        // corner radius is deliberately
                                        // oversized — the shape caps it
                                        // at half the inset height, so
                                        // the shadow outline is the
                                        // chip's exact PillShape (the
                                        // old fixed 20dp left squarer
                                        // shadow corners than the
                                        // 21dp pill ends, and would
                                        // drift further on TV / large
                                        // fonts where the chip is
                                        // taller).
                                        shape = VerticalInsetRoundedShape(
                                            verticalInset = 2.dp,
                                            cornerRadius = 100.dp
                                        )
                                        clip = false
                                    }
                                    .pointerInput(group.id, group.isDefault, isRtlLayout) {
                                        // «همه» is pinned: no drag detector at
                                        // all, so it can never be picked up.
                                        if (group.isDefault) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset ->
                                                draggingGroupId = group.id
                                                playlistDragOffsetX = 0f
                                                chipTravelPx = 0f
                                                playlistDragFingerXPx =
                                                    chipWindowXPx + offset.x
                                                playlistDragFingerStartXPx =
                                                    playlistDragFingerXPx
                                                playlistOrderBeforeDrag = latestGroups.value
                                                playlistDragOrder = latestGroups.value
                                                playlistHaptic.performHapticFeedback(
                                                    HapticFeedbackType.LongPress
                                                )
                                            },
                                            onDragCancel = {
                                                // Round 63 (item 1): never
                                                // restore an empty pre-drag
                                                // list (header state resets
                                                // when the empty/non-empty
                                                // branch switches) — that
                                                // wiped the chips to «۰» in
                                                // memory. Heal from disk.
                                                groups = playlistOrderBeforeDrag.ifEmpty {
                                                    StorageUtils.loadAllFavoriteGroups(context)
                                                }
                                                draggingGroupId = null
                                                playlistDragOffsetX = 0f
                                                playlistDragFingerXPx = Float.NaN
                                                playlistDragFingerStartXPx = Float.NaN
                                                // Round 80, item 7: the
                                                // revert can move the
                                                // first visible chip too
                                                // — pin (DragReorderAnchor).
                                                playlistRowState.pinScrollPositionForReorder()
                                                // Round 93: released
                                                // after long-press
                                                // without travelling =
                                                // chip options.
                                                if (FavoritesHeaderLogic.chipLongPress(
                                                        group.isDefault,
                                                        chipTravelPx,
                                                        chipLongPressThresholdPx
                                                    ) == FavoritesHeaderLogic.ChipLongPress.MENU
                                                ) {
                                                    showGroupMenu = true
                                                }
                                            },
                                            onDragEnd = {
                                                draggingGroupId = null
                                                playlistDragOffsetX = 0f
                                                playlistDragFingerXPx = Float.NaN
                                                playlistDragFingerStartXPx = Float.NaN
                                                // Round 63 (item 1): an
                                                // empty drag order is a
                                                // reset-state artifact, not
                                                // a user order — never
                                                // persist it; heal instead.
                                                if (playlistDragOrder.isEmpty()) {
                                                    groups = StorageUtils
                                                        .loadAllFavoriteGroups(context)
                                                } else {
                                                    StorageUtils.saveAllFavoriteGroups(
                                                        context, playlistDragOrder
                                                    )
                                                }
                                                if (FavoritesHeaderLogic.chipLongPress(
                                                        group.isDefault,
                                                        chipTravelPx,
                                                        chipLongPressThresholdPx
                                                    ) == FavoritesHeaderLogic.ChipLongPress.MENU
                                                ) {
                                                    showGroupMenu = true
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                chipTravelPx +=
                                                    kotlin.math.abs(dragAmount.x)
                                                playlistDragFingerXPx += dragAmount.x
                                                applyPlaylistDragDelta(
                                                    group.id, dragAmount.x
                                                )
                                            }
                                        )
                                    }
                                    // Round 62 (item 3): the 2dp
                                    // vertical breathing room lives
                                    // on this wrapper, NOT on the
                                    // chip Card's modifier. On the
                                    // Card it made the surface sit
                                    // 2dp inside its slot while the
                                    // glass border (appended by
                                    // GlassCard) outlined the taller
                                    // slot — the stray second pill
                                    // outline peeking out above and
                                    // below every filled chip in
                                    // Jason's screenshot. With the
                                    // padding out here (last in the
                                    // chain, so the drag layer and
                                    // its inset shadow outline keep
                                    // the exact slot geometry) the
                                    // Card's bounds, fill and border
                                    // are one and the same pill.
                                    .padding(vertical = 2.dp)
                            ) {
                                // Round 50: same fix as the filter
                                // pills — the chip fill is translucent
                                // in glass styles (and the selected
                                // chip's primaryContainer is too), so a
                                // dragged chip over a neighbour let both
                                // labels show through each other. An
                                // opaque matte backing exactly behind
                                // the chip makes the dragged chip solid
                                // while it travels on top; neighbours
                                // slide out from under it. Invisible in
                                // DEFAULT, where the chip is already
                                // opaque.
                                // Round 62 (item 3): the wrapper's
                                // padding now insets this Box's content
                                // area to the Card's exact bounds, so
                                // matchParentSize alone is the surface
                                // outline (the old extra 2dp inset
                                // would leave the backing short of the
                                // chip's top/bottom edges), and the
                                // shape is the chip's own PillShape
                                // (the old fixed 20dp corners peeked
                                // past the pill ends while dragging).
                                if (isDraggingChip) {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .background(
                                                MaterialTheme.colorScheme.surface
                                                    .copy(alpha = 1f),
                                                PillShape
                                            )
                                    )
                                }
                                val chipInteraction = remember(group.id) { MutableInteractionSource() }
                                val chipFocused by chipInteraction.collectIsFocusedAsState()
                                // Round 63 (item 3) — the REAL cause of
                                // the extra outline above/below every
                                // chip (Jason's screenshot: a faint
                                // pill taller than the fill, worst on
                                // «همه»). A clickable Material3 Card is
                                // a clickable Surface, which applies
                                // minimumInteractiveComponentSize()
                                // (48dp) BETWEEN the caller's modifier
                                // and its own background: the layout
                                // box grows to 48dp tall with the
                                // ~40dp fill centred in it, and the
                                // glass border GlassCard appends to
                                // the caller's modifier outlines that
                                // taller 48dp box — a second pill
                                // peeking out top and bottom (on
                                // «همه», whose fill was only ~31dp
                                // with no ⋮/count, the 48dp outline
                                // stood ~8dp proud each side).
                                // Round 62's padding move could not
                                // fix it. Turning the enforcement off
                                // for this chip makes bounds, fill
                                // and border one exact pill in every
                                // style; the touch target is the
                                // content Row's heightIn(min = 34.dp)
                                // below (round 93).
                                CompositionLocalProvider(
                                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                                ) {
                                Card(
                                    onClick = {
                                        selectedGroup = group
                                        // Round 63 (item 1): switching
                                        // chips re-reads the playlists
                                        // so chips/counts always match
                                        // disk and any earlier in-memory
                                        // loss heals on the next tap —
                                        // but a default-only fresh read
                                        // never wipes held playlists.
                                        groups = FavoriteGroupOrder.groupsAfterSwitch(
                                            groups,
                                            StorageUtils.loadAllFavoriteGroups(context)
                                        )
                                        favorites = if (group.isDefault)
                                            StorageUtils.loadAllFavorites(context)
                                        else StorageUtils.getFavoritesInGroup(context, group.id)
                                    },
                                    interactionSource = chipInteraction,
                                    // Round 62 (item 3): no padding on
                                    // the Card itself (it moved to the
                                    // wrapper above) so fill, glass
                                    // border and bounds coincide — no
                                    // second outline at the corners.
                                    modifier = Modifier.tvFocusItem("favorite-group-${group.id}")
                                        .settingsFocusBorder(chipFocused, PillShape),
                                    // Round 59 (item 4): pill chips. The
                                    // selected chip is the darker disc
                                    // (primaryContainer) with a primary
                                    // semibold label — the bottom pill's
                                    // selected language; unselected chips
                                    // are matte surfaceVariant (glassFill
                                    // keeps DEFAULT opaque, glass matte).
                                    // NO elevation (round 36): the
                                    // translucent selected container drew
                                    // a white strip + black halo at 4dp.
                                    // Round 62 (item 3): elevation is
                                    // now actually passed as 0 — it
                                    // was only a comment before, so
                                    // DEFAULT still got Material's 1dp
                                    // card shadow (glass styles were
                                    // already forced to 0 by
                                    // GlassCard), a faint halo under
                                    // the pill corners.
                                    shape = PillShape,
                                    elevation = CardDefaults.cardElevation(
                                        defaultElevation = 0.dp),
                                    colors = if (selectedGroup?.id == group.id) {
                                        CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        CardDefaults.cardColors(
                                            containerColor = glassFill(
                                                MaterialTheme.colorScheme.surfaceVariant),
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                ) {
                                    // Round 63 (item 3): one exact
                                    // height for every chip, so
                                    // «همه» is no longer a shorter
                                    // pill floating in the row.
                                    // Round 93 (item 4): 34dp (was
                                    // 40dp), no per-chip ⋮, so both
                                    // ends pad alike and every chip
                                    // ends in its count.
                                    Row(
                                        modifier = Modifier.heightIn(min = 34.dp)
                                            .padding(
                                                start = 10.dp,
                                                end = 10.dp
                                            ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Round 60 (item 3): the selected
                                        // chip carries a check as well as
                                        // the fill, so the state does not
                                        // rely on colour alone.
                                        if (selectedGroup?.id == group.id) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                                    .padding(end = 2.dp)
                                            )
                                        }
                                        // Round 63 (item 4): the name
                                        // carries the full-strength
                                        // colour (primary selected,
                                        // onSurface unselected — the
                                        // control-cluster label colour)
                                        // and the count is deliberately
                                        // muted against it in BOTH
                                        // states, so name and number
                                        // never read as one colour when
                                        // the chip is unselected
                                        // (Jason: «سریال ۱» name+count
                                        // were the same mint).
                                        Text(
                                            text = if (group.isDefault) stringResource(R.string.favorites_all)
                                            else group.displayName(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selectedGroup?.id == group.id)
                                                FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selectedGroup?.id == group.id)
                                                MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                        // Round 60 (item 3): how many
                                        // titles the playlist holds, in
                                        // Persian digits.
                                        // Round 74 (item 1): the LIVE
                                        // count (member ids that still
                                        // exist as favourites), so a
                                        // deleted title never keeps
                                        // counting over an empty list.
                                        // Round 75 (item 1): «همه» shows
                                        // its total too (chipCounts),
                                        // same style as every chip.
                                        Text(
                                            text = (playlistCounts[group.id]
                                                ?: 0).toString()
                                                .localizeDigits(language),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selectedGroup?.id == group.id)
                                                MaterialTheme.colorScheme.primary
                                                    .copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                                .copy(alpha = 0.65f),
                                            modifier = Modifier.padding(end = 2.dp)
                                        )
                                    }
                                }
                                } // LocalMinimumInteractiveComponentSize off (round 63)

                                // Group menu for rename/delete options
                                DropdownMenu(
                                    expanded = showGroupMenu,
                                    onDismissRequest = { showGroupMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.rename)) },
                                        leadingIcon = { MenuActionIcon(Icons.Default.Edit) },
                                        modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                                        onClick = {
                                            groupToRename = group
                                            newGroupName = group.name
                                            showRenameGroupDialog = true
                                            showGroupMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.delete)) },
                                        leadingIcon = {
                                            MenuActionIcon(Icons.Default.Delete, destructive = true)
                                        },
                                        modifier = Modifier.tvFocusBorder(),
                                        onClick = {
                                            groupToDelete = group
                                            showDeleteGroupDialog = true
                                            showGroupMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        // Round 93 (item 4): + (new playlist) at
                        // the end of the chips row, scrolling
                        // with the chips.
                        item(key = "favorite-create-chip") {
                            Box(Modifier.padding(vertical = 2.dp)) {
                                FavoritesIconAction(
                                    icon = Icons.Default.Add,
                                    contentDescription = stringResource(
                                        R.string.playlist_new),
                                    emphasized = true,
                                    focusId = "favorite-create"
                                ) { showCreateGroupDialog = true }
                            }
                        }
                    }
                    // Round 93 (item 2): search + sort stay
                    // visible beside the chips row; the rest is
                    // in the overflow menu.
                    favoritesSearchDisc()
                    favoritesSortDisc()
                    favoritesOverflowDisc()
                }
                // Round 75 (item 2): the slim search field, only
                // while open — one 48dp row under the playlist
                // strip, so posters keep the page the rest of the
                // time (round-60 lesson). Matte glassFill surface
                // (DEFAULT opaque), pill shape like the chips,
                // clear button inside while a query is typed.
                if (favoritesSearchOpen) {
                    OutlinedTextField(
                        value = favoritesSearchQuery,
                        onValueChange = { favoritesSearchQuery = it },
                        placeholder = {
                            Text(stringResource(R.string.favorites_search_hint))
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = if (favoritesSearchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { favoritesSearchQuery = "" },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(
                                            R.string.search_clear),
                                        tint = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = PillShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = glassFill(
                                MaterialTheme.colorScheme.surfaceVariant),
                            unfocusedContainerColor = glassFill(
                                MaterialTheme.colorScheme.surfaceVariant),
                            focusedBorderColor = MaterialTheme.colorScheme
                                .primary.copy(alpha = 0.6f),
                            unfocusedBorderColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .padding(top = 6.dp)
                            .heightIn(min = 48.dp)
                            .focusRequester(favoritesSearchFocus)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                }
                }
            }
        }
        if (showHistory) {
            LastWatchedPanel(
                modifier = Modifier.fillMaxSize(), phoneHeader = commonHeader,
                typeFilter = typeFilter,
                phoneListState = phoneHistoryListState,
                // Round 47, item 6: long-press in آخرین تماشاها → details.
                onOpenDetails = { entry ->
                    navController.navigate(
                        if (entry.type == "movie") "single_movie/${entry.contentId}"
                        else "single_series/${entry.contentId}"
                    )
                }
            )
        } else {
        // Content
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(190)) + slideOutVertically(animationSpec = tween(190))
        ) {
            if (favorites.isEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    playlistHeader()
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Round 59 (item 4): calm empty state — a
                        // matte disc with the outline heart, a clear
                        // title and one short hint. An empty playlist
                        // says so instead of claiming there are no
                        // favourites at all.
                        val playlistEmpty = selectedGroup != null &&
                            !selectedGroup!!.isDefault
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(84.dp)
                                    .background(
                                        glassFill(MaterialTheme.colorScheme.surfaceVariant),
                                        CircleShape
                                    )
                                    .glassChrome(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkBorder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = stringResource(R.string.no_favorites_yet),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    if (playlistEmpty)
                                        R.string.favorites_playlist_empty_hint
                                    else R.string.favorites_empty_hint
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // State variables for the confirmation dialog
                var showRemoveFavoriteDialog by remember { mutableStateOf(false) }
                var favoriteToRemove by remember { mutableStateOf<FavoriteItem?>(null) }
                
                // Confirmation dialog for removing from favorites
                if (showRemoveFavoriteDialog && favoriteToRemove != null) {
                    AlertDialog(
                        onDismissRequest = { showRemoveFavoriteDialog = false },
                        title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
                        text = { Text(stringResource(R.string.remove_favorite_confirm, TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), favoriteToRemove!!.title, favoriteToRemove!!.faTitle))) },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.tvFocusBorder(CircleShape),
                                onClick = {
                                    StorageUtils.removeFavorite(context, favoriteToRemove!!.id, favoriteToRemove!!.type)
                                    // Round 74 (item 1): the removal also
                                    // ended the title's playlist
                                    // membership; reload so its chip
                                    // count drops in the same frame.
                                    groups = StorageUtils.loadAllFavoriteGroups(context)
                                    // Refresh the favorites list
                                    favorites = if (selectedGroup != null && !selectedGroup!!.isDefault) {
                                        StorageUtils.getFavoritesInGroup(context, selectedGroup!!.id)
                                    } else {
                                        StorageUtils.loadAllFavorites(context)
                                    }
                                    showRemoveFavoriteDialog = false
                                    favoriteToRemove = null
                                    // Show toast
                                    android.widget.Toast.makeText(context, context.getString(R.string.removed_from_favorites), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(stringResource(R.string.remove))
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { 
                                    showRemoveFavoriteDialog = false
                                    favoriteToRemove = null
                                },
                                modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                            ) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }
                
                // Header above the grid (it used to be a full-span item
                // inside the grid, wrapped in a transparent fillMaxSize
                // Card — that measured the header far taller than its
                // content, screenshot 54573). The header is now exactly
                // content-height; the grid takes the remaining space and
                // the cards scroll under it.
                // Shared by the grid and list views: tap toggles selection
                // in multi-select mode, otherwise opens the title's
                // details page (after saving it to the local database,
                // exactly as the grid did before the list view existed).
                val handleFavoriteClick: (FavoriteItem) -> Unit = { favorite ->
                    if (selectionMode) {
                        toggleSelect(favorite)
                    } else {
                        // Round 106: a stale stored link (the
                        // HTTP 404 download) is refreshed at the
                        // download entry, never here — opening a
                        // favourite must not wait on, or fail
                        // with, the network. The save + navigate
                        // are guarded so any error in them leaves
                        // the Favourites tab itself (list,
                        // selection, scroll) intact instead of
                        // crashing the section; the user simply
                        // stays on Favourites and can tap again.
                        try {
                            StorageUtils.saveFavoriteToDatabase(
                                context, favorite
                            )
                            when (favorite.type) {
                                "movie" -> {
                                    navController.navigate("${AppScreens.SingleMovie.route.replace("{movieId}", favorite.id.toString())}")
                                }
                                "series" -> {
                                    navController.navigate("${AppScreens.SingleSeries.route.replace("{seriesId}", favorite.id.toString())}")
                                }
                            }
                        } catch (_: Exception) {
                            // Stay on Favourites (see above).
                        }
                    }
                }
                // This section's own 2/3 choice (round 59, item 1);
                // until the user picks here, Favourites keeps its
                // round-8 default of 2 columns on phones (3 wide).
                val favColumns = gridColumns
                // Round 49, item 3 — Favourites width matches Explore
                // (کاوش = Movies/Series grids). This Column used to add
                // horizontal = 16.dp around a header that already pads
                // itself 16.dp (action row, tabs, playlist card) and a
                // grid/list that added padding(8.dp) + contentPadding
                // 4.dp, so the header sat at 32.dp and the cards/rows at
                // 28.dp per side vs Explore's 16.dp — the whole section
                // looked a bit narrow. No outer padding now: the header
                // keeps its own 16.dp (same as the empty state, which
                // never had the outer padding) and the grid/list below
                // use Explore's 16.dp contentPadding directly.
                Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    playlistHeader()
                    if (displayedFavorites.isEmpty()) {
                        // Round 75 (item 2): favourites exist in
                        // this playlist but none match the search —
                        // a distinct state from empty favourites,
                        // with its own clear action.
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .padding(horizontal = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(84.dp)
                                        .background(
                                            glassFill(MaterialTheme.colorScheme.surfaceVariant),
                                            CircleShape
                                        )
                                        .glassChrome(CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = stringResource(
                                        R.string.favorites_search_no_results),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(
                                        R.string.favorites_search_no_results_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                                TextButton(onClick = { favoritesSearchQuery = "" }) {
                                    Text(stringResource(R.string.search_clear))
                                }
                            }
                        }
                    } else if (viewMode == ViewMode.LIST) {
                        // List view (round 8, item 1 — Worker A): horizontal
                        // PosterListRow cards. Drag reorder uses the same
                        // DraggableFavoriteItem with columns = 1, so a
                        // vertical drag swaps rows; multi-select and sort
                        // behave exactly as in the grid.
                        LazyColumn(
                            state = phoneFavListState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            // Round 23 — bottom clearance for the floating
                            // pill, inside the scroll content (the
                            // MainActivity viewport clip that made the
                            // footer band is gone).
                            // Round 49, item 3: start/end 16.dp = Explore's
                            // list inset (was 16 outer + 8 modifier + 4
                            // content = 28.dp); top/bottom keep the old
                            // vertical total (8 modifier + 4 content).
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                                bottom = 12.dp + bottomBarClearance() +
                                    if (selectionMode) 64.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(displayedFavorites.size,
                                key = { index -> favoriteKey(displayedFavorites[index]) }) { index ->
                                val favorite = displayedFavorites[index]
                                DraggableFavoriteItem(
                                    favorite = favorite,
                                    index = index,
                                    itemCount = displayedFavorites.size,
                                    columns = 1,
                                    horizontalSpacing = 0.dp, verticalSpacing = 12.dp,
                                    enabled = favoritesSort == FavoritesSort.CUSTOM && !selectionMode && canReorder,
                                    onMove = { from, to ->
                                        favorites = reorderFavoritesForDrag(favorites, from, to)
                                        // Round 80, item 7: edge swap
                                        // must not jump the scroll
                                        // (DragReorderAnchor).
                                        phoneFavListState.pinScrollPositionForReorder()
                                    },
                                    onDragEnd = { StorageUtils.saveAllFavorites(context, favorites) },
                                    onLongPressSelect = { longPressSelect(favorite) }
                                ) {
                                    Box(Modifier.fillMaxWidth()) {
                                        PosterListRow(
                                            title = favorite.title, image = favorite.image,
                                            imdb = favorite.imdb, year = favorite.year,
                                            // Series duration is a season
                                            // count, not a runtime.
                                            duration = favorite.duration?.takeIf { favorite.type == "movie" },
                                            typeLabel = stringResource(if (favorite.type == "movie") R.string.card_movie else R.string.card_series),
                                            onClick = { handleFavoriteClick(favorite) },
                                            faTitle = favorite.faTitle,
                                            countries = favorite.country,
                                            genres = favorite.genres,
                                            durationProbeSources =
                                                if (favorite.type == "movie") {
                                                    favorite.sources
                                                } else {
                                                    emptyList()
                                                },
                                            durationProbeKey =
                                                if (favorite.type == "movie") {
                                                    "movie:${favorite.id}"
                                                } else {
                                                    null
                                                },
                                            // Round 9, item 7 — filled heart
                                            // on the poster thumb; tapping it
                                            // opens the same remove-confirm
                                            // dialog as the grid card. Hidden
                                            // in selection mode, where the
                                            // check badge owns the corner.
                                            isFavorite = true,
                                            onFavoriteClick = if (selectionMode) null else ({
                                                favoriteToRemove = favorite
                                                showRemoveFavoriteDialog = true
                                            }),
                                            // Round 65 (item 5): pin badge +
                                            // the same ⋮ card menu the grid
                                            // has (pin/unpin, move to
                                            // playlist, follow, delete) —
                                            // list rows had no menu before.
                                            pinned = favorite.isPinned,
                                            trailingMenu = {
                                                FavoriteListMenu(
                                                    favorite = favorite,
                                                    onTogglePin = { togglePin(favorite) },
                                                    onMoveToGroup = { item ->
                                                        moveItems = listOf(item)
                                                        showMoveToGroupDialog = true
                                                    },
                                                    onDelete = {
                                                        favoriteToRemove = favorite
                                                        showRemoveFavoriteDialog = true
                                                    }
                                                )
                                            }
                                        )
                                        // Multi-select check badge (same
                                        // badge as the grid card overlay).
                                        if (favoriteKey(favorite) in selectedKeys) {
                                            Box(
                                                Modifier.align(Alignment.TopStart).padding(6.dp)
                                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                    .padding(3.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    LazyVerticalGrid(
                        state = phoneFavGridState,
                        columns = GridCells.Fixed(favColumns),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        // Round 23 — bottom clearance for the floating
                        // pill, inside the scroll content (see the list
                        // view above).
                        // Round 49, item 3: start/end 16.dp = Explore's
                        // grid inset (was 28.dp stacked). Column count
                        // is Favourites' own 2/3 choice (round 59,
                        // item 1; default 2 on phones). Top/bottom keep
                        // the old vertical total (8 modifier + 4 content).
                        // Round 58, item 10: 10dp gaps (was 12), same
                        // as Explore — slightly wider cells.
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                            bottom = 12.dp + bottomBarClearance() +
                                if (selectionMode) 64.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        // Round 128, item 7: 16dp grid row gap.
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(displayedFavorites, key = { _, it -> favoriteKey(it) }) { index, favorite ->
                            DraggableFavoriteItem(
                                favorite = favorite,
                                index = index,
                                itemCount = displayedFavorites.size,
                                columns = favColumns,
                                horizontalSpacing = 10.dp, verticalSpacing = 16.dp,
                                // Drag reorder only in Custom sort, outside selection
                                // mode, and only in the "All favorites" view.
                                enabled = favoritesSort == FavoritesSort.CUSTOM && !selectionMode && canReorder,
                                onMove = { from, to ->
                                    favorites = reorderFavoritesForDrag(favorites, from, to)
                                    // Round 80, item 7: edge swap must
                                    // not jump the scroll
                                    // (DragReorderAnchor).
                                    phoneFavGridState.pinScrollPositionForReorder()
                                },
                                onDragEnd = { StorageUtils.saveAllFavorites(context, favorites) },
                                onLongPressSelect = { longPressSelect(favorite) }
                            ) {
                                FavoriteItemCard(
                                    favorite = favorite,
                                    selected = favoriteKey(favorite) in selectedKeys,
                                    onClick = { handleFavoriteClick(favorite) },
                                    onDelete = {
                                        favoriteToRemove = favorite
                                        showRemoveFavoriteDialog = true
                                    },
                                    onMoveToGroup = { item ->
                                        moveItems = listOf(item)
                                        showMoveToGroupDialog = true
                                    },
                                    onTogglePin = { togglePin(it) },
                                    // Round 9, item 7 — filled heart on the
                                    // poster; tapping it opens the same
                                    // remove-confirmation dialog as the ⋮
                                    // menu's Remove. No long-press menu here:
                                    // drag reorder owns long-press on these
                                    // cards. Hidden in selection mode, where
                                    // the check badge owns the corner.
                                    isFavorite = true,
                                    onFavoriteClick = if (selectionMode) null else ({
                                        favoriteToRemove = favorite
                                        showRemoveFavoriteDialog = true
                                    })
                                )
                            }
                        }
                    }
                    }
                }
                // Round 93 (item 3): delete lives only here —
                // the bottom selection bar (selected count +
                // delete + move-to-playlist + Done), floating
                // above the bottom pill. Confirmation dialog
                // unchanged. It replaces the old in-header
                // selection row.
                val selectionBar = FavoritesHeaderLogic.selectionBar(
                    selectionMode, selectedKeys.size)
                val selectionReducedMotion = rememberReducedMotion()
                AnimatedVisibility(
                    visible = selectionBar.visible,
                    enter = if (selectionReducedMotion) EnterTransition.None
                        else slideInVertically(tween(220)) { it / 2 } +
                            fadeIn(tween(220)),
                    exit = if (selectionReducedMotion) ExitTransition.None
                        else slideOutVertically(tween(200)) { it / 2 } +
                            fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = bottomBarClearance() + 8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(chromePillColor())
                            .glassChrome(RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.favorites_selected_count,
                                selectionBar.selectedCount
                            ).localizeDigits(language),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showRemoveSelectedDialog = true },
                            enabled = selectionBar.deleteEnabled,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(
                                    R.string.favorite_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                moveItems = favorites.filter {
                                    favoriteKey(it) in selectedKeys
                                }
                                showMoveToGroupDialog = true
                            },
                            enabled = selectionBar.moveEnabled,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.PlaylistPlay,
                                contentDescription = stringResource(
                                    R.string.favorite_move_playlist),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        TextButton(
                            onClick = { exitSelection() },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.favorites_done))
                        }
                    }
                }
                // Round 77, item 2: scroll-to-top disc over the
                // populated view (never over the search-empty
                // state, whose list is not composed). Round 93:
                // hidden while selecting — the selection bar
                // owns the bottom centre then.
                if (displayedFavorites.isNotEmpty() && !selectionMode) {
                    if (viewMode == ViewMode.LIST) {
                        ScrollToTopButton(phoneFavListState)
                    } else {
                        ScrollToTopButton(phoneFavGridState)
                    }
                }
                }
            }
        }
        }
    }
}

/**
 * Round 61 (item 1): one icon action disc; 36dp since round 93,
 * sitting beside the chips row (search / sort / overflow / +).
 * Same fill language as the tabs ([selected] fills like the tabs,
 * [emphasized] is the primary-container "new playlist" action,
 * [danger] is delete-all); matte fills only — glassFill keeps
 * DEFAULT opaque, no highlights. The action's name is the icon's
 * content description.
 */
@Composable
private fun FavoritesIconAction(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    emphasized: Boolean = false,
    danger: Boolean = false,
    size: Dp = 36.dp,
    focusId: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.size(size)
            .tvFocusItem(focusId)
            .settingsFocusBorder(focused, CircleShape),
        shape = CircleShape,
        color = when {
            selected && glassStyle -> MaterialTheme.colorScheme.primaryContainer
            selected -> MaterialTheme.colorScheme.primary
            emphasized -> MaterialTheme.colorScheme.primaryContainer
            danger -> glassFill(MaterialTheme.colorScheme.errorContainer)
            else -> glassFill(MaterialTheme.colorScheme.surfaceVariant)
        },
        contentColor = when {
            selected && glassStyle -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.onPrimary
            emphasized -> MaterialTheme.colorScheme.primary
            danger -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription,
                modifier = Modifier.size(19.dp))
        }
    }
}

/**
 * Compact phone tab for the Favorites / Last Watched switcher,
 * sitting inside the segmented chrome pill (round 59, item 4).
 *
 * The shared LibraryTabButton is 56dp minimum and allows two text
 * lines, so on a phone the Persian labels wrapped and the pills rendered
 * ~68dp tall (screenshot 54573). This is 34dp tall since round 93
 * (40dp in round 61, 48dp in round 60 — the three header rows
 * were too tall) with a single ellipsised line. The selected
 * tab is a filled pill (round 93, item 1): a darker disc with a
 * primary label (the floating bottom pill's selected language:
 * matte glass,
 * no highlight slab); in DEFAULT the disc is the opaque
 * primaryContainer so the state stays unmistakable without glass.
 * Unselected tabs are transparent over the pill.
 */
@Composable
private fun CompactLibraryTab(
    text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    // Round 69 (item 10): tab icon, tinted by the tab content colour.
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.height(34.dp).settingsFocusBorder(focused, PillShape),
        shape = PillShape,
        color = when {
            !selected -> Color.Transparent
            glassStyle -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.primary
        },
        contentColor = when {
            !selected -> MaterialTheme.colorScheme.onSurfaceVariant
            glassStyle -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onPrimary
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null,
                        modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
fun FavoriteItemCard(
    favorite: FavoriteItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onMoveToGroup: (FavoriteItem) -> Unit,
    // Round 65 (item 5): pin/unpin from the ⋮ menu (phone grid + TV).
    onTogglePin: (FavoriteItem) -> Unit,
    modifier: Modifier = Modifier,
    cardFocusRequester: FocusRequester? = null,
    thinTvFocus: Boolean = false,
    selected: Boolean = false,
    // Round 9, item 7 — filled heart on the poster (see CompactPosterCard).
    // Every item here is a favourite, so callers pass isFavorite = true;
    // the tap opens the screen's remove-confirmation dialog.
    isFavorite: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    var restoreAfterMenu by remember { mutableStateOf(false) }
    var focusedCard by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Round 49 (item 4): follow toggle for the ⋮ menu item below,
    // hoisted to card level so its permission launcher outlives the menu.
    val followToggle = rememberSeriesFollowToggle()
    val menuInteraction = remember { MutableInteractionSource() }
    val menuFocused by menuInteraction.collectIsFocusedAsState()
    LaunchedEffect(showMenu, restoreAfterMenu) {
        if (!showMenu) consumedLongPress = false
        if (!showMenu && restoreAfterMenu && cardFocusRequester != null) {
            withFrameNanos { }
            try { cardFocusRequester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            restoreAfterMenu = false
        }
    }
    val tvModifier = if (cardFocusRequester != null) modifier
        .focusRequester(cardFocusRequester)
        .onFocusChanged { focusedCard = it.hasFocus }
        .onPreviewKeyEvent { event ->
            val code = event.nativeKeyEvent.keyCode
            val isOk = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                code == android.view.KeyEvent.KEYCODE_ENTER
            if (event.type == KeyEventType.KeyUp && isOk && consumedLongPress) {
                consumedLongPress = false
                return@onPreviewKeyEvent true // Never click after opening actions with long OK.
            }
            if (!focusedCard) return@onPreviewKeyEvent false
            when {
                code == android.view.KeyEvent.KEYCODE_MENU -> {
                    if (event.type == KeyEventType.KeyDown) {
                        showMenu = true
                        restoreAfterMenu = true
                    }
                    true
                }
                isOk -> {
                    if (event.type == KeyEventType.KeyDown &&
                        event.nativeKeyEvent.repeatCount > 0) {
                        consumedLongPress = true
                        showMenu = true
                        restoreAfterMenu = true
                        true
                    } else false
                }
                else -> false
            }
        } else modifier

    CompactPosterCard(
        title = favorite.title, image = favorite.image, imdb = favorite.imdb,
        year = favorite.year,
        typeLabel = stringResource(if (favorite.type == "movie") R.string.card_movie else R.string.card_series),
        onClick = onClick, focusKey = "favorite-${favorite.type}-${favorite.id}",
        modifier = tvModifier, thinTvFocus = thinTvFocus, faTitle = favorite.faTitle,
        countries = favorite.country,
        isFavorite = isFavorite, onFavoriteClick = onFavoriteClick,
        overlay = {
            // Multi-select check badge (top-start of the poster).
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(3.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
            // Pin badge (round 65, item 5): matte dark disc like the
            // heart/⋮ discs, no highlight. Below the heart (top-start
            // column) so it never covers the heart or the selection
            // check badge; on TV, where the heart is hidden, it keeps
            // the same slot.
            // Round 66, item 3: placed against the heart's EXACT
            // geometry — the heart disc is 32dp at 4dp padding
            // (4–36dp, centre 20dp) now that its 48dp minimum
            // interactive size no longer inflates it into this badge
            // (CompactPosterCard). This 22dp badge (14dp icon + 4dp
            // padding) sits at start 9dp so its centre (20dp) lines
            // up under the heart's, and top 42dp leaves a clear 6dp
            // gap below the heart disc. In selection mode the 22dp
            // check badge above it (6dp padding) keeps an even
            // larger gap; on TV the slot is unchanged.
            if (favorite.isPinned) {
                Box(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 9.dp, top = 42.dp)
                        .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                        .padding(4.dp)
                ) {
                    Icon(Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.favorite_pinned),
                        tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            // Round 130: ⋮ back on poster bottom-end, medium 35dp visual disc in 40dp touch (48 TV), title full width.
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                ) {
                    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
                    Surface(
                        onClick = { showMenu = true; restoreAfterMenu = true },
                        interactionSource = menuInteraction,
                        modifier = Modifier
                            .tvFocusItem("favorite-menu-${favorite.type}-${favorite.id}")
                            .size(if (DeviceUtils.isTv(context)) 48.dp else 40.dp)
                            .settingsFocusBorder(menuFocused, CircleShape)
                            .glassBorder(CircleShape),
                        shape = CircleShape,
                        color = Color.Transparent,
                        contentColor = Color.White
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (DeviceUtils.isTv(context)) 40.dp else 35.dp).background(Color.Black.copy(alpha = 0.72f), CircleShape).glassBorder(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.favorite_more_options),
                                modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    FavoriteMenuItems(
                        favorite = favorite,
                        followToggle = followToggle,
                        onTogglePin = {
                            showMenu = false; restoreAfterMenu = false
                            onTogglePin(favorite)
                        },
                        onMoveToGroup = {
                            showMenu = false; restoreAfterMenu = false
                            onMoveToGroup(favorite)
                        },
                        onDelete = {
                            showMenu = false; restoreAfterMenu = false; onDelete()
                        },
                        onFollowDone = { showMenu = false; restoreAfterMenu = false }
                    )
                }
            }
        }
    )
}

/**
 * The Favourites card ⋮ menu items, shared by the grid card (phone +
 * TV, [FavoriteItemCard]) and the list row ([FavoriteListMenu]) so the
 * two views can never drift: pin/unpin first (round 65, item 5 —
 * label and icon reflect the current state: filled pin + «برداشتن
 * سنجاق»/Unpin while pinned, outlined pin + «سنجاق کردن»/Pin while
 * not), then move-to-playlist, follow/unfollow (round 49, item 4 —
 * series only, renders nothing on TV), delete last. Each callback is
 * responsible for closing its menu first.
 */
@Composable
private fun FavoriteMenuItems(
    favorite: FavoriteItem,
    followToggle: SeriesFollowToggle,
    onTogglePin: () -> Unit,
    onMoveToGroup: () -> Unit,
    onDelete: () -> Unit,
    onFollowDone: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(stringResource(
                if (favorite.isPinned) R.string.favorite_unpin
                else R.string.favorite_pin
            ))
        },
        leadingIcon = {
            Icon(
                if (favorite.isPinned) Icons.Default.PushPin
                else Icons.Outlined.PushPinOutlined,
                contentDescription = null
            )
        },
        modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
        onClick = onTogglePin
    )
    DropdownMenuItem(text = { Text(stringResource(R.string.favorite_move_playlist)) },
        leadingIcon = { MenuActionIcon(Icons.Default.PlaylistPlay) },
        modifier = Modifier.tvFocusBorder(),
        onClick = onMoveToGroup)
    SeriesFollowTarget.fromFavorite(favorite)?.let { target ->
        FollowSeriesMenuItem(
            target = target,
            toggle = followToggle,
            onDone = onFollowDone,
            modifier = Modifier.tvFocusBorder()
        )
    }
    DropdownMenuItem(text = { Text(stringResource(R.string.favorite_delete)) },
        leadingIcon = { MenuActionIcon(Icons.Default.Delete, destructive = true) },
        modifier = Modifier.tvFocusBorder(),
        onClick = onDelete)
}

/**
 * The ⋮ button + menu at the end of a Favourites list row (round 65,
 * item 5 — list rows had no card menu before; the grid card's menu is
 * in [FavoriteItemCard]).
 *
 * Round 66, item 4 — Jason's list screenshot: a big black box stuck
 * to the row's frame edge, not glassy in the glass modes. Two causes:
 * (1) it reused the grid ⋮'s matte black poster disc, but this button
 * sits on the row's card surface, not on a poster, so in Glass/Neon
 * it read as an opaque black slab among frosted surfaces; (2) the
 * 48dp minimum interactive size inflated the declared 34dp button to
 * a 48dp box centred in its slot, overflowing 7dp each side and
 * eating the row's 8dp padding down to ~1dp from the frame.
 *
 * Now it is the same control as the Favourites toolbar discs
 * ([FavoritesIconAction]): a 40dp circle (40dp touch target) with the
 * shared glass control fill ([glassControlColor] — the frosted
 * control-cluster surface, matte, no highlight) and the plain faint
 * [glassBorder] edge in Glass/Neon; in DEFAULT the fill is the opaque
 * scheme surface, one step off the row's surfaceVariant, so the disc
 * still reads without glass. Minimum-interactive enforcement is off
 * (round-63 pattern), so bounds, disc and touch target are one exact
 * 40dp circle: the row's own 8dp padding insets it from the frame
 * exactly like the poster thumb on the opposite side, and the 8dp
 * start padding keeps it clear of the title text.
 */
@Composable
private fun FavoriteListMenu(
    favorite: FavoriteItem,
    onTogglePin: () -> Unit,
    onMoveToGroup: (FavoriteItem) -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    // Hoisted above the menu so its permission launcher outlives it
    // (same pattern as the grid card).
    val followToggle = rememberSeriesFollowToggle()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    // Round 128, item 10: no start padding — the row's end column
    // spaces this disc from the text.
    Box {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified
        ) {
            Surface(
                onClick = { showMenu = true },
                interactionSource = interaction,
                modifier = Modifier
                    .tvFocusItem("favorite-menu-${favorite.type}-${favorite.id}")
                    .size(40.dp)
                    .settingsFocusBorder(focused, CircleShape)
                    .glassBorder(CircleShape),
                shape = CircleShape,
                color = if (glassStyle) glassControlColor()
                    else MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.favorite_more_options),
                        modifier = Modifier.size(20.dp))
                }
            }
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            FavoriteMenuItems(
                favorite = favorite,
                followToggle = followToggle,
                onTogglePin = { showMenu = false; onTogglePin() },
                onMoveToGroup = { showMenu = false; onMoveToGroup(favorite) },
                onDelete = { showMenu = false; onDelete() },
                onFollowDone = { showMenu = false }
            )
        }
    }
}

/**
 * Long-press + drag reorder for one Favorites grid card (phone only).
 *
 * How it works: after a long-press the card follows the finger (graphicsLayer
 * translation, slightly enlarged). Every time the accumulated drag crosses
 * half a card in either direction the item swaps with the neighbour in that
 * direction ([onMove] updates the list in memory) and the accumulated offset
 * is reduced by the jumped distance, so the card stays under the finger.
 * [onDragEnd] persists the new order (callers save with saveAllFavorites).
 * The grid does not auto-scroll during a drag, so reordering only reaches
 * items currently visible.
 *
 * The current index is kept in a remembered state (not captured by the
 * pointerInput block) because the list recomposes — and the index changes —
 * on every swap while the gesture is still running.
 *
 * Round 47, item 4: the swap math (including the RTL sign flip that grid
 * view in Persian was missing) lives in [FavoriteReorderMath.gridStep].
 */
@Composable
private fun DraggableFavoriteItem(
    favorite: FavoriteItem,
    index: Int,
    itemCount: Int,
    columns: Int,
    horizontalSpacing: androidx.compose.ui.unit.Dp,
    verticalSpacing: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onDragEnd: () -> Unit,
    // Round 93 (item 3): long-press released without
    // travelling enters selection; travelling is reorder.
    onLongPressSelect: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var travelPx by remember { mutableFloatStateOf(0f) }
    val longPressThresholdPx = with(LocalDensity.current) { 18.dp.toPx() }
    val longPressHaptic = LocalHapticFeedback.current
    var itemSize by remember { mutableStateOf(IntSize.Zero) }
    val currentIndex = remember { mutableIntStateOf(index) }
    currentIndex.intValue = index
    val currentCount = remember { mutableIntStateOf(itemCount) }
    currentCount.intValue = itemCount
    // Round 47, item 4: in RTL the grid fills right-to-left, so the
    // logical column delta is the negated physical drag (see
    // FavoriteReorderMath for the root cause). Without this, grid
    // drag-reorder in Persian swapped the wrong neighbour / stuck.
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val spacingXPx = with(density) { horizontalSpacing.toPx() }
    val spacingYPx = with(density) { verticalSpacing.toPx() }
    Box(
        Modifier
            .onSizeChanged { itemSize = it }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
                val scale = if (dragging) 1.06f else 1f
                scaleX = scale
                scaleY = scale
                shadowElevation = if (dragging) 12.dp.toPx() else 0f
                // Round 57, item 7 (same class as the Explore
                // tabs): no shape meant the default rectangle, so
                // the drag shadow had square corners sticking out
                // past the card's rounded ones. Both contents
                // (CompactPosterCard grid card, PosterListRow)
                // are LargeCardShape and exactly fill this box,
                // so the shadow now hugs the card. No backing
                // needed: the cards are opaque-surfaced and the
                // box has no padding/touch-target surplus.
                shape = LargeCardShape
                clip = false
            }
            .pointerInput(favorite, enabled, isRtl, columns) {
                if (!enabled) {
                    // Reorder unavailable (sort / playlist /
                    // search / already selecting): a plain
                    // long-press still enters selection.
                    if (onLongPressSelect != null) {
                        detectTapGestures(onLongPress = {
                            longPressHaptic.performHapticFeedback(
                                HapticFeedbackType.LongPress)
                            onLongPressSelect.invoke()
                        })
                    }
                    return@pointerInput
                }
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true; dragOffset = Offset.Zero
                        travelPx = 0f
                    },
                    onDragCancel = {
                        dragging = false; dragOffset = Offset.Zero
                        if (FavoritesHeaderLogic.posterLongPress(
                                travelPx, longPressThresholdPx
                            ) == FavoritesHeaderLogic.PosterLongPress.SELECTION
                        ) {
                            longPressHaptic.performHapticFeedback(
                                HapticFeedbackType.LongPress)
                            onLongPressSelect?.invoke()
                        }
                    },
                    onDragEnd = {
                        dragging = false; dragOffset = Offset.Zero
                        if (FavoritesHeaderLogic.posterLongPress(
                                travelPx, longPressThresholdPx
                            ) == FavoritesHeaderLogic.PosterLongPress.SELECTION
                        ) {
                            longPressHaptic.performHapticFeedback(
                                HapticFeedbackType.LongPress)
                            onLongPressSelect?.invoke()
                        } else {
                            onDragEnd()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        travelPx += kotlin.math.abs(dragAmount.x) +
                            kotlin.math.abs(dragAmount.y)
                        dragOffset += dragAmount
                        val step = FavoriteReorderMath.gridStep(
                            fromIndex = currentIndex.intValue,
                            itemCount = currentCount.intValue,
                            columns = columns,
                            dragOffsetX = dragOffset.x,
                            dragOffsetY = dragOffset.y,
                            itemWidth = itemSize.width.toFloat(),
                            itemHeight = itemSize.height.toFloat(),
                            horizontalSpacing = spacingXPx,
                            verticalSpacing = spacingYPx,
                            isRtl = isRtl
                        ) ?: return@detectDragGesturesAfterLongPress
                        onMove(currentIndex.intValue, step.targetIndex)
                        dragOffset -= Offset(step.consumedX, step.consumedY)
                    }
                )
            }
    ) {
        content()
    }
}

/**
 * Round 93 (item 4) — horizontal edge fade for the playlist
 * chips row: the physical start/end edge fades only while
 * the row can still scroll that way, so a cut-off chip reads
 * as scrollable instead of clipped. Symmetric in RTL/LTR
 * (physical edges), pointer input untouched. The offscreen
 * layer is what lets the DstIn gradient mask the chips
 * themselves rather than paint over them.
 */
private fun Modifier.horizontalEdgeFade(
    fadeStart: Boolean,
    fadeEnd: Boolean,
    fadeWidthPx: Float
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (fadeWidthPx <= 0f) return@drawWithContent
        if (fadeStart) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = fadeWidthPx
                ),
                size = androidx.compose.ui.geometry.Size(
                    fadeWidthPx.coerceAtMost(size.width), size.height
                ),
                blendMode = BlendMode.DstIn
            )
        }
        if (fadeEnd) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startX = size.width - fadeWidthPx,
                    endX = size.width
                ),
                topLeft = Offset(
                    (size.width - fadeWidthPx).coerceAtLeast(0f), 0f
                ),
                size = androidx.compose.ui.geometry.Size(
                    fadeWidthPx.coerceAtMost(size.width), size.height
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }
