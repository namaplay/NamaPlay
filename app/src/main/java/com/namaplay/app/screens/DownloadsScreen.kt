package com.namaplay.app.screens

import android.Manifest
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.components.AutoFitSingleLineText
import com.namaplay.app.components.CardTitleText
import com.namaplay.app.components.FullscreenImageViewer
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.ModernProgressBar
import com.namaplay.app.components.SettingsIconDisc
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.downloads.DownloadGroup
import com.namaplay.app.downloads.isStaleDownloadLinkError
import com.namaplay.app.downloads.refreshDownloadSource
import com.namaplay.app.downloads.DownloadTrailerKind
import com.namaplay.app.downloads.bidiIsolate
import com.namaplay.app.downloads.downloadPosterPreviewUrl
import com.namaplay.app.downloads.downloadQualityDisplayLabel
import com.namaplay.app.downloads.downloadQualityLabel
import com.namaplay.app.downloads.downloadShowsLiveSpeedEta
import com.namaplay.app.downloads.downloadSizePairText
import com.namaplay.app.downloads.downloadSpeedText
import com.namaplay.app.downloads.formatDownloadEtaClock
import com.namaplay.app.downloads.formatDownloadPercent
import com.namaplay.app.downloads.isolatedDownloadSizeText
import com.namaplay.app.downloads.storageUsedBytes
import com.namaplay.app.downloads.storageUsedFraction
import com.namaplay.app.downloads.ltrIsolate
import com.namaplay.app.downloads.downloadQualityWithoutTrailerWord
import com.namaplay.app.downloads.downloadTrailerKind
import com.namaplay.app.downloads.joinDownloadMetaParts
import com.namaplay.app.downloads.shouldRequestDownloadNotificationPermission
import com.namaplay.app.downloads.DownloadItem
import com.namaplay.app.downloads.DownloadSettings
import com.namaplay.app.downloads.DownloadWatchedState
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.downloads.DownloadStatus
import com.namaplay.app.downloads.DownloadsSort
import com.namaplay.app.downloads.DownloadStatusFilter
import com.namaplay.app.downloads.DownloadsTab
import com.namaplay.app.downloads.downloadIdsToPause
import com.namaplay.app.downloads.downloadIdsToResume
import com.namaplay.app.downloads.filterDownloadGroupsByStatus
import com.namaplay.app.downloads.downloadDisplayPath
import com.namaplay.app.downloads.downloadEffectiveSizeBytes
import com.namaplay.app.downloads.downloadSourceLabel
import com.namaplay.app.downloads.downloadsSelectionBar
import com.namaplay.app.downloads.downloadsTabCounts
import com.namaplay.app.downloads.downloadDetailsRoute
import com.namaplay.app.downloads.downloadWatchedState
import com.namaplay.app.downloads.filterDownloadGroupsBySearch
import com.namaplay.app.downloads.filterDownloadsByTab
import com.namaplay.app.downloads.pruneDownloadSelection
import com.namaplay.app.downloads.groupDownloads
import com.namaplay.app.downloads.sortDownloadGroups
import com.namaplay.app.downloads.toggleDownloadSelection
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.theme.GlassAlertDialog
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassControlColor
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.formatDisplayDateTime
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeTitleDigits
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.namaplay.app.ui.theme.AppModalBottomSheet

/**
 * Round 104 (Worker A) — pure decisions behind this screen's
 * tap/spacing/label rules, kept Android-free in this file so
 * they are unit-tested directly (DownloadsDetailSheetToolbarTest).
 *
 * Gap between the toolbar's sort and multi-select discs, in dp.
 * Round 103 raised it 6 -> 10dp and the two discs still read
 * as touching in the glass / neon-glass styles, where both
 * discs are translucent with only a faint matte border and
 * the eye merges their edges; 16dp of clear air separates
 * them unmistakably. It is plain layout spacing, identical
 * in every visual style (DEFAULT included) — no style
 * branch can shrink it back.
 */
internal const val DownloadsToolbarDiscSpacingDp = 16

/**
 * Round 128: clear air between the bulk-controls row and the
 * storage card below it — the bulk-controls bottom padding
 * plus the list's top content padding. The screenshot showed
 * the controls touching/overlapping the storage card's top
 * edge (only 2 + 4dp before); 10 + 4 = 14dp of plain layout
 * spacing, identical at every font size (the row's height is
 * intrinsic and grows with the font, never fixed, so it
 * cannot paint over the card) and in fa/en, light/dark and
 * every visual style. Round 129 keeps the gap with the
 * single filter/pause/resume row.
 */
internal const val DownloadsFilterStorageGapDp = 14

/**
 * Round 134, item 9: the storage card's two buttons
 * (clear completed / open folder) share the download
 * cards' compact 36dp height with a single-line
 * auto-fit label, in fa and en alike. Before, they were
 * the roomier wrapping button (38dp minimum, label
 * allowed a second line), which made the whole storage
 * card taller than its content needed — Jason asked
 * for the buttons and the card shorter.
 */
internal const val DownloadsStorageButtonHeightDp = 36

/** Which empty state the downloads list shows (round 128). */
internal enum class DownloadsEmptyKind {
    /** No downloads at all. */
    NO_DOWNLOADS,

    /** Downloads exist, but none in this tab. */
    TAB_EMPTY,

    /** A non-blank search query matched nothing. */
    SEARCH_EMPTY,

    /**
     * Empty/blank query with a status filter active and
     * nothing in that status — e.g. «تکمیل‌شده» with no
     * completed download. Round 128: this used to fall into
     * the search state and print «بارگیری‌ای با «» پیدا نشد»
     * (empty quotes) with a «پاک کردن جستجو» button for a
     * search that never happened.
     */
    FILTER_EMPTY
}

/**
 * Round 128 empty-state decision. A non-blank query is the
 * only search state (its hint quotes the query, so the
 * query must really be there); an empty or whitespace-only
 * query with a status filter is [DownloadsEmptyKind
 * .FILTER_EMPTY], whose hint names the status instead and
 * never quotes an empty query. With neither, an empty
 * library is [DownloadsEmptyKind.NO_DOWNLOADS] and an empty
 * tab subset is [DownloadsEmptyKind.TAB_EMPTY].
 */
internal fun downloadsEmptyKind(
    downloadsEmpty: Boolean,
    query: String,
    statusFilter: DownloadStatusFilter
): DownloadsEmptyKind = when {
    query.isNotBlank() -> DownloadsEmptyKind.SEARCH_EMPTY
    downloadsEmpty -> DownloadsEmptyKind.NO_DOWNLOADS
    statusFilter != DownloadStatusFilter.ALL ->
        DownloadsEmptyKind.FILTER_EMPTY
    else -> DownloadsEmptyKind.TAB_EMPTY
}

/**
 * «پاک کردن جستجو» / "Clear search" shows only for a real
 * (non-blank) search — never for a status-filter-only or
 * tab/library empty state (round 128).
 */
internal fun downloadsEmptyShowsClearSearch(
    kind: DownloadsEmptyKind
): Boolean = kind == DownloadsEmptyKind.SEARCH_EMPTY

/**
 * What a tap / long-press on a download card (group header
 * or inner episode/file row) does. Round 107 swapped the
 * two gestures: tap = «اطلاعات بارگیری», long-press =
 * «نمایش جزئیات» (rounds 104/106 had them the other way).
 */
internal enum class DownloadCardTapAction {
    /** «نمایش جزئیات» — the title's details page. */
    VIEW_DETAILS,

    /** «اطلاعات بارگیری» — this download's facts sheet. */
    INFO_SHEET,

    /** Expand / collapse a multi-download card. */
    TOGGLE_EXPANDED,

    /** Toggle the single download's selection pick. */
    TOGGLE_SELECTION,

    /** Enter selection with the whole group picked. */
    SELECT_GROUP
}

/**
 * Round 107: tapping a download card (its title/group
 * header) opens «اطلاعات بارگیری» — for a single-download
 * card, that download's facts sheet. The sheet is
 * per-download, so a multi-download header has no one
 * sheet to open: its tap expands/collapses to the
 * episode/file rows instead (the chevron keeps doing the
 * same), and tapping a row opens that row's sheet
 * ([downloadInnerRowTapAction]). The title details page
 * («نمایش جزئیات») moved to long-press
 * ([downloadCardLongPressAction]). Selection mode keeps
 * its existing taps exactly (single card toggles its
 * pick, multi card expands/collapses to reach its rows)
 * and never opens a sheet or navigates. The play buttons,
 * the ⋮ overflow and poster fullscreen are untouched.
 */
internal fun downloadCardTapAction(
    selectionMode: Boolean,
    isSingle: Boolean
): DownloadCardTapAction = when {
    selectionMode && isSingle ->
        DownloadCardTapAction.TOGGLE_SELECTION
    selectionMode -> DownloadCardTapAction.TOGGLE_EXPANDED
    isSingle -> DownloadCardTapAction.INFO_SHEET
    else -> DownloadCardTapAction.TOGGLE_EXPANDED
}

/**
 * Round 107: long-pressing a download card (its title/
 * group header) opens the title details page
 * («نمایش جزئیات») — single and multi alike. With no
 * catalogue identity there is no details page to open
 * ([hasDetailsRoute] false also when there is nowhere
 * to navigate to), so it falls back gracefully instead
 * of doing nothing, keeping the pre-swap long-press:
 * a single card opens its «اطلاعات بارگیری» sheet, a
 * multi card enters selection with the whole group
 * picked. Selection mode is unchanged exactly (single
 * toggles its pick, multi picks the whole group) and
 * never navigates.
 */
internal fun downloadCardLongPressAction(
    selectionMode: Boolean,
    isSingle: Boolean,
    hasDetailsRoute: Boolean
): DownloadCardTapAction = when {
    selectionMode && isSingle ->
        DownloadCardTapAction.TOGGLE_SELECTION
    selectionMode -> DownloadCardTapAction.SELECT_GROUP
    hasDetailsRoute -> DownloadCardTapAction.VIEW_DETAILS
    isSingle -> DownloadCardTapAction.INFO_SHEET
    else -> DownloadCardTapAction.SELECT_GROUP
}

/**
 * Round 107: tapping an INNER download card/row (one
 * episode / quality inside its title card) opens that
 * download's «اطلاعات بارگیری» sheet — completed or not,
 * identified or not; playing stays on the row's own play
 * button (and ⋮), the poster still opens fullscreen.
 * Selection mode still toggles the pick and never opens
 * a sheet.
 */
internal fun downloadInnerRowTapAction(
    selectionMode: Boolean
): DownloadCardTapAction = if (selectionMode) {
    DownloadCardTapAction.TOGGLE_SELECTION
} else {
    DownloadCardTapAction.INFO_SHEET
}

/**
 * Round 107: long-pressing an INNER row opens the title
 * details page («نمایش جزئیات»). A download with no
 * catalogue identity has no details page to open, so
 * its long-press falls back to its «اطلاعات بارگیری»
 * sheet (the pre-swap long-press) instead of doing
 * nothing. Selection mode still toggles the pick and
 * never navigates.
 */
internal fun downloadInnerRowLongPressAction(
    selectionMode: Boolean,
    hasDetailsRoute: Boolean
): DownloadCardTapAction = when {
    selectionMode -> DownloadCardTapAction.TOGGLE_SELECTION
    hasDetailsRoute -> DownloadCardTapAction.VIEW_DETAILS
    else -> DownloadCardTapAction.INFO_SHEET
}

/**
 * Round 106: the toolbar sort / multi-select discs in the glass
 * and neon-glass styles. At the DEFAULT 36dp with a translucent
 * fill and a faint alpha border, the glass discs read bigger
 * than their twins — a transparent ring around a pale centre,
 * floating beside the 40dp search pill. In glass/neon they are
 * a plain smaller 32dp disc (16dp icon) with NO ring at all:
 * unselected is the matte glass fill alone, selected is the
 * glass control fill + primary icon, no alpha border either
 * way. DEFAULT keeps its exact 36dp disc and selected ring.
 */
internal fun downloadsToolbarDiscSizeDp(isGlassStyle: Boolean): Int =
    if (isGlassStyle) 32 else 36

/** Icon size inside [downloadsToolbarDiscSizeDp]. */
internal fun downloadsToolbarDiscIconDp(isGlassStyle: Boolean): Int =
    if (isGlassStyle) 16 else 18

/** Whether the disc draws a border ring (DEFAULT selected only). */
internal fun downloadsToolbarDiscHasRing(
    isGlassStyle: Boolean,
    selected: Boolean
): Boolean = !isGlassStyle && selected

/**
 * The title-details route for a whole card: the first
 * download in the group that carries a catalogue identity
 * (group members normally share one title identity; a
 * legacy title-grouped card may mix identified and
 * unidentified downloads). Null when none does — the card
 * long-press then falls back, never a guessed title.
 */
internal fun downloadGroupDetailsRoute(
    items: List<DownloadItem>
): String? = items.firstNotNullOfOrNull { downloadDetailsRoute(it) }

