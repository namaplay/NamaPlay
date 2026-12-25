package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * Round 100 — download engine pure-logic contract: strict Range
 * validation (never append at a wrong offset), safe/deduped file
 * names, state transitions, speed/ETA, partial-file writing and
 * the persisted-record JSON round-trip.
 */
class DownloadLogicTest {

    // ---- Range decisions ----

    @Test
    fun `fresh 200 writes from start with its total`() {
        val plan = DownloadLogic.decideRange(200, 0, null, 1000, -1)
        assertEquals(
            DownloadLogic.RangeDecision.WRITE_BODY_FROM_START, plan.decision
        )
        assertEquals(1000L, plan.totalBytes)
    }

    @Test
    fun `200 to a range request restarts instead of appending`() {
        val plan = DownloadLogic.decideRange(200, 400, null, 1000, 1000)
        assertEquals(
            DownloadLogic.RangeDecision.WRITE_BODY_FROM_START, plan.decision
        )
        assertEquals(1000L, plan.totalBytes)
    }

    @Test
    fun `206 at the exact offset appends`() {
        val plan = DownloadLogic.decideRange(
            206, 400, "bytes 400-999/1000", 600, 1000
        )
        assertEquals(DownloadLogic.RangeDecision.APPEND_BODY, plan.decision)
        assertEquals(1000L, plan.totalBytes)
    }

    @Test
    fun `206 at a wrong offset fails and writes nothing`() {
        val plan = DownloadLogic.decideRange(
            206, 400, "bytes 0-999/1000", 1000, 1000
        )
        assertEquals(DownloadLogic.RangeDecision.FAIL, plan.decision)
    }

    @Test
    fun `206 without a valid content-range fails`() {
        assertEquals(
            DownloadLogic.RangeDecision.FAIL,
            DownloadLogic.decideRange(206, 400, null, 600, 1000).decision
        )
        assertEquals(
            DownloadLogic.RangeDecision.FAIL,
            DownloadLogic.decideRange(206, 400, "bytes */1000", 600, 1000)
                .decision
        )
        assertEquals(
            DownloadLogic.RangeDecision.FAIL,
            DownloadLogic.decideRange(206, 400, "nonsense", 600, 1000)
                .decision
        )
    }

    @Test
    fun `206 with mismatched content-length fails`() {
        val plan = DownloadLogic.decideRange(
            206, 400, "bytes 400-999/1000", 500, 1000
        )
        assertEquals(DownloadLogic.RangeDecision.FAIL, plan.decision)
    }

    @Test
    fun `206 with unknown total derives it from the length`() {
        val plan = DownloadLogic.decideRange(
            206, 400, "bytes 400-999/*", 600, -1
        )
        assertEquals(DownloadLogic.RangeDecision.APPEND_BODY, plan.decision)
        assertEquals(1000L, plan.totalBytes)
    }

    @Test
    fun `416 at the known total means already complete`() {
        val plan = DownloadLogic.decideRange(416, 1000, null, -1, 1000)
        assertEquals(
            DownloadLogic.RangeDecision.ALREADY_COMPLETE, plan.decision
        )
    }

    @Test
    fun `416 with a stale offset restarts the request`() {
        assertEquals(
            DownloadLogic.RangeDecision.RESTART_REQUEST,
            DownloadLogic.decideRange(416, 1200, null, -1, 1000).decision
        )
        assertEquals(
            DownloadLogic.RangeDecision.RESTART_REQUEST,
            DownloadLogic.decideRange(416, 400, null, -1, -1).decision
        )
    }

    @Test
    fun `error codes fail with the code in the message`() {
        val plan = DownloadLogic.decideRange(404, 0, null, -1, -1)
        assertEquals(DownloadLogic.RangeDecision.FAIL, plan.decision)
        assertEquals("HTTP 404", plan.error)
    }

    @Test
    fun `content-range parsing rejects malformed ranges`() {
        assertEquals(
            DownloadLogic.ContentRange(0, 99, 100),
            DownloadLogic.parseContentRange("bytes 0-99/100")
        )
        assertEquals(
            DownloadLogic.ContentRange(50, 99, null),
            DownloadLogic.parseContentRange("bytes 50-99/*")
        )
        assertNull(DownloadLogic.parseContentRange("bytes 99-50/100"))
        assertNull(DownloadLogic.parseContentRange("bytes 0-100/100"))
        assertNull(DownloadLogic.parseContentRange("bytes -99/100"))
        assertNull(DownloadLogic.parseContentRange(null))
    }

    // ---- File names ----

    @Test
    fun `file name keeps persian title and url extension`() {
        assertEquals(
            "شکار 2012.mkv",
            DownloadLogic.fileNameFor(
                "شکار 2012", "https://dl.example.com/files/movie.mkv?token=x"
            )
        )
    }

