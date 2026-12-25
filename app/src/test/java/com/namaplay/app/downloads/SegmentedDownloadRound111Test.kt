package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round 111 (Worker B) — download speed / drops:
 *  - segmented Range downloading with a connections-per-download
 *    setting (Advanced → Downloads, persisted, in backup, in
 *    Settings search, fa/en),
 *  - single-stream fallback (small file, connections = 1, server
 *    ignoring Range) with the contiguous prefix kept,
 *  - per-segment in-place retry so one dropped connection does
 *    not stall or fail the whole download,
 *  - pause/resume/cancel over the whole segment call set.
 * The pure plan/decision logic is pinned directly; the Android
 * plumbing (workers, assembly, publish) is census-checked in the
 * manager source, like round 110.
 */
class SegmentedDownloadRound111Test {

    private val mb = 1024L * 1024

    // ---- When segmentation applies ----

    @Test
    fun `connections 1 never segments`() {
        assertNull(SegmentedDownload.planFor(0L, 700 * mb, 1))
        assertFalse(SegmentedDownload.shouldSegment(700 * mb, 1))
    }

    @Test
    fun `small or unknown files never segment`() {
        assertNull(SegmentedDownload.planFor(0L, 4 * mb, 4))
        assertNull(SegmentedDownload.planFor(0L, -1L, 4))
        assertNull(SegmentedDownload.planFor(0L, 0L, 4))
    }

    @Test
    fun `large file segments into more parts than connections`() {
        val plan = SegmentedDownload.planFor(0L, 700 * mb, 4)
        assertNotNull(plan)
        plan!!
        assertTrue(plan.segmentCount > 4)
        assertTrue(
            plan.segmentBytes in
                SegmentedDownload.MIN_SEGMENT_BYTES..
                SegmentedDownload.MAX_SEGMENT_BYTES
        )
        // Segments tile [0, total) exactly, no gaps or overlaps.
        var expected = 0L
        for (index in 0 until plan.segmentCount) {
            assertEquals(expected, plan.segmentStart(index))
            expected = plan.segmentEnd(index)
        }
        assertEquals(700 * mb, expected)
    }

    @Test
    fun `resume prefix becomes the plan base`() {
        val plan = SegmentedDownload.planFor(100 * mb, 700 * mb, 4)
        assertNotNull(plan)
        plan!!
        assertEquals(100 * mb, plan.baseOffset)
        assertEquals(100 * mb, plan.segmentStart(0))
        assertEquals(700 * mb, plan.segmentEnd(plan.segmentCount - 1))
    }

    @Test
    fun `almost-finished download does not segment the tail`() {
        // Only 4MB left of a large file: single-stream finishes it.
        assertNull(
            SegmentedDownload.planFor(696 * mb, 700 * mb, 4)
        )
    }

    @Test
    fun `probe fits inside segment zero`() {
        assertTrue(
            SegmentedDownload.PROBE_BYTES <
                SegmentedDownload.MIN_SEGMENT_BYTES
        )
        val plan = SegmentedDownload.planFor(0L, 16 * mb, 8)!!
        assertTrue(
            SegmentedDownload.PROBE_BYTES <= plan.segmentLength(0)
        )
    }

    // ---- Plan persistence ----

    @Test
    fun `plan encode decode round trips`() {
        val plan = SegmentedDownload.SegmentPlan(
            baseOffset = 100 * mb, totalBytes = 700 * mb,
            segmentBytes = 16 * mb
        )
        assertEquals(
            plan,
            SegmentedDownload.SegmentPlan.decode(plan.encode())
        )
    }

    @Test
    fun `corrupt plan decodes to null, never a bogus plan`() {
        for (bad in listOf(
            null, "", "garbage", "v2 0 100 10", "v1 0 100",
            "v1 -1 100 10", "v1 100 100 10", "v1 0 100 0",
            "v1 0 999999999999 1"
        )) {
            assertNull("decode($bad)", SegmentedDownload
                .SegmentPlan.decode(bad))
        }
    }

    // ---- Progress / prefix math ----

    private fun plan() = SegmentedDownload.SegmentPlan(
        baseOffset = 10 * mb, totalBytes = 50 * mb,
        segmentBytes = 10 * mb
    ) // 4 segments of 10MB over [10MB, 50MB)

    @Test
    fun `downloaded bytes sum base and clamped parts`() {
        val lengths = listOf(10 * mb, 5 * mb, 99 * mb, 0L)
        assertEquals(
            10 * mb + 10 * mb + 5 * mb + 10 * mb,
            SegmentedDownload.downloadedBytes(plan(), lengths)
        )
        assertFalse(SegmentedDownload.isComplete(plan(), lengths))
        assertTrue(
            SegmentedDownload.isComplete(
                plan(), listOf(10 * mb, 10 * mb, 10 * mb, 10 * mb)
            )
        )
    }