/**
 * Round 104: every label:value row of the «اطلاعات بارگیری»
 * sheet carries a colon — «وضعیت: تکمیل‌شده» /
 * "Status: Completed". The colon is attached to the label's
 * logical end, so bidi places it correctly in both
 * languages (after the Persian word, at its visual left;
 * after the English word, at its visual right) and it can
 * never drift across to an LTR value (file name, path,
 * size) sitting in the value column. Exactly one colon:
 * a label that already ends with one (or stray spaces)
 * is normalised, not doubled. A blank label stays blank
 * rather than becoming a lone colon.
 */
internal fun downloadDetailLabelText(label: String): String {
    val trimmed = label.trim().trimEnd(':', '：').trimEnd()
    return if (trimmed.isEmpty()) "" else "$trimmed:"
}

/**
 * Round 105: the Downloads tabs + search toolbar collapse
 * together while scrolling down and restore on scroll up /
 * at the top — the Favourites tabs rule
 * ([FavoritesHeaderLogic.onScroll] hysteresis), applied to
 * both rows here. Never collapsed on TV (the remote's focus
 * may be sitting in the tabs/search; removing the focused
 * row would strand it), never with nothing to scroll (no
 * downloads, or the tab/search subset is empty — the empty
 * state keeps its search so it can be cleared).
 */
internal fun downloadsHeaderCollapsed(
    collapseStateCollapsed: Boolean,
    isTv: Boolean,
    hasDownloads: Boolean,
    hasDisplayed: Boolean
): Boolean = collapseStateCollapsed && !isTv &&
    hasDownloads && hasDisplayed

/**
 * Round 105: «اطلاعات بارگیری» values align to the layout
 * START edge — the right edge in fa, the left in en — never
 * centred and never paragraph-relative: a Latin value (size,
 * quality, file name) inside the fa sheet used to resolve
 * TextAlign.Start against its own LTR paragraph and land on
 * the opposite side from the Persian values above/below it,
 * so the column read as centred/ragged. Absolute Left/Right
 * by layout direction keeps every value on the one start
 * edge in both languages, LTR-forced values included.
 */
internal fun downloadDetailValueAlign(isRtl: Boolean): TextAlign =
    if (isRtl) TextAlign.Right else TextAlign.Left

/**
 * Round 105: card action buttons are one compact row in
 * fa and en alike (Resume / Cancel / Delete never wraps to
 * a second row). 36dp tall — down from the 38dp minimum the
 * wrapping FlowRow used, and one row instead of two where
 * the English labels used to wrap — so the card is shorter
 * in both languages; still a comfortable phone target and
 * the TV focus ring's exact shape.
 */
internal const val DownloadCardActionHeightDp = 36

/**
 * Round 100 (Worker B, UI) — the Downloads section: a bottom-bar tab
 * directly before Settings (TV: sidebar item in the same stored
 * order). It renders [DownloadManager.items] exactly as the engine
 * publishes it — poster, title, status, progress, bytes, speed, ETA,
 * error — with the actions each status allows, a storage summary,
 * clear-completed and an empty state. The screen owns no download
 * state of its own; every action goes through [DownloadManager].
 *
 * Round 100 addition: All / Movies / Series segmented tabs (the
 * Favourites low filled-active tabs; unknown media type is All-only),
 * list-only grouped cards (one card per title: a series card expands
 * its episodes, a movie card lists its qualities, each download
 * played/deleted separately), persisted sort (date/size/name/status),
 * search,
 * long-press (or ⋮ → Details) details sheet, and selection mode with
 * bulk delete. Long-press opens details, so selection is entered
 * from the toolbar disc or an item's ⋮ menu; in selection mode tap
 * and long-press both toggle, and the Favourites-style bottom bar
 * carries count / select-all / delete / Done. Tab, sort and search
 * compose in that order (see DownloadsListLogic), and selection
 * only ever acts on the displayed subset (switching tab exits it).
 * Round 105: tabs + search collapse on scroll down and
 * restore on scroll up / at the top (the Favourites rule;
 * phone only, empty states keep them), card actions are
 * one compact row in fa/en, an unnamed quality never
 * prints as «null», and «اطلاعات بارگیری» values align to
 * the start edge. Round 104: tapping a card header opens
 * the title details page («نمایش جزئیات») instead of the
 * play options (rows,
 * play buttons, overflow, poster fullscreen and selection
 * taps unchanged; long-press still «اطلاعات بارگیری»), every
 * label:value row of that info sheet carries a colon, and
 * the sort / multi-select discs get clear 16dp spacing.
 * Round 106: an inner episode/quality row tap also opens
 * «نمایش جزئیات» (long-press stays «اطلاعات بارگیری», poster
 * stays fullscreen), a retry after HTTP 404 refreshes the
 * link first (FreshDownloadLink), and the sort / multi-select
 * discs are smaller with no transparent ring in glass/neon.
 * Round 107 swaps tap and long-press (superseding the
 * round-104/106 gesture assignment above): tap opens
 * «اطلاعات بارگیری» (a multi header expands to its rows,
 * whose taps open their own sheets), long-press opens
 * «نمایش جزئیات» (no catalogue identity: single/inner
 * fall back to the info sheet, multi to select-group).
 * Selection mode, poster fullscreen, play buttons, the
 * ⋮ overflow and the chevron are unchanged.
 *
 * Glass like the other sections, in every visual style: the shared
 * MainSectionHeader pill, GlassCard rows, chrome-pill tabs/selection
 * bar, glassControlColor selected states and glassDialogColor sheets
 * — shared glass surfaces throughout, no opaque highlight blocks
 * (round 102; the helpers themselves decide DEFAULT's fill).
 * Every control is focusable with the gold TV ring; the ⋮ menu is
 * the remote's path to details/selection where long-press is not.
 */
