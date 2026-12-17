package com.namaplay.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.namaplay.app.MainActivity
import com.namaplay.app.R
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.localizeDigits
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.TimeUnit

/**
 * Round 48 (item 5) — scheduling + posting for new-episode
 * notifications. Device-only: WorkManager periodic check, local
 * notification, no account and no push service.
 *
 * Honest limit: the check is periodic (every [CHECK_INTERVAL_HOURS]
 * hours, and Android may defer it further to save battery), so a new
 * episode is announced within hours, not instantly.
 */
object NewEpisodeNotifications {

    const val CHECK_INTERVAL_HOURS = 6L
    private const val UNIQUE_WORK_NAME = "new_episode_check"
    private const val CHANNEL_ID = "new_episodes"

    /** Intent extra carrying the series a notification tap should open. */
    const val EXTRA_OPEN_SERIES_ID = "open_series_id"

    /**
     * Enqueues the periodic check when at least one series is followed,
     * cancels it when none is. Called on app start, after follow and
     * after unfollow, so the schedule always matches the followed list.
     * TV never schedules (no notification surface / permission prompt).
     */
    fun syncSchedule(context: Context) {
        val appContext = context.applicationContext
        if (DeviceUtils.isTv(appContext)) return
        val workManager = WorkManager.getInstance(appContext)
        if (FollowedSeriesStore.loadAll(appContext).isEmpty()) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(
            CHECK_INTERVAL_HOURS, TimeUnit.HOURS
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        // KEEP: re-syncing on every app start must not push the next
        // check another 6 hours out each time.
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /** True when a notification may actually be shown right now. */
    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Posts the "new episode" notification for one series. Re-checks
     * the permission at post time: if the user revoked it after
     * following, this silently does nothing (following still works;
     * the baseline has already advanced, so no stale burst appears if
     * permission is granted again later).
     */
    fun postNewEpisode(
        context: Context,
        followed: FollowedSeries,
        newCount: Int,
        snapshot: NewEpisodeDetector.EpisodeSnapshot
    ) {
        val appContext = context.applicationContext
        if (DeviceUtils.isTv(appContext)) return
        if (!canPostNotifications(appContext)) return
        // Residual of the round-54 "Poster downloaded" fix:
        // this runs from WorkManager with the applicationContext, which
        // is never locale-wrapped (only activities are), so the body
        // and channel name resolved in the system language instead of
        // the app language. Resolve strings through a wrapped context.
        val localizedContext = LanguageUtils.wrapContext(appContext)
        ensureChannel(localizedContext)

        val language = LanguageUtils.getSavedLanguage(appContext)
        val displayTitle = TitleLanguage.displayTitle(
            TitleLanguage.isPersianTitlesEnabled(appContext),
            followed.title,
            followed.faTitle
        ).ifBlank { followed.title }

        val body = when {
            newCount > 1 -> localizedContext.getString(
                R.string.new_episode_body_count, newCount
            )
            snapshot.latestSeason != null && snapshot.latestEpisode != null ->
                localizedContext.getString(
                    R.string.new_episode_body_season_episode,
                    snapshot.latestSeason, snapshot.latestEpisode
                )
            else -> localizedContext.getString(R.string.new_episode_body_generic)
        }.localizeDigits(language)

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SERIES_ID, followed.seriesId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            followed.seriesId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_new_episode)
            .setContentTitle(displayTitle.localizeDigits(language))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            // One notification per series: a later episode replaces the
            // earlier unread one instead of stacking.
            NotificationManagerCompat.from(appContext)
                .notify(followed.seriesId, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // No early return when the channel exists: re-creating it with
        // the same id only refreshes the (localized) name/description
        // and keeps the user's own channel settings, so switching the
        // app language also renames the channel in system settings.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.new_episode_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.new_episode_channel_desc)
            }
        )
    }
}

/**
 * Series id a notification tap asked to open. MainActivity feeds it
 * from the launch/new intent; the navigation host consumes it once the
 * splash screen is gone (navigating during splash would be popped by
 * the splash timeout).
 */
object SeriesDeepLink {
    val pendingSeriesId = MutableStateFlow<Int?>(null)

    fun request(seriesId: Int) {
        if (seriesId > 0) pendingSeriesId.value = seriesId
    }

    fun consume() {
        pendingSeriesId.value = null
    }
}
