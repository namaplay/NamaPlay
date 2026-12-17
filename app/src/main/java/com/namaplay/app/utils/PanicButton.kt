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
 * entry for the dead process. panicClose() now removes the task as a
 * task (ActivityManager.getAppTasks() -> AppTask.finishAndRemoveTask())
 * and only kills the process after a short main-looper delay
 * (PANIC_KILL_DELAY_MS), once the removal has been processed.
 *
 * Own SharedPreferences file on purpose: StorageUtils.kt must not be
 * edited by this round, and the toggle is a single boolean that does not
 * belong with the playback-history/favorites stores.
 */
object PanicButton {
    private const val PREFS_NAME = "panic_button_prefs"
    private const val KEY_ENABLED = "panic_button_enabled"

    /**
     * Default ON so the feature is visible in the player; the Settings
     * toggle can turn it off, which hides the icon immediately (the
     * player re-reads this pref on resume).
     */
    fun isPanicButtonEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun setPanicButtonEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled).apply()
    }
}
