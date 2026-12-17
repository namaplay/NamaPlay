package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Round 81, item 8 — background half of automatic backup
 * (scheduled by [AutoBackup]: periodic at the chosen interval /
 * time of day, plus one immediate run when a backup is due or the
 * user taps "Back up now").
 *
 * Re-reads the setting at run time: a job queued before the user
 * turned automatic backup off writes nothing. A failed write
 * retries with backoff a bounded number of times; after that the
 * next periodic run (or the app-start due-check, since the
 * last-success stamp was not advanced) tries again.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            withContext(Dispatchers.IO) {
                if (!AutoBackup.settings(applicationContext).enabled) {
                    Result.success()
                } else if (AutoBackup.runBackupNow(applicationContext) != null) {
                    Result.success()
                } else if (runAttemptCount < MAX_ATTEMPTS) {
                    Result.retry()
                } else {
                    Log.e(TAG, "Automatic backup failed after retries")
                    Result.failure()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e(TAG, "Automatic backup failed", e)
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val TAG = "AutoBackupWorker"
        const val MAX_ATTEMPTS = 3
    }
}
