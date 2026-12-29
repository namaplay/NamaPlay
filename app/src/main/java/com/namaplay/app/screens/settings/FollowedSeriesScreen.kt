package com.namaplay.app.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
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
import com.namaplay.app.navigation.bottomBarClearance
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.components.CardTitleText
import com.namaplay.app.components.SettingsCardShape
import com.namaplay.app.components.SettingsIconDisc
import com.namaplay.app.components.SettingsSubPage
import com.namaplay.app.notifications.FollowedSeries
import com.namaplay.app.notifications.FollowedSeriesStore
import com.namaplay.app.notifications.NewEpisodeNotifications
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeTitleDigits

/**
 * Round 48 (item 5) — followed series management (Settings sub-page,
 * phone only; the Settings entry is hidden on TV). Tapping a row opens
 * the series details; the bell-off button unfollows. Following itself
 * happens from the bell on the series details header.
 */
@Composable
fun FollowedSeriesScreen(navController: NavController?) {
    val context = LocalContext.current
    var followed by remember { mutableStateOf(FollowedSeriesStore.loadAll(context)) }
    // Round 112: re-read on resume — returning from the
    // system notification settings (the button below) must
    // clear/raise the warning at once, and a follow/unfollow
    // made elsewhere must show. Before, both were read once
    // on entry, so fixing notifications in settings still
    // showed "notifications are off" here.
    var canPost by remember {
        mutableStateOf(NewEpisodeNotifications.canPostNotifications(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                followed = FollowedSeriesStore.loadAll(context)
                canPost = NewEpisodeNotifications
                    .canPostNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsSubPage(
        title = stringResource(R.string.followed_series_title),
        navController = navController,
        icon = Icons.Default.Notifications
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Round 54, item 1: + navigation-bar clearance (bottomBarClearance).
            contentPadding = PaddingValues(
                start = 16.dp, top = 8.dp, end = 16.dp,
                bottom = 8.dp + bottomBarClearance()
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "followed-hint") {
                Text(
                    text = stringResource(R.string.followed_series_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Round 93 audit: permission denied/revoked used to
                // fail silently — following worked, baselines
                // advanced, no alert could ever appear. Say so,
                // with the way to fix it. Re-read on every entry.
                if (followed.isNotEmpty() && !canPost) {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassFill(
                                MaterialTheme.colorScheme.errorContainer))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.followed_series_notifications_off),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        TextButton(onClick = {
                            val intent = if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                            ) {
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(
                                        Settings.EXTRA_APP_PACKAGE,
                                        context.packageName
                                    )
                            } else {
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + context.packageName)
                                )
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                // No settings surface (rare ROM):
                                // the warning text still stands.
                            }
                        }) {
                            Text(stringResource(
                                R.string.followed_series_open_notification_settings))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            if (followed.isEmpty()) {
                item(key = "followed-empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SettingsIconDisc(
                                Icons.Default.NotificationsOff,
                                discSize = 56.dp, iconSize = 28.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.followed_series_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(followed, key = { it.seriesId }) { series ->
                    FollowedSeriesRow(
                        series = series,
                        onOpen = {
                            navController?.navigate("single_series/${series.seriesId}")
                        },
                        onUnfollow = {
                            FollowedSeriesStore.unfollow(context, series.seriesId)
                            followed = FollowedSeriesStore.loadAll(context)
                            NewEpisodeNotifications.syncSchedule(context)
                            Toast.makeText(
                                context,
                                context.getString(R.string.following_stopped),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FollowedSeriesRow(
    series: FollowedSeries,
    onOpen: () -> Unit,
    onUnfollow: () -> Unit
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val displayTitle = TitleLanguage.displayTitle(
        TitleLanguage.isPersianTitlesEnabled(context), series.title, series.faTitle
    ).ifBlank { series.title.localizeTitleDigits(language) }

    val latestText = when {
        series.lastSeenSeason != null && series.lastSeenEpisode != null ->
            stringResource(
                R.string.followed_series_latest_known,
                series.lastSeenSeason, series.lastSeenEpisode
            )
        (series.lastSeenTotalEpisodes ?: 0) > 0 -> stringResource(
            R.string.followed_series_episodes_known,
            series.lastSeenTotalEpisodes!!
        )
        else -> null
    }?.localizeDigits(language)

    Card(
        onClick = onOpen,
        shape = SettingsCardShape,
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surface)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = series.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 48.dp, height = 72.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Round 78, items 2 + 6: script-direction title,
                // two lines then ellipsis (see CardTitleText.kt).
                CardTitleText(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                if (latestText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = latestText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onUnfollow,
                modifier = Modifier.clip(CircleShape)
                    .background(chromePillColor())
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsOff,
                    contentDescription = stringResource(R.string.unfollow_series),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