    @Test
    fun `contiguous prefix stops at first incomplete segment`() {
        // Segment 2 is full but segment 1 is half: single-stream
        // resume can only keep base + seg0 + half of seg1.
        val lengths = listOf(10 * mb, 5 * mb, 10 * mb, 10 * mb)
        assertEquals(
            25 * mb,
            SegmentedDownload.contiguousPrefixBytes(plan(), lengths)
        )
        assertEquals(
            10 * mb,
            SegmentedDownload.contiguousPrefixBytes(
                plan(), listOf(0L, 10 * mb, 10 * mb, 10 * mb)
            )
        )
        assertEquals(
            50 * mb,
            SegmentedDownload.contiguousPrefixBytes(
                plan(),
                listOf(10 * mb, 10 * mb, 10 * mb, 10 * mb)
            )
        )
    }

    // ---- Segment response validation ----

    private fun decide(
        code: Int,
        start: Long = 20 * mb,
        header: String? = "bytes ${20 * mb}-${30 * mb - 1}/${50 * mb}",
        length: Long = 10 * mb
    ) = SegmentedDownload.decideSegmentResponse(
        httpCode = code,
        requestedStart = start,
        segmentEndExclusive = 30 * mb,
        contentRangeHeader = header,
        contentLength = length,
        planTotalBytes = 50 * mb
    )

    @Test
    fun `exact 206 is accepted, shorter 206 too`() {
        assertEquals(
            SegmentedDownload.SegmentDecision.ACCEPT, decide(206)
        )
        // Server may answer with less than asked; the segment
        // simply continues from its new length.
        assertEquals(
            SegmentedDownload.SegmentDecision.ACCEPT,
            decide(
                206,
                header = "bytes ${20 * mb}-${24 * mb - 1}/${50 * mb}",
                length = 4 * mb
            )
        )
    }

    @Test
    fun `200 falls back to single stream`() {
        assertEquals(
            SegmentedDownload.SegmentDecision.FALLBACK_SINGLE,
            decide(200, header = null, length = 50 * mb)
        )
    }

    @Test
    fun `wrong offset or overrun fails, writes nothing`() {
        assertEquals(
            SegmentedDownload.SegmentDecision.FAIL,
            decide(
                206,
                header = "bytes ${21 * mb}-${30 * mb - 1}/${50 * mb}",
                length = 9 * mb
            )
        )
        assertEquals(
            SegmentedDownload.SegmentDecision.FAIL,
            decide(
                206,
                header = "bytes ${20 * mb}-${31 * mb - 1}/${50 * mb}",
                length = 11 * mb
            )
        )
        assertEquals(
            SegmentedDownload.SegmentDecision.FAIL,
            decide(206, header = null)
        )
        assertEquals(
            SegmentedDownload.SegmentDecision.FAIL,
            decide(206, length = 3 * mb)
        )
    }

    @Test
    fun `changed total or 416 restarts clean`() {
        assertEquals(
            SegmentedDownload.SegmentDecision.RESTART_CLEAN,
            decide(
                206,
                header = "bytes ${20 * mb}-${30 * mb - 1}/${60 * mb}"
            )
        )
        assertEquals(
            SegmentedDownload.SegmentDecision.RESTART_CLEAN,
            decide(416, header = null, length = -1L)
        )
    }

    @Test
    fun `429 and 5xx retry, other 4xx fail`() {
        for (code in listOf(429, 500, 502, 503)) {
            assertEquals(
                "HTTP $code",
                SegmentedDownload.SegmentDecision.RETRY,
                decide(code, header = null, length = -1L)
            )
        }
        for (code in listOf(400, 403, 404, 410)) {
            assertEquals(
                "HTTP $code",
                SegmentedDownload.SegmentDecision.FAIL,
                decide(code, header = null, length = -1L)
            )
        }
    }

    @Test
    fun `segment retry backoff is short and bounded`() {
        assertEquals(1_000L, SegmentedDownload.segmentRetryDelayMs(1))
        assertEquals(2_000L, SegmentedDownload.segmentRetryDelayMs(2))
        assertEquals(4_000L, SegmentedDownload.segmentRetryDelayMs(3))
        assertEquals(4_000L, SegmentedDownload.segmentRetryDelayMs(9))
        assertTrue(SegmentedDownload.MAX_SEGMENT_ATTEMPTS in 2..6)
    }

    // ---- On-disk layout ----

