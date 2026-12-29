package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Movie duration when the catalogue carries none: the
 * catalogue/description runtime wins, then playback
 * history's measured duration, then the bounded container
 * probe of a representative non-teaser link. A teaser is
 * never the film's duration, and nothing is invented when
 * no source knows.
 */
class MovieDurationProbeTest {

    private lateinit var server: MockWebServer

    @Before fun setUp() {
        EpisodeDurationProbe.clearCacheForTest()
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
        EpisodeDurationProbe.clearCacheForTest()
    }

    private fun source(
        path: String,
        quality: String = "720",
        size: Long? = null
    ) = Source(
        id = 1, quality = quality, type = "Unknown",
        url = server.url(path).toString(), size = size
    )

    private fun u32be(value: Long): ByteArray = byteArrayOf(
        (value shr 24).toByte(), (value shr 16).toByte(),
        (value shr 8).toByte(), value.toByte()
    )

    /** ftyp + moov/mvhd (version 0), [seconds] long. */
    private fun mp4Bytes(seconds: Long): ByteArray {
        val mvhdContent = ByteArray(100)
        u32be(1000).copyInto(mvhdContent, 12)
        u32be(seconds * 1000).copyInto(mvhdContent, 16)
        val mvhd = u32be((8 + mvhdContent.size).toLong()) +
            "mvhd".toByteArray(Charsets.US_ASCII) + mvhdContent
        val moov = u32be((8 + mvhd.size).toLong()) +
            "moov".toByteArray(Charsets.US_ASCII) + mvhd
        val ftyp = u32be(16) + "ftyp".toByteArray(Charsets.US_ASCII) +
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512)
        return ftyp + moov
    }

    private fun partialMp4(seconds: Long): MockResponse {
        val body = mp4Bytes(seconds)
        return MockResponse()
            .setResponseCode(206)
            .setHeader(
                "Content-Range",
                "bytes 0-${body.size - 1}/400000000"
            )
            .setBody(Buffer().write(body))
    }

    // ---- representative candidate choice ----

    @Test
    fun teaserIsNeverACandidateAndOgvIs() {
        val candidates = movieDurationProbeCandidates(
            listOf(
                source("/teaser.mp4", quality = "تیزر 720", size = 10),
                source("/film.ogv", quality = "480", size = 20),
                source("/film.mkv", quality = "720", size = 30)
            )
        )
        // The teaser is excluded; OGV is a candidate now
        // (granule duration), after the header container.
        assertEquals(
            listOf(
                server.url("/film.mkv").toString(),
                server.url("/film.ogv").toString()
            ),
            candidates.map { it.url }
        )
    }

    @Test
    fun smallestKnownFileProbesFirstAndPlaylistBeatsUnknown() {
        val candidates = movieDurationProbeCandidates(
            listOf(
                source("/film-1080.mkv", quality = "1080", size = 2_000),
                source("/film.m3u8", quality = "720", size = 100),
                source("/film-480.mkv", quality = "480", size = 500),
                source("/film-unknown.mkv", quality = "360")
            )
        )
        // substringAfterLast('/') drops the slash: bare file names.
        // Known-size header containers first (smallest
        // first), then the playlist, then the header
        // container whose size the catalogue does not state.
        assertEquals(
            listOf(
                "film-480.mkv", "film-1080.mkv",
                "film.m3u8", "film-unknown.mkv"
            ),
            candidates.map { it.url.substringAfterLast('/') }
        )
    }

    @Test
    fun lowestQualityFirstWhenNoSizesKnownAndUrlsDedupe() {
        val candidates = movieDurationProbeCandidates(
            listOf(
                source("/film-1080.mkv", quality = "1080 زیرنویس"),
                source("/film-480.mkv", quality = "480 دوبله"),
                source("/film-480.mkv", quality = "480 زیرنویس"),
                source("/film-720.mkv", quality = "720"),
                source("/film-360.mkv", quality = "360")
            )
        )
        // Capped, deduped by URL, lowest quality first.
        // substringAfterLast('/') drops the slash: bare file names.
        assertEquals(
            listOf(
                "film-360.mkv", "film-480.mkv", "film-720.mkv",
                "film-1080.mkv"
            ),
            candidates.map { it.url.substringAfterLast('/') }
        )
    }

    // ---- display priority ----

    @Test
    fun catalogueRuntimeWinsOverHistoryAndProbe() {
        assertEquals(
            "1h 27m",
            resolveDurationText(
                "87 min", 90L * 60_000L, 95L * 60_000L
            )
        )
        assertEquals(
            "1h 48m",
            resolveDurationText("1 ساعت و 48 دقیقه", null, null)
        )
    }

    @Test
    fun historyMeasuredDurationWinsOverProbe() {
        assertEquals(
            "1h 30m",
            resolveDurationText(null, 90L * 60_000L, 95L * 60_000L)
        )
    }

    @Test
    fun probeIsTheFallbackAndAbsenceShowsNothing() {
        assertEquals(
            "1h 35m",
            resolveDurationText("N/A", 0L, 95L * 60_000L)
        )
        // A passthrough fragment is not a runtime.
        assertEquals(
            "1h 35m",
            resolveDurationText("نامشخص", null, 95L * 60_000L)
        )
        assertNull(resolveDurationText(null, null, null))
        assertNull(resolveDurationText("", 0L, 0L))
        // Placeholders are not runtimes and must not
        // disable the probe: zero in its spellings and the
        // provider's bare "100" unknown-placeholder.
        assertEquals(
            "1h 35m",
            resolveDurationText("0", null, 95L * 60_000L)
        )
        assertEquals(
            "1h 35m",
            resolveDurationText("0 min", null, 95L * 60_000L)
        )
        assertEquals(
            "1h 35m",
            resolveDurationText("100", null, 95L * 60_000L)
        )
        // "100 min" is the real format and stays.
        assertEquals(
            "1h 40m",
            resolveDurationText("100 min", null, 95L * 60_000L)
        )
    }

    // ---- bounded movie probe with fallback + title cache ----

    @Test
    fun deadFirstCandidateFallsBackToTheNextLink() = runBlocking {
        // The smallest link is gone (404); the next answers.
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(partialMp4(seconds = 115 * 60))
        val duration = EpisodeDurationProbe.movieDurationMs(
            "movie:7",
            listOf(
                source("/dead.mp4", quality = "480", size = 100),
                source("/film.mp4", quality = "720", size = 200)
            )
        )
        assertEquals(115L * 60_000L, duration)
        assertEquals(2, server.requestCount)
        // Title-cached: another surface asking for the same
        // movie probes nothing, whatever links it passes.
        assertEquals(
            115L * 60_000L,
            EpisodeDurationProbe.movieDurationMs(
                "movie:7",
                listOf(source("/other.mp4", quality = "1080"))
            )
        )
        assertEquals(2, server.requestCount)
        assertEquals(
            115L * 60_000L,
            EpisodeDurationProbe.peekMovie("movie:7")
        )
    }

    @Test
    fun malformedCandidateFallsBackToTheNextLink() = runBlocking {
        // A malformed catalogue URL as the first (smallest)
        // candidate must not crash the list row that asked,
        // nor hide the duration the next link carries.
        server.enqueue(partialMp4(seconds = 115 * 60))
        val duration = EpisodeDurationProbe.movieDurationMs(
            "movie:10",
            listOf(
                Source(
                    id = 1, quality = "480", type = "mkv",
                    url = "https://exa mple.com/film.mkv",
                    size = 100
                ),
                source("/film.mp4", quality = "720", size = 200)
            )
        )
        assertEquals(115L * 60_000L, duration)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun allMalformedCandidatesShowNoDuration() = runBlocking {
        assertNull(
            EpisodeDurationProbe.movieDurationMs(
                "movie:11",
                listOf(
                    Source(
                        id = 1, quality = "720", type = "mkv",
                        url = "https://example.com:99999/film.mkv"
                    )
                )
            )
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun teaserOnlyMovieProbesNothing() = runBlocking {
        assertNull(
            EpisodeDurationProbe.movieDurationMs(
                "movie:8",
                listOf(source("/teaser.mp4", quality = "تیزر"))
            )
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun failedMovieProbeIsNotRepeatedWithinTheTtl() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        val sources = listOf(source("/gone.mp4"))
        assertNull(
            EpisodeDurationProbe.movieDurationMs("movie:9", sources)
        )
        assertNull(
            EpisodeDurationProbe.movieDurationMs("movie:9", sources)
        )
        assertEquals(1, server.requestCount)
        assertTrue(EpisodeDurationProbe.peekMovie("movie:9") == null)
    }

    @Test
    fun extensionlessMovieLinkIsSniffedAsLastTier() = runBlocking {
        // No extension and an unknown API type: the head
        // window is sniffed, so a real MP4 behind a signed
        // extensionless link still yields its duration.
        server.enqueue(partialMp4(seconds = 95 * 60))
        val duration = EpisodeDurationProbe.movieDurationMs(
            "movie:11",
            listOf(source("/download?id=7", quality = "720"))
        )
        assertEquals(95L * 60_000L, duration)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun extensionlessTeaserLinkIsSniffedForDurationAndSize() =
        runBlocking {
            // A teaser behind an extensionless/signed link
            // with an unknown API type: the named-container
            // gate alone left its card with no duration, and
            // no exact size either when the size probe was
            // refused, because this probe's Range answer is
            // what records that total. With the teaser
            // allowance the head is sniffed like a movie
            // candidate's; without it nothing is fetched.
            SourceSizeProbe.clearCacheForTest()
            val teaser = source(
                "/download?id=7", quality = "تیزر"
            )
            assertNull(EpisodeDurationProbe.durationMs(teaser))
            assertEquals(0, server.requestCount)
            server.enqueue(partialMp4(seconds = 2 * 60))
            assertEquals(
                2L * 60_000L,
                EpisodeDurationProbe.durationMs(
                    teaser, allowUnknownFormat = true
                )
            )
            assertEquals(1, server.requestCount)
            // The Range total was recorded as the exact size,
            // so the teaser card's stack shows both values
            // from this one probe landing.
            assertEquals(
                400_000_000L, SourceSizeProbe.peek(teaser.url)
            )
            SourceSizeProbe.clearCacheForTest()
        }

    @Test
    fun candidatesPreferHostDiversityAfterTheBest() {
        fun hosted(host: String, path: String, size: Long) = Source(
            id = 1, quality = "720", type = "Unknown",
            url = "https://$host$path", size = size
        )
        val candidates = movieDurationProbeCandidates(
            listOf(
                hosted("a.example", "/film-1.mkv", 100),
                hosted("a.example", "/film-2.mkv", 200),
                hosted("a.example", "/film-3.mkv", 300),
                hosted("a.example", "/film-4.mkv", 400),
                hosted("b.example", "/film-5.mkv", 500)
            )
        )
        // Best link first, then the other host, so one dead
        // host does not burn every candidate slot.
        assertEquals(
            listOf(
                "film-1.mkv", "film-5.mkv",
                "film-2.mkv", "film-3.mkv"
            ),
            candidates.map { it.url.substringAfterLast('/') }
        )
    }
}
