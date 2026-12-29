package com.namaplay.app.downloads

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.namaplay.app.MainActivity
import com.namaplay.app.R
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeTitleDigits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Round 100 — foreground service hosting the download engine.
 *
 * The transfers themselves run in [DownloadManager]; this service
 * exists so Android keeps the process alive (dataSync FGS) and the
 * user sees progress with pause/resume/cancel actions. It starts
 * when a download is queued, mirrors the records flow into one
 * ongoing notification, and stops itself when nothing is queued or
 * downloading. START_STICKY: if the system kills it mid-download,
 * the restart re-queues from the persisted records/partials.
 *
 * Notification permission: POST_NOTIFICATIONS is declared in
 * the manifest and requested contextually by the Downloads
 * screen when a download is active and the grant is missing
 * (round 102 — before, only first Follow Series ever asked,
 * so download notifications silently never showed for anyone
 * else). Without the grant the FGS still runs — Android just
 * hides its notification — and progress stays visible in-app.
 *
 * Round 103: still no notification during/after a download on
 * Jason's phone with the in-app toggle on. The remaining cause
 * was channel importance, not the service or the grant path:
 * the progress notification lived on the round-100 channel at
 * IMPORTANCE_LOW, which Samsung files under the collapsed
 * "silent" section at the very bottom of the shade with no
 * status-bar icon — present in name, invisible in practice —
 * and a channel's importance can never be raised after
 * creation, so round 102's re-creation at LOW changed nothing.
 * The finished alert was only IMPORTANCE_DEFAULT (no heads-up,
 * easy to miss entirely). Both now use fresh channel ids:
 * progress at DEFAULT importance but with sound/vibration
 * removed from the channel itself (visible in the main shade
 * + status bar, still silent), finished at HIGH so it
 * actually alerts. The old LOW channel is kept solely as the
 * minimal notification Android forces while downloading when
 * the user turned download notifications off in-app.
 *
 * Round 104: Jason — after a download starts the notification
 * showed only a percent, missing the essential info. The
 * builder did append speed/ETA, but everything lived in ONE
 * collapsed content line with no expanded (BigText) form, no
 * downloaded/total size at all, and no sub-text: on OneUI's
 * collapsed row the percent was what survived, and expanding
 * showed the same single line. The content is now built by
 * [downloadNotificationContent]: title, percent + size +
 * speed on the collapsed line, ETA in the sub-text, and a
 * multi-line expanded text (status, size, speed, ETA) — the
 * same bidi-isolated tokens the Downloads screen uses.
 * Refreshes follow the engine's 500ms cadence (Jason:
 * percent/info arrived late, long after MBs had downloaded;
 * a 1s throttle plus a late first tick made the shade lag
 * the in-app card),
 * with a trailing post so the last tick is never lost, and
 * immediate posts on status/current-download changes.
 * Pausing from the shade now leaves a paused notification
 * with Resume/Cancel (before, the service stopped and the
 * notification simply vanished — no way back from the
 * shade), finished/failed alerts carry size/reason, and
 * tapping any download notification opens Downloads
 * ([DownloadsDeepLink]), not just the app.
 *
 * Round 105: pausing IN-APP still made the notification
 * vanish (only a shade pause left the Resume alert behind),
 * swiping the app from Recents had no explicit protection,
 * the shade could freeze if a flow emission was missed, and
 * long mixed fa/en titles / the status+ETA sub-text
 * truncated or reordered. Now the manager posts the paused
 * Resume/Cancel notification on EVERY user-pause landing
 * (in-app, shade, pause-all), the service declares
 * stopWithTask=false and answers onTaskRemoved by keeping
 * active work running (never cancelling it), a periodic
 * tick re-posts progress as a backstop to the flow
 * collector (and stale speed/ETA drop instead of freezing),
 * and titles are cleaned, middle-truncated (head + episode/
 * year tail kept, full title in the expanded text) and
 * bidi-isolated, with a short ETA-only sub-text.
 *
 * Round 106: one shared progress notification cannot serve
 * 2–3 concurrent downloads — only the first was visible and
 * only it had shade actions; the others were invisible and
 * uncontrollable from the shade, and a pause/cancel of a
 * running job left its notification saying "Downloading…"
 * (with a live-looking Pause) until the job happened to
 * land. Now every downloading record (plus a resuming queued
 * one, plus the first queued when nothing is downloading)
 * gets its OWN progress notification: a distinct allocated
 * id, its own title/percent/speed/ETA and its own
 * Pause/Cancel actions. The foreground-service notification
 * IS the first of those (no duplicate summary beside it);
 * the rest are posted alongside and re-synced as one set —
 * stale ids cancelled, unchanged children not re-posted —
 * by [DownloadNotifications.syncProgressNotifications],
 * which the no-service fallback posts verbatim, so the
 * shade looks the same with or without the service.
 * Pause/cancel/resume mark a transitional state the moment
 * they are tapped ([DownloadTransitionalState]): the
 * notification immediately reads paused/cancelled/queued
 * with honest actions, and the landing (paused alert /
 * cleanup / downloading) replaces it under the same id
 * discipline. Background/recents behaviour is unchanged in
 * kind and now re-asserts the whole set.
 *
 * Round 107: Jason's recording — the paused notification's
 * Resume/Cancel (and Pause/Cancel/Resume generally, in-app,
 * backgrounded and closed) did nothing, and swiping from
 * Recents killed the download despite stopWithTask=false.
 * Both traced to the same fragility: every button was a
 * getForegroundService PendingIntent, so every tap had to
 * (re)start this service from the background before it
 * could act — impossible for a paused download with no
 * service running when the background FGS start is refused,
 * and racy against this service's own plain stop calls
 * when it was running — and a service whose startForeground
 * had been refused stopped itself, leaving the transfer in
 * a killable background process that a Recents swipe then
 * took down, fallback notification and all. Buttons now
 * broadcast to [DownloadActionReceiver] (explicit,
 * exported=false, unique data URI + request code per
 * download+action), which loads the records, acts in the
 * manager and only then raises this service; the fallback
 * posts the identical buttons. Here, every stop is scoped
 * to the latest start id (a queued start can no longer be
 * swallowed by an older stop decision), a refused
 * startForeground no longer stops the service while work
 * is active (the fallback owns the shade, the periodic
 * tick retries the assertion, and the manager re-raises
 * the service throttled), direct posts can never cancel
 * the live foreground primary out from under the service,
 * and onTaskRemoved re-asserts immediately and again after
 * a beat, in case the OEM tears the task down around the
 * callback.
 *
 * Round 113: the player panic (quick-exit) button is a task
 * removal like a Recents swipe, NOT a download stop. Round
 * 112 parked downloads as PAUSED, stopped this service and
 * cleared its notifications on panic; Jason reported the
 * notification gone and the download stopped/paused after
 * panic. Now panic force-re-asserts this service before
 * finishing/removing the task (see
 * DownloadManager.ensureDownloadsKeepRunning), onTaskRemoved
 * keeps active work running and re-asserts the notification
 * set, no start answers NOT_STICKY for panic, and onDestroy
 * hands active/waiting work to the fallback + throttled
 * re-raise exactly as for any other service stop. The
 * process is never killed on this path.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collectJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    // The flow collector emits immediately on subscribe, before
    // onStartCommand has run the action that creates the work
    // (e.g. resume from a failed notification): it must not stop
    // the service before that first command is seen.
    @Volatile
    private var startCommandSeen = false

    // Round 107: every stop is scoped to this id. A plain
    // stop decided from a stale snapshot could kill the
    // service under a start command that arrived after the
    // decision — one of the ways a notification tap
    // vanished. All service callbacks run on the main
    // thread, so this needs no synchronisation beyond
    // visibility.
    @Volatile
    private var lastStartId = 0

    // Round 104: notification refresh throttle state (see
    // shouldRefreshDownloadNotification). The trailing job
    // guarantees a throttled tick is still posted ~500ms later
    // even if the engine then goes quiet (stall/finish).
    private var lastNotificationAtMs = 0L
    private var lastNotificationKey: String? = null
    private var trailingNotificationJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DownloadManager.ensureLoaded(this)
        DownloadManager.onDownloadServiceCreated()
        DownloadNotifications.ensureChannel(this)
        // Must be foreground promptly after startForegroundService,
        // even before the first progress tick. Round 106: the
        // foreground notification is the first download's own
        // progress notification; sync posts the other
        // concurrent downloads beside it.
        val records = DownloadManager.recordsSnapshot()
        val sync = DownloadNotifications.syncProgressNotifications(
            this, records, deferStaleCancellation = true
        )
        val foreground = startForegroundCompat(
            sync.primaryNotification, sync.primaryNotificationId
        )
        DownloadNotifications.cancelProgressNotificationIds(
            this, sync.staleNotificationIds
        )
        if (!foreground && !DownloadManager.hasActiveWork()) {
            // Round 107: refused foreground with nothing to
            // protect — stop instead of lingering as a
            // background service the system will kill anyway.
            // With active work the service stays (fallback
            // owns the shade; the tick retries startForeground
            // and the manager re-raises throttled), because
            // stopping here is what left transfers killable.
            stopSelf(lastStartId)
        }
        acquireWakeLock()
        lastNotificationAtMs = System.currentTimeMillis()
        lastNotificationKey = downloadNotificationRefreshKey(
            records, DownloadNotifications.transitionalSnapshot()
        )
        collectJob = scope.launch {
            DownloadManager.items.collect {
                // Round 105: one bad build/post must not kill
                // the collector — that froze the shade at its
                // last percent while the download ran on. Log
                // and keep collecting; the periodic tick below
                // is the second line of defence.
                try {
                    if (startCommandSeen &&
                        !DownloadManager.hasActiveWork()
                    ) {
                        // Round 106: stopSelf removes only the
                        // foreground (primary) notification;
                        // the other downloads' progress posts
                        // are ours to cancel, or they would
                        // sit in the shade forever. Paused /
                        // finished alerts are separate ids and
                        // survive, as they must.
                        DownloadNotifications.cancelProgress(this@DownloadService)
                        stopSelf(lastStartId)
                    } else {
                        refreshProgressNotification(force = false)
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) {
                        throw e
                    }
                    Log.w(TAG, "Progress notification refresh failed", e)
                }
            }
        }
        // Round 103: the collector alone can leave this service
        // foreground forever. When the last job ends, its
        // finally-block removes the job and pumps an empty queue
        // without publishing a new records list, so no further
        // emission ever tells the collector the work is done —
        // a stale generic "Downloads" notification (and the wake
        // lock) lingered. Recheck on a slow tick as well; the
        // collector still handles every prompt transition.
        // Round 105: the same tick also RE-POSTS progress while
        // work is active (throttled, so at most this cadence
        // when the collector is healthy). A missed emission, a
        // stalled socket (no write tick, so no emission) or a
        // dead collector can no longer leave a frozen percent/
        // speed in the shade: the re-post reads the current
        // records, and speed/ETA older than the stale window
        // drop out instead of posing as live numbers.
        scope.launch {
            while (isActive) {
                delay(STOP_RECHECK_MS)
                try {
                    if (startCommandSeen &&
                        !DownloadManager.hasActiveWork()
                    ) {
                        DownloadNotifications.cancelProgress(this@DownloadService)
                        stopSelf(lastStartId)
                        break
                    }
                    if (DownloadManager.hasActiveWork()) {
                        refreshProgressNotification(force = false)
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) {
                        throw e
                    }
                    Log.w(TAG, "Periodic notification refresh failed", e)
                }
            }
        }
    }

    /**
     * Round 104: re-post the progress notification, throttled.
     * Status / current-download / active-count changes post
     * immediately; pure progress churn (percent, speed, ETA,
     * size — emitted every 500ms) posts at most once per
     * 500ms, with one trailing post scheduled so a throttled
     * tick is never the last word.
     *
     * Round 106: "the progress notification" is now the whole
     * per-download set. The key covers every active record
     * and transitional state, so a second/third download
     * starting, pausing or finishing re-syncs at once; the
     * sync itself only re-posts children whose content
     * actually changed. Stale ids are cancelled only AFTER
     * startForeground has asserted the new primary, so the
     * service is never momentarily without its foreground
     * notification when the primary switches downloads.
     */
    private fun refreshProgressNotification(force: Boolean) {
        val records = DownloadManager.recordsSnapshot()
        val key = downloadNotificationRefreshKey(
            records, DownloadNotifications.transitionalSnapshot()
        )
        val now = System.currentTimeMillis()
        if (!force && !shouldRefreshDownloadNotification(
                lastNotificationAtMs, now, lastNotificationKey, key
            )
        ) {
            if (trailingNotificationJob?.isActive != true) {
                val waitMs = (lastNotificationAtMs +
                    DOWNLOAD_NOTIFICATION_MIN_INTERVAL_MS - now)
                    .coerceAtLeast(1L)
                trailingNotificationJob = scope.launch {
                    delay(waitMs)
                    if (DownloadManager.hasActiveWork()) {
                        refreshProgressNotification(force = true)
                    }
                }
            }
            return
        }
        trailingNotificationJob?.cancel()
        trailingNotificationJob = null
        lastNotificationAtMs = now
        lastNotificationKey = key
        val sync = DownloadNotifications.syncProgressNotifications(
            this, records, deferStaleCancellation = true
        )
        startForegroundCompat(
            sync.primaryNotification, sync.primaryNotificationId
        )
        DownloadNotifications.cancelProgressNotificationIds(
            this, sync.staleNotificationIds
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        DownloadManager.ensureLoaded(this)
        // Every startForegroundService call must be answered with
        // startForeground, even an action-only one — and before the
        // action runs, so a resume's own service start is not
        // refused (and parked) while this service is not foreground
        // yet.
        // Round 113: every start — including the panic
        // re-assert and a sticky restart after task removal
        // or process death — re-posts the set above, pumps
        // below and answers START_STICKY. Panic never stops
        // this service or its notification.
        refreshProgressNotification(force = true)
        val id = intent?.getStringExtra(EXTRA_ID)
        when (intent?.action) {
            // Round 105: the manager posts the paused
            // Resume/Cancel notification when the pause lands,
            // wherever the pause came from (shade or in-app) —
            // no shade-only bookkeeping here any more.
            ACTION_PAUSE -> id?.let { DownloadManager.pause(it) }
            // Round 106: act first, clean up on success. The
            // standing alert used to be cancelled before the
            // action ran, so a resume/cancel that turned out
            // to be a no-op (already moved on) still took the
            // user's Resume notification away. The manager
            // marks the transitional state and pushes it at
            // once; the forced refresh below re-asserts the
            // whole set as the foreground primary + children.
            ACTION_RESUME -> id?.let {
                if (DownloadManager.resumeFromNotification(this, it)) {
                    DownloadNotifications.cancelRecordAlert(this, it)
                }
            }
            ACTION_CANCEL -> id?.let {
                if (DownloadManager.cancel(it)) {
                    DownloadNotifications.cancelRecordAlert(this, it)
                }
            }
            // ACTION_START, and the sticky restart after a
            // process kill (null intent): records were
            // re-loaded above, pump() below re-queues what
            // was running, and the idle branch stops a
            // service with nothing recovered. Notification
            // actions proper arrive via
            // DownloadActionReceiver since round 107; the
            // PAUSE/RESUME/CANCEL branches above remain for
            // any start already in flight.
            else -> Unit
        }
        DownloadManager.pump()
        startCommandSeen = true
        if (!DownloadManager.hasActiveWork()) {
            // Round 106: no child progress posts left behind
            // (see the collector's stop branch). Round 107:
            // scoped to this start id, so a start queued
            // behind this one (a resume's ACTION_START, a
            // re-raise) is delivered to a live service
            // instead of being swallowed by this stop.
            DownloadNotifications.cancelProgress(this)
            stopSelf(lastStartId)
        } else {
            // The action changed what the notification must say
            // (next download, new status): post it now, not at
            // the next progress tick.
            refreshProgressNotification(force = true)
        }
        return START_STICKY
    }

    /**
     * Android 15 dataSync budget exhausted: park downloads as
     * PAUSED (partials kept) instead of being killed mid-write.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        // The foreground service must stop promptly; the
        // manager parks the work as PAUSED (paused alerts
        // posted on landing) and the partials survive for
        // Resume — whose button now reaches the receiver
        // with no service running at all (round 107).
        DownloadManager.pauseAllActive()
        stopSelf(lastStartId)
    }

    /**
     * Round 105/113: the task went away — the user swiped
     * NamaPlay from Recents, or pressed the player panic
     * (quick-exit) button, which finishes/removes the task.
     * Neither is a cancel or a pause: with work active the
     * foreground service (declared stopWithTask=false in
     * the manifest) keeps running, the transfers keep their
     * wake lock and their DOWNLOADING/QUEUED state, and the
     * progress notification is re-asserted at once (and
     * again after a beat) so the shade shows the live
     * download, not a frozen frame of the moment the task
     * went away. Only a service with nothing active stops
     * — waiting work keeps its fallback post via onDestroy,
     * and a paused download's Resume notification is a
     * separate post that survives either way.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        DownloadManager.ensureLoaded(this)
        when (downloadTaskRemovedAction(
            hasActiveWork = DownloadManager.hasActiveWork()
        )) {
            DownloadTaskRemovedAction.KEEP_RUNNING -> {
                Log.i(TAG, "Task removed; downloads keep running")
                acquireWakeLock()
                DownloadManager.pump()
                refreshProgressNotification(force = true)
                // Round 107: re-assert once more after the
                // task teardown settles. OneUI can remove the
                // task (and, if foreground was refused, the
                // process) around this callback; a second
                // assertion + throttled manager re-raise a
                // beat later keeps the service foreground and
                // the shade live instead of frozen on the
                // swipe frame. The swipe is not an order to
                // end the transfer.
                scope.launch {
                    delay(TASK_REMOVED_REASSERT_MS)
                    try {
                        if (DownloadManager.hasActiveWork()) {
                            acquireWakeLock()
                            DownloadManager.pump()
                            refreshProgressNotification(force = true)
                            DownloadManager
                                .ensureDownloadServiceRunning(
                                    force = false
                                )
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines
                                .CancellationException
                        ) {
                            throw e
                        }
                        Log.w(
                            TAG,
                            "Task-removed re-assert failed", e
                        )
                    }
                }
            }
            DownloadTaskRemovedAction.STOP_SERVICE ->
                stopSelf(lastStartId)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        collectJob?.cancel()
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        // Round 107: the foreground primary is ours no
        // longer — clear the registry first so the fallback
        // below may post/cancel that id as a regular
        // notification (the system removes the foreground
        // post with the service; the fallback re-posts the
        // same set under the same ids).
        DownloadNotifications.clearForegroundPrimary()
        DownloadManager.onDownloadServiceDestroyed()
        // Round 113: no panic exception here either — a
        // service destroyed around a panic/Recents task
        // removal hands active/waiting work to the fallback
        // and re-raises, below, like any other stop.
        // Round 106: a service going away must not strand its
        // per-download progress posts — nor take them down
        // while work continues without it. Still-active work
        // (startForeground refused, FGS timeout parking,
        // system stop) hands the same notification set to
        // the directly-posted fallback, which keeps it live
        // and cleans it up when the work lands; an idle
        // service cancels the set outright. Paused/finished
        // alerts are separate ids and are never touched here.
        if (DownloadManager.hasActiveWork()) {
            DownloadManager.activateProgressFallback()
            // Round 107: destroyed under active work (system
            // stop, Recents teardown on an OEM that ignores
            // stopWithTask, refused foreground): try to come
            // straight back. The manager throttles this, so
            // a service that keeps being refused cannot loop
            // create/destroy; between attempts the fallback
            // keeps the shade live and its buttons working.
            DownloadManager.ensureDownloadServiceRunning(
                force = false
            )
        } else if (DownloadManager.hasWaitingWork()) {
            // Round 110: the service stops while downloads
            // wait (Wi-Fi/network gate, backoff, queue), but
            // their notification stays as a directly-posted
            // set with Resume — cancelling it left a waiting
            // download with no shade presence and no way to
            // start it from outside the app.
            DownloadManager.activateProgressFallback()
        } else {
            DownloadNotifications.cancelProgress(this)
        }
        super.onDestroy()
    }

    /**
     * Assert [notification] as the foreground post under
     * [notificationId]. True when the service is actually
     * foreground afterwards.
     *
     * Round 107: a refusal no longer stops the service
     * from in here. The old catch stopped unconditionally,
     * so one refused assertion (sticky restart, task
     * teardown, OEM background rules) killed the service
     * under active transfers and left them in a killable
     * process — the Recents-swipe death. Now the fallback
     * takes the shade, callers decide about stopping (only
     * when idle), the periodic tick retries the assertion
     * while work is active, and the manager re-raises the
     * service throttled. Success records the foreground
     * primary id so no direct post can cancel it out from
     * under the service, and hands shade ownership back
     * from the fallback.
     */
    private fun startForegroundCompat(
        notification: Notification,
        notificationId: Int
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    notificationId,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(notificationId, notification)
            }
            DownloadNotifications.setForegroundPrimary(notificationId)
            DownloadManager.onDownloadServiceForegroundAsserted()
            true
        } catch (e: Exception) {
            // e.g. FGS type restrictions on a sticky restart. The
            // transfers keep running in the manager's scope
            // (round 101); only background survival is at risk,
            // and the service must not crash the app. Logged
            // (round 103): this catch silently eating the
            // failure made "no notification at all"
            // undiagnosable from outside. Round 106: the same
            // per-download set is handed to the fallback post,
            // so a refused foreground start no longer means a
            // bare shade while bytes move (onDestroy re-checks
            // as well).
            Log.w(TAG, "startForeground refused", e)
            DownloadNotifications.clearForegroundPrimary()
            DownloadManager.activateProgressFallback()
            false
        }
    }

    private fun acquireWakeLock() {
        // Round 105: onTaskRemoved re-asserts the lock; never
        // stack a second one over a held lock (the first would
        // leak until its timeout).
        if (wakeLock?.isHeld == true) return
        try {
            val power = getSystemService(PowerManager::class.java) ?: return
            wakeLock = power.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "NamaPlay:downloads"
            ).apply {
                setReferenceCounted(false)
                // Bounded: a wedged download must not drain the
                // battery forever; the service re-acquires on restart.
                acquire(6 * 60 * 60 * 1000L)
            }
        } catch (_: Exception) {
            // Downloads still work; the CPU may just sleep between
            // socket reads with the screen off.
        }
    }

    companion object {
        private const val TAG = "DownloadService"
        private const val STOP_RECHECK_MS = 2_000L
        private const val TASK_REMOVED_REASSERT_MS = 1_500L
        const val ACTION_START = "com.namaplay.app.downloads.START"
        const val ACTION_PAUSE = "com.namaplay.app.downloads.PAUSE"
        const val ACTION_RESUME = "com.namaplay.app.downloads.RESUME"
        const val ACTION_CANCEL = "com.namaplay.app.downloads.CANCEL"
        const val EXTRA_ID = "download_id"
    }
}

