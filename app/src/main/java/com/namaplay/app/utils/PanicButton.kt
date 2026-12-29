package com.namaplay.app.utils

import android.content.Context

/**
 * Player panic button (round 8, item 5; close sequence hardened round 9).
 *
 * The button saves the current playback position and then closes the app
 * completely, removing it from the recent-apps list. It does NOT open any
 * web page: the original Wikipedia idea was replaced by close-and-remove
 * (Jason's update, 2026-12-07), so the position must be flushed through
 * the EXISTING continue-watching path before the task is finished —
 * see VideoPlayerActivity.panicClose in the player activity.
 *
 * Round 10: the round 9 sequence failed on Jason's A26 (2.10.0) for a
 * different reason than round 9 assumed — Process.killProcess() ran
 * synchronously on the same call stack right after finishAffinity() /
 * finishAndRemoveTask(), so the process died before ActivityManager had
 * processed the task removal, and the system preserved the recents
 * entry for the dead process. panicClose() therefore removes the
 * task as a task (ActivityManager.getAppTasks() ->
 * AppTask.finishAndRemoveTask()).
 *
 * Round 112: the delayed killProcess() backstop is gone entirely.
 * With in-app downloads it interrupted active transfers mid-write,
 * and the START_STICKY download service was restarted by the system
 * in a fresh process — the app resurrected itself after a panic
 * close.
 *
 * Round 113: panic must not stop downloads either. Round 112
 * parked them as PAUSED, stopped the service and cleared its
 * notifications; Jason reported the notification gone and the
 * download stopped/paused after panic. panicClose() now
 * re-asserts the foreground download service + notification
 * before finishing/removing the task, and onTaskRemoved keeps
 * active work running (stopWithTask=false) exactly like a
 * Recents swipe: transfers continue, notification stays, state
 * is never parked as PAUSED by panic. No process kill.
 *
 * Own SharedPreferences file on purpose: StorageUtils.kt must not be
 * edited by this round, and the toggle is a single boolean that does not
 * belong with the playback-history/favorites stores.
 */
object PanicButton {
    /**
     * Round 112: the panic (quick-exit) button must not read as
     * just another black-circle neighbour (back/lock/settings):
     * it sits apart from that group and carries its own
     * red-to-orange gradient disc with a white X, so it is
     * recognisable at a glance in an emergency and never
     * mistaken for a plain close/back button. ARGB longs so
     * the palette is unit-testable without Compose.
     */
    val GRADIENT_COLORS_ARGB: List<Long> = listOf(
        0xFFB71C1CL, // deep red
        0xFFD84315L  // deep orange (dark enough for white X)
    )

    /** Extra gap (dp) between the panic button and its neighbours. */
    const val EXTRA_SEPARATION_DP: Int = 8

    private const val PREFS_NAME = "panic_button_prefs"
    private const val KEY_ENABLED = "panic_button_enabled"

    /**
     * Default ON so the feature is visible in the player; the Settings
     * toggle can turn it off, which hides the icon immediately (the
     * player re-reads this pref on resume).
     */
    fun isPanicButtonEnabled(context: Context): Boolean = try {
        // Raw read: a wrong-typed stored value must not throw
        // ClassCastException into the player/settings.
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .all[KEY_ENABLED] as? Boolean ?: true
    } catch (_: Exception) {
        true
    }

    fun setPanicButtonEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled).apply()
        } catch (_: Exception) {
            // A failed write keeps the previous value.
        }
    }
}
