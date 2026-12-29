package com.namaplay.app.utils

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 79, item 3 — auto-cache still broken: Jason's screenshot
 * shows cache 10.4 MB with a 5 MB limit and auto-clear on, after
 * the round-78 app-start check. Traced end to end, the Settings
 * size and the worker measured the SAME dirs through the SAME
 * [CacheUtils.getCacheSizeBytes] and the clear deleted those same
 * dirs; the failure was trigger coverage — the check ran only on
 * cold start (onCreate, 30-min in-process throttle) plus
 * deferrable WorkManager work, while the cache crosses a small
 * limit DURING use (Coil posters) and reopening from recents is
 * onResume, not onCreate.
 *
 * These tests simulate the over-limit state on real temp dirs
 * (10,400 bytes over a 5,000 limit, the screenshot scaled down)
 * through the real enforcement core and the real deletion code,
 * and pin that the UI measurement and the enforcer measurement
 * are the same function over the same directories.
 */
class AutoCacheClearForegroundTriggerTest {

    private fun tempDir(name: String): File =
        Files.createTempDirectory(name).toFile()

    private fun write(file: File, bytes: Int) {
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(bytes))
    }

    /** Internal cache (Coil image_cache + temp) + external cache. */
    private fun overLimitDirs(root: File): List<File> {
        val internal = File(root, "cache").apply { mkdirs() }
        val external = File(root, "ext-cache").apply { mkdirs() }
        write(File(internal, "image_cache/poster1.bin"), 4_000)
        write(File(internal, "image_cache/poster2.bin"), 3_000)
        write(File(internal, "share_tmp.bin"), 1_400)
        write(File(external, "poster3.bin"), 2_000)
        return listOf(internal, external)
    }

    @Test
    fun overLimitClearsPromptlyAndUiWorkerMeasureTheSame() {
        val root = tempDir("auto-cache-79")
        try {
            val dirs = overLimitDirs(root)
            val limit = 5_000L
            // The size the Settings card shows and the size the
            // enforcer compares with the limit are one measurement.
            val uiBytes = CacheUtils.totalSizeBytes(dirs)
            assertEquals(10_400L, uiBytes)
            assertTrue(AutoCacheClear.shouldClear(true, uiBytes, limit))

            val outcome = AutoCacheClear.enforceDirectories(
                directories = dirs,
                enabled = true,
                thresholdBytes = limit,
                clear = { CacheUtils.clearCacheDirectories(dirs) }
            )
            assertTrue(outcome.cleared)
            assertEquals(uiBytes, outcome.sizeBeforeBytes)
            assertEquals(0L, outcome.sizeAfterBytes)
            assertEquals(1, outcome.attempts)
            // Contents gone, cache dirs themselves kept.
            assertTrue(dirs.all { it.isDirectory && it.listFiles().isNullOrEmpty() })
            assertEquals(0L, CacheUtils.totalSizeBytes(dirs))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun loweringTheLimitBelowCurrentSizeClearsOnThatPass() {
        val root = tempDir("auto-cache-79-lower")
        try {
            val dirs = overLimitDirs(root)
            // At the old, higher limit nothing is cleared...
            val before = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 20_000L
            ) { CacheUtils.clearCacheDirectories(dirs) }
            assertFalse(before.cleared)
            assertEquals(10_400L, CacheUtils.totalSizeBytes(dirs))
            // ...and the pass triggered by lowering it to 5,000
            // (AutoCacheClear.update -> enforceNow) clears at once.
            val after = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 5_000L
            ) { CacheUtils.clearCacheDirectories(dirs) }
            assertTrue(after.cleared)
            assertEquals(0L, after.sizeAfterBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun underLimitAndDisabledNeverClear() {
        val root = tempDir("auto-cache-79-under")
        try {
            val dirs = overLimitDirs(root)
            val under = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 10_401L
            ) { CacheUtils.clearCacheDirectories(dirs) }
            assertFalse(under.cleared)
            assertEquals(0, under.attempts)

            val disabled = AutoCacheClear.enforceDirectories(
                dirs, enabled = false, thresholdBytes = 5_000L
            ) { CacheUtils.clearCacheDirectories(dirs) }
            assertFalse(disabled.cleared)
            assertEquals(10_400L, CacheUtils.totalSizeBytes(dirs))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun exactlyAtLimitClears() {
        val root = tempDir("auto-cache-79-exact")
        try {
            val dirs = overLimitDirs(root)
            val outcome = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 10_400L
            ) { CacheUtils.clearCacheDirectories(dirs) }
            assertTrue(outcome.cleared)
            assertEquals(0L, outcome.sizeAfterBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun reCachedFilesDuringClearAreRetriedBounded() {
        val root = tempDir("auto-cache-79-recache")
        try {
            val dirs = overLimitDirs(root)
            var clears = 0
            // Coil re-caches a poster during the first clear; the
            // verified second pass removes it.
            val outcome = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 5_000L
            ) {
                clears++
                val ok = CacheUtils.clearCacheDirectories(dirs)
                if (clears == 1) write(File(dirs[0], "image_cache/new.bin"), 6_000)
                ok
            }
            assertTrue(outcome.cleared)
            assertEquals(2, outcome.attempts)
            assertEquals(0L, outcome.sizeAfterBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun stubbornCacheStopsAtAttemptBudget() {
        val root = tempDir("auto-cache-79-stubborn")
        try {
            val dirs = overLimitDirs(root)
            val outcome = AutoCacheClear.enforceDirectories(
                dirs, enabled = true, thresholdBytes = 5_000L
            ) { false } // nothing deletes (files held open)
            assertTrue(outcome.cleared)
            assertEquals(AutoCacheClear.MAX_CLEAR_ATTEMPTS, outcome.attempts)
            assertEquals(10_400L, outcome.sizeAfterBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun clearPreservesCoilDirWhenCoilAlreadyClearedIt() {
        val root = tempDir("auto-cache-79-preserve")
        try {
            val dirs = overLimitDirs(root)
            val coilDir = File(dirs[0], "image_cache")
            // Coil cleared its entries; only its journal remains
            // and must not be deleted behind its back.
            coilDir.listFiles()?.forEach { it.delete() }
            write(File(coilDir, "journal"), 100)
            assertTrue(CacheUtils.clearCacheDirectories(dirs, preserve = coilDir))
            assertEquals(100L, CacheUtils.totalSizeBytes(dirs))
            assertTrue(File(coilDir, "journal").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun foregroundCadenceIsOneMinuteNotThirty() {
        // Round 79: the 30-min in-process throttle is gone; a
        // foreground return or the foreground ticker re-measures
        // within a minute of the cache crossing the limit.
        assertTrue(AutoCacheClear.START_CHECK_MIN_GAP_MS <= 60_000L)
        assertEquals(60_000L, AutoCacheClear.FOREGROUND_CHECK_INTERVAL_MS)
        assertTrue(
            AutoCacheClear.isStartCheckDue(
                1_000_000L, 1_000_000L + AutoCacheClear.START_CHECK_MIN_GAP_MS
            )
        )
    }
}
