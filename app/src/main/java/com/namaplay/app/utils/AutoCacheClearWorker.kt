package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Round 55 (item 6) — background half of automatic cache clearing
 * (scheduled by [AutoCacheClear.syncSchedule]: on app start, every
 * [AutoCacheClear.CHECK_INTERVAL_HOURS] hours, and once immediately
 * when the setting is enabled / the threshold changes).
 *
 * Measures the cache off the main thread and clears it only when
 * [AutoCacheClear.shouldClear] says so. The in-memory image cache is
 * deliberately kept ([CacheUtils.clearCache] with
 * clearMemoryCache = false): if the app happens to be in the
 * foreground, posters already on screen stay put instead of flickering
 * and re-downloading; only the on-disk cache is freed.
 *
 * Round 78 (item 1): the clear is VERIFIED — the cache is measured
 * again afterwards, and if it is still at/over the threshold (files
 * that were open, a failed delete, new files written mid-clear) the
 * work retries with backoff up to [AutoCacheClear.MAX_CLEAR_ATTEMPTS]
 * times instead of reporting success and waiting for the next
 * periodic run. A failed measure/clear retries the same bounded way.
 *
 * Round 79, item 3: this worker is now only the background
 * BACKSTOP (periodic + durability if the process dies mid-pass).
 * Prompt clearing happens in-process via
 * [AutoCacheClear.enforceNow] on app start / foreground return /
 * foreground ticker / setting change / Settings entry, because a
 * deferrable job cannot clear "promptly" and the cache crosses a
 * small limit during use, after any start check. The worker runs
 * the identical [AutoCacheClear.enforceBlocking] pass, so every
 * trigger measures and deletes exactly the same thing.
 */
class AutoCacheClearWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            withContext(Dispatchers.IO) {
                val outcome = AutoCacheClear.enforceBlocking(applicationContext)
                val enabled = AutoCacheClear.isEnabled(applicationContext)
                val thresholdBytes =
                    AutoCacheClear.choice(applicationContext).effectiveBytes
                // Still over after the in-pass bounded retries
                // (round 78): one more WorkManager retry with
                // backoff, bounded the same way, then the next
                // trigger (foreground/start/periodic) tries again.
                if (AutoCacheClear.shouldRetryAfterClear(
                        enabled, outcome.sizeAfterBytes, thresholdBytes,
                        runAttemptCount
                    )
                ) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e(TAG, "Auto cache clear check failed", e)
            if (runAttemptCount < AutoCacheClear.MAX_CLEAR_ATTEMPTS) {
                Result.retry()
            } else {
                Result.success()
            }
        }
    }

    private companion object {
        const val TAG = "AutoCacheClearWorker"
    }
}
