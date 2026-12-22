@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.namaplay.app.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassControlChipBorder
import com.namaplay.app.ui.theme.glassControlChipColors
import com.namaplay.app.ui.theme.glassControlColor
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.glassFilterChipColors
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.SmallCardCornerRadius
import com.namaplay.app.ui.theme.LargeCardCornerRadius
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.SmallCardShape
import com.namaplay.app.ui.theme.concentricInnerRadius
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.CountryFlagLabel
import com.namaplay.app.components.DragEdgeAutoScroll
import com.namaplay.app.components.pinScrollPositionForReorder
import com.namaplay.app.components.DraggableFilterPill
import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.components.LiveTvFilterOrder
import com.namaplay.app.components.LiveTvFilterOrderStore
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.DialogTitle
import com.namaplay.app.components.NoResultsMessage
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.ScrollToTopButton
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.goldFocus
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.data.model.TvBrowseMode
import com.namaplay.app.data.model.TvChannel
import com.namaplay.app.data.model.favoriteKey
import com.namaplay.app.data.repository.ChannelLogoFallbacks
import com.namaplay.app.data.repository.ChannelLogoUrls
import com.namaplay.app.data.repository.IptvRepository
import com.namaplay.app.ui.tv.LiveTvViewModel
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import kotlinx.coroutines.launch