/**
 * Which channel a download notification belongs on (round 103,
 * pure so the toggle mapping is unit-tested): notifications on
 * in-app means a *visible* progress notification and an
 * alerting finished one; off means only the minimal ongoing
 * notification Android forces on a foreground service.
 */
enum class DownloadNotificationChannelKind {
    PROGRESS_VISIBLE,
    PROGRESS_MINIMAL,
    FINISHED_ALERT
}

/** Progress channel for the in-app notifications toggle. */
fun downloadProgressChannelKind(
    notificationsEnabledInApp: Boolean
): DownloadNotificationChannelKind =
    if (notificationsEnabledInApp) {
        DownloadNotificationChannelKind.PROGRESS_VISIBLE
    } else {
        DownloadNotificationChannelKind.PROGRESS_MINIMAL
    }

/**
 * Channel importance per kind. Visible progress is DEFAULT —
 * LOW is filed by Samsung under the collapsed silent section
 * with no status-bar icon, which is exactly the "no
 * notification" Jason reported; the channel itself carries no
 * sound/vibration (see ensureChannel), so DEFAULT here means
 * visible-but-silent, not noisy. Finished is HIGH so it
 * heads-up alerts instead of slipping into the shade unseen.
 */
fun downloadChannelImportance(
    kind: DownloadNotificationChannelKind
): Int = when (kind) {
    DownloadNotificationChannelKind.PROGRESS_VISIBLE ->
        NotificationManager.IMPORTANCE_DEFAULT
    DownloadNotificationChannelKind.PROGRESS_MINIMAL ->
        NotificationManager.IMPORTANCE_LOW
    DownloadNotificationChannelKind.FINISHED_ALERT ->
        NotificationManager.IMPORTANCE_HIGH
}

