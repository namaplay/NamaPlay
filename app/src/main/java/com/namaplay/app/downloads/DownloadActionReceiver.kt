package com.namaplay.app.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Round 107 — notification actions land here, not on the
 * foreground service.
 *
 * Until round 106 every Pause/Resume/Cancel button was a
 * `PendingIntent.getForegroundService` aimed at
 * [DownloadService]. That made every tap depend on
 * (re)starting a foreground service from the background:
 * a paused download has no service running at all, a
 * running download's service may have been refused
 * foreground or already stopped itself, and on Jason's
 * phone (OneUI, targetSdk 36) those taps simply did
 * nothing — in-app, backgrounded and after closing alike
 * — while the same fragile foreground state is what let
 * a Recents swipe kill the transfer. A broadcast needs
 * none of that: the system delivers it to this explicit,
 * non-exported receiver whether or not the process or the
 * service exists, the receiver loads the persisted
 * records, performs the action in [DownloadManager]
 * (which pumps the engine in-process first), and only
 * then raises the foreground service for background
 * survival. If that raise is refused, the download still
 * runs and the directly-posted fallback notification —
 * whose buttons point at this same receiver — stays
 * live and tappable.
 *
 * Identity: each button's intent is explicit to this
 * receiver, carries its action, a unique data URI
 * ([downloadActionDataUri]) naming action + download,
 * and a matching unique request code
 * ([downloadActionRequestCode]). PendingIntent identity
 * ignores extras, so the data URI is what guarantees
 * Pause of download A can never alias Resume of
 * download B across concurrent, paused, finished and
 * fallback notifications; the id also rides as an extra
 * for the common path, with the URI as its backup.
 */
class DownloadActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val parsed = parseDownloadActionIntent(
            action = intent?.action,
            dataUri = intent?.dataString,
            extraId = intent?.getStringExtra(DownloadService.EXTRA_ID)
        )
        if (parsed == null) {
            Log.w(TAG, "Ignoring malformed download action intent")
            return
        }
        val (kind, id) = parsed
        // The process may have been created for this
        // broadcast alone: persisted records (and the
        // partial-file truth) must be loaded before the
        // action is judged, or a Resume for a download
        // this process has never seen would no-op.
        DownloadManager.ensureLoaded(context)
        val acted = when (kind) {
            DownloadNotificationActionKind.PAUSE ->
                DownloadManager.pause(context, id)
            DownloadNotificationActionKind.RESUME ->
                // Round 110: a 404/410-failed download
                // refreshes its dead link first, like the
                // in-app retry; waiting downloads resume
                // past their gate/backoff.
                DownloadManager.resumeFromNotification(context, id)
            DownloadNotificationActionKind.CANCEL ->
                DownloadManager.cancel(context, id)
        }
        Log.i(TAG, "Notification action $kind for $id acted=$acted")
        if (!acted) {
            // Stale button (download already moved on):
            // re-sync the shade to reality instead of
            // leaving a dead-looking button behind. A
            // paused/finished alert whose action no longer
            // applies is cleared only when the record is
            // gone or no longer in that state — the
            // manager's own landings normally beat us to
            // it; this is the belt to that braces.
            DownloadManager.refreshNotificationStateAfterStaleAction(
                context, id
            )
            return
        }
        // Act first, foreground second. Resume already
        // pumped the job and tried to raise the service
        // inside the manager; raising again here is an
        // idempotent re-assert under the notification-tap
        // exemption, and for pause/cancel with other
        // downloads still running it keeps their service
        // (and notification set) asserted. Idle after a
        // pause/cancel: nothing to raise — the paused
        // Resume alert / cleanup the manager just posted
        // is the shade state, and it survives without a
        // service because its buttons land here.
        DownloadManager.ensureDownloadServiceRunning(force = true)
    }

    companion object {
        private const val TAG = "DownloadActionReceiver"
    }
}

/** Intent action string for a notification [kind]. */
fun downloadActionIntentAction(
    kind: DownloadNotificationActionKind
): String = when (kind) {
    DownloadNotificationActionKind.PAUSE -> DownloadService.ACTION_PAUSE
    DownloadNotificationActionKind.RESUME -> DownloadService.ACTION_RESUME
    DownloadNotificationActionKind.CANCEL -> DownloadService.ACTION_CANCEL
}

