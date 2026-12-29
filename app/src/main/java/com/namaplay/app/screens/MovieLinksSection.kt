package com.namaplay.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.components.MediaLinkArrow
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.ModernProgressBar
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.formatTime
import com.namaplay.app.data.model.MovieSourceGroups
import com.namaplay.app.data.model.Source
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.formatSourceQualityLabel
import com.namaplay.app.utils.isServerQualityLabel
import com.namaplay.app.utils.MovieLinkGroupHeading
import com.namaplay.app.utils.movieLinkCardDurationText
import com.namaplay.app.utils.formatMovieLinkSizeText
import com.namaplay.app.utils.movieLinkCardLabels
import com.namaplay.app.utils.movieLinkGroupHeading
import com.namaplay.app.utils.movieLinkTeaserIsTrailer
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import com.namaplay.app.utils.formatProbedDurationMs
import com.namaplay.app.utils.rememberSourceDurationMs
import com.namaplay.app.utils.rememberTeaserVideoDimensions
import androidx.compose.material.icons.filled.Link

@Composable
fun MovieLinksSection(
    movie: Movie,
    onSourceClick: (Source) -> Unit, onDownloadSources: (List<Source>) -> Unit,
    // Round 25: the section also renders inside the links bottom
    // sheet, whose header already carries the title — and in Watch
    // mode the "choose a link to download" action belongs to the
    // Download sheet, not the Watch one. Both default to the old
    // inline behaviour.
    showTitle: Boolean = true, showDownloadAll: Boolean = true,
    // Watched state of the movie itself (latest non-trailer
    // record), shown once above the links like an episode row
    // shows its own — percent watched / finished / remaining.
    history: PlaybackRecord? = null,
    // Round 121: the teaser's own watched state (latest
    // trailer record), shown inside the teaser card the
    // same way — it was the one card with no progress.
    trailerHistory: PlaybackRecord? = null,
    // No film duration here: a movie play/download card
    // shows quality, format and exact size only (the
    // runtime sits once in the details header). Only the
    // teaser card stacks a duration under its size — its
    // own, resolved below.
    downloadOverlay: Boolean = false
) {
    val groups = remember(movie.sources) { MovieSourceGroups.forMovie(movie.sources) }
    val playable = remember(groups) { MovieSourceGroups.allSources(groups) }
    // Quality/duration numbers render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showTitle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Link, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.movie_links_title),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (history != null) {
            WatchedProgressLine(history, language)
        }
        if (showDownloadAll) {
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            // Round 27: framed like the Play rows — the bare TextButton
            // read as loose text next to the framed glass link cards.
            // Same treatment as the season/quality selectors
            // (MediaLinkSelector): glassBorder + 1dp primary border over
            // a glassFill, so it is framed in glass styles and a normal
            // outlined button in DEFAULT.
            // Round 28: the border is full-strength primary, not the
            // 0.7 alpha round 27 used. In dark themes lime stays
            // bright, so 0.7 was fine there — but in light themes
            // readableAccent darkens the lime to only just clear 4.5:1
            // against the pale fill, and blending that at 0.7 over the
            // fill drops the border to ~2.2:1, faint over a bright
            // poster showing through the translucent fill. Full
            // primary keeps the frame >= 4.5:1 in every theme/mode;
            // the fill stays neutral surface, never primary-tinted.
            val downloadShape = RoundedCornerShape(14.dp)
            OutlinedButton(onClick = { onDownloadSources(playable) }, enabled = playable.isNotEmpty(),
                interactionSource = interaction,
                modifier = (if (playable.isNotEmpty()) Modifier.tvFocusItem("movie-links-download")
                    else Modifier).fillMaxWidth().heightIn(min = 56.dp)
                    .settingsFocusBorder(focused, downloadShape).glassBorder(downloadShape),
                shape = downloadShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                    contentColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )) {
                Icon(Icons.Default.Download, contentDescription = null,
                    modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.choose_download_link), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        if (playable.isEmpty()) {
            Text(stringResource(R.string.no_movie_links),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            groups.forEach { group ->
                // The card itself now carries quality, format
                // and size (teaser: its duration too), so a
                // heading above it is
                // kept only where it adds grouping the card
                // cannot say: several distinct sources under
                // one quality, or the teaser divider (word
                // only — the teaser card carries its quality
                // and size). A single film or fast-server link
                // gets no heading: the old one repeated the
                // card's quality and size verbatim above it
                // (Pure Scum), separator dot included. A kept
                // group heading names the quality only; each
                // card below shows its own size, so no size
                // is duplicated in the heading either.
                when (movieLinkGroupHeading(
                    sourceCount = group.sources.size,
                    isTeaserGroup = group.sources.all {
                        isTrailerQuality(it.quality)
                    },
                    hasGroupQuality = group.quality != null
                )) {
                    MovieLinkGroupHeading.NONE -> Unit
                    MovieLinkGroupHeading.TEASER -> Text(
                        stringResource(
                            if (movieLinkTeaserIsTrailer(
                                    group.sources.map { it.quality }
                                )
                            ) R.string.downloads_trailer
                            else R.string.downloads_teaser
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    MovieLinkGroupHeading.GROUP -> Text(
                        // A server-track group whose links all
                        // resolve to the same label keeps that
                        // label («(سرور سریع) · ۷۲۰»); when
                        // they differ, the shared group label
                        // heads them and each card names its
                        // own quality.
                        if (group.sources.all {
                                isServerQualityLabel(it.quality)
                            } &&
                            group.sources.map {
                                formatSourceQualityLabel(it, language)
                            }.distinct().size == 1
                        ) formatSourceQualityLabel(
                            group.sources.first(), language
                        )
                        else formatQuality(group.quality.orEmpty(), language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                group.sources.forEachIndexed { index, source ->
                    val interaction = remember(source.url, source.quality) { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    Card(
                        onClick = { onSourceClick(source) }, interactionSource = interaction,
                        modifier = Modifier.tvFocusItem("movie-link-${group.quality}-$index-${source.url}")
                            .fillMaxWidth().settingsFocusBorder(focused, RoundedCornerShape(14.dp)),
                        colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            MoviePosterThumbnail(movie.image, downloadOverlay)
                            Spacer(Modifier.width(12.dp))
                            // The card names its own quality/type
                            // — this source's label, so links in
                            // a multi-source group that differ
                            // by server/variant stay distinct —
                            // with the real container format as
                            // a deliberate second line under it,
                            // never a «· MKV» suffix wrapping
                            // onto its own line or dangling its
                            // separator at the line start under
                            // RTL. An unlabelled direct link
                            // titles itself with just its format
                            // («MKV»), and nothing when even that
                            // is unknown — the size stack and
                            // the badge/arrow still
                            // carry the row. Teaser and
                            // fast-server rows name their numeric
                            // quality when known (label/URL,
                            // or a teaser's probed file
                            // header), never invented. The
                            // title wraps
                            // instead of truncating: at large
                            // fonts the card grows, the stack
                            // beside it stays whole.
                            // A numberless teaser's real
                            // quality from its file header,
                            // probed bounded/cached; null
                            // (label/URL already name it, or
                            // probe failed) keeps the label
                            // exactly as before.
                            val teaserDimensions =
                                rememberTeaserVideoDimensions(source)
                            val (cardTitle, cardFormat) =
                                movieLinkCardLabels(
                                    if (group.quality == null) ""
                                    else formatSourceQualityLabel(
                                        source, language,
                                        teaserDimensions
                                    ).localizeDigitsPreservingCodeTokens(
                                        language
                                    ),
                                    source, language
                                )
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement =
                                    Arrangement.spacedBy(2.dp)
                            ) {
                                if (cardTitle.isNotBlank()) {
                                    Text(cardTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (cardFormat != null) {
                                    Text(cardFormat,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, softWrap = false)
                                }
                            }
                            // Exact size at the card's end side
                            // (left in FA, right in EN), never
                            // truncating. FA spells the unit out
                            // with Persian digits («۱٫۹
                            // گیگابایت»); EN keeps the clean
                            // «1.9 GB». A movie card shows the
                            // size alone — no duration line. A
                            // teaser card stacks its own real
                            // duration under its exact size
                            // («۲ دقیقه» / «2m»), absent when
                            // unknown, never the film's runtime
                            // and never invented.
                            // Round 13: file size from the
                            // description's "حجم:" line (or the
                            // API, if it ever sends one); nothing
                            // shows when no size is known.
                            // Round 122: a teaser has no
                            // description size (its label carries
                            // no numeric quality to match), so
                            // its exact size is probed from the
                            // file server, non-blocking; failure
                            // shows nothing. Its duration is its
                            // measured history duration, else its
                            // own container probe.
                            val isTeaser = isTrailerQuality(source.quality)
                            val teaserDurationMs = rememberSourceDurationMs(
                                source,
                                enabled = isTeaser &&
                                    (trailerHistory?.durationMs ?: 0L) <= 0L,
                                knownDurationMs = trailerHistory?.durationMs,
                                // A teaser has no catalogue
                                // duration fallback: an
                                // extensionless/signed teaser
                                // link is sniffed like a movie
                                // candidate, or it shows no
                                // duration (and its Range total
                                // never records the exact size).
                                allowUnknownFormat = isTeaser
                            )
                            val exactSize = rememberExactSourceSize(
                                source,
                                shouldProbeExactSize(source, episodeContext = false),
                                refreshKey = teaserDurationMs
                            )
                            val sizeText = formatMovieLinkSizeText(
                                CacheUtils.formatSourceSize(
                                    source, language, exactSize
                                ),
                                language
                            )
                            val durationText = movieLinkCardDurationText(
                                isTeaser = isTeaser,
                                teaserDurationText =
                                    formatProbedDurationMs(teaserDurationMs),
                                language = language
                            )
                            if (sizeText != null || durationText != null) {
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    verticalArrangement =
                                        Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    if (sizeText != null) {
                                        Text(sizeText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.End,
                                            maxLines = 1, softWrap = false)
                                    }
                                    if (durationText != null) {
                                        Text(durationText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            MediaLinkArrow()
                        }
                        // Round 121: the teaser card carries its
                        // own watched percent / finished line,
                        // like the movie line above the links
                        // and every episode row.
                        if (isTrailerQuality(source.quality) &&
                            trailerHistory != null) {
                            WatchedProgressLine(
                                trailerHistory, language,
                                modifier = Modifier
                                    .padding(horizontal = 14.dp)
                                    .padding(bottom = 12.dp)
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
 * Watched percent / finished / remaining for one playback
 * record — the movie line above the links and, since round
 * 121, the same line inside the teaser card. One rendering
 * for both, so they can never drift apart.
 */
@Composable
private fun WatchedProgressLine(
    history: PlaybackRecord,
    language: String,
    modifier: Modifier = Modifier
) {
    if (history.durationMs > 0L) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModernProgressBar(
                progress = history.progress,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(
                        R.string.history_progress,
                        (history.progress * 100).toInt()
                    ).localizeDigits(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    if (history.isFinished)
                        stringResource(R.string.history_finished)
                    else stringResource(
                        R.string.history_remaining,
                        formatTime(history.remainingMs)
                    ).localizeDigits(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    } else if (history.isFinished) {
        Text(
            stringResource(R.string.history_finished),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier
        )
    } else if (history.positionMs > 0L) {
        Text(
            stringResource(
                R.string.history_position,
                formatTime(history.positionMs)
            ).localizeDigits(language),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier
        )
    }
}

@Composable
private fun MoviePosterThumbnail(posterUrl: String?, download: Boolean) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier.size(width = 72.dp, height = 54.dp)
            .clip(shape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
            .glassBorder(shape),
        contentAlignment = Alignment.Center
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(model = posterUrl, contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize())
        }
        Box(
            modifier = Modifier.size(28.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (download) Icons.Default.Download
                    else Icons.Default.PlayArrow,
                contentDescription = null, tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