/**
 * Live TV screen.
 *
 * - Default playlist: Persian channels (iptv-org languages/fas.m3u)
 * - Country picker (with flags) -> index.country.m3u
 * - Category picker -> index.m3u
 * - Fully usable with an Android TV remote (D-pad focus everywhere).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTvScreen(
    viewModel: LiveTvViewModel = viewModel(),
    navController: NavController? = null,
    // Screenshot 4 (round 32): same as MoviesScreen — Discover renders one
    // shared header above the tab chips and hides the nested headers on
    // phones; standalone routes keep the default true.
    showHeader: Boolean = true,
    // The VPN help button lives in this screen's own header on its
    // standalone route. Hosted in Discover the header is hoisted, so the
    // button lives in DiscoverScreen's header and opens this dialog
    // through this level state (dismiss clears it via the callback).
    helpDialogOpen: Boolean = false,
    onHelpDialogDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val isTv = remember { DeviceUtils.isTv(context) }
    // Country/category group-titles arrive in English from iptv-org; display
    // them in the current app language (see IptvRepository.display*Name).
    val language = LanguageUtils.getSavedLanguage(context)

    // Round 72 (Worker A): the Live TV categories surfaces —
    // the categories main button and the category chips under
    // the network search — can be hidden in Settings ->
    // Advanced -> Section display (both shown by default; phone
    // here, TV in TvLiveTvContent). Hiding the chips clears an
    // active chip selection so channels are never filtered
    // invisibly with no visible way to clear it.
    remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
    val showCategoryButton = SectionVisibilitySettings.showLiveTvCategoryButton.value
    val showCategoryChips = SectionVisibilitySettings.showLiveTvCategoryChips.value
    LaunchedEffect(showCategoryChips) {
        if (!showCategoryChips && viewModel.selectedPersianCategory != null) {
            viewModel.selectPersianCategory(null)
        }
    }

    var showCountryPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showVpnHelpDialog by remember { mutableStateOf(false) }

    if (isTv) {
        TvLiveTvContent(viewModel, navController, context,
            onHelp = { showVpnHelpDialog = true },
            onCountryPicker = { viewModel.ensureCountryListLoaded(); showCountryPicker = true },
            onCategoryPicker = { viewModel.ensureCategoryListLoaded(); showCategoryPicker = true })
    } else {
        val phoneHeader: @Composable () -> Unit = {
        Column {
        if (showHeader) {
        MainSectionHeader(title = stringResource(R.string.live_tv),
            navController = navController, titleIcon = Icons.Default.LiveTv,
            actions = {
                TvRefreshButton(onClick = viewModel::retry)
                // Keep the VPN help action accessible with the remote.
                val helpInteractionSource = remember { MutableInteractionSource() }
                val isHelpFocused by helpInteractionSource.collectIsFocusedAsState()
                IconButton(
                    onClick = { showVpnHelpDialog = true },
                    interactionSource = helpInteractionSource,
                    modifier = Modifier.tvFocusItem("tv-help")
                        .size(if (isTv) 48.dp else 40.dp)
                        .settingsFocusBorder(isHelpFocused, CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = stringResource(R.string.tv_vpn_help_title),
                        tint = if (isHelpFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp))
                }
            })
        }

        // ---------- Browse mode buttons ----------
        // Round 76, items 4+5: filter-pill buttons (Explore/Search
        // pattern), long-press drag reorderable, opening bottom
        // sheets for country/category — see LiveTvBrowseButtons.
        LiveTvBrowseButtons(
            viewModel = viewModel,
            language = language,
            isTv = false,
            showCategoryButton = showCategoryButton,
            onCountryPicker = {
                viewModel.ensureCountryListLoaded()
                showCountryPicker = true
            },
            onCategoryPicker = {
                viewModel.ensureCategoryListLoaded()
                showCategoryPicker = true
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // ---------- Search ----------
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp)) {
            Box(Modifier.weight(1f)) { LiveTvSearchField(viewModel, fillPadding = false) }
            Spacer(Modifier.width(8.dp))
            val helpSrc = remember { MutableInteractionSource() }
            val helpFocused by helpSrc.collectIsFocusedAsState()
            IconButton(onClick = { showVpnHelpDialog = true }, interactionSource = helpSrc,
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .settingsFocusBorder(helpFocused, CircleShape)) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = stringResource(R.string.tv_vpn_help_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ---------- Persian category chips (default mode only) ----------
        // Round 72: category chips hideable (see top of screen).
        // Round 76, item 4: reorderable like the browse buttons.
        if (showCategoryChips &&
            viewModel.browseMode == TvBrowseMode.PERSIAN && viewModel.persianCategories.isNotEmpty()) {
            LiveTvCategoryChips(
                viewModel = viewModel,
                language = language,
                isTv = false
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        }
        }
        val columns = DeviceUtils.getGridColumns(context).coerceAtLeast(3)
        // Round 77, item 2: hoisted for the scroll-to-top disc
        // overlay (phone branch only; TV content is separate).
        val gridState = rememberLazyGridState()
        Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(state = gridState,
            columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
            // Round 23 — bottom clearance for the floating pill, inside
            // the scroll content: the MainActivity viewport clip that
            // made the footer band is gone, so the channel grid scrolls
            // under the pill and its last row still clears it on bar
            // screens (Discover tab; standalone route has no bar).
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp,
                bottom = 16.dp + bottomBarClearance()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { phoneHeader() }
        when {
            // Round 65, item 2: loaded channels stay visible during
            // a refresh and after a failed one (inline error below);
            // loading/full error only when there is nothing to show.
            viewModel.isLoading && viewModel.channels.isEmpty() ->
                item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ModernCircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.tv_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            viewModel.errorMessage != null && viewModel.channels.isEmpty() ->
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.tv_error),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = viewModel.errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.retry() },
                            shape = PillShape,
                            modifier = Modifier.tvFocusItem("tv-retry").tvFocusBorder(PillShape)) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.tv_retry))
                        }
                    }
                }
            }
            viewModel.channels.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (viewModel.browseMode == TvBrowseMode.FAVORITES) {
                        // Dedicated empty state explaining how to add favorites
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.tv_no_favorites),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.tv_no_favorites_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        NoResultsMessage(stringResource(R.string.tv_no_channels))
                    }
                }
            }
            else -> {
                    if (viewModel.errorMessage != null) {
                        item(key = "error-inline", span = { GridItemSpan(maxLineSpan) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = viewModel.errorMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(onClick = { viewModel.retry() },
                                    shape = PillShape,
                                    modifier = Modifier.tvFocusItem("tv-retry")
                                        .tvFocusBorder(PillShape)) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.tv_retry))
                                }
                            }
                        }
                    }
                    items(viewModel.channels.distinctBy { it.favoriteKey },
                        key = { it.favoriteKey }) { channel ->
                        ChannelCard(
                            channel = channel,
                            showCountryFlag = viewModel.browseMode == TvBrowseMode.COUNTRY,
                            isFavorite = viewModel.favoriteKeys.contains(channel.favoriteKey),
                            onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            onClick = {
                                VideoPlayerActivity.startLiveTv(
                                    context = context,
                                    videoUrl = channel.url,
                                    userAgent = channel.userAgent,
                                    referer = channel.referer
                                )
                            }
                        )
                    }
            }
        }
        }
        ScrollToTopButton(gridState)
        }
        }

    // ---------- VPN help dialog ----------
    // Also opened from DiscoverScreen's hoisted header (helpDialogOpen);
    // dismiss clears whichever side opened it.
    if (showVpnHelpDialog || helpDialogOpen) {
        AlertDialog(
            onDismissRequest = { showVpnHelpDialog = false; onHelpDialogDismiss() },
            // Round 75 (Worker B): shared DialogTitle like the detail/
            // history dialogs, not the Material icon slot + titleLarge.
            title = {
                DialogTitle(stringResource(R.string.tv_vpn_help_title),
                    Icons.AutoMirrored.Filled.HelpOutline)
            },
            text = {
                Text(stringResource(R.string.tv_vpn_help_message))
            },
            confirmButton = {
                TextButton(onClick = { showVpnHelpDialog = false; onHelpDialogDismiss() },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }

    // ---------- Country picker (sheet on phone, dialog on TV) ----------
    if (showCountryPicker) {
        LiveTvPicker(
            title = stringResource(R.string.tv_select_country),
            titleIcon = Icons.Default.Public,
            items = viewModel.countryList,
            isLoading = viewModel.isCountryListLoading,
            selectedItem = if (viewModel.browseMode == TvBrowseMode.COUNTRY) viewModel.selectedGroup else null,
            // Round 67, item 1: flag rendered by the row (Lion and
            // Sun image for Iran, emoji otherwise), not in the label.
            itemLabel = { country ->
                IptvRepository.displayCountryName(country, language)
            },
            itemFlagCountry = { country -> country },
            onItemSelected = { country ->
                showCountryPicker = false
                viewModel.selectCountry(country)
            },
            onDismiss = { showCountryPicker = false }
        )
    }

    // ---------- Category picker (sheet on phone, dialog on TV) ----------
    if (showCategoryPicker) {
        LiveTvPicker(
            title = stringResource(R.string.tv_select_category),
            titleIcon = Icons.Default.Category,
            items = viewModel.categoryList,
            isLoading = viewModel.isCategoryListLoading,
            selectedItem = if (viewModel.browseMode == TvBrowseMode.CATEGORY) viewModel.selectedGroup else null,
            itemLabel = { IptvRepository.displayCategoryName(it, language) },
            itemIcon = ::tvCategoryIcon,
            onItemSelected = { category ->
                showCategoryPicker = false
                viewModel.selectCategory(category)
            },
            onDismiss = { showCategoryPicker = false }
        )
    }
}

/**
 * A single channel card: logo + name (+ country flag / group).
 * Uses Material3 Card(onClick) so it is focusable and clickable with a TV remote.
 *
 * Round 81, item 7 — modernised from Jason's screenshot (3-column
 * grid, star in a big dark blob overlapping the logo, white-box
 * logos clashing with the glass, names truncating mid-"(720p)",
 * dead space in the logo box):
 *  - 16dp LargeCardShape, the poster-card radius, instead of 12dp.
 *  - The logo sits on a matte stage panel (faint onSurface tint +
 *    hairline border, concentric radius): transparent logos get a
 *    defined stage, white-box logos become inset rounded tiles
 *    (the image itself is clipped, see ChannelLogoImage) instead
 *    of hard white rectangles on glass. The tint is a plain alpha
 *    wash, so DEFAULT stays opaque (opaque card, tinted panel)
 *    and glass stays matte — no second glass fill is stacked.
 *  - The favourite star is a small circular chip inset from the
 *    stage corner (24dp phone / 36dp TV, round 82) with a thin
 *    light rim, not the old flush dark square covering the logo.
 *    Hollow = not a favourite (tap to add), filled amber = is.
 *  - The name gets two lines in a fixed-height block (long names
 *    like "AFN TV (720p)" no longer truncate on line one, and
 *    one-line names keep every card the same height), and the
 *    category/country line is a small centred pill.
 * Personalisation toggles (logo/name/category), TV focus
 * (goldFocus + tvFocusItem + star focus border) and the shared
 * call sites (Live TV grid, TV grid, Home row) are unchanged.
 */
/**
 * Round 82, item 3 — uniform channel-card info area. The name
 * block used heightIn(min = 36.dp) while titleSmall's line
 * height is 20sp: a one-line name took 36dp and a two-line name
 * 40dp (more at larger font scales), so cards in a row had
 * unequal heights. Both info rows now take an EXACT height
 * derived from their typography line height (sp -> dp through
 * LocalDensity, so the app/system font scale is included):
 * name = 2 lines, category pill = 1 line + its vertical
 * padding. Empty category reserves the same exact height.
 * The favourite star chip/icon are smaller than round 81's
 * 28dp/16dp phone and 44dp/16dp TV.
 *
 * Round 83, item 5 — text sizes back to the original
 * (pre-round-81) card: round 81 enlarged the name to
 * titleSmall SemiBold (14sp) and the category to 11sp.
 * Original was bodySmall Medium (12sp, 16sp line height)
 * and labelSmall at 10sp. Uniform exact heights and the
 * small star chip above are kept; the reserved heights
 * derive from the restored styles' line heights through
 * LocalDensity, so larger font scales grow the reserved
 * block instead of clipping.
 */