    @Test
    fun `file name strips traversal and unsafe characters`() {
        val name = DownloadLogic.fileNameFor(
            "../../etc/passwd: *?\"<>|", "https://x.example.com/a.mp4"
        )
        assertFalse(name.contains('/'))
        assertFalse(name.contains('\\'))
        assertFalse(name.startsWith("."))
        assertTrue(name.endsWith(".mp4"))
    }

    @Test
    fun `extensionless and unknown links default to mp4`() {
        assertEquals(
            "Film.mp4",
            DownloadLogic.fileNameFor("Film", "https://x.example.com/watch/123")
        )
        assertEquals(
            "Film.mp4",
            DownloadLogic.fileNameFor("Film", "https://x.example.com/f.bin")
        )
    }

    @Test
    fun `title already carrying the extension is not doubled`() {
        assertEquals(
            "Film.mp4",
            DownloadLogic.fileNameFor("Film.mp4", "https://x.example.com/f.mp4")
        )
    }

    @Test
    fun `blank title still yields a usable name`() {
        assertEquals(
            "NamaPlay download.mp4",
            DownloadLogic.fileNameFor("  ///  ", "https://x.example.com/f.mp4")
        )
    }

    @Test
    fun `dedupe appends numbered suffixes case-insensitively`() {
        assertEquals(
            "Film.mp4",
            DownloadLogic.dedupeFileName("Film.mp4", listOf("Other.mp4"))
        )
        assertEquals(
            "Film (1).mp4",
            DownloadLogic.dedupeFileName("Film.mp4", listOf("film.MP4"))
        )
        assertEquals(
            "Film (2).mp4",
            DownloadLogic.dedupeFileName(
                "Film.mp4", listOf("Film.mp4", "Film (1).mp4")
            )
        )
    }

    @Test
    fun `url extension ignores query and decodes escapes`() {
        assertEquals(
            "mkv",
            DownloadLogic.extensionFromUrl("https://x.com/a%20b.MKV?dl=1#t=3")
        )
        assertNull(DownloadLogic.extensionFromUrl("https://x.com/watch"))
    }

    @Test
    fun `only http file urls are downloadable`() {
        assertTrue(DownloadLogic.isDownloadableUrl("https://x.com/f.mp4"))
        assertTrue(DownloadLogic.isDownloadableUrl("http://x.com/f"))
        assertFalse(DownloadLogic.isDownloadableUrl("file:///sdcard/f.mp4"))
        assertFalse(DownloadLogic.isDownloadableUrl("magnet:?xt=urn:btih:x"))
        assertFalse(DownloadLogic.isDownloadableUrl("https://x.com/live.m3u8"))
        assertFalse(DownloadLogic.isDownloadableUrl("https://x.com/live.mpd"))
        assertFalse(DownloadLogic.isDownloadableUrl(""))
    }

    @Test
    fun `mime types follow the extension`() {
        assertEquals("video/mp4", DownloadLogic.mimeTypeFor("a.mp4"))
        assertEquals("video/x-matroska", DownloadLogic.mimeTypeFor("a.MKV"))
        assertEquals(
            "application/octet-stream", DownloadLogic.mimeTypeFor("a.xyz")
        )
    }

    // ---- State transitions ----

    @Test
    fun `transitions follow the lifecycle`() {
        assertTrue(DownloadLogic.canPause(DownloadStatus.DOWNLOADING))
        assertTrue(DownloadLogic.canPause(DownloadStatus.QUEUED))
        assertFalse(DownloadLogic.canPause(DownloadStatus.PAUSED))
        assertFalse(DownloadLogic.canPause(DownloadStatus.COMPLETED))

        assertTrue(DownloadLogic.canResume(DownloadStatus.PAUSED))
        assertTrue(DownloadLogic.canResume(DownloadStatus.FAILED))
        assertFalse(DownloadLogic.canResume(DownloadStatus.DOWNLOADING))

        assertTrue(DownloadLogic.canCancel(DownloadStatus.PAUSED))
        assertFalse(DownloadLogic.canCancel(DownloadStatus.COMPLETED))
        assertFalse(DownloadLogic.canCancel(DownloadStatus.CANCELLED))

        assertTrue(DownloadLogic.canRetry(DownloadStatus.FAILED))
        assertTrue(DownloadLogic.canRetry(DownloadStatus.CANCELLED))
        assertFalse(DownloadLogic.canRetry(DownloadStatus.COMPLETED))
    }

    @Test
    fun `reconcile requeues interrupted downloads only`() {
        val base = DownloadRecord(
            id = "1", title = "T", url = "https://x.com/f.mp4",
            fileName = "T.mp4", mimeType = "video/mp4"
        )
        val items = listOf(
            base.copy(
                id = "a", status = DownloadStatus.DOWNLOADING,
                speedBytesPerSec = 500, etaSeconds = 9
            ),
            base.copy(id = "b", status = DownloadStatus.COMPLETED),
            base.copy(id = "c", status = DownloadStatus.PAUSED)
        )
        val reconciled = DownloadLogic.reconcileOnLoad(items)
        assertEquals(DownloadStatus.QUEUED, reconciled[0].status)
        assertEquals(0L, reconciled[0].speedBytesPerSec)
        assertEquals(-1L, reconciled[0].etaSeconds)
        assertEquals(DownloadStatus.COMPLETED, reconciled[1].status)
        assertEquals(DownloadStatus.PAUSED, reconciled[2].status)
    }

