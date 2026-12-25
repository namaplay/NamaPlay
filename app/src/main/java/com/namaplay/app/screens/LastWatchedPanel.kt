package com.namaplay.app.screens

import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.GlassCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.CardTitleText
import com.namaplay.app.components.CwCardMetrics
import com.namaplay.app.components.CwPressTarget
import com.namaplay.app.components.onCwLongPress
import com.namaplay.app.components.ModernProgressBar
import com.namaplay.app.components.CardCountryLabel
import com.namaplay.app.components.goldFocus
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.PlaybackDeleteDialog
import com.namaplay.app.data.model.PlaybackDeleteOrigin
import com.namaplay.app.data.model.PlaybackKey
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.consolidatePlaybackHistory
import com.namaplay.app.data.model.splitHistorySections
import com.namaplay.app.data.model.playbackGroupKey
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.SeriesFollowTarget
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.formatTime
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.isMeaningful
import com.namaplay.app.utils.formatDisplayDateTime
import com.namaplay.app.utils.localizeDigits
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayCircle
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.DialogTitle
import com.namaplay.app.components.ScrollToTopButton

/** History deliberately does not share the Favorites playlist or its clear-all action. */
@Composable
fun LastWatchedPanel(
    modifier: Modifier = Modifier,
    tvListState: LazyListState? = null,
    tvHeader: (@Composable (FocusRequester) -> Unit)? = null,
    tvTabFocus: FocusRequester? = null,
    tvEmptyAction: (() -> Unit)? = null,
    phoneHeader: @Composable () -> Unit = {},
    // Round 121: All / Movies / Series filter from the
    // section header; filters the records shown here.
    typeFilter: FavoritesHeaderLogic.TypeFilter =
        FavoritesHeaderLogic.TypeFilter.ALL,
    // Round 121: hoisted by the section so this list's
    // scroll collapses the tabs + filter row like the
    // favourites lists do.
    phoneListState: LazyListState? = null,
    // Round 47, item 6: long-press (phone) / MENU or held OK (TV) on an
    // unfinished or finished entry offers نمایش جزئیات / View details.
    onOpenDetails: (PlaybackRecord) -> Unit = {}
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var records by remember { mutableStateOf(StorageUtils.loadPlaybackHistory(context)) }
    var showClearDialog by remember { mutableStateOf(false) }
    var focusEmptyAfterClear by remember { mutableStateOf(false) }

    // The player is a separate Activity: refresh when it closes, not just when this tab opens.
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) records = StorageUtils.loadPlaybackHistory(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { DialogTitle(stringResource(R.string.history_clear_title), Icons.Default.Delete, destructive = true) },
            text = { Text(stringResource(R.string.history_clear_message)) },
            confirmButton = {
                TextButton(modifier = Modifier.tvFocusBorder(CircleShape), onClick = {
                    StorageUtils.clearPlaybackHistory(context)
                    records = emptyList()
                    focusEmptyAfterClear = true
                    showClearDialog = false
                }) { Text(stringResource(R.string.clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Round 79, item 7: one card per series per section.
    // Round 80, items 2/5: consolidation is on read only — every
    // episode record stays in storage (see PlaybackConsolidation)
    // — and the split is per-episode state, not the single
    // representative: a series with an unfinished episode sits in
    // ناتمام (resume card) AND, when it also has finished
    // episodes, in تمام‌شده (finished card), so finished episodes
    // never vanish behind an unfinished one.
    val consolidated = consolidatePlaybackHistory(
        records.filter {
            FavoritesHeaderLogic.typeMatches(typeFilter, it.type)
        }
    )
    val (unfinished, finished) = splitHistorySections(consolidated)
    if (tvHeader != null && tvListState != null && tvTabFocus != null && tvEmptyAction != null) {
        TvLastWatchedList(
            modifier = modifier, groups = consolidated, state = tvListState,
            header = tvHeader, tabFocus = tvTabFocus, emptyAction = tvEmptyAction,
            focusEmptyAfterClear = focusEmptyAfterClear,
            onEmptyFocused = { focusEmptyAfterClear = false },
            onClear = { showClearDialog = true },
            onRemove = { _, keys ->
                // Round 80, item 1: exactly the episodes the user
                // ticked in the delete dialog; the rest stay.
                StorageUtils.removePlaybackGroup(context, keys)
                records = StorageUtils.loadPlaybackHistory(context)
            },
            onOpenDetails = onOpenDetails
        )
        return
    }
    // Round 65 (item 3): the phone header is PINNED above the
    // list, at the identical position as in the playlists view.
    // It used to be the first LazyColumn item inside the list's
    // 16dp content padding, so the header pill (which pads
    // itself 16dp) sat at a double 32dp inset and 8dp lower
    // than in the playlists view, and scrolled away with the
    // history — toggling علاقه‌مندی‌ها/آخرین تماشاها made the
    // header jump inwards and down. Now only the records scroll.
    // Round 77, item 2: hoisted for the scroll-to-top disc
    // overlay (phone path only; the TV list returned above).
    val ownListState = rememberLazyListState()
    val listState = phoneListState ?: ownListState
    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        phoneHeader()
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // Round 23 — bottom clearance for the floating pill, inside the
            // scroll content (the MainActivity viewport clip that made the
            // footer band is gone). The history view is hosted by Favorites,
            // a bar screen; on TV the local is false and nothing is added.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                bottom = 8.dp + bottomBarClearance()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (records.isNotEmpty()) {
            item {
                // Round 74, item 4: clear-all as a destructive pill;
                // same action, same place as before.
                HistoryClearAllButton(onClick = { showClearDialog = true },
                    modifier = Modifier.tvFocusItem("history-clear").tvFocusBorder(CircleShape))
            }
        }
        item {
            HistorySectionHeading(stringResource(R.string.history_unfinished),
                Icons.Default.PlayCircle, unfinished.size)
        }
        if (unfinished.isEmpty()) {
            item {
                HistoryEmptyState(Icons.Outlined.PlayCircle,
                    R.string.history_none_unfinished,
                    R.string.history_none_unfinished_hint)
            }
        }
        items(unfinished, key = { "unfinished-" + it.groupKey }) { group ->
            val entry = group.representative
            LastWatchedCard(entry, episodes = group.episodesSorted,
                finishedCount = group.finishedEpisodes.size,
                deleteOrigin = PlaybackDeleteOrigin.UNFINISHED,
                onPlay = { VideoPlayerActivity.startFromHistory(context, entry) },
                onRemove = { keys ->
                    StorageUtils.removePlaybackGroup(context, keys)
                    records = StorageUtils.loadPlaybackHistory(context)
                },
                onOpenDetails = { onOpenDetails(entry) })
        }
        item {
            HistorySectionHeading(stringResource(R.string.history_finished),
                Icons.Default.CheckCircle, finished.size, Modifier.padding(top = 4.dp))
        }
        if (finished.isEmpty()) {
            item {
                HistoryEmptyState(Icons.Outlined.CheckCircle,
                    R.string.history_none_finished,
                    R.string.history_none_finished_hint)
            }
        }
        items(finished, key = { "finished-" + it.groupKey }) { group ->
            // The finished card shows/replays the most recently
            // finished episode, even when the series also has an
            // unfinished resume card above.
            val entry = group.finishedEntry ?: group.representative
            LastWatchedCard(entry, episodes = group.episodesSorted,
                finishedCount = group.finishedEpisodes.size,
                deleteOrigin = PlaybackDeleteOrigin.FINISHED,
                onPlay = { VideoPlayerActivity.startFromHistory(context, entry) },
                onRemove = { keys ->
                    StorageUtils.removePlaybackGroup(context, keys)
                    records = StorageUtils.loadPlaybackHistory(context)
                },
                onOpenDetails = { onOpenDetails(entry) })
        }
        }
    }
    ScrollToTopButton(listState)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LastWatchedCard(
    entry: PlaybackRecord, onPlay: () -> Unit,
    // Round 80, item 1: the keys the user ticked in the delete
    // dialog (all of them = the old whole-series removal).
    onRemove: (List<PlaybackKey>) -> Unit,
    // Round 80, items 1/2: every episode behind this consolidated
    // card in season/episode order (delete-choice list), and how
    // many of them are finished (the «N قسمت تمام‌شده» line).
    episodes: List<PlaybackRecord> = listOf(entry),
    finishedCount: Int = if (entry.isFinished) 1 else 0,
    // Round 82, item 8: section this card sits in; the delete
    // dialog preselects that section's state only.
    deleteOrigin: PlaybackDeleteOrigin = PlaybackDeleteOrigin.UNFINISHED,
    modifier: Modifier = Modifier,
    playFocus: FocusRequester? = null,
    removeFocus: FocusRequester? = null,
    onOpenDetails: () -> Unit = {}
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    // Round 70, item 2 — Advanced country-display choice (see below).
    remember(context) { CardDisplaySettings.ensureLoaded(context) }
    val countryDisplay = CardDisplaySettings.countryDisplay.value
    val playInteraction = remember { MutableInteractionSource() }
    val playFocused by playInteraction.collectIsFocusedAsState()
    val removeInteraction = remember { MutableInteractionSource() }
    val removeFocused by removeInteraction.collectIsFocusedAsState()
    // Round 47, item 6 — long-press menu (نمایش جزئیات / View details +
    // the existing remove). Round 79, item 6: ONLY the ادامهٔ پخش /
    // پخش دوباره pill plays — tapping the poster opens details
    // (round 80), title/body tap does nothing. Gesture audit: the
    // card body carries one detectTapGestures with ONLY onLongPress
    // (menu), no tap action, no ripple, no clickable semantics; the
    // pill is the single combinedClickable (tap = resume/replay) and
    // the delete IconButton stays nested in its corner.
    // Round 81, item 1: long-press ON THE PILL is a deliberate
    // no-op — consumed, no menu, no fall-through to the card body
    // (see ContinueWatchingCardDesign.kt). The menu stays on
    // card/poster long-press. TV: focus lands on the pill, OK
    // plays, MENU opens the menu; a held OK on the pill is the
    // same no-op, its key-up swallowed so it never plays either.
    var menuOpen by remember(entry.key) { mutableStateOf(false) }
    // Round 74, item 6: single-item delete (trash button + long-press
    // menu) asks first, like clear-all above and the Home CW card
    // already did. Cancel = no change.
    var confirmRemove by remember(entry.key) { mutableStateOf(false) }
    var consumedLongPress by remember(entry.key) { mutableStateOf(false) }
    var restoreAfterMenu by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(context)
    // Round 49 (item 4): follow toggle for the menu item below, hoisted
    // to card level so its permission launcher outlives the menu.
    val followToggle = rememberSeriesFollowToggle()
    LaunchedEffect(menuOpen, restoreAfterMenu) {
        if (!menuOpen && restoreAfterMenu && playFocus != null) {
            withFrameNanos { }
            try { playFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            restoreAfterMenu = false
        }
    }
    if (confirmRemove) {
        // Round 80, item 1: per-episode delete choice for a series
        // with several episodes; movie / single episode keeps the
        // simple confirm. Shared with the Home CW card.
        PlaybackDeleteDialog(
            title = stringResource(R.string.history_remove),
            icon = Icons.Default.Delete,
            displayTitle = TitleLanguage.displayTitle(
                TitleLanguage.usePersianTitles(), entry.title, entry.faTitle
            ),
            episodes = episodes,
            origin = deleteOrigin,
            simpleConfirmText = stringResource(
                R.string.history_remove_confirm,
                TitleLanguage.displayTitle(
                    TitleLanguage.usePersianTitles(), entry.title, entry.faTitle
                )
            ),
            onDismiss = { confirmRemove = false },
            onConfirm = { keys ->
                confirmRemove = false
                onRemove(keys)
            }
        )
    }
    Box(modifier = Modifier.fillMaxWidth()) {
    Card(
        onClick = null,
        // Round 79, item 6: the card body never plays. Phone keeps
        // only the long-press menu (no tap, no ripple); on TV the
        // body is not a focus stop at all — the pill below is.
        modifier = Modifier.fillMaxWidth()
            .then(
                if (!isTv) Modifier.pointerInput(entry.key) {
                    detectTapGestures(onLongPress = {
                        menuOpen = true; restoreAfterMenu = true
                    })
                } else Modifier
            ),
        colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
        // Round 74, item 4: the app's large-card radius (16dp,
        // same as the poster cards) instead of the old 12dp.
        shape = LargeCardShape
    ) {
        Column(Modifier.fillMaxWidth().padding(CwCardMetrics.historyCardPadding)) {
            // Round 74, item 4 — modernised row: a real 2:3 poster
            // with rounded corners, a placeholder disc when the
            // record has no image so the text column never shifts,
            // SemiBold title, and the quality as a small pill beside
            // the country instead of stacked plain lines. Every
            // field the card showed before is still shown.
            // Round 81, items 2/7: the same card, compact — 54×81
            // poster (was 60×90), 10dp padding, tighter gaps, the
            // title taking only its own lines, and the
            // finished-episodes count as a meta-row chip instead of
            // a line of its own. Surface stays glassFill (matte
            // glass; opaque surfaceVariant in DEFAULT).
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.size(width = CwCardMetrics.historyPosterWidth, height = CwCardMetrics.historyPosterHeight)
                        .clip(RoundedCornerShape(CwCardMetrics.historyPosterRadius))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                        // Round 80, item 4: poster tap opens details
                        // (the standard tap target on every CW card);
                        // long-press still opens the menu, the rest
                        // of the card body stays a no-op tap. TV has
                        // no pointer: details stays in the MENU menu.
                        .then(
                            if (!isTv) Modifier.pointerInput(entry.key) {
                                detectTapGestures(
                                    onTap = { onOpenDetails() },
                                    onLongPress = {
                                        menuOpen = true; restoreAfterMenu = true
                                    }
                                )
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (entry.image.isNotBlank()) {
                        AsyncImage(
                            model = entry.image, contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.PlayCircle, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Round 78, items 2 + 6: script-direction title
                    // showing two lines before ellipsis (was one
                    // line, start clipped for a Persian title in
                    // English UI). See CardTitleText.kt.
                    // Round 81, item 2: no two-line reserve here —
                    // this is a full-width list, not a uniform row,
                    // and reserving a second line under every
                    // one-line title was pure height. The title
                    // still shows two lines when it has them; the
                    // poster drives the row height either way.
                    CardTitleText(
                        TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), entry.title, entry.faTitle),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2)
                    if (entry.type == "series") {
                        // Round 36: a season/episode title that is the
                        // literal "null" (a JSON null through optString,
                        // see isMeaningful) is no title — it is dropped
                        // like a blank one, never shown as "null".
                        // Round 81, item 2: no empty line when the
                        // record carries no season/episode title —
                        // a blank Text still reserved its height.
                        val episodeLine = listOfNotNull(entry.seasonTitle, entry.episodeTitle)
                            .filter { it.isMeaningful() }.joinToString(" · ")
                        if (episodeLine.isNotBlank()) {
                            Text(episodeLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Quality pill + production country (flag +
                    // name, round 69 item 3) on one meta row; old
                    // records without either show no row at all.
                    // Round 70, item 2: the country follows the
                    // Advanced country-display choice like every
                    // other card, and its weight bounds it to this
                    // column so a long name ellipsises instead of
                    // reaching the delete button (item 1).
                    val showCountry = entry.countries.isNotEmpty() &&
                        countryDisplay != CardCountryDisplay.NONE
                    // Round 80, item 2 + round 81, item 2: finished
                    // episodes of a partly-watched series are named
                    // on the card («۲ قسمت تمام‌شده»), now as a chip
                    // in this meta row instead of a line of its own.
                    val showFinishedCount = entry.type == "series" &&
                        finishedCount > 0 && episodes.size > 1
                    if (entry.quality.isMeaningful() || showCountry || showFinishedCount) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (entry.quality.isMeaningful()) {
                                Text(formatQuality(entry.quality, LanguageUtils.getSavedLanguage(context)),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            if (showFinishedCount) {
                                Text(
                                    stringResource(
                                        R.string.history_finished_episodes_count,
                                        finishedCount.toString()
                                    ).localizeDigits(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            if (showCountry) {
                                CardCountryLabel(
                                    countries = entry.countries,
                                    language = language,
                                    style = MaterialTheme.typography.bodySmall,
                                    display = countryDisplay,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                // Round 74, item 4: the bare white trash becomes a
                // matte disc like the favourites toolbar discs.
                // Wiring is untouched — same onRemove, same focus
                // requester/interaction; only the surface changed.
                // minimumInteractiveComponentSize off (round 66,
                // item 3 pattern) so the disc is exactly its size
                // (38dp since round 81, item 2).
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified
                ) {
                    IconButton(
                        // Round 74, item 6: confirm before deleting.
                        onClick = { confirmRemove = true },
                        interactionSource = removeInteraction,
                        modifier = (if (removeFocus != null) Modifier.focusRequester(removeFocus)
                            else Modifier).tvFocusItem("history-remove-${entry.key}")
                            .size(CwCardMetrics.historyTrashDisc).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                            .tvBringIntoViewOnFocus()
                            .settingsFocusBorder(removeFocused, CircleShape)
                    ) {
                        Icon(Icons.Default.Delete,
                            contentDescription = stringResource(R.string.history_remove),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp))
                    }
                }
            }
            if (entry.durationMs > 0L) {
                Spacer(Modifier.height(8.dp))
                ModernProgressBar(progress = entry.progress, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.history_progress, (entry.progress * 100).toInt())
                        .localizeDigits(language),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.history_remaining, formatTime(entry.remainingMs))
                        .localizeDigits(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (entry.positionMs > 0L) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.history_position, formatTime(entry.positionMs))
                    .localizeDigits(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Round 74, item 4: ادامهٔ پخش / پخش دوباره as a
                // primary pill. Round 79, item 6: the pill IS the
                // play button — the only tap target that plays.
                // Round 81, items 1/7: long-press on the pill is a
                // no-op on phone and a held OK is the same no-op
                // on TV (key-up swallowed, never plays, no menu);
                // the TV MENU key and card/poster long-press still
                // open the menu. Matte primary wash + defined
                // primary edge, one step tighter. Finished entries
                // get the replay glyph instead of play.
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = (if (playFocus != null) modifier.focusRequester(playFocus) else modifier)
                        .tvFocusItem("history-play-${playbackGroupKey(entry)}")
                        .tvBringIntoViewOnFocus()
                        .goldFocus(playFocused, CircleShape, thin = playFocus != null)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            CircleShape
                        )
                        .then(
                            if (isTv) {
                                Modifier.onPreviewKeyEvent { event ->
                                    if (!playFocused) return@onPreviewKeyEvent false
                                    val code = event.nativeKeyEvent.keyCode
                                    val isOk = code == KeyEvent.KEYCODE_DPAD_CENTER ||
                                        code == KeyEvent.KEYCODE_ENTER
                                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                                        isOk && consumedLongPress
                                    ) {
                                        consumedLongPress = false
                                        return@onPreviewKeyEvent true // Never play after a held OK on the pill.
                                    }
                                    when {
                                        code == KeyEvent.KEYCODE_MENU -> {
                                            if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                                menuOpen = true
                                                restoreAfterMenu = true
                                            }
                                            true
                                        }
                                        isOk -> {
                                            if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                                event.nativeKeyEvent.repeatCount > 0
                                            ) {
                                                // Round 81, item 1: held OK
                                                // on the play pill is a
                                                // no-op (no menu); only
                                                // its key-up is swallowed
                                                // so it cannot play.
                                                consumedLongPress = true
                                                onCwLongPress(CwPressTarget.PLAY_BUTTON) {
                                                    menuOpen = true
                                                    restoreAfterMenu = true
                                                }
                                                true
                                            } else false
                                        }
                                        else -> false
                                    }
                                }
                            } else Modifier
                        )
                        .combinedClickable(
                            interactionSource = playInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = stringResource(
                                if (entry.isFinished) R.string.history_replay
                                else R.string.history_resume
                            ),
                            onClick = onPlay,
                            // Round 81, item 1: deliberate no-op,
                            // consumed so the card body's long-press
                            // menu cannot fire through the pill.
                            onLongClick = {
                                onCwLongPress(CwPressTarget.PLAY_BUTTON) {
                                    menuOpen = true
                                    restoreAfterMenu = true
                                }
                            }
                        )
                        .padding(
                            horizontal = 12.dp,
                            vertical = CwCardMetrics.historyPlayPillVerticalPadding
                        )) {
                    Icon(if (entry.isFinished) Icons.Default.Replay else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(stringResource(if (entry.isFinished) R.string.history_replay else R.string.history_resume),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Spacer(Modifier.weight(1f))
                // Round 56, item 3: the app language picks the calendar —
                // Jalali + Persian digits in fa («۱۴۰۵/۰۹/۲۲ · ۶:۴۵ ب.ظ.»),
                // Gregorian in en. The device 12/24-hour preference is
                // kept. (Before: device-locale Gregorian DateFormat with
                // only the digits localised.) This card is shared by the
                // phone history tab and TvLastWatchedList, so TV matches.
                Text(formatDisplayDateTime(
                    entry.updatedAt, language,
                    android.text.format.DateFormat.is24HourFormat(context)
                ), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    GlassDropdownMenu(
        expanded = menuOpen,
        onDismissRequest = { menuOpen = false }
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.history_view_details)) },
            leadingIcon = { MenuActionIcon(Icons.Default.Info) },
            modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
            onClick = {
                menuOpen = false
                restoreAfterMenu = false
                onOpenDetails()
            }
        )
        // Round 49 (item 4): follow/unfollow, series entries only
        // (null target for movies; renders nothing on TV). Details
        // stays first, remove stays last.
        SeriesFollowTarget.fromPlayback(entry)?.let { target ->
            FollowSeriesMenuItem(
                target = target,
                toggle = followToggle,
                onDone = {
                    menuOpen = false
                    restoreAfterMenu = false
                },
                modifier = Modifier.tvFocusBorder()
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.history_remove)) },
            leadingIcon = { MenuActionIcon(Icons.Default.Delete, destructive = true) },
            modifier = Modifier.tvFocusBorder(),
            onClick = {
                menuOpen = false
                restoreAfterMenu = false
                confirmRemove = true
            }
        )
    }
    }
}


/**
 * Round 74, item 4 — section heading with a count pill («ناتمام ۳»),
 * shared by the phone tab and the TV list so both read the same.
 * The pill only appears when the section has entries; an empty
 * section's empty state already says there are none. Digits follow
 * the app language (Persian digits in fa).
 */
@Composable
internal fun HistorySectionHeading(
    text: String,
    icon: ImageVector,
    count: Int,
    modifier: Modifier = Modifier
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        SectionHeading(text, icon)
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(count.toString().localizeDigits(language),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp))
        }
    }
}

/**
 * Round 74, item 4 — clear-all as a destructive pill instead of a
 * bare text button. Presentation only: callers pass the exact same
 * onClick and focus modifiers as before.
 */
@Composable
internal fun HistoryClearAllButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick,
        modifier = Modifier.clip(CircleShape)
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f))
            .then(modifier)) {
        Icon(Icons.Default.Delete, contentDescription = null,
            tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.history_clear_all),
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Round 74, item 7 — compact empty state for one history section,
 * in the Favourites empty-state language (round 59, item 4): a
 * matte glass disc with an outline icon, a clear title and one
 * short hint, centred. Smaller than the Favourites version
 * because both sections share one scrolling page and content
 * keeps most of it. glassFill/glassChrome keep it matte glass in
 * the glass modes and opaque in DEFAULT.
 * Round 81, item 2: tighter still (48dp disc, 10dp vertical
 * padding, bodySmall hint) — with one unfinished card above it,
 * the empty تمام‌شده state stretched behind the floating bottom
 * bar instead of ending on the page.
 */
@Composable
internal fun HistoryEmptyState(icon: ImageVector, titleRes: Int, hintRes: Int) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = CwCardMetrics.emptyVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(CwCardMetrics.emptyDisc)
                .background(
                    glassFill(MaterialTheme.colorScheme.surfaceVariant),
                    CircleShape
                )
                .glassChrome(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(CwCardMetrics.emptyIcon))
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
    }
}
