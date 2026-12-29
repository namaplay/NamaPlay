package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
 * Duration landing on a real phone: rows probing at once
 * against a slow file host. The exact size (HEAD, no
 * body) showed while durations timed out reading whole
 * windows, cancelled on scroll, or queued behind
 * duplicate probes of the same URL — while the same link
 * probed alone from a dialog landed. These cover the
 * landing mechanics: early-stop reads, staged tails,
 * one shared in-flight probe per URL, other-quality
 * episode fallback, a dialog-landed movie duration
 * reaching the header, and the Matroska cluster-span
 * fallback for stream-muxed files.
 */
class DurationProbeLandingTest {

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

    private fun ebmlElement(
        id: ByteArray,
        payload: ByteArray
    ): ByteArray {
        require(payload.size < 127)
        return id + byteArrayOf((0x80 or payload.size).toByte()) +
            payload
    }

    private fun mkvBytes(seconds: Double): ByteArray {
        val scale = ebmlElement(
            byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
            byteArrayOf(0x0F, 0x42, 0x40)
        )
        val units = seconds * 1000.0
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

    private fun partial(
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
    fun cappedReadStopsOnceDurationIsInHand() {
        val body = mkvBytes(seconds = 42.0 * 60) +
            ByteArray(1024 * 1024)
        val stream = ByteArrayInputStream(body)
        val read = EpisodeDurationProbe.readCappedStream(
            stream, EpisodeDurationProbe.HEAD_BYTES
        ) { headDurationParseable(it) }
        assertTrue(read != null)
        // Stopped at the first stop check, not the cap.
        assertTrue(read!!.bytes.size <= 128 * 1024)
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(read.bytes)
        )
    }

    @Test
    fun headParseableNeedsWholeInfoAndMovieHeader() {
        val mkv = mkvBytes(seconds = 42.0 * 60)
        assertTrue(headDurationParseable(mkv))
        // Truncated inside Info: not yet safe to stop.
        assertTrue(!headDurationParseable(mkv.copyOf(20)))
        val mp4 = mp4Bytes(seconds = 42 * 60)
        assertTrue(headDurationParseable(mp4))
        assertTrue(!headDurationParseable(mp4.copyOf(16)))
    }

    @Test
    fun tailStagesToFullCapOnlyWhenFirstStageHasNothing() =
        runBlocking {
            val total = 400_000_000L
            val head = mp4Bytes(seconds = 0)
                .copyOfRange(0, 16) + ByteArray(1024)
            val ranges = mutableListOf<String>()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(
                    request: RecordedRequest
                ): MockResponse {
                    val range =
                        request.getHeader("Range").orEmpty()
                    synchronized(ranges) { ranges += range }
                    return when {
                        range.startsWith("bytes=0-") ->
                            partial(head, total)
                        range.contains(
                            (total -
                                EpisodeDurationProbe
                                    .FIRST_TAIL_BYTES).toString()
                        ) -> MockResponse()
                            .setResponseCode(206)
                            .setHeader(
                                "Content-Range",
                                "bytes ${total - 1024}-" +
                                    "${total - 1}/$total"
                            )
                            .setBody(
                                Buffer().write(ByteArray(1024))
                            )
                        else -> {
                            val tail = mp4Bytes(seconds = 42 * 60)
                            MockResponse().setResponseCode(206)
                                .setHeader(
                                    "Content-Range",
                                    "bytes " +
                                        "${total - tail.size}-" +
                                        "${total - 1}/$total"
                                )
                                .setBody(Buffer().write(tail))
                        }
                    }
                }
            }
            assertEquals(
                42L * 60_000L,
                EpisodeDurationProbe
                    .durationMs(source("/episode.mp4"))
            )
            assertEquals(3, ranges.size)
            assertEquals(
                "bytes=${total - EpisodeDurationProbe.TAIL_BYTES}" +
                    "-${total - 1}",
                ranges[2]
            )
        }