    // ---- Speed / ETA ----

    @Test
    fun `speed is smoothed and eta is honest`() {
        assertEquals(1000L, DownloadLogic.smoothedSpeed(0, 1000, 1000))
        assertEquals(1000L, DownloadLogic.smoothedSpeed(1000, 1000, 1000))
        assertEquals(700L, DownloadLogic.smoothedSpeed(1000, 0, 1000))

        assertEquals(5L, DownloadLogic.etaSeconds(1000, 500, 100))
        assertEquals(0L, DownloadLogic.etaSeconds(1000, 1000, 100))
        assertEquals(-1L, DownloadLogic.etaSeconds(-1, 500, 100))
        assertEquals(-1L, DownloadLogic.etaSeconds(1000, 500, 0))
    }

    // ---- Partial-file writing ----

    @Test
    fun `writeStream appends at the offset and truncates at zero`() {
        val dir = Files.createTempDirectory("dl-test").toFile()
        try {
            val file = File(dir, "x.part")
            val first = DownloadLogic.writeStream(
                ByteArrayInputStream("hello".toByteArray()),
                file, 0, 11, { false }
            ) {}
            assertEquals(5L, first)
            val second = DownloadLogic.writeStream(
                ByteArrayInputStream(" world".toByteArray()),
                file, 5, 11, { false }
            ) {}
            assertEquals(11L, second)
            assertEquals("hello world", file.readText())

            // A 200-restart truncates instead of appending.
            DownloadLogic.writeStream(
                ByteArrayInputStream("new".toByteArray()),
                file, 0, 3, { false }
            ) {}
            assertEquals("new", file.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `writeStream interruption keeps written bytes resumable`() {
        val dir = Files.createTempDirectory("dl-test").toFile()
        try {
            val file = File(dir, "x.part")
            var checks = 0
            try {
                // Round 111: write chunks are 256KB (was
                // 64KB), so the payload must span more than
                // two chunks for the third interruption check
                // to land mid-stream.
                DownloadLogic.writeStream(
                    ByteArrayInputStream(ByteArray(1_000_000) { 1 }),
                    file, 0, 1_000_000, { ++checks > 2 }
                ) {}
                fail("expected DownloadInterrupted")
            } catch (expected: DownloadLogic.DownloadInterrupted) {
                // Bytes written before the pause stay valid.
            }
            assertTrue(file.length() in 1 until 1_000_000)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `writeStream rejects more bytes than announced`() {
        val dir = Files.createTempDirectory("dl-test").toFile()
        try {
            val file = File(dir, "x.part")
            try {
                DownloadLogic.writeStream(
                    ByteArrayInputStream(ByteArray(100)),
                    file, 0, 50, { false }
                ) {}
                fail("expected SizeMismatch")
            } catch (expected: DownloadLogic.SizeMismatch) {
                // Expected.
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- Persistence round-trip ----

    @Test
    fun `records survive the json round-trip`() {
        val record = DownloadRecord(
            id = "abc", title = "شکار", url = "https://x.com/f.mkv",
            posterUrl = "https://x.com/p.jpg", quality = "1080",
            sourceType = "movie", fileName = "شکار 1080.mkv",
            mimeType = "video/x-matroska",
            status = DownloadStatus.PAUSED,
            downloadedBytes = 400, totalBytes = 1000,
            createdAt = 1, updatedAt = 2, etag = "\"v1\""
        )
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(record))
        )
        assertEquals(1, restored.size)
        assertEquals(record, restored[0])
    }

    @Test
    fun `corrupt json and broken rows degrade gracefully`() {
        assertTrue(DownloadStore.deserialize("not json").isEmpty())
        assertTrue(DownloadStore.deserialize("{}").isEmpty())
        val mixed = """{"version":1,"items":[
            {"id":"","url":"https://x.com/f.mp4","fileName":"f.mp4"},
            {"id":"ok","title":"T","url":"https://x.com/f.mp4",
             "fileName":"T.mp4","status":"BOGUS","posterUrl":null}
        ]}"""
        val restored = DownloadStore.deserialize(mixed)
        assertEquals(1, restored.size)
        assertEquals("ok", restored[0].id)
        // Unknown status parks as PAUSED; JSON null stays null,
        // never the literal string "null".
        assertEquals(DownloadStatus.PAUSED, restored[0].status)
        assertNull(restored[0].posterUrl)
    }
}