/** Stable per-download finished-alert id, never the progress id. */
fun downloadFinishedNotificationId(recordId: String): Int =
    DownloadNotifications.FINISHED_ID_BASE +
        (recordId.hashCode() and 0xFFFF)

/**
 * Round 104: the paused alert shares the per-download alert
 * id with the finished/failed one — a download has at most
 * one standing alert in the shade, and resuming/cancelling
 * clears whichever it was.
 */
fun downloadPausedNotificationId(recordId: String): Int =
    downloadFinishedNotificationId(recordId)

/**
 * Round 106: the state a download's notification shows the
 * moment the user taps pause / cancel / resume, before the
 * engine job lands. Without it a running job's notification
 * kept saying "Downloading…" (Pause still offered) for as
 * long as the socket took to unwind, a cancelled download
 * looked alive, and a resume queued behind the concurrent
 * limit was invisible. The manager marks the state, the
 * sync renders it in place of the record's live content,
 * and the landing clears it (paused alert, cleanup, or the
 * downloading content taking over the same notification).
 */
enum class DownloadTransitionalState {
    /** Pause tapped; job unwinding. Reads as paused. */
    PAUSING,

    /** Cancel tapped; job unwinding. Reads as cancelled. */
    CANCELLING,

    /** Resume/retry tapped; queued for a slot or starting. */
    RESUMING
}

/**
 * Round 106: allocate [recordId]'s progress-notification id
 * from the small pool below the summary id
 * ([DownloadNotifications.PROGRESS_NOTIFICATION_ID]).
 * Distinctness among concurrent downloads is guaranteed by
 * construction — an id already assigned to another live
 * download is never handed out again — which a hash-derived
 * id cannot promise, and the pool can never collide with
 * the paused/finished alert range above the summary id.
 * An existing assignment is kept, so a download's
 * notification updates in place across progress ticks,
 * transitional states and primary switches; the slot is
 * released only when its notification is cancelled.
 * Null when the pool is exhausted (more simultaneous
 * progress posts than the cap allows — the sync then shows
 * the downloads that did get ids, never a shared one).
 */
fun downloadProgressNotificationId(
    recordId: String,
    assignments: Map<String, Int>
): Int? {
    assignments[recordId]?.let { return it }
    val taken = assignments.values.toSet()
    return (DownloadNotifications.PROGRESS_ID_POOL_BASE until
        DownloadNotifications.PROGRESS_NOTIFICATION_ID)
        .firstOrNull { it !in taken }
}

/** What [DownloadService.onTaskRemoved] must do (round 105). */
enum class DownloadTaskRemovedAction {
    /** Active work: service, transfers and notification stay. */
    KEEP_RUNNING,

    /** Nothing active: the idle service may stop. */
    STOP_SERVICE
}

/**
 * Round 105/113: removing the task — a Recents swipe or
 * the player panic (quick-exit) button — never cancels or
 * pauses a download. Active (downloading / runnable
 * queued) work keeps the foreground service running and
 * its notification asserted; only an idle service stops.
 * Paused downloads are not active work — their Resume
 * notification is a separate post that survives the
 * service stopping, and waiting (gated/backoff) work
 * keeps its fallback post via onDestroy.
 */
fun downloadTaskRemovedAction(
    hasActiveWork: Boolean
): DownloadTaskRemovedAction =
    if (hasActiveWork) {
        DownloadTaskRemovedAction.KEEP_RUNNING
    } else {
        DownloadTaskRemovedAction.STOP_SERVICE
    }

/**
 * Round 104: "open Downloads" request from a notification
 * tap. MainActivity feeds it from the launch/new intent; the
 * navigation host consumes it once past splash (same shape
 * as SeriesDeepLink for new-episode notifications).
 */
object DownloadsDeepLink {
    val pendingOpenDownloads = MutableStateFlow(false)

    fun request() {
        pendingOpenDownloads.value = true
    }

    fun consume() {
        pendingOpenDownloads.value = false
    }
}

// ---- Round 104: notification content (pure, unit-tested) ----

/** Shade action a download notification offers. */
enum class DownloadNotificationActionKind { PAUSE, RESUME, CANCEL }

/**
 * Localized labels the pure content builders need, resolved
 * from resources by the Android side so the text assembly
 * itself is unit-testable without a Context.
 */
data class DownloadNotificationLabels(
    val downloading: String,
    val queued: String,
    val waitingForNetwork: String,
    val paused: String,
    val completed: String,
    val failed: String,
    /** e.g. "ETA 2:30" / «زمان باقی‌مانده: ۲:۳۰». */
    val eta: (String) -> String,
    /** e.g. "3 downloads" / «۳ بارگیری». */
    val multiple: (Int) -> String,
    /**
     * Round 106 transitional labels. They default to the
     * landed-state wording — the notification reads
     * "Download paused" / "Cancelled" / "Waiting to
     * download…" from the tap itself, which is the state
     * the user just asked for — so existing label sets keep
     * working; the Android side supplies the localized
     * cancelled status explicitly.
     */
    val cancelled: String = "Cancelled",
    val pausing: String = paused,
    val cancelling: String = cancelled,
    val resuming: String = queued,
    /** Round 110: waiting-state wording. Defaults keep the
     *  queued label; the Android side supplies the existing
     *  localized waiting-for-Wi-Fi / waiting-to-retry
     *  strings (fa/en already present). */
    val waitingForWifi: String = queued,
    val waitingToRetry: String = queued
)

/**
 * Everything one download notification shows: [collapsedText]
 * is the single line OneUI shows unexpanded, [expandedText]
 * the multi-line BigText form, [subText] the header line
 * (status/ETA), [percent] the progress bar (null = unknown
 * total; [indeterminate] while actually downloading then).
 */
data class DownloadNotificationContent(
    val recordId: String,
    val title: String,
    val collapsedText: String,
    val expandedText: String,
    val subText: String?,
    val percent: Int?,
    val indeterminate: Boolean,
    val actions: List<DownloadNotificationActionKind>
)