@Composable
fun DownloadsScreen(navController: NavController?) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    LaunchedEffect(context) { DownloadManager.ensureLoaded(context) }
    val downloads by DownloadManager.items.collectAsState()
    // Round 101: "show this download" request set on enqueue
    // (DownloadManager.pendingFocusId) — collected below to
    // expand/scroll to/highlight its group, then consumed.
    val pendingFocusId by DownloadManager.pendingFocusId
        .collectAsState()
    val listState = rememberLazyListState()
    // Round 105: tabs + search collapse on scroll down,
    // restore on scroll up / at the top — exactly the
    // Favourites tabs mechanism (FavoritesHeaderLogic
    // hysteresis, same threshold), covering both rows.
    // The header pill above never moves.
    var headerCollapse by remember {
        mutableStateOf(FavoritesHeaderLogic.CollapseState())
    }
    val headerCollapseThresholdPx = with(LocalDensity.current) {
        FavoritesHeaderLogic.COLLAPSE_THRESHOLD_DP.dp.toPx()
    }
    LaunchedEffect(listState, headerCollapseThresholdPx) {
        snapshotFlow {
            listState.firstVisibleItemIndex to
                listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            headerCollapse = FavoritesHeaderLogic.onScroll(
                state = headerCollapse,
                positionPx = FavoritesHeaderLogic
                    .scrollPositionPx(index, offset),
                atTop = index == 0 && offset == 0,
                thresholdPx = headerCollapseThresholdPx
            )
        }
    }
    var highlightedGroupKey by remember {
        mutableStateOf<String?>(null)
    }
    var highlightToken by remember { mutableIntStateOf(0) }

    var tab by remember { mutableStateOf(DownloadsTab.ALL) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(StorageUtils.getDownloadsSort(context)) }
    var statusFilter by remember { mutableStateOf(DownloadStatusFilter.ALL) }
    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(context) {
        DownloadSettings.ensureLoaded(context)
    }
    // Round 102: download notifications actually show. The
    // POST_NOTIFICATIONS grant was only ever requested on
    // first Follow Series, so enabled-in-app download
    // notifications were silently hidden by Android for
    // everyone else. Ask here, contextually — notifications
    // on in the app and a download actually active (this
    // screen is where a started download lands, and where
    // resume/retry happen) — once per visit, never on cold
    // start and never when the user turned them off in-app.
    var notificationPermissionRequested by remember {
        mutableStateOf(false)
    }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { /* granted or not, downloads run either way */ }
    val hasActiveDownload = downloads.any {
        it.status == DownloadStatus.DOWNLOADING ||
            it.status == DownloadStatus.QUEUED
    }
    LaunchedEffect(hasActiveDownload) {
        if (notificationPermissionRequested) return@LaunchedEffect
        DownloadSettings.ensureLoaded(context)
        if (shouldRequestDownloadNotificationPermission(
                sdkInt = Build.VERSION.SDK_INT,
                notificationsEnabledInApp =
                    DownloadSettings.notifications.value,
                permissionGranted =
                    DownloadManager.hasNotificationPermission(context),
                hasActiveDownload = hasActiveDownload
            )
        ) {
            notificationPermissionRequested = true
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }
    // Round 103: watched state lives on the download record
    // itself (projected onto the item, republished by the
    // engine when the player saves) — playback history /
    // Continue Watching is never read here.
    fun watchedFor(item: DownloadItem): DownloadWatchedState? =
        downloadWatchedState(item)
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var detailsId by remember { mutableStateOf<String?>(null) }
    var playOptionsId by remember { mutableStateOf<String?>(null) }
    // Round 103: tapping a poster (card / details / play
    // options) opens it fullscreen — never the play options.
    var fullscreenPoster by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    var deleteTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var showDeleteSelected by remember { mutableStateOf(false) }
    var showClearCompleted by remember { mutableStateOf(false) }

    fun actionFailed() {
        Toast.makeText(
            context,
            context.getString(R.string.downloads_action_failed),
            Toast.LENGTH_SHORT
        ).show()
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    // A deleted/cleared download must not keep counting as selected;
    // an emptied list ends selection mode entirely.
    LaunchedEffect(downloads) {
        val pruned = pruneDownloadSelection(
            selectedIds, downloads.map { it.id }
        )
        if (pruned != selectedIds) selectedIds = pruned
        if (downloads.isEmpty() && selectionMode) exitSelection()
    }
    BackHandler(enabled = selectionMode) { exitSelection() }

    val tabCounts = remember(downloads) { downloadsTabCounts(downloads) }
    val displayedGroups = remember(downloads, tab, sort, query, statusFilter) {
        filterDownloadGroupsByStatus(
            filterDownloadGroupsBySearch(
                sortDownloadGroups(
                    groupDownloads(filterDownloadsByTab(downloads, tab)), sort
                ),
                query
            ),
            statusFilter
        )
    }
    val displayed = remember(displayedGroups) {
        displayedGroups.flatMap { it.items }
    }
    val detailsItem = detailsId?.let { id ->
        downloads.firstOrNull { it.id == id }
    }

    // Round 101: honour pendingFocusId. Keyed on the id only
    // (progress updates republish downloads constantly and must
    // not restart/re-scroll); the latest lists are read through
    // rememberUpdatedState. If the title is filtered out by the
    // current tab/search, reset both so it can appear; wait
    // briefly for the item/group to publish after enqueue, then
    // expand its group, highlight it, scroll it into view
    // (+1: the storage card is LazyColumn item 0) and consume
    // the request. A stale id that never appears is consumed
    // too, so it cannot hijack a later visit.
    val downloadsNow by rememberUpdatedState(downloads)
    val displayedGroupsNow by rememberUpdatedState(displayedGroups)
    LaunchedEffect(pendingFocusId) {
        val focusId = pendingFocusId ?: return@LaunchedEffect
        fun groupOf() = displayedGroupsNow.firstOrNull { group ->
            group.items.any { it.id == focusId }
        }
        var group = groupOf()
        if (group == null &&
            downloadsNow.any { it.id == focusId }
        ) {
            tab = DownloadsTab.ALL
            query = ""
            statusFilter = DownloadStatusFilter.ALL
            exitSelection()
        }
        var waitedMs = 0
        while (group == null && waitedMs < 3000) {
            delay(100)
            waitedMs += 100
            group = groupOf()
        }
        if (group == null) {
            DownloadManager.consumeDownloadFocus(focusId)
            return@LaunchedEffect
        }
        expandedGroups = expandedGroups + group.key
        highlightedGroupKey = group.key
        highlightToken++
        val index = displayedGroupsNow.indexOfFirst {
            it.key == group.key
        }
        if (index >= 0) {
            listState.animateScrollToItem(index + 1)
        }
        DownloadManager.consumeDownloadFocus(focusId)
    }
    // The highlight is a transient "here it is" ring.
    LaunchedEffect(highlightToken) {
        if (highlightToken == 0) return@LaunchedEffect
        delay(2500)
        highlightedGroupKey = null
    }

    // Round 106: ids whose dead (HTTP 404) link is being
    // refreshed before a retry; repeat taps on them wait.
    val retryScope = rememberCoroutineScope()
    var refreshingRetryIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    // Round 106: retrying a download that failed with HTTP 404
    // (a stale favourite link) re-resolves the link against the
    // catalogue first instead of re-trying the same dead URL.
    // A fresh URL starts as a new download with the same title /
    // poster / quality / catalogue identity and only then is the
    // dead entry removed, so a refresh or enqueue failure leaves
    // the failed row exactly as it was; with no fresh link the
    // plain retry runs (the 404 may have been transient). Any
    // other failure retries exactly as before.
    fun retryDownload(item: DownloadItem) {
        val ref = item.catalogueRef
        if (item.status != DownloadStatus.FAILED ||
            !isStaleDownloadLinkError(item.errorMessage) ||
            ref == null
        ) {
            DownloadManager.retry(context, item.id)
            return
        }
        if (item.id in refreshingRetryIds) return
        refreshingRetryIds = refreshingRetryIds + item.id
        Toast.makeText(
            context,
            context.getString(R.string.download_refreshing_link),
            Toast.LENGTH_SHORT
        ).show()
        retryScope.launch {
            try {
                val fresh = refreshDownloadSource(
                    context, ref, item.quality, item.sourceType
                )
                if (fresh == null || fresh.url.isBlank() ||
                    fresh.url == item.sourceUrl
                ) {
                    DownloadManager.retry(context, item.id)
                } else {
                    when (DownloadManager.enqueueResult(
                        context = context,
                        url = fresh.url,
                        title = item.title,
                        posterUrl = item.posterUrl,
                        quality = downloadQualityLabel(fresh.quality)
                            ?: item.quality,
                        sourceType = fresh.type
                            .takeIf { it.isNotBlank() }
                            ?: item.sourceType,
                        catalogueRef = ref
                    )) {
                        is DownloadManager.EnqueueResult.Started ->
                            DownloadManager.delete(
                                context, item.id, deleteFile = true
                            )
                        // A same-quality download already exists
                        // (or the enqueue was refused): keep the
                        // failed row, never delete it into a void.
                        else -> actionFailed()
                    }
                }
            } finally {
                refreshingRetryIds = refreshingRetryIds - item.id
            }
        }
    }

    fun onAction(item: DownloadItem, action: DownloadUiAction) {
        when (action) {
            DownloadUiAction.PAUSE -> DownloadManager.pause(context, item.id)
            DownloadUiAction.RESUME ->
                // Resuming a 404-failed download is a retry of a
                // dead link too (round 106).
                if (item.status == DownloadStatus.FAILED) {
                    retryDownload(item)
                } else {
                    DownloadManager.resume(context, item.id)
                }
            DownloadUiAction.CANCEL -> DownloadManager.cancel(context, item.id)
            DownloadUiAction.RETRY -> retryDownload(item)
            DownloadUiAction.PLAY -> playOptionsId = item.id
            DownloadUiAction.SHARE -> {
                if (!DownloadManager.share(context, item.id)) actionFailed()
            }
            DownloadUiAction.OPEN_FOLDER -> {
                if (!DownloadManager.openFolder(context, item.id)) {
                    actionFailed()
                }
            }
            DownloadUiAction.DELETE -> {
                if (DownloadSettings.confirmDelete.value) {
                    deleteTarget = item
                } else {
                    DownloadManager.delete(context, item.id, deleteFile = true)
                }
            }
            DownloadUiAction.DETAILS -> detailsId = item.id
            DownloadUiAction.VIEW_DETAILS -> {
                // Title details page (genre/description/…): the
                // existing SingleMovie/SingleSeries screens,
                // offline details cache first. The menu only
                // offers this with a catalogue identity.
                downloadDetailsRoute(item)?.let { route ->
                    navController?.navigate(route)
                }
            }
            DownloadUiAction.SELECT -> {
                selectionMode = true
                selectedIds = selectedIds + item.id
            }
        }
    }

    // Round 107: episode/file ROW tap (inside the card)
    // opens that download's «اطلاعات بارگیری» sheet — not
    // «نمایش جزئیات» (long-press / ⋮) and not play options
    // (the row's play button). Selection mode is unchanged.
    fun onItemTap(item: DownloadItem) {
        when (downloadInnerRowTapAction(selectionMode)) {
            DownloadCardTapAction.INFO_SHEET ->
                detailsId = item.id
            DownloadCardTapAction.TOGGLE_SELECTION ->
                selectedIds =
                    toggleDownloadSelection(selectedIds, item.id)
            // A row tap never resolves to these.
            DownloadCardTapAction.VIEW_DETAILS,
            DownloadCardTapAction.TOGGLE_EXPANDED,
            DownloadCardTapAction.SELECT_GROUP -> Unit
        }
    }

    // Round 107: card (title/group header) tap opens
    // «اطلاعات بارگیری» for a single-download card; a multi
    // header expands/collapses to its rows (the sheet is
    // per-download — each row tap opens its own), exactly
    // like its chevron. See downloadCardTapAction;
    // selection-mode taps are unchanged.
    fun onGroupCardTap(group: DownloadGroup) {
        when (
            downloadCardTapAction(
                selectionMode = selectionMode,
                isSingle = group.items.size == 1
            )
        ) {
            DownloadCardTapAction.INFO_SHEET ->
                group.items.firstOrNull()?.let { detailsId = it.id }
            DownloadCardTapAction.TOGGLE_SELECTION ->
                group.items.firstOrNull()?.let { item ->
                    selectedIds =
                        toggleDownloadSelection(selectedIds, item.id)
                }
            DownloadCardTapAction.TOGGLE_EXPANDED ->
                expandedGroups = if (group.key in expandedGroups) {
                    expandedGroups - group.key
                } else {
                    expandedGroups + group.key
                }
            // A header tap never resolves to these.
            DownloadCardTapAction.VIEW_DETAILS,
            DownloadCardTapAction.SELECT_GROUP -> Unit
        }
    }

    // Round 107: inner-row long-press opens «نمایش جزئیات»;
    // with no catalogue identity it falls back to the
    // «اطلاعات بارگیری» sheet. Selection mode unchanged
    // (toggle the pick, never navigate).
    fun onItemLongPress(item: DownloadItem) {
        val route = downloadDetailsRoute(item)
        when (
            downloadInnerRowLongPressAction(
                selectionMode = selectionMode,
                hasDetailsRoute = route != null &&
                    navController != null
            )
        ) {
            DownloadCardTapAction.VIEW_DETAILS ->
                route?.let { navController?.navigate(it) }
            DownloadCardTapAction.INFO_SHEET ->
                detailsId = item.id
            DownloadCardTapAction.TOGGLE_SELECTION ->
                selectedIds =
                    toggleDownloadSelection(selectedIds, item.id)
            // A row long-press never resolves to these.
            DownloadCardTapAction.TOGGLE_EXPANDED,
            DownloadCardTapAction.SELECT_GROUP -> Unit
        }
    }

    // Round 107: group-header long-press opens
    // «نمایش جزئیات» (single and multi); with no catalogue
    // identity a single card falls back to its
    // «اطلاعات بارگیری» sheet and a multi card to
    // select-group. Selection mode unchanged (single
    // toggles its pick, multi picks the whole group).
    fun onGroupCardLongPress(group: DownloadGroup) {
        val route = downloadGroupDetailsRoute(group.items)
        when (
            downloadCardLongPressAction(
                selectionMode = selectionMode,
                isSingle = group.items.size == 1,
                hasDetailsRoute = route != null &&
                    navController != null
            )
        ) {
            DownloadCardTapAction.VIEW_DETAILS ->
                route?.let { navController?.navigate(it) }
            DownloadCardTapAction.INFO_SHEET ->
                group.items.firstOrNull()?.let { detailsId = it.id }
            DownloadCardTapAction.TOGGLE_SELECTION ->
                group.items.firstOrNull()?.let { item ->
                    selectedIds =
                        toggleDownloadSelection(selectedIds, item.id)
                }
            DownloadCardTapAction.SELECT_GROUP -> {
                selectionMode = true
                selectedIds = selectedIds +
                    group.items.map { it.id }
            }
            // A header long-press never expands/collapses;
            // that stays on tap / the chevron.
            DownloadCardTapAction.TOGGLE_EXPANDED -> Unit
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // The shared section header exactly as Home / Explore /
        // Favourites: title, centred logo, language + theme cluster
        // (no heart anywhere), original arrangement and the shared
        // long-press drag order (HeaderOrderSettings).
        MainSectionHeader(
            title = stringResource(R.string.downloads),
            navController = navController,
            titleIcon = Icons.Default.Download
        )
        if (downloads.isNotEmpty()) {
            val headerCollapsed = downloadsHeaderCollapsed(
                collapseStateCollapsed = headerCollapse.collapsed,
                isTv = DeviceUtils.isTv(context),
                hasDownloads = downloads.isNotEmpty(),
                hasDisplayed = displayedGroups.isNotEmpty()
            )
            val headerReducedMotion = rememberReducedMotion()
            AnimatedVisibility(
                visible = !headerCollapsed,
                enter = if (headerReducedMotion) {
                    EnterTransitionNone
                } else {
                    expandVertically(tween(220)) + fadeIn(tween(220))
                },
                exit = if (headerReducedMotion) {
                    ExitTransitionNone
                } else {
                    shrinkVertically(tween(220)) +
                        fadeOut(tween(180))
                }
            ) {
              Column {
            DownloadsTabs(
                tab = tab,
                counts = tabCounts,
                language = language,
                onTabChange = { newTab ->
                    if (newTab != tab) {
                        tab = newTab
                        // Selection acts within one tab only.
                        exitSelection()
                    }
                }
            )
            DownloadsToolbar(
                query = query,
                onQueryChange = { query = it },
                sort = sort,
                onSortChange = { newSort ->
                    sort = newSort
                    StorageUtils.setDownloadsSort(context, newSort)
                },
                selectionMode = selectionMode,
                onToggleSelection = {
                    if (selectionMode) exitSelection()
                    else selectionMode = true
                }
            )
            DownloadsBulkControls(
                canPauseAll = downloadIdsToPause(downloads).isNotEmpty(),
                canResumeAll = downloadIdsToResume(downloads).isNotEmpty(),
                statusFilter = statusFilter,
                onPauseAll = {
                    downloadIdsToPause(downloads).forEach { id ->
                        DownloadManager.pause(context, id)
                    }
                },
                onResumeAll = {
                    downloadIdsToResume(downloads).forEach { id ->
                        DownloadManager.resume(context, id)
                    }
                },
                onStatusFilterChange = { statusFilter = it }
            )
              }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val bottomPadding = 16.dp + bottomBarClearance() +
                if (selectionMode) 64.dp else 0.dp
            val storageCard: @Composable () -> Unit = {
                StorageSummaryCard(
                    downloads = downloads,
                    onClearCompleted = { showClearCompleted = true },
                    onOpenFolder = {
                        if (!DownloadManager.openFolder(context)) {
                            actionFailed()
                        }
                    }
                )
            }
            val emptyContent: @Composable () -> Unit = {
                DownloadsEmptyState(
                    downloadsEmpty = downloads.isEmpty(),
                    query = query,
                    statusFilter = statusFilter,
                    onClearSearch = {
                        query = ""
                        statusFilter = DownloadStatusFilter.ALL
                    }
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, top = 4.dp, end = 16.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "downloads-storage") { storageCard() }
                if (displayedGroups.isEmpty()) {
                    item(key = "downloads-empty") { emptyContent() }
                } else {
                    items(displayedGroups, key = { it.key }) { group ->
                        DownloadGroupCard(
                            group = group,
                            highlighted =
                                group.key == highlightedGroupKey,
                            expanded = group.key in expandedGroups ||
                                group.items.size == 1,
                            selectionMode = selectionMode,
                            selectedIds = selectedIds,
                            watchedFor = { watchedFor(it) },
                            onToggleExpanded = {
                                expandedGroups =
                                    if (group.key in expandedGroups) {
                                        expandedGroups - group.key
                                    } else {
                                        expandedGroups + group.key
                                    }
                            },
                            onCardTap = { onGroupCardTap(group) },
                            onCardLongPress = {
                                onGroupCardLongPress(group)
                            },
                            onItemTap = { onItemTap(it) },
                            onItemLongPress = { onItemLongPress(it) },
                            onAction = { item, action ->
                                onAction(item, action)
                            },
                            onPosterTap = { url, title ->
                                fullscreenPoster = url to title
                            }
                        )
                    }
                }
            }

            DownloadsSelectionBar(
                selectionMode = selectionMode,
                selectedCount = selectedIds.size,
                displayedCount = displayed.size,
                language = language,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomBarClearance() + 8.dp),
                onSelectAll = {
                    selectedIds = selectedIds + displayed.map { it.id }
                },
                onDeleteSelected = {
                    if (DownloadSettings.confirmDelete.value) {
                        showDeleteSelected = true
                    } else {
                        DownloadManager.deleteMany(context, selectedIds)
                        exitSelection()
                    }
                },
                onDone = { exitSelection() }
            )

        }
    }

    detailsItem?.let { item ->
        DownloadDetailsSheet(
            item = item,
            watched = watchedFor(item),
            onDismiss = { detailsId = null },
            onPosterTap = { url, title ->
                fullscreenPoster = url to title
            },
            onAction = { action ->
                // Pause/resume/retry keep the sheet open (it re-renders
                // live from the engine); the rest leave the sheet.
                if (action != DownloadUiAction.PAUSE &&
                    action != DownloadUiAction.RESUME &&
                    action != DownloadUiAction.RETRY
                ) {
                    detailsId = null
                }
                onAction(item, action)
            }
        )
    }

    playOptionsId?.let { id ->
        downloads.firstOrNull { it.id == id }?.let { item ->
            DownloadPlayOptionsSheet(
                item = item,
                watched = watchedFor(item),
                onDismiss = { playOptionsId = null },
                onPosterTap = { url, title ->
                    fullscreenPoster = url to title
                },
                onPlayInternal = {
                    playOptionsId = null
                    if (!DownloadManager.play(context, item.id)) {
                        actionFailed()
                    }
                },
                onPlayExternal = { player ->
                    playOptionsId = null
                    // Always shown, like the streaming options:
                    // an absent player says so by name instead
                    // of a generic failure.
                    if (DownloadManager.installedPackage(
                            context, player
                        ) == null
                    ) {
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.app_not_installed,
                                player.displayName
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (!DownloadManager.playExternal(
                            context, item.id, player
                        )
                    ) {
                        actionFailed()
                    }
                }
            )
        }
    }

    fullscreenPoster?.let { (url, title) ->
        FullscreenImageViewer(
            imageUrl = url,
            title = title,
            onClose = { fullscreenPoster = null }
        )
    }

    deleteTarget?.let { item ->
        GlassAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.downloads_delete_title)) },
            text = {
                Text(
                    stringResource(R.string.downloads_delete_message, bidiIsolate(item.title.localizeTitleDigits(language))),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadManager.delete(context, item.id, deleteFile = true)
                        deleteTarget = null
                    },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteSelected) {
        GlassAlertDialog(
            onDismissRequest = { showDeleteSelected = false },
            title = {
                Text(stringResource(R.string.downloads_delete_selected_title))
            },
            text = {
                Text(
                    stringResource(
                        R.string.downloads_delete_selected_message,
                        selectedIds.size
                    ).localizeDigits(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadManager.deleteMany(
                            context, selectedIds, deleteFile = true
                        )
                        showDeleteSelected = false
                        exitSelection()
                    },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteSelected = false },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showClearCompleted) {
        GlassAlertDialog(
            onDismissRequest = { showClearCompleted = false },
            title = { Text(stringResource(R.string.downloads_clear_completed)) },
            text = {
                Text(
                    stringResource(R.string.downloads_clear_completed_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadManager.clearCompleted(context)
                        showClearCompleted = false
                    },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(stringResource(R.string.downloads_clear_completed))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearCompleted = false },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

// Reduced-motion enter/exit for the selection bar (the Favourites
// bar's EnterTransition.None / ExitTransition.None, named once).
private val EnterTransitionNone =
    androidx.compose.animation.EnterTransition.None
private val ExitTransitionNone =
    androidx.compose.animation.ExitTransition.None

/** One user action on one download, from a row/card/menu/sheet. */
private enum class DownloadUiAction {
    PAUSE, RESUME, CANCEL, RETRY, PLAY, SHARE, OPEN_FOLDER,
    DELETE, DETAILS, VIEW_DETAILS, SELECT
}

/**
 * All / Movies / Series segmented tabs: the Favourites low (34dp)
 * filled-active tabs in a chrome pill, each with its live count.
 */
@Composable
private fun DownloadsTabs(
    tab: DownloadsTab,
    counts: Map<DownloadsTab, Int>,
    language: String,
    onTabChange: (DownloadsTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp, bottom = 6.dp)
            .clip(PillShape)
            .background(chromePillColor())
            .glassChrome(PillShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DownloadsTabButton(
            text = stringResource(R.string.downloads_tab_all),
            count = counts[DownloadsTab.ALL] ?: 0,
            language = language,
            icon = Icons.Default.Download,
            selected = tab == DownloadsTab.ALL,
            onClick = { onTabChange(DownloadsTab.ALL) },
            modifier = Modifier.weight(1f)
        )
        DownloadsTabButton(
            text = stringResource(R.string.downloads_tab_movies),
            count = counts[DownloadsTab.MOVIES] ?: 0,
            language = language,
            icon = Icons.Default.Movie,
            selected = tab == DownloadsTab.MOVIES,
            onClick = { onTabChange(DownloadsTab.MOVIES) },
            modifier = Modifier.weight(1f)
        )
        DownloadsTabButton(
            text = stringResource(R.string.downloads_tab_series),
            count = counts[DownloadsTab.SERIES] ?: 0,
            language = language,
            icon = Icons.Default.Tv,
            selected = tab == DownloadsTab.SERIES,
            onClick = { onTabChange(DownloadsTab.SERIES) },
            modifier = Modifier.weight(1f)
        )
    }
}

/** One segmented tab (the Favourites CompactLibraryTab look). */
@Composable
private fun DownloadsTabButton(
    text: String,
    count: Int,
    language: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 102: selected = the shared glass control surface
    // with a primary label and matte border in every style —
    // no opaque primary/primaryContainer highlight block.
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.height(32.dp)
            .then(
                if (selected) {
                    Modifier.border(
                        BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary
                                .copy(alpha = 0.65f)
                        ),
                        PillShape
                    )
                } else {
                    Modifier
                }
            )
            .settingsFocusBorder(focused, PillShape),
        shape = PillShape,
        color = if (selected) glassControlColor()
        else Color.Transparent,
        contentColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    // Count isolated so bidi never separates it
                    // from the tab word (round 102).
                    text = text + " " + bidiIsolate(
                        count.toString().localizeDigits(language)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold
                    else FontWeight.Normal
                )
            }
        }
    }
}

/**
 * Search + sort + select, one row under the tabs (Downloads is
 * list-only grouped cards, no grid toggle). The search field is
 * the Favourites slim pill
 * field (matte glassFill, clear button inside); the discs beside it
 * fill while their state is active (non-default sort / selection).
 */
@Composable
private fun DownloadsToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    sort: DownloadsSort,
    onSortChange: (DownloadsSort) -> Unit,
    selectionMode: Boolean,
    onToggleSelection: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Round 101: a slim 40dp search pill (BasicTextField in a
        // matte pill) instead of the default-height
        // OutlinedTextField, whose internal minimum made the
        // field ~64dp tall and pushed tabs+search+storage over
        // the top third of the screen. The row is inset a touch
        // more than the tabs/storage (20dp vs 16dp) so the field
        // also reads narrower, not wall-to-wall.
        val searchInteraction = remember { MutableInteractionSource() }
        val searchFocused by searchInteraction
            .collectIsFocusedAsState()
        Box(
            modifier = Modifier.weight(1f).height(40.dp)
                .clip(PillShape)
                .background(
                    glassFill(MaterialTheme.colorScheme.surfaceVariant)
                )
                .border(
                    1.dp,
                    if (searchFocused) {
                        MaterialTheme.colorScheme.primary
                            .copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                            .copy(alpha = 0.15f)
                    },
                    PillShape
                )
                .padding(start = 12.dp, end = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(
                                R.string.downloads_search_hint
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium
                            .copy(
                                color = MaterialTheme.colorScheme
                                    .onSurface
                            ),
                        cursorBrush = SolidColor(
                            MaterialTheme.colorScheme.primary
                        ),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        interactionSource = searchInteraction,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(32.dp)
                            .tvFocusBorder(CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(
                                R.string.search_clear
                            ),
                            tint = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        DownloadsSortDisc(sort = sort, onSortChange = onSortChange)
        // Round 103 raised this gap 6 -> 10dp and the sort /
        // multi-select discs still read as touching in the
        // glass and neon-glass styles (translucent discs,
        // faint borders — their edges merge visually).
        // Round 104: a clear 16dp of air between the two
        // round buttons, in every style (plain layout
        // spacing, no style branch); see
        // DownloadsToolbarDiscSpacingDp.
        Spacer(
            Modifier.width(DownloadsToolbarDiscSpacingDp.dp)
        )
        DownloadsIconAction(
            icon = Icons.Default.CheckCircle,
            contentDescription = stringResource(R.string.downloads_select),
            selected = selectionMode,
            onClick = onToggleSelection
        )
    }
}

/**
 * Round 127: «مکث همه» / «ادامهٔ همه» / status filter under the
 * downloads search toolbar. Pause/resume act on the whole list
 * (not just the visible tab/filter) and disable honestly when
 * nothing matches.
 *
 * Round 128 (item 5): the six status labels were truncated —
 * the filter button shared one fixed row three ways
 * (`weight(1f)` + ellipsis), so «در حال بارگیری» /
 * "Download status" / "Downloading" clipped in fa and en, worse
 * at large font sizes; round 128 answered with a six-chip row.
 * Round 129 reverts that to ONE row at Jason's request: the
 * status-filter button (showing the selected option's full
 * label, e.g. «همه» / «در حال بارگیری») beside «مکث همه» and
 * «ادامهٔ همه». Tapping it opens the «وضعیت بارگیری» sheet
 * with all six options in full, the selected one marked.
 * Every button is intrinsic-width (single line, never
 * ellipsised, height grows with the font) and the row scrolls
 * horizontally when fa/en labels at large fonts do not fit —
 * nothing truncates. Filtering itself is unchanged: picking
 * an option applies that [DownloadStatusFilter] at once.
 */
@Composable
private fun DownloadsBulkControls(
    canPauseAll: Boolean,
    canResumeAll: Boolean,
    statusFilter: DownloadStatusFilter,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onStatusFilterChange: (DownloadStatusFilter) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    val statusFilterTitle = stringResource(
        R.string.downloads_status_filter
    )
    val selectedFilterLabel = stringResource(
        downloadsStatusFilterLabel(statusFilter)
    )
    // Round 129: ONE row — status filter, pause all, resume
    // all. Intrinsic-width buttons in a horizontally scrolling
    // row, so the full selected label («در حال بارگیری» /
    // "Downloading") and «مکث همه» / «ادامهٔ همه» always show
    // in fa/en at any font size; the row scrolls instead of
    // ellipsising. Bottom 10dp (+ the list's 4dp top padding
    // = DownloadsFilterStorageGapDp) keeps the round-128 gap
    // above the storage card.
    Row(
        modifier = Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DownloadsBulkButton(
            icon = Icons.Default.Sort,
            label = selectedFilterLabel,
            enabled = true,
            selected = statusFilter != DownloadStatusFilter.ALL,
            onClick = { showFilterSheet = true },
            trailingIcon = Icons.Default.ExpandMore,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription =
                    "$statusFilterTitle: $selectedFilterLabel"
            }
        )
        DownloadsBulkButton(
            icon = Icons.Default.Pause,
            label = stringResource(R.string.downloads_pause_all),
            enabled = canPauseAll,
            selected = false,
            onClick = onPauseAll
        )
        DownloadsBulkButton(
            icon = Icons.Default.PlayArrow,
            label = stringResource(R.string.downloads_resume_all),
            enabled = canResumeAll,
            selected = false,
            onClick = onResumeAll
        )
    }
    if (showFilterSheet) {
        DownloadsStatusFilterSheet(
            statusFilter = statusFilter,
            onDismiss = { showFilterSheet = false },
            onStatusFilterChange = { option ->
                onStatusFilterChange(option)
                showFilterSheet = false
            }
        )
    }
}

/**
 * The «وضعیت بارگیری» / "Download status" sheet (round 129):
 * all six options in full — «همه» / «در حال بارگیری» /
 * «متوقف‌شده» / «در صف» / «تکمیل‌شده» / «شکست‌خورده» (All /
 * Downloading / Paused / Queued / Completed / Failed) — never
 * truncated: a label wraps rather than ellipsising at large
 * fonts, and each row's height grows with it. The selected
 * option is marked three ways (primary fill + stronger
 * border, semibold primary label, filled check-circle) on
 * the glass
 * fill in light and dark alike, and announced as a selected
 * radio option. Tapping an option applies it and closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsStatusFilterSheet(
    statusFilter: DownloadStatusFilter,
    onDismiss: () -> Unit,
    onStatusFilterChange: (DownloadStatusFilter) -> Unit
) {
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        ),
        containerColor = glassDialogColor()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.downloads_status_filter
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            DownloadStatusFilter.entries.forEach { option ->
                val selected = option == statusFilter
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                                    .copy(alpha = 0.18f)
                            } else {
                                glassFill(
                                    MaterialTheme.colorScheme
                                        .surfaceVariant
                                )
                            }
                        )
                        .border(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                                    .copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                                    .copy(alpha = 0.15f)
                            },
                            RoundedCornerShape(16.dp)
                        )
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                onStatusFilterChange(option)
                            }
                        )
                        .tvFocusBorder(RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        if (selected) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(
                            downloadsStatusFilterLabel(option)
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        color = contentColor,
                        // Full label, never truncated: wrap
                        // instead of ellipsising at large fonts.
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.weight(1f)
                    )
                    // Slice A: no second check at the row's
                    // end — the filled check-circle beside
                    // the label is the one selected mark.
                }
            }
        }
    }
}

@Composable
private fun DownloadsBulkButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface
            .copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier.heightIn(min = 40.dp)
            .clip(PillShape)
            .background(
                glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
            .border(
                1.dp,
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                        .copy(alpha = 0.15f)
                },
                PillShape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .tvFocusBorder(PillShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        // Round 128/129: never ellipsise — the button is
        // intrinsic width inside a scrolling row, so the full
        // label fits in fa/en at any font size.
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) {
                FontWeight.SemiBold
            } else {
                FontWeight.Normal
            },
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                trailingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun downloadsStatusFilterLabel(
    filter: DownloadStatusFilter
): Int = when (filter) {
    DownloadStatusFilter.ALL -> R.string.downloads_filter_all
    DownloadStatusFilter.DOWNLOADING ->
        R.string.downloads_filter_downloading
    DownloadStatusFilter.PAUSED -> R.string.downloads_filter_paused
    DownloadStatusFilter.QUEUED -> R.string.downloads_filter_queued
    DownloadStatusFilter.COMPLETED ->
        R.string.downloads_filter_completed
    DownloadStatusFilter.FAILED -> R.string.downloads_filter_failed
}

/** Sort disc + menu; filled while a non-default sort is active. */
@Composable
private fun DownloadsSortDisc(
    sort: DownloadsSort,
    onSortChange: (DownloadsSort) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        DownloadsIconAction(
            icon = Icons.Default.Sort,
            contentDescription = if (sort != DownloadsSort.DATE_NEWEST) {
                downloadsSortLabel(sort)
            } else {
                stringResource(R.string.downloads_sort)
            },
            selected = sort != DownloadsSort.DATE_NEWEST,
            onClick = { showMenu = true }
        )
        GlassDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DownloadsSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(downloadsSortLabel(option)) },
                    leadingIcon = {
                        MenuActionIcon(
                            downloadsSortIcon(option),
                            selected = sort == option
                        )
                    },
                    trailingIcon = if (sort == option) {
                        {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.tvFocusBorder(),
                    onClick = {
                        onSortChange(option)
                        showMenu = false
                    }
                )
            }
        }
    }
}

@Composable
private fun downloadsSortLabel(sort: DownloadsSort): String =
    stringResource(
        when (sort) {
            DownloadsSort.DATE_NEWEST -> R.string.downloads_sort_date_newest
            DownloadsSort.DATE_OLDEST -> R.string.downloads_sort_date_oldest
            DownloadsSort.SIZE_LARGEST -> R.string.downloads_sort_size_largest
            DownloadsSort.SIZE_SMALLEST ->
                R.string.downloads_sort_size_smallest
            DownloadsSort.NAME_AZ -> R.string.downloads_sort_name_az
            DownloadsSort.NAME_ZA -> R.string.downloads_sort_name_za
            DownloadsSort.STATUS -> R.string.downloads_sort_status
        }
    )

private fun downloadsSortIcon(sort: DownloadsSort): ImageVector =
    when (sort) {
        DownloadsSort.DATE_NEWEST -> Icons.Default.FiberNew
        DownloadsSort.DATE_OLDEST -> Icons.Default.History
        DownloadsSort.SIZE_LARGEST -> Icons.Default.ArrowDownward
        DownloadsSort.SIZE_SMALLEST -> Icons.Default.ArrowUpward
        DownloadsSort.NAME_AZ, DownloadsSort.NAME_ZA ->
            Icons.Default.SortByAlpha
        DownloadsSort.STATUS -> Icons.Default.CheckCircle
    }

/**
 * One toolbar disc (the Favourites icon-action language):
 * matte fill, filled while [selected], gold ring on TV focus.
 * Round 106: in glass / neon-glass the sort and multi-select
 * discs are smaller (32dp, 16dp icon) with no transparent ring
 * — neither the faint glass border nor the selected alpha
 * border; selection reads from the control fill + primary icon
 * alone. DEFAULT keeps its 36dp disc and selected ring exactly.
 * See downloadsToolbarDiscSizeDp / downloadsToolbarDiscHasRing.
 */
@Composable
private fun DownloadsIconAction(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isGlassStyle =
        LocalVisualStyle.current != VisualStyle.DEFAULT
    // Round 102: selected disc = shared glass control surface
    // + primary icon, in every style (its matte border is the
    // ring round 106 removes in the glass styles).
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(downloadsToolbarDiscSizeDp(isGlassStyle).dp)
            .then(
                if (downloadsToolbarDiscHasRing(
                        isGlassStyle, selected
                    )
                ) {
                    Modifier.border(
                        BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary
                                .copy(alpha = 0.65f)
                        ),
                        CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .tvFocusBorder(CircleShape),
        shape = CircleShape,
        color = if (selected) glassControlColor()
        else glassFill(MaterialTheme.colorScheme.surfaceVariant),
        contentColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(
                    downloadsToolbarDiscIconDp(isGlassStyle).dp
                )
            )
        }
    }
}

/**
 * Empty / tab-empty / search-empty / filter-empty state,
 * centred like Favourites. Round 128: the kind comes from
 * [downloadsEmptyKind] — a status filter with an empty
 * query names the status («بارگیری‌ای با وضعیت «تکمیل‌شده»
 * نیست.») instead of quoting an empty search, and
 * «پاک کردن جستجو» shows only for a real search.
 */
@Composable
private fun DownloadsEmptyState(
    downloadsEmpty: Boolean,
    query: String,
    statusFilter: DownloadStatusFilter,
    onClearSearch: () -> Unit
) {
    val kind = downloadsEmptyKind(
        downloadsEmpty = downloadsEmpty,
        query = query,
        statusFilter = statusFilter
    )
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(top = 48.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SettingsIconDisc(
            if (kind == DownloadsEmptyKind.SEARCH_EMPTY) {
                Icons.Default.Search
            } else {
                Icons.Default.Download
            },
            discSize = 56.dp, iconSize = 28.dp
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(
                when (kind) {
                    DownloadsEmptyKind.SEARCH_EMPTY,
                    DownloadsEmptyKind.FILTER_EMPTY ->
                        R.string.downloads_search_empty_title
                    DownloadsEmptyKind.NO_DOWNLOADS ->
                        R.string.downloads_empty_title
                    DownloadsEmptyKind.TAB_EMPTY ->
                        R.string.downloads_tab_empty_title
                }
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when (kind) {
                // Only a non-blank query is ever quoted.
                DownloadsEmptyKind.SEARCH_EMPTY -> stringResource(
                    R.string.downloads_search_empty_hint,
                    bidiIsolate(query)
                )
                DownloadsEmptyKind.FILTER_EMPTY -> stringResource(
                    R.string.downloads_filter_empty_hint,
                    stringResource(
                        downloadsStatusFilterLabel(statusFilter)
                    )
                )
                DownloadsEmptyKind.NO_DOWNLOADS ->
                    stringResource(R.string.downloads_empty_hint)
                DownloadsEmptyKind.TAB_EMPTY ->
                    stringResource(R.string.downloads_tab_empty_hint)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (downloadsEmptyShowsClearSearch(kind)) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onClearSearch,
                modifier = Modifier.tvFocusBorder(PillShape)
            ) {
                Text(stringResource(R.string.search_clear))
            }
        }
    }
}

/**
 * Storage summary, round 113 item 3 redesign (reference concept in
 * NamaPlay's own design): the free space is the headline — large,
 * green — with a used/total progress bar under it and used + total
 * labels beneath the bar. Downloaded size + count stay as a small
 * line, and clear-completed / open-folder keep their exact actions
 * and weights (round 102). Free/total come from the volume the
 * public Downloads folder lives on, falling back to the app's own
 * storage when that folder does not exist yet; when the volume
 * cannot be read the card shows the downloaded line and actions
 * only, never invented numbers. Layout is start/end based, so fa
 * (RTL) mirrors en (LTR); size tokens stay LTR-isolated (round 103)
 * and the bar fills from the start edge in both directions.
 */
@Composable
private fun StorageSummaryCard(
    downloads: List<DownloadItem>,
    onClearCompleted: () -> Unit,
    onOpenFolder: () -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val downloadedBytes = downloads.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
    val hasCompleted = downloads.any { it.status == DownloadStatus.COMPLETED }
    // (free, total) of the downloads volume; null when unreadable.
    val volume = remember(downloads.size) {
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS
            )
            val path = when {
                downloadsDir != null && downloadsDir.exists() -> downloadsDir.path
                else -> (context.getExternalFilesDir(null)
                    ?: context.filesDir).path
            }
            val stat = StatFs(path)
            val total = stat.totalBytes
            if (total > 0L) stat.availableBytes to total else null
        } catch (_: Exception) {
            null
        }
    }
    // The reference green, readable on light and dark glass alike:
    // a deep green on light surfaces, a brighter one on dark.
    val freeGreen = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFF1B7A43)
    } else {
        Color(0xFF4ADE80)
    }

    Card(
        shape = LargeCardShape,
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surface)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            // Round 114: compact — the round-113 card was too tall.
            // Round 134, item 9: shorter still (8dp vertical,
            // tighter spacers below, compact buttons).
            modifier = Modifier.padding(
                horizontal = 14.dp, vertical = 8.dp
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsIconDisc(
                    Icons.Default.Storage,
                    discSize = 32.dp, iconSize = 18.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.downloads_storage_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                // Downloaded size + count, small at the end edge
                // (separate texts, round 102 bidi rule).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            R.string.downloads_storage_downloaded,
                            isolatedDownloadSizeText(
                                CacheUtils.formatSize(downloadedBytes, language),
                                language
                            )
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(
                            R.string.downloads_count, downloads.size
                        ).localizeDigits(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (volume != null) {
                val (freeBytes, totalBytes) = volume
                val usedBytes = storageUsedBytes(freeBytes, totalBytes)
                Spacer(modifier = Modifier.height(4.dp))
                // Free space headline: label small, value large green.
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = isolatedDownloadSizeText(
                            CacheUtils.formatSize(freeBytes, language),
                            language
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = freeGreen,
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(
                            R.string.downloads_storage_free_label
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = freeGreen,
                        modifier = Modifier.padding(bottom = 4.dp),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                // Used/total bar: green fill on a muted track,
                // rounded caps, fills from the start edge (right
                // in fa, left in en) like every other progress
                // surface in the app.
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            MaterialTheme.colorScheme.onSurface
                                .copy(alpha = 0.14f)
                        )
                ) {
                    Box(
                        modifier = Modifier.fillMaxHeight()
                            .fillMaxWidth(
                                storageUsedFraction(freeBytes, totalBytes)
                            )
                            .clip(RoundedCornerShape(50))
                            .background(freeGreen)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(
                            R.string.downloads_storage_used,
                            isolatedDownloadSizeText(
                                CacheUtils.formatSize(usedBytes, language),
                                language
                            )
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(
                            R.string.downloads_storage_total,
                            isolatedDownloadSizeText(
                                CacheUtils.formatSize(totalBytes, language),
                                language
                            )
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            // Round 102: «پاک کردن تکمیل‌شده‌ها» truncated as
            // «پاک کردن تکمیل...» at equal weight, so the long
            // label keeps the wider share (1.4 : 1).
            // Round 134, item 9: both buttons are now the
            // compact card-row button — one exact shorter
            // height (DownloadsStorageButtonHeightDp) and a
            // single-line auto-fit label that shrinks to fit
            // its share in fa and en instead of wrapping to
            // a second line and stretching the card.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadActionButton(
                    label = stringResource(R.string.downloads_clear_completed),
                    icon = Icons.Default.Delete,
                    enabled = hasCompleted,
                    compact = true,
                    onClick = onClearCompleted,
                    modifier = Modifier.weight(1.4f)
                )
                DownloadActionButton(
                    label = stringResource(R.string.downloads_open_folder),
                    icon = Icons.Default.FolderOpen,
                    compact = true,
                    onClick = onOpenFolder,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Localised status label for one download. */
@Composable
private fun downloadStatusText(item: DownloadItem): String =
    stringResource(
        when {
            // Round 101: held by the Wi-Fi-only gate — label it
            // honestly instead of a bare queued/0%.
            item.status == DownloadStatus.QUEUED &&
                item.waitingForWifi ->
                R.string.downloads_status_waiting_wifi
            // Round 110: a queued download in retry backoff
            // says so (it also carries waitingForNetwork, so
            // this must come first); the manual-resume override
            // off Wi-Fi is labelled mobile-data use, never
            // silent.
            item.status == DownloadStatus.QUEUED &&
                item.retryAtMs > System.currentTimeMillis() ->
                R.string.downloads_status_waiting_retry
            item.status == DownloadStatus.QUEUED &&
                item.waitingForNetwork ->
                R.string.downloads_status_waiting_network
            item.status == DownloadStatus.DOWNLOADING &&
                item.wifiOverrideActive ->
                R.string.downloads_status_downloading_mobile
            item.status == DownloadStatus.QUEUED &&
                item.wifiOverrideActive ->
                R.string.downloads_status_queued_mobile
            else -> when (item.status) {
            DownloadStatus.QUEUED -> R.string.downloads_status_queued
            DownloadStatus.DOWNLOADING -> R.string.downloads_status_downloading
            DownloadStatus.PAUSED -> R.string.downloads_status_paused
            DownloadStatus.COMPLETED -> R.string.downloads_status_completed
            DownloadStatus.FAILED -> R.string.downloads_status_failed
            DownloadStatus.CANCELLED -> R.string.downloads_status_cancelled
            }
        }
    )

/** Percent text in the app language's digits ("۴۵٪" / "45%"). */
private fun downloadPercentText(item: DownloadItem, language: String): String =
    formatDownloadPercent(
        (item.progress.coerceIn(0f, 1f) * 100).roundToInt(),
        farsi = language == LanguageUtils.LANGUAGE_FARSI
    )

private fun downloadShowsProgress(item: DownloadItem): Boolean =
    item.status == DownloadStatus.QUEUED ||
        item.status == DownloadStatus.DOWNLOADING ||
        item.status == DownloadStatus.PAUSED ||
        item.status == DownloadStatus.COMPLETED

/**
 * Bytes / speed / ETA meta parts, each only when the engine
 * knows it. Every size/speed/clock token is isolated (RTL
 * base for the Persian unit words, LTR for English — bare in
 * an RTL line they reversed), and the parts stay separate so the
 * card row can put speed · ETA on its own line instead of
 * ellipsising the ETA («زمان…») off a single line, and the
 * details sheet can show the live parts on their own.
 */
@Composable
private fun downloadMetaParts(
    item: DownloadItem,
    language: String
): List<String> {
    val metaParts = mutableListOf<String>()
    metaParts += downloadSizePairText(
        CacheUtils.formatSize(item.downloadedBytes, language),
        item.totalBytes?.let { CacheUtils.formatSize(it, language) },
        language
    )
    if (item.status == DownloadStatus.DOWNLOADING) {
        item.speedBytesPerSecond?.takeIf { it > 0 }?.let { speed ->
            metaParts += downloadSpeedText(
                CacheUtils.formatSize(speed, language), language
            )
        }
        item.etaSeconds?.takeIf { it > 0 }?.let { eta ->
            metaParts += stringResource(
                R.string.downloads_eta,
                ltrIsolate(
                    formatDownloadEtaClock(eta)
                        .localizeDigits(language)
                )
            ).localizeDigits(language)
        }
    }
    return metaParts
}

/**
 * The ⋮ overflow for one download: details, the actions its status
 * allows, select (selection entry — tap is the info sheet,
 * long-press the title details page) and
 * delete where the row buttons offer it. This is also the TV path
 * to every action, since a remote long-press is not guaranteed.
 */
@Composable
private fun DownloadItemMenu(
    item: DownloadItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onAction: (DownloadUiAction) -> Unit
) {
    @Composable
    fun menuItem(
        labelRes: Int,
        icon: ImageVector,
        action: DownloadUiAction,
        destructive: Boolean = false
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(labelRes)) },
            leadingIcon = { MenuActionIcon(icon, destructive = destructive) },
            modifier = Modifier.tvFocusBorder(),
            onClick = {
                onDismiss()
                onAction(action)
            }
        )
    }

    GlassDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        // «اطلاعات بارگیری» — the download's own facts sheet.
        menuItem(
            R.string.downloads_details, Icons.Default.Info,
            DownloadUiAction.DETAILS
        )
        // «نمایش جزئیات» — the title's details page, only when
        // the catalogue identity to open it is known.
        val detailsRoute = downloadDetailsRoute(item)
        if (detailsRoute != null) {
            menuItem(
                R.string.downloads_view_details,
                if (detailsRoute.startsWith("single_series/")) {
                    Icons.Default.Tv
                } else {
                    Icons.Default.Movie
                },
                DownloadUiAction.VIEW_DETAILS
            )
        }
        when (item.status) {
            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                menuItem(
                    R.string.downloads_pause, Icons.Default.Pause,
                    DownloadUiAction.PAUSE
                )
                menuItem(
                    R.string.downloads_cancel, Icons.Default.Cancel,
                    DownloadUiAction.CANCEL
                )
            }
            DownloadStatus.PAUSED -> {
                menuItem(
                    R.string.downloads_resume, Icons.Default.PlayArrow,
                    DownloadUiAction.RESUME
                )
                menuItem(
                    R.string.downloads_cancel, Icons.Default.Cancel,
                    DownloadUiAction.CANCEL
                )
            }
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                menuItem(
                    R.string.retry, Icons.Default.Refresh,
                    DownloadUiAction.RETRY
                )
            }
            DownloadStatus.COMPLETED -> {
                menuItem(
                    R.string.downloads_play, Icons.Default.PlayArrow,
                    DownloadUiAction.PLAY
                )
                menuItem(
                    R.string.downloads_share, Icons.Default.Share,
                    DownloadUiAction.SHARE
                )
                menuItem(
                    R.string.downloads_open_folder,
                    Icons.Default.FolderOpen,
                    DownloadUiAction.OPEN_FOLDER
                )
            }
        }
        menuItem(
            R.string.downloads_select, Icons.Default.CheckCircle,
            DownloadUiAction.SELECT
        )
        if (item.status != DownloadStatus.QUEUED &&
            item.status != DownloadStatus.DOWNLOADING
        ) {
            menuItem(
                R.string.delete, Icons.Default.Delete,
                DownloadUiAction.DELETE, destructive = true
            )
        }
    }
}

/**
 * ⋮ button + menu for a row/card; in selection mode the slot shows
 * the pick state instead (filled check / empty circle).
 */
@Composable
private fun DownloadItemOverflow(
    item: DownloadItem,
    selectionMode: Boolean,
    selected: Boolean,
    onAction: (DownloadUiAction) -> Unit,
    modifier: Modifier = Modifier,
    onPoster: Boolean = false
) {
    if (selectionMode) {
        Box(
            modifier = modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (selected) Icons.Default.CheckCircle
                else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = when {
                    selected -> MaterialTheme.colorScheme.primary
                    onPoster -> Color.White
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(24.dp)
            )
        }
        return
    }
    var menuOpen by remember(item.id) { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.size(36.dp).tvFocusBorder(CircleShape)
                .then(
                    if (onPoster) {
                        Modifier.background(
                            Color.Black.copy(alpha = 0.72f), CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(
                    R.string.favorite_more_options
                ),
                tint = if (onPoster) Color.White
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        DownloadItemMenu(
            item = item,
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            onAction = onAction
        )
    }
}

/**
 * Poster thumb with the download-icon placeholder behind it, the
 * Continue-Watching watched bar inset at its bottom and a finished
 * badge when the download was watched to the end. Round 103:
 * when [onClick] is given (a remote poster exists and selection
 * mode is off — see downloadPosterPreviewUrl) tapping the
 * poster opens it fullscreen instead of falling through to the
 * card's tap («اطلاعات بارگیری», round 107); [onLongClick] keeps
 * the card's long-press («نمایش جزئیات», or its fallback)
 * reachable on the poster.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadPoster(
    posterUrl: String?,
    watched: DownloadWatchedState? = null,
    modifier: Modifier = Modifier,
    posterLocalPath: String? = null,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val posterInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.tvFocusBorder(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            interactionSource = posterInteraction,
                            indication = LocalIndication.current,
                            onClick = onClick,
                            onLongClick = onLongClick
                        )
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(10.dp))
            .background(
                glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
            .glassBorder(RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Download,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        // Locally cached poster first: list/details fully offline.
        val posterModel: Any? = posterLocalPath
            ?.takeIf { it.isNotBlank() }
            ?.let { java.io.File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
            ?: posterUrl?.takeIf { it.isNotBlank() }
        if (posterModel != null) {
            AsyncImage(
                model = posterModel,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        watched?.progress?.let { progress ->
            ModernProgressBar(
                progress = progress.coerceIn(0f, 1f),
                onPoster = true,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
        if (watched?.finished == true) {
            Row(
                modifier = Modifier.align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(PillShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = stringResource(R.string.history_finished),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/** One status action button's content. */
private data class DownloadActionSpec(
    val label: String,
    val icon: ImageVector,
    val action: DownloadUiAction,
    val destructive: Boolean = false
)

/**
 * Status action buttons for a row/sheet (hidden while
 * selecting). Round 105: a card row is ONE compact row of
 * equal-width buttons in fa and en alike — Resume / Cancel
 * / Delete used to wrap to a second row in English
 * ("Cancel download" was the long label; the card/sheet
 * button now reads the short «لغو» / "Cancel", the ⋮ menu
 * keeps the full «لغو بارگیری» / "Cancel download") — with
 * auto-fit labels so a long fa label («اشتراک‌گذاری»,
 * «ادامهٔ پخش») shrinks a touch instead of truncating.
 * The details sheet passes [grid] for a tidy two-column
 * grid of
 * equal-width buttons pinned under the facts (round 102 —
 * the sheet's buttons used to wrap unevenly at the start
 * edge, leaving a ragged last row).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadStatusActions(
    item: DownloadItem,
    watched: DownloadWatchedState? = null,
    showSelect: Boolean = false,
    grid: Boolean = false,
    // Round 103: no open-folder button on download cards —
    // it stays in the card's ⋮ overflow (and in the details
    // sheet's grid, which is not a card).
    showOpenFolder: Boolean = true,
    onAction: (DownloadUiAction) -> Unit
) {
    val specs = mutableListOf<DownloadActionSpec>()
    when (item.status) {
        DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
            specs += DownloadActionSpec(
                stringResource(R.string.downloads_pause),
                Icons.Default.Pause, DownloadUiAction.PAUSE
            )
            specs += DownloadActionSpec(
                stringResource(R.string.downloads_cancel_short),
                Icons.Default.Cancel, DownloadUiAction.CANCEL
            )
        }
        DownloadStatus.PAUSED -> {
            specs += DownloadActionSpec(
                stringResource(R.string.downloads_resume),
                Icons.Default.PlayArrow, DownloadUiAction.RESUME
            )
            specs += DownloadActionSpec(
                stringResource(R.string.downloads_cancel_short),
                Icons.Default.Cancel, DownloadUiAction.CANCEL
            )
            specs += DownloadActionSpec(
                stringResource(R.string.delete),
                Icons.Default.Delete, DownloadUiAction.DELETE,
                destructive = true
            )
        }
        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
            specs += DownloadActionSpec(
                stringResource(R.string.retry),
                Icons.Default.Refresh, DownloadUiAction.RETRY
            )
            specs += DownloadActionSpec(
                stringResource(R.string.delete),
                Icons.Default.Delete, DownloadUiAction.DELETE,
                destructive = true
            )
        }
        DownloadStatus.COMPLETED -> {
            specs += DownloadActionSpec(
                stringResource(
                    when {
                        watched?.finished == true ->
                            R.string.history_replay
                        (watched?.positionMs ?: 0L) > 0L ->
                            R.string.history_resume
                        else -> R.string.downloads_play
                    }
                ),
                Icons.Default.PlayArrow, DownloadUiAction.PLAY
            )
            specs += DownloadActionSpec(
                stringResource(R.string.downloads_share),
                Icons.Default.Share, DownloadUiAction.SHARE
            )
            if (showOpenFolder) {
                specs += DownloadActionSpec(
                    stringResource(R.string.downloads_open_folder),
                    Icons.Default.FolderOpen, DownloadUiAction.OPEN_FOLDER
                )
            }
            specs += DownloadActionSpec(
                stringResource(R.string.delete),
                Icons.Default.Delete, DownloadUiAction.DELETE,
                destructive = true
            )
        }
    }
    if (showSelect) {
        specs += DownloadActionSpec(
            stringResource(R.string.downloads_select),
            Icons.Default.CheckCircle, DownloadUiAction.SELECT
        )
    }
    if (grid) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            specs.chunked(2).forEach { rowSpecs ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSpecs.forEach { spec ->
                        DownloadActionButton(
                            label = spec.label,
                            icon = spec.icon,
                            destructive = spec.destructive,
                            maxLines = 2,
                            onClick = { onAction(spec.action) },
                            modifier = Modifier.weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (rowSpecs.size == 1) {
                        // Odd last button keeps the column width
                        // instead of stretching full-width.
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        // Round 105: one row, equal shares — never wraps,
        // whatever the language (see the doc above).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            specs.forEach { spec ->
                DownloadActionButton(
                    label = spec.label,
                    icon = spec.icon,
                    destructive = spec.destructive,
                    compact = true,
                    onClick = { onAction(spec.action) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Favourites-style selection bottom bar: count, select-all (within
 * the displayed tab/search subset), delete, Done. Extracted as its
 * own composable so AnimatedVisibility resolves outside the outer
 * ColumnScope.
 */
@Composable
private fun DownloadsSelectionBar(
    selectionMode: Boolean,
    selectedCount: Int,
    displayedCount: Int,
    language: String,
    modifier: Modifier = Modifier,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDone: () -> Unit
) {
    val bar = downloadsSelectionBar(selectionMode, selectedCount, displayedCount)
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = bar.visible,
        enter = if (reducedMotion) EnterTransitionNone
        else slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(220)),
        exit = if (reducedMotion) ExitTransitionNone
        else slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(180)),
        modifier = modifier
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
                    R.string.downloads_selected_count, bar.selectedCount
                ).localizeDigits(language),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onSelectAll,
                enabled = bar.selectAllEnabled,
                modifier = Modifier.size(40.dp).tvFocusBorder(CircleShape)
            ) {
                Icon(
                    Icons.Default.DoneAll,
                    contentDescription = stringResource(
                        R.string.downloads_select_all
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onDeleteSelected,
                enabled = bar.deleteEnabled,
                modifier = Modifier.size(40.dp).tvFocusBorder(CircleShape)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
            TextButton(
                onClick = onDone,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.height(40.dp).tvFocusBorder(PillShape)
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.downloads_done))
            }
        }
    }
}

