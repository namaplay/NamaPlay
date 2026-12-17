package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Round 55 (item 6) — automatic cache clearing.
 *
 * Design: a SIZE threshold, not a plain interval. The cache is only
 * cleared when it has actually grown past the chosen size, so a small
 * cache is never churned (posters would just be re-downloaded for no
 * benefit, which matters on slow/metered networks) and a large one is
 * trimmed without the user remembering the manual "Clear Cache" card.
 * A WorkManager periodic check (every [CHECK_INTERVAL_HOURS] hours,
 * no constraints, no network needed) measures the cache in the
 * background and clears it only when [shouldClear] says so;
 * enabling the setting, lowering the threshold, or restoring a
 * backup also queues one immediate check so an already-oversized
 * cache does not wait for the next period.
 *
 * Round 78 (item 1) — "sometimes doesn't clear": the check was
 * daily AND battery-not-low AND never ran on app start, so a cache
 * that crossed the limit during use (the normal way it crosses)
 * stayed over it until a periodic run Android could defer for days
 * (Doze / standby / battery-low). Now [syncSchedule] — called on
 * every app start — also queues one immediate check (throttled
 * in-process so rotations do not re-measure), the period is
 * 6 hours with no battery constraint (measuring + deleting cache
 * files is cheap housekeeping), the periodic request is enqueued
 * with UPDATE so an old request's stale constraints never survive
 * an app update (KEEP kept them forever), and the worker verifies
 * the size after clearing and retries a bounded number of times
 * instead of reporting success and waiting a day.
 *
 * Default ON with a generous 500 MB threshold: the feature was asked
 * for as a capability of the app, the cache is disposable by
 * definition (cached images + temp files only — see [CacheUtils];
 * favorites, history, settings, downloads and backups live outside
 * the cache dirs and are never touched), and 500 MB is far above a
 * normal poster cache, so nothing visible happens until the cache is
 * genuinely bloated. The toggle + threshold live in Settings right
 * under the manual clear card, on phone and TV alike (the manual
 * card is shown on both; TV storage is if anything tighter, and
 * unlike new-episode notifications this needs no permission or
 * notification surface).
 *
 * Round 56 (item 2) — a CUSTOM threshold next to the presets: the
 * user types a size in MB ([MIN_CUSTOM_MB]..[MAX_CUSTOM_MB]). The
 * whole selection is one [Choice]: the preset, the remembered
 * custom amount (kept even while a preset is selected, so tapping
 * "Custom" again shows the old value), and which of the two is in
 * effect. Storage reuses the round-55 threshold key — a preset name
 * or [CUSTOM_STORED_VALUE] — plus one new key for the custom MB, so
 * a pre-round-56 backup (preset name, no custom field) restores
 * exactly as before, and an older app reading a new backup maps
 * "CUSTOM" to its 500 MB default instead of failing.
 *
 * Round 57 (item 5) — the custom amount is displayed in MB,
 * exactly as typed ([formatCustomMb]), never through
 * [CacheUtils.formatSize]: that formatter switches to GB at
 * 1024 MB with one decimal, so a typed 9800 MB showed as
 * "9.6 GB" and 6000 MB as "5.9 GB" — Jason read those back as
 * 9600/5900, i.e. the saved value looked rounded even though
 * storage (a whole number of MB) was always exact. Unit
 * convention: the custom amount is MB end to end — typed,
 * stored, backed up and shown — while the presets keep their
 * round-55 labels (100/250/500 MB, 1 GB) via formatSize.
 *
 * Round 71 (item 6) — the floor drops from 50 MB to 5 MB, as low
 * as is reasonably safe, at Jason's request: 5/10/50 MB presets
 * join the ladder and the custom minimum is 5 MB. Clearing only
 * ever deletes disposable cache (see [CacheUtils]) and the check
 * runs on app start / periodically (round 78), so a
 * 5 MB ceiling cannot churn continuously or lose data — its only
 * cost, chosen by the user, is posters being re-downloaded after
 * each clear. Below 5 MB even a handful of posters would trip
 * the check every time, so 5 MB is the floor. Existing stored
 * values are untouched: every previously valid preset/custom
 * amount (all >= 50 MB) stays valid and is never clamped up.
 *
 * Round 79, item 3 — STILL broken (Jason's screenshot: cache
 * 10.4 MB, limit 5 MB, auto on). Traced end to end: the Settings
 * size and the worker measure the SAME dirs through the SAME
 * [CacheUtils.getCacheSizeBytes], and the clear deletes those
 * same dirs — measurement was never the mismatch. The triggers
 * were: the round-78 check ran only from MainActivity.onCreate
 * (cold start, throttled 30 min in-process) plus a deferrable
 * WorkManager one-time/6-hour periodic. But the cache crosses a
 * small limit DURING use — Coil's disk cache is uncapped (its
 * default is a share of free disk), so browsing posters takes it
 * from cleared to 10.4 MB in one session, after the start check
 * already passed; reopening from recents is onResume, not
 * onCreate, so no check ran at all while the process lived; and
 * the Settings size was a stale `remember` value that a
 * background clear never refreshed. Fix: enforcement is now a
 * direct in-process pass ([enforceNow] / [enforce], same code
 * the worker runs) triggered on app start, on every return to
 * the foreground, every [FOREGROUND_CHECK_INTERVAL_MS] while
 * the app is in the foreground, immediately when the setting is
 * enabled/lowered, and when Settings opens (which then re-reads
 * the size). WorkManager stays only as the background backstop
 * for a cache that grows while the process is dead. An
 * over-limit cache therefore clears within a minute of crossing
 * during use, and at once on start / foreground return /
 * threshold change — never "when Android feels like running a
 * deferrable job".
 */
