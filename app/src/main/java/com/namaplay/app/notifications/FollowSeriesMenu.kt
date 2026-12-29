package com.namaplay.app.notifications

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.toSeries
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.StorageUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import com.namaplay.app.components.MenuActionIcon

/**
 * Round 49 (item 4) — "follow this series / notify me of new episodes"
 * in the long-press menus, wired to the exact same device-only system
 * as the round-48 bell on the series details header: same
 * [FollowedSeriesStore], silent baseline on first follow (a menu follow
 * has no loaded seasons, so the baseline stays null and the first
 * background check sets it without notifying — see
 * [FollowedSeries.lastSeenTotalEpisodes]), POST_NOTIFICATIONS requested
 * in context on first follow, and [NewEpisodeNotifications.syncSchedule]
 * after every toggle (enqueue when at least one series is followed,
 * cancel when none is).
 *
 * A target exists only for series: the factories below return null for
 * movies, so a movie menu can never show the option. On TV the menu
 * item renders nothing — notifications are hidden/no-op there (round
 * 48: no bell, no Settings entry, no schedule), so a follow option
 * would be a dead end.
 */
data class SeriesFollowTarget(
    val seriesId: Int,
    val title: String,
    val faTitle: String? = null,
    val posterUrl: String = "",
    /** Release year / countries when the surface knows them,
     * stored on the followed record so Continue Watching can
     * heal a pre-year-capture record without replay. */
    val year: Int = 0,
    val countries: List<Country> = emptyList(),
    /**
     * Full series to refresh the details cache file with on follow, when
     * the surface has it (poster grids, favourites). A notification tap
     * opens details from that file; when it is absent (Continue
     * Watching / history carry only title + poster) the details screen
     * falls back to the followed-series record, so following still
     * works — the cache refresh is a bonus, not a requirement.
     */
    val cacheSeries: (() -> Series)? = null
) {
    companion object {
        fun fromSeries(series: Series): SeriesFollowTarget = SeriesFollowTarget(
            seriesId = series.id,
            title = series.title,
            faTitle = series.faTitle,
            posterUrl = series.image,
            year = series.year,
            countries = series.country,
            cacheSeries = { series }
        )

        /** Search / country poster: series only (`type` is "serie"). */
        fun fromPoster(poster: Poster): SeriesFollowTarget? =
            if (!poster.isSeries()) null else SeriesFollowTarget(
                seriesId = poster.id,
                title = poster.title,
                faTitle = poster.faTitle,
                posterUrl = poster.image,
                year = poster.year,
                countries = poster.country,
                cacheSeries = { poster.toSeries() }
            )

        fun fromFavorite(favorite: FavoriteItem): SeriesFollowTarget? =
            if (favorite.type != "series") null else SeriesFollowTarget(
                seriesId = favorite.id,
                title = favorite.title,
                faTitle = favorite.faTitle,
                posterUrl = favorite.image,
                year = favorite.year,
                countries = favorite.country,
                cacheSeries = { favorite.toSeries() }
            )

        /** Continue Watching / history entry: no full series to cache. */
        fun fromPlayback(entry: PlaybackRecord): SeriesFollowTarget? =
            if (entry.type != "series") null else SeriesFollowTarget(
                seriesId = entry.contentId,
                title = entry.title,
                faTitle = entry.faTitle,
                posterUrl = entry.image,
                year = entry.year,
                countries = entry.countries
            )
    }
}

/**
 * Toggles following for one series; returns the new followed state.
 * The optional baseline is the details bell's already-loaded seasons
 * snapshot — menu follows pass null and baseline silently on the first
 * background check instead.
 */
typealias SeriesFollowToggle =
    (SeriesFollowTarget, NewEpisodeDetector.EpisodeSnapshot?) -> Boolean

/**
 * The one follow/unfollow action, shared by the details bell and every
 * long-press menu item so the two can never drift: store write, details
 * cache refresh, scheduler sync, toast, and the in-context
 * POST_NOTIFICATIONS request on first follow (never on cold start; if
 * denied, following still works and a toast explains).
 *
 * Call this at card/screen level, NOT inside dropdown-menu content:
 * the permission launcher must stay registered after the menu closes,
 * or its result (and the granted/denied toast) is lost.
 */
