package com.namaplay.app.utils

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.work.WorkManager
import java.io.File
import java.nio.file.Files

/**
 * Round 74, item 2 — «پاک کردن همهٔ داده‌های برنامه» / Erase All App
 * Data: the one sanctioned full clear, behind a two-step confirmation
 * in Settings → Advanced. Everything the app persisted goes and the
 * app restarts exactly as a fresh install (welcome screen, default
 * language/theme, every setting at its default).
 *
 * Census of what this erases (every persisted store in the app,
 * swept 2026-12-16; no DataStore, no Room/SQLite of our own):
 *  - filesDir JSON/flag files (StorageUtils): favorites.json,
 *    favorite_groups.json (playlists), favorite_channels.json,
 *    playback_history.json (آخرین تماشاها), watched_episodes.json,
 *    subtitle_settings.json, video_player_settings.json,
 *    font_settings.json, welcome_completed.flag, the per-title
 *    detail cache movie_<id>.json / series_<id>.json (+ .tmp
 *    siblings from atomic writes), custom_background/background.jpg
 *    (round 75 custom background image copy);
 *  - every SharedPreferences file: theme_prefs, app_language_prefs,
 *    server_prefs, favorites_sort, view_mode, app_font_size,
 *    search_history, title_language, bottom_bar, app_security,
 *    series_link_selections, filter_pill_order, explore_tab_order,
 *    live_tv_filter_order (round 76 Live TV filter orders),
 *    search_country_order (round 79 Search countries order),
 *    panic_button_prefs, system_bars, auto_cache_clear, grid_columns,
 *    player_settings_ui, card_display, section_visibility, auto_backup,
 *    header_order, followed_series, custom_background;
 *  - databases/ (WorkManager's own DB: the new-episode and
 *    auto-cache-clear periodic work), cache/ (Coil image_cache,
 *    shared-images, updates) and the external cache dir;
 *  - posted notifications and runtime-permission grants (system
 *    clear-data semantics).
 *
 * What is deliberately NOT touched: anything outside the app's own
 * data — exported backup files (written through the SAF picker to a
 * user-chosen place) and posters/screenshots in the public Pictures
 * folder. Automatic backups are app-private since round 112
 * (filesDir/auto-backups), so they go with the wipe like the rest
 * of the app data — Settings says so; the manual/encrypted export
 * is the copy that survives. Legacy pre-round-112 automatic files
 * in Downloads/NamaPlay are outside app data and stay until the
 * next automatic backup deletes them (AutoBackup).
 *
 * Mechanism: [ActivityManager.clearApplicationUserData] — the exact
 * system «Clear storage» operation. It erases the whole app data
 * directory and the system then kills this process, so no in-memory
 * singleton (theme/language caches, StorageUtils' decoded caches,
 * snapshot-state stores) can write the old state back; the next
 * launch reads pure defaults. Doing the deletion by hand in a live
 * process would race exactly those caches.
 *
 * Fallback, only if the system call reports failure: cancel
 * WorkManager + notifications, recursively delete the contents of
 * the app data dir and the external cache dir, then relaunch the
 * app and kill this process immediately for the same
 * no-write-back reason. The relaunch intent is fired before the
 * kill so the user lands back in a usable, fresh app instead of
 * being dumped to the launcher.
 */
object AppDataWipe {
    private const val TAG = "AppDataWipe"

    /**
     * Erases all app data and restarts the app fresh. Returns true
     * when the wipe was started (the process is about to be killed
     * by the system, or relaunches itself on the fallback path) —
     * callers must not expect to keep running after a true result.
     * Returns false only when nothing could be erased, so the UI
     * can say so instead of pretending.
     */
    fun wipeAllAppData(context: Context): Boolean {
        val appContext = context.applicationContext
        val activityManager =
            appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val systemCleared = try {
            activityManager?.clearApplicationUserData() == true
        } catch (e: Exception) {
            Log.e(TAG, "clearApplicationUserData failed", e)
            false
        }
        if (systemCleared) return true

        // Fallback: manual wipe + relaunch + kill (see class doc).
        Log.w(TAG, "System clear unavailable; falling back to manual wipe")
        return try {
            cancelBackgroundWork(appContext)
            var ok = wipeDirectoryContents(appContext.filesDir.parentFile)
            appContext.externalCacheDir?.let { externalCache ->
                if (!wipeDirectoryContents(externalCache)) ok = false
            }
            // Round 81: API 24-28 automatic backups (app-specific
            // external Documents) go with the wipe, matching the
            // system clear-data semantics above.
            appContext.getExternalFilesDir(null)?.let { externalFiles ->
                if (!wipeDirectoryContents(externalFiles)) ok = false
            }
            if (!ok) {
                Log.e(TAG, "Manual wipe left files behind")
                return false
            }
            relaunchAndKill(appContext)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Manual wipe failed", e)
            false
        }
    }

    private fun cancelBackgroundWork(context: Context) {
        try {
            WorkManager.getInstance(context).cancelAllWork()
        } catch (e: Exception) {
            Log.e(TAG, "Cancelling WorkManager work failed", e)
        }
        try {
            (context.getSystemService(Context.NOTIFICATION_SERVICE)
                as? NotificationManager)?.cancelAll()
        } catch (e: Exception) {
            Log.e(TAG, "Cancelling notifications failed", e)
        }
    }

    private fun relaunchAndKill(context: Context) {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        if (launchIntent != null) {
            context.startActivity(launchIntent)
        }
        // Kill immediately: any singleton still holding pre-wipe
        // state must never get a chance to persist it again.
        Process.killProcess(Process.myPid())
    }

    /**
     * Deletes every entry inside [dir] (the dir itself is kept, so
     * the app-private directory layout the system expects stays in
     * place). Pure java.io — unit-tested. Returns false if anything
     * could not be deleted; deletion of the rest still proceeds.
     */
    internal fun wipeDirectoryContents(dir: File): Boolean {
        val children = try {
            dir.listFiles()
        } catch (e: Exception) {
            Log.e(TAG, "Listing ${dir.path} failed", e)
            null
        } ?: return !dir.exists()
        var ok = true
        for (child in children) {
            if (!deleteRecursively(child)) ok = false
        }
        return ok
    }

    /**
     * Recursive delete that never follows a symlink into its
     * target: a link inside the app data dir is deleted as a link,
     * so a link pointing outside (e.g. at an exported backup
     * folder) can never drag outside files into the wipe.
     */
    /**
     * Symlink test without following the link. Files.isSymbolicLink
     * needs API 26; below that, compare the canonical path against
     * the canonical parent plus name (a plain canonical-vs-absolute
     * comparison would flag every file under a symlinked parent,
     * e.g. /data/user/0).
     */
    internal fun isSymlink(file: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26) {
            return Files.isSymbolicLink(file.toPath())
        }
        return try {
            val parent = file.parentFile ?: return false
            File(parent.canonicalFile, file.name).path != file.canonicalPath
        } catch (e: Exception) {
            false
        }
    }

    internal fun deleteRecursively(file: File): Boolean {
        if (isSymlink(file)) {
            return file.delete()
        }
        if (file.isDirectory) {
            var ok = true
            file.listFiles()?.forEach { child ->
                if (!deleteRecursively(child)) ok = false
            }
            return file.delete() && ok
        }
        return file.delete() || !file.exists()
    }
}