object AutoCacheClear {
    private const val TAG = "AutoCacheClear"

    /**
     * Periodic backstop interval. The app-start check in
     * [syncSchedule] is the primary trigger; this only covers a
     * cache that crosses the limit while the app stays open or
     * unused for a long stretch. 6 hours (was 24, round 78) with
     * no constraints — Android may still defer it, which is why it
     * is only the backstop.
     */
    const val CHECK_INTERVAL_HOURS = 6L

    /**
     * Minimum gap between app-start / foreground-return checks in
     * one process, so a rotation / activity recreation does not
     * re-walk the cache. A fresh process (the usual cold start)
     * always checks. Round 79: 30 min -> 60 s — the old gap meant
     * a cache that crossed the limit just after a check stayed
     * over it for half an hour of foreground use; measuring a few
     * hundred cache files once a minute is negligible, and the
     * foreground ticker below uses the same cadence.
     */
    const val START_CHECK_MIN_GAP_MS = 60L * 1000

    /**
     * How often the cache is re-measured while the app is in the
     * foreground (round 79): the cache crosses a small limit
     * during browsing, so a start-only check can never catch it.
     */
    const val FOREGROUND_CHECK_INTERVAL_MS = 60L * 1000

    /** Bounded retries when a clear leaves the cache over. */
    const val MAX_CLEAR_ATTEMPTS = 3

    /** When the last app-start/foreground check ran (this process). */
    @Volatile
    private var lastStartCheckMs = 0L

    /** Serializes every enforcement pass (UI, ticker, worker). */
    private val enforceLock = Any()

    /** In-process enforcement scope; never the main thread. */
    private val enforceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Coalescing for [enforceNow]: one running pass + one queued. */
    private val enforceRunning = AtomicBoolean(false)
    private val enforcePending = AtomicBoolean(false)

    @Volatile
    private var foregroundJob: Job? = null

    // Unique-work names deliberately carry no package prefix.
    private const val UNIQUE_WORK_NAME = "auto_cache_clear"
    private const val UNIQUE_NOW_WORK_NAME = "auto_cache_clear_now"

    const val DEFAULT_ENABLED = true

    private const val PREFS = "auto_cache_clear"
    private const val ENABLED_KEY = "auto_cache_clear_enabled"
    private const val THRESHOLD_KEY = "auto_cache_clear_threshold"
    private const val CUSTOM_MB_KEY = "auto_cache_clear_custom_mb"

