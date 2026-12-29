package com.namaplay.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.EpisodeId
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.SeriesLinkSelection
import com.namaplay.app.data.model.Source
import com.namaplay.app.ui.series.SeasonsViewModel
import com.namaplay.app.utils.rememberEpisodeProbePrefetch
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.ui.graphics.vector.ImageVector
import com.namaplay.app.ui.theme.AppModalBottomSheet

// Round 25: the watch/download links no longer occupy a big inline
// block on the details screens. They live behind two actions above
// Genres (see WatchDownloadActionsRow) and open here, in a bottom
// sheet that reuses the EXISTING link UI unchanged — the same quality
// groups, sizes and per-link rows for movies, the same season/quality
// selectors and episode rows for series. Nothing is removed; only the
// place it is shown moved. The sheet follows the genre picker's
// conventions: 70% height cap, glass dialog colour, navigation-bar
// insets so the last row never sits under the system bar.

/** Which action opened the links sheet: it decides the sheet title
 * and what a row tap does (play, or download). */
enum class LinksSheetMode { Watch, Download }

/**
 * The two actions that sit directly under the header, above Genres.
 * Two labelled icon buttons rather than two bare icons: the icons
 * are the same ▶ / ⬇ Jason asked for, but a label and a 48dp target
 * make each action unambiguous at a glance. Play is the filled
 * primary action, Download the tonal secondary — the same pairing
 * the source dialog already uses.
 */
