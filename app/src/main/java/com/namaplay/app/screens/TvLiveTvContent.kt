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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.clipToBounds
import com.namaplay.app.components.LocalTvGridRow
import com.namaplay.app.components.LocalTvGridRowTracker
import com.namaplay.app.components.TvGridRowTracker
import com.namaplay.app.ui.theme.PillShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.CountryFlagLabel
import com.namaplay.app.components.NoResultsMessage
import com.namaplay.app.components.MainSectionHeader
import com.namaplay.app.components.TvRefreshButton
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.TvBrowseMode
import com.namaplay.app.data.model.favoriteKey
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.tv.LiveTvViewModel
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.SectionVisibilitySettings

/** A single TV scrolling grid for mode/category controls, search and channels. */
@Composable
internal fun TvLiveTvContent(
    viewModel: LiveTvViewModel, navController: NavController?, context: Context,
    onHelp: () -> Unit, onCountryPicker: () -> Unit, onCategoryPicker: () -> Unit
) {
    val state = rememberLazyGridState()
    val scrollSpace = rememberTvFocusScrollSpace()
    // Country/category group-titles arrive in English from iptv-org; display
    // them in the current app language (see IptvRepository.display*Name).
    val language = LanguageUtils.getSavedLanguage(context)
    // Round 72 (Worker A): same Live TV categories toggles as
    // the phone surface (main button / chips under the search);
    // clear-on-hide lives in LiveTvScreen, which owns the VM.
    remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
    val showCategoryButton = SectionVisibilitySettings.showLiveTvCategoryButton.value
    val showCategoryChips = SectionVisibilitySettings.showLiveTvCategoryChips.value
    val channels = viewModel.channels.distinctBy { it.favoriteKey }
    val columns = DeviceUtils.getGridColumns(context)
    val headerFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val tracker = remember { TvGridRowTracker(scope) }
    val pinnedHeader: @Composable () -> Unit = {
                MainSectionHeader(title = stringResource(R.string.live_tv),
                    logoFocusRequester = headerFocus,
                    navController = navController, titleIcon = Icons.Default.LiveTv,
                    actions = {
                        TvRefreshButton(onClick = viewModel::retry)
                        // Round 75 (Worker B): same muted help glyph as
                        // the phone/Discover header (variant, primary
                        // when focused, 24dp), not the default tint.
                        val helpInteractionSource = remember { MutableInteractionSource() }
                        val isHelpFocused by helpInteractionSource.collectIsFocusedAsState()
                        IconButton(onClick = onHelp,
                            interactionSource = helpInteractionSource,
                            modifier = Modifier.tvFocusItem("tv-help").size(48.dp)
                                .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = stringResource(R.string.tv_vpn_help_title),
                                tint = if (isHelpFocused) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp))
                        }
                    })
    }
    CompositionLocalProvider(LocalTvGridRowTracker provides tracker) {
    Column(Modifier.fillMaxSize()) {
    if (TV_PIN_HEADER) TvPinnedHeader { pinnedHeader() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.weight(1f).fillMaxSize().clipToBounds(), state = state,
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 32.dp, bottom = scrollSpace.bottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!TV_PIN_HEADER) item(key = "tv-pinned-header", span = { GridItemSpan(maxLineSpan) }) { pinnedHeader() }
        item(key = "tv-controls", span = { GridItemSpan(maxLineSpan) }) {
            // Round 76, items 4+5: the same browse pills / category
            // chips as the phone surface (LiveTvScreen), reorderable
            // from the remote via MENU / long-OK «انتقال به قبل/بعد»
            // like the filter pills. Country/category still open the
            // TV dialog picker (bottom sheets have no D-pad model).
            Column(Modifier.tvResetGridRowOnFocus()) {
                LiveTvBrowseButtons(
                    viewModel = viewModel,
                    language = language,
                    isTv = true,
                    showCategoryButton = showCategoryButton,
                    onCountryPicker = onCountryPicker,
                    onCategoryPicker = onCategoryPicker,
                    contentPadding = PaddingValues(0.dp),
                    itemModifier = {
                        Modifier.focusProperties {
                            if (TV_PIN_HEADER) up = headerFocus
                        }
                    }
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    TvSearchField(query = viewModel.searchQuery,
                        placeholder = stringResource(R.string.tv_search_hint),
                        modifier = Modifier.weight(1f),
                        onQueryChange = viewModel::updateSearchQuery, onSearch = {})
                    IconButton(onClick = { viewModel.updateSearchQuery("") },
                        modifier = Modifier.tvFocusItem("tv-search-clear")
                            .size(48.dp).tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Clear,
                            contentDescription = stringResource(R.string.search_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = if (viewModel.searchQuery.isEmpty()) 0.4f else 1f))
                    }
                }
                if (showCategoryChips &&
                    viewModel.browseMode == TvBrowseMode.PERSIAN &&
                    viewModel.persianCategories.isNotEmpty()) {
                    LiveTvCategoryChips(
                        viewModel = viewModel,
                        language = language,
                        isTv = true,
                        modifier = Modifier.padding(top = 8.dp),
                        contentPadding = PaddingValues(0.dp)
                    )
                }
            }
        }
        // Round 65, item 2: as phone — channels stay visible during
        // refresh / after a failed refresh, with an inline error.
        if (viewModel.errorMessage != null && channels.isNotEmpty()) {
            item(key = "tv-error-inline", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(viewModel.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = viewModel::retry, shape = PillShape,
                        modifier = Modifier.tvFocusItem("tv-retry")
                            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.tv_retry))
                    }
                }
            }
        }
        when {
            viewModel.isLoading && channels.isEmpty() -> item(key = "tv-loading", span = { GridItemSpan(maxLineSpan) }) {
                // Round 75: centred modern indicator + label, as phone.
                Column(Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    ModernCircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.tv_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            viewModel.errorMessage != null && channels.isEmpty() -> item(key = "tv-error",
                span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LiveTv, contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.tv_error),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text(viewModel.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = viewModel::retry, shape = PillShape,
                        modifier = Modifier.tvFocusItem("tv-retry")
                            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.tv_retry))
                    }
                }
            }
            channels.isEmpty() -> item(key = "tv-empty", span = { GridItemSpan(maxLineSpan) }) {
                // Round 75: message and action separated (was one
                // TextButton mashing both labels); favourites gets the
                // phone hint too. Same focus key and action as before.
                Column(Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (viewModel.browseMode == TvBrowseMode.FAVORITES) {
                        Icon(Icons.Outlined.StarBorder, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.tv_no_favorites),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.tv_no_favorites_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center)
                    } else {
                        NoResultsMessage(stringResource(R.string.tv_no_channels))
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = viewModel::selectPersianDefault, shape = PillShape,
                        modifier = Modifier.tvFocusItem("tv-empty-browse")
                            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)) {
                        CountryFlagLabel(country = "Iran",
                            text = stringResource(R.string.tv_persian))
                    }
                }
            }
            else -> itemsIndexed(channels, key = { _, channel -> channel.favoriteKey }) { index, channel ->
                CompositionLocalProvider(LocalTvGridRow provides index / columns) {
                Box(Modifier.tvPinFocusedRow(state, scrollSpace, index, columns,
                    headerItems = if (TV_PIN_HEADER) 1 else 2)) {
                    ChannelCard(channel = channel,
                        showCountryFlag = viewModel.browseMode == TvBrowseMode.COUNTRY,
                        isFavorite = viewModel.favoriteKeys.contains(channel.favoriteKey),
                        onToggleFavorite = { viewModel.toggleFavorite(channel) },
                        onClick = { VideoPlayerActivity.startLiveTv(context, channel.url,
                            channel.userAgent, channel.referer) })
                }
                }
            }
        }
    }
    }
    }
}
