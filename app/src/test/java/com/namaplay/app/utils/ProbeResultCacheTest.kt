package com.namaplay.app.utils

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Exact size/duration successes survive a process restart
 * (ProbeResultCache), keyed by the full normalised URL so a
 * changed link never inherits a stale verdict; failures are
 * not persisted, corrupt lines are skipped, and the store
 * is bounded LRU.
 */
class ProbeResultCacheTest {

    private lateinit var file: File

    @Before fun setUp() {
        SourceSizeProbe.clearCacheForTest()
        EpisodeDurationProbe.clearCacheForTest()
        file = File.createTempFile("probe-results", ".tsv")
        file.delete()
    }

    @After fun tearDown() {
        SourceSizeProbe.clearCacheForTest()
        EpisodeDurationProbe.clearCacheForTest()
        file.delete()
    }

    private fun restart() {
        // Process death, then Application init over the
        // same file.
        SourceSizeProbe.clearCacheForTest()
        EpisodeDurationProbe.clearCacheForTest()
        ProbeResultCache.initWithFile(file)
        runBlocking { ProbeResultCache.awaitLoaded() }
    }

    @Test fun successesSurviveRestartChangedLinkMisses() {
        ProbeResultCache.initWithFile(file)
        runBlocking { ProbeResultCache.awaitLoaded() }
        val url = "https://cdn.example.com/series/ep1.mkv?token=abc"
        SourceSizeProbe.noteExactSize(url, 123_456_789L)
        ProbeResultCache.recordDuration(
            normalizeProbeUrl(url), 2_700_000L
        )
        ProbeResultCache.flushForTest()

        restart()

        assertEquals(123_456_789L, SourceSizeProbe.peek(url))
        assertEquals(2_700_000L, EpisodeDurationProbe.peek(url))
        // Scheme/host case is the same file; path/query are not.
        assertEquals(
            123_456_789L,
            SourceSizeProbe.peek(
                "HTTPS://CDN.Example.COM/series/ep1.mkv?token=abc"
            )
        )
        assertNull(
            SourceSizeProbe.peek(
                "https://cdn.example.com/series/ep1.mkv?token=xyz"
            )
        )
        assertNull(
            SourceSizeProbe.peek(
                "https://cdn.example.com/series/ep2.mkv?token=abc"
            )
        )
        assertNull(
            EpisodeDurationProbe.peek(
                "https://cdn.example.com/series/ep1.mkv?token=xyz"
            )
        )
    }

    @Test fun userAgentSizeVerdictStaysSeparate() {
        ProbeResultCache.initWithFile(file)
        runBlocking { ProbeResultCache.awaitLoaded() }
        val url = "https://images.example.com/photo.jpg"
        // The size cache key a non-default-UA probe uses.
        ProbeResultCache.recordSize(
            "${normalizeProbeUrl(url)}\nNamaPlay (Android)", 45_000L
        )
        ProbeResultCache.flushForTest()

        restart()

        assertNull(SourceSizeProbe.peek(url))
        assertEquals(
            45_000L,
            ProbeResultCache.sizeFor(
                "${normalizeProbeUrl(url)}\nNamaPlay (Android)"
            )
        )
    }

    @Test fun failuresAreNotPersisted() = runBlocking {
        ProbeResultCache.initWithFile(file)
        ProbeResultCache.awaitLoaded()
        // A malformed catalogue URL is a definitive failure.
        assertNull(
            SourceSizeProbe.exactSize("https://exa mple.com/ep.mkv")
        )
        ProbeResultCache.flushForTest()
        assertFalse(
            file.isFile && file.readText().contains("exa")
        )

        restart()

        assertNull(SourceSizeProbe.peek("https://exa mple.com/ep.mkv"))
    }

    @Test fun corruptAndExpiredLinesAreSkippedNeighboursSurvive() {
        val now = System.currentTimeMillis()
        val expired = now - ProbeResultCache.SUCCESS_TTL_MS - 1
        file.writeText(
            "# namaplay probe results v1\n" +
                "S\thttps://a.example.com/ok.mkv\t111\t$now\n" +
                "garbage line\n" +
                "S\thttps://a.example.com/bad.mkv\tnotanumber\t$now\n" +
                "X\thttps://a.example.com/kind.mkv\t222\t$now\n" +
                "S\thttps://a.example.com/zero.mkv\t0\t$now\n" +
                "S\thttps://a.example.com/old.mkv\t333\t$expired\n" +
                "D\thttps://a.example.com/ok.mkv\t2700000\t$now\n" +
                "S\tbroken\\qescape\t444\t$now\n"
        )

        restart()

        assertEquals(
            111L, SourceSizeProbe.peek("https://a.example.com/ok.mkv")
        )
        assertEquals(
            2_700_000L,
            EpisodeDurationProbe.peek("https://a.example.com/ok.mkv")
        )
        assertNull(SourceSizeProbe.peek("https://a.example.com/bad.mkv"))
        assertNull(SourceSizeProbe.peek("https://a.example.com/kind.mkv"))
        assertNull(SourceSizeProbe.peek("https://a.example.com/zero.mkv"))
        assertNull(SourceSizeProbe.peek("https://a.example.com/old.mkv"))
    }

    @Test fun boundedLruEviction() {
        ProbeResultCache.initWithFile(file, maxEntriesPerKind = 3)
        runBlocking { ProbeResultCache.awaitLoaded() }
        ProbeResultCache.recordSize("https://a.example.com/1.mkv", 1L)
        ProbeResultCache.recordSize("https://a.example.com/2.mkv", 2L)
        ProbeResultCache.recordSize("https://a.example.com/3.mkv", 3L)
        // Touching 1 makes 2 the least recently used.
        assertEquals(
            1L, ProbeResultCache.sizeFor("https://a.example.com/1.mkv")
        )
        ProbeResultCache.recordSize("https://a.example.com/4.mkv", 4L)
        assertNull(ProbeResultCache.sizeFor("https://a.example.com/2.mkv"))
        assertEquals(
            1L, ProbeResultCache.sizeFor("https://a.example.com/1.mkv")
        )
        assertEquals(
            4L, ProbeResultCache.sizeFor("https://a.example.com/4.mkv")
        )
        // Durations are bounded separately from sizes.
        ProbeResultCache.recordDuration("https://a.example.com/1.mkv", 10L)
        assertEquals(
            10L,
            ProbeResultCache.durationFor("https://a.example.com/1.mkv")
        )
        ProbeResultCache.flushForTest()
        assertTrue(file.isFile)
    }

    @Test fun normalizeKeepsPathAndQueryByteForByte() {
        assertEquals(
            "https://User@cdn.example.com:8443/Path/Ep.MKV?Token=AbC#x",
            normalizeProbeUrl(
                "  HTTPS://User@CDN.Example.COM:8443/Path/Ep.MKV?Token=AbC#x "
            )
        )
        assertEquals(
            "not a url",
            normalizeProbeUrl("  not a url ")
        )
    }
}
