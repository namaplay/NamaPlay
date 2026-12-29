package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Per-episode duration beside the size. The season API's
 * episode duration is always null, so the row's duration
 * is read from the file's own container header through a
 * bounded Range probe — and shown only when that header
 * really carries one.
 */
class EpisodeDurationProbeTest {

    private lateinit var server: MockWebServer

    @Before fun setUp() {
        EpisodeDurationProbe.clearCacheForTest()
        SourceSizeProbe.clearCacheForTest()
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
        EpisodeDurationProbe.clearCacheForTest()
        SourceSizeProbe.clearCacheForTest()
    }

    private fun source(path: String, type: String = "Unknown") =
        Source(
            id = 1, quality = "720", type = type,
            url = server.url(path).toString()
        )

    // ---- synthetic container bytes ----

    private fun u32be(value: Long): ByteArray = byteArrayOf(
        (value shr 24).toByte(), (value shr 16).toByte(),
        (value shr 8).toByte(), value.toByte()
    )

    /** ftyp + moov/mvhd (version 0), [seconds] long. */
    private fun mp4Bytes(seconds: Long, timescale: Long = 1000): ByteArray {
        val mvhdContent = ByteArray(100)
        // version/flags, creation, modification stay zero;
        // timescale at 12, duration at 16.
        u32be(timescale).copyInto(mvhdContent, 12)
        u32be(seconds * timescale).copyInto(mvhdContent, 16)
        val mvhd = u32be((8 + mvhdContent.size).toLong()) +
            "mvhd".toByteArray(Charsets.US_ASCII) + mvhdContent
        val moov = u32be((8 + mvhd.size).toLong()) +
            "moov".toByteArray(Charsets.US_ASCII) + mvhd
        val ftyp = u32be(16) + "ftyp".toByteArray(Charsets.US_ASCII) +
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512)
        return ftyp + moov
    }

    private fun ebmlElement(id: ByteArray, payload: ByteArray): ByteArray {
        require(payload.size < 127)
        return id + byteArrayOf((0x80 or payload.size).toByte()) + payload
    }

    /** EBML header + Segment(unknown size) > Info > scale/duration. */
    private fun mkvBytes(seconds: Double): ByteArray {
        val scale = ebmlElement(
            byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
            byteArrayOf(0x0F, 0x42, 0x40) // 1_000_000 ns
        )
        val units = seconds * 1000.0 // scale 1e6 ns -> ms units
        val durationPayload = ByteArray(8)
        var bits = java.lang.Double.doubleToLongBits(units)
        for (i in 7 downTo 0) {
            durationPayload[i] = (bits and 0xFF).toByte()
            bits = bits shr 8
        }
        val duration = ebmlElement(
            byteArrayOf(0x44, 0x89.toByte()), durationPayload
        )
        val info = ebmlElement(
            byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66),
            scale + duration
        )
        val segment = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0xFF.toByte()
        ) + info
        val header = ebmlElement(
            byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()),
            ByteArray(0)
        )
        return header + segment
    }

    private fun aviBytes(seconds: Long): ByteArray {
        val header = ByteArray(64)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        "AVI ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        "avih".toByteArray(Charsets.US_ASCII).copyInto(header, 12)
        // avih chunk: type at 12, size at 16, content at 20
        // (microSecPerFrame first, totalFrames at +16).
        fun u32le(value: Long, at: Int) {
            for (i in 0..3) {
                header[at + i] = (value shr (8 * i)).toByte()
            }
        }
        u32le(56, 16)
        u32le(40_000, 20) // 25 fps
        u32le(seconds * 25, 36)
        return header
    }

    // ---- pure parsers ----

    @Test
    fun mp4DurationFromMvhd() {
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(mp4Bytes(seconds = 42 * 60))
        )
    }

    @Test
    fun mkvDurationFromInfoElement() {
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(mkvBytes(seconds = 42.0 * 60))
        )
    }

    @Test
    fun aviDurationFromMainHeader() {
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(aviBytes(seconds = 42 * 60))
        )
    }

    @Test
    fun hlsDurationOnlyForFinishedVodPlaylist() {
        val vod = """
            #EXTM3U
            #EXTINF:600.0,
            seg1.ts
            #EXTINF:600.0,
            seg2.ts
            #EXT-X-ENDLIST
        """.trimIndent().toByteArray()
        assertEquals(20L * 60_000L, parseContainerDurationMs(vod))
        val live = vod.toString(Charsets.UTF_8)
            .replace("#EXT-X-ENDLIST", "").toByteArray()
        assertNull(parseContainerDurationMs(live))
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000
            variant.m3u8
        """.trimIndent().toByteArray()
        assertNull(parseContainerDurationMs(master))
        // PLAYLIST-TYPE:VOD without ENDLIST is still a
        // finished playlist, not a live window.
        val vodTyped = vod.toString(Charsets.UTF_8)
            .replace(
                "#EXT-X-ENDLIST",
                "#EXT-X-PLAYLIST-TYPE:VOD"
            ).toByteArray()
        assertEquals(
            20L * 60_000L, parseContainerDurationMs(vodTyped)
        )
    }

    @Test
    fun garbageAndImplausibleDurationsYieldNothing() {
        assertNull(parseContainerDurationMs(ByteArray(0)))
        assertNull(
            parseContainerDurationMs(
                "not a container".toByteArray()
            )
        )
        // A zero-length mvhd duration is unknown, not "0m".
        assertNull(parseContainerDurationMs(mp4Bytes(seconds = 0)))
        // Beyond any episode: parse noise, rejected.
        assertNull(
            parseContainerDurationMs(mp4Bytes(seconds = 48 * 3600))
        )
    }

    @Test
    fun displayFormRoundsToWholeMinutes() {
        assertEquals("42m", formatEpisodeDurationMs(42L * 60_000L))
        assertEquals(
            "1h 5m",
            formatEpisodeDurationMs(65L * 60_000L)
        )
        assertEquals("1m", formatEpisodeDurationMs(20_000L))
        assertNull(formatEpisodeDurationMs(null))
        assertNull(formatEpisodeDurationMs(0L))
    }

    // ---- bounded network probe ----

    private fun partialResponse(
        body: ByteArray,
        total: Long
    ): MockResponse = MockResponse()
        .setResponseCode(206)
        .setHeader(
            "Content-Range",
            "bytes 0-${body.size - 1}/$total"
        )
        .setBody(Buffer().write(body))

    @Test
    fun probeReadsOnlyABoundedHeadRange() = runBlocking {
        val body = mp4Bytes(seconds = 42 * 60)
        server.enqueue(partialResponse(body, total = 400_000_000L))
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/episode.mp4"))
        )
        val request = server.takeRequest()
        assertEquals(
            "bytes=0-${EpisodeDurationProbe.HEAD_BYTES - 1}",
            request.getHeader("Range")
        )
        assertEquals(1, server.requestCount)
        // Cached: a second row for the same file probes no more.
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/episode.mp4"))
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun probeFallsBackToBoundedTailForNonFaststartMp4() = runBlocking {
        val total = 400_000_000L
        val head = mp4Bytes(seconds = 0).copyOfRange(0, 16) +
            ByteArray(1024) // ftyp + media data, no moov
        val tail = mp4Bytes(seconds = 42 * 60)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range").orEmpty()
                return if (range.startsWith("bytes=0-")) {
                    partialResponse(head, total)
                } else {
                    MockResponse().setResponseCode(206)
                        .setHeader(
                            "Content-Range",
                            "bytes ${total - tail.size}-${total - 1}/$total"
                        )
                        .setBody(Buffer().write(tail))
                }
            }
        }
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/episode.mp4"))
        )
        assertEquals(2, server.requestCount)
        server.takeRequest()
        val tailRequest = server.takeRequest()
        // Closed range: some file-host scripts mishandle
        // an open-ended tail range while answering HEAD
        // and one-byte ranges fine.
        // First tail stage only: half a megabyte holds
        // this moov, so the full 2 MB cap is never read.
        assertEquals(
            "bytes=" +
                "${total - EpisodeDurationProbe.FIRST_TAIL_BYTES}" +
                "-${total - 1}",
            tailRequest.getHeader("Range")
        )
    }

    @Test
    fun serverIgnoringRangeStillProbesTheCappedHead() = runBlocking {
        // 200 to a Range request: the body is the whole
        // file, but reading only the head cap and closing
        // transfers exactly the window a 206 would have
        // sent — a duration in that window is real and is
        // no longer thrown away.
        val body = mp4Bytes(seconds = 42 * 60) +
            ByteArray(EpisodeDurationProbe.HEAD_BYTES)
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(Buffer().write(body))
        )
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/episode.mp4"))
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun serverIgnoringRangeRefusesAnOversizedTail() = runBlocking {
        // No moov in the head and the server ignores Range:
        // a tail window cannot be had from a 200 whose file
        // is larger than the tail cap, so no duration —
        // and the file is never downloaded to find one.
        val head = mp4Bytes(seconds = 0).copyOfRange(0, 16) +
            ByteArray(3 * 1024 * 1024)
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(Buffer().write(head))
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(Buffer().write(head))
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(Buffer().write(head))
        )
        assertNull(
            EpisodeDurationProbe.durationMs(source("/episode.mp4"))
        )
        assertEquals(3, server.requestCount)
    }

    @Test
    fun unknownTotalStillFetchesSuffixTail() = runBlocking {
        // Head answer states no total (206, unknown
        // Content-Range total) and carries no moov: the tail
        // is addressed as a suffix Range instead of giving
        // up — and its Content-Range total is recorded as
        // the exact size for the row.
        val total = 400_000_000L
        val head = mp4Bytes(seconds = 0).copyOfRange(0, 16) +
            ByteArray(1024)
        val tail = mp4Bytes(seconds = 42 * 60)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range").orEmpty()
                return if (range.startsWith("bytes=0-")) {
                    MockResponse().setResponseCode(206)
                        .setHeader(
                            "Content-Range",
                            "bytes 0-${head.size - 1}/*"
                        )
                        .setBody(Buffer().write(head))
                } else {
                    MockResponse().setResponseCode(206)
                        .setHeader(
                            "Content-Range",
                            "bytes ${total - tail.size}-${total - 1}/$total"
                        )
                        .setBody(Buffer().write(tail))
                }
            }
        }
        val episode = source("/episode.mp4")
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(episode)
        )
        assertEquals(2, server.requestCount)
        server.takeRequest()
        assertEquals(
            "bytes=-${EpisodeDurationProbe.FIRST_TAIL_BYTES}",
            server.takeRequest().getHeader("Range")
        )
        assertEquals(total, SourceSizeProbe.peek(episode.url))
    }

    @Test
    fun rangeRefusedHeadFallsBackToPlainGet() = runBlocking {
        // A WAF refuses the Range header; playback's plain
        // GET is served and its capped head window carries
        // the duration (and Content-Length the exact size).
        val body = mp4Bytes(seconds = 42 * 60)
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", body.size.toString())
                .setBody(Buffer().write(body))
        )
        val episode = source("/episode.mp4")
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(episode)
        )
        assertEquals(2, server.requestCount)
        server.takeRequest()
        assertNull(server.takeRequest().getHeader("Range"))
        assertEquals(
            body.size.toLong(), SourceSizeProbe.peek(episode.url)
        )
    }

    @Test
    fun headRangeTotalIsRecordedAsExactSize() = runBlocking {
        val body = mkvBytes(seconds = 42.0 * 60)
        server.enqueue(partialResponse(body, total = 700_000_000L))
        val episode = source("/episode.mkv")
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(episode)
        )
        // One probe landing shows both row values.
        assertEquals(
            700_000_000L, SourceSizeProbe.peek(episode.url)
        )
    }

    @Test
    fun malformedCatalogueUrlIsAbsentNotACrash() = runBlocking {
        // Provider URLs are unvalidated data, and duration
        // probes run automatically from list rows, details
        // and the play/download sheets: a malformed host/port
        // must read as "duration unknown", never throw out
        // of the probe into composition (OkHttp's
        // Request.Builder.url() throws
        // IllegalArgumentException for these shapes).
        fun bad(url: String) = Source(
            id = 1, quality = "720", type = "mkv", url = url
        )
        assertNull(
            EpisodeDurationProbe.durationMs(
                bad("https://exa mple.com/episode.mkv")
            )
        )
        assertNull(
            EpisodeDurationProbe.durationMs(
                bad("https://example.com:99999/episode.mkv")
            )
        )
        assertNull(
            EpisodeDurationProbe.durationMs(
                bad("https://[::1/episode.mkv")
            )
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun unknownFormatGateAndEpisodeSniffing() = runBlocking {
        // OGV carries a readable granule duration now.
        assertTrue(
            EpisodeDurationProbe.canProbe(source("/episode.ogv"))
        )
        // A bare durationMs call still does not sniff an
        // extensionless link without the allowance...
        assertNull(
            EpisodeDurationProbe.durationMs(
                source("/download?id=7")
            )
        )
        assertEquals(0, server.requestCount)
        assertTrue(
            EpisodeDurationProbe.canProbe(source("/episode.mkv"))
        )
        assertTrue(
            EpisodeDurationProbe.canProbe(source("/episode.ts"))
        )
        assertTrue(
            EpisodeDurationProbe.canProbe(
                source("/episode", type = "video/mp2t")
            )
        )
        // ...but an episode's candidate probe does, as a
        // last tier: an extensionless/signed mirror used
        // to be the one surface that never probed, showing
        // its exact size from HEAD and no duration.
        server.enqueue(
            partialResponse(
                mp4Bytes(seconds = 42 * 60), total = 400_000_000L
            )
        )
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.episodeDurationMs(
                listOf(source("/download?id=7"))
            )
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun shortTeaserDurationIsReal() {
        // Under the old twenty-second floor a short teaser
        // showed its exact size and no duration.
        assertEquals(
            12_000L,
            parseContainerDurationMs(mp4Bytes(seconds = 12))
        )
    }

    @Test
    fun fragmentedMp4FallsBackToTkhdAndMehd() {
        // mvhd duration zero (fragmented/streaming muxer),
        // timescale stated: tkhd carries the track runtime
        // in the movie timescale.
        val mvhdContent = ByteArray(100)
        u32be(1000).copyInto(mvhdContent, 12)
        val mvhd = u32be((8 + mvhdContent.size).toLong()) +
            "mvhd".toByteArray(Charsets.US_ASCII) + mvhdContent
        val tkhdContent = ByteArray(84)
        u32be(42L * 60 * 1000).copyInto(tkhdContent, 20)
        val tkhd = u32be((8 + tkhdContent.size).toLong()) +
            "tkhd".toByteArray(Charsets.US_ASCII) + tkhdContent
        val moov = u32be((8 + mvhd.size + tkhd.size).toLong()) +
            "moov".toByteArray(Charsets.US_ASCII) + mvhd + tkhd
        val ftyp = u32be(16) + "ftyp".toByteArray(Charsets.US_ASCII) +
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512)
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(ftyp + moov)
        )
        // mehd (fragment duration) answers the same way.
        val mehdContent = ByteArray(8)
        u32be(30L * 60 * 1000).copyInto(mehdContent, 4)
        val mehd = u32be((8 + mehdContent.size).toLong()) +
            "mehd".toByteArray(Charsets.US_ASCII) + mehdContent
        val mvex = u32be((8 + mehd.size).toLong()) +
            "mvex".toByteArray(Charsets.US_ASCII) + mehd
        val moov2 = u32be((8 + mvhd.size + mvex.size).toLong()) +
            "moov".toByteArray(Charsets.US_ASCII) + mvhd + mvex
        assertEquals(
            30L * 60_000L,
            parseContainerDurationMs(ftyp + moov2)
        )
    }

    @Test
    fun mp4WithoutFtypFirstBoxIsRecognised() {
        // QuickTime layout: wide, then moov. Requiring ftyp
        // made this unrecognised and no window was fetched.
        val wide = u32be(8) + "wide".toByteArray(Charsets.US_ASCII)
        val body = mp4Bytes(seconds = 42 * 60)
        val moov = body.copyOfRange(16, body.size)
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(wide + moov)
        )
    }

    @Test
    fun episodeMirrorFallbackProbesNextLink() = runBlocking {
        // The first mirror is gone; the next carries the
        // duration. Probing only the first mirror hid it.
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(
            partialResponse(
                mp4Bytes(seconds = 42 * 60), total = 400_000_000L
            )
        )
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.episodeDurationMs(
                listOf(
                    source("/dead.mkv"),
                    source("/episode.mp4")
                )
            )
        )
        assertEquals(2, server.requestCount)
    }

    @Test
    fun episodeCandidatesRankHeaderContainersFirst() {
        val candidates = episodeDurationProbeCandidates(
            listOf(
                source("/download?id=7"),
                source("/episode.ts"),
                source("/episode.mkv")
            )
        )
        assertEquals(
            listOf("episode.mkv", "episode.ts", "download"),
            candidates.map {
                it.url.substringAfterLast('/')
                    .substringBefore('?')
            }
        )
    }

    @Test
    fun moovCandidateWindowLandsOnMvhdPastTail() = runBlocking {
        // Non-faststart: ftyp, a head-spanning mdat, then
        // moov. The box walk names the offset after mdat
        // arithmetically, so the second window starts
        // exactly there instead of at a tail window whose
        // start can sit past mvhd when moov is large.
        val total = 400_000_000L
        val moov = mp4Bytes(seconds = 42 * 60)
        val mdatSize = total - 16 - moov.size
        val head = u32be(16) +
            "ftyp".toByteArray(Charsets.US_ASCII) +
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512) +
            u32be(1) + "mdat".toByteArray(Charsets.US_ASCII) +
            u32be(mdatSize shr 32) + u32be(mdatSize)
        val moovOffset = 16 + mdatSize
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range").orEmpty()
                return if (range.startsWith("bytes=0-")) {
                    partialResponse(head, total)
                } else {
                    MockResponse().setResponseCode(206)
                        .setHeader(
                            "Content-Range",
                            "bytes $moovOffset-${total - 1}/$total"
                        )
                        .setBody(Buffer().write(moov))
                }
            }
        }
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/film.mp4"))
        )
        assertEquals(2, server.requestCount)
        server.takeRequest()
        // End clamped to the known total: a strict range
        // script 416s an end past EOF.
        assertEquals(
            "bytes=$moovOffset-${total - 1}",
            server.takeRequest().getHeader("Range")
        )
    }

    @Test
    fun longHlsPlaylistIsCompletedPastHeadWindow() = runBlocking {
        // A media playlist longer than the head window has
        // no #EXT-X-ENDLIST in the first window; completing
        // it with bounded windows finds the finished sum
        // instead of reading it as a live window.
        val segments = 12000
        val playlist = buildString {
            append("#EXTM3U\n")
            repeat(segments) { i ->
                append("#EXTINF:2.5,\nsegment-$i.ts\n")
            }
            append("#EXT-X-ENDLIST\n")
        }.toByteArray(Charsets.UTF_8)
        assertTrue(
            playlist.size > EpisodeDurationProbe.HEAD_BYTES
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range").orEmpty()
                val bounds = range.removePrefix("bytes=")
                    .split("-")
                val start = bounds[0].toInt()
                val end = minOf(
                    bounds[1].toInt(), playlist.size - 1
                )
                val body = playlist.copyOfRange(start, end + 1)
                return MockResponse().setResponseCode(206)
                    .setHeader(
                        "Content-Range",
                        "bytes $start-$end/${playlist.size}"
                    )
                    .setBody(Buffer().write(body))
            }
        }
        assertEquals(
            segments * 2_500L,
            EpisodeDurationProbe.durationMs(source("/film.m3u8"))
        )
    }

    @Test
    fun hlsMasterPlaylistFollowsLowestVariant() = runBlocking {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2500000
            hi.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000
            lo.m3u8
        """.trimIndent()
        val variant = """
            #EXTM3U
            #EXTINF:1260.0,
            seg1.ts
            #EXTINF:1260.0,
            seg2.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(
                request: RecordedRequest
            ): MockResponse = MockResponse()
                .setResponseCode(200)
                .setBody(
                    if (request.path?.endsWith("lo.m3u8") == true) {
                        variant
                    } else {
                        master
                    }
                )
        }
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.durationMs(source("/film.m3u8"))
        )
        assertEquals(2, server.requestCount)
        server.takeRequest()
        assertTrue(
            server.takeRequest().path?.endsWith("lo.m3u8") == true
        )
    }
}
