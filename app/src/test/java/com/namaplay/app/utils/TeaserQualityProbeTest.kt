package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A numberless teaser's real quality from its file header
 * (TeaserQualityProbe): MP4 `tkhd` and MKV PixelWidth/
 * PixelHeight parsed from synthetic bytes, a standard
 * height shown as that quality, a non-standard frame
 * shown as its actual dimensions, label/URL quality never
 * overridden, and malformed input yielding null — never
 * a guess, never a crash. The persisted cache is keyed by
 * the full link, so a changed link misses.
 */
class TeaserQualityProbeTest {

    @After fun tearDown() {
        TeaserQualityProbe.clearCacheForTest()
    }

    // ---- MP4 builders ----

    private fun u32be(value: Long): ByteArray = byteArrayOf(
        (value shr 24).toByte(), (value shr 16).toByte(),
        (value shr 8).toByte(), value.toByte()
    )

    private fun box(type: String, content: ByteArray): ByteArray =
        u32be((8 + content.size).toLong()) +
            type.toByteArray(Charsets.US_ASCII) + content

    private fun tkhd(
        width: Int,
        height: Int,
        version: Int = 0,
        matrix: LongArray = longArrayOf(
            0x0001_0000, 0, 0,
            0, 0x0001_0000, 0,
            0, 0, 0x4000_0000
        ),
        fractionalWidth: Boolean = false,
        enabled: Boolean = true
    ): ByteArray {
        val content = ByteArray(if (version == 0) 84 else 96)
        content[0] = version.toByte()
        content[3] = if (enabled) 1 else 2 // enabled / in-movie only
        val matrixAt = if (version == 0) 40 else 52
        for (i in matrix.indices) {
            u32be(matrix[i]).copyInto(content, matrixAt + i * 4)
        }
        val widthAt = content.size - 8
        u32be(
            (width.toLong() shl 16) or
                if (fractionalWidth) 0x8000L else 0L
        ).copyInto(content, widthAt)
        u32be(height.toLong() shl 16)
            .copyInto(content, widthAt + 4)
        return box("tkhd", content)
    }

