package com.namaplay.app.screens

import com.namaplay.app.utils.cachedRegex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.namaplay.app.formatTime
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.isNullLiteral
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Refresh
import com.namaplay.app.components.DialogTitle

/** The selector header is one lazy-list item; episodes below it are independent lazy rows. */
/** A file size (number + unit) as one LTR unit inside RTL text:
 * without the embedding, "720 زیرنویس · 1 GB" reorders into
 * "720 1 · زیرنویس GB" (round 18, same class as the rating bidi).
 * The LRE/PDF pair keeps the size intact wherever it is appended. */
private fun ltrSizeSuffix(size: String?): String =
    if (size.isNullOrBlank()) "" else " · \u202A$size\u202C"

/**
 * Round 36 — a season title for display. A title that is the literal
 * "null" (a JSON null through optString, see isNullLiteral) shows the
 * parser's own missing-title text: the same "Unknown Season"
 * SeasonsRepository uses when the key is absent. Any other title —
 * including a blank one — is shown exactly as before.
 */
private fun seasonDisplayTitle(title: String): String =
    title.takeIf { !it.isNullLiteral() } ?: "Unknown Season"

@Composable
fun SeriesEpisodeHeader(
    seasons: List<Season>, isLoading: Boolean, errorMessage: String?,
    selection: SeriesLinkSelection,
    onRetry: () -> Unit, onSeasonSelected: (Int) -> Unit,
    onQualitySelected: (String) -> Unit, onCopyLinks: (List<String>) -> Unit,
    onDownloadClick: (Season, Episode) -> Unit,
    /**
     * Round 34: which sheet mode opened this header (null = the TV
     * inline list, which keeps everything as today). In Watch mode
     * the season download action is hidden — the play-mode sheet is
     * play-only; in Download mode (and null) it stays.
     */
    mode: LinksSheetMode? = null
) {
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
                SeriesLinkControls(
                    seasons = seasons, selectedSeason = season, selectedQuality = selection.quality,
                    qualities = qualities, downloadable = downloadable,
                    copyableLinks = copyableLinks, onCopyLinks = onCopyLinks,
                    onSeasonSelected = onSeasonSelected, onQualitySelected = onQualitySelected,
                    onDownloadClick = { if (downloadable.size == 1) onDownloadClick(season, downloadable.first())
                        else showDownloads = true },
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
                    SeasonDownloadPicker(season, downloadable,
                        onDismiss = { showDownloads = false },
                        onDownload = { episode ->
                            showDownloads = false
                            onDownloadClick(season, episode)
                        })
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
                    label = { formatQuality(it, language) }, onSelect = onQualitySelected,
                    modifier = Modifier.weight(1f), focusKey = "series-quality-selector"
                )
            }
        }
        // The season download picker remains available as a separate, labeled action.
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
            OutlinedButton(onClick = onDownloadClick, interactionSource = interaction,
                modifier = Modifier.tvFocusItem("series-download-episodes")
                    .fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp)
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
                Text(stringResource(R.string.download_selected_episodes), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SeasonDownloadPicker(
    season: Season, episodes: List<Episode>,
    onDismiss: () -> Unit, onDownload: (Episode) -> Unit
) {
    val context = LocalContext.current
    val hasNamedQuality = SeriesLinkSelector.qualities(season).isNotEmpty()
    // Quality numbers render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(context)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(stringResource(R.string.episode_downloads_title), Icons.Default.Download) },
        text = { Text(stringResource(R.string.season_track_value,
            seasonDisplayTitle(season.title))
            .localizeDigits(language)) },
        confirmButton = {
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                episodes.forEachIndexed { index, episode ->
                    val interaction = remember(episode.id) { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    Button(onClick = { onDownload(episode) }, interactionSource = interaction,
                        modifier = (if (index == 0) Modifier.tvDialogInitialFocus() else Modifier)
                            .fillMaxWidth().settingsFocusBorder(focused, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Default.Download, contentDescription = null,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            // Round 13: episode numbers render in Persian
                            // digits in FA locale, Latin in EN.
                            // Round 20: a bare-number title ("0") shows
                            // the episode's position in its season.
                            // Round 36: the literal "null" (a JSON null
                            // through optString) is no title either — the
                            // position label is shown for it too.
                            Text(
                                (if (episode.title.isNullLiteral() ||
                                    episode.title.trim().matches(cachedRegex("""^[0-9۰-۹٠-٩]+$""")))
                                    context.getString(R.string.episode_label, (index + 1).toString())
                                else episode.title).localizeDigits(language),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            // Round 13: file size from the series
                            // description's "حجم:" line for the selected
                            // quality (a range when episodes vary).
                            // Round 122: that value is one per-quality
                            // size copied to every episode, so it is
                            // labelled approximate (≈, range kept)
                            // and replaced by this episode's exact
                            // probed size when it lands; probe
                            // failure keeps the approximate fallback.
                            val pickerSource = episode.sources.firstOrNull()
                            val pickerExact = rememberExactSourceSize(
                                pickerSource,
                                pickerSource?.let {
                                    shouldProbeExactSize(it, episodeContext = true)
                                } == true
                            )
                            val sizeSuffix = pickerSource
                                ?.let { CacheUtils.formatSourceSize(it, language, pickerExact) }
                                ?.let { ltrSizeSuffix(it) }.orEmpty()
                            Text((if (hasNamedQuality && episode.sources.size == 1)
                                stringResource(R.string.episode_quality_available, formatQuality(episode.sources.first().quality, language))
                                else if (hasNamedQuality) stringResource(R.string.episode_multiple_links,
                                    formatQuality(episode.sources.first().quality, language), episode.sources.size)
                                else context.resources.getQuantityString(R.plurals.episode_sources_count,
                                    episode.sources.size, episode.sources.size))
                                // Round 25: the token-aware pass now
                                // localises digits inside codec tokens
                                // too ("1080 x265" -> "۱۰۸۰ x۲۶۵").
                                .localizeDigitsPreservingCodeTokens(language) + sizeSuffix,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                TextButton(onClick = onDismiss,
                    modifier = (if (episodes.isEmpty()) Modifier.tvDialogInitialFocus() else Modifier)
                        .fillMaxWidth().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // Round 10: no explicit fill — GlassAlertDialog's defaults apply
        // (glassDialogColor in glass, surface in DEFAULT).
        shape = RoundedCornerShape(20.dp)
    )
}

/** Called only for visible episodes by the parent LazyColumn. The card body
 * plays; the independent actions share its RTL-aware leading row. Round 34:
 * which actions a row shows depends on [mode] (null = the TV inline list,
 * which keeps all three, as today): Download mode is download-only (no play
 * triangle, item 3); Watch mode is play-only (item 4b). */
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
    episodeIndex: Int = -1
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val selected = remember(episode.sources, selectedQuality) {
        MediaSourceSelection.forQuality(episode.sources, selectedQuality)
    }
    val allSources = remember(episode.sources) { MediaSourceSelection.available(episode.sources) }
    val playable = allSources.isNotEmpty()
    val direct = selectedQuality == null
    val quality = formatQuality(selectedQuality.orEmpty(), language)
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
    // match — the row must not render "Not available in 720 · other
    // qualities available". It falls back to the direct summary,
    // exactly as when no quality is selected at all.
    val noQualityInfo = episode.sources.none { it.quality.isNotBlank() }
    val effectiveDirect = direct || noQualityInfo
    val summary = when {
        effectiveDirect && allSources.size == 1 -> stringResource(R.string.episode_direct_link)
        effectiveDirect && allSources.size > 1 -> context.resources.getQuantityString(
            R.plurals.episode_sources_count, allSources.size, allSources.size)
        effectiveDirect -> stringResource(R.string.no_episode_links)
        selected.size == 1 -> stringResource(R.string.episode_quality_available, quality)
        selected.size > 1 -> stringResource(R.string.episode_multiple_links, quality, selected.size)
        playable -> stringResource(R.string.episode_other_qualities, quality)
        else -> stringResource(R.string.no_episode_links)
    }
    val cardInteraction = remember { MutableInteractionSource() }
    val cardFocused by cardInteraction.collectIsFocusedAsState()
    val playDescription = stringResource(R.string.episode_play_title,
        displayTitle.localizeDigits(language))
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = { onPlay(chosenEpisode) }, enabled = playable, interactionSource = cardInteraction,
        modifier = (if (playable) Modifier.tvFocusItem("$focusKey-card") else Modifier)
            .fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .settingsFocusBorder(cardFocused, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (history?.isFinished == true)
            MaterialTheme.colorScheme.primaryContainer else glassFill(MaterialTheme.colorScheme.surfaceVariant))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            // Row follows LocalLayoutDirection: on RTL screens the title and the first
            // action are reached from the right without any manual icon mirroring.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Round 13: episode numbers render in Persian digits
                    // in FA locale ("قسمت ۱"), Latin in EN.
                    Text(displayTitle.localizeDigits(language), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                        modifier = if (playable) Modifier.semantics {
                            contentDescription = playDescription
                        } else Modifier,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val duration = episode.duration?.trim()?.takeIf { it.isNotBlank() }
                    // Round 13: file size of the selected source, from
                    // the series description's "حجم:" line (a range when
                    // episodes vary); nothing when unknown.
                    // Round 122: the description value is per-quality,
                    // not per-episode — labelled approximate (≈,
                    // range kept visible) until this visible row's
                    // exact size is probed (bounded, cached,
                    // non-blocking); failure keeps the fallback.
                    val rowSource = sourcesForAction.firstOrNull()
                    val rowExact = rememberExactSourceSize(
                        rowSource,
                        rowSource?.let {
                            shouldProbeExactSize(it, episodeContext = true)
                        } == true
                    )
                    val sizeSuffix = rowSource
                        ?.let { CacheUtils.formatSourceSize(it, language, rowExact) }
                        ?.let { ltrSizeSuffix(it) }.orEmpty()
                    // Quality numbers (and an episode runtime, if the API ever
                    // sends one) render in Persian digits in FA locale.
                    // Round 22 (E): the summary embeds a formatQuality
                    // token, so it goes through the token-aware pass —
                    // plain localizeDigits would localise a
                    // space-separated codec token too ("1080 x265" ->
                    // "۱۰۸۰ x۲۶۵"). The runtime keeps the plain pass
                    // (its established "۱h ۲۷m" shape is unchanged).
                    Text(summary.localizeDigitsPreservingCodeTokens(language) +
                        (if (duration == null) "" else " · ${duration.localizeDigits(language)}") + sizeSuffix,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Round 34 (items 3, 4b): download mode shows copy +
                // download only (no play triangle); play mode shows the
                // play triangle only; null (TV inline) keeps all three.
                if (playable && mode != LinksSheetMode.Download) EpisodeActionIcon(Icons.Default.PlayArrow, R.string.play_episode,
                    "$focusKey-play-action") { onPlay(chosenEpisode) }
                if (linksToCopy.isNotEmpty() && mode != LinksSheetMode.Watch) EpisodeActionIcon(Icons.Default.ContentCopy,
                    R.string.copy_episode_link, "$focusKey-copy") { onCopyLinks(linksToCopy) }
                if (playable && mode != LinksSheetMode.Watch) EpisodeActionIcon(Icons.Default.Download,
                    R.string.download_episode, "$focusKey-download") { onDownload(chosenEpisode) }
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

@Composable
private fun EpisodeActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int,
    focusKey: String, onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    IconButton(onClick = onClick, interactionSource = interaction,
        modifier = Modifier.tvFocusItem(focusKey).size(48.dp).settingsFocusBorder(focused, CircleShape)) {
        Icon(icon, contentDescription = stringResource(label), tint = MaterialTheme.colorScheme.primary)
    }
}
