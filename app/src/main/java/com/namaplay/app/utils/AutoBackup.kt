package com.namaplay.app.utils

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Round 81, item 8 — automatic backup (device-only, no account).
 *
 * What it does: on the user's chosen interval, [AutoBackupWorker]
 * writes the exact same plain backup JSON the manual Export button
 * writes ([BackupUtils.buildBackupJson]) to a user-visible folder —
 * `Downloads/NamaPlay` through MediaStore on API 29+ (no storage
 * permission, and the files survive uninstalling the app, which is
 * the point of a backup), or the app-specific Documents folder on
 * API 24–28 where MediaStore Downloads needs a permission this app
 * does not ask for. The newest [RETENTION_COUNT] automatic files are
 * kept; older automatic files (never manual exports) are deleted.
 *
 * Why plain, never encrypted: an encrypted backup needs a password,
 * and a password is never stored anywhere in this app (round 53).
 * Encrypting automatically would mean either storing the password
 * (defeats the encryption) or a Keystore-wrapped key that dies with
 * the app install (the file could never be restored after the data
 * loss a backup exists for). So automatic files are plain JSON —
 * stated plainly in Settings — and the manual encrypted export stays
 * the password-protected option.
 *
 * Scheduling: one unique periodic WorkManager job (interval + a
 * preferred time of day as the initial-delay alignment; WorkManager
 * timing is inexact by design and the Settings text says "around"
 * the chosen time). [syncSchedule] on app start re-creates the job
 * if it is missing (KEEP, so opening the app never postpones it) and
 * queues one immediate run when a backup is already due (device was
 * off, job was deferred past the interval, or the setting arrived
 * via a restored backup and no automatic file exists yet).
 *
 * The settings (enabled / interval / time of day) ride inside every
 * backup file (see BackupUtils.BackupAutoBackupSettings) so a
 * restore brings the schedule back; the last-success stamp is
 * device state and is deliberately NOT in the file, so importing
 * can never fake a fresh backup. Importing a backup that enables
 * automatic backup schedules it at once — that writes at most one
 * new file, never a loop.
 */
object AutoBackup {
    private const val TAG = "AutoBackup"

    const val PREFS_NAME = "auto_backup"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_INTERVAL_HOURS = "interval_hours"
    private const val KEY_TIME_MINUTES = "time_minutes"
    private const val KEY_LAST_SUCCESS_AT = "last_success_at"
    private const val KEY_LAST_FILE_NAME = "last_file_name"

    const val UNIQUE_WORK_NAME = "namaplay-auto-backup"
    const val UNIQUE_NOW_WORK_NAME = "namaplay-auto-backup-now"

    /** Preset intervals in hours: daily, every 3 days, weekly, monthly. */
    val PRESET_INTERVAL_HOURS: List<Int> = listOf(24, 72, 168, 720)

    const val DEFAULT_INTERVAL_HOURS = 24
    const val MIN_INTERVAL_HOURS = 1
    const val MAX_INTERVAL_HOURS = 8760 // one year
    const val DEFAULT_TIME_MINUTES = 3 * 60 // 03:00

    /** Automatic files kept; older automatic files are pruned. */
    const val RETENTION_COUNT = 5

    const val FILE_PREFIX = "namaplay-auto-backup-"
    const val FOLDER_NAME = "NamaPlay"

    data class Settings(
        val enabled: Boolean = false,
        val intervalHours: Int = DEFAULT_INTERVAL_HOURS,
        /** Preferred time of day, minutes after midnight (0..1439). */
        val timeMinutes: Int = DEFAULT_TIME_MINUTES
    ) {
        val isPreset: Boolean get() = intervalHours in PRESET_INTERVAL_HOURS
    }

