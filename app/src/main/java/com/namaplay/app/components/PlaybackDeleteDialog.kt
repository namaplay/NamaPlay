package com.namaplay.app.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.PlaybackDeleteOrigin
import com.namaplay.app.data.model.PlaybackKey
import com.namaplay.app.data.model.preselectedDeleteKeys
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.formatTime
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.isMeaningful
import com.namaplay.app.utils.localizeDigits

/**
 * Round 80, item 1 — the one delete confirm behind every Continue
 * Watching / Last Watched card (Home row, آخرین تماشاها phone + TV).
 *
 * A movie or a single-episode series keeps the simple confirm.
 * A series with several episodes in the history lists every
 * episode (season/episode label + progress, or تمام‌شده) with a
 * checkbox each and a select-all row. Round 82, item 8: the
 * initial ticks follow [origin] — unfinished only from
 * ادامه تماشا/ناتمام, finished only from تمام‌شده — and the
 * user can change them; unticked records keep their progress.
 * Round 82, item 9: a movie + trailer group lists فیلم and
 * تیزر as the two checkbox rows (distinct keys, so ticking the
 * trailer alone deletes only the trailer). Delete is disabled
 * with nothing checked. Only the checked keys reach
 * [onConfirm]; the caller removes exactly those records.
 */
@Composable
fun PlaybackDeleteDialog(
    title: String,
    icon: ImageVector,
    displayTitle: String,
    /** Every episode behind the card, season/episode order. */
    episodes: List<PlaybackRecord>,
    /** Section the delete was opened from; drives preselection. */
    origin: PlaybackDeleteOrigin = PlaybackDeleteOrigin.UNFINISHED,
    /** Simple-confirm body for a movie / single episode. */
    simpleConfirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (List<PlaybackKey>) -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    var selected by remember(episodes, origin) {
        mutableStateOf(preselectedDeleteKeys(episodes, origin))
    }
    val isMovieTrailer = episodes.size > 1 && episodes.any { it.isTrailer }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title, icon, destructive = true) },
        text = {
            if (episodes.size <= 1) {
                Column {
                    // Trailer-only: name it, so the confirm never
                    // reads as deleting the movie itself.
                    if (episodes.firstOrNull()?.isTrailer == true) {
                        Text(
                            stringResource(R.string.playback_trailer_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(simpleConfirmText)
                }
            } else {
                Column {
                    Text(
                        if (isMovieTrailer) stringResource(
                            R.string.playback_delete_choose_movie_trailer
                        ) else stringResource(
                            R.string.playback_delete_choose_episodes, displayTitle
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    val allSelected = selected.size == episodes.size
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .tvFocusBorder()
                            .clickable {
                                selected = if (allSelected) emptySet()
                                else episodes.map { it.key }.toSet()
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TriStateCheckbox(
                            state = when {
                                allSelected -> ToggleableState.On
                                selected.isEmpty() -> ToggleableState.Off
                                else -> ToggleableState.Indeterminate
                            },
                            onClick = null
                        )
                        Text(
                            stringResource(
                                if (isMovieTrailer) R.string.playback_delete_select_all_items
                                else R.string.playback_delete_select_all
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(episodes, key = { it.key.toString() }) { episode ->
                            val checked = episode.key in selected
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable {
                                        selected = if (checked) selected - episode.key
                                        else selected + episode.key
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // The row is the only focus target; OK toggles it.
                                Checkbox(checked = checked, onCheckedChange = null)
                                Column(Modifier.padding(start = 4.dp)) {
                                    Text(
                                        playbackEpisodeLabel(episode, language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        playbackEpisodeProgress(episode, language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.tvFocusBorder(CircleShape),
                enabled = episodes.size <= 1 || selected.isNotEmpty(),
                onClick = {
                    // Season/episode order, whatever was ticked first.
                    onConfirm(episodes.filter { it.key in selected }.map { it.key })
                }
            ) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}

/** «فصل دوم زیرنویس · قسمت ۲» from the stored titles; a missing or
 * literal-"null" episode title falls back to the episode id. */
@Composable
private fun playbackEpisodeLabel(episode: PlaybackRecord, language: String): String {
    // Movie + trailer rows are named, never «قسمت ۰».
    if (episode.type == "movie") return stringResource(
        if (episode.isTrailer) R.string.playback_trailer_label else R.string.card_movie
    )
    val parts = listOfNotNull(
        episode.seasonTitle.takeIf { it.isMeaningful() },
        episode.episodeTitle.takeIf { it.isMeaningful() }
    )
    val label = if (parts.isNotEmpty()) parts.joinToString(" · ")
    else stringResource(
        R.string.playback_episode_label,
        (episode.episodeId ?: 0).toString()
    )
    return label.localizeDigits(language)
}

@Composable
private fun playbackEpisodeProgress(episode: PlaybackRecord, language: String): String {
    val text = when {
        episode.isFinished -> stringResource(R.string.history_finished)
        episode.durationMs > 0L -> stringResource(
            R.string.history_progress, (episode.progress * 100).toInt()
        )
        episode.positionMs > 0L -> stringResource(
            R.string.history_position, formatTime(episode.positionMs)
        )
        else -> stringResource(R.string.history_unfinished)
    }
    return text.localizeDigits(language)
}
