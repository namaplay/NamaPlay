package com.namaplay.app.screens

import com.namaplay.app.utils.cachedRegex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.components.ModernProgressBar
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.MediaCopyAllButton
import com.namaplay.app.components.MediaLinkSelector
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.MediaSourceSelection
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.SeriesLinkSelection
import com.namaplay.app.data.model.SeriesLinkSelector
import com.namaplay.app.data.model.Source
import com.namaplay.app.downloads.DownloadCatalogueRef
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.downloads.MEDIA_TYPE_SERIES
import com.namaplay.app.downloads.SeasonBatchOutcome
import com.namaplay.app.downloads.SeasonBatchResult
import com.namaplay.app.downloads.episodeDownloadTitle
import com.namaplay.app.downloads.planSeasonBatch
import com.namaplay.app.downloads.runSeasonBatch
import com.namaplay.app.downloads.seasonBatchQueuedPlans
import com.namaplay.app.downloads.seasonBatchAlreadyDownloaded
import com.namaplay.app.downloads.seasonBatchSizeSummary
import com.namaplay.app.formatTime
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.formatLocalizedSizeText
import com.namaplay.app.utils.joinBidiMetadataSegments
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.formatSourceQualityLabel
import com.namaplay.app.utils.isNullLiteral
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.EpisodeDurationProbe
import com.namaplay.app.utils.formatEpisodeDurationMs
import com.namaplay.app.utils.rememberEpisodeDurationMs
import com.namaplay.app.utils.resolveDurationText
import com.namaplay.app.utils.SourceSizeProbe
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.sharedSourceFormat
import com.namaplay.app.utils.shouldProbeExactSize
import com.namaplay.app.utils.rememberEpisodeProbePrefetch
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.components.DialogTitle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The selector header is one lazy-list item; episodes below it are independent lazy rows. */
/**
 * An episode size for display: Persian digits, decimal
 * separator and unit in FA («۳۸۲٫۷ مگابایت», «≈۶۲۷
 * مگابایت», ranges likewise — CacheUtils alone left the
 * Latin «MB» Jason flagged), clean Latin in EN.
 */
internal fun episodeSizeText(sizeText: String?, language: String): String? =
    // No embedding here: every line that shows this size
    // joins its segments through joinBidiMetadataSegments,
    // whose isolates keep «۵۶۵ مگابایت» / "565 MB" intact
    // beside a Latin format in either language.
    formatLocalizedSizeText(sizeText, language)

/**
 * Round 36 — a season title for display. A title that is the literal
 * "null" (a JSON null through optString, see isNullLiteral) shows the
 * parser's own missing-title text: the same "Unknown Season"
 * SeasonsRepository uses when the key is absent. Any other title —
 * including a blank one — is shown exactly as before.
 */
private fun seasonDisplayTitle(title: String): String =
    title.takeIf { !it.isNullLiteral() }
        // «فصل اول(زیرنویس چسبیده)» -> «فصل اول (زیرنویس
        // چسبیده)»: a parenthesis glued to the word before
        // it gets its separating space (display only).
        ?.replace("(", " (")
        ?.replace("( ", "(")
        ?.replace("  (", " (")
        ?: "Unknown Season"

/**
 * Download-picker subtitle: the season/track title, with
 * the selected quality appended when the title does not
 * already name it («فصل اول» + «۷۲۰» -> «فصل اول · ۷۲۰»;
 * «فصل اول ۷۲۰ زیرنویس» stays as-is). The presence check
 * compares digit scripts alike (۷۲۰ = 720) and, for a
 * quality label carrying a number («(سرور سریع) · ۷۲۰»),
 * that number is what must already be named.
 */
internal fun seasonPickerSubtitle(
    seasonTitle: String?,
    qualityLabel: String?
): String? {
    val title = seasonTitle?.trim()?.takeIf { it.isNotEmpty() }
    val quality = qualityLabel?.trim()?.takeIf { it.isNotEmpty() }
    if (title == null) return quality
    if (quality == null) return title
    fun latinDigits(text: String): String = buildString {
        for (ch in text) {
            append(
                when (ch) {
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch
                }
            )
        }
    }
    val titleLatin = latinDigits(title)
    val qualityNumber = latinDigits(quality)
        .filter { it.isDigit() }
    val alreadyNamed = if (qualityNumber.isNotEmpty()) {
        titleLatin.filter { it.isDigit() }
            .contains(qualityNumber)
    } else {
        title.contains(quality, ignoreCase = true)
    }
    return if (alreadyNamed) title else "$title · $quality"
}