@Composable
fun WatchDownloadActionsRow(
    onWatchClick: () -> Unit,
    onDownloadClick: () -> Unit,
    watchLabel: String,
    downloadLabel: String,
    watchEnabled: Boolean = true,
    downloadEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Round 93: refined pair — 52dp, 18dp radius, the
        // primary action carries a soft shadow, labels semibold.
        Button(
            onClick = onWatchClick,
            enabled = watchEnabled,
            modifier = Modifier
                .weight(1f)
                .height(52.dp),
            shape = RoundedCornerShape(18.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 6.dp,
                pressedElevation = 2.dp,
                disabledElevation = 0.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                watchLabel, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        // Round 28: the old tonal Button used primaryContainer as its
        // fill — in glass styles Theme.kt forces primaryContainer to
        // Color.Transparent (round 11, no highlight fills), so on
        // device the button had no fill and no border at all: bare
        // text + icon over the backdrop, next to the solid lime Play
        // button. Now an OutlinedButton with a full-strength primary
        // 1dp border over the neutral floored glass fill — the same
        // treatment round 27 gave the two sheet buttons. The border
        // is full primary, not 0.7 alpha: primary is readableAccent,
        // i.e. >= 4.5:1 against the surface in every theme/mode, so
        // the frame stays visible in Neon Glass dark (bright lime
        // #B7FF03 on the dark navy glass fill) and light (the same
        // lime darkened by readableAccent to clear 4.5:1 on the pale
        // periwinkle fill) and in DEFAULT; the fill is neutral
        // surface, never primary-tinted, so the border can never
        // blend into it. Same 48dp height and 16dp shape as Play;
        // labels and the Play button are untouched. Disabled state
        // keeps the floored glass fill with onSurfaceVariant text.
        val downloadShape = RoundedCornerShape(18.dp)
        OutlinedButton(
            onClick = onDownloadClick,
            enabled = downloadEnabled,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .glassBorder(downloadShape),
            shape = downloadShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                contentColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                downloadLabel, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** The sheet header, same layout as the genre picker sheet: title + X. */
@Composable
private fun LinksSheetHeader(
    title: String, onClose: () -> Unit,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Round 39, bug 4: this is the title that remains in both
        // episode sheets, so it is capped at one ellipsised line —
        // even this short title must never run into the X button or
        // clip at the sheet edge at a large font scale.
        if (icon != null) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.close),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieLinksBottomSheet(
    movie: Movie,
    mode: LinksSheetMode,
    history: PlaybackRecord? = null,
    trailerHistory: PlaybackRecord? = null,
    // Movie cards show no film duration (header only); the
    // teaser card resolves its own inside the section.
    onSourceClick: (Source) -> Unit,
    onDownloadSources: (List<Source>) -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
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
            LinksSheetHeader(
                title = stringResource(
                    if (mode == LinksSheetMode.Watch) R.string.player_play
                    else R.string.movie_download_options
                ),
                onClose = onDismissRequest,
                icon = if (mode == LinksSheetMode.Watch) Icons.Default.PlayArrow
                    else Icons.Default.Download
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                // The full existing section, unchanged except the
                // sheet header already carries the title. In Watch
                // mode a row tap opens the source dialog (play /
                // download / copy, as before); in Download mode it
                // goes straight to the download options for that
                // source, and the "choose a link to download" action
                // (all sources) is shown.
                MovieLinksSection(
                    movie = movie,
                    onSourceClick = if (mode == LinksSheetMode.Watch) onSourceClick
                    else { source -> onDownloadSources(listOf(source)) },
                    onDownloadSources = onDownloadSources,
                    showTitle = false,
                    showDownloadAll = mode == LinksSheetMode.Download,
                    history = history,
                    trailerHistory = trailerHistory,
                    downloadOverlay = mode == LinksSheetMode.Download
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesLinksBottomSheet(
    series: Series,
    seasonsViewModel: SeasonsViewModel,
    selection: SeriesLinkSelection,
    selectedSeason: Season?,
    episodeRows: List<Episode>,
    episodeHistory: Map<EpisodeId, PlaybackRecord>,
    startedEpisodeIds: Set<EpisodeId>,
    mode: LinksSheetMode,
    onSeasonSelected: (Int) -> Unit,
    onQualitySelected: (String) -> Unit,
    onCopyLinks: (List<String>) -> Unit,
    onEpisodeClick: (Season, Episode) -> Unit,
    onDownloadClick: (Season, Episode) -> Unit,
    onRetry: () -> Unit,
    onDismissRequest: () -> Unit
) {
    // Pre-read the first rows' exact sizes/durations at
    // background priority, so scrolling lands on answers;
    // visible rows queue ahead of it (ProbePriority).
    rememberEpisodeProbePrefetch(episodeRows, selection.quality)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // Round 39, bug 4 made this sheet opaque: at the then 0.78 glass
    // alpha the details screen behind — poster, series title,
    // "IMDb ۷.۹" — showed through and collided with the sheet title
    // (screenshot 56485).
    // Round 48, item 2 — Jason explicitly reversed that: in the glass
    // modes the series play/download sheet must be glass like the
    // movie sheet above, not an opaque slab. It now uses the exact
    // same glassDialogColor() as MovieLinksBottomSheet (0.68 floor
    // since round 48 item 4, over the sheet scrim). Legibility: the
    // episode rows carry their own glass card fill over the sheet
    // (composite ≈0.80 effective), and the bold primary title sits on
    // the 0.68 fill over scrim-dimmed content (~7:1 for white text in
    // dark Glass worst case). Faint poster/title shapes showing
    // through is the glass look Jason asked for. DEFAULT is unchanged
    // (glassDialogColor returns its opaque surface there).
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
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
            LinksSheetHeader(
                title = stringResource(
                    if (mode == LinksSheetMode.Watch) R.string.play_episode
                    else R.string.download_episode
                ),
                onClose = onDismissRequest,
                icon = if (mode == LinksSheetMode.Watch) Icons.Default.PlayArrow
                    else Icons.Default.Download
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    // The existing header: season/quality selectors,
                    // copy-all, season download picker, and the
                    // loading / error / empty states.
                    SeriesEpisodeHeader(
                        seasons = seasonsViewModel.seasons,
                        isLoading = seasonsViewModel.isLoading,
                        errorMessage = seasonsViewModel.errorMessage,
                        selection = selection,
                        onRetry = onRetry,
                        onSeasonSelected = onSeasonSelected,
                        onQualitySelected = onQualitySelected,
                        onCopyLinks = onCopyLinks,
                        onDownloadClick = onDownloadClick,
                        posterUrl = series.image,
                        seriesId = series.id,
                        seriesTitle = series.title,
                        seriesFaTitle = series.faTitle,
                        mode = mode
                    )
                }
                if (selectedSeason != null && seasonsViewModel.loadedSeriesId == series.id &&
                    !seasonsViewModel.isLoading && seasonsViewModel.errorMessage == null) {
                    itemsIndexed(episodeRows,
                        key = { index, episode ->
                            "sheet-episode-${selectedSeason.id}-${episode.id}-$index"
                        }
                    ) { index, episode ->
                        val episodeId = EpisodeId(selectedSeason.id, episode.id)
                        SeriesEpisodeRow(
                            episode = episode,
                            // Series poster for the row
                            // thumbnail (the episode rows have
                            // no still of their own).
                            posterUrl = series.image,
                            focusKey = "sheet-episode-${selectedSeason.id}-${episode.id}-$index",
                            episodeIndex = index,
                            selectedQuality = selection.quality,
                            history = episodeHistory[episodeId],
                            legacyStarted = episodeId in startedEpisodeIds,
                            // The card-body tap follows the mode that
                            // opened the sheet; the row's own actions
                            // are mode-gated (Download mode: copy
                            // beside the outer poster, which is
                            // itself the download button; Watch
                            // mode: poster with play overlay only).
                            onPlay = { chosen ->
                                if (mode == LinksSheetMode.Download) onDownloadClick(selectedSeason, chosen)
                                else onEpisodeClick(selectedSeason, chosen)
                            },
                            onDownload = { chosen -> onDownloadClick(selectedSeason, chosen) },
                            onCopyLinks = onCopyLinks,
                            mode = mode
                        )
                    }
                }
            }
        }
    }
}