/**
 * Round 105: longest notification title kept whole. The
 * shade title is one line; past this the system ellipsises
 * the END — exactly where a series episode / year / quality
 * sits — so longer titles are middle-truncated here instead
 * (head + identifying tail), and the full title rides the
 * expanded text.
 */
const val DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS = 48

/**
 * Round 105: a download title safe for the shade — bidi
 * control characters stripped (a catalogue title carrying
 * RLO/isolate marks reordered the whole notification line),
 * newlines/tabs collapsed to single spaces, a Persian
 * title's digits in Persian form (a Latin original stays
 * untouched, matching the Downloads card). ZWNJ (U+200C) is
 * real Persian orthography
 * and stays.
 */
fun downloadNotificationFullTitle(
    rawTitle: String,
    language: String
): String = rawTitle
    .filterNot { ch ->
        ch in '\u202A'..'\u202E' || // embeddings / overrides
            ch in '\u2066'..'\u2069' || // isolates
            ch == '\u200E' || ch == '\u200F' || // LRM / RLM
            ch == '\u061C' // Arabic letter mark
    }
    .replace(Regex("\\s+"), " ")
    .trim()
    .localizeTitleDigits(language)

/**
 * Round 105: [downloadNotificationFullTitle] bounded to
 * [DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS] by middle
 * truncation at word boundaries where possible, so both the
 * title's head and its tail (episode, year, quality)
 * survive the one-line shade title. Short titles pass
 * through untouched.
 */
fun downloadNotificationTitle(
    rawTitle: String,
    language: String
): String {
    val full = downloadNotificationFullTitle(rawTitle, language)
    if (full.length <= DOWNLOAD_NOTIFICATION_TITLE_MAX_CHARS) {
        return full
    }
    // Head budget 30, tail budget 15, one ellipsis: <= 46.
    var head = full.substring(0, 30)
    val headSpace = head.lastIndexOf(' ')
    if (headSpace >= 18) head = head.substring(0, headSpace)
    head = head.trimEnd()
    // Never leave a lone high surrogate at the cut.
    if (head.isNotEmpty() && head.last().isHighSurrogate()) {
        head = head.dropLast(1).trimEnd()
    }
    var tail = full.substring(full.length - 15)
    val tailSpace = tail.indexOf(' ')
    if (tailSpace in 0..6) tail = tail.substring(tailSpace + 1)
    tail = tail.trimStart()
    if (tail.isNotEmpty() && tail.first().isLowSurrogate()) {
        tail = tail.drop(1).trimStart()
    }
    return if (tail.isBlank()) "$head…" else "$head…$tail"
}

/**
 * Round 105: speed/ETA older than this are stale, not live.
 * Progress ticks land every 500ms while bytes move; a
 * stalled socket produces no tick, so without this the
 * shade kept showing the last speed/ETA as if current.
 */
const val DOWNLOAD_NOTIFICATION_STALE_MS = 4_000L

/**
 * True when [record]'s speed/ETA may be shown at [nowMs].
 * [nowMs] 0 (caller has no clock — legacy/tests) and a
 * record with no update stamp keep the old behaviour.
 */
fun downloadNotificationSpeedEtaFresh(
    record: DownloadRecord,
    nowMs: Long
): Boolean =
    nowMs <= 0L || record.updatedAt <= 0L ||
        nowMs - record.updatedAt <= DOWNLOAD_NOTIFICATION_STALE_MS

private fun downloadNotificationSizePair(
    record: DownloadRecord,
    language: String
): String = downloadSizePairText(
    CacheUtils.formatSize(record.downloadedBytes, language),
    record.totalBytes.takeIf { it > 0 }
        ?.let { CacheUtils.formatSize(it, language) },
    language
)

private fun downloadNotificationSpeed(
    record: DownloadRecord,
    language: String,
    nowMs: Long = 0L
): String? = record.speedBytesPerSec.takeIf {
    record.status == DownloadStatus.DOWNLOADING && it > 0 &&
        downloadNotificationSpeedEtaFresh(record, nowMs)
}?.let {
    downloadSpeedText(CacheUtils.formatSize(it, language), language)
}

private fun downloadNotificationEta(
    record: DownloadRecord,
    language: String,
    labels: DownloadNotificationLabels,
    nowMs: Long = 0L
): String? = record.etaSeconds.takeIf {
    record.status == DownloadStatus.DOWNLOADING && it > 0 &&
        downloadNotificationSpeedEtaFresh(record, nowMs)
}?.let { eta ->
    labels.eta(
        ltrIsolate(formatDownloadEtaClock(eta).localizeDigits(language))
    ).localizeDigits(language)
}

private fun downloadNotificationPercentText(
    percent: Int?,
    language: String
): String? = percent?.let {
    formatDownloadPercent(
        it, language == LanguageUtils.LANGUAGE_FARSI
    )
}

/**
 * Round 106: most progress notifications shown at once.
 * The engine runs at most 3 concurrent downloads; the cap
 * leaves room beside them for transitional (pausing /
 * cancelling / resuming-queued) posts without letting a
 * long queue flood the shade — ordinary queued downloads
 * behind the concurrent limit get no post of their own
 * until they start (the primary's expanded text counts
 * them, see [downloadProgressNotificationContents]).
 */
const val DOWNLOAD_PROGRESS_NOTIFICATION_MAX = 6

/**
 * Round 104/106 — one download's progress-notification
 * content. Collapsed line carries percent · speed ·
 * downloaded/total (round 105 order, so truncation eats
 * size, not speed); ETA alone rides the sub-text (round
 * 105; status only when there is no ETA); the expanded
 * text lists the full title when the shade title was
 * truncated, then status, size, speed and ETA on their
 * own lines so nothing ellipsises away. Every
 * size/speed/clock token is the Downloads screen's
 * bidi-isolated form, digits localized.
 *
 * With a [transitional] state (round 106) the content is
 * what the user just asked for, shown from the tap:
 * PAUSING reads as paused (percent/size kept, speed/ETA
 * dropped, Cancel still offered — cancelling a pausing
 * download is a real engine path), CANCELLING reads as
 * cancelled with no actions (nothing honest left to tap),
 * RESUMING reads as queued with Pause/Cancel. A
 * transitional state that the record has already landed
 * past (PAUSING on a PAUSED record, RESUMING on a
 * DOWNLOADING one, …) is ignored here and pruned by the
 * sync; the landed content/alert owns the shade then.
 */
fun downloadProgressNotificationContent(
    record: DownloadRecord,
    language: String,
    labels: DownloadNotificationLabels,
    nowMs: Long = 0L,
    transitional: DownloadTransitionalState? = null,
    activeCount: Int = 1,
    waitingForWifi: Boolean = false
): DownloadNotificationContent {
    val effectiveTransitional = when (transitional) {
        DownloadTransitionalState.PAUSING ->
            transitional.takeIf { record.isActive }
        DownloadTransitionalState.CANCELLING ->
            transitional.takeIf { record.isActive }
        DownloadTransitionalState.RESUMING ->
            transitional.takeIf {
                record.status == DownloadStatus.QUEUED
            }
        null -> null
    }
    val percent = record.progressFraction?.let { (it * 100).toInt() }
    val sizePair = downloadNotificationSizePair(record, language)
    // Speed/ETA are live-transfer numbers: a pausing /
    // cancelling / resuming notification must not keep
    // posing them as current.
    val speed = if (effectiveTransitional == null) {
        downloadNotificationSpeed(record, language, nowMs)
    } else {
        null
    }
    val eta = if (effectiveTransitional == null) {
        downloadNotificationEta(record, language, labels, nowMs)
    } else {
        null
    }
    val statusText = when (effectiveTransitional) {
        DownloadTransitionalState.PAUSING -> labels.pausing
        DownloadTransitionalState.CANCELLING -> labels.cancelling
        DownloadTransitionalState.RESUMING -> labels.resuming
        null -> when {
            record.status == DownloadStatus.DOWNLOADING ->
                labels.downloading
            record.waitingForNetwork -> labels.waitingForNetwork
            // Round 110: a backoff wait and a Wi-Fi gate read
            // as what they are, not generic queued.
            nowMs > 0L && record.nextRetryAtMs > nowMs ->
                labels.waitingToRetry
            waitingForWifi -> labels.waitingForWifi
            else -> labels.queued
        }
    }
    // Round 105 order: percent · speed · size. The size pair
    // is the longest token; putting it second pushed the
    // live speed off the one collapsed line entirely. Now
    // truncation, when it comes, eats the size tail (the
    // expanded text carries it whole). Round 106 text
    // tidy: a transitional post's status rides the
    // sub-text header slot alone — repeating it at the
    // head of the collapsed line (and again expanded)
    // said the same word three times in fa and en alike.
    // The collapsed line is percent · size; with neither
    // known it falls back to the status itself.
    val collapsedParts = if (effectiveTransitional != null) {
        listOfNotNull(
            downloadNotificationPercentText(percent, language),
            sizePair.takeIf {
                record.downloadedBytes > 0 || record.totalBytes > 0
            }
        )
    } else {
        listOfNotNull(
            downloadNotificationPercentText(percent, language),
            speed,
            // A queued download that has not fetched a byte yet
            // would read "0 B"; its status line says more.
            sizePair.takeIf {
                record.downloadedBytes > 0 || record.totalBytes > 0
            }
        )
    }
    val collapsed = if (collapsedParts.isEmpty()) {
        statusText
    } else {
        joinDownloadMetaParts(collapsedParts)
    }
    val title = downloadNotificationTitle(record.title, language)
    val fullTitle = downloadNotificationFullTitle(record.title, language)
    val expandedLines = mutableListOf<String>()
    // Round 105: a middle-truncated shade title keeps its
    // full form as the expanded text's first line.
    if (fullTitle != title) expandedLines += bidiIsolate(fullTitle)
    expandedLines += joinDownloadMetaParts(
        listOfNotNull(
            statusText,
            downloadNotificationPercentText(percent, language)
        )
    )
    expandedLines += sizePair
    val speedEta = joinDownloadMetaParts(listOfNotNull(speed, eta))
    if (speedEta.isNotBlank()) expandedLines += speedEta
    if (activeCount > 1) {
        expandedLines += labels.multiple(activeCount)
            .localizeDigits(language)
    }
    return DownloadNotificationContent(
        recordId = record.id,
        title = title,
        collapsedText = collapsed,
        expandedText = expandedLines.joinToString("\n"),
        // Round 105: sub-text is the short header slot beside
        // the app name — status + ETA together truncated the
        // ETA away (worst in fa). ETA alone while downloading
        // (status is in the expanded text and the progress
        // bar says the rest); the status alone otherwise.
        subText = eta ?: statusText,
        percent = percent,
        indeterminate = percent == null &&
            effectiveTransitional == null &&
            record.status == DownloadStatus.DOWNLOADING,
        actions = when (effectiveTransitional) {
            // Pausing: Pause is already happening; Cancel is
            // the one honest remaining tap.
            DownloadTransitionalState.PAUSING -> buildList {
                if (DownloadLogic.canCancel(record.status)) {
                    add(DownloadNotificationActionKind.CANCEL)
                }
            }
            // Cancelling: no action can change the outcome.
            DownloadTransitionalState.CANCELLING -> emptyList()
            // Resuming (queued): pause/cancel it before it
            // starts; Resume was just tapped.
            DownloadTransitionalState.RESUMING -> buildList {
                if (DownloadLogic.canPause(record.status)) {
                    add(DownloadNotificationActionKind.PAUSE)
                }
                if (DownloadLogic.canCancel(record.status)) {
                    add(DownloadNotificationActionKind.CANCEL)
                }
            }
            // Round 110: a WAITING download (queued behind
            // the limit, Wi-Fi/network gated, or in retry
            // backoff) offers Resume — the explicit "start
            // now" that bypasses the gate/backoff in
            // DownloadManager.requeue. Before, its
            // notification carried only Pause/Cancel, so the
            // shade could stop a waiting download but never
            // start it.
            null -> buildList {
                if (record.status == DownloadStatus.QUEUED &&
                    DownloadLogic.canResume(record.status)
                ) {
                    add(DownloadNotificationActionKind.RESUME)
                }
                if (DownloadLogic.canPause(record.status)) {
                    add(DownloadNotificationActionKind.PAUSE)
                }
                if (DownloadLogic.canCancel(record.status)) {
                    add(DownloadNotificationActionKind.CANCEL)
                }
            }
        }
    )
}

