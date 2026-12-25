package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

/**
 * Round 110 — download-engine hardening:
 *  - bounded auto-retry with exponential backoff (was an
 *    unbounded immediate relaunch loop),
 *  - storage failures fail fast instead of masquerading as
 *    network loss,
 *  - corrupt download-records JSON salvages records instead of
 *    reading as empty and being overwritten.
 * The pause/resume/cancel-during-publish races live in
 * DownloadManager's Android plumbing; their pure decision rules
 * (classification, retry budget) are pinned here and the manager
 * source is census-checked for the atomic-commit guards.
 */
class DownloadEngineRound110Test {

    private val policy = DownloadLogic.DownloadRetryPolicy

    // ---- Backoff / budget ----

    @Test
    fun `backoff doubles from 5s and caps at 5 minutes`() {
        assertEquals(5_000L, policy.backoffMs(1))
        assertEquals(10_000L, policy.backoffMs(2))
        assertEquals(20_000L, policy.backoffMs(3))
        assertEquals(40_000L, policy.backoffMs(4))
        assertEquals(80_000L, policy.backoffMs(5))
        assertEquals(160_000L, policy.backoffMs(6))
        assertEquals(policy.MAX_BACKOFF_MS, policy.backoffMs(7))
        assertEquals(policy.MAX_BACKOFF_MS, policy.backoffMs(100))
    }

