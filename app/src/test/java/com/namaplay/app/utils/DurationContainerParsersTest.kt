package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Real durations for containers with no single header
 * field the original probe read: ASF/WMV, FLV metadata,
 * TS/M2TS/MPG timestamp spans, DASH, HLS master variants,
 * MKV SeekHead/tail-tag recovery, and MP4 `moov`
 * location. Synthetic bytes only; anything doubtful must
 * yield null, never a guess.
 */
class DurationContainerParsersTest {

    // ---- ASF / WMV ----

    private fun u64le(value: Long): ByteArray =
        ByteArray(8) { i -> (value shr (8 * i)).toByte() }

    private fun asfBytes(
        playSeconds: Long,
        prerollMs: Long
    ): ByteArray {
        val headerGuid = byteArrayOf(
            0x30, 0x26, 0xB2.toByte(), 0x75, 0x8E.toByte(), 0x66,
            0xCF.toByte(), 0x11, 0xA6.toByte(), 0xD9.toByte(),
            0x00, 0xAA.toByte(), 0x00, 0x62, 0xCE.toByte(), 0x6C
        )
        val filePropertiesGuid = byteArrayOf(
            0xA1.toByte(), 0xDC.toByte(), 0xAB.toByte(),
            0x8C.toByte(), 0x47, 0xA9.toByte(), 0xCF.toByte(),
            0x11, 0x8E.toByte(), 0xE4.toByte(), 0x00,
            0xC0.toByte(), 0x0C, 0x20, 0x53, 0x65
        )
        // Content: file id, file size, creation, packets,
        // play duration (100 ns, includes preroll), send
        // duration, preroll (ms), flags, packet sizes, bitrate.
        val content = ByteArray(16) + u64le(1_000_000) +
            u64le(0) + u64le(100) +
            u64le((playSeconds * 1000 + prerollMs) * 10_000) +
            u64le(0) + u64le(prerollMs) + ByteArray(20)
        val fileProperties = filePropertiesGuid +
            u64le((24 + content.size).toLong()) + content
        val headerSize = 30 + fileProperties.size
        return headerGuid + u64le(headerSize.toLong()) +
            byteArrayOf(1, 0, 0, 0, 1, 2) + fileProperties
    }

    @Test
    fun asfDurationIsPlayMinusPreroll() {
        assertEquals(
            42L * 60_000L,
            parseContainerDurationMs(
                asfBytes(playSeconds = 42 * 60, prerollMs = 3_000)
            )
        )
        assertNull(parseAsfDurationMs(ByteArray(64)))
        // Play Duration zero, Send Duration stated: the
        // send value (also including preroll) answers.
        val sendOnly = asfBytes(
            playSeconds = 42 * 60, prerollMs = 3_000
        )
        // File Properties content starts at 30 + 24; play
        // at +40, send at +48 within the content.
        u64le(0).copyInto(sendOnly, 54 + 40)
        u64le((42L * 60 * 1000 + 3_000) * 10_000)
            .copyInto(sendOnly, 54 + 48)
        assertEquals(
            42L * 60_000L, parseAsfDurationMs(sendOnly)
        )
    }

    // ---- FLV ----

