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
import com.namaplay.app.utils.localizeTitleDigits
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
     * Round 110: notification ids live in their own range.
     * The raw series id was used before, which collides with
     * the download notifications (progress pool 41980-41999,
     * paused/finished 42000-107535) whenever a series id
     * falls in those ranges — one post silently replaced the
     * other. Base + series id stays unique per series and
     * disjoint from every download id.
     */
    internal const val NOTIFICATION_ID_BASE = 500_000

    internal fun notificationIdFor(seriesId: Int): Int =
        NOTIFICATION_ID_BASE + seriesId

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

    /** What the follow action should do about notifications. */
    enum class PermissionAction {
        /** Alerts can be posted; nothing to ask. */
        NONE,

        /** API 33+ grant missing: ask for POST_NOTIFICATIONS. */
        REQUEST_PERMISSION,

        /**
         * The grant is held (or not needed pre-33) but alerts
         * still cannot post — app switch off or channel
         * blocked. Only system settings can fix this; asking
         * for the permission again returns "granted" at once
         * and used to report success while alerts stayed off.
         */
        OPEN_SETTINGS
    }

    /**
     * Round 112: pure decision behind [permissionAction], so
     * every gate combination is unit-testable. A missing
     * grant is asked for first even if the switch is also
     * off; the launcher callback re-checks and then points
     * at system settings if alerts still cannot post.
     */
    internal fun permissionAction(
        sdkInt: Int,
        permissionGranted: Boolean,
        notificationsEnabled: Boolean,
        channelBlocked: Boolean
    ): PermissionAction = when {
        (sdkInt < Build.VERSION_CODES.TIRAMISU || permissionGranted) &&
            notificationsEnabled && !channelBlocked ->
            PermissionAction.NONE
        sdkInt >= Build.VERSION_CODES.TIRAMISU && !permissionGranted ->
            PermissionAction.REQUEST_PERMISSION
        else -> PermissionAction.OPEN_SETTINGS
    }

    fun permissionAction(context: Context): PermissionAction =
        permissionAction(
            sdkInt = Build.VERSION.SDK_INT,
            permissionGranted = Build.VERSION.SDK_INT <
                Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED,
            notificationsEnabled = NotificationManagerCompat
                .from(context).areNotificationsEnabled(),
            channelBlocked = Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O &&
                context.getSystemService(NotificationManager::class.java)
                    ?.getNotificationChannel(CHANNEL_ID)
                    ?.importance == NotificationManager.IMPORTANCE_NONE
        )

    /**
     * True when a notification may actually be shown right
     * now: grant (API 33+), app switch and channel all open
     * (round 110 gates, round 112 decision in
     * [permissionAction]).
     */
    fun canPostNotifications(context: Context): Boolean =
        permissionAction(context) == PermissionAction.NONE

    /**
     * Posts the "new episode" notification for one series and
     * reports whether it was actually posted. Round 112: the
     * worker advances the baseline ONLY on true — before, a
     * revoked permission / off switch / blocked channel
     * silently swallowed the alert while the baseline moved
     * past it, so that episode was never announced even
     * after notifications were turned back on. On false the
     * next check re-detects (with a growing count) and posts
     * once alerts can appear again.
     */
    fun postNewEpisode(
        context: Context,
        followed: FollowedSeries,
        newCount: Int,
        snapshot: NewEpisodeDetector.EpisodeSnapshot
    ): Boolean {
        val appContext = context.applicationContext
        if (DeviceUtils.isTv(appContext)) return false
        if (!canPostNotifications(appContext)) return false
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
        ).ifBlank { followed.title.localizeTitleDigits(language) }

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
            // Round 110: PendingIntent identity ignores extras,
            // so a unique data URI names this series; without
            // it, this tap could alias another MainActivity
            // pending intent (e.g. open-Downloads) that shares
            // the request code.
            data = android.net.Uri.parse(
                "namaplay://series/${followed.seriesId}"
            )
            putExtra(EXTRA_OPEN_SERIES_ID, followed.seriesId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationIdFor(followed.seriesId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_new_episode)
            .setContentTitle(displayTitle)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return try {
            // One notification per series: a later episode replaces the
            // earlier unread one instead of stacking.
            NotificationManagerCompat.from(appContext)
                .notify(notificationIdFor(followed.seriesId), notification)
            true
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
            false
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