    /** Stored in the threshold key / backup when the custom amount is in effect. */
    const val CUSTOM_STORED_VALUE = "CUSTOM"

    /**
     * Custom-amount bounds, in MB. The 5 MB floor is round 71,
     * item 6 (was 50 MB): as low as reasonably safe — see the
     * class KDoc. The ceiling (10 GB) is far past any real poster
     * cache while still catching a runaway one.
     */
    const val MIN_CUSTOM_MB = 5
    const val MAX_CUSTOM_MB = 10 * 1024

    private const val BYTES_PER_MB = 1024L * 1024

    /**
     * Cache-size ceiling the user picks from. Stored by [name] in
     * preferences and in backups; unknown values fall back to
     * [DEFAULT] instead of crashing (same rule as AppFontSize).
     */
    enum class Threshold(val bytes: Long) {
        // Round 71, item 6: low presets below the old 50 MB floor.
        MB_5(5L * 1024 * 1024),
        MB_10(10L * 1024 * 1024),
        MB_50(50L * 1024 * 1024),
        MB_100(100L * 1024 * 1024),
        MB_250(250L * 1024 * 1024),
        MB_500(500L * 1024 * 1024),
        GB_1(1024L * 1024 * 1024);

        companion object {
            val DEFAULT: Threshold = MB_500

            fun fromStoredValue(value: String?): Threshold =
                entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
                    ?: DEFAULT
        }
    }

    /**
     * The user's threshold selection (round 56): a [threshold]
     * preset, a remembered [customMb] amount, and [customSelected]
     * saying which one is in effect. [customMb] survives switching
     * back to a preset; it is only ever a validated value (see
     * [sanitizedCustomMb]) or null. A custom selection without a
     * valid amount (hand-edited prefs/backup) falls back to the
     * preset instead of clearing at a nonsense size.
     */
    data class Choice(
        val threshold: Threshold = Threshold.DEFAULT,
        val customMb: Int? = null,
        val customSelected: Boolean = false
    ) {
        /** True when the custom amount is the one in effect. */
        val isCustom: Boolean
            get() = customSelected && sanitizedCustomMb(customMb) != null

        /** The size ceiling actually enforced, in bytes. */
        val effectiveBytes: Long
            get() = if (isCustom) customMb!!.toLong() * BYTES_PER_MB
            else threshold.bytes

        /** Value for the threshold preference / backup field. */
        val storedValue: String
            get() = if (isCustom) CUSTOM_STORED_VALUE else threshold.name

        companion object {
            /**
             * Rebuilds a choice from stored values (preferences or a
             * backup). Unknown preset names and out-of-bounds custom
             * amounts fall back safely; a preset-only old backup
             * (customMb = null) restores exactly that preset.
             */
            fun fromStored(storedValue: String?, customMb: Int?): Choice {
                val custom = sanitizedCustomMb(customMb)
                return if (storedValue?.trim().equals(CUSTOM_STORED_VALUE, ignoreCase = true)
                    && custom != null
                ) {
                    Choice(customMb = custom, customSelected = true)
                } else {
                    Choice(
                        threshold = Threshold.fromStoredValue(storedValue),
                        customMb = custom,
                        customSelected = false
                    )
                }
            }
        }
    }

    /** [mb] itself when it is a usable custom amount, else null. */
    fun sanitizedCustomMb(mb: Int?): Int? =
        mb?.takeIf { it in MIN_CUSTOM_MB..MAX_CUSTOM_MB }

    /**
     * Display label for a custom amount: the exact whole MB the
     * user typed ("9800 MB", Persian digits in the Persian UI),
     * at every size. Deliberately NOT [CacheUtils.formatSize] on
     * the byte count — that switches to one-decimal GB at
     * 1024 MB (9800 MB -> "9.6 GB"), which reads as a different,
     * rounded amount (round 57, item 5). The unit letters stay
     * Latin, same convention as formatSize. Also used for the
     * dialog's min/max labels, so the bounds are stated in the
     * same unit the field takes ("5 MB".."10240 MB", not
     * "10 GB" for a field that wants 10240).
     */
    fun formatCustomMb(mb: Int, language: String): String =
        "$mb MB".localizeDigits(language)