@Composable
fun SeriesEpisodeHeader(
    seasons: List<Season>, isLoading: Boolean, errorMessage: String?,
    selection: SeriesLinkSelection,
    onRetry: () -> Unit, onSeasonSelected: (Int) -> Unit,
    onQualitySelected: (String) -> Unit, onCopyLinks: (List<String>) -> Unit,
    onDownloadClick: (Season, Episode) -> Unit,
    /** Series poster for the download picker's thumbnails. */
    posterUrl: String? = null,
    /** Series identity for batch-download titles/refs. */
    seriesId: Int = 0,
    seriesTitle: String = "",
    seriesFaTitle: String? = null,
    /**
     * Round 34: which sheet mode opened this header (null = the TV
     * inline list, which keeps everything as today). In Watch mode
     * the season download action is hidden — the play-mode sheet is
     * play-only; in Download mode (and null) it stays.
     */
    mode: LinksSheetMode? = null
) {
    val headerContext = LocalContext.current
    val headerLanguage = LanguageUtils.getSavedLanguage(headerContext)
    val batchScope = rememberCoroutineScope()
    var batchResult by remember { mutableStateOf<SeasonBatchResult?>(null) }
    var batchRunning by remember { mutableStateOf(false) }
    val downloadItems by DownloadManager.items.collectAsState()
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        val links = remember(seasons, selection) { SeriesLinkSelector.links(seasons, selection) }
        val copyableLinks = remember(seasons, selection) {
            SeriesLinkSelector.copyAllLinks(seasons, selection)
        }
        // Round 39, bug 4: the long title below used to render here in
        // BOTH sheets as well as inline on TV — "کیفیت‌ها و لینک‌های
        // تماشا / دانلود" (episode_links_title) at titleLarge, with no
        // maxLines/overflow, so in FA it ran to the sheet's left edge
        // and clipped (screenshots 56482 / 56485). It is also a
        // duplicate inside a sheet: LinksSheetHeader already carries
        // the short mode title (پخش قسمت / دانلود قسمت). So in sheet
        // modes (mode != null) the inner title is not rendered at all
        // — the sheet header IS the short mode-specific title — and
        // only the TV inline list (mode null, no sheet header) keeps
        // the full title, now capped at one ellipsised line so it can
        // never overflow at any language or font scale.
        if (mode == null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.episode_links_title),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            isLoading -> Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.loading_seasons),
                    color = MaterialTheme.colorScheme.onBackground)
            }
            errorMessage != null -> Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.failed_load_seasons), color = MaterialTheme.colorScheme.error)
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                Button(onClick = onRetry, interactionSource = interaction,
                    modifier = Modifier.tvFocusItem("series-episodes-retry")
                        .settingsFocusBorder(focused, CircleShape).padding(top = 8.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null,
                        modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.retry))
                }
            }
            seasons.isEmpty() -> Text(stringResource(R.string.no_seasons_available),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp))
            else -> {
                val season = seasons.firstOrNull { it.id == selection.seasonId } ?: seasons.first()
                val qualities = remember(season) { SeriesLinkSelector.qualities(season) }
                val downloadable = remember(season, selection.quality) {
                    SeriesLinkSelector.downloadableEpisodes(season, selection.quality)
                }
                var showDownloads by remember(season.id, selection.quality) { mutableStateOf(false) }
                // Batch identity + already-downloaded check,
                // shared by the button subline and the
                // confirmation so both count/total only the
                // episodes that will actually be queued.
                val rawSeriesTitle = TitleLanguage.rawTitle(
                    TitleLanguage.isPersianTitlesEnabled(
                        headerContext
                    ),
                    seriesTitle, seriesFaTitle
                )
                fun batchPlanTitle(episode: Episode) =
                    episodeDownloadTitle(
                        rawSeriesTitle, season.title,
                        episode.title
                    )
                fun batchPlanRef(episode: Episode) =
                    DownloadCatalogueRef(
                        mediaType = MEDIA_TYPE_SERIES,
                        contentId = seriesId,
                        seasonId = season.id,
                        episodeId = episode.id,
                        title = seriesTitle,
                        faTitle = seriesFaTitle,
                        seasonTitle = season.title,
                        episodeTitle = episode.title
                    )
                val isBatchSkipped: (Episode, Source) -> Boolean =
                    { episode, source ->
                        seasonBatchAlreadyDownloaded(
                            downloadItems,
                            batchPlanTitle(episode),
                            source.quality,
                            batchPlanRef(episode)
                        )
                    }
                SeriesLinkControls(
                    seasons = seasons, selectedSeason = season, selectedQuality = selection.quality,
                    qualities = qualities, downloadable = downloadable,
                    copyableLinks = copyableLinks, onCopyLinks = onCopyLinks,
                    onSeasonSelected = onSeasonSelected, onQualitySelected = onQualitySelected,
                    // The selected-season button opens the
                    // batch confirmation (count, exact or
                    // partial/unknown total, skipped) — it
                    // really queues every episode in NamaPlay
                    // on confirm, never an external manager.
                    onDownloadClick = { showDownloads = true },
                    isBatchSkipped = isBatchSkipped,
                    mode = mode
                )
                if (season.episodes.isEmpty()) {
                    Text(stringResource(R.string.no_episodes_available),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp))
                } else if (links.isEmpty()) {
                    Text(stringResource(R.string.no_episode_links),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                if (showDownloads) {
                    // Batch plan + honest summary for the
                    // confirmation: exact total only when
                    // every chosen link's exact size is
                    // already known, partial subtotal with
                    // its count otherwise, unknown stated
                    // plainly; already-downloaded/downloading
                    // at this quality counted as skipped.
                    val plans = remember(downloadable) {
                        planSeasonBatch(downloadable) {
                            SourceSizeProbe.peek(it)
                        }
                    }
                    // Count/total describe the episodes that
                    // will actually be queued; skipped and
                    // unplannable are noted separately below,
                    // never folded into the exact total.
                    val queuedPlans = seasonBatchQueuedPlans(
                        plans
                    ) { plan ->
                        isBatchSkipped(plan.episode, plan.source)
                    }
                    val sizeSummary =
                        seasonBatchSizeSummary(queuedPlans)
                    val skippedCount =
                        plans.size - queuedPlans.size
                    val unplannable =
                        downloadable.size - plans.size
                    val countText = headerContext.resources
                        .getQuantityString(
                            R.plurals.series_episode_count,
                            queuedPlans.size, queuedPlans.size
                        )
                    val knownCountText = headerContext.resources
                        .getQuantityString(
                            R.plurals.series_episode_count,
                            sizeSummary.exactKnownCount,
                            sizeSummary.exactKnownCount
                        )
                    fun sizeText(bytes: Long) =
                        formatLocalizedSizeText(
                            CacheUtils.formatSize(
                                bytes, headerLanguage
                            ),
                            headerLanguage
                        ).orEmpty()
                    val summaryLines = mutableListOf<String>()
                    summaryLines += when {
                        sizeSummary.exactTotalBytes != null ->
                            headerContext.getString(
                                R.string
                                    .season_batch_summary_exact,
                                countText,
                                sizeText(
                                    sizeSummary.exactTotalBytes!!
                                )
                            )
                        sizeSummary.exactKnownCount > 0 ->
                            headerContext.getString(
                                R.string
                                    .season_batch_summary_partial,
                                countText, knownCountText,
                                sizeText(
                                    sizeSummary.exactKnownBytes
                                )
                            )
                        else -> headerContext.getString(
                            R.string.season_batch_summary_unknown,
                            countText
                        )
                    }
                    if (skippedCount > 0) {
                        summaryLines += headerContext.getString(
                            R.string.season_batch_skipped_note,
                            headerContext.resources
                                .getQuantityString(
                                    R.plurals.series_episode_count,
                                    skippedCount, skippedCount
                                )
                        )
                    }
                    if (unplannable > 0) {
                        summaryLines += headerContext.getString(
                            R.string
                                .season_batch_unplannable_note,
                            headerContext.resources
                                .getQuantityString(
                                    R.plurals.series_episode_count,
                                    unplannable, unplannable
                                )
                        )
                    }
                    summaryLines += headerContext.getString(
                        R.string.season_batch_settings_note
                    )
                    // Selected quality for the picker
                    // subtitle, named the same way the
                    // quality selector names it (a server
                    // label gains its numeric quality).
                    val selectedQualityLabel = downloadable
                        .asSequence()
                        .flatMap { it.sources.asSequence() }
                        .firstOrNull {
                            selection.quality == null ||
                                it.quality.trim().equals(
                                    selection.quality,
                                    ignoreCase = true
                                )
                        }
                        ?.let {
                            formatSourceQualityLabel(
                                it, headerLanguage
                            )
                        }
                        ?: selection.quality?.let {
                            formatQuality(it, headerLanguage)
                        }
                    SeasonDownloadPicker(
                        season, downloadable, posterUrl,
                        selectedQualityLabel =
                            selectedQualityLabel,
                        summaryText = summaryLines
                            .joinToString("\n")
                            .localizeDigits(headerLanguage),
                        batchRunning = batchRunning,
                        onDismiss = { showDownloads = false },
                        onDownload = { episode ->
                            // Single-episode tap keeps the
                            // existing external flow.
                            showDownloads = false
                            onDownloadClick(season, episode)
                        },
                        onDownloadAll = {
                            if (!batchRunning) {
                                batchRunning = true
                                batchScope.launch {
                                    val result = withContext(
                                        Dispatchers.IO
                                    ) {
                                        runSeasonBatch(
                                            plans, unplannable
                                        ) { plan ->
                                            when (
                                                DownloadManager
                                                    .enqueueResult(
                                                        headerContext,
                                                        plan.source.url,
                                                        batchPlanTitle(
                                                            plan.episode
                                                        ),
                                                        plan.episode
                                                            .image
                                                            .ifBlank {
                                                                posterUrl
                                                                    .orEmpty()
                                                            }
                                                            .takeIf {
                                                                it.isNotBlank()
                                                            },
                                                        plan.source
                                                            .quality,
                                                        plan.source.type,
                                                        batchPlanRef(
                                                            plan.episode
                                                        )
                                                    )
                                            ) {
                                                is DownloadManager
                                                    .EnqueueResult
                                                    .Started ->
                                                    SeasonBatchOutcome
                                                        .QUEUED
                                                is DownloadManager
                                                    .EnqueueResult
                                                    .Duplicate ->
                                                    SeasonBatchOutcome
                                                        .SKIPPED
                                                DownloadManager
                                                    .EnqueueResult
                                                    .Rejected ->
                                                    SeasonBatchOutcome
                                                        .FAILED
                                            }
                                        }
                                    }
                                    batchRunning = false
                                    showDownloads = false
                                    batchResult = result
                                }
                            }
                        }
                    )
                }
                batchResult?.let { result ->
                    AlertDialog(
                        onDismissRequest = { batchResult = null },
                        title = {
                            DialogTitle(
                                stringResource(
                                    R.string
                                        .season_batch_result_title
                                ),
                                Icons.Default.Download
                            )
                        },
                        text = {
                            Text(
                                stringResource(
                                    R.string.season_batch_result,
                                    result.queued.toString(),
                                    result.skipped.toString(),
                                    result.failed.toString()
                                ).localizeDigits(headerLanguage)
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = { batchResult = null },
                                modifier = Modifier
                                    .tvDialogInitialFocus()
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .tvFocusBorder(CircleShape)
                            ) {
                                Text(stringResource(R.string.ok))
                            }
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesLinkControls(
    seasons: List<Season>, selectedSeason: Season, selectedQuality: String?,
    qualities: List<String>, downloadable: List<Episode>, copyableLinks: List<String>,
    onSeasonSelected: (Int) -> Unit, onQualitySelected: (String) -> Unit,
    onCopyLinks: (List<String>) -> Unit, onDownloadClick: () -> Unit,
    /** Already downloaded/downloading at this quality —
     *  excluded from the batch button's count/total. */
    isBatchSkipped: (Episode, Source) -> Boolean =
        { _, _ -> false },
    mode: LinksSheetMode? = null
) {
    Column(Modifier.fillMaxWidth()) {
        // Season titles embed the track's quality number ("فصل اول 720") and
        // quality labels are bare numbers ("720p"): both render in Persian
        // digits in FA locale, English digits in EN locale.
        val language = LanguageUtils.getSavedLanguage(LocalContext.current)
        // In RTL the copy-all icon precedes the season/track and quality selectors.
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MediaCopyAllButton(enabled = copyableLinks.isNotEmpty(),
                onClick = { onCopyLinks(copyableLinks) },
                modifier = if (copyableLinks.isNotEmpty())
                    Modifier.tvFocusItem("series-copy-all") else Modifier)
            MediaLinkSelector(
                options = seasons, selected = selectedSeason,
                placeholder = stringResource(R.string.no_seasons_available),
                description = stringResource(R.string.season_track_value,
                    seasonDisplayTitle(selectedSeason.title)),
                label = { seasonDisplayTitle(it.title).localizeDigits(language) },
                onSelect = { onSeasonSelected(it.id) },
                modifier = Modifier.weight(1f), focusKey = "series-season-selector"
            )
            if (qualities.isNotEmpty()) {
                val quality = qualities.firstOrNull { it.equals(selectedQuality, ignoreCase = true) }
                    ?: qualities.first()
                MediaLinkSelector(
                    options = qualities, selected = quality, placeholder = quality,
                    description = stringResource(R.string.quality_value, quality),
                    // A server track's label may carry no
                    // number («(سرور سریع)»): name its numeric
                    // quality from a representative link's URL
                    // when that reliably states one.
                    label = { option ->
                        selectedSeason.episodes.asSequence()
                            .flatMap { it.sources.asSequence() }
                            .firstOrNull {
                                it.quality.trim()
                                    .equals(option, ignoreCase = true)
                            }
                            ?.let { formatSourceQualityLabel(it, language) }
                            ?: formatQuality(option, language)
                    }, onSelect = onQualitySelected,
                    modifier = Modifier.weight(1f), focusKey = "series-quality-selector"
                )
            }
        }
        // The selected-season download action remains available,
        // labelled for what it covers, with its episode count
        // (and exact total size when reliably known) under it.
        // Round 27: framed like the Play rows / selectors — the bare
        // TextButton read as loose text next to the framed glass rows.
        // Same treatment as the season/quality selectors
        // (MediaLinkSelector): glassBorder + 1dp primary border over a
        // glassFill, so it is framed in glass styles and a normal
        // outlined button in DEFAULT.
        // Round 28: the border is full-strength primary, not the
        // 0.7 alpha round 27 used — in light themes readableAccent
        // darkens the lime to only just clear 4.5:1 against the pale
        // fill, and blending that at 0.7 over the fill drops the
        // border to ~2.2:1, faint over a bright poster showing
        // through the translucent fill. Full primary keeps the frame
        // >= 4.5:1 in every theme/mode; the fill stays neutral.
        // Round 34 (item 4a): the season download action is
        // download-only — the play-mode sheet has no download action
        // at all. Download mode and the TV inline list (mode null)
        // keep it, as today.
        if (downloadable.isNotEmpty() && mode != LinksSheetMode.Watch) {
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val downloadShape = RoundedCornerShape(14.dp)
            // Count/total describe the episodes that will
            // actually be queued (already-downloaded and
            // unplannable excluded, as in the confirmation);
            // total size only when every queued episode's
            // exact size is already known — cached probe
            // peek, no new probe starts for this button,
            // and an approximate per-quality size never
            // totals.
            val context = LocalContext.current
            val exactSizes = downloadable.map { episode ->
                episode.sources.map { SourceSizeProbe.peek(it.url) }
            }
            val queuedPlans = remember(
                downloadable, exactSizes, isBatchSkipped
            ) {
                val byUrl = downloadable.flatMap { it.sources }
                    .map { it.url }
                    .zip(exactSizes.flatten()).toMap()
                seasonBatchQueuedPlans(
                    planSeasonBatch(downloadable) { byUrl[it] }
                ) { plan ->
                    isBatchSkipped(plan.episode, plan.source)
                }
            }
            val exactTotal = seasonBatchSizeSummary(
                queuedPlans
            ).exactTotalBytes
            val countText = context.resources.getQuantityString(
                R.plurals.series_episode_count,
                queuedPlans.size, queuedPlans.size
            ).localizeDigits(language)
            val totalText = exactTotal?.let {
                formatLocalizedSizeText(
                    CacheUtils.formatSize(it, language), language
                )
            }
            val downloadSubline = joinBidiMetadataSegments(
                listOf(countText, totalText)
            )
            OutlinedButton(onClick = onDownloadClick, interactionSource = interaction,
                modifier = Modifier.tvFocusItem("series-download-episodes")
                    .fillMaxWidth()
                    // Bottom gap at least the episode-card
                    // gap (4dp card padding x2): the batch
                    // card almost touched episode 1.
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .heightIn(min = 56.dp)
                    .settingsFocusBorder(focused, downloadShape).glassBorder(downloadShape),
                shape = downloadShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                    contentColor = MaterialTheme.colorScheme.primary
                )) {
                Icon(Icons.Default.Download, contentDescription = null,
                    modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            R.string.download_selected_episodes
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        downloadSubline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Episode picker for the selected season/quality download
 * action, in the same visual language as the episode rows
 * themselves (dark, light and glass alike): neutral glass
 * cards — never the bright primary-filled buttons that
 * filled the dialog — with the poster thumbnail at the
 * outer side carrying the download overlay, title and
 * format · size · duration metadata beside it. The list
 * scrolls comfortably (only visible rows compose, so only
 * they probe) and Cancel stays fixed below it, always
 * reachable without scrolling to the end.
 */
@Composable
private fun SeasonDownloadPicker(
    season: Season, episodes: List<Episode>,
    posterUrl: String?,
    selectedQualityLabel: String? = null,
    summaryText: String,
    batchRunning: Boolean,
    onDismiss: () -> Unit, onDownload: (Episode) -> Unit,
    onDownloadAll: () -> Unit
) {
    val context = LocalContext.current
    // Pre-read the first rows' exact sizes/durations at
    // background priority (visible rows queue ahead of it).
    rememberEpisodeProbePrefetch(episodes, selectedQuality = null)
    // Quality numbers render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(context)
    // Clean subtitle: the season/track title («فصل اول ۷۲۰
    // زیرنویس»), no «فصل / مسیر:» path prefix, with the
    // selected quality appended when the title does not
    // already name it.
    val subtitle = seasonPickerSubtitle(
        seasonDisplayTitle(season.title)
            .takeIf { it.isNotBlank() }
            ?.localizeDigits(language),
        selectedQualityLabel
    )
    // One scroll region for subtitle, summary and episodes,
    // capped by the window height as well as 420dp, so in
    // landscape or at large font scales the dialog shrinks
    // the list and scrolls instead of clipping the fixed
    // batch/cancel buttons below it.
    val screenHeightDp =
        LocalConfiguration.current.screenHeightDp
    val listMaxHeight = minOf(
        420.dp,
        (screenHeightDp * 0.45f).dp
    ).coerceAtLeast(120.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            DialogTitle(
                stringResource(R.string.episode_downloads_title),
                Icons.Default.Download
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(max = listMaxHeight),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "season-download-header") {
                    Column(
                        verticalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = MaterialTheme
                                    .typography.bodyMedium,
                                color = MaterialTheme
                                    .colorScheme.onSurfaceVariant,
                                // Compact subtitle: a long
                                // track title ellipsises
                                // instead of pushing the
                                // episode list down.
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // Batch confirmation summary: queued
                        // count, exact or partial/unknown
                        // total, skipped/unplannable, and
                        // the settings the queue will follow.
                        Text(
                            summaryText,
                            style = MaterialTheme
                                .typography.bodySmall,
                            color = MaterialTheme
                                .colorScheme.onSurfaceVariant
                        )
                    }
                }
                    itemsIndexed(
                        episodes,
                        key = { index, episode ->
                            "season-download-${episode.id}-$index"
                        }
                    ) { index, episode ->
                        val interaction = remember(episode.id) {
                            MutableInteractionSource()
                        }
                        val focused by interaction
                            .collectIsFocusedAsState()
                        val shape = RoundedCornerShape(14.dp)
                        // Bare-number / literal-"null" titles
                        // show the episode's position, as the
                        // rows do; digits localise.
                        val displayTitle = (
                            if (episode.title.isNullLiteral() ||
                                episode.title.trim().matches(
                                    cachedRegex(
                                        """^[0-9۰-۹٠-٩]+$"""
                                    )
                                )
                            ) {
                                context.getString(
                                    R.string.episode_label,
                                    (index + 1).toString()
                                )
                            } else {
                                episode.title
                            }
                        ).localizeDigits(language)
                        val downloadLabel = stringResource(
                            R.string.episode_download_title,
                            displayTitle
                        )
                        Card(
                            onClick = { onDownload(episode) },
                            interactionSource = interaction,
                            modifier = (
                                if (index == 0) {
                                    Modifier.tvDialogInitialFocus()
                                } else {
                                    Modifier
                                }
                            ).tvFocusItem(
                                "season-download-episode-" +
                                    "${episode.id}-$index"
                            ).fillMaxWidth()
                                // The card is the one clear
                                // download action; the poster
                                // inside it is decorative.
                                .semantics {
                                    contentDescription =
                                        downloadLabel
                                }
                                .settingsFocusBorder(focused, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(
                                containerColor = glassFill(
                                    MaterialTheme.colorScheme
                                        .surfaceVariant
                                )
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(
                                    horizontal = 12.dp,
                                    vertical = 8.dp
                                ),
                                verticalAlignment =
                                    Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement =
                                        Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        displayTitle,
                                        style = MaterialTheme
                                            .typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme
                                            .colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow =
                                            TextOverflow.Ellipsis
                                    )
                                    // Metadata only — format ·
                                    // exact size · duration, each
                                    // absent rather than invented
                                    // when unknown. The size is
                                    // the per-quality description
                                    // value labelled approximate
                                    // (≈, range kept) until this
                                    // episode's exact probed size
                                    // lands; failure keeps the
                                    // fallback. Persian digits
                                    // and units in FA («MKV ·
                                    // ۲۵۴٫۳ مگابایت · ۲۴
                                    // دقیقه»), clean Latin in EN.
                                    // The duration probe tries
                                    // the mirrors in candidate
                                    // order; the size belongs to
                                    // the first probeable link.
                                    val pickerSource = episode.sources
                                        .firstOrNull {
                                            EpisodeDurationProbe
                                                .canProbe(it)
                                        }
                                        ?: episode.sources
                                            .firstOrNull()
                                    val pickerFormat =
                                        sharedSourceFormat(
                                            episode.sources
                                        )?.localizeDigits(language)
                                    val pickerApiDuration =
                                        resolveDurationText(
                                            episode.duration,
                                            null, null
                                        )
                                    val pickerDurationMs =
                                        rememberEpisodeDurationMs(
                                            episode.sources,
                                            enabled = episode.sources
                                                .isNotEmpty() &&
                                                pickerApiDuration == null
                                        )
                                    val pickerDuration = (
                                        pickerApiDuration
                                            ?: formatEpisodeDurationMs(
                                                pickerDurationMs
                                            )
                                    )?.let {
                                        formatDurationText(it, language)
                                    }
                                    val pickerExact =
                                        rememberExactSourceSize(
                                            pickerSource,
                                            pickerSource?.let {
                                                shouldProbeExactSize(
                                                    it,
                                                    episodeContext = true
                                                )
                                            } == true,
                                            refreshKey =
                                                pickerDurationMs
                                        )
                                    val pickerSize = episodeSizeText(
                                        pickerSource?.let {
                                            CacheUtils.formatSourceSize(
                                                it, language,
                                                pickerExact
                                            )
                                        },
                                        language
                                    )
                                    val pickerMetadata =
                                        joinBidiMetadataSegments(
                                            listOf(
                                                pickerFormat,
                                                pickerSize,
                                                pickerDuration
                                            )
                                        )
                                    if (pickerMetadata.isNotBlank()) {
                                        // Wraps instead of
                                        // ellipsising: at large
                                        // font scales the format
                                        // · size · duration line
                                        // must stay fully readable.
                                        Text(
                                            pickerMetadata,
                                            style = MaterialTheme
                                                .typography.bodySmall,
                                            color = MaterialTheme
                                                .colorScheme
                                                .onSurfaceVariant
                                        )
                                    }
                                }
                                // Poster at the outer side
                                // (mirrors with layout
                                // direction) with the clear
                                // download overlay. It is
                                // decorative: the card is the
                                // one download action (touch,
                                // TV focus and semantics), so
                                // no nested duplicate button.
                                EpisodePosterThumbnail(
                                    posterUrl = episode.image
                                        .ifBlank { posterUrl.orEmpty() }
                                        .takeIf { it.isNotBlank() },
                                    mode = LinksSheetMode.Download,
                                    emphasizedOverlay = true
                                )
                            }
                        }
                    }
            }
        },
        // Batch confirm + Cancel fixed below the scroll,
        // always reachable — never the last items of the
        // scrolling list. Tapping an episode above keeps
        // the single-episode (external) flow; this button
        // queues every episode in NamaPlay.
        confirmButton = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onDownloadAll,
                    enabled = !batchRunning &&
                        episodes.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .tvFocusBorder(
                            RoundedCornerShape(14.dp)
                        ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            R.string.download_selected_episodes
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !batchRunning,
                    modifier = (
                        if (episodes.isEmpty()) {
                            Modifier.tvDialogInitialFocus()
                        } else {
                            Modifier
                        }
                    ).fillMaxWidth().heightIn(min = 48.dp)
                        .tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // No explicit fill — GlassAlertDialog's defaults apply
        // (glassDialogColor in glass, surface in DEFAULT), so
        // the picker follows dark/light/glass like every
        // other NamaPlay dialog.
        shape = RoundedCornerShape(20.dp)
    )
}

/** Called only for visible episodes by the parent LazyColumn. The card
 * body follows [mode] (null = the TV inline list, which plays): Download
 * mode is download-only, Watch mode is play-only. In the download
 * sheet there is no separate far download button duplicating the
 * poster's download overlay: the poster thumbnail sits at that outer
 * position (copy beside it) and is itself the download action. Watch
 * mode keeps the poster with its play overlay and no side actions;
 * the TV inline list keeps poster + copy + download, where the
 * download icon is a distinct action from the poster's play overlay. */
@Composable
fun SeriesEpisodeRow(
    episode: Episode, focusKey: String, selectedQuality: String?,
    history: PlaybackRecord?, legacyStarted: Boolean,
    onPlay: (Episode) -> Unit, onDownload: (Episode) -> Unit,
    onCopyLinks: (List<String>) -> Unit,
    mode: LinksSheetMode? = null,
    /**
     * Round 20: the episode's position in its season (0-based),
     * from the list that renders the rows. The API ships a bare
     * number as the title for some episodes ("0", S01E00,
     * Endeavour) — a bare-number title is not a name, so the row
     * shows the position ("قسمت: ۱") instead. -1 keeps the old
     * behaviour (title as-is) for callers that have no index.
     */
    episodeIndex: Int = -1,
    /**
     * The series poster, threaded through the links sheet /
     * TV list for the row thumbnail. Null keeps the themed
     * placeholder box with the action overlay.
     */
    posterUrl: String? = null
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val selected = remember(episode.sources, selectedQuality) {
        MediaSourceSelection.forQuality(episode.sources, selectedQuality)
    }
    val allSources = remember(episode.sources) { MediaSourceSelection.available(episode.sources) }
    val playable = allSources.isNotEmpty()
    val direct = selectedQuality == null
    val sourcesForAction = if (direct) allSources else selected.ifEmpty { allSources }
    val chosenEpisode = episode.copy(sources = sourcesForAction)
    val linksToCopy = sourcesForAction.map { it.url.trim() }.distinct()
    // Round 20: a bare-number title ("0") is the API's episode
    // number, not a name — show the row's position in its season
    // ("قسمت: ۱") instead of the bare number.
    // Round 36: the literal "null" (a JSON null through optString,
    // see isNullLiteral) is no title at all — same fallback. Both
    // call sites pass the row's index, so the position is always known.
    val displayTitle = if (episodeIndex >= 0 &&
        (episode.title.isNullLiteral() ||
            episode.title.trim().matches(cachedRegex("""^[0-9۰-۹٠-٩]+$""")))
    ) {
        stringResource(R.string.episode_label, (episodeIndex + 1).toString())
    } else episode.title
    // Round 20: when NO episode source carries a quality at all
    // (Community: all 110 episode descriptions are empty and the
    // episode sources have null quality), the quality gate can never
    // match — the row must not render an other-qualities note.
    // It falls back to direct, exactly as when no quality is
    // selected at all.
    val noQualityInfo = episode.sources.none { it.quality.isNotBlank() }
    val effectiveDirect = direct || noQualityInfo
    // Card metadata only (below): format · exact size ·
    // duration. The season/quality selectors above the rows
    // already name both, so no card repeats them — a long
    // track label («720 زیرنویس اصلاح‌شده») used to fill this
    // line as «کیفیت موجود: …» on every episode, pushing the
    // real metadata out. The only notes left are the two
    // states the selectors cannot say, kept concise: this
    // episode is not in the selected quality, or it has no
    // links at all.
    val summary: String? = when {
        !playable -> stringResource(R.string.no_episode_links)
        !effectiveDirect && selected.isEmpty() ->
            stringResource(R.string.episode_other_qualities)
        else -> null
    }
    // Format/size/duration belong to the links this row would
    // actually play/download. In the "other qualities" state
    // the row's links are not the selected quality's, so
    // naming their format/size/duration here would mislead
    // (the size used to show there anyway); the concise note
    // stands alone there, and nothing is probed for it.
    val rowLinksAreChosen = playable &&
        (effectiveDirect || selected.isNotEmpty())
    val cardInteraction = remember { MutableInteractionSource() }
    val cardFocused by cardInteraction.collectIsFocusedAsState()
    val playDescription = stringResource(
        if (mode == LinksSheetMode.Download) {
            R.string.episode_download_title
        } else {
            R.string.episode_play_title
        },
        displayTitle.localizeDigits(language)
    )
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = { onPlay(chosenEpisode) }, enabled = playable, interactionSource = cardInteraction,
        modifier = (if (playable) Modifier.tvFocusItem("$focusKey-card") else Modifier)
            .fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            // The card is the one clear mode action (play, or
            // download in the download sheet); the poster
            // inside it is decorative, never a nested second
            // button for the same action. Touch on the poster
            // still lands on the card.
            .then(
                if (playable) {
                    Modifier.semantics {
                        contentDescription = playDescription
                    }
                } else {
                    Modifier
                }
            )
            .settingsFocusBorder(cardFocused, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (history?.isFinished == true)
            MaterialTheme.colorScheme.primaryContainer else glassFill(MaterialTheme.colorScheme.surfaceVariant))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            // Row follows LocalLayoutDirection: on RTL screens the title and the first
            // action are reached from the right without any manual icon mirroring.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Round 13: episode numbers render in Persian digits
                    // in FA locale ("قسمت ۱"), Latin in EN.
                    Text(displayTitle.localizeDigits(language), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    // Only a real runtime counts: a placeholder
                    // value must not disable the probe below.
                    val apiDuration = resolveDurationText(
                        episode.duration, null, null
                    )
                    // The probed link is the first chosen one
                    // whose container can carry a duration, so
                    // an unknown-format mirror listed first
                    // does not hide a duration (or the exact
                    // size its Range answer states) that
                    // another chosen link has.
                    val rowSource = if (rowLinksAreChosen) {
                        sourcesForAction.firstOrNull {
                            EpisodeDurationProbe.canProbe(it)
                        } ?: sourcesForAction.firstOrNull()
                    } else null
                    // Real container format, only when every
                    // chosen link shares it («MKV»); a row
                    // summarising mixed formats names none.
                    val rowFormat = if (rowLinksAreChosen) {
                        sharedSourceFormat(sourcesForAction)
                            ?.localizeDigits(language)
                    } else null
                    // Real per-episode duration: the API value
                    // if it ever sends one, else playback
                    // history's measured duration, else the
                    // bounded container probe of the chosen
                    // links' mirrors in candidate order
                    // (EpisodeDurationProbe) — one dead or
                    // headerless mirror no longer hides the
                    // duration the others carry. Absent when
                    // none of those knows — a series
                    // typical-runtime line is never shown as
                    // this episode's duration.
                    val probedDurationMs = rememberEpisodeDurationMs(
                        if (rowLinksAreChosen) {
                            sourcesForAction
                        } else {
                            emptyList()
                        },
                        enabled = rowLinksAreChosen &&
                            apiDuration == null &&
                            (history?.durationMs ?: 0L) <= 0L,
                        knownDurationMs = history?.durationMs,
                        // The runtime is the episode's, not
                        // the chosen quality's: when the
                        // chosen links carry no duration, the
                        // same episode's other-quality links
                        // are the fallback witnesses.
                        fallbackSources = if (rowLinksAreChosen) {
                            episode.sources
                        } else {
                            emptyList()
                        }
                    )
                    val duration = if (rowLinksAreChosen) {
                        (apiDuration
                            ?: formatEpisodeDurationMs(probedDurationMs))
                            ?.let { formatDurationText(it, language) }
                    } else null
                    // Round 13: file size of the selected source, from
                    // the series description's "حجم:" line (a range when
                    // episodes vary); nothing when unknown.
                    // Round 122: the description value is per-quality,
                    // not per-episode — labelled approximate (≈,
                    // range kept visible) until this visible row's
                    // exact size is probed (bounded, cached,
                    // non-blocking); failure keeps the fallback.
                    // The duration probe's own Range answer also
                    // records the exact total, hence refreshKey.
                    val rowExact = rememberExactSourceSize(
                        rowSource,
                        rowLinksAreChosen && rowSource?.let {
                            shouldProbeExactSize(it, episodeContext = true)
                        } == true,
                        refreshKey = probedDurationMs
                    )
                    val rowSize = episodeSizeText(
                        rowSource?.let {
                            CacheUtils.formatSourceSize(
                                it, language, rowExact
                            )
                        },
                        language
                    )
                    // Format · exact size · duration, each
                    // absent when unknown; format/duration
                    // digits render in Persian digits in FA
                    // locale («MP۴», «۴۲ دقیقه»), and the size
                    // carries Persian digits and unit too
                    // («۳۸۲٫۷ مگابایت»). The whole line is omitted
                    // when nothing at all is known, rather
                    // than leaving an empty line under the
                    // title.
                    // Bidi-isolated segments: the Latin
                    // format must not pull the size's
                    // number across the separator
                    // («۵۶۵ MKV مگابایت» on Jason's phone).
                    val summaryLine = joinBidiMetadataSegments(
                        listOf(
                            summary?.takeIf { it.isNotBlank() },
                            rowFormat, rowSize, duration
                        )
                    )
                    if (summaryLine.isNotBlank()) {
                        Text(summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // Download sheet: copy beside the poster, and
                // the poster at the outer position the far
                // download button used to occupy, with the
                // clear download overlay. The card itself is
                // the one download action (touch, TV focus,
                // semantics); the poster is decorative so
                // there is no nested duplicate button, and
                // no duplicate download icon remains.
                // Composition order mirrors with layout
                // direction, so the poster is outermost in
                // FA (left) and EN (right) alike. Watch mode:
                // poster with play overlay only. TV inline
                // (mode null): poster, copy, download —
                // distinct actions, kept.
                if (mode == LinksSheetMode.Download) {
                    if (linksToCopy.isNotEmpty()) EpisodeActionIcon(
                        Icons.Default.ContentCopy,
                        R.string.copy_episode_link, "$focusKey-copy"
                    ) { onCopyLinks(linksToCopy) }
                    if (playable) EpisodePosterThumbnail(
                        posterUrl = posterUrl,
                        mode = mode,
                        emphasizedOverlay = true
                    )
                } else {
                    if (playable) EpisodePosterThumbnail(
                        posterUrl = posterUrl,
                        mode = mode
                    )
                    if (linksToCopy.isNotEmpty() && mode != LinksSheetMode.Watch) EpisodeActionIcon(Icons.Default.ContentCopy,
                        R.string.copy_episode_link, "$focusKey-copy") { onCopyLinks(linksToCopy) }
                    if (playable && mode != LinksSheetMode.Watch) EpisodeActionIcon(Icons.Default.Download,
                        R.string.download_episode, "$focusKey-download") { onDownload(chosenEpisode) }
                }
            }
            if (history != null && history.durationMs > 0L) {
                Spacer(Modifier.height(6.dp))
                // Round 47 cleanup: same modern pill as Continue Watching.
                ModernProgressBar(progress = history.progress, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.history_progress, (history.progress * 100).toInt())
                        .localizeDigits(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text(if (history.isFinished) stringResource(R.string.history_finished)
                        else stringResource(R.string.history_remaining, formatTime(history.remainingMs))
                            .localizeDigits(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            } else if (history?.isFinished == true) {
                Text(stringResource(R.string.history_finished), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall)
            } else if (history != null && history.positionMs > 0L) {
                Text(stringResource(R.string.history_position, formatTime(history.positionMs))
                    .localizeDigits(language),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            } else if (legacyStarted) {
                Text(stringResource(R.string.episode_started), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * Compact rectangular poster thumbnail (72x54dp, 4:3) with
 * the row action overlaid. ContentScale.Crop fills the box
 * without distorting the poster in either locale; the
 * themed glass fill behind it is the placeholder while the
 * image loads, when it fails, and when no poster was
 * passed, so the overlay stays readable in light, dark and
 * glass styles alike.
 *
 * In the download sheet and picker the card is the one
 * download action, so the poster stays decorative
 * ([emphasizedOverlay] keeps the larger, clearer download
 * overlay) — no nested duplicate button in touch, TV
 * focus or semantics, and a tap on the poster still lands
 * on the card. [onDownloadClick] remains for a caller
 * whose poster really is a distinct action.
 */
@Composable
private fun EpisodePosterThumbnail(
    posterUrl: String?,
    mode: LinksSheetMode?,
    onDownloadClick: (() -> Unit)? = null,
    downloadDescription: String? = null,
    focusKey: String? = null,
    emphasizedOverlay: Boolean = false
) {
    val shape = RoundedCornerShape(10.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val downloadAction = onDownloadClick != null
    val clearOverlay = downloadAction || emphasizedOverlay
    Box(
        modifier = Modifier
            .then(
                if (downloadAction && focusKey != null) {
                    Modifier.tvFocusItem(focusKey)
                } else {
                    Modifier
                }
            )
            .size(width = 72.dp, height = 54.dp)
            .settingsFocusBorder(focused && downloadAction, shape)
            .clip(shape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
            .glassBorder(shape)
            .then(
                if (onDownloadClick != null) {
                    Modifier
                        .semantics {
                            contentDescription =
                                downloadDescription.orEmpty()
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = downloadDescription,
                            onClick = onDownloadClick
                        )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .size(if (clearOverlay) 32.dp else 28.dp)
                .background(
                    Color.Black.copy(
                        alpha = if (clearOverlay) 0.65f else 0.55f
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (mode == LinksSheetMode.Download) {
                    Icons.Default.Download
                } else {
                    Icons.Default.PlayArrow
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(
                    if (clearOverlay) 20.dp else 18.dp
                )
            )
        }
    }
}

@Composable
private fun EpisodeActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int,
    focusKey: String, onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    IconButton(onClick = onClick, interactionSource = interaction,
        modifier = Modifier.tvFocusItem(focusKey).size(40.dp).settingsFocusBorder(focused, CircleShape)) {
        Icon(icon, contentDescription = stringResource(label), tint = MaterialTheme.colorScheme.primary)
    }
}
