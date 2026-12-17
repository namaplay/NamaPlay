package com.namaplay.app.utils

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 78, item 1 — auto-cache sometimes did not clear over the
 * limit. Root causes: the only trigger was a daily, battery-not-low
 * periodic check (deferrable for days, never on app start), the
 * periodic request was KEEP so stale constraints survived updates,
 * only the first external cache dir was measured/cleared, one bad
 * entry aborted the size walk into a partial undercount, and a
 * failed clear still reported success. Pins the pure parts of the
 * fix: retry budget, app-start throttle, interval, cache-dir
 * de-duplication and the robust directory measurement.
 */
class AutoCacheClearRound78Test {

    private val mb = 1024L * 1024

    @Test
    fun defaultsStayOnAt500MbWith5MbFloor() {
        assertTrue(AutoCacheClear.DEFAULT_ENABLED)
        assertEquals(500 * mb, AutoCacheClear.Threshold.DEFAULT.bytes)
        assertEquals(5, AutoCacheClear.MIN_CUSTOM_MB)
        assertEquals(5 * mb, AutoCacheClear.Threshold.entries.minOf { it.bytes })
    }

    @Test
    fun periodicBackstopIsSixHoursNotDaily() {
        assertEquals(6L, AutoCacheClear.CHECK_INTERVAL_HOURS)
    }

    @Test
    fun retryOnlyWhileStillOverTheLimitAndBudgetLasts() {
        val limit = 500 * mb
        // Still over after a clear: retry within the budget.
        assertTrue(AutoCacheClear.shouldRetryAfterClear(true, limit, limit, 0))
        assertTrue(
            AutoCacheClear.shouldRetryAfterClear(
                true, limit + 1, limit, AutoCacheClear.MAX_CLEAR_ATTEMPTS - 1
            )
        )
        // Budget spent: stop, next app-start/periodic check tries again.
        assertFalse(
            AutoCacheClear.shouldRetryAfterClear(
                true, limit + 1, limit, AutoCacheClear.MAX_CLEAR_ATTEMPTS
            )
        )
        // Clear worked (below the limit): no retry.
        assertFalse(AutoCacheClear.shouldRetryAfterClear(true, limit - 1, limit, 0))
        assertFalse(AutoCacheClear.shouldRetryAfterClear(true, 0L, limit, 0))
        // Disabled never retries.
        assertFalse(AutoCacheClear.shouldRetryAfterClear(false, limit + 1, limit, 0))
    }

    @Test
    fun appStartCheckIsDueOncePerProcessThenThrottled() {
        val gap = AutoCacheClear.START_CHECK_MIN_GAP_MS
        // Fresh process: always due.
        assertTrue(AutoCacheClear.isStartCheckDue(0L, 1_000_000L))
        // Rotation/recreation inside the gap: not due.
        assertFalse(AutoCacheClear.isStartCheckDue(1_000_000L, 1_000_000L + gap - 1))
        // After the gap: due again.
        assertTrue(AutoCacheClear.isStartCheckDue(1_000_000L, 1_000_000L + gap))
    }

    @Test
    fun cacheDirectoriesIncludeEveryExternalDirOnce() {
        val root = Files.createTempDirectory("cache-dirs").toFile()
        try {
            val internal = File(root, "cache").apply { mkdirs() }
            val external1 = File(root, "ext1").apply { mkdirs() }
            val external2 = File(root, "ext2").apply { mkdirs() }
            val dirs = CacheUtils.cacheDirectories(
                internal,
                arrayOf(external1, external2, external1, null, internal)
            )
            assertEquals(listOf(internal, external1, external2), dirs)
            assertEquals(
                emptyList<File>(),
                CacheUtils.cacheDirectories(null, arrayOf(null, null))
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun directorySizeCountsNestedFilesAndToleratesMissingDirs() {
        val root = Files.createTempDirectory("cache-size").toFile()
        try {
            File(root, "a.bin").writeBytes(ByteArray(100))
            val nested = File(root, "image_cache").apply { mkdirs() }
            File(nested, "b.bin").writeBytes(ByteArray(250))
            File(nested, "empty").mkdirs()
            assertEquals(350L, CacheUtils.directorySize(root))
            assertEquals(0L, CacheUtils.directorySize(File(root, "missing")))
            assertEquals(0L, CacheUtils.directorySize(null))
        } finally {
            root.deleteRecursively()
        }
    }
}
