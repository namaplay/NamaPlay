package com.namaplay.app.notifications

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Series
import com.namaplay.app.components.detailsGlassDisc
import com.namaplay.app.utils.DeviceUtils

/**
 * Round 48 (item 5) — bell toggle on the series details header.
 *
 * Following is device-only. The POST_NOTIFICATIONS permission is
 * requested here, in context, the first time the user follows a series
 * (never on cold start); if it is denied, following still works and a
 * toast explains that notifications need the permission. Hidden on TV
 * (no notification surface, no permission prompt there).
 *
 * [seasons]/[seasonsLoaded] supply the baseline episode count so
 * existing episodes never notify; when seasons have not loaded yet the
 * baseline stays null and the first background check sets it silently.
 *
 * Round 49 (item 1) — frameless, exactly like the favourite heart next
 * to it: a plain [IconButton] with the heart's 16dp padding, no
 * background disc / border / container (the round-48 bell sat on a
 * CircleShape disc — primaryContainer when followed, surface at 80%
 * otherwise — which read as a frame the heart does not have). Same
 * touch target and icon size as the heart, filled icon + primary tint
 * when followed, outline icon + onSurface tint when not, mirroring the
 * heart's filled/outline + primary/onSurface states. The caller keeps
 * the 56dp end offset that spaces it from the heart.
 */
@Composable
fun FollowSeriesButton(
    series: Series,
    seasons: List<Season>,
    seasonsLoaded: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (remember(context) { DeviceUtils.isTv(context) }) return

    var isFollowed by remember(series.id) {
        mutableStateOf(FollowedSeriesStore.isFollowed(context, series.id))
    }
    // Round 49 (item 4): the same toggle action the long-press menu
    // items use, so bell and menus share store/scheduler/permission.
    val toggleFollow = rememberSeriesFollowToggle()

    IconButton(
        onClick = {
            val baseline = if (!isFollowed && seasonsLoaded) {
                NewEpisodeDetector.snapshotOf(seasons)
            } else null
            isFollowed = toggleFollow(SeriesFollowTarget.fromSeries(series), baseline)
        },
        // Round 93: glass disc like back/heart.
        modifier = modifier.padding(16.dp).detailsGlassDisc()
    ) {
        Icon(
            imageVector = if (isFollowed) Icons.Default.Notifications
            else Icons.Outlined.NotificationsNone,
            contentDescription = stringResource(
                if (isFollowed) R.string.unfollow_new_episodes
                else R.string.follow_new_episodes
            ),
            tint = if (isFollowed) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