    @Test
    fun `plan and parts live beside the partial and clean up`() {
        val dir = Files.createTempDirectory("seg111").toFile()
        try {
            val partial = File(dir, "abc-123.part")
            partial.writeBytes(ByteArray(10))
            val plan = plan()
            SegmentedDownload.writePlan(partial, plan)
            assertEquals(plan, SegmentedDownload.readPlan(partial))
            SegmentedDownload.partFile(partial, 0)
                .writeBytes(ByteArray(5))
            SegmentedDownload.partFile(partial, 7)
                .writeBytes(ByteArray(5)) // stale, larger old plan
            assertEquals(
                listOf(5L, 0L, 0L, 0L),
                SegmentedDownload.partLengths(partial, plan)
            )
            SegmentedDownload.deleteSegmentFiles(partial)
            assertNull(SegmentedDownload.readPlan(partial))
            assertFalse(
                SegmentedDownload.partFile(partial, 0).exists()
            )
            assertFalse(
                SegmentedDownload.partFile(partial, 7).exists()
            )
            assertTrue(partial.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `416 stating the held total means already complete`() {
        val plan = DownloadLogic.decideRange(
            httpCode = 416, requestedOffset = 1024L,
            contentRangeHeader = "bytes */1024",
            contentLength = -1L, knownTotal = -1L
        )
        assertEquals(
            DownloadLogic.RangeDecision.ALREADY_COMPLETE,
            plan.decision
        )
        assertEquals(1024L, plan.totalBytes)
        // A different stated total still restarts, never publishes
        // a partial as complete.
        assertEquals(
            DownloadLogic.RangeDecision.RESTART_REQUEST,
            DownloadLogic.decideRange(
                416, 1024L, "bytes */2048", -1L, -1L
            ).decision
        )
    }

    // ---- Settings ----

    @Test
    fun `connections clamp and choices are sane`() {
        assertEquals(1, DownloadSettings.clampConnections(0))
        assertEquals(1, DownloadSettings.clampConnections(-5))
        assertEquals(8, DownloadSettings.clampConnections(99))
        assertEquals(4, DownloadSettings.clampConnections(4))
        assertEquals(
            listOf(1, 2, 4, 6, 8),
            DownloadSettings.CONNECTION_CHOICES
        )
        assertTrue(
            DownloadSettings.DEFAULT_CONNECTIONS in
                DownloadSettings.CONNECTION_CHOICES
        )
    }

    // ---- Source census: plumbing the pure logic cannot reach ----

    private fun source(path: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, path)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("source not found: $path")
    }

    private fun manager() = source(
        "app/src/main/java/com/namaplay/app/downloads/" +
            "DownloadManager.kt"
    )

    @Test
    fun `manager runs segmented workers with fallback and assembly`() {
        val s = manager()
        for (needle in listOf(
            "runSegmented", "downloadSegment",
            "consolidateSegmentedPrefix",
            "SegmentedOutcome.FALLBACK_SINGLE",
            "SegmentedOutcome.RESTART_CLEAN",
            "hasAssemblySpace",
            // Real separate connections, not h2 multiplexing.
            "Protocol.HTTP_1_1",
            // Pause/cancel/delete/yield cancel every segment call.
            "cancelCalls(id)", "cancelCalls(record.id)",
            // Cancel/delete discard the parts.
            "deleteSegmentFiles"
        )) {
            assertTrue("manager missing: $needle", needle in s)
        }
        // No stale single-call assumption remains.
        assertFalse("calls[id]?.cancel()" in s)
        assertFalse("calls[id] = call" in s)
    }

    @Test
    fun `settings backup search and strings carry connections`() {
        val settings = source(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadSettings.kt"
        )
        assertTrue("connectionsPerDownload" in settings)
        assertTrue("connections_per_download" in settings)
        assertTrue("importedConnections" in settings)

        val backup = source(
            "app/src/main/java/com/namaplay/app/utils/BackupUtils.kt"
        )
        assertTrue(
            backup.split("downloadsConnections").size - 1 >= 3
        )

        val search = source(
            "app/src/main/java/com/namaplay/app/utils/" +
                "SettingsSearchIndex.kt"
        )
        assertTrue("downloads-connections" in search)

        val ui = source(
            "app/src/main/java/com/namaplay/app/screens/" +
                "SettingsScreen.kt"
        )
        assertTrue("settings_downloads_connections_title" in ui)
        assertTrue("updateConnectionsPerDownload" in ui)
        assertTrue("CONNECTION_CHOICES" in ui)

        val en = source("app/src/main/res/values/strings.xml")
        val fa = source("app/src/main/res/values-fa/strings.xml")
        for (key in listOf(
            "settings_downloads_connections_title",
            "settings_downloads_connections_hint"
        )) {
            assertTrue("en missing $key", key in en)
            assertTrue("fa missing $key", key in fa)
        }
    }
}