    /**
     * Parses the custom-amount field: a whole number of MB within
     * [MIN_CUSTOM_MB]..[MAX_CUSTOM_MB], else null. Persian and
     * Arabic-Indic digits are accepted (the field is prefilled with
     * Persian digits in the Persian UI, and a Persian keyboard types
     * them), as are grouping separators ("1,024" / "۱٬۰۲۴") and
     * surrounding spaces. Anything else — empty, decimals, signs,
     * letters, overflow — is rejected, never clamped silently.
     */
    fun parseCustomMb(input: String): Int? {
        val digits = input.toLatinDigits()
            .filterNot { it.isWhitespace() || it == ',' || it == '٬' }
        if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return null
        return sanitizedCustomMb(digits.toLongOrNull()?.let {
            if (it > Int.MAX_VALUE) null else it.toInt()
        })
    }

    /**
     * The whole decision, pure and unit-tested: clear only when the
     * feature is on AND the measured cache has reached the threshold.
     * At exactly the threshold it clears, so the cache is kept
     * strictly below the chosen size.
     */
    fun shouldClear(enabled: Boolean, cacheBytes: Long, thresholdBytes: Long): Boolean =
        enabled && cacheBytes >= thresholdBytes

    fun shouldClear(enabled: Boolean, cacheBytes: Long, threshold: Threshold): Boolean =
        shouldClear(enabled, cacheBytes, threshold.bytes)

    /**
     * Round 78 — after a clear, retry (with WorkManager backoff)
     * only while the cache is STILL at/over the threshold and the
     * attempt budget lasts: files that were open during the first
     * pass usually delete on a later one, but a cache that cannot
     * get below the limit must not loop forever — the next
     * app-start / periodic check tries again.
     */
    fun shouldRetryAfterClear(
        enabled: Boolean,
        cacheBytesAfter: Long,
        thresholdBytes: Long,
        runAttemptCount: Int
    ): Boolean =
        shouldClear(enabled, cacheBytesAfter, thresholdBytes) &&
            runAttemptCount < MAX_CLEAR_ATTEMPTS

    /** Whether an app-start check is due (see [START_CHECK_MIN_GAP_MS]). */
    fun isStartCheckDue(lastCheckMs: Long, nowMs: Long): Boolean =
        lastCheckMs <= 0L || nowMs - lastCheckMs >= START_CHECK_MIN_GAP_MS

    /** Outcome of one enforcement pass (round 79). */
    data class EnforceOutcome(
        val sizeBeforeBytes: Long,
        val sizeAfterBytes: Long,
        val cleared: Boolean,
        val attempts: Int
    )

    /**
     * The enforcement core, pure over [directories] + [clear] so
     * unit tests simulate Jason's exact state (10.4 MB over a
     * 5 MB limit) on real temp dirs. Measures with
     * [CacheUtils.totalSizeBytes] — the same function behind the
     * Settings size display — clears through [clear] only when
     * [shouldClear], then re-measures and retries a bounded
     * number of times while still over (files open during the
     * first pass, Coil journal rewrites, posters re-cached
     * mid-clear). Never loops forever: a cache that cannot get
     * under the limit is left for the next trigger.
     */
    internal fun enforceDirectories(
        directories: List<File>,
        enabled: Boolean,
        thresholdBytes: Long,
        clear: () -> Boolean
    ): EnforceOutcome {
        val sizeBefore = CacheUtils.totalSizeBytes(directories)
        if (!shouldClear(enabled, sizeBefore, thresholdBytes)) {
            return EnforceOutcome(sizeBefore, sizeBefore, cleared = false, attempts = 0)
        }
        var attempts = 0
        var sizeAfter = sizeBefore
        while (attempts < MAX_CLEAR_ATTEMPTS) {
            attempts++
            clear()
            sizeAfter = CacheUtils.totalSizeBytes(directories)
            if (!shouldClear(enabled, sizeAfter, thresholdBytes)) break
        }
        return EnforceOutcome(sizeBefore, sizeAfter, cleared = true, attempts = attempts)
    }