@Composable
fun rememberSeriesFollowToggle(): SeriesFollowToggle {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Round 112: "granted" alone is not success — the app
        // switch or the channel may still block alerts. Only
        // promise notifications when they can really post;
        // otherwise point at system settings (the Followed
        // series screen carries the button for it).
        val canPost = granted &&
            NewEpisodeNotifications.canPostNotifications(context)
        Toast.makeText(
            context,
            context.getString(
                if (canPost) R.string.following_started
                else R.string.notifications_permission_denied
            ),
            Toast.LENGTH_LONG
        ).show()
    }
    return remember(context, permissionLauncher) {
        { target, baseline ->
            if (FollowedSeriesStore.isFollowed(context, target.seriesId)) {
                FollowedSeriesStore.unfollow(context, target.seriesId)
                NewEpisodeNotifications.syncSchedule(context)
                Toast.makeText(
                    context,
                    context.getString(R.string.following_stopped),
                    Toast.LENGTH_SHORT
                ).show()
                false
            } else {
                FollowedSeriesStore.follow(
                    context,
                    FollowedSeries(
                        seriesId = target.seriesId,
                        title = target.title,
                        faTitle = target.faTitle,
                        posterUrl = target.posterUrl,
                        year = target.year,
                        countries = target.countries,
                        // Round 93 audit: an empty snapshot (total
                        // 0) is no baseline — storing it made the
                        // next check report every existing episode
                        // as new. Null baselines silently instead.
                        lastSeenTotalEpisodes = baseline
                            ?.takeIf { it.totalEpisodes > 0 }?.totalEpisodes,
                        lastSeenSeason = baseline
                            ?.takeIf { it.totalEpisodes > 0 }?.latestSeason,
                        lastSeenEpisode = baseline
                            ?.takeIf { it.totalEpisodes > 0 }?.latestEpisode,
                        lastCheckedAt = if (baseline != null &&
                            baseline.totalEpisodes > 0) {
                            System.currentTimeMillis()
                        } else 0L
                    )
                )
                // Refresh the details cache file when the full series
                // is at hand: a notification tap opens details from
                // that file, and the bounded cache may have evicted it
                // since the series was last opened.
                target.cacheSeries?.let { StorageUtils.saveSeriesToFile(context, it()) }
                NewEpisodeNotifications.syncSchedule(context)
                // Round 112: ask only when the grant itself is
                // missing. When it is held but the app switch /
                // channel blocks alerts (or pre-33 with the
                // switch off), re-asking returned "granted"
                // instantly and claimed success; say plainly
                // that system settings must allow alerts.
                when (NewEpisodeNotifications.permissionAction(context)) {
                    NewEpisodeNotifications.PermissionAction.REQUEST_PERMISSION ->
                        permissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    NewEpisodeNotifications.PermissionAction.OPEN_SETTINGS ->
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.notifications_permission_denied
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    NewEpisodeNotifications.PermissionAction.NONE ->
                        Toast.makeText(
                            context,
                            context.getString(R.string.following_started),
                            Toast.LENGTH_LONG
                        ).show()
                }
                true
            }
        }
    }
}

/**
 * The follow/unfollow item for a series long-press menu, labelled by
 * the current state («دنبال کردن قسمت‌های جدید» / «لغو دنبال کردن
 * قسمت‌های جدید», the round-48 bell strings). Renders nothing on TV.
 * [toggle] comes from [rememberSeriesFollowToggle] hoisted by the card
 * (see its KDoc); [onDone] closes the menu.
 */
@Composable
fun FollowSeriesMenuItem(
    target: SeriesFollowTarget,
    toggle: SeriesFollowToggle,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (remember(context) { DeviceUtils.isTv(context) }) return
    // Read fresh on every composition: the menu content composes when
    // the menu opens, so the label always reflects the current state
    // (followed from the bell, another menu, or Settings meanwhile).
    val isFollowed = FollowedSeriesStore.isFollowed(context, target.seriesId)
    DropdownMenuItem(
        text = {
            Text(stringResource(
                if (isFollowed) R.string.unfollow_new_episodes
                else R.string.follow_new_episodes
            ))
        },
        // Round 69 (item 9): bell state icon, like the details bell.
        leadingIcon = {
            MenuActionIcon(
                if (isFollowed) Icons.Default.NotificationsOff
                else Icons.Default.Notifications
            )
        },
        modifier = modifier,
        onClick = {
            onDone()
            toggle(target, null)
        }
    )
}