/**
 * Round 106 — the whole progress-notification set, in
 * shade order (oldest first, so the primary is stable
 * while downloads run side by side):
 *
 * 1. every DOWNLOADING record (the 2–3 concurrent case:
 *    each gets its own notification and actions), with a
 *    pausing/cancelling overlay rendered in place;
 * 2. transitional records that are not downloading — a
 *    resuming download queued behind the concurrent
 *    limit, a queued download being paused/cancelled;
 * 3. only when nothing above exists, the first QUEUED
 *    record (the pre-106 behaviour for a gated queue).
 *
 * Ordinary queued records behind running downloads are
 * not posted individually; when active records outnumber
 * the posts, the first post's expanded text carries the
 * total count so the queue is never silently invisible.
 * Stale transitional states (record already landed) are
 * ignored. Capped at [DOWNLOAD_PROGRESS_NOTIFICATION_MAX].
 */
fun downloadProgressNotificationContents(
    records: List<DownloadRecord>,
    language: String,
    labels: DownloadNotificationLabels,
    nowMs: Long = 0L,
    transitional: Map<String, DownloadTransitionalState> = emptyMap(),
    wifiWaitingIds: Set<String> = emptySet()
): List<DownloadNotificationContent> {
    val active = records.filter { it.isActive }
    if (active.isEmpty()) return emptyList()
    val byAge = compareBy<DownloadRecord>(
        { it.createdAt }, { it.id }
    )
    val downloading = active
        .filter { it.status == DownloadStatus.DOWNLOADING }
        .sortedWith(byAge)
    val transitionalQueued = active
        .filter {
            it.status == DownloadStatus.QUEUED &&
                transitional[it.id] != null
        }
        .sortedWith(byAge)
    // Round 110: waiting queued downloads get their own
    // post too (capped), so each one can be resumed from
    // the shade. Before, only the first queued record was
    // posted when nothing was downloading, and none beside
    // a running download — a gated/backoff download behind
    // others had no notification and no Resume at all.
    val waitingQueued = active
        .filter {
            it.status == DownloadStatus.QUEUED &&
                transitional[it.id] == null
        }
        .sortedWith(byAge)
    val chosen = (downloading + transitionalQueued + waitingQueued)
        .take(DOWNLOAD_PROGRESS_NOTIFICATION_MAX)
    return chosen.mapIndexed { index, record ->
        downloadProgressNotificationContent(
            record = record,
            language = language,
            labels = labels,
            nowMs = nowMs,
            transitional = transitional[record.id],
            waitingForWifi = record.id in wifiWaitingIds,
            // The count line rides the primary only, and
            // only when some active download has no post
            // of its own to speak for it.
            activeCount = if (index == 0 &&
                active.size > chosen.size
            ) {
                active.size
            } else {
                1
            }
        )
    }
}

/**
 * Round 104 — the single ongoing progress notification's
 * content: the first downloading (else queued) record,
 * with the active count in its expanded text. Kept for
 * the legacy single-post callers/tests; the live shade
 * set is [downloadProgressNotificationContents] (round
 * 106). Null when nothing is active.
 */
fun downloadNotificationContent(
    records: List<DownloadRecord>,
    language: String,
    labels: DownloadNotificationLabels,
    nowMs: Long = 0L
): DownloadNotificationContent? {
    val active = records.filter { it.isActive }
    val current = active.firstOrNull {
        it.status == DownloadStatus.DOWNLOADING
    } ?: active.firstOrNull() ?: return null
    return downloadProgressNotificationContent(
        record = current,
        language = language,
        labels = labels,
        nowMs = nowMs,
        activeCount = active.size
    )
}

/**
 * Round 104 — the paused notification left behind when a
 * download is paused from the shade: percent + size so far,
 * and the Resume/Cancel actions its state allows.
 */
fun downloadPausedNotificationContent(
    record: DownloadRecord,
    language: String,
    labels: DownloadNotificationLabels
): DownloadNotificationContent {
    val percent = record.progressFraction?.let { (it * 100).toInt() }
    val sizePair = downloadNotificationSizePair(record, language)
    val title = downloadNotificationTitle(record.title, language)
    val fullTitle = downloadNotificationFullTitle(record.title, language)
    // Round 106 text tidy: status in the sub-text header
    // only; the collapsed line is percent · size (status
    // alone when neither is known yet).
    val collapsedParts = listOfNotNull(
        downloadNotificationPercentText(percent, language),
        sizePair.takeIf {
            record.downloadedBytes > 0 || record.totalBytes > 0
        }
    )
    return DownloadNotificationContent(
        recordId = record.id,
        title = title,
        collapsedText = if (collapsedParts.isEmpty()) {
            labels.paused
        } else {
            joinDownloadMetaParts(collapsedParts)
        },
        expandedText = buildList {
            if (fullTitle != title) add(bidiIsolate(fullTitle))
            add(
                joinDownloadMetaParts(
                    listOfNotNull(
                        labels.paused,
                        downloadNotificationPercentText(percent, language)
                    )
                )
            )
            add(sizePair)
        }.joinToString("\n"),
        subText = labels.paused,
        percent = percent,
        indeterminate = false,
        actions = buildList {
            if (DownloadLogic.canResume(record.status)) {
                add(DownloadNotificationActionKind.RESUME)
            }
            if (DownloadLogic.canCancel(record.status)) {
                add(DownloadNotificationActionKind.CANCEL)
            }
        }
    )
}

/**
 * Round 104 — finished/failed alert content. Completed
 * carries the final size (and save path expanded); failed
 * carries how far it got and the engine's reason, with a
 * Resume action when retry is allowed. Before, both were a
 * bare "completed/failed" line.
 */
fun downloadFinishedNotificationContent(
    record: DownloadRecord,
    language: String,
    labels: DownloadNotificationLabels
): DownloadNotificationContent {
    val completed = record.status == DownloadStatus.COMPLETED
    val sizeBytes = when {
        record.outputSizeBytes > 0 -> record.outputSizeBytes
        record.totalBytes > 0 -> record.totalBytes
        else -> record.downloadedBytes
    }
    val sizeText = isolatedDownloadSizeText(
        CacheUtils.formatSize(sizeBytes, language), language
    )
    val statusText = if (completed) labels.completed else labels.failed
    val reason = record.errorMessage?.trim()?.takeIf {
        !completed && it.isNotBlank()
    }
    // Round 106 text tidy: status in the sub-text header
    // only; collapsed is size · reason (status alone when
    // neither exists), expanded keeps the full line.
    val collapsedParts = listOfNotNull(
        sizeText.takeIf { sizeBytes > 0 },
        reason
    )
    val collapsed = if (collapsedParts.isEmpty()) {
        statusText
    } else {
        joinDownloadMetaParts(collapsedParts)
    }
    val expandedStatusLine = joinDownloadMetaParts(
        listOfNotNull(
            statusText,
            sizeText.takeIf { sizeBytes > 0 },
            reason
        )
    )
    val title = downloadNotificationTitle(record.title, language)
    val fullTitle = downloadNotificationFullTitle(record.title, language)
    val expandedLines = mutableListOf<String>()
    if (fullTitle != title) expandedLines += bidiIsolate(fullTitle)
    expandedLines += expandedStatusLine
    if (completed) {
        record.outputPath?.takeIf { it.isNotBlank() }?.let {
            expandedLines += ltrIsolate(it)
        }
    } else if (record.totalBytes > 0) {
        expandedLines += downloadNotificationSizePair(record, language)
    }
    return DownloadNotificationContent(
        recordId = record.id,
        title = title,
        collapsedText = collapsed,
        expandedText = expandedLines.joinToString("\n"),
        subText = statusText,
        percent = if (completed) 100 else null,
        indeterminate = false,
        actions = if (!completed &&
            DownloadLogic.canRetry(record.status)
        ) {
            listOf(DownloadNotificationActionKind.RESUME)
        } else {
            emptyList()
        }
    )
}

/** Minimum gap between pure-progress notification re-posts. */
const val DOWNLOAD_NOTIFICATION_MIN_INTERVAL_MS = 500L