    @Test
    fun flvDurationFromOnMetaData() {
        val seconds = 42.0 * 60
        var bits = java.lang.Double.doubleToLongBits(seconds)
        val doubleBytes = ByteArray(8)
        for (i in 7 downTo 0) {
            doubleBytes[i] = (bits and 0xFF).toByte()
            bits = bits shr 8
        }
        val flv = byteArrayOf(
            'F'.code.toByte(), 'L'.code.toByte(),
            'V'.code.toByte(), 1, 5, 0, 0, 0, 9
        ) + byteArrayOf(0, 0, 0, 0) +
            byteArrayOf(2, 0, 10) +
            "onMetaData".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(8, 0, 0, 0, 1, 0, 8) +
            "duration".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0) + doubleBytes
        assertEquals(42L * 60_000L, parseContainerDurationMs(flv))
        // The bare word without AMF0 framing is not a value.
        val unframed = flv.copyOf().also {
            val at = String(it, Charsets.US_ASCII)
                .indexOf("duration")
            it[at - 1] = 7
        }
        assertNull(parseFlvDurationMs(unframed))
    }

    // ---- TS / M2TS / MPG timestamp span ----

    private fun tsPacket(pid: Int, pcrBase: Long): ByteArray {
        val packet = ByteArray(188) { 0xFF.toByte() }
        packet[0] = 0x47
        packet[1] = ((pid shr 8) and 0x1F).toByte()
        packet[2] = (pid and 0xFF).toByte()
        packet[3] = 0x30 // adaptation field + payload
        packet[4] = 7 // adaptation length: flags + PCR
        packet[5] = 0x10 // PCR flag, no discontinuity
        packet[6] = (pcrBase shr 25).toByte()
        packet[7] = (pcrBase shr 17).toByte()
        packet[8] = (pcrBase shr 9).toByte()
        packet[9] = (pcrBase shr 1).toByte()
        packet[10] = (((pcrBase and 1) shl 7) or 0x7E).toByte()
        packet[11] = 0
        return packet
    }

    @Test
    fun tsDurationIsHeadToTailPcrSpan() {
        val start = 90_000L * 10
        val head = tsPacket(0x100, start) +
            tsPacket(0x100, start + 90_000) +
            tsPacket(0x100, start + 180_000)
        // Tail window starts mid-packet, as a Range tail does.
        val end = start + 90_000L * 42 * 60
        val tail = ByteArray(100) { 0x55 } +
            tsPacket(0x100, end - 90_000) +
            tsPacket(0x100, end) +
            tsPacket(0x100, end)
        assertEquals(
            42L * 60_000L,
            parseTimestampSpanDurationMs(head, tail)
        )
    }

    @Test
    fun m2tsDurationIsHeadToTailPcrSpan() {
        val start = 90_000L * 5
        fun m2ts(pcr: Long) = ByteArray(4) + tsPacket(0x101, pcr)
        val head = m2ts(start) + m2ts(start + 90_000) +
            m2ts(start + 180_000)
        val end = start + 90_000L * 30 * 60
        val tail = m2ts(end - 90_000) + m2ts(end) + m2ts(end)
        assertEquals(
            30L * 60_000L,
            parseTimestampSpanDurationMs(head, tail)
        )
    }

    private fun pesPacket(pts: Long): ByteArray {
        val packet = ByteArray(64)
        packet[2] = 1
        packet[3] = 0xE0.toByte()
        packet[6] = 0x80.toByte()
        packet[7] = 0x80.toByte() // PTS only
        packet[8] = 5
        packet[9] = (0x20 or ((((pts shr 30) and 7).toInt()) shl 1) or 1)
            .toByte()
        packet[10] = (pts shr 22).toByte()
        packet[11] = ((((pts shr 15) and 0x7F) shl 1) or 1)
            .toByte()
        packet[12] = (pts shr 7).toByte()
        packet[13] = (((pts and 0x7F) shl 1) or 1).toByte()
        return packet
    }

    @Test
    fun mpgDurationIsHeadToTailPtsSpan() {
        val start = 90_000L * 2
        val pack = byteArrayOf(0, 0, 1, 0xBA.toByte()) +
            ByteArray(20)
        val head = pack + pesPacket(start) +
            pesPacket(start + 90_000)
        val end = start + 90_000L * 95 * 60
        val tail = pesPacket(end - 90_000) + pesPacket(end)
        assertEquals(
            95L * 60_000L,
            parseTimestampSpanDurationMs(head, tail)
        )
        // No timestamps in either window: no duration.
        assertNull(
            parseTimestampSpanDurationMs(
                ByteArray(1024), ByteArray(1024)
            )
        )
    }

    // ---- DASH / HLS master ----

    @Test
    fun mpdDurationOnlyForStaticManifest() {
        val static = """
            <?xml version="1.0"?>
            <MPD type="static"
                 mediaPresentationDuration="PT1H42M30S">
            </MPD>
        """.trimIndent().toByteArray()
        assertEquals(
            (102L * 60 + 30) * 1000L,
            parseContainerDurationMs(static)
        )
        val dynamic = static.toString(Charsets.UTF_8)
            .replace("static", "dynamic").toByteArray()
        assertNull(parseMpdDurationMs(dynamic))
        // Single-quoted attributes and a Period duration
        // with no mediaPresentationDuration.
        val period = """
            <MPD type='static'>
              <Period duration='PT42M'/>
            </MPD>
        """.trimIndent().toByteArray()
        assertEquals(
            42L * 60_000L, parseMpdDurationMs(period)
        )
    }

    @Test
    fun hlsMasterVariantIsLowestBandwidthResolved() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2500000
            hi/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000
            lo/index.m3u8?token=abc
        """.trimIndent().toByteArray()
        assertEquals(
            "https://example.com/vod/lo/index.m3u8?token=abc",
            hlsVariantUrl(master, "https://example.com/vod/master.m3u8")
        )
        val media = "#EXTM3U\n#EXTINF:60,\nseg.ts\n#EXT-X-ENDLIST"
            .toByteArray()
        assertNull(
            hlsVariantUrl(media, "https://example.com/vod/x.m3u8")
        )
    }

    // ---- MKV SeekHead / tail recovery ----

    private fun ebmlElement(
        id: ByteArray,
        payload: ByteArray
    ): ByteArray {
        require(payload.size < 127)
        return id + byteArrayOf((0x80 or payload.size).toByte()) +
            payload
    }

    @Test
    fun matroskaSeekHeadNamesInfoPosition() {
        val seekId = ebmlElement(
            byteArrayOf(0x53, 0xAB.toByte()),
            byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66)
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
            byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()),
            ByteArray(0)
        )
        val segment = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0xFF.toByte()
        ) + seekHead
        // Segment payload starts after header (5) + segment
        // header (5); positions are relative to it.
        assertEquals(
            10L + 12_345L,
            matroskaInfoSeekPosition(header + segment)
        )
    }

    @Test
    fun matroskaInfoWindowAndDurationTagInTail() {
        val scale = ebmlElement(
            byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()),
            byteArrayOf(0x0F, 0x42, 0x40)
        )
        val units = 42.0 * 60 * 1000.0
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
        val tail = ByteArray(500) { 0x55 } + info
        assertEquals(
            42L * 60_000L,
            parseMatroskaInfoWindowMs(tail)
        )
        val tagged = ByteArray(200) { 0x55 } +
            "DURATION".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0x44, 0x87.toByte(), 0x8B.toByte()) +
            "01:42:00.500".toByteArray(Charsets.US_ASCII)
        assertEquals(
            (102L * 60) * 1000L + 500L,
            parseMatroskaDurationTagMs(tagged)
        )
        assertNull(
            parseMatroskaDurationTagMs(ByteArray(256))
        )
    }

    // ---- MP4 moov location ----

    private fun u32be(value: Long): ByteArray = byteArrayOf(
        (value shr 24).toByte(), (value shr 16).toByte(),
        (value shr 8).toByte(), value.toByte()
    )

    @Test
    fun mp4MoovLocationWalksBoxHeaders() {
        val ftyp = u32be(16) +
            "ftyp".toByteArray(Charsets.US_ASCII) +
            "isom".toByteArray(Charsets.US_ASCII) + u32be(512)
        val free = u32be(100) +
            "free".toByteArray(Charsets.US_ASCII) + ByteArray(92)
        val moovHeader = u32be(5000) +
            "moov".toByteArray(Charsets.US_ASCII)
        assertEquals(
            (16L + 100L) to 5000L,
            mp4MoovLocation(ftyp + free + moovHeader, 1_000_000L)
        )
        // Non-faststart: mdat runs past the head window.
        // The next box's type is unseen, but its offset is
        // known exactly by arithmetic — that candidate is
        // moov in the common layout, and one bounded window
        // there lands on mvhd even when moov is larger
        // than a tail window.
        val mdat = u32be(1) +
            "mdat".toByteArray(Charsets.US_ASCII) +
            u32be(0) + u32be(400_000_000)
        assertEquals(
            (16L + 400_000_000L) to 84L,
            mp4MoovLocation(ftyp + mdat, 400_000_100L)
        )
    }

    // ---- OGV / OGG / Opus granule position ----

    private fun oggPage(
        serial: Long,
        granule: Long,
        payload: ByteArray
    ): ByteArray {
        require(payload.size < 255)
        val header = ByteArray(27)
        "OggS".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        for (i in 0..7) {
            header[6 + i] = (granule shr (8 * i)).toByte()
        }
        for (i in 0..3) {
            header[14 + i] = (serial shr (8 * i)).toByte()
        }
        header[26] = 1
        return header + byteArrayOf(payload.size.toByte()) + payload
    }

    @Test
    fun oggVorbisDurationIsLastGranuleOverRate() {
        // Vorbis identification header: packet type, name,
        // version, channels, sample rate at +12.
        val id = ByteArray(30)
        id[0] = 1
        "vorbis".toByteArray(Charsets.US_ASCII).copyInto(id, 1)
        id[11] = 2 // channels
        val rate = 44_100L
        for (i in 0..3) {
            id[12 + i] = (rate shr (8 * i)).toByte()
        }
        val head = oggPage(serial = 7, granule = 0, payload = id)
        val tail = ByteArray(300) { 0x55 } + oggPage(
            serial = 7,
            granule = rate * 42 * 60,
            payload = ByteArray(10)
        )
        assertEquals(
            42L * 60_000L, parseOggDurationMs(head, tail)
        )
        // A tail page of an unknown stream is not evidence.
        val foreignTail = oggPage(
            serial = 9,
            granule = rate * 42 * 60,
            payload = ByteArray(10)
        )
        assertNull(parseOggDurationMs(head, foreignTail))
    }

    @Test
    fun opusDurationIsGranuleMinusPreSkipAt48k() {
        val id = ByteArray(19)
        "OpusHead".toByteArray(Charsets.US_ASCII).copyInto(id, 0)
        id[10] = 0x38 // pre-skip 312, little-endian
        id[11] = 0x01
        val head = oggPage(serial = 3, granule = 0, payload = id)
        val tail = oggPage(
            serial = 3,
            granule = 312L + 48_000L * 42 * 60,
            payload = ByteArray(10)
        )
        assertEquals(
            42L * 60_000L, parseOggDurationMs(head, tail)
        )
    }

    // ---- AVI stream header fallback ----

    @Test
    fun aviDurationFromStreamHeaderWhenAvihIsZero() {
        val bytes = ByteArray(256)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(bytes, 0)
        "AVI ".toByteArray(Charsets.US_ASCII).copyInto(bytes, 8)
        fun u32leAt(value: Long, at: Int) {
            for (i in 0..3) {
                bytes[at + i] = (value shr (8 * i)).toByte()
            }
        }
        // avih with zero frame count (OpenDML first chunk).
        "avih".toByteArray(Charsets.US_ASCII).copyInto(bytes, 12)
        u32leAt(56, 16)
        u32leAt(40_000, 20)
        u32leAt(0, 36)
        // strh: vids, scale 1, rate 25, length = frames.
        val strhAt = 100
        "strh".toByteArray(Charsets.US_ASCII)
            .copyInto(bytes, strhAt)
        u32leAt(56, strhAt + 4)
        val content = strhAt + 8
        "vids".toByteArray(Charsets.US_ASCII)
            .copyInto(bytes, content)
        u32leAt(1, content + 20) // scale
        u32leAt(25, content + 24) // rate
        u32leAt(42L * 60 * 25, content + 32) // length
        assertEquals(
            42L * 60_000L, parseAviDurationMs(bytes)
        )
    }
}
