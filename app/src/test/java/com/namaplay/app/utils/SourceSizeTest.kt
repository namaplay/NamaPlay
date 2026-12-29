package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.MovieSourceGroups
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.repository.withSeriesDescriptionSizes
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Round 122 — teaser quality/size + honest episode sizes.
 * The per-quality description size/range stays visible as an
 * approximate fallback; only a probed exact size replaces it,
 * and probe failure changes nothing.
 */
class SourceSizeTest {

    private lateinit var server: MockWebServer

    @Before fun setUp() {
        SourceSizeProbe.clearCacheForTest()
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
        SourceSizeProbe.clearCacheForTest()
    }

    private fun url(path: String) = server.url(path).toString()

    // ---- exact probe: HEAD, Range fallback, failure, cache ----

    @Test fun headContentLengthIsExact() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", "123456")
        )
        assertEquals(123456L, SourceSizeProbe.exactSize(url("/teaser.mp4")))
        val request = server.takeRequest()
        assertEquals("HEAD", request.method)
        assertEquals(1, server.requestCount)
    }

    @Test fun headRefusedFallsBackToOneByteRange() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(
            MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/98765")
                .setBody("x")
        )
        assertEquals(98765L, SourceSizeProbe.exactSize(url("/ep.mkv")))
        assertEquals("HEAD", server.takeRequest().method)
        val range = server.takeRequest()
        assertEquals("GET", range.method)
        assertEquals("bytes=0-0", range.getHeader("Range"))
    }

    @Test fun headWithoutLengthFallsBackToRange() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", "0")
        )
        server.enqueue(
            MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/555")
                .setBody("x")
        )
        assertEquals(555L, SourceSizeProbe.exactSize(url("/ep2.mkv")))
    }

    @Test fun rangeIgnored200ContentLengthIsExact() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(405))
        // Server ignores Range: 200, and its Content-Length
        // states the whole file's exact length. The body is
        // closed unread, so accepting the header downloads
        // nothing — discarding it left every row sizeless on
        // Range-ignoring hosts whose HEAD is refused.
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("x".repeat(1000))
                .setHeader("Content-Length", "999999")
        )
        assertEquals(999999L, SourceSizeProbe.exactSize(url("/ep3.mkv")))
        assertEquals(2, server.requestCount)
    }

    @Test fun range416ContentRangeTotalIsExact() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(
            MockResponse().setResponseCode(416)
                .setHeader("Content-Range", "bytes */424242")
        )
        assertEquals(424242L, SourceSizeProbe.exactSize(url("/ep4.mkv")))
    }

    @Test fun headAndRangeRefusedFallsBackToPlainGetHeaders() =
        runBlocking {
            // A WAF refuses HEAD and the Range header, while
            // playback's plain GET is served: one plain GET
            // for its Content-Length header alone.
            server.enqueue(MockResponse().setResponseCode(403))
            server.enqueue(MockResponse().setResponseCode(403))
            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setBody("x".repeat(1000))
                    .setHeader("Content-Length", "777000")
            )
            assertEquals(
                777000L, SourceSizeProbe.exactSize(url("/ep5.mkv"))
            )
            assertEquals(3, server.requestCount)
            server.takeRequest()
            server.takeRequest()
            val plain = server.takeRequest()
            assertEquals("GET", plain.method)
            assertNull(plain.getHeader("Range"))
        }

    @Test fun goneLinkIsNotRetriedWithPlainGet() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(SourceSizeProbe.exactSize(url("/gone2.mkv")))
        // HEAD's 404 is definitive: no Range, no plain GET.
        assertEquals(1, server.requestCount)
    }

    @Test fun failureIsAbsentAndCached() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(SourceSizeProbe.exactSize(url("/gone.mkv")))
        assertEquals(1, server.requestCount)
        // Fresh failure verdict is cached: no re-probe.
        assertNull(SourceSizeProbe.exactSize(url("/gone.mkv")))
        assertEquals(1, server.requestCount)
    }

    @Test fun successIsCached() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", "42")
        )
        assertEquals(42L, SourceSizeProbe.exactSize(url("/a.mkv")))
        assertEquals(42L, SourceSizeProbe.exactSize(url("/a.mkv")))
        assertEquals(42L, SourceSizeProbe.peek(url("/a.mkv")))
        assertEquals(1, server.requestCount)
    }

    @Test fun nonHttpIsNeverProbed() = runBlocking {
        assertNull(SourceSizeProbe.exactSize("rtsp://x/y"))
        assertNull(SourceSizeProbe.exactSize(""))
        assertEquals(0, server.requestCount)
    }

    @Test fun malformedCatalogueUrlIsAbsentNotACrash() = runBlocking {
        // Provider URLs are unvalidated data, and probes run
        // automatically from list rows and the play/download
        // sheets: a malformed host/port must read as "size
        // unknown", never throw out of the probe into
        // composition (OkHttp's Request.Builder.url() throws
        // IllegalArgumentException for these shapes).
        assertNull(
            SourceSizeProbe.exactSize("https://exa mple.com/movie.mkv")
        )
        assertNull(
            SourceSizeProbe.exactSize(
                "https://example.com:99999/movie.mkv"
            )
        )
        assertNull(
            SourceSizeProbe.exactSize("https://[::1/movie.mkv")
        )
        assertEquals(0, server.requestCount)
        // The failure is cached like any other probe failure,
        // so a bad row is not re-parsed on every recomposition.
        assertNull(
            SourceSizeProbe.exactSize("https://exa mple.com/movie.mkv")
        )
        assertEquals(0, server.requestCount)
    }

    @Test fun invalidHeaderValueIsAbsentNotACrash() = runBlocking {
        // A header value OkHttp rejects (control character)
        // is likewise a probe failure, not an exception.
        assertNull(
            SourceSizeProbe.exactSize(url("/a.mkv"), "bad\nuser-agent")
        )
        assertEquals(0, server.requestCount)
    }

    @Test fun concurrencyIsBounded() = runBlocking {
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { maxOf(it, now) }
                Thread.sleep(250)
                inFlight.decrementAndGet()
                return MockResponse().setResponseCode(200)
                    .setHeader("Content-Length", "1000")
            }
        }
        val results = (1..10).map { i ->
            async { SourceSizeProbe.exactSize(url("/ep$i.mkv")) }
        }.awaitAll()
        assertTrue(results.all { it == 1000L })
        assertTrue(
            "max concurrent ${maxInFlight.get()}",
            maxInFlight.get() <= SourceSizeProbe.MAX_CONCURRENT
        )
        assertTrue(maxInFlight.get() >= 2)
    }

    @Test fun contentRangeParsing() {
        assertEquals(123L, parseContentRangeTotal("bytes 0-0/123"))
        assertNull(parseContentRangeTotal("bytes 0-0/*"))
        assertNull(parseContentRangeTotal(null))
        assertNull(parseContentRangeTotal("garbage"))
        assertNull(parseContentRangeTotal("bytes 0-0/0"))
        assertEquals(7L, exactSizeFromHead(200, "7"))
        assertNull(exactSizeFromHead(404, "7"))
        assertNull(exactSizeFromHead(200, null))
        assertNull(exactSizeFromHead(200, "0"))
        // Range verdicts: 206/416 totals and a Range-ignored
        // 200 length are exact; a 206's own Content-Length
        // (the range's length) and an error page's are not.
        assertEquals(
            123L, exactSizeFromRangeResponse(206, "bytes 0-0/123", "1")
        )
        assertEquals(
            123L, exactSizeFromRangeResponse(416, "bytes */123", null)
        )
        assertEquals(
            999L, exactSizeFromRangeResponse(200, null, "999")
        )
        assertNull(exactSizeFromRangeResponse(206, "bytes 0-0/*", "1"))
        assertNull(exactSizeFromRangeResponse(403, null, "999"))
        assertNull(exactSizeFromRangeResponse(200, null, null))
    }

    // ---- series description sizes: approximate, kept ----

    private fun seasons(): List<Season> = listOf(
        Season(
            1, "فصل اول",
            listOf(
                Episode(
                    1, "قسمت ۱", "", null, "",
                    listOf(
                        Source(1, "720", "mp4", "https://x/e1-720.mkv"),
                        Source(2, "480", "mp4", "https://x/e1-480.mkv")
                    )
                ),
                Episode(
                    2, "قسمت ۲", "", null, "",
                    listOf(Source(3, "720", "mp4", "https://x/e2-720.mkv"))
                )
            )
        )
    )

    private val description =
        "حجم:\nکیفیت 480 (187-----211 مگابایت)\nکیفیت 720 (627 مگابایت)"

    @Test fun seriesDescriptionSizeIsApproximateAndKept() {
        val sized = seasons().withSeriesDescriptionSizes(description)
        val e1 = sized[0].episodes[0].sources
        val e2 = sized[0].episodes[1].sources[0]
        // Same per-quality value on both episodes, marked
        // approximate — and still present as the fallback.
        assertTrue(e1[0].sizeIsApproximate)
        assertTrue(e2.sizeIsApproximate)
        assertEquals(e1[0].size, e2.size)
        assertEquals("≈627 MB", CacheUtils.formatSourceSize(e1[0], "en"))
        // The range is kept whole, only labelled approximate.
        assertTrue(e1[1].sizeIsApproximate)
        assertEquals("≈187–211 MB", CacheUtils.formatSourceSize(e1[1], "en"))
    }

    @Test fun exactProbeReplacesApproximateFallbackOnlyOnSuccess() {
        val sized = seasons().withSeriesDescriptionSizes(description)
        val source = sized[0].episodes[0].sources[1] // 480 range
        // No exact yet / probe failed: range stays, labelled.
        assertEquals(
            "≈187–211 MB", CacheUtils.formatSourceSize(source, "en", null)
        )
        // Exact landed: exact value, no mark, no range.
        assertEquals(
            "195 MB",
            CacheUtils.formatSourceSize(source, "en", 195L * 1024 * 1024)
        )
    }

    @Test fun apiSizeIsNotApproximate() {
        val withApi = listOf(
            Season(
                1, "S1",
                listOf(
                    Episode(
                        1, "E1", "", null, "",
                        listOf(
                            Source(
                                1, "720", "mp4", "https://x/e1.mkv",
                                size = 700L * 1024 * 1024
                            )
                        )
                    )
                )
            )
        ).withSeriesDescriptionSizes(description)
        val source = withApi[0].episodes[0].sources[0]
        assertFalse(source.sizeIsApproximate)
        assertEquals("700 MB", CacheUtils.formatSourceSize(source, "en"))
    }

    @Test fun shouldProbeOnlyHonestCases() {
        val approx = Source(
            1, "720", "mp4", "https://x/e.mkv",
            size = 1, sizeIsApproximate = true
        )
        val noSizeEpisode = Source(2, "720", "mp4", "https://x/e.mkv")
        val teaser = Source(3, "تیزر", "mp4", "https://x/t.mkv")
        val movieSized = Source(
            4, "720 زیرنویس", "mp4", "https://x/m.mkv", size = 5
        )
        val movieNoSize = Source(5, "720 زیرنویس", "mp4", "https://x/m.mkv")
        assertTrue(shouldProbeExactSize(approx, episodeContext = true))
        assertTrue(shouldProbeExactSize(approx, episodeContext = false))
        assertTrue(shouldProbeExactSize(noSizeEpisode, episodeContext = true))
        assertTrue(shouldProbeExactSize(teaser, episodeContext = false))
        assertFalse(shouldProbeExactSize(movieSized, episodeContext = false))
        // A movie source with no size of its own (the
        // fast-server case) probes its exact size too.
        assertTrue(shouldProbeExactSize(movieNoSize, episodeContext = false))
        // An episode source with its own size is not re-probed.
        assertFalse(shouldProbeExactSize(movieSized, episodeContext = true))
    }

    // ---- teaser numeric quality: label, else reliable URL ----

    @Test fun teaserLabelNumberAlreadyShown() {
        val source = Source(1, "تیزر 720", "mp4", "https://x/t.mkv")
        assertEquals("تیزر ۷۲۰", formatSourceQualityLabel(source, "fa"))
        assertEquals("تیزر 720", formatSourceQualityLabel(source, "en"))
    }

    @Test fun teaserResolutionFromReliableUrl() {
        fun label(url: String) = formatSourceQualityLabel(
            Source(1, "تیزر", "mp4", url), "fa"
        )
        assertEquals("تیزر · ۷۲۰", label("https://x/files/teaser-720p.mp4"))
        assertEquals("تیزر · ۱۰۸۰", label("https://x/1080p/trailer.mp4"))
        assertEquals("تیزر · ۷۲۰", label("https://x/teaser.720.mkv"))
        assertEquals("تیزر · ۷۲۰", label("https://x/teaser_1280x720.mp4"))
        assertEquals("تیزر · ۱۰۸۰", label("https://x/teaser1920x1080.mp4"))
    }

    @Test fun teaserResolutionNeverInvented() {
        fun label(url: String, quality: String = "تیزر") =
            formatSourceQualityLabel(Source(1, quality, "mp4", url), "fa")
        // Year / id / bare folder number / query token: no.
        assertEquals("تیزر", label("https://x/2024/teaser.mp4"))
        assertEquals("تیزر", label("https://x/720/teaser.mp4"))
        assertEquals("تیزر", label("https://x/teaser.mp4?quality=720p"))
        assertEquals("تیزر", label("https://720p.example.com/teaser.mp4"))
        // Conflicting tokens are ambiguous: no.
        assertEquals("تیزر", label("https://x/720p/teaser-1080p.mp4"))
        // "HD" alone is not a numeric quality.
        assertEquals("تیزر HD", label("https://x/teaser.mp4", "تیزر HD"))
        // Non-teaser labels never gain a number from the URL.
        assertEquals(
            "زیرنویس",
            label("https://x/movie-720p.mkv", "زیرنویس")
        )
    }

    @Test fun teaserDoesNotMergeIntoPlainQualityGroup() {
        val groups = MovieSourceGroups.forMovie(
            listOf(
                Source(1, "720", "mp4", "https://x/movie-720.mkv"),
                Source(2, "تیزر 720", "mp4", "https://x/teaser-720.mkv"),
                Source(3, "تیزر", "mp4", "https://x/teaser.mp4")
            )
        )
        assertEquals(3, groups.size)
        assertTrue(groups.any { it.quality == "تیزر 720" })
        assertTrue(groups.any { it.quality == "720" })
    }
}