/**
 * Round 104: identity of what the progress notification is
 * about — current download, its status, active count.
 * Percent/speed/ETA/size churn deliberately excluded: those
 * refresh on the 500ms cadence, while a key change (download
 * started/paused/finished, next one took over) posts at once.
 *
 * Round 106: the identity covers EVERY active record and
 * transitional state, not just the first download — a
 * second/third download starting, pausing, cancelling or
 * finishing, or any pause/cancel/resume tap, changes the
 * key and re-syncs the set immediately instead of waiting
 * for the next progress tick of the primary.
 */
fun downloadNotificationRefreshKey(
    records: List<DownloadRecord>,
    transitional: Map<String, DownloadTransitionalState> = emptyMap()
): String {
    val active = records.filter { it.isActive }
        .sortedWith(compareBy({ it.createdAt }, { it.id }))
    val parts = active.map { record ->
        "${record.id}:${record.status}:" +
            "${record.waitingForNetwork}:" +
            "${transitional[record.id]}"
    }
    return parts.joinToString("|") + "#${active.size}"
}

/** Throttle decision for progress-notification re-posts. */
fun shouldRefreshDownloadNotification(
    lastPostedAtMs: Long,
    nowMs: Long,
    lastKey: String?,
    key: String,
    minIntervalMs: Long = DOWNLOAD_NOTIFICATION_MIN_INTERVAL_MS
): Boolean =
    key != lastKey || nowMs - lastPostedAtMs >= minIntervalMs

/**
 * Round 106: result of one progress-set sync. The service
 * asserts [primaryNotification] under
 * [primaryNotificationId] via startForeground and only then
 * cancels [staleNotificationIds]; the fallback posts the
 * primary itself and cancels stale ids at once.
 * [contentRecordIds] is the shade set in order (empty when
 * nothing is active or notifications are off in-app).
 */
data class DownloadProgressSyncResult(
    val primaryNotificationId: Int,
    val primaryNotification: Notification,
    val staleNotificationIds: List<Int>,
    val contentRecordIds: List<String>
)

/** Notification channel + builders for the download engine. */
object DownloadNotifications {

    /**
     * The minimal / generic foreground notification id, and
     * the legacy single progress post's id (pre-round-106).
     * Per-download progress posts live in the pool below it;
     * paused/finished alerts live above it.
     */
    const val PROGRESS_NOTIFICATION_ID = 41999

    /** First id of the per-download progress pool (round 106). */
    internal const val PROGRESS_ID_POOL_BASE = 41980
    const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
    internal const val FINISHED_ID_BASE = 42000

    // Round 106 sync registry, shared by the service path,
    // the fallback path and the manager's immediate
    // transitional pushes, so all three agree on which
    // notification belongs to which download and what is
    // already in the shade. Guarded by [registryLock];
    // notification posts themselves happen outside it where
    // practical, but assignment/signature bookkeeping is
    // atomic with the decision to post.
    private val registryLock = Any()
    private val progressIdAssignments = mutableMapOf<String, Int>()
    private val postedProgressSignatures = mutableMapOf<String, String>()
    private val transitionalStates =
        mutableMapOf<String, DownloadTransitionalState>()
    private var legacyProgressSwept = false

    /**
     * Round 107: notification id currently asserted via
     * startForeground, or null when no service is
     * foreground. Direct posts (manager transitional push,
     * fallback sync, idle cleanup) must never cancel this
     * id: cancelling the foreground post out from under a
     * running service is one of the ways the shade — and
     * with it the service's foreground standing on some
     * OEMs — died while bytes moved. The service updates
     * it on every successful assertion (so a primary switch
     * makes the old id cancellable again) and clears it on
     * destroy/refusal, after which the fallback may post
     * and cancel the id as a regular notification.
     */
    @Volatile
    private var foregroundPrimaryId: Int? = null

    fun setForegroundPrimary(notificationId: Int) {
        foregroundPrimaryId = notificationId
    }

    fun clearForegroundPrimary() {
        foregroundPrimaryId = null
    }

    fun foregroundPrimaryNotificationId(): Int? =
        foregroundPrimaryId

    /** Mark [recordId]'s immediate transitional state. */
    fun markTransitional(
        recordId: String,
        state: DownloadTransitionalState
    ) {
        synchronized(registryLock) {
            transitionalStates[recordId] = state
        }
    }

    /** Clear [recordId]'s transitional state (it landed). */
    fun clearTransitional(recordId: String) {
        synchronized(registryLock) {
            transitionalStates.remove(recordId)
        }
    }

    /** Snapshot for the refresh key / content builders. */
    fun transitionalSnapshot(
    ): Map<String, DownloadTransitionalState> =
        synchronized(registryLock) { transitionalStates.toMap() }

    // Round 103: fresh ids, because a channel's importance is
    // fixed at first creation — the round-100 "downloads"
    // channel already exists on Jason's phone at IMPORTANCE_LOW
    // and re-creating it can never raise it. It survives only
    // as the minimal channel for the toggle-off state, where
    // silent-and-collapsed is the intended behaviour. The
    // round-102 finished channel (DEFAULT, no heads-up) is
    // deleted below so its settings cannot shadow the new one.
    internal const val PROGRESS_CHANNEL_ID = "downloads_progress"
    internal const val MINIMAL_CHANNEL_ID = "downloads"
    internal const val FINISHED_CHANNEL_ID = "downloads_finished_v2"
    private const val LEGACY_FINISHED_CHANNEL_ID = "downloads_finished"