    /**
     * One enforcement pass against the real cache dirs, blocking
     * (call off the main thread). The ONE code path every trigger
     * runs — app start, foreground return/ticker, setting change,
     * Settings entry and the WorkManager worker — so they can
     * never disagree about size, limit or what gets deleted.
     * The in-memory image cache is kept (posters on screen do not
     * flicker/re-download); only the on-disk cache is freed.
     * Serialized on [enforceLock]: overlapping triggers queue
     * behind the running pass and then re-decide with fresh
     * settings instead of racing two clears.
     */
    fun enforceBlocking(context: Context): EnforceOutcome {
        val appContext = context.applicationContext
        synchronized(enforceLock) {
            val enabled = isEnabled(appContext)
            val thresholdBytes = choice(appContext).effectiveBytes
            val outcome = enforceDirectories(
                directories = CacheUtils.cacheDirectories(appContext),
                enabled = enabled,
                thresholdBytes = thresholdBytes,
                clear = { CacheUtils.clearCache(appContext, clearMemoryCache = false) }
            )
            if (outcome.cleared) {
                Log.i(
                    TAG,
                    "Auto-cleared cache ${outcome.sizeBeforeBytes} -> " +
                        "${outcome.sizeAfterBytes} bytes " +
                        "(limit $thresholdBytes, attempts ${outcome.attempts})"
                )
            }
            return outcome
        }
    }

    /** [enforceBlocking] on IO, for callers that refresh UI after it. */
    suspend fun enforce(context: Context): EnforceOutcome =
        withContext(Dispatchers.IO) { enforceBlocking(context) }