/**
 * One card per title (list only): a series card expands to its
 * episode downloads, a movie card lists its quality downloads;
 * every download row plays / pauses / deletes separately, carries
 * its own watched progress + finished badge, and selects
 * individually. Round 107: tapping the card header opens
 * «اطلاعات بارگیری» (single; a multi header expands/collapses
 * to its rows, like its chevron — see [downloadCardTapAction])
 * and long-pressing it opens the title details page
 * («نمایش جزئیات»; no-identity fallbacks in
 * [downloadCardLongPressAction]: info sheet for single,
 * select-group for multi), the poster still opens fullscreen
 * on tap (its long-press mirrors the header's), and an
 * episode/file row tap opens its «اطلاعات بارگیری» while its
 * long-press opens «نمایش جزئیات». Selection mode is
 * unchanged throughout.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadGroupCard(
    group: DownloadGroup,
    highlighted: Boolean = false,
    expanded: Boolean,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    watchedFor: (DownloadItem) -> DownloadWatchedState?,
    onToggleExpanded: () -> Unit,
    onCardTap: () -> Unit,
    onCardLongPress: () -> Unit,
    onItemTap: (DownloadItem) -> Unit,
    onItemLongPress: (DownloadItem) -> Unit,
    onAction: (DownloadItem, DownloadUiAction) -> Unit,
    onPosterTap: (String, String) -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val single = group.items.singleOrNull()
    val allSelected = selectionMode &&
        group.items.all { it.id in selectedIds }
    // Display form only: a Persian title's digits render Persian
    // («شکار ۲۰۱۲»), a Latin original stays untouched; the stored
    // group/item titles (search, filenames) keep the raw text.
    val displayTitle = (if (
        language == LanguageUtils.LANGUAGE_FARSI &&
        !group.faTitle.isNullOrBlank()
    ) {
        group.faTitle
    } else {
        group.title
    }).localizeTitleDigits(language)
    val finishedWatched = group.items.count { watchedFor(it)?.finished == true }
    val subtitleParts = mutableListOf<String>()
    if (group.items.size > 1) {
        if (group.isSeries && group.episodeCount > 0) {
            subtitleParts += stringResource(
                R.string.downloads_group_episodes, group.episodeCount
            ).localizeDigits(language)
        } else if (group.qualityCount > 0) {
            // Round 102: a teaser/trailer is not a quality —
            // counted separately below, never in this number.
            subtitleParts += stringResource(
                if (group.qualityCount == 1) {
                    R.string.downloads_group_quality
                } else {
                    R.string.downloads_group_qualities
                },
                group.qualityCount
            ).localizeDigits(language)
        }
        if (group.teaserCount > 0) {
            subtitleParts += stringResource(
                if (group.teaserCount == 1) {
                    R.string.downloads_group_teaser
                } else {
                    R.string.downloads_group_teasers
                },
                group.teaserCount
            ).localizeDigits(language)
        }
        if (group.trailerCount > 0) {
            subtitleParts += stringResource(
                if (group.trailerCount == 1) {
                    R.string.downloads_group_trailer
                } else {
                    R.string.downloads_group_trailers
                },
                group.trailerCount
            ).localizeDigits(language)
        }
    }
    if (group.activeCount > 0) {
        subtitleParts += stringResource(
            R.string.downloads_status_downloading
        )
    } else if (group.completedCount == group.items.size) {
        subtitleParts += stringResource(R.string.downloads_status_completed)
    }
    if (finishedWatched > 0) {
        subtitleParts += stringResource(
            R.string.downloads_group_finished,
            finishedWatched, group.items.size
        ).localizeDigits(language)
    }
    subtitleParts += isolatedDownloadSizeText(
        CacheUtils.formatSize(group.totalSizeBytes, language),
        language
    )

    Card(
        shape = LargeCardShape,
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surface)
        ),
        modifier = Modifier.fillMaxWidth()
            .then(
                // Round 101: transient ring on the group the
                // pending-focus request scrolled to.
                if (allSelected || highlighted) {
                    Modifier.border(
                        2.dp, MaterialTheme.colorScheme.primary,
                        LargeCardShape
                    )
                } else {
                    Modifier
                }
            )
            .clip(LargeCardShape)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            val headerInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .tvFocusBorder(LargeCardShape)
                    .combinedClickable(
                        interactionSource = headerInteraction,
                        indication = LocalIndication.current,
                        // Round 107: header tap =
                        // «اطلاعات بارگیری» (single) /
                        // expand-collapse (multi, like the
                        // chevron below); long-press =
                        // «نمایش جزئیات» (or its fallback).
                        onClick = onCardTap,
                        onLongClick = onCardLongPress
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DownloadPoster(
                    posterUrl = group.posterUrl,
                    posterLocalPath = group.posterLocalPath,
                    watched = single?.let { watchedFor(it) },
                    modifier = Modifier.size(width = 44.dp, height = 66.dp),
                    contentDescription = displayTitle,
                    // Round 103/107: poster tap =
                    // fullscreen, never the card tap
                    // («اطلاعات بارگیری») or expand; in
                    // selection mode (or with no remote
                    // poster) it falls through to the
                    // header tap instead. Poster
                    // long-press mirrors the header's.
                    onClick = downloadPosterPreviewUrl(
                        group.posterUrl, selectionMode
                    )?.let { url ->
                        { onPosterTap(url, displayTitle) }
                    },
                    onLongClick = onCardLongPress
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    CardTitleText(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                    Text(
                        text = joinDownloadMetaParts(subtitleParts),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    single?.let { item ->
                        watchedFor(item)?.percent?.let { percent ->
                            Text(
                                text = stringResource(
                                    R.string.history_progress, percent
                                ).localizeDigits(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (single != null) {
                    DownloadItemOverflow(
                        item = single,
                        selectionMode = selectionMode,
                        selected = single.id in selectedIds,
                        onAction = { onAction(single, it) }
                    )
                } else {
                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier.size(40.dp)
                            .tvFocusBorder(CircleShape)
                    ) {
                        Icon(
                            if (expanded) Icons.Default.ExpandLess
                            else Icons.Default.ExpandMore,
                            contentDescription = stringResource(
                                if (expanded) {
                                    R.string.downloads_group_collapse
                                } else {
                                    R.string.downloads_group_expand
                                }
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            if (expanded) {
                group.items.forEach { item ->
                    Spacer(modifier = Modifier.height(8.dp))
                    DownloadItemRow(
                        item = item,
                        group = group,
                        selectionMode = selectionMode,
                        selected = item.id in selectedIds,
                        watched = watchedFor(item),
                        onTap = { onItemTap(item) },
                        onLongPress = { onItemLongPress(item) },
                        onAction = { onAction(item, it) },
                        onPosterTap = onPosterTap
                    )
                }
            }
        }
    }
}

/**
 * Round 102: the label for a teaser/trailer download — its own
 * word («تیزر» / «تریلر»), plus any resolution the source named
 * after it ("تیزر · ۷۲۰"), never presented as a quality. Null
 * for a real quality download.
 */