    @Test
    fun `only network failures auto-retry and only within budget`() {
        assertTrue(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.NETWORK, 0, autoResume = true
            )
        )
        assertTrue(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.NETWORK,
                policy.MAX_AUTO_RETRIES - 1, autoResume = true
            )
        )
        assertFalse(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.NETWORK,
                policy.MAX_AUTO_RETRIES, autoResume = true
            )
        )
        assertFalse(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.STORAGE, 0, autoResume = true
            )
        )
        assertFalse(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.FATAL, 0, autoResume = true
            )
        )
        assertFalse(
            policy.shouldAutoRetry(
                DownloadLogic.FailureKind.NETWORK, 0, autoResume = false
            )
        )
    }

    @Test
    fun `real progress resets the attempt budget`() {
        // No progress: attempts accumulate.
        assertEquals(3, policy.attemptsAfterFailure(2, 1000, 1000))
        assertEquals(
            3,
            policy.attemptsAfterFailure(
                2, 1000, 1000 + policy.PROGRESS_RESET_BYTES - 1
            )
        )
        // A megabyte of progress: budget restarts.
        assertEquals(
            1,
            policy.attemptsAfterFailure(
                4, 1000, 1000 + policy.PROGRESS_RESET_BYTES
            )
        )
    }

    // ---- Classification ----

    @Test
    fun `storage failures classify as storage not network`() {
        // ENOSPC wrapped the way the filesystem/OkHttp wrap it.
        val enospc = IOException(
            "write failed",
            IOException("No space left on device")
        )
        assertEquals(
            DownloadLogic.FailureKind.STORAGE,
            DownloadLogic.classifyFailure(enospc)
        )
        assertTrue(DownloadLogic.isStorageFull(enospc))
        assertEquals(
            DownloadLogic.FailureKind.STORAGE,
            DownloadLogic.classifyFailure(
                DownloadLogic.StorageWriteException(
                    IOException("disk gone")
                )
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.STORAGE,
            DownloadLogic.classifyFailure(
                java.io.FileNotFoundException("partial missing")
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.STORAGE,
            DownloadLogic.classifyFailure(SecurityException("SAF lost"))
        )
        assertEquals(
            DownloadLogic.FailureKind.STORAGE,
            DownloadLogic.classifyFailure(
                DownloadLogic.DownloadFailed(
                    "Could not create the file in Downloads",
                    DownloadLogic.FailureKind.STORAGE
                )
            )
        )
    }

    @Test
    fun `transport failures classify as network`() {
        assertEquals(
            DownloadLogic.FailureKind.NETWORK,
            DownloadLogic.classifyFailure(
                java.net.UnknownHostException("host")
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.NETWORK,
            DownloadLogic.classifyFailure(
                java.net.SocketTimeoutException("read timed out")
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.NETWORK,
            DownloadLogic.classifyFailure(IOException("connection reset"))
        )
        assertEquals(
            DownloadLogic.FailureKind.NETWORK,
            DownloadLogic.classifyFailure(
                DownloadLogic.DownloadFailed(
                    "HTTP 503", DownloadLogic.FailureKind.NETWORK
                )
            )
        )
    }

    @Test
    fun `fatal failures do not retry`() {
        assertEquals(
            DownloadLogic.FailureKind.FATAL,
            DownloadLogic.classifyFailure(
                DownloadLogic.DownloadFailed("HTTP 404")
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.FATAL,
            DownloadLogic.classifyFailure(
                DownloadLogic.SizeMismatch("too many bytes")
            )
        )
        assertEquals(
            DownloadLogic.FailureKind.FATAL,
            DownloadLogic.classifyFailure(
                IllegalStateException("bug")
            )
        )
    }

    // ---- writeStream storage vs network ----

    @Test
    fun `writeStream wraps local file failure as storage`() {
        val dir = Files.createTempDirectory("dl110").toFile()
        try {
            // A directory where the partial file should be:
            // opening it for write fails locally.
            val notAFile = File(dir, "partial")
            notAFile.mkdirs()
            try {
                DownloadLogic.writeStream(
                    input = ByteArrayInputStream(ByteArray(10)),
                    file = notAFile,
                    startOffset = 0L,
                    totalBytes = 10L,
                    isInterrupted = { false }
                ) { }
                fail("expected StorageWriteException")
            } catch (e: DownloadLogic.StorageWriteException) {
                assertEquals(
                    DownloadLogic.FailureKind.STORAGE,
                    DownloadLogic.classifyFailure(e)
                )
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `writeStream keeps body read failure as network io`() {
        val dir = Files.createTempDirectory("dl110").toFile()
        try {
            val failing = object : InputStream() {
                override fun read(): Int =
                    throw IOException("connection reset")
                override fun read(b: ByteArray, off: Int, len: Int): Int =
                    throw IOException("connection reset")
            }
            try {
                DownloadLogic.writeStream(
                    input = failing,
                    file = File(dir, "a.part"),
                    startOffset = 0L,
                    totalBytes = -1L,
                    isInterrupted = { false }
                ) { }
                fail("expected IOException")
            } catch (e: DownloadLogic.StorageWriteException) {
                fail("body failure must not be storage: $e")
            } catch (e: IOException) {
                assertEquals(
                    DownloadLogic.FailureKind.NETWORK,
                    DownloadLogic.classifyFailure(e)
                )
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- DownloadStore corruption salvage ----

    private fun record(id: String) = DownloadRecord(
        id = id,
        title = "Title $id",
        url = "https://example.com/$id.mp4",
        fileName = "$id.mp4",
        mimeType = "video/mp4",
        status = DownloadStatus.PAUSED,
        downloadedBytes = 123L,
        totalBytes = 1000L,
        retryAttempts = 2,
        nextRetryAtMs = 456_000L
    )

    @Test
    fun `retry state survives the store round trip`() {
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(record("a")))
        ).single()
        assertEquals(2, restored.retryAttempts)
        assertEquals(456_000L, restored.nextRetryAtMs)
    }

    @Test
    fun `truncated store salvages complete records`() {
        val json = DownloadStore.serialize(
            listOf(record("a"), record("b"), record("c"))
        )
        // Cut mid-third-record, as a truncated write/restore does.
        val truncated = json.dropLast(40)
        val (records, corrupted) =
            DownloadStore.deserializeWithSalvage(truncated)
        assertTrue(corrupted)
        assertEquals(listOf("a", "b"), records.map { it.id })
    }

    @Test
    fun `dropped rows flag corruption for quarantine`() {
        val good = DownloadStore.serialize(listOf(record("a")))
        val mixed = good.replace(
            "\"items\":[",
            "\"items\":[{\"id\":\"\"},"
        )
        val (records, corrupted) =
            DownloadStore.deserializeWithSalvage(mixed)
        assertTrue(corrupted)
        assertEquals(listOf("a"), records.map { it.id })
    }

    @Test
    fun `healthy store is not flagged corrupt`() {
        val json = DownloadStore.serialize(
            listOf(record("a"), record("b"))
        )
        val (records, corrupted) =
            DownloadStore.deserializeWithSalvage(json)
        assertFalse(corrupted)
        assertEquals(2, records.size)
        // Legacy empty document stays a plain empty store.
        assertFalse(DownloadStore.deserializeWithSalvage("{}").second)
    }

    // ---- Manager race guards (source census) ----

    private fun managerSource(): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(
                dir,
                "app/src/main/java/com/namaplay/app/downloads/" +
                    "DownloadManager.kt"
            )
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        fail("DownloadManager.kt not found")
        error("unreachable")
    }

    @Test
    fun `publish commits atomically and aborts under control`() {
        val source = managerSource()
        // Completion commit checks the pending control under the
        // same lock pause/cancel/delete set it with.
        assertTrue(source.contains("val committed = synchronized(lock)"))
        assertTrue(source.contains("copyPartialInterruptibly"))
        // The finally block settles late controls instead of
        // blanket-clearing them and pumping.
        assertTrue(source.contains("settlePendingControl(id)"))
        assertFalse(
            source.contains(
                "if (control[id] != Control.DELETE) control.remove(id)"
            )
        )
        // Resume-after-pause-before-landing: latest tap wins.
        assertTrue(source.contains("Control.REQUEUE"))
        // Wi-Fi override only armed when actually gated.
        assertTrue(source.contains("wifiGateOverride = gatedOffWifi"))
        assertFalse(source.contains("wifiGateOverride = true"))
    }
}