    @Test
    fun concurrentRowsShareOneInFlightProbe() = runBlocking {
        val requests = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(
                request: RecordedRequest
            ): MockResponse {
                requests.incrementAndGet()
                return partial(
                    mkvBytes(seconds = 42.0 * 60), 700_000_000L
                ).setBodyDelay(300, TimeUnit.MILLISECONDS)
            }
        }
        val episode = source("/episode.mkv")
        val first = async(Dispatchers.Default) {
            EpisodeDurationProbe.durationMs(episode)
        }
        val second = async(Dispatchers.Default) {
            EpisodeDurationProbe.durationMs(episode)
        }
        assertEquals(42L * 60_000L, first.await())
        assertEquals(42L * 60_000L, second.await())
        assertEquals(1, requests.get())
    }

    @Test
    fun episodeFallsBackToOtherQualityLinks() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(
                request: RecordedRequest
            ): MockResponse =
                if (request.path.orEmpty().contains("720")) {
                    MockResponse().setResponseCode(404)
                } else {
                    partial(
                        mkvBytes(seconds = 42.0 * 60),
                        700_000_000L
                    )
                }
        }
        val chosen = listOf(source("/ep-720.mkv", "720"))
        val all = chosen + source("/ep-480.mkv", "480")
        assertEquals(
            42L * 60_000L,
            EpisodeDurationProbe.episodeDurationMs(chosen, all)
        )
    }

    @Test
    fun dialogLandedMovieDurationReachesHeader() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(
                request: RecordedRequest
            ): MockResponse =
                if (request.path.orEmpty().contains("dialog")) {
                    partial(
                        mkvBytes(seconds = 95.0 * 60),
                        900_000_000L
                    )
                } else {
                    MockResponse().setResponseCode(404)
                }
        }
        // Four small dead candidates fill the candidate cap;
        // the dialog's link is the fifth, largest.
        val dead = (1..4).map {
            source("/dead$it.mkv", "480", size = it * 1000L)
        }
        val dialogLink =
            source("/dialog.mkv", "1080", size = 999_000L)
        val sources = dead + dialogLink
        assertNull(
            EpisodeDurationProbe
                .movieDurationMs("movie:1", sources)
        )
        // The dialog probes its exact link alone and lands.
        assertEquals(
            95L * 60_000L,
            EpisodeDurationProbe.durationMs(dialogLink)
        )
        // The header must not hide behind its fresh title
        // failure from the dead candidates.
        assertEquals(
            95L * 60_000L,
            EpisodeDurationProbe
                .movieDurationMs("movie:1", sources)
        )
    }

    private fun cluster(timestampUnits: Long): ByteArray {
        val payload = ByteArray(4)
        var value = timestampUnits
        for (i in 3 downTo 0) {
            payload[i] = (value and 0xFF).toByte()
            value = value shr 8
        }
        val timestamp = ebmlElement(
            byteArrayOf(0xE7.toByte()), payload
        )
        return byteArrayOf(
            0x1F, 0x43, 0xB6.toByte(), 0x75, 0xFF.toByte()
        ) + timestamp + ByteArray(64)
    }

    @Test
    fun matroskaClusterSpanWhenInfoHasNoDuration() {
        val scale = ebmlElement(
            byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
            byteArrayOf(0x0F, 0x42, 0x40) // 1_000_000 ns
        )
        val info = ebmlElement(
            byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66), scale
        )
        val header = ebmlElement(
            byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()),
            ByteArray(0)
        )
        val segment = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0xFF.toByte()
        )
        val head = header + segment + info + cluster(0)
        val tail = cluster(42L * 60 * 1000)
        assertEquals(
            42L * 60_000L,
            parseMatroskaClusterSpanMs(head, tail)
        )
        // A Cluster ID pattern with no Timestamp child is
        // payload noise, not a duration.
        val noise = byteArrayOf(
            0x1F, 0x43, 0xB6.toByte(), 0x75, 0xFF.toByte()
        ) + ByteArray(64)
        assertNull(parseMatroskaClusterSpanMs(head, noise))
        assertNull(parseMatroskaClusterSpanMs(tail, tail))
    }

    @Test
    fun concurrentSizeRowsShareOneInFlightProbe() = runBlocking {
        val requests = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(
                request: RecordedRequest
            ): MockResponse {
                requests.incrementAndGet()
                return MockResponse().setResponseCode(200)
                    .setHeader("Content-Length", "123456789")
                    .setBodyDelay(300, TimeUnit.MILLISECONDS)
            }
        }
        val url = server.url("/episode.mkv").toString()
        val first = async(Dispatchers.Default) {
            SourceSizeProbe.exactSize(url)
        }
        val second = async(Dispatchers.Default) {
            SourceSizeProbe.exactSize(url)
        }
        assertEquals(123456789L, first.await())
        assertEquals(123456789L, second.await())
        assertEquals(1, requests.get())
    }
}