    private fun mp4(vararg tracks: ByteArray): ByteArray {
        val ftyp = box(
            "ftyp",
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512) +
                "isomiso2".toByteArray(Charsets.US_ASCII)
        )
        val moov = box(
            "moov",
            tracks.fold(ByteArray(0)) { acc, track ->
                acc + box("trak", track)
            }
        )
        return ftyp + moov
    }

    @Test
    fun mp4TkhdDimensionsParsed() {
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(mp4(tkhd(1280, 720)))
        )
        // Version-1 tkhd (64-bit timestamps) reads the same.
        assertEquals(
            VideoDimensions(1920, 1080),
            parseVideoDimensions(mp4(tkhd(1920, 1080, version = 1)))
        )
        // A tail/moov window does not start with the file
        // magic; the validated tkhd scan still answers.
        val tail = ByteArray(300) { 0x55 } +
            box("moov", box("trak", tkhd(854, 480)))
        assertEquals(
            VideoDimensions(854, 480),
            parseVideoDimensionsWindow(tail)
        )
    }

    @Test
    fun mp4AudioTrackZeroDimensionsIgnored() {
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(
                mp4(tkhd(0, 0), tkhd(1280, 720))
            )
        )
        assertNull(parseVideoDimensions(mp4(tkhd(0, 0))))
        // The largest video track wins.
        assertEquals(
            VideoDimensions(1920, 1080),
            parseVideoDimensions(
                mp4(tkhd(640, 360), tkhd(1920, 1080))
            )
        )
    }

    @Test
    fun mp4QuarterTurnAndDisabledTrack() {
        // A quarter-turn matrix displays the frame swapped:
        // a 1920x1080 track rotated 90° is a 1080x1920 frame.
        val quarterTurn = longArrayOf(
            0, 0x0001_0000, 0,
            -0x0001_0000L and 0xFFFF_FFFFL, 0, 0,
            0, 0, 0x4000_0000
        )
        assertEquals(
            VideoDimensions(1080, 1920),
            parseVideoDimensions(
                mp4(tkhd(1920, 1080, matrix = quarterTurn))
            )
        )
        // A disabled larger track (alternate/cover) never
        // wins over the enabled one.
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(
                mp4(
                    tkhd(1920, 1080, enabled = false),
                    tkhd(1280, 720)
                )
            )
        )
    }

    // ---- MKV builders ----

    private fun ebmlElement(
        id: ByteArray,
        payload: ByteArray
    ): ByteArray {
        val size = if (payload.size < 127) {
            byteArrayOf((0x80 or payload.size).toByte())
        } else {
            val value = 0x4000 or payload.size
            byteArrayOf(
                (value shr 8).toByte(), value.toByte()
            )
        }
        return id + size + payload
    }

    private fun ebmlUint(value: Int): ByteArray {
        var remaining = value
        val bytes = mutableListOf<Byte>()
        do {
            bytes.add(0, (remaining and 0xFF).toByte())
            remaining = remaining shr 8
        } while (remaining > 0)
        return bytes.toByteArray()
    }

    private fun trackEntry(
        trackType: Int,
        width: Int?,
        height: Int?,
        enabled: Boolean = true,
        isDefault: Boolean = true
    ): ByteArray {
        var payload = ebmlElement(
            byteArrayOf(0xD7.toByte()), ebmlUint(1)
        ) + ebmlElement(
            byteArrayOf(0x83.toByte()), ebmlUint(trackType)
        ) + ebmlElement(
            byteArrayOf(0xB9.toByte()),
            ebmlUint(if (enabled) 1 else 0)
        ) + ebmlElement(
            byteArrayOf(0x88.toByte()),
            ebmlUint(if (isDefault) 1 else 0)
        )
        if (width != null && height != null) {
            val video = ebmlElement(
                byteArrayOf(0xB0.toByte()), ebmlUint(width)
            ) + ebmlElement(
                byteArrayOf(0xBA.toByte()), ebmlUint(height)
            )
            payload += ebmlElement(
                byteArrayOf(0xE0.toByte()), video
            )
        }
        return ebmlElement(byteArrayOf(0xAE.toByte()), payload)
    }

    private fun mkv(vararg entries: ByteArray): ByteArray {
        val header = ebmlElement(
            byteArrayOf(
                0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()
            ),
            ebmlElement(
                byteArrayOf(0x42, 0x82.toByte()),
                "matroska".toByteArray(Charsets.US_ASCII)
            )
        )
        val info = ebmlElement(
            byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66),
            ebmlElement(
                byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
                byteArrayOf(0x0F, 0x42, 0x40)
            )
        )
        val tracks = ebmlElement(
            byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B),
            entries.fold(ByteArray(0)) { acc, entry -> acc + entry }
        )
        val segment = ebmlElement(
            byteArrayOf(0x18, 0x53, 0x80.toByte(), 0x67),
            info + tracks
        )
        return header + segment
    }

    @Test
    fun mkvPixelDimensionsParsed() {
        assertEquals(
            VideoDimensions(1280, 536),
            parseVideoDimensions(mkv(trackEntry(1, 1280, 536)))
        )
        // A SeekHead/tail window starting at (or containing)
        // the Tracks element answers through the scan.
        val tracks = ebmlElement(
            byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B),
            trackEntry(1, 1920, 800)
        )
        assertEquals(
            VideoDimensions(1920, 800),
            parseVideoDimensionsWindow(tracks)
        )
        assertEquals(
            VideoDimensions(1920, 800),
            parseVideoDimensionsWindow(
                ByteArray(200) { 0x55 } + tracks
            )
        )
    }

    @Test
    fun mkvNonVideoTrackIgnored() {
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(
                mkv(
                    trackEntry(2, 640, 360),
                    trackEntry(1, 1280, 720)
                )
            )
        )
        assertNull(
            parseVideoDimensions(mkv(trackEntry(2, 640, 360)))
        )
        assertNull(
            parseVideoDimensions(mkv(trackEntry(1, null, null)))
        )
    }

    @Test
    fun mkvDisabledAndNonDefaultTracksDoNotWin() {
        // A disabled larger track never wins.
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(
                mkv(
                    trackEntry(1, 1920, 1080, enabled = false),
                    trackEntry(1, 1280, 720)
                )
            )
        )
        // The default track is the displayed frame, even
        // when a non-default alternate is larger.
        assertEquals(
            VideoDimensions(1280, 720),
            parseVideoDimensions(
                mkv(
                    trackEntry(1, 1920, 1080, isDefault = false),
                    trackEntry(1, 1280, 720)
                )
            )
        )
    }

    @Test
    fun matroskaSeekHeadNamesTracksPosition() {
        val seekId = ebmlElement(
            byteArrayOf(0x53, 0xAB.toByte()),
            byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B)
        )
        val seekPosition = ebmlElement(
            byteArrayOf(0x53, 0xAC.toByte()),
            byteArrayOf(0x30, 0x39) // 12345
        )
        val seek = ebmlElement(
            byteArrayOf(0x4D, 0xBB.toByte()),
            seekId + seekPosition
        )
        val seekHead = ebmlElement(
            byteArrayOf(0x11, 0x4D, 0x9B.toByte(), 0x74),
            seek
        )
        val header = ebmlElement(
            byteArrayOf(
                0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()
            ),
            ByteArray(0)
        )
        val segment = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0xFF.toByte()
        ) + seekHead
        // Segment payload starts after header (5) + segment
        // header (5); positions are relative to it.
        assertEquals(
            10L + 12_345L,
            matroskaTracksSeekPosition(header + segment)
        )
        // The Info seek over the same bytes finds nothing:
        // the two targets never answer for each other.
        assertNull(matroskaInfoSeekPosition(header + segment))
        // An Info element before the SeekHead is skipped by
        // size, not mistaken for the end of the search.
        val info = ebmlElement(
            byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66),
            ebmlElement(
                byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
                byteArrayOf(0x0F, 0x42, 0x40)
            )
        )
        val segmentAfterInfo = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0xFF.toByte()
        ) + info + seekHead
        assertEquals(
            10L + 12_345L,
            matroskaTracksSeekPosition(header + segmentAfterInfo)
        )
    }

    // ---- Display rule ----

    private fun teaser(url: String, quality: String = "تیزر") =
        Source(1, quality, "", url)

    @Test
    fun standardHeightShowsQualityLabel() {
        val source = teaser("https://cdn.example.com/teaser.mp4")
        assertEquals(
            "تیزر · ۷۲۰",
            formatSourceQualityLabel(
                source, "fa", VideoDimensions(1280, 720)
            )
        )
        assertEquals(
            "تیزر · 720",
            formatSourceQualityLabel(
                source, "en", VideoDimensions(1280, 720)
            )
        )
        assertEquals(
            "تیزر · ۱۰۸۰",
            formatSourceQualityLabel(
                source, "fa", VideoDimensions(1920, 1080)
            )
        )
    }

    @Test
    fun nonStandardDimensionsShownAsDimensions() {
        val source = teaser("https://cdn.example.com/teaser.mkv")
        // A cropped frame is not the nearest standard
        // quality: its actual dimensions show, Persian
        // digits in FA.
        assertEquals(
            "تیزر · ۱۲۸۰×۵۳۶",
            formatSourceQualityLabel(
                source, "fa", VideoDimensions(1280, 536)
            )
        )
        assertEquals(
            "تیزر · 1920×800",
            formatSourceQualityLabel(
                source, "en", VideoDimensions(1920, 800)
            )
        )
    }

    @Test
    fun labelOrUrlQualityWinsOverProbedDimensions() {
        val probed = VideoDimensions(1920, 1080)
        // The label's own number: unchanged, no probe needed.
        val labelled = teaser(
            "https://cdn.example.com/teaser.mp4", "تیزر 720"
        )
        assertEquals(
            "تیزر ۷۲۰",
            formatSourceQualityLabel(labelled, "fa", probed)
        )
        assertFalse(needsTeaserQualityProbe(labelled))
        // The URL's reliable token: unchanged, no probe.
        val inUrl = teaser(
            "https://cdn.example.com/teaser-720p.mp4"
        )
        assertEquals(
            "تیزر · ۷۲۰",
            formatSourceQualityLabel(inUrl, "fa", probed)
        )
        assertFalse(needsTeaserQualityProbe(inUrl))
        // Neither witness: the header is probed; a plain
        // movie quality never is.
        assertTrue(
            needsTeaserQualityProbe(
                teaser("https://cdn.example.com/teaser.mp4")
            )
        )
        assertFalse(
            needsTeaserQualityProbe(
                teaser(
                    "https://cdn.example.com/movie.mp4", "720"
                )
            )
        )
        // No probed dimensions: the label stays as before.
        assertEquals(
            "تیزر",
            formatSourceQualityLabel(
                teaser("https://cdn.example.com/teaser.mp4"),
                "fa", null
            )
        )
    }

    // ---- Malformed input ----

    @Test
    fun malformedInputsYieldNullNoCrash() {
        assertNull(parseVideoDimensions(ByteArray(0)))
        assertNull(parseVideoDimensionsWindow(ByteArray(0)))
        assertNull(parseVideoDimensions(ByteArray(512)))
        assertNull(
            parseVideoDimensionsWindow(
                "not a video at all".toByteArray()
            )
        )
        // Truncated containers: the header element is cut.
        val wholeMp4 = mp4(tkhd(1280, 720))
        assertNull(
            parseVideoDimensions(
                wholeMp4.copyOf(wholeMp4.size - 20)
            )
        )
        val wholeMkv = mkv(trackEntry(1, 1280, 720))
        assertNull(
            parseVideoDimensions(
                wholeMkv.copyOf(wholeMkv.size - 6)
            )
        )
        // A tkhd-spelling pattern with a nonsense matrix is
        // media data, not a track header.
        assertNull(
            parseVideoDimensions(
                mp4(
                    tkhd(
                        1280, 720,
                        matrix = LongArray(9) { 0x1234_5678 }
                    )
                )
            )
        )
        // A fractional stated width is not rounded into a
        // quality; absurd dimensions never count.
        assertNull(
            parseVideoDimensions(
                mp4(tkhd(1280, 720, fractionalWidth = true))
            )
        )
        assertNull(
            parseVideoDimensions(mp4(tkhd(99_999, 720)))
        )
        assertNull(
            parseVideoDimensions(mkv(trackEntry(1, 1280, 8)))
        )
    }

    // ---- Cache keying ----

    @Test
    fun dimensionsCacheKeyedByFullLinkSurvivesRestart() {
        val file = File.createTempFile("probe-results", ".tsv")
        file.delete()
        try {
            ProbeResultCache.initWithFile(file)
            runBlocking { ProbeResultCache.awaitLoaded() }
            val url =
                "https://cdn.example.com/teaser.mp4?token=abc"
            TeaserQualityProbe.noteDimensions(
                url, VideoDimensions(1280, 536)
            )
            assertEquals(
                VideoDimensions(1280, 536),
                TeaserQualityProbe.peek(url)
            )
            ProbeResultCache.flushForTest()

            // Process death, then init over the same file.
            TeaserQualityProbe.clearCacheForTest()
            ProbeResultCache.initWithFile(file)
            runBlocking { ProbeResultCache.awaitLoaded() }

            assertEquals(
                VideoDimensions(1280, 536),
                TeaserQualityProbe.peek(url)
            )
            // Scheme/host case is the same file; a changed
            // path or signed query is a different link and
            // must not reuse the stale frame size.
            assertEquals(
                VideoDimensions(1280, 536),
                TeaserQualityProbe.peek(
                    "HTTPS://CDN.Example.COM/teaser.mp4?token=abc"
                )
            )
            assertNull(
                TeaserQualityProbe.peek(
                    "https://cdn.example.com/teaser.mp4?token=xyz"
                )
            )
            assertNull(
                TeaserQualityProbe.peek(
                    "https://cdn.example.com/other.mp4?token=abc"
                )
            )
        } finally {
            file.delete()
        }
    }
}