@Composable
private fun downloadTrailerLabel(item: DownloadItem): String? {
    val kind = downloadTrailerKind(item.quality) ?: return null
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val word = stringResource(
        when (kind) {
            DownloadTrailerKind.TEASER -> R.string.downloads_teaser
            DownloadTrailerKind.TRAILER -> R.string.downloads_trailer
        }
    )
    val rest = downloadQualityWithoutTrailerWord(item.quality)
    return if (rest.isNullOrBlank()) {
        word
    } else {
        word + " · " + rest.localizeDigits(language)
    }
}

/**
 * One download inside its title card: episode / quality label,
 * status, progress, watched bar + finished badge, and its own
 * actions (play/resume/replay, share, folder, delete, …).
 * Round 107: row tap = «اطلاعات بارگیری», row long-press =
 * «نمایش جزئیات» (info-sheet fallback with no identity);
 * poster tap stays fullscreen, its long-press mirrors the
 * row's, and the play button / ⋮ are unchanged.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadItemRow(
    item: DownloadItem,
    group: DownloadGroup,
    selectionMode: Boolean,
    selected: Boolean,
    watched: DownloadWatchedState?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onAction: (DownloadUiAction) -> Unit,
    onPosterTap: (String, String) -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val statusText = downloadStatusText(item)
    val showProgress = downloadShowsProgress(item)
    val indeterminate = item.status == DownloadStatus.DOWNLOADING &&
        item.totalBytes == null
    val ref = item.catalogueRef
    val trailerLabel = downloadTrailerLabel(item)
    // (label, labelIsTitle): a title fallback keeps a Latin
    // original's digits untouched, every other label (season/
    // episode, teaser/trailer, quality) localises fully in FA.
    val (label, labelIsTitle) = when {
        group.isSeries && ref != null -> listOfNotNull(
            ref.seasonTitle?.takeIf { it.isNotBlank() },
            ref.episodeTitle?.takeIf { it.isNotBlank() }
        ).joinToString(" · ").let { episodeLabel ->
            if (episodeLabel.isBlank()) item.title to true
            else episodeLabel to false
        }
        // Round 102: a preview row is labelled teaser/trailer,
        // not with its quality text.
        trailerLabel != null -> trailerLabel to false
        // Round 105: an unnamed quality («null» / "Unknown"
        // from the API) is no label at all, never the word.
        else -> downloadQualityDisplayLabel(
            item.quality, item.sourceUrl, language
        )?.let { it to false } ?: (item.title to true)
    }
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                // Inner row over the group card: the shared
                // glass fill in every style (round 102).
                glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
            .glassBorder(RoundedCornerShape(14.dp))
            .then(
                if (selected) {
                    Modifier.border(
                        2.dp, MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(14.dp)
                    )
                } else {
                    Modifier
                }
            )
            .tvFocusBorder(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DownloadPoster(
                posterUrl = item.posterUrl,
                posterLocalPath = item.posterLocalPath,
                watched = watched,
                modifier = Modifier.size(width = 36.dp, height = 54.dp),
                contentDescription = item.title.localizeTitleDigits(language),
                onClick = downloadPosterPreviewUrl(
                    item.posterUrl, selectionMode
                )?.let { url -> { onPosterTap(url, item.title.localizeTitleDigits(language)) } },
                onLongClick = onLongPress
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (labelIsTitle) {
                        label.localizeTitleDigits(language)
                    } else {
                        label.localizeDigits(language)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val lineParts = mutableListOf<String>()
                if (group.isSeries && trailerLabel != null) {
                    lineParts += trailerLabel
                } else if (group.isSeries) {
                    // Round 105: episode card quality — absent
                    // when unnamed, never the literal «null».
                    downloadQualityDisplayLabel(
                        item.quality, item.sourceUrl, language
                    )?.let { quality ->
                        lineParts += quality
                    }
                }
                lineParts += if (showProgress &&
                    item.status != DownloadStatus.COMPLETED
                ) {
                    "$statusText · " + downloadPercentText(item, language)
                } else {
                    statusText
                }
                watched?.percent?.let { percent ->
                    lineParts += stringResource(
                        R.string.history_progress, percent
                    ).localizeDigits(language)
                }
                Text(
                    text = joinDownloadMetaParts(lineParts),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DownloadStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                // Round 103: bytes on one line, speed · ETA
                // on their own line while downloading — on a
                // single line the long Persian ETA phrase
                // ellipsised to «زمان…». Neither line
                // truncates; with the Persian unit words
                // («۱٫۲ مگابایت بر ثانیه») each line auto-fits
                // (shrinks a touch) instead of wrapping the
                // card taller.
                val metaParts = downloadMetaParts(item, language)
                AutoFitSingleLineText(
                    text = joinDownloadMetaParts(metaParts.take(1)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (metaParts.size > 1) {
                    AutoFitSingleLineText(
                        text = joinDownloadMetaParts(
                            metaParts.drop(1)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
                if (item.status == DownloadStatus.FAILED &&
                    !item.errorMessage.isNullOrBlank()
                ) {
                    Text(
                        text = item.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            DownloadItemOverflow(
                item = item,
                selectionMode = selectionMode,
                selected = selected,
                onAction = onAction
            )
        }
        if (showProgress &&
            item.status != DownloadStatus.COMPLETED
        ) {
            Spacer(modifier = Modifier.height(5.dp))
            ModernProgressBar(
                progress = item.progress.coerceIn(0f, 1f),
                height = 6.dp,
                indeterminate = indeterminate,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (!selectionMode) {
            Spacer(modifier = Modifier.height(5.dp))
            DownloadStatusActions(
                item = item, watched = watched,
                showOpenFolder = false, onAction = onAction
            )
        }
    }
}

/**
 * «اطلاعات بارگیری» sheet (card/row tap, ⋮, or the
 * no-details long-press fallback): status, quality, size,
 * date added (and completed) — Jalali in fa, Gregorian
 * in en, through
 * [formatDisplayDateTime] — source, file name and path, with the
 * status actions and Select below. Rows whose value is unknown are
 * omitted rather than shown empty. The sheet re-renders from the
 * live engine item, so progress/status stay current while open.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DownloadDetailsSheet(
    item: DownloadItem,
    watched: DownloadWatchedState?,
    onDismiss: () -> Unit,
    onPosterTap: (String, String) -> Unit,
    onAction: (DownloadUiAction) -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    val statusText = downloadStatusText(item)
    // Isolated (RTL base in fa, LTR in en) — bare in the RTL
    // fact column the size pair rendered reversed (round 103).
    val sizeText = if (item.status == DownloadStatus.COMPLETED) {
        isolatedDownloadSizeText(
            CacheUtils.formatSize(
                downloadEffectiveSizeBytes(item), language
            ),
            language
        )
    } else {
        downloadSizePairText(
            CacheUtils.formatSize(item.downloadedBytes, language),
            item.totalBytes?.let {
                CacheUtils.formatSize(it, language)
            },
            language
        )
    }
    val trailerLabel = downloadTrailerLabel(item)

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Round 102: the shared glass sheet surface
        // (glassDialogColor, the 0.90-floor dialog fill every
        // other sheet uses) in every style — round 101's
        // alpha-1 opaque slab is gone, and at the 0.90 floor
        // the list behind still cannot compete with the rows.
        containerColor = glassDialogColor(),
        scrimColor = Color.Black.copy(alpha = 0.55f),
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DownloadPoster(
                    posterUrl = item.posterUrl,
                    posterLocalPath = item.posterLocalPath,
                    watched = watched,
                    modifier = Modifier.size(width = 48.dp, height = 72.dp),
                    contentDescription = item.title.localizeTitleDigits(language),
                    onClick = downloadPosterPreviewUrl(
                        item.posterUrl, selectionMode = false
                    )?.let { url ->
                        { onPosterTap(url, item.title.localizeTitleDigits(language)) }
                    }
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.downloads_details),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CardTitleText(
                        text = item.title.localizeTitleDigits(language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                        .tvDialogInitialFocus()
                        .tvFocusBorder(CircleShape)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            // Round 103: while downloading, the sheet shows
            // live progress with speed and ETA (it re-renders
            // from the engine item) — before, speed/ETA were
            // only on the card row and the sheet showed
            // neither. Speed/ETA each appear only when the
            // engine knows them; the line wraps, never
            // ellipsises the ETA.
            if (item.status == DownloadStatus.DOWNLOADING) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = downloadPercentText(item, language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (downloadShowsLiveSpeedEta(item)) {
                        Spacer(modifier = Modifier.width(10.dp))
                        AutoFitSingleLineText(
                            text = joinDownloadMetaParts(
                                downloadMetaParts(item, language)
                                    .drop(1)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                ModernProgressBar(
                    progress = item.progress.coerceIn(0f, 1f),
                    height = 6.dp,
                    indeterminate = item.totalBytes == null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            // Round 102: tidy facts — one shared-glass grouped
            // container, aligned label column, hairline
            // dividers BETWEEN rows only (no trailing divider
            // under the last fact), built as a list first so
            // the last row knows it is last.
            val facts = mutableListOf<DownloadDetailFact>()
            facts += DownloadDetailFact(
                label = stringResource(
                    R.string.downloads_detail_status
                ),
                value = if (downloadShowsProgress(item) &&
                    item.status != DownloadStatus.COMPLETED
                ) {
                    statusText + " · " +
                        downloadPercentText(item, language)
                } else {
                    statusText
                },
                valueColor = if (
                    item.status == DownloadStatus.FAILED
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            watched?.let { state ->
                facts += DownloadDetailFact(
                    label = stringResource(R.string.downloads_watched),
                    value = when {
                        state.finished ->
                            stringResource(R.string.history_finished)
                        state.percent != null -> stringResource(
                            R.string.history_progress,
                            state.percent ?: 0
                        ).localizeDigits(language)
                        else -> stringResource(
                            R.string.downloads_watched
                        )
                    }
                )
            }
            if (trailerLabel != null) {
                // A preview's kind, not a quality (round 102).
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_type
                    ),
                    value = trailerLabel
                )
            } else {
                // Round 105: no quality fact at all when the
                // quality is unnamed («null» / "Unknown").
                downloadQualityDisplayLabel(
                    item.quality, item.sourceUrl, language
                )?.let { quality ->
                    facts += DownloadDetailFact(
                        label = stringResource(
                            R.string.downloads_detail_quality
                        ),
                        value = bidiIsolate(
                            quality.localizeDigits(language)
                        )
                    )
                }
            }
            facts += DownloadDetailFact(
                label = stringResource(R.string.downloads_detail_size),
                value = sizeText
            )
            if (item.createdAt > 0L) {
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_date_added
                    ),
                    value = formatDisplayDateTime(
                        item.createdAt, language, is24Hour
                    )
                )
            }
            if (item.completedAt > 0L) {
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_date_completed
                    ),
                    value = formatDisplayDateTime(
                        item.completedAt, language, is24Hour
                    )
                )
            }
            downloadSourceLabel(item)?.let { source ->
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_source
                    ),
                    value = source,
                    ltrValue = true
                )
            }
            if (item.fileName.isNotBlank()) {
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_file_name
                    ),
                    value = item.fileName,
                    ltrValue = true
                )
            }
            downloadDisplayPath(item)?.let { path ->
                facts += DownloadDetailFact(
                    label = stringResource(
                        R.string.downloads_detail_path
                    ),
                    value = path,
                    ltrValue = true
                )
            }
            if (item.status == DownloadStatus.FAILED &&
                !item.errorMessage.isNullOrBlank()
            ) {
                facts += DownloadDetailFact(
                    label = statusText,
                    value = item.errorMessage,
                    valueColor = MaterialTheme.colorScheme.error
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        glassFill(
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    .glassBorder(RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                facts.forEachIndexed { index, fact ->
                    DownloadDetailRow(
                        label = fact.label,
                        value = fact.value,
                        ltrValue = fact.ltrValue,
                        valueColor = fact.valueColor,
                        showDivider = index < facts.lastIndex
                    )
                }
            }
            // Round 102: actions as a tidy equal-width grid
            // directly under the facts, full sheet width.
            Spacer(modifier = Modifier.height(14.dp))
            DownloadStatusActions(
                item = item, watched = watched,
                showSelect = true, grid = true, onAction = onAction
            )
        }
    }
}

/** One fact line of the details sheet. */
private data class DownloadDetailFact(
    val label: String,
    val value: String,
    val ltrValue: Boolean = false,
    val valueColor: Color = Color.Unspecified
)

