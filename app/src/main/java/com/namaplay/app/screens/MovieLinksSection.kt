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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.components.MediaLinkArrow
import com.namaplay.app.components.MediaLinkBadge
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
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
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
    trailerHistory: PlaybackRecord? = null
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
                group.quality?.let { quality ->
                    // Round 13: file size next to the quality header when
                    // the group's sources carry one (all sources in a
                    // group share the quality number, hence the size).
                    // Round 18: the header is a Row, not one
                    // concatenated Text — a concatenated
                    // "1080 زیرنویس · 1 GB" reorders under RTL into
                    // "1080 1 · زیرنویس GB". The size is its own LTR
                    // Text so number + unit stay one unit.
                    // Round 22 (F): the "·" must not live inside
                    // that LTR size Text — as its first character it
                    // rendered as the leftmost glyph of the block,
                    // so in FA reading order it landed AFTER the size
                    // ("GB ۷.۹ ."). It is its own element between the
                    // two Texts, so the Row places it between kind
                    // and size in both locales. The decimal dot inside
                    // the size ("۷.۹") is correct and untouched.
                    // The header size is shown only when every source
                    // in the group shares it (Rocky IV: 738 MB dubbed
                    // vs 654 MB subtitled, both 720 — the header must
                    // not show one track's size for both; the
                    // per-source sizes below still show each).
                    val headerSize = group.sources
                        .mapNotNull { CacheUtils.formatSourceSize(it, language) }
                        .distinct().singleOrNull()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            // Round 122: a teaser group header
                            // carries the numeric quality when
                            // the label or (reliably) the URL
                            // names one («تیزر · ۷۲۰»); other
                            // groups render exactly as before.
                            if (group.sources.all { isTrailerQuality(it.quality) } &&
                                group.sources.map {
                                    formatSourceQualityLabel(it, language)
                                }.distinct().size == 1
                            ) formatSourceQualityLabel(group.sources.first(), language)
                            else formatQuality(quality, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (headerSize != null) {
                            Text(
                                "·",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                Text(
                                    headerSize,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.wrapContentWidth()
                                )
                            }
                        }
                    }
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
                            MediaLinkBadge()
                            Spacer(Modifier.width(12.dp))
                            Text(if (group.quality == null)
                                stringResource(R.string.movie_direct_link_number, index + 1)
                                    .localizeDigitsPreservingCodeTokens(language)
                                else stringResource(R.string.media_link_number, index + 1,
                                    // Round 122: teaser rows name
                                    // their numeric quality when
                                    // known (label/URL), never invented.
                                    if (isTrailerQuality(source.quality))
                                        formatSourceQualityLabel(source, language)
                                    else formatQuality(group.quality, language))
                                    .localizeDigitsPreservingCodeTokens(language),
                                // Round 22 (E): the row used plain
                                // localizeDigits after formatQuality,
                                // which localised the digits of a
                                // space-separated codec token too
                                // ("1080 x265" -> "۱۰۸۰ x۲۶۵"). The
                                // token-aware pass localises the link
                                // number and the quality digits and
                                // leaves codec tokens Latin, so the
                                // row matches the header exactly.
                                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                                // Round 20: two lines — the link title
                                // truncated mid-word at one line
                                // ("Link 1 · 720 زیرنوی…", Fiddler /
                                // Paradiso); the size suffix stays on
                                // its own LTR Text beside it.
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            // Round 13: file size from the description's
                            // "حجم:" line (or the API, if it ever sends
                            // one); nothing shows when no size is known.
                            // Round 122: a teaser has no description
                            // size (its label carries no numeric
                            // quality to match), so its exact size
                            // is probed from the file server,
                            // non-blocking; failure shows nothing.
                            val exactSize = rememberExactSourceSize(
                                source, shouldProbeExactSize(source, episodeContext = false)
                            )
                            CacheUtils.formatSourceSize(source, language, exactSize)
                                ?.let { sizeText ->
                                Spacer(Modifier.width(8.dp))
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides LayoutDirection.Ltr
                                ) {
                                    Text(sizeText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1)
                                }
                            }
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