internal object ChannelCardMetrics {
    const val NAME_LINES = 2
    /** Original category/country text size (pre-round-81). */
    val categoryFontSize = 10.sp
    val categoryVerticalPadding = 3.dp
    val starChipPhone = 30.dp
    val starIconPhone = 16.dp
    val starChipTv = 36.dp
    val starIconTv = 15.dp

    /** Exact reserved height for [lines] lines at [lineHeightDp]. */
    fun reservedHeight(lineHeightDp: Dp, lines: Int): Dp = lineHeightDp * lines
}

@Composable
internal fun ChannelCard(
    channel: TvChannel,
    showCountryFlag: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val isTv = DeviceUtils.isTv(LocalContext.current)
    // Round 75: card personalisation channel toggles.
    val cardContext = LocalContext.current
    remember(cardContext) { CardDisplaySettings.ensureLoaded(cardContext) }
    val showLogo = CardDisplaySettings.showChannelLogo.value
    val showName = CardDisplaySettings.showChannelName.value
    val showCategory = CardDisplaySettings.showChannelCategory.value
    val scheme = MaterialTheme.colorScheme
    // Round 82, item 3: exact info heights from the typography
    // line heights (font-scale aware), never heightIn(min=).
    // Round 83, item 5: name height follows the restored
    // original bodySmall line height (16sp), not titleSmall.
    val density = LocalDensity.current
    val nameHeight = ChannelCardMetrics.reservedHeight(
        with(density) { MaterialTheme.typography.bodySmall.lineHeight.toDp() },
        ChannelCardMetrics.NAME_LINES
    )
    val categoryHeight = with(density) {
        MaterialTheme.typography.labelSmall.lineHeight.toDp()
    } + ChannelCardMetrics.categoryVerticalPadding * 2
    // Logo stage shape: concentric with the 16dp card at its 8dp
    // inset (16 - 8 = 8dp), the poster-card rule.
    val stageShape = RoundedCornerShape(
        concentricInnerRadius(LargeCardCornerRadius, 8.dp))

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .tvFocusItem("tv-channel-${channel.favoriteKey}")
            .fillMaxWidth().tvBringIntoViewOnFocus(margin = 4.dp, horizontalMargin = 0.dp)
            .goldFocus(isFocused, LargeCardShape, thin = isTv),
        shape = LargeCardShape,
        colors = CardDefaults.cardColors(
            // Round 10: the unfocused fill must be the single glass fill,
            // not a second raw surface next to the focused glassFill —
            // GlassCard normalises this centrally too; explicit here so
            // the intent is visible at the call site.
            containerColor = if (isFocused)
                glassFill(scheme.surfaceVariant)
            else
                glassFill(scheme.surface)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFocused) 8.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Channel logo on its matte stage panel.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.6f)
                    .clip(stageShape)
                    .background(scheme.onSurface.copy(alpha = 0.06f))
                    .border(
                        1.dp,
                        if (isFocused) scheme.primary.copy(alpha = 0.45f)
                        else scheme.onSurface.copy(alpha = 0.10f),
                        stageShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!showLogo) {
                    // Logo hidden by card personalisation; stage + star stay.
                } else {
                    // Round 77, item 4: candidate chain (official
                    // override -> playlist logo -> iptv-org alternate
                    // -> one transient retry), TV-icon placeholder /
                    // fallback. The NamaPlay splash mark is gone from
                    // here: as placeholder+error it read as the
                    // channel's own logo (Jason's 4Kurd screenshot).
                    ChannelLogoImage(channel = channel)
                }

                // ---- Favorite (star) toggle: small circular chip
                // inset from the stage corner, above the logo ----
                // Round 96: plain Box, not IconButton — IconButton's
                // 48dp minimum made the black circle huge.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .tvFocusItem("tv-star-${channel.favoriteKey}")
                        .align(Alignment.TopEnd)
                        .size(42.dp)
                        .clickable(interactionSource = starInteractionSource, indication = null, onClick = onToggleFavorite)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (isTv) ChannelCardMetrics.starChipTv else ChannelCardMetrics.starChipPhone)
                            .settingsFocusBorder(isStarFocused, CircleShape)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.38f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.tv_remove_favorite else R.string.tv_add_favorite
                        ),
                        tint = if (isFavorite)
                            Color(0xFFFFC107) // amber for a starred channel
                        else
                            Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(
                            if (isTv) ChannelCardMetrics.starIconTv
                            else ChannelCardMetrics.starIconPhone
                        )
                    )
                    }
                }
            }

            if (showName || showCategory) {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Channel name: two lines in a fixed-height block so
            // long names fit and every card keeps the same height.
            if (showName) Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(nameHeight)
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.name,
                    // Round 83, item 5: original size/weight
                    // (bodySmall 12sp Medium), not round 81's
                    // titleSmall SemiBold.
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = if (isFocused) scheme.primary else scheme.onSurface
                )
            }

            // Group / flag line as a small pill: country names and
            // categories arrive in English from iptv-org; show them
            // in the app language. The row height is reserved even
            // for an empty group so grid rows stay aligned.
            if (showCategory) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier.height(categoryHeight),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.group.isNotEmpty()) {
                        val language = LanguageUtils.getSavedLanguage(LocalContext.current)
                        Box(
                            modifier = Modifier
                                .height(categoryHeight)
                                .clip(PillShape)
                                .background(scheme.onSurface.copy(alpha = 0.07f))
                                .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), PillShape)
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (showCountryFlag) {
                                // Round 67, item 1: Iran = Lion and Sun image.
                                CountryFlagLabel(
                                    country = channel.group,
                                    text = IptvRepository.displayCountryName(channel.group, language),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = ChannelCardMetrics.categoryFontSize
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = scheme.onSurfaceVariant,
                                    flagWidth = 14.dp
                                )
                            } else {
                                Text(
                                    text = IptvRepository.displayCategoryName(
                                        channel.group.split(';').firstOrNull()?.trim() ?: channel.group,
                                        language
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = ChannelCardMetrics.categoryFontSize,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = scheme.onSurfaceVariant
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
 * Round 77, item 4 — channel logo with a real fallback chain.
 * Census + rationale in data/repository/ChannelLogo.kt. Attempts,
 * in order: verified official override (empty/dead playlist logos),
 * the playlist logo, an iptv-org alternate logo (api/logos.json,
 * fetched lazily only on failure), then one retry of the chain with
 * busted cache keys for transient disconnects (i.ibb.co in the
 * census). Placeholder and final fallback are the LiveTv icon —
 * never the NamaPlay splash mark, which read as the channel's own
 * logo. Channels with no logo anywhere make no network attempt.
 */
@Composable
private fun ChannelLogoImage(channel: TvChannel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val candidates = remember(channel.id, channel.logo) {
        ChannelLogoUrls.candidates(channel.id, channel.logo)
    }
    val failKey = channel.favoriteKey + "|" + channel.logo
    var attempts by remember(failKey) { mutableStateOf(candidates) }
    var attempt by remember(failKey) { mutableStateOf(0) }
    var retryRound by remember(failKey) { mutableStateOf(0) }
    var alternateTried by remember(failKey) { mutableStateOf(false) }
    var retryTried by remember(failKey) { mutableStateOf(false) }
    var loaded by remember(failKey) { mutableStateOf(false) }
    var exhausted by remember(failKey) {
        mutableStateOf(
            candidates.isEmpty() ||
                ChannelLogoUrls.recentlyFailed(failKey, System.currentTimeMillis())
        )
    }
    var lastErrorMark by remember(failKey) { mutableStateOf("") }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (!loaded) {
            Icon(
                imageVector = Icons.Default.LiveTv,
                contentDescription = channel.name,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        val current = attempts.getOrNull(attempt)
        if (!exhausted && current != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(current)
                    .crossfade(true)
                    // Versioned keys orphan pre-r77 cached bodies
                    // (incl. 200-HTML from seized domains); the retry
                    // round busts them again for transient failures.
                    .memoryCacheKey(ChannelLogoUrls.cacheKey(current, retryRound))
                    .diskCacheKey(ChannelLogoUrls.cacheKey(current, retryRound))
                    .build(),
                contentDescription = channel.name,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    // Round 81, item 7: round the logo's own corners
                    // so a white-background logo reads as an inset
                    // tile on the stage panel, not a hard rectangle.
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit,
                onLoading = { loaded = false },
                onSuccess = { loaded = true },
                onError = {
                    // Coil can re-report the same failure on
                    // recomposition; advance the chain once per try.
                    val mark = "$retryRound:$attempt:$current"
                    if (mark != lastErrorMark) {
                        lastErrorMark = mark
                        loaded = false
                        fun retryOrExhaust() {
                            if (!retryTried && attempts.isNotEmpty()) {
                                retryTried = true
                                scope.launch {
                                    kotlinx.coroutines.delay(1_000)
                                    retryRound = 1
                                    attempt = 0
                                }
                            } else {
                                exhausted = true
                                ChannelLogoUrls.markFailed(
                                    failKey, System.currentTimeMillis()
                                )
                            }
                        }
                        when {
                            attempt + 1 < attempts.size -> attempt++
                            // Alternate lookup only when the playlist
                            // actually carried a logo: empty-logo
                            // channels have no logos.json entry
                            // (census), so fetching would be waste.
                            !alternateTried && channel.logo.isNotBlank() -> {
                                alternateTried = true
                                scope.launch {
                                    val alternate = ChannelLogoFallbacks.alternateFor(
                                        context, channel.id, attempts.toSet()
                                    )
                                    if (alternate != null && alternate !in attempts) {
                                        attempts = attempts + alternate
                                        attempt++
                                    } else {
                                        retryOrExhaust()
                                    }
                                }
                            }
                            else -> retryOrExhaust()
                        }
                    }
                }
            )
        }
    }
}

/**
 * Round 76, items 4+5 — Live TV controls, genuinely aligned with the
 * rest of the app (round 75 only matched chip colours/geometry and
 * Jason sent it back):
 *
 * - The browse buttons (علاقه‌مندی‌ها / فارسی / کشور / دسته‌بندی) are
 *   filter-pill buttons like Explore/Search (FilterPillButton:
 *   PillShape, 36dp, bold label, leading icon, dropdown arrow on the
 *   two pickers), not rectangular chips. Width stays intrinsic —
 *   the labels carry a flag, a favourites count or a country name,
 *   and Explore's fixed 150dp would truncate them. Fill is the
 *   matte control-cluster glass (glassControlColor, 0.45 floor;
 *   DEFAULT opaque secondary / secondaryContainer when selected,
 *   like FilterPillButton + the Discover chips), selection is the
 *   chip language: primary label/icon + primary border, no
 *   highlight fill (round 11).
 * - The Persian category chips («همه» + categories) stay chips, in
 *   the AllFiltersSheet option-chip pattern: FilterChip in the
 *   theme chip shape, glassFilterChipColors(), defined matte
 *   border, category icon kept.
 * - Both rows are long-press drag reorderable on phones and
 *   MENU / long-OK move-menu reorderable on TV, exactly like the
 *   filter pills ([DraggableFilterPill], [FilterPillOrder.chipStep],
 *   edge auto-scroll), persisted + backed up via
 *   [LiveTvFilterOrderStore] / BackupUtils. Nothing is pinned.
 * - Country/category selection opens a bottom sheet on phones
 *   (FilterPickerSheet / GenreBottomSheet shell) and stays a dialog
 *   on TV (D-pad; the NamePicker/YearPicker TV precedent).
 *
 * Phone (LiveTvScreen) and TV (TvLiveTvContent) render these same
 * composables, so the two surfaces cannot drift apart again.
 */
@Composable
internal fun LiveTvBrowseButtons(
    viewModel: LiveTvViewModel,
    language: String,
    isTv: Boolean,
    showCategoryButton: Boolean,
    onCountryPicker: () -> Unit,
    onCategoryPicker: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    // TV pins D-pad-up to the header; phones pass nothing.
    itemModifier: (String) -> Modifier = { Modifier }
) {
    val context = LocalContext.current
    val availableIds = buildList {
        add(LiveTvFilterOrder.FAVORITES)
        add(LiveTvFilterOrder.PERSIAN)
        add(LiveTvFilterOrder.COUNTRY)
        // Round 72: category main button hideable; while hidden it
        // keeps its stored slot (foldVisibleIntoStored).
        if (showCategoryButton) add(LiveTvFilterOrder.CATEGORY)
    }
    LiveTvReorderableRow(
        availableIds = availableIds,
        knownIds = LiveTvFilterOrder.DEFAULT_BROWSE_ORDER,
        loadStored = { LiveTvFilterOrderStore.loadBrowse(context) },
        saveStored = { LiveTvFilterOrderStore.saveBrowse(context, it) },
        isTv = isTv,
        backingShape = PillShape,
        fallbackWidth = 140.dp,
        modifier = modifier,
        contentPadding = contentPadding
    ) { buttonId ->
        when (buttonId) {
            LiveTvFilterOrder.FAVORITES -> LiveTvBrowsePill(
                selected = viewModel.browseMode == TvBrowseMode.FAVORITES,
                onClick = { viewModel.selectFavorites() },
                focusKey = "tv-favorites",
                isTv = isTv,
                modifier = itemModifier(buttonId),
                leadingIcon = if (viewModel.browseMode == TvBrowseMode.FAVORITES)
                    Icons.Default.Star else Icons.Outlined.StarBorder,
                label = { color ->
                    Text(
                        text = (stringResource(R.string.tv_favorites) +
                            if (viewModel.favoriteChannels.isNotEmpty())
                                " (${viewModel.favoriteChannels.size})"
                            else "").localizeDigits(language),
                        color = color, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = liveTvPillLabelStyle(isTv),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
            LiveTvFilterOrder.PERSIAN -> LiveTvBrowsePill(
                selected = viewModel.browseMode == TvBrowseMode.PERSIAN,
                onClick = { viewModel.selectPersianDefault() },
                focusKey = "tv-persian",
                isTv = isTv,
                modifier = itemModifier(buttonId),
                // Round 67, item 1: Lion and Sun image, never 🇮🇷.
                label = { color ->
                    CountryFlagLabel(
                        country = "Iran",
                        text = stringResource(R.string.tv_persian),
                        color = color, maxLines = 1,
                        style = liveTvPillLabelStyle(isTv),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
            LiveTvFilterOrder.COUNTRY -> LiveTvBrowsePill(
                selected = viewModel.browseMode == TvBrowseMode.COUNTRY,
                onClick = onCountryPicker,
                focusKey = "tv-country",
                isTv = isTv,
                modifier = itemModifier(buttonId),
                showDropdownArrow = true,
                leadingIcon = if (viewModel.browseMode == TvBrowseMode.COUNTRY)
                    null else Icons.Default.Public,
                label = { color ->
                    val selected = viewModel.selectedGroup
                        .takeIf { viewModel.browseMode == TvBrowseMode.COUNTRY }
                    if (selected != null) {
                        // Round 67, item 1: Iran = Lion and Sun image.
                        CountryFlagLabel(
                            country = selected,
                            text = IptvRepository.displayCountryName(selected, language),
                            color = color, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = liveTvPillLabelStyle(isTv),
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.tv_country),
                            color = color, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = liveTvPillLabelStyle(isTv),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
            else -> LiveTvBrowsePill(
                selected = viewModel.browseMode == TvBrowseMode.CATEGORY,
                onClick = onCategoryPicker,
                focusKey = "tv-category",
                isTv = isTv,
                modifier = itemModifier(buttonId),
                showDropdownArrow = true,
                leadingIcon = if (viewModel.browseMode == TvBrowseMode.CATEGORY)
                    viewModel.selectedGroup?.let(::tvCategoryIcon)
                        ?: Icons.Default.Category
                else Icons.Default.Category,
                label = { color ->
                    Text(
                        text = if (viewModel.browseMode == TvBrowseMode.CATEGORY &&
                            viewModel.selectedGroup != null
                        ) IptvRepository.displayCategoryName(
                            viewModel.selectedGroup!!, language)
                        else stringResource(R.string.tv_category),
                        color = color, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = liveTvPillLabelStyle(isTv),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }
}

/** FilterPillButton's label size: bodyMedium, bodySmall on TV. */
@Composable
private fun liveTvPillLabelStyle(isTv: Boolean) =
    if (isTv) MaterialTheme.typography.bodySmall
    else MaterialTheme.typography.bodyMedium

/**
 * One browse-mode pill button. Geometry and DEFAULT colours follow
 * FilterPillButton (GenreFilterComponents); the glass fill is the
 * 0.45 control floor and selection follows the chip language (see
 * the block comment above). A plain tap acts; only a long press
 * starts the reorder drag in the wrapper row.
 */
@Composable
private fun LiveTvBrowsePill(
    selected: Boolean,
    onClick: () -> Unit,
    focusKey: String,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    showDropdownArrow: Boolean = false,
    label: @Composable (Color) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    val labelColor = when {
        selected && glassStyle -> scheme.primary
        selected -> scheme.onSecondaryContainer
        glassStyle -> scheme.onSurface
        else -> scheme.onSecondary
    }
    val border = glassControlChipBorder(selected)
    Card(
        // Round 77, item 1: the border above is the pill's single
        // defined edge; GlassCard must not stack its faint card
        // border on the same bounds (the double rim in Jason's
        // screenshot).
        showGlassBorder = false,
        // FilterPillButton's split: TV clicks through the Card (D-pad
        // focus + OK), phones through a clickable modifier.
        onClick = if (isTv) onClick else null,
        modifier = modifier
            .tvFocusItem(focusKey)
            .height(36.dp)
            .tvBringIntoViewOnFocus()
            .tvFocusBorder(PillShape)
            .then(if (border != null) Modifier.border(border, PillShape)
                else Modifier)
            .then(if (isTv) Modifier else Modifier.clickable(onClick = onClick)),
        shape = PillShape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                glassStyle -> glassControlColor()
                selected -> scheme.secondaryContainer
                else -> scheme.secondary
            },
            contentColor = labelColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            // Intrinsic width (flag/count/country labels), full
            // 36dp height: fillMaxSize would stretch the pill to
            // the row width, unlike FilterPillButton's fixed 150dp.
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = labelColor,
                    modifier = Modifier.size(16.dp).padding(end = 4.dp)
                )
            }
            label(labelColor)
            if (showDropdownArrow) {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = labelColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * The Persian category chips («همه» + the feed's categories),
 * reorderable like the browse buttons. Callers gate visibility
 * (round-72 toggle, Persian mode, non-empty feed); the stored order
 * survives hiding and feed changes (see [LiveTvFilterOrder]).
 */
@Composable
internal fun LiveTvCategoryChips(
    viewModel: LiveTvViewModel,
    language: String,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    val context = LocalContext.current
    val categories = viewModel.persianCategories.distinct()
    LiveTvReorderableRow(
        availableIds = listOf(LiveTvFilterOrder.ALL_CATEGORIES) + categories,
        knownIds = listOf(LiveTvFilterOrder.ALL_CATEGORIES) + categories,
        loadStored = { LiveTvFilterOrderStore.loadCategories(context) },
        saveStored = { LiveTvFilterOrderStore.saveCategories(context, it) },
        isTv = isTv,
        // Chips are 12dp-cornered (theme small), not pills: the drag
        // backing follows the chip shape.
        backingShape = SmallCardShape,
        // Round 77, item 1: FilterChip draws 32dp centred in its 48dp
        // touch-target box; inset the drag backing/shadow by 8dp so
        // no dark slab rims show above/below the chip border.
        backingVerticalInset = 8.dp,
        backingCornerRadius = SmallCardCornerRadius,
        fallbackWidth = 110.dp,
        modifier = modifier,
        contentPadding = contentPadding
    ) { chipId ->
        if (chipId == LiveTvFilterOrder.ALL_CATEGORIES) {
            LiveTvCategoryChip(
                label = stringResource(R.string.tv_all),
                icon = tvCategoryIcon(stringResource(R.string.tv_all)),
                selected = viewModel.selectedPersianCategory == null,
                focusKey = "tv-all-categories",
                onClick = { viewModel.selectPersianCategory(null) }
            )
        } else {
            LiveTvCategoryChip(
                label = IptvRepository.displayCategoryName(chipId, language),
                icon = tvCategoryIcon(chipId),
                selected = viewModel.selectedPersianCategory == chipId,
                focusKey = "tv-category-$chipId",
                onClick = { viewModel.selectPersianCategory(chipId) }
            )
        }
    }
}

/** One category chip: the AllFiltersSheet option-chip pattern. */
@Composable
private fun LiveTvCategoryChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    focusKey: String,
    onClick: () -> Unit
) {
    FilterChip(
        modifier = Modifier.tvFocusItem(focusKey)
            .tvBringIntoViewOnFocus()
            .tvFocusBorder(SmallCardShape),
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        },
        label = { Text(label, maxLines = 1) },
        colors = glassFilterChipColors(),
        border = glassControlChipBorder(selected)
        // No shape override: the theme chip shape (AppShapes.small,
        // 12dp) every other chip in the app renders with.
    )
}

/**
 * One reorderable Live TV control row: the GenreFilterSection pill
 * row's mechanism (long-press drag + edge auto-scroll on phones,
 * MENU / long-OK move menu on TV, release persists, cancel
 * reverts, stored order re-read on resume) over
 * [DraggableFilterPill] / [FilterPillOrder.chipStep]. Live TV
 * buttons/chips are variable-width, so a not-yet-composed item
 * (most of the category row is off-screen) uses the average
 * measured width for the drag math — Explore's exact-150dp
 * fallback does not exist here — and its real width once composed.
 */
@Composable
private fun LiveTvReorderableRow(
    availableIds: List<String>,
    knownIds: List<String>,
    loadStored: () -> List<String>,
    saveStored: (List<String>) -> Unit,
    isTv: Boolean,
    backingShape: Shape,
    backingVerticalInset: Dp = 0.dp,
    backingCornerRadius: Dp = 18.dp,
    fallbackWidth: Dp,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    itemContent: @Composable (String) -> Unit
) {
    val latestLoadStored = rememberUpdatedState(loadStored)
    val latestSaveStored = rememberUpdatedState(saveStored)
    var storedOrder by remember { mutableStateOf(loadStored()) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val itemWidths = remember { mutableStateMapOf<String, Int>() }
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spacingPx = with(LocalDensity.current) { 8.dp.toPx() }
    val fallbackWidthPx = with(LocalDensity.current) { fallbackWidth.toPx() }
    val visibleOrder = if (draggingId != null) dragOrder
        else FilterPillOrder.merge(storedOrder, availableIds)
    val latestVisibleOrder = rememberUpdatedState(visibleOrder)

    // Re-read on resume (GenreFilterSection's rule), so a reorder
    // from the other surface or a backup import is picked up even
    // if this row stayed composed in the back stack.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && draggingId == null) {
                storedOrder = latestLoadStored.value()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun persistVisibleOrder(visible: List<String>) {
        val newStored = LiveTvFilterOrder.foldVisibleIntoStored(
            storedOrder, visible, knownIds)
        storedOrder = newStored
        latestSaveStored.value(newStored)
    }

    // Edge auto-scroll while dragging, as the filter pills
    // (DragEdgeAutoScroll): holding the finger near a row edge
    // scrolls the row under it, the consumed scroll feeding the
    // same drag-offset path as finger movement.
    val rowState = rememberLazyListState()
    var rowLeftPx by remember { mutableFloatStateOf(0f) }
    var rowRightPx by remember { mutableFloatStateOf(0f) }
    var dragFingerXPx by remember { mutableFloatStateOf(Float.NaN) }
    // Round 80, item 7: finger x at pickup, for the auto-scroll
    // direction gate (DragEdgeAutoScroll.gatedVelocityPxPerSec).
    var dragFingerStartXPx by remember { mutableFloatStateOf(Float.NaN) }
    val edgeZonePx = with(LocalDensity.current) {
        DragEdgeAutoScroll.EDGE_ZONE_DP.dp.toPx()
    }
    val autoScrollMaxPxPerSec = with(LocalDensity.current) {
        DragEdgeAutoScroll.MAX_SPEED_DP_PER_SEC.dp.toPx()
    }
    fun applyDragDelta(itemId: String, deltaX: Float) {
        val list = dragOrder
        val measured = itemWidths.values.filter { it > 0 }
        val fallback = if (measured.isEmpty()) fallbackWidthPx
            else measured.average().toFloat()
        val widths = list.map { itemWidths[it]?.toFloat() ?: fallback }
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
            // Round 80, item 7: keep the row still when the swap
            // moves the first visible item (edge swap) — see
            // DragReorderAnchor.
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
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = draggingId == null
    ) {
        items(visibleOrder, key = { it }) { itemId ->
            val isDragging = draggingId == itemId
            DraggableFilterPill(
                pillId = itemId,
                isTv = isTv,
                isDragging = isDragging,
                dragOffsetX = if (isDragging) dragOffsetX else 0f,
                canMoveEarlier = visibleOrder.indexOf(itemId) > 0,
                canMoveLater = visibleOrder.indexOf(itemId) <
                    visibleOrder.lastIndex,
                onMove = { delta ->
                    persistVisibleOrder(
                        FilterPillOrder.move(visibleOrder, itemId, delta))
                },
                onDragStart = { fingerXPx ->
                    dragOrder = latestVisibleOrder.value
                    dragOffsetX = 0f
                    dragFingerXPx = fingerXPx
                    dragFingerStartXPx = fingerXPx
                    draggingId = itemId
                },
                onDrag = { dragAmountX ->
                    dragFingerXPx += dragAmountX
                    applyDragDelta(itemId, dragAmountX)
                },
                onDragEnd = {
                    persistVisibleOrder(dragOrder)
                    draggingId = null
                    dragOffsetX = 0f
                    dragFingerXPx = Float.NaN
                    dragFingerStartXPx = Float.NaN
                },
                onDragCancel = {
                    // visibleOrder falls back to the stored order
                    // once draggingId clears: revert.
                    draggingId = null
                    dragOffsetX = 0f
                    dragFingerXPx = Float.NaN
                    dragFingerStartXPx = Float.NaN
                    // Round 80, item 7: the revert can move the
                    // first visible item too — pin (see
                    // DragReorderAnchor).
                    rowState.pinScrollPositionForReorder()
                },
                onWidthMeasured = { itemWidths[itemId] = it },
                backingShape = backingShape,
                backingVerticalInset = backingVerticalInset,
                backingCornerRadius = backingCornerRadius,
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = if (isDragging) null
                        else NamaMotion.placementSpring(),
                    fadeOutSpec = null
                )
            ) {
                itemContent(itemId)
            }
        }
    }
}

/**
 * Phone channel search: the main Search screen's filled field
 * (24dp corners, transparent indicator, variant placeholder/icons),
 * with the fill floored at the 0.45 control glass instead of
 * Search's card-floor surfaceVariant (round-62 TV-controls rule;
 * DEFAULT opaque surfaceVariant exactly like Search). Live
 * filtering as before; the clear button stays.
 */
@Composable
private fun LiveTvSearchField(viewModel: LiveTvViewModel, fillPadding: Boolean = true) {
    TextField(
        value = viewModel.searchQuery,
        onValueChange = { viewModel.updateSearchQuery(it) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (fillPadding) 16.dp else 0.dp)
            .tvFocusBorder(RoundedCornerShape(24.dp)),
        colors = liveTvSearchFieldColors(),
        placeholder = {
            Text(
                text = stringResource(R.string.tv_search_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (viewModel.searchQuery.isNotEmpty()) {
                IconButton(onClick = { viewModel.updateSearchQuery("") },
                    modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Icon(Icons.Default.Clear,
                        contentDescription = stringResource(R.string.search_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp)
    )
}

/**
 * Single-choice country/category picker. Round 76, item 5: on
 * phones this opens bottom-up as a bottom sheet, copying the
 * FilterPickerSheet / GenreBottomSheet shell (glassDialogColor,
 * drag handle, ends above the navigation bar, capped at 70% of the
 * screen, SectionHeading + Close header, sheet search field,
 * GenreSheetRow-style rows). On TV it stays a dialog with
 * TvSearchField and D-pad-focusable rows (a bottom sheet has no
 * D-pad focus model; the NamePicker/YearPicker TV precedent).
 * Search matches the raw value and the localised label on both.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveTvPicker(
    title: String,
    titleIcon: ImageVector,
    items: List<String>,
    isLoading: Boolean,
    selectedItem: String?,
    itemLabel: (String) -> String,
    itemIcon: ((String) -> ImageVector)? = null,
    // Round 67, item 1: when set, each row's label is preceded by
    // that country's flag (Lion and Sun image for Iran).
    itemFlagCountry: ((String) -> String)? = null,
    onItemSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    var filter by remember { mutableStateOf("") }
    val filteredItems = remember(items, filter) {
        // A feed may repeat a category/country; the lazy keys must stay unique.
        val options = items.distinct()
        if (filter.isBlank()) options
        // Match the raw value and the localised label, so typing a Persian
        // country/category name in FA locale finds the English-backed item.
        else options.filter {
            it.contains(filter.trim(), ignoreCase = true) ||
                itemLabel(it).contains(filter.trim(), ignoreCase = true)
        }
    }
    val selectedIndex = filteredItems.indexOf(selectedItem).takeIf { it >= 0 } ?: 0
    val listState = rememberLazyListState()
    // Open scrolled to the current selection (long country list);
    // typing a filter returns to the top of the narrowed list.
    LaunchedEffect(filteredItems, selectedIndex, isLoading) {
        if (!isLoading && filteredItems.isNotEmpty()) {
            listState.scrollToItem(if (filter.isBlank()) selectedIndex else 0)
        }
    }

    val pickerList: @Composable (Modifier) -> Unit = { listModifier ->
        when {
            isLoading -> Box(
                modifier = Modifier.fillMaxWidth().height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                ModernCircularProgressIndicator()
            }
            filteredItems.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                NoResultsMessage(stringResource(R.string.tv_no_results))
            }
            else -> LazyColumn(
                state = listState,
                modifier = listModifier,
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(filteredItems, key = { _, item -> item }) { index, item ->
                    LiveTvPickerRow(
                        label = itemLabel(item),
                        icon = itemIcon?.invoke(item),
                        flagCountry = itemFlagCountry?.invoke(item),
                        isSelected = item == selectedItem,
                        focusable = isTv,
                        modifier = if (isTv && index == selectedIndex)
                            Modifier.tvDialogInitialFocus() else Modifier,
                        onClick = { onItemSelected(item) }
                    )
                }
            }
        }
    }

    if (isTv) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { DialogTitle(title, titleIcon) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TvSearchField(
                        query = filter,
                        placeholder = stringResource(R.string.tv_filter_hint),
                        onQueryChange = { filter = it },
                        onSearch = {} // List already filters as the user types.
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    pickerList(Modifier.fillMaxWidth().heightIn(max = 400.dp))
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss,
                    modifier = (if (filter.isBlank() &&
                        (isLoading || filteredItems.isEmpty()))
                        Modifier.tvDialogInitialFocus() else Modifier)
                        .tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.tv_cancel))
                }
            }
        )
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val screenHeight = LocalConfiguration.current.screenHeightDp.dp
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = glassDialogColor(),
            dragHandle = { BottomSheetDefaults.DragHandle() },
            contentWindowInsets = { WindowInsets.navigationBars },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = screenHeight * 0.7f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeading(
                        text = title,
                        icon = titleIcon,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                // The filter sheets' search field, as-is.
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text(stringResource(R.string.tv_filter_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (filter.isNotEmpty()) {
                            IconButton(onClick = { filter = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription =
                                        stringResource(R.string.search_clear),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
                pickerList(Modifier.weight(1f))
            }
        }
    }
}

/**
 * One picker row, in the GenreSheetRow pattern: full-width row,
 * leading icon/flag, bodyLarge label, primary + bold + Check when
 * selected. On TV the row is D-pad focusable with the settings
 * focus border; on phones it is a plain tap target like the genre
 * sheet rows.
 */
@Composable
private fun LiveTvPickerRow(
    label: String,
    icon: ImageVector?,
    isSelected: Boolean,
    flagCountry: String? = null,
    focusable: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val rowColor = if (isSelected || (focusable && isFocused))
        MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusable)
                Modifier.settingsFocusBorder(isFocused, SmallCardShape)
            else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null,
                tint = if (isSelected || (focusable && isFocused))
                    MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        // Round 67, item 1: country rows carry their flag (Lion
        // and Sun image for Iran, emoji otherwise); category
        // rows (flagCountry == null) keep the plain label.
        if (flagCountry != null) {
            CountryFlagLabel(
                country = flagCountry,
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = rowColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                flagWidth = 26.dp,
                modifier = Modifier.weight(1f)
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = rowColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Round 61, item 4 — Jason: the network search field and the category
 * chips (همه / کسب‌وکار / کلاسیک …) read faint in the glass modes
 * («جستجوی شبکه و دسته بندی ها … در حالت های شیشه ای کمرنگ هستند»).
 *
 * Root causes found on this screen (phone layout):
 * - The Persian category chips passed NO colours/border at all — the
 *   only FilterChips in the app without glassFilterChipColors(). Raw
 *   Material defaults in glass: transparent container (secondaryContainer
 *   is transparent in glass, Theme.kt round 11), onSurfaceVariant label,
 *   outlineVariant border (1.46–2.12:1 against the backdrop), and when
 *   selected no fill AND no border — just text/icon on the backdrop
 *   glow, where the label drops to ~3.3–3.8:1 over a bright pool in
 *   dark glass.
 * - The browse pills (علاقه‌مندی‌ها / فارسی / کشور / دسته‌بندی) did use
 *   glassFilterChipColors(), but at the 0.55 chrome floor with the same
 *   pale outlineVariant border and a variant label; in light glass the
 *   fill composites to within 1.03–1.08:1 of the backdrop, so the pill
 *   barely reads as a surface. In Neon the selected pill's fill was
 *   primary at 0.08 alpha — effectively transparent.
 * - The search field was transparent with an outline border that was
 *   explicitly Transparent when focused, and variant placeholder/icons
 *   sitting directly on the backdrop glow.
 *
 * Fix, local to this screen (shared glass tokens untouched, so no other
 * screen shifts): the whole control cluster — pills, category chips,
 * search field, picker filter field — shares one defined frosted fill,
 * the scheme surface floored at 0.68 alpha (the dialog floor value;
 * 32% of the backdrop still shows through, matte, no highlight layer).
 * Chip labels go full onSurface, unselected icons stay variant, and
 * selection is primary label + primary icon + a primary border at
 * 0.65 alpha (selected fill = unselected fill, round 11 — no highlight
 * fill; the Neon 0.08 wash is dropped here because it replaced the
 * fill with near-transparency). Unselected chip border is onSurface at
 * 0.35 (2.14–3.22:1, vs outlineVariant's 1.46–2.12:1) — a defined
 * matte edge, still neutral. The search field keeps its outline
 * unfocused border, gains the fill, full-strength icons, and a focused
 * border of onSurface at 0.60 instead of vanishing (neutral, so it
 * never clashes with the gold D-pad focus ring).
 *
 * DEFAULT returns exactly the previous colours/border in every helper
 * (Material chip defaults; search field with transparent focused
 * border), so DEFAULT renders byte-for-byte as before — checked: on
 * the opaque DEFAULT background the outline border is 4.44–5.91:1 and
 * placeholder/labels 9.11–14.86:1, already legible.
 *
 * Round 62 — Jason: those sections now read opaque, not glass
 * («این بخش ها در بخش تلویزیون در حالت های شیشه ای، شیشه ای نیستند»):
 * at the 0.68 floor only 32% of the backdrop showed through, so next
 * to the 0.36 channel cards the pills/search/chips were dark slabs.
 * The cluster fill drops to the shared control floor, 0.45 (55% of
 * the backdrop through — GlassSurfaces.kt GlassControlAlphaFloor,
 * where the contrast maths lives: onSurface labels ≥6.27:1 worst-case
 * over a glow pool). Everything that actually fixed the round-61
 * faintness stays: onSurface labels, defined matte border (unselected
 * alpha raised 0.35 -> 0.45 to compensate the lower fill, selected
 * primary 0.65 unchanged), selected fill = unselected fill, search
 * icons/text at full onSurface and a focused border that does not
 * vanish. Two search-field strengthenings at the lower fill: the
 * unfocused border moves from scheme.outline (1.01–1.16:1 against a
 * bright glow pool — effectively invisible there) to onSurface at
 * 0.45, matching the chip border; the placeholder moves from variant
 * (≥4.32:1 worst-case at 0.45) to onSurface at 0.80 alpha, still
 * visibly secondary to typed text. The picker filter field shares
 * these colours (same class, over the 0.68 dialog fill). DEFAULT is
 * untouched in every helper, exactly as round 61 left it.
 *
 * Round 75 (Worker B) — Live TV UI consistency audit: the cluster
 * colours above already match Discover; what drifted was geometry and
 * the non-chip controls. Chips take SmallCardShape for both shape and
 * focus ring (Discover tabs), search/filter fields take the 24dp
 * search-pill corners, dialogs take the shared DialogTitle, picker
 * rows SmallCardShape + primary/Check selection, retry buttons the
 * PillShape/16dp-icon pattern of Movies/Series/Home, loading the
 * ModernCircularProgressIndicator and empty states NoResultsMessage.
 * Channel cards, the 0.45 floor and DEFAULT colours are untouched.
 *
 * Round 76, items 4+5 (Worker C) — Jason: round 75 still was not
 * the rest of the app. The browse buttons are now Explore-style
 * filter pills, country/category open bottom sheets on phones, and
 * the search field is the main Search screen's filled field; the
 * 0.45 matte floor and the defined borders above are kept (see
 * LiveTvBrowseButtons). The chip colour/border wrappers are gone:
 * category chips call glassFilterChipColors()/glassControlChipBorder
 * directly, like every other chip.
 */
@Composable
private fun liveTvSearchFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    // SearchScreen's filled field, with the fill at the 0.45
    // control floor in glass (Search sits on the card floor) and
    // opaque surfaceVariant in DEFAULT, exactly like Search.
    val fill = if (LocalVisualStyle.current == VisualStyle.DEFAULT)
        scheme.surfaceVariant else glassControlColor()
    return TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        focusedTextColor = scheme.onSurface,
        unfocusedTextColor = scheme.onSurface,
        cursorColor = scheme.primary
    )
}