    private fun channelId(
        kind: DownloadNotificationChannelKind
    ): String = when (kind) {
        DownloadNotificationChannelKind.PROGRESS_VISIBLE ->
            PROGRESS_CHANNEL_ID
        DownloadNotificationChannelKind.PROGRESS_MINIMAL ->
            MINIMAL_CHANNEL_ID
        DownloadNotificationChannelKind.FINISHED_ALERT ->
            FINISHED_CHANNEL_ID
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val localized = LanguageUtils.wrapContext(context)
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return
        // Re-creating with the same id refreshes the localized name
        // and keeps the user's own channel settings (round 48).
        manager.createNotificationChannel(
            NotificationChannel(
                PROGRESS_CHANNEL_ID,
                localized.getString(R.string.downloads_channel_name),
                downloadChannelImportance(
                    DownloadNotificationChannelKind.PROGRESS_VISIBLE
                )
            ).apply {
                description =
                    localized.getString(R.string.downloads_channel_desc)
                setShowBadge(false)
                // Visible but silent: DEFAULT importance for the
                // shade/status bar, no sound or buzz per update.
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                MINIMAL_CHANNEL_ID,
                localized.getString(R.string.downloads_channel_name),
                downloadChannelImportance(
                    DownloadNotificationChannelKind.PROGRESS_MINIMAL
                )
            ).apply {
                description =
                    localized.getString(R.string.downloads_channel_desc)
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                FINISHED_CHANNEL_ID,
                localized.getString(
                    R.string.downloads_finished_channel_name
                ),
                downloadChannelImportance(
                    DownloadNotificationChannelKind.FINISHED_ALERT
                )
            ).apply {
                description = localized.getString(
                    R.string.downloads_finished_channel_desc
                )
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        // Round 102's DEFAULT finished channel: remove it so the
        // phone's notification settings show one finished-alert
        // channel (the HIGH one above), not a stale duplicate.
        try {
            manager.deleteNotificationChannel(
                LEGACY_FINISHED_CHANNEL_ID
            )
        } catch (_: Exception) {
            // A leftover empty channel entry is cosmetic only.
        }
    }

    /** Localized labels for the pure content builders. */
    private fun labels(localized: Context): DownloadNotificationLabels =
        DownloadNotificationLabels(
            downloading = localized.getString(
                R.string.download_notif_downloading
            ),
            queued = localized.getString(R.string.download_notif_queued),
            waitingForNetwork = localized.getString(
                R.string.downloads_status_waiting_network
            ),
            paused = localized.getString(R.string.download_notif_paused),
            completed = localized.getString(
                R.string.download_notif_completed
            ),
            failed = localized.getString(R.string.download_notif_failed),
            // Round 105: short ETA label for the shade — the
            // screen's «زمان باقی‌مانده:» truncated in the
            // sub-text slot; «باقی‌مانده:» fits.
            eta = { localized.getString(R.string.download_notif_eta, it) },
            multiple = {
                localized.getString(R.string.download_notif_multiple, it)
            },
            // Round 106: cancelling reads as the cancelled
            // status from the tap; pausing/resuming default
            // to the paused/queued wording above.
            cancelled = localized.getString(
                R.string.downloads_status_cancelled
            ),
            waitingForWifi = localized.getString(
                R.string.downloads_status_waiting_wifi
            ),
            waitingToRetry = localized.getString(
                R.string.downloads_status_waiting_retry
            )
        )

    /**
     * Round 104: apply [content] to [builder] — title, collapsed
     * line, sub-text, expanded BigText, progress bar and the
     * shade actions its state allows. One place, so progress /
     * paused / finished can never drift apart in richness.
     */
    private fun applyContent(
        context: Context,
        localized: Context,
        builder: NotificationCompat.Builder,
        content: DownloadNotificationContent
    ): NotificationCompat.Builder {
        builder
            // Round 105: first-strong isolate around the title
            // so a mixed fa/en title (Latin name + Persian
            // episode label, trailing year/quality) keeps its
            // internal order inside the shade's paragraph
            // direction instead of the tail jumping to the
            // front. The pure content title stays plain.
            .setContentTitle(bidiIsolate(content.title))
            .setContentText(content.collapsedText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(bidiIsolate(content.title))
                    .bigText(content.expandedText)
            )
            .setContentIntent(openDownloadsIntent(context))
        content.subText?.let { builder.setSubText(it) }
        when {
            content.percent != null ->
                builder.setProgress(100, content.percent, false)
            content.indeterminate ->
                builder.setProgress(0, 0, true)
        }
        content.actions.forEach { action ->
            when (action) {
                DownloadNotificationActionKind.PAUSE -> builder.addAction(
                    android.R.drawable.ic_media_pause,
                    localized.getString(R.string.download_action_pause),
                    actionIntent(
                        context,
                        DownloadNotificationActionKind.PAUSE,
                        content.recordId
                    )
                )
                DownloadNotificationActionKind.RESUME -> builder.addAction(
                    android.R.drawable.ic_media_play,
                    localized.getString(R.string.download_action_resume),
                    actionIntent(
                        context,
                        DownloadNotificationActionKind.RESUME,
                        content.recordId
                    )
                )
                DownloadNotificationActionKind.CANCEL -> builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    localized.getString(R.string.download_action_cancel),
                    actionIntent(
                        context,
                        DownloadNotificationActionKind.CANCEL,
                        content.recordId
                    )
                )
            }
        }
        return builder
    }

    /**
     * Round 106: the minimal ongoing notification Android
     * forces on a foreground service while download
     * notifications are off in-app — no file title, no
     * progress, no actions, and (now) no per-download
     * children beside it. Finished/failed alerts are fully
     * off in that state (postFinished). The Settings hint
     * states this.
     */
    private fun buildMinimalProgressNotification(
        context: Context,
        localized: Context
    ): Notification = NotificationCompat.Builder(
        context,
        channelId(downloadProgressChannelKind(false))
    )
        .setSmallIcon(R.drawable.ic_stat_download)
        .setContentTitle(
            localized.getString(R.string.downloads_channel_name)
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setForegroundServiceBehavior(
            NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
        )
        .setContentIntent(openDownloadsIntent(context))
        .build()

    /**
     * One download's ongoing progress notification (round
     * 104 content, round 106 per-download): title, percent
     * + downloaded/total + speed collapsed, ETA in the
     * sub-text, status/size/speed/ETA expanded, its own
     * Pause/Cancel actions; tap opens Downloads.
     *
     * Round 103: PRIORITY_DEFAULT (was LOW) on the
     * DEFAULT-importance silent channel, public visibility,
     * and FOREGROUND_SERVICE_IMMEDIATE — without it Android
     * 12+ may defer a foreground-service notification by up
     * to 10 seconds, and LOW filed it in Samsung's collapsed
     * silent section with no status-bar icon.
     */
    private fun buildProgressNotificationForContent(
        context: Context,
        localized: Context,
        content: DownloadNotificationContent
    ): Notification {
        val builder = NotificationCompat.Builder(
            context,
            channelId(downloadProgressChannelKind(true))
        )
            .setSmallIcon(R.drawable.ic_stat_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            // Round 105: no timestamp in the header — it
            // competes with the sub-text (ETA) for the same
            // short slot and truncated it; a live progress
            // notification's post time says nothing anyway.
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
            .setContentIntent(openDownloadsIntent(context))
        return applyContent(context, localized, builder, content).build()
    }

    /** Generic ongoing post while nothing is active yet
     *  (service starting ahead of the action that creates
     *  the work); replaced by the first download's own
     *  notification in the same start command. */
    private fun buildGenericProgressNotification(
        context: Context,
        localized: Context
    ): Notification = NotificationCompat.Builder(
        context,
        channelId(downloadProgressChannelKind(true))
    )
        .setSmallIcon(R.drawable.ic_stat_download)
        .setContentTitle(
            localized.getString(R.string.downloads_channel_name)
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setForegroundServiceBehavior(
            NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
        )
        .setContentIntent(openDownloadsIntent(context))
        .build()

    /**
     * The single ongoing progress notification (pre-106
     * shape, kept for callers that need one post): the
     * first content of the per-download set, or the
     * minimal/generic post. The live shade is synced by
     * [syncProgressNotifications].
     */
    fun buildProgressNotification(
        context: Context,
        records: List<DownloadRecord>
    ): Notification {
        val localized = LanguageUtils.wrapContext(context)
        DownloadSettings.ensureLoaded(context)
        if (!DownloadSettings.notifications.value) {
            return buildMinimalProgressNotification(context, localized)
        }
        val language = LanguageUtils.getSavedLanguage(context)
        val content = downloadProgressNotificationContents(
            records, language, labels(localized),
            nowMs = System.currentTimeMillis(),
            transitional = transitionalSnapshot(),
            wifiWaitingIds = DownloadManager.wifiWaitingIds(records)
        ).firstOrNull()
            ?: return buildGenericProgressNotification(context, localized)
        return buildProgressNotificationForContent(
            context, localized, content
        )
    }

    /** What a content post looks like, for change detection:
     *  an unchanged child is not re-posted on every tick. */
    private fun progressContentSignature(
        content: DownloadNotificationContent
    ): String = listOf(
        content.title,
        content.collapsedText,
        content.expandedText,
        content.subText.orEmpty(),
        content.percent?.toString().orEmpty(),
        content.indeterminate.toString(),
        content.actions.joinToString(",")
    ).joinToString("\n")

    /**
     * Round 106 — sync the whole per-download progress set
     * to [records]:
     *
     * - one notification per downloading record (2–3
     *   concurrent each visible, each with its own
     *   Pause/Cancel), plus transitional/resuming posts
     *   (see [downloadProgressNotificationContents]);
     * - distinct allocated ids, stable per download while
     *   its post lives, released only on cancellation;
     * - the first content is the primary: the service
     *   asserts it via startForeground (no duplicate
     *   summary beside a single download), the fallback
     *   posts it directly — same ids, same content either
     *   way, so handing over between service and fallback
     *   changes nothing in the shade;
     * - children whose content changed are re-posted,
     *   unchanged children are left alone;
     * - posts for downloads that left the set (paused,
     *   cancelled, finished, deleted, toggle turned off)
     *   are stale: cancelled at once, or returned for the
     *   service to cancel after it has asserted the new
     *   primary ([deferStaleCancellation]), so the service
     *   is never momentarily foreground-less when the
     *   primary switches;
     * - the legacy single post (summary id) and pool posts
     *   orphaned by a previous process are swept once.
     *
     * Notifications off in-app: no children, primary is
     * the minimal forced post. No POST_NOTIFICATIONS grant:
     * children are not posted (their signatures stay
     * unposted, so a later grant posts them on the next
     * sync); the primary is still built for
     * startForeground, which Android hides until granted.
     */
    fun syncProgressNotifications(
        context: Context,
        records: List<DownloadRecord>,
        deferStaleCancellation: Boolean
    ): DownloadProgressSyncResult {
        ensureChannel(context)
        DownloadSettings.ensureLoaded(context)
        val localized = LanguageUtils.wrapContext(context)
        val notificationsOn = DownloadSettings.notifications.value
        val canPost = DownloadManager.canPostNotifications(context)
        val contents = if (notificationsOn) {
            val language = LanguageUtils.getSavedLanguage(context)
            downloadProgressNotificationContents(
                records, language, labels(localized),
                nowMs = System.currentTimeMillis(),
                transitional = transitionalSnapshot(),
                wifiWaitingIds =
                    DownloadManager.wifiWaitingIds(records)
            )
        } else {
            emptyList()
        }
        // Decide the new set under the registry lock:
        // prune landed transitional states, allocate ids,
        // work out stale posts and changed children.
        data class ChildPost(
            val notificationId: Int,
            val content: DownloadNotificationContent
        )
        val childPosts = mutableListOf<ChildPost>()
        var primaryId = PROGRESS_NOTIFICATION_ID
        var primaryContent: DownloadNotificationContent? = null
        val staleIds = mutableListOf<Int>()
        synchronized(registryLock) {
            val recordsById = records.associateBy { it.id }
            transitionalStates.entries.removeAll { (id, state) ->
                val record = recordsById[id]
                record == null || when (state) {
                    DownloadTransitionalState.PAUSING,
                    DownloadTransitionalState.CANCELLING ->
                        !record.isActive
                    DownloadTransitionalState.RESUMING ->
                        record.status != DownloadStatus.QUEUED
                }
            }
            val assignedContents =
                mutableListOf<Pair<Int, DownloadNotificationContent>>()
            for (content in contents) {
                val id = downloadProgressNotificationId(
                    content.recordId, progressIdAssignments
                ) ?: continue
                progressIdAssignments[content.recordId] = id
                assignedContents += id to content
            }
            val liveRecordIds =
                assignedContents.map { it.second.recordId }.toSet()
            val staleRecordIds = progressIdAssignments.keys
                .filter { it !in liveRecordIds }
            for (recordId in staleRecordIds) {
                val assignedId = progressIdAssignments[recordId]
                if (assignedId != null &&
                    assignedId == foregroundPrimaryId
                ) {
                    // Round 107: this post is the live
                    // foreground primary (its download just
                    // paused/finished under a direct push).
                    // Keep the assignment so the service's
                    // next sync — after it asserts the next
                    // primary — still knows to cancel it;
                    // dropping it here would strand the post
                    // in the shade beside its replacement.
                    continue
                }
                progressIdAssignments.remove(recordId)
                    ?.let { staleIds += it }
                postedProgressSignatures.remove(recordId)
            }
            if (!legacyProgressSwept) {
                legacyProgressSwept = true
                // Posts a previous process left behind: pool
                // ids nobody owns now, and the legacy single
                // post when it is not about to be the primary.
                val owned = progressIdAssignments.values.toSet()
                for (id in PROGRESS_ID_POOL_BASE until
                    PROGRESS_NOTIFICATION_ID) {
                    if (id !in owned && id !in staleIds) {
                        staleIds += id
                    }
                }
            }
            val primary = assignedContents.firstOrNull()
            if (primary != null) {
                primaryId = primary.first
                primaryContent = primary.second
                // The legacy/minimal summary must not linger
                // beside the per-download set.
                if (PROGRESS_NOTIFICATION_ID !in staleIds) {
                    staleIds += PROGRESS_NOTIFICATION_ID
                }
                postedProgressSignatures[primary.second.recordId] =
                    progressContentSignature(primary.second)
                for ((id, content) in assignedContents.drop(1)) {
                    val signature = progressContentSignature(content)
                    if (canPost &&
                        postedProgressSignatures[content.recordId] !=
                        signature
                    ) {
                        postedProgressSignatures[content.recordId] =
                            signature
                        childPosts += ChildPost(id, content)
                    }
                }
            }
        }
        // Post changed children (outside the lock).
        if (canPost) {
            for (child in childPosts) {
                try {
                    NotificationManagerCompat.from(context).notify(
                        child.notificationId,
                        buildProgressNotificationForContent(
                            context, localized, child.content
                        )
                    )
                } catch (_: SecurityException) {
                    // Permission revoked between check and post;
                    // forget the signature so a later sync
                    // retries instead of believing it posted.
                    synchronized(registryLock) {
                        postedProgressSignatures.remove(
                            child.content.recordId
                        )
                    }
                }
            }
        }
        if (!deferStaleCancellation) {
            cancelProgressNotificationIds(context, staleIds)
        }
        val primaryNotification = when {
            !notificationsOn ->
                buildMinimalProgressNotification(context, localized)
            primaryContent != null ->
                buildProgressNotificationForContent(
                    context, localized, primaryContent!!
                )
            else ->
                buildGenericProgressNotification(context, localized)
        }
        return DownloadProgressSyncResult(
            primaryNotificationId = primaryId,
            primaryNotification = primaryNotification,
            staleNotificationIds = if (deferStaleCancellation) {
                staleIds
            } else {
                emptyList()
            },
            contentRecordIds = contents.map { it.recordId }
        )
    }

    /**
     * Cancel progress posts by id (stale set members).
     * Round 107: the live foreground primary is never
     * cancelled here — the service removes it by stopping,
     * or makes it cancellable by asserting a new primary
     * first (registry updated in startForegroundCompat
     * before the stale cancel runs).
     */
    fun cancelProgressNotificationIds(
        context: Context,
        notificationIds: Collection<Int>
    ) {
        for (id in notificationIds) {
            if (id == foregroundPrimaryId) continue
            try {
                NotificationManagerCompat.from(context).cancel(id)
            } catch (_: Exception) {
                // Nothing to clean up is not an error.
            }
        }
    }

    /**
     * Round 106: remove one download's progress post (it
     * paused / cancelled / finished / was deleted) and
     * release its id slot. Its paused/finished alert is a
     * different id and is untouched. If it was the
     * foreground primary, the service's next sync asserts
     * the next download and this cancel is re-issued then;
     * cancelling here first is what clears it when no
     * service is running (fallback / direct push).
     */
    fun cancelProgressFor(context: Context, recordId: String) {
        val notificationId = synchronized(registryLock) {
            transitionalStates.remove(recordId)
            postedProgressSignatures.remove(recordId)
            // Round 107: if this post is the live foreground
            // primary, keep its assignment — the service's
            // next sync cancels it after asserting the next
            // primary (or stopping removes it). Removing the
            // assignment here would strand it (see sync).
            if (progressIdAssignments[recordId] ==
                foregroundPrimaryId
            ) {
                null
            } else {
                progressIdAssignments.remove(recordId)
            }
        }
        if (notificationId != null) {
            cancelProgressNotificationIds(
                context, listOf(notificationId)
            )
        }
    }

    /**
     * Progress set posted directly (not via the service)
     * when the foreground-service start was refused — e.g.
     * a gated download restarted by the network callback
     * while the app is backgrounded (round 103). Round
     * 106: exactly the service's set — same per-download
     * ids, contents and actions, primary included — so
     * the fallback shade is indistinguishable and handing
     * back to the service reuses the live posts. The
     * manager cancels the set when no work remains
     * ([cancelProgress]).
     */
    fun postProgressFallback(
        context: Context,
        records: List<DownloadRecord>,
        serviceOwnsPrimary: Boolean = false
    ) {
        DownloadSettings.ensureLoaded(context)
        if (!DownloadSettings.notifications.value ||
            !DownloadManager.canPostNotifications(context)
        ) {
            // Toggle off / grant gone mid-download: the
            // fallback posts must not linger as stale
            // progress (the service path keeps only its
            // minimal forced post in that state).
            cancelProgress(context)
            return
        }
        val sync = syncProgressNotifications(
            context, records, deferStaleCancellation = false
        )
        if (sync.contentRecordIds.isEmpty()) {
            cancelProgress(context)
            return
        }
        if (serviceOwnsPrimary) {
            // Round 107: the running service owns the
            // primary post via startForeground; children
            // were synced above, and the manager re-raises
            // the service so it re-asserts the primary
            // (new content, or the next download after a
            // switch) itself. Direct-notifying over the
            // foreground id (the old transitional push)
            // replaced the foreground post with a regular
            // one under the same id — exactly the standing
            // a Recents swipe then failed to respect.
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(
                sync.primaryNotificationId,
                sync.primaryNotification
            )
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    /**
     * Remove every progress post: the per-download set,
     * the minimal/generic summary, and any pool post a
     * previous process orphaned. Paused/finished alerts
     * (separate ids above the pool) survive. A running
     * foreground service re-asserts its primary on its
     * next sync; callers use this when work is idle, the
     * service is stopping, or the fallback is done.
     */
    fun cancelProgress(context: Context) {
        synchronized(registryLock) {
            // Round 107: keep the live foreground primary's
            // assignment (its cancel below is filtered); the
            // service's next sync cancels it after asserting
            // its replacement, instead of stranding it.
            val foregroundRecordId = progressIdAssignments
                .entries.firstOrNull {
                    it.value == foregroundPrimaryId
                }?.key
            progressIdAssignments.keys
                .filter { it != foregroundRecordId }
                .forEach { progressIdAssignments.remove(it) }
            postedProgressSignatures.clear()
            // Transitional states are NOT cleared here: a
            // toggle-off / permission-gone cleanup must not
            // forget a pause/cancel still unwinding, or the
            // next sync would resurrect "Downloading…" for
            // it. Landed states are pruned by the sync and
            // cleared by their landing paths.
        }
        cancelProgressNotificationIds(
            context,
            (PROGRESS_ID_POOL_BASE..PROGRESS_NOTIFICATION_ID).toList()
        )
    }

    /**
     * Round 104: paused notification left behind when a
     * download is paused — percent + size so far with
     * Resume/Cancel, on the silent progress channel (the
     * user just tapped Pause; no heads-up buzz). Tap opens
     * Downloads. Toggle-off / no grant: nothing posts,
     * exactly like the finished alert.
     *
     * Round 105: posted by the manager on EVERY user-pause
     * landing (in-app too, not only from the shade), and
     * ongoing with no auto-cancel — tapping it (or opening
     * the app) must not dismiss the only Resume the shade
     * offers. It clears when the download resumes, is
     * cancelled or is deleted (cancelRecordAlert).
     */
    fun postPaused(context: Context, record: DownloadRecord) {
        // Round 106: the pause has landed — its transitional
        // progress post comes down whatever the toggle/grant
        // state (the paused alert below replaces it when
        // posting is allowed; posting the alert first would
        // leave both up, cancelling first is one shade
        // update either way).
        cancelProgressFor(context, record.id)
        DownloadSettings.ensureLoaded(context)
        if (!DownloadSettings.notifications.value) return
        if (!DownloadManager.canPostNotifications(context)) return
        ensureChannel(context)
        val localized = LanguageUtils.wrapContext(context)
        val language = LanguageUtils.getSavedLanguage(context)
        val content = downloadPausedNotificationContent(
            record, language, labels(localized)
        )
        val builder = NotificationCompat.Builder(
            context,
            channelId(downloadProgressChannelKind(true))
        )
            .setSmallIcon(R.drawable.ic_stat_download)
            .setOngoing(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        try {
            NotificationManagerCompat.from(context).notify(
                downloadPausedNotificationId(record.id),
                applyContent(context, localized, builder, content).build()
            )
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    /**
     * Round 104: clear a download's standing alert (paused or
     * finished/failed — one shared id) when it is resumed,
     * cancelled or deleted, so the shade never offers Resume
     * for a download that is already running/gone.
     */
    fun cancelRecordAlert(context: Context, recordId: String) {
        try {
            NotificationManagerCompat.from(context)
                .cancel(downloadFinishedNotificationId(recordId))
        } catch (_: Exception) {
            // Nothing to clean up is not an error.
        }
    }

    /**
     * One-shot completed/failed notification for [record]
     * (round 104: title, size, save path / failure reason,
     * Resume on failure; tap opens Downloads).
     */
    fun postFinished(context: Context, record: DownloadRecord) {
        // Round 106: finished/failed — its progress post
        // (and any transitional overlay) comes down even
        // when the alert itself is toggled off, so a stale
        // "Downloading…" never outlives the download.
        cancelProgressFor(context, record.id)
        DownloadSettings.ensureLoaded(context)
        if (!DownloadSettings.notifications.value) return
        if (!DownloadManager.canPostNotifications(context)) {
            // Round 103: say so in the log instead of vanishing
            // silently — a missing grant / app-level switch is
            // the one cause code cannot fix from here (the
            // Downloads screen requests the grant in context).
            Log.w(
                "DownloadService",
                "Finished alert suppressed: notifications not " +
                    "permitted for the app"
            )
            return
        }
        ensureChannel(context)
        val localized = LanguageUtils.wrapContext(context)
        val language = LanguageUtils.getSavedLanguage(context)
        val content = downloadFinishedNotificationContent(
            record, language, labels(localized)
        )
        val builder = NotificationCompat.Builder(
            context, FINISHED_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_stat_download)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // HIGH (round 103): a finished download must alert
            // heads-up, not slip silently into the shade.
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        try {
            NotificationManagerCompat.from(context).notify(
                downloadFinishedNotificationId(record.id),
                applyContent(context, localized, builder, content).build()
            )
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    /**
     * Round 104: tapping any download notification opens the
     * Downloads tab (MainActivity feeds [EXTRA_OPEN_DOWNLOADS]
     * into [DownloadsDeepLink]), not just wherever the app
     * was left.
     */
    private fun openDownloadsIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DOWNLOADS, true)
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Round 107: one notification button's PendingIntent.
     * Broadcast to the explicit, non-exported
     * [DownloadActionReceiver] — never a foreground-service
     * start, which is what made every tap depend on
     * (re)starting the service from the background (dead
     * for a paused download with no service running, racy
     * against the service's own stops when it was). The
     * intent's unique data URI + request code name this
     * download and this action, so concurrent, paused,
     * finished/failed and fallback buttons can never alias
     * each other (PendingIntent identity ignores extras).
     * Every notification kind builds its buttons here via
     * applyContent, so the fallback shade is identical.
     */
    private fun actionIntent(
        context: Context,
        kind: DownloadNotificationActionKind,
        id: String
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        downloadActionRequestCode(kind, id),
        downloadActionIntent(context, kind, id),
        PendingIntent.FLAG_UPDATE_CURRENT or
            PendingIntent.FLAG_IMMUTABLE
    )

}