/** Notification action kind for an intent [action], or null. */
fun downloadActionKindForIntentAction(
    action: String?
): DownloadNotificationActionKind? = when (action) {
    DownloadService.ACTION_PAUSE -> DownloadNotificationActionKind.PAUSE
    DownloadService.ACTION_RESUME -> DownloadNotificationActionKind.RESUME
    DownloadService.ACTION_CANCEL -> DownloadNotificationActionKind.CANCEL
    else -> null
}

private fun downloadActionSlug(
    kind: DownloadNotificationActionKind
): String = when (kind) {
    DownloadNotificationActionKind.PAUSE -> "pause"
    DownloadNotificationActionKind.RESUME -> "resume"
    DownloadNotificationActionKind.CANCEL -> "cancel"
}

private fun downloadActionKindForSlug(
    slug: String
): DownloadNotificationActionKind? = when (slug) {
    "pause" -> DownloadNotificationActionKind.PAUSE
    "resume" -> DownloadNotificationActionKind.RESUME
    "cancel" -> DownloadNotificationActionKind.CANCEL
    else -> null
}

/**
 * Unique data URI for one download's one notification
 * action (round 107). This is the PendingIntent identity
 * anchor: extras are ignored by PendingIntent matching,
 * the data URI is not, so concurrent downloads and
 * different actions can never share a button's intent.
 */
fun downloadActionDataUri(
    kind: DownloadNotificationActionKind,
    recordId: String
): String =
    "namaplay://downloads/action/${downloadActionSlug(kind)}/" +
        URLEncoder.encode(recordId, "UTF-8")

/**
 * Stable, per-action-per-download PendingIntent request
 * code (round 107), derived from the same identity as
 * [downloadActionDataUri] so the two can never drift.
 */
fun downloadActionRequestCode(
    kind: DownloadNotificationActionKind,
    recordId: String
): Int = downloadActionDataUri(kind, recordId).hashCode()

/**
 * Parse a [downloadActionDataUri] back to its action and
 * download id; null for anything else (round 107).
 */
fun parseDownloadActionDataUri(
    dataUri: String?
): Pair<DownloadNotificationActionKind, String>? {
    val prefix = "namaplay://downloads/action/"
    if (dataUri == null || !dataUri.startsWith(prefix)) return null
    val rest = dataUri.removePrefix(prefix)
    val slash = rest.indexOf('/')
    if (slash <= 0 || slash == rest.length - 1) return null
    val kind = downloadActionKindForSlug(rest.substring(0, slash))
        ?: return null
    val id = try {
        URLDecoder.decode(rest.substring(slash + 1), "UTF-8")
    } catch (_: Exception) {
        return null
    }
    if (id.isBlank()) return null
    return kind to id
}

/**
 * Resolve a delivered action intent (round 107): the
 * data URI is authoritative for both action and id (it
 * is the identity the PendingIntent was matched on);
 * the intent action + id extra are the fallback for an
 * intent built without a URI. A URI/action disagreement
 * is rejected rather than guessed at.
 */
fun parseDownloadActionIntent(
    action: String?,
    dataUri: String?,
    extraId: String?
): Pair<DownloadNotificationActionKind, String>? {
    val fromUri = parseDownloadActionDataUri(dataUri)
    val fromAction = downloadActionKindForIntentAction(action)
    if (fromUri != null) {
        if (fromAction != null && fromAction != fromUri.first) {
            return null
        }
        return fromUri
    }
    if (fromAction == null || extraId.isNullOrBlank()) return null
    return fromAction to extraId
}

/**
 * Build the explicit broadcast intent one notification
 * button fires (round 107): component, action, unique
 * data URI and id extra, all naming the same download.
 */
fun downloadActionIntent(
    context: Context,
    kind: DownloadNotificationActionKind,
    recordId: String
): Intent = Intent(context, DownloadActionReceiver::class.java).apply {
    action = downloadActionIntentAction(kind)
    data = Uri.parse(downloadActionDataUri(kind, recordId))
    putExtra(DownloadService.EXTRA_ID, recordId)
}