/**
 * One label:value line of the details sheet (Latin values
 * LTR). Round 104: EVERY row goes through here — status,
 * watched, type/quality, size, dates, source, file name,
 * path, error — so attaching the colon to the label here
 * (see [downloadDetailLabelText]) puts it on every row in
 * both languages, bidi-correct: the colon rides the
 * label's logical end inside the label column, while the
 * value keeps its own column (LTR-forced for Latin
 * values), so it never flips to the value's side. The
 * label column is a touch wider than before so the
 * longest label plus its colon ("Date completed:") stays
 * on one line; at large font scales it wraps, never
 * truncates (no maxLines). Round 105: label and value
 * both align to the layout start edge (right in fa, left
 * in en — [downloadDetailValueAlign]), so Persian and
 * Latin values share the one start edge instead of the
 * Latin ones landing opposite/centred in the fa sheet.
 */
@Composable
private fun DownloadDetailRow(
    label: String,
    value: String,
    ltrValue: Boolean = false,
    valueColor: Color = Color.Unspecified,
    showDivider: Boolean = true
) {
    val resolvedValueColor = if (valueColor == Color.Unspecified) {
        MaterialTheme.colorScheme.onSurface
    } else {
        valueColor
    }
    // Absolute start edge for this layout direction; read
    // BEFORE the LTR provider below so an LTR-forced value
    // still aligns to the fa start (right) edge.
    val startAlign = downloadDetailValueAlign(
        LocalLayoutDirection.current == LayoutDirection.Rtl
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = downloadDetailLabelText(label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = startAlign,
                modifier = Modifier.width(108.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (ltrValue) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Ltr
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = resolvedValueColor,
                        textAlign = startAlign,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = resolvedValueColor,
                    textAlign = startAlign,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.onSurface
                    .copy(alpha = 0.08f)
            )
        }
    }
}

