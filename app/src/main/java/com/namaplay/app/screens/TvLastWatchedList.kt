package com.namaplay.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.ConsolidatedPlayback
import com.namaplay.app.data.model.PlaybackDeleteOrigin
import com.namaplay.app.data.model.PlaybackKey
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.splitHistorySections
import com.namaplay.app.navigation.LocalSidebarFocusRequester
import com.namaplay.app.navigation.tvFocusItem
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayCircle

// Round 79, item 7: rows are consolidated series cards, keyed by
// group so focus survives the representative episode changing.
private data class RemovedRow(val key: String, val index: Int)

// Round 80, item 2: a partly-watched series has one row in each
// section, so row/focus identity is section-qualified.
private fun rowKey(group: ConsolidatedPlayback, finished: Boolean): String =
    "history:${if (finished) "finished" else "unfinished"}:${group.groupKey}"

/** The TV history tab has one keyed scroll state, including the title and tab switcher. */
@Composable
internal fun TvLastWatchedList(
    modifier: Modifier,
    groups: List<ConsolidatedPlayback>,
    state: LazyListState,
    header: @Composable (FocusRequester) -> Unit,
    tabFocus: FocusRequester,
    emptyAction: () -> Unit,
    focusEmptyAfterClear: Boolean,
    onEmptyFocused: () -> Unit,
    onClear: () -> Unit,
    onRemove: (ConsolidatedPlayback, List<PlaybackKey>) -> Unit,
    onOpenDetails: (PlaybackRecord) -> Unit = {}
) {
    val context = LocalContext.current
    val records = groups
    // Round 80, items 2/5: same section split as the phone tab.
    val (unfinished, finished) = splitHistorySections(groups)
    val order = unfinished + finished
    val sidebar = LocalSidebarFocusRequester.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val clearFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }
    val emptyFocus = remember { FocusRequester() }
    val targetFocus = if (records.isEmpty()) emptyFocus else clearFocus
    val rowFocus = remember { mutableMapOf<String, Pair<FocusRequester, FocusRequester>>() }
    var removed by remember { mutableStateOf<RemovedRow?>(null) }
    var lastFocused by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(removed, records, focusEmptyAfterClear) {
        if (removed == null && !focusEmptyAfterClear) return@LaunchedEffect
        if (order.isEmpty()) {
            state.scrollToItem(2) // Header, Unfinished label, empty browse action.
            withFrameNanos { }
            try { emptyFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
            onEmptyFocused()
        } else {
            val removedIndex = removed?.index ?: 0
            val surviving = order.indices.firstOrNull { i ->
                rowKey(order[i], finished = i >= unfinished.size) == removed?.key
            } ?: -1
            val nextIndex = if (surviving >= 0) surviving else removedIndex.coerceIn(0, order.lastIndex)
            val next = order[nextIndex]
            // Header(0), clear(1), unfinished label(2), then the section cards.
            val unfinishedStart = 3
            val finishedStart = unfinishedStart + maxOf(1, unfinished.size) + 1
            val listIndex = if (nextIndex < unfinished.size) unfinishedStart + nextIndex
                else finishedStart + nextIndex - unfinished.size
            val nextKey = rowKey(next, finished = nextIndex >= unfinished.size)
            if (state.layoutInfo.visibleItemsInfo.none { it.key == nextKey }) {
                state.scrollToItem(listIndex)
            }
            repeat(4) {
                withFrameNanos { }
                val target = rowFocus[nextKey]?.first
                if (target != null) {
                    try {
                        target.requestFocus()
                        removed = null
                        onEmptyFocused()
                        return@LaunchedEffect
                    } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
                }
            }
            // Never strand the D-pad if a row was detached during a second reload.
            try { clearFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
        removed = null
    }

    // Refreshes after returning from the player should retain the focused row,
    // even if its updated watch progress moves it to another section.
    LaunchedEffect(records) {
        val key = lastFocused ?: return@LaunchedEffect
        if (removed != null) return@LaunchedEffect
        val index = order.indices.firstOrNull { i ->
            rowKey(order[i], finished = i >= unfinished.size) == key
        } ?: -1
        if (index < 0) return@LaunchedEffect
        val next = order[index]
        if (state.layoutInfo.visibleItemsInfo.none { it.key == key }) {
            val unfinishedStart = 3
            val finishedStart = unfinishedStart + maxOf(1, unfinished.size) + 1
            state.scrollToItem(if (index < unfinished.size) unfinishedStart + index
                else finishedStart + index - unfinished.size)
        }
        withFrameNanos { }
        try { rowFocus[key]?.first?.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
    }

    LazyColumn(
        state = state, modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "history-header") { header(targetFocus) }
        if (records.isNotEmpty()) {
            item(key = "history-clear") {
                // Small trash disc at the end of the row, like
                // the phone tab — no big clear button/row. It
                // only opens the confirmation dialog; onClear
                // and every focus modifier are as before.
                Box(Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd) {
                    IconButton(onClick = onClear,
                        modifier = Modifier.size(52.dp)
                            .background(
                                MaterialTheme.colorScheme.error
                                    .copy(alpha = 0.10f),
                                CircleShape
                            )
                            .focusRequester(clearFocus)
                            .focusProperties {
                                up = tabFocus
                                if (sidebar != null) {
                                    if (isRtl) right = sidebar
                                    else left = sidebar
                                }
                            }
                            .tvFocusItem("history-clear")
                            .tvBringIntoViewOnFocus()
                            .tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Delete,
                            contentDescription = stringResource(
                                R.string.history_clear_all),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        item(key = "history-unfinished-header") {
            HistorySectionHeading(stringResource(R.string.history_unfinished),
                Icons.Default.PlayCircle, unfinished.size)
        }
        if (unfinished.isEmpty()) {
            item(key = "history-unfinished-empty") {
                if (records.isEmpty()) {
                    // Round 74, item 7: the compact empty state
                    // above the browse action, in the SAME item so
                    // the focus/scroll indices above are unchanged.
                    Column {
                        HistoryEmptyState(Icons.Outlined.PlayCircle,
                            R.string.history_none_unfinished,
                            R.string.history_none_unfinished_hint)
                        Box(Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center) {
                            TextButton(onClick = emptyAction,
                                modifier = Modifier.focusRequester(emptyFocus)
                                    .focusProperties {
                                        up = tabFocus
                                        if (sidebar != null) {
                                            if (isRtl) right = sidebar else left = sidebar
                                        }
                                    }
                                    .tvFocusItem("history-empty")
                                    .tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Text(stringResource(R.string.browse_movies),
                                    modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                } else {
                    HistoryEmptyState(Icons.Outlined.PlayCircle,
                        R.string.history_none_unfinished,
                        R.string.history_none_unfinished_hint)
                }
            }
        }
        itemsIndexed(unfinished, key = { _, group -> rowKey(group, finished = false) }) { index, group ->
            val entry = group.representative
            val thisRowKey = rowKey(group, finished = false)
            val requester = remember(thisRowKey, index == 0) {
                if (index == 0) firstRowFocus else FocusRequester()
            }
            val removeRequester = remember(thisRowKey) { FocusRequester() }
            DisposableEffect(thisRowKey, requester, removeRequester) {
                rowFocus[thisRowKey] = requester to removeRequester
                onDispose { if (rowFocus[thisRowKey]?.first === requester) rowFocus.remove(thisRowKey) }
            }
            LastWatchedCard(entry, episodes = group.episodesSorted,
                finishedCount = group.finishedEpisodes.size,
                deleteOrigin = PlaybackDeleteOrigin.UNFINISHED,
                onPlay = { VideoPlayerActivity.startFromHistory(context, entry) },
                onRemove = { keys ->
                    removed = RemovedRow(thisRowKey, index)
                    onRemove(group, keys)
                },
                onOpenDetails = { onOpenDetails(entry) },
                modifier = Modifier.onFocusChanged { if (it.hasFocus) lastFocused = thisRowKey }
                    .focusProperties {
                        if (index == 0) up = clearFocus
                        if (sidebar != null) {
                            if (isRtl) right = sidebar else left = sidebar
                        }
                    },
                playFocus = requester, removeFocus = removeRequester)
        }
        item(key = "history-finished-header") {
            HistorySectionHeading(stringResource(R.string.history_finished),
                Icons.Default.CheckCircle, finished.size, Modifier.padding(top = 8.dp))
        }
        if (finished.isEmpty()) {
            item(key = "history-finished-empty") {
                HistoryEmptyState(Icons.Outlined.CheckCircle,
                    R.string.history_none_finished,
                    R.string.history_none_finished_hint)
            }
        }
        itemsIndexed(finished, key = { _, group -> rowKey(group, finished = true) }) { index, group ->
            val entry = group.finishedEntry ?: group.representative
            val orderIndex = unfinished.size + index
            val thisRowKey = rowKey(group, finished = true)
            val requester = remember(thisRowKey, orderIndex == 0) {
                if (orderIndex == 0) firstRowFocus else FocusRequester()
            }
            val removeRequester = remember(thisRowKey) { FocusRequester() }
            DisposableEffect(thisRowKey, requester, removeRequester) {
                rowFocus[thisRowKey] = requester to removeRequester
                onDispose { if (rowFocus[thisRowKey]?.first === requester) rowFocus.remove(thisRowKey) }
            }
            LastWatchedCard(entry, episodes = group.episodesSorted,
                finishedCount = group.finishedEpisodes.size,
                deleteOrigin = PlaybackDeleteOrigin.FINISHED,
                onPlay = { VideoPlayerActivity.startFromHistory(context, entry) },
                onRemove = { keys ->
                    removed = RemovedRow(thisRowKey, orderIndex)
                    onRemove(group, keys)
                },
                onOpenDetails = { onOpenDetails(entry) },
                modifier = Modifier.onFocusChanged { if (it.hasFocus) lastFocused = thisRowKey }
                    .focusProperties {
                        if (orderIndex == 0) up = clearFocus
                        if (sidebar != null) {
                            if (isRtl) right = sidebar else left = sidebar
                        }
                    },
                playFocus = requester, removeFocus = removeRequester)
        }
    }
}