    fun settings(context: Context): Settings = try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        Settings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            intervalHours = sanitizeIntervalHours(
                prefs.getInt(KEY_INTERVAL_HOURS, DEFAULT_INTERVAL_HOURS)
            ),
            timeMinutes = sanitizeTimeMinutes(
                prefs.getInt(KEY_TIME_MINUTES, DEFAULT_TIME_MINUTES)
            )
        )
    } catch (e: Exception) {
        Log.e(TAG, "Error reading auto-backup settings", e)
        Settings()
    }

    fun lastSuccessAt(context: Context): Long = try {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SUCCESS_AT, 0L)
    } catch (_: Exception) {
        0L
    }

    fun lastFileName(context: Context): String? = try {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_FILE_NAME, null)
    } catch (_: Exception) {
        null
    }

    /**
     * Persist [settings] (Settings UI, backup import) and make the
     * schedule match at once. REPLACE, not UPDATE/KEEP: the interval
     * or time may have changed, and the next run must follow the new
     * choice. Disabling cancels both jobs; existing files stay.
     */
    fun update(context: Context, settings: Settings) {
        val clean = Settings(
            enabled = settings.enabled,
            intervalHours = sanitizeIntervalHours(settings.intervalHours),
            timeMinutes = sanitizeTimeMinutes(settings.timeMinutes)
        )
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, clean.enabled)
                .putInt(KEY_INTERVAL_HOURS, clean.intervalHours)
                .putInt(KEY_TIME_MINUTES, clean.timeMinutes)
                // commit: the worker queued below must read the new
                // values even if the process dies right after.
                .commit()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving auto-backup settings", e)
        }
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!clean.enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            workManager.cancelUniqueWork(UNIQUE_NOW_WORK_NAME)
            return
        }
        enqueuePeriodic(context, clean, ExistingPeriodicWorkPolicy.REPLACE)
        // Enabling with no automatic file yet (first enable, or the
        // setting arrived via import): make the first file soon
        // instead of silently waiting a whole interval. Round 93
        // audit: the same applies when a backup is already DUE
        // (re-enabled after a long off period, or the interval was
        // shortened past the last success) — the periodic job's
        // initial delay to the preferred time must not postpone
        // an overdue backup by up to a day.
        if (isDue(lastSuccessAt(context), clean.intervalHours,
                System.currentTimeMillis())) {
            enqueueNow(context)
        }
    }

    /**
     * App-start sync: keep the periodic job alive without ever
     * postponing it (KEEP), and run once now if a backup is due.
     */
    fun syncSchedule(context: Context) {
        val current = settings(context)
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!current.enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            workManager.cancelUniqueWork(UNIQUE_NOW_WORK_NAME)
            return
        }
        enqueuePeriodic(context, current, ExistingPeriodicWorkPolicy.KEEP)
        if (isDue(lastSuccessAt(context), current.intervalHours, System.currentTimeMillis())) {
            enqueueNow(context)
        }
    }

    /** One immediate run (due check, "Back up now"). */
    fun enqueueNow(context: Context) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_NOW_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AutoBackupWorker>()
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
        )
    }

    private fun enqueuePeriodic(
        context: Context,
        settings: Settings,
        policy: ExistingPeriodicWorkPolicy
    ) {
        val now = System.currentTimeMillis()
        val initialDelayMs = initialDelayMs(now, settings.timeMinutes, TimeZone.getDefault())
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            settings.intervalHours.toLong(), TimeUnit.HOURS
        )
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, policy, request)
    }

    /**
     * Writes one automatic backup file now (worker + "Back up now"
     * share this). Returns the file name on success, null on failure;
     * the last-success stamp is written only after the file is
     * verified non-empty, so a failed write never looks fresh.
     * Call off the main thread.
     */
    fun runBackupNow(context: Context): String? {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val fileName = autoBackupFileName(LanguageUtils.getSavedLanguage(appContext), now)
        val json = BackupUtils.buildBackupJson(appContext)
        val written = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeToDownloads(appContext, fileName, json)
            } else {
                writeToAppDocuments(appContext, fileName, json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Automatic backup write failed", e)
            false
        }
        if (!written) return null
        try {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putLong(KEY_LAST_SUCCESS_AT, now)
                .putString(KEY_LAST_FILE_NAME, fileName)
                .commit()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving auto-backup stamp", e)
        }
        pruneOldFiles(appContext)
        return fileName
    }

    // ---- Pure scheduling / naming logic (unit-tested) ----

    fun sanitizeIntervalHours(hours: Int): Int =
        hours.coerceIn(MIN_INTERVAL_HOURS, MAX_INTERVAL_HOURS)

    fun sanitizeTimeMinutes(minutes: Int): Int = minutes.coerceIn(0, 24 * 60 - 1)

    /** Parses a typed custom interval (Persian/Arabic digits ok); null if invalid. */
    fun parseCustomIntervalHours(input: String): Int? {
        val value = input.trim().toLatinDigits().toIntOrNull() ?: return null
        return value.takeIf { it in MIN_INTERVAL_HOURS..MAX_INTERVAL_HOURS }
    }

    /**
     * True when an automatic backup should run now: never ran, or
     * the last success is at least one interval old. A last-success
     * stamp in the future (clock moved back) is not due.
     */
    fun isDue(lastSuccessAtMs: Long, intervalHours: Int, nowMs: Long): Boolean {
        if (lastSuccessAtMs <= 0L) return true
        val intervalMs = sanitizeIntervalHours(intervalHours) * 3_600_000L
        return nowMs - lastSuccessAtMs >= intervalMs
    }

    /**
     * Delay from [nowMs] to the next occurrence of [timeMinutes]
     * (today if still ahead, else tomorrow) in [timeZone]. Always
     * strictly positive so a just-passed time waits for tomorrow
     * instead of firing immediately at an unchosen moment; the
     * due-check covers a genuinely overdue backup.
     */
    fun initialDelayMs(nowMs: Long, timeMinutes: Int, timeZone: TimeZone): Long {
        val minutes = sanitizeTimeMinutes(timeMinutes)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        cal.set(Calendar.HOUR_OF_DAY, minutes / 60)
        cal.set(Calendar.MINUTE, minutes % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= nowMs) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis - nowMs
    }

    /**
     * Automatic file name: language-calendar date stamp (Jalali in
     * fa, like manual export) + 24h time, Latin digits so the folder
     * sorts chronologically within one language.
     */
    fun autoBackupFileName(
        language: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val time = String.format(
            Locale.US, "%02d%02d",
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
        )
        return "$FILE_PREFIX${formatFileDateStamp(nowMillis, language, timeZone)}-$time.json"
    }

    /** True for files this feature wrote (retention only ever deletes these). */
    fun isAutoBackupFileName(name: String): Boolean =
        name.startsWith(FILE_PREFIX) && name.endsWith(".json")

    /**
     * Names to delete so only the newest [keep] automatic files
     * remain. [namesNewestFirst] must already be newest-first;
     * non-automatic names are never returned.
     */
    fun filesToPrune(namesNewestFirst: List<String>, keep: Int = RETENTION_COUNT): List<String> =
        namesNewestFirst.filter { isAutoBackupFileName(it) }.drop(keep.coerceAtLeast(0))

    // ---- File writing ----

    /** API 29+: Downloads/NamaPlay via MediaStore, no permission. */
    @SuppressLint("NewApi") // callers guard API 29+
    private fun writeToDownloads(context: Context, fileName: String, json: String): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME"
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return false
        val ok = try {
            resolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null && (querySize(context, uri) ?: 0L) > 0L
        } catch (e: Exception) {
            Log.e(TAG, "Automatic backup MediaStore write failed", e)
            false
        }
        if (!ok) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
                // Nothing sensible to do; the pending row is invisible.
            }
            return false
        }
        val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
        return true
    }

    @SuppressLint("NewApi") // callers guard API 29+
    private fun querySize(context: Context, uri: Uri): Long? = try {
        context.contentResolver.query(
            uri, arrayOf(MediaStore.Downloads.SIZE), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    } catch (_: Exception) {
        null
    }

    /** API 24–28: app-specific Documents/NamaPlay (no permission). */
    private fun writeToAppDocuments(context: Context, fileName: String, json: String): Boolean {
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), FOLDER_NAME
        )
        if (!dir.exists() && !dir.mkdirs()) return false
        val target = File(dir, fileName)
        val tmp = File(dir, "$fileName.tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (tmp.length() == 0L) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        return tmp.renameTo(target) && target.length() > 0L
    }

    /** Deletes automatic files beyond the newest [RETENTION_COUNT]. */
    private fun pruneOldFiles(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                pruneDownloads(context)
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), FOLDER_NAME
                )
                val files = dir.listFiles()
                    ?.filter { isAutoBackupFileName(it.name) }
                    ?.sortedByDescending { it.lastModified() }
                    ?: return
                files.drop(RETENTION_COUNT).forEach { it.delete() }
            }
        } catch (e: Exception) {
            // Retention failure must not fail the backup itself.
            Log.e(TAG, "Automatic backup retention failed", e)
        }
    }

    @SuppressLint("NewApi") // callers guard API 29+
    private fun pruneDownloads(context: Context) {
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.DATE_MODIFIED
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
        val args = arrayOf(
            "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME%",
            "$FILE_PREFIX%"
        )
        val rows = mutableListOf<Pair<Long, String>>()
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, args,
            "${MediaStore.Downloads.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                rows += cursor.getLong(idCol) to (cursor.getString(nameCol) ?: "")
            }
        }
        val pruneNames = filesToPrune(rows.map { it.second }).toSet()
        if (pruneNames.isEmpty()) return
        // Delete by id, newest-first order already applied: skip the
        // kept newest rows even when names repeat after a rename.
        var kept = 0
        for ((id, name) in rows) {
            if (!isAutoBackupFileName(name)) continue
            if (kept < RETENTION_COUNT) {
                kept++
                continue
            }
            if (name in pruneNames) {
                val uri = Uri.withAppendedPath(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString()
                )
                try {
                    resolver.delete(uri, null, null)
                } catch (e: Exception) {
                    Log.e(TAG, "Could not prune old automatic backup", e)
                }
            }
        }
    }
}