/**
 * Small glass pill action (icon + label): the shared glass
 * fill + matte border in every style (round 102 — DEFAULT no
 * longer gets an opaque primaryContainer/errorContainer
 * highlight block; destructive is shown by the error label).
 * Compact margins and a labelMedium label so long Persian
 * labels fit; [maxLines] 2 lets a label wrap instead of
 * truncating where the caller gives it a fixed share of a row.
 */
@Composable
private fun DownloadActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
    maxLines: Int = 1,
    // Round 105: card-row buttons — exact compact height
    // and an auto-fit single-line label (see
    // DownloadStatusActions); the sheet grid keeps the
    // roomier wrapping button.
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = PillShape,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        ),
        contentPadding = PaddingValues(
            horizontal = 8.dp,
            vertical = if (compact) 2.dp else 4.dp
        ),
        modifier = modifier.then(
            if (compact) {
                Modifier.height(DownloadCardActionHeightDp.dp)
            } else {
                Modifier.heightIn(min = 38.dp)
            }
        ).tvFocusBorder(PillShape),
        colors = ButtonDefaults.buttonColors(
            containerColor = glassFill(
                MaterialTheme.colorScheme.surfaceVariant
            ),
            contentColor = if (destructive) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            disabledContainerColor = glassFill(
                MaterialTheme.colorScheme.surfaceVariant
            ).copy(alpha = 0.45f),
            disabledContentColor = MaterialTheme.colorScheme
                .onSurfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        if (compact) {
            // Auto-fit: the full label always shows in its
            // equal share of the one row (fa and en).
            AutoFitSingleLineText(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (destructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                minFontSizeSp = 9f,
                modifier = Modifier.weight(1f, fill = false)
            )
        } else {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = maxLines,
                softWrap = maxLines > 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Play options for a downloaded file: NamaPlay's player first
 * (resumes/syncs watched state), then every external player
 * (VLC / MX / KM) always shown — tapping an absent one toasts
 * app_not_installed, exactly like the streaming options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadPlayOptionsSheet(
    item: DownloadItem,
    watched: DownloadWatchedState?,
    onDismiss: () -> Unit,
    onPosterTap: (String, String) -> Unit,
    onPlayInternal: () -> Unit,
    onPlayExternal: (DownloadManager.ExternalPlayer) -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    val externalPlayers = DownloadManager.ExternalPlayer.entries
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Round 102: shared glass sheet surface, like the
        // details sheet (glassDialogColor in every style).
        containerColor = glassDialogColor(),
        scrimColor = Color.Black.copy(alpha = 0.55f),
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DownloadPoster(
                    posterUrl = item.posterUrl,
                    posterLocalPath = item.posterLocalPath,
                    watched = watched,
                    modifier = Modifier.size(width = 40.dp, height = 60.dp),
                    contentDescription = item.title.localizeTitleDigits(language),
                    onClick = downloadPosterPreviewUrl(
                        item.posterUrl, selectionMode = false
                    )?.let { url ->
                        { onPosterTap(url, item.title.localizeTitleDigits(language)) }
                    }
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.downloads_play_options
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CardTitleText(
                        text = item.title.localizeTitleDigits(language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                    // Trailer/teaser label, not a quality
                    // (round 102); real qualities as before.
                    val subtitle = downloadTrailerLabel(item)
                        ?: downloadQualityDisplayLabel(
                            item.quality, item.sourceUrl, language
                        )
                    subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            DownloadPlayOptionRow(
                label = stringResource(
                    when {
                        watched?.finished == true ->
                            R.string.history_replay
                        (watched?.positionMs ?: 0L) > 0L ->
                            R.string.history_resume
                        else -> R.string.movie_play_in_app
                    }
                ),
                modifier = Modifier.tvDialogInitialFocus(),
                onClick = onPlayInternal
            )
            externalPlayers.forEach { player ->
                DownloadPlayOptionRow(
                    label = stringResource(
                        when (player) {
                            DownloadManager.ExternalPlayer.VLC ->
                                R.string.download_options_vlc
                            DownloadManager.ExternalPlayer.MX ->
                                R.string.download_options_mx
                            DownloadManager.ExternalPlayer.KM ->
                                R.string.download_options_km
                        }
                    ),
                    onClick = { onPlayExternal(player) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadPlayOptionRow(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
            .glassBorder(RoundedCornerShape(14.dp))
            .tvFocusBorder(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = remember {
                    MutableInteractionSource()
                },
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