    /**
     * Fire-and-forget enforcement (round 79): runs NOW in-process
     * on IO instead of queueing deferrable WorkManager work that
     * Android may postpone past the moment the user looks at the
     * size. Coalesced: a call during a running pass queues
     * exactly one more pass, which re-reads the latest setting
     * (so lowering the limit mid-pass is never lost).
     */
    fun enforceNow(context: Context) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext)) return
        if (!enforceRunning.compareAndSet(false, true)) {
            enforcePending.set(true)
            return
        }
        enforceScope.launch {
            try {
                do {
                    enforcePending.set(false)
                    try {
                        enforceBlocking(appContext)
                    } catch (e: Exception) {
                        Log.e(TAG, "Auto cache clear check failed", e)
                    }
                } while (enforcePending.get())
            } finally {
                enforceRunning.set(false)
            }
        }
    }

    /**
     * Foreground return (round 79): reopening from recents is
     * onResume with the process alive — the old code checked only
     * in onCreate, so this path never cleared anything. Throttled
     * by [START_CHECK_MIN_GAP_MS] so dialog/player returns do not
     * re-walk the cache; the ticker covers the rest.
     */
    fun onAppForeground(context: Context) {
        val nowMs = System.currentTimeMillis()
        if (isStartCheckDue(lastStartCheckMs, nowMs)) {
            lastStartCheckMs = nowMs
            enforceNow(context)
        }
    }

    /**
     * While the app is in the foreground, re-measure every
     * [FOREGROUND_CHECK_INTERVAL_MS] (round 79): browsing posters
     * is what pushes a small limit over, and only a check during
     * use can clear it promptly. Started/stopped with the main
     * activity's resume/pause, so nothing runs in the background
     * (the WorkManager periodic is the background backstop).
     */
    fun startForegroundChecks(context: Context) {
        val appContext = context.applicationContext
        if (foregroundJob?.isActive == true) return
        foregroundJob = enforceScope.launch {
            while (isActive) {
                delay(FOREGROUND_CHECK_INTERVAL_MS)
                if (isEnabled(appContext)) {
                    try {
                        enforceBlocking(appContext)
                    } catch (e: Exception) {
                        Log.e(TAG, "Foreground cache check failed", e)
                    }
                }
            }
        }
    }

    fun stopForegroundChecks() {
        foregroundJob?.cancel()
        foregroundJob = null
    }

    fun isEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(ENABLED_KEY, DEFAULT_ENABLED)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking auto-cache-clear setting", e)
        DEFAULT_ENABLED
    }

    /** The persisted selection; defaults to ON's 500 MB preset. */
    fun choice(context: Context): Choice = try {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        Choice.fromStored(
            prefs.getString(THRESHOLD_KEY, null),
            if (prefs.contains(CUSTOM_MB_KEY)) prefs.getInt(CUSTOM_MB_KEY, -1) else null
        )
    } catch (e: Exception) {
        Log.e(TAG, "Error reading auto-cache-clear threshold", e)
        Choice()
    }

    /**
     * Persist a new choice (Settings toggle/chips/dialog, backup
     * import) and make the schedule match it at once: enabling or
     * changing the threshold queues an immediate check, disabling
     * cancels both the periodic and any pending immediate check.
     */
    fun update(context: Context, enabled: Boolean, choice: Choice) {
        try {
            val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(ENABLED_KEY, enabled)
                .putString(THRESHOLD_KEY, choice.storedValue)
            val custom = sanitizedCustomMb(choice.customMb)
            if (custom != null) editor.putInt(CUSTOM_MB_KEY, custom)
            else editor.remove(CUSTOM_MB_KEY)
            // commit, not apply (round 78): the worker queued right
            // below must read the new values even if the process is
            // killed before an async apply would have flushed.
            editor.commit()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving auto-cache-clear setting", e)
        }
        // No app-start check here: checkNow below is the one
        // immediate check for this change (avoids queueing two).
        // Round 79: that check now runs directly in-process, so
        // lowering the limit below the current size clears at
        // once instead of whenever WorkManager gets to it. The
        // throttle timestamp is stamped so the foreground-return
        // check does not immediately repeat this pass.
        syncSchedule(context, queueStartCheck = false)
        if (enabled) {
            lastStartCheckMs = System.currentTimeMillis()
            checkNow(context)
        }
    }

    /**
     * Enqueues the periodic check when enabled, cancels it when
     * not, and queues one immediate check. Called on app start (so
     * the default-ON schedule exists after an update without
     * opening Settings, and an already-oversized cache is cleared
     * on open instead of waiting for a deferrable periodic run —
     * round 78) and from [update]. UPDATE, not KEEP: KEEP silently
     * retained the first-ever request, so constraint/interval
     * changes in an app update never took effect for existing
     * installs. The immediate check is throttled in-process
     * ([isStartCheckDue]); [update]'s own [checkNow] is not, so a
     * threshold change always re-checks at once.
     */
    fun syncSchedule(context: Context, queueStartCheck: Boolean = true) {
        val appContext = context.applicationContext
        val workManager = WorkManager.getInstance(appContext)
        if (!isEnabled(appContext)) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            workManager.cancelUniqueWork(UNIQUE_NOW_WORK_NAME)
            lastStartCheckMs = 0L
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoCacheClearWorker>(
            CHECK_INTERVAL_HOURS, TimeUnit.HOURS
        )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
        val nowMs = System.currentTimeMillis()
        if (queueStartCheck && isStartCheckDue(lastStartCheckMs, nowMs)) {
            lastStartCheckMs = nowMs
            // Round 79: direct in-process pass on app start, not
            // only a queued job — an already-oversized cache is
            // cleared while the first screen loads.
            enforceNow(appContext)
        }
    }

    /**
     * One immediate check (round 79): the direct in-process pass
     * is the prompt path; the one-time WorkManager job stays as
     * a durability backstop in case the process dies before the
     * pass finishes (it re-decides by size, so running after a
     * successful clear is a cheap no-op measurement).
     */
    fun checkNow(context: Context) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext)) return
        enforceNow(appContext)
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            UNIQUE_NOW_WORK_NAME,
            // APPEND_OR_REPLACE, not REPLACE (round 78): REPLACE
            // cancels a check that is already running/measuring;
            // appending lets it finish and runs one more after it,
            // which re-reads the latest threshold.
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<AutoCacheClearWorker>()
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
        )
    }
}
