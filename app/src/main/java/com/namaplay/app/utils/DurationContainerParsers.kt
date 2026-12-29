package com.namaplay.app.utils

import java.net.URI

/**
 * Extra real-duration parsers for [EpisodeDurationProbe],
 * for containers whose duration is not a single header
 * field the original probe read (MP4 `mvhd`, MKV Info,
 * AVI `avih`, HLS #EXTINF):
 *
 * - WMV/ASF: File Properties play duration minus preroll.
 * - FLV: the `onMetaData` duration value, when present.
 * - TS/M2TS and MPG (MPEG program stream): no duration
 *   field exists at all, so the duration is the span
 *   between the first timestamp in a bounded head window
 *   and the last timestamp in a bounded tail window
 *   (PCR for TS, PES PTS as fallback / for MPG). Both
 *   timestamps come from the file itself; nothing is
 *   estimated from bitrate or size.
 * - DASH (.mpd): `mediaPresentationDuration`, static
 *   manifests only.
 * - HLS master playlists: the lowest-bandwidth variant
 *   playlist URL, whose own #EXTINF sum is the duration.
 * - MKV whose Info element sits past the head window
 *   (SeekHead-guided position) or whose Info carries no
 *   Duration (the muxer's DURATION tag, usually in the
 *   tail, or an Info element found in the tail window).
 * - MP4 whose `moov` box sits past the head window: the
 *   top-level box walk names the exact offset of the box
 *   after a head-spanning `mdat` arithmetically (the usual
 *   non-faststart layout), so one bounded window there
 *   replaces guessing that the last
 *   [EpisodeDurationProbe.TAIL_BYTES] contain `moov` — a
 *   `moov` larger than the tail window put its `mvhd`
 *   before that window and the duration was lost although
 *   the exact size, from HEAD, showed fine.
 * - OGV/OGG/Opus: the last Ogg page's granule position
 *   for a stream whose rate the head window names
 *   (Vorbis sample rate, Opus 48 kHz minus pre-skip).
 *
 * Every parser validates its magic/structure and the same
 * sane bounds as the original probe; anything doubtful
 * returns null and the row shows no duration.
 */

/** Sane bounds shared with the original parsers. */
internal fun saneProbedSeconds(seconds: Double): Long? {
    // One second, not twenty: a teaser is legitimately
    // shorter than twenty seconds (a 21.8 MB MP4 teaser
    // showed its exact size and no duration), and every
    // parser here validates its structure before a value
    // reaches this bound, so the old floor only discarded
    // real short runtimes.
    if (!seconds.isFinite() || seconds < 1.0 ||
        seconds > 12.0 * 3600.0
    ) return null
    return (seconds * 1000.0).toLong()
}

// --- ASF / WMV ---

private val ASF_HEADER_GUID = byteArrayOf(
    0x30, 0x26, 0xB2.toByte(), 0x75, 0x8E.toByte(), 0x66,
    0xCF.toByte(), 0x11, 0xA6.toByte(), 0xD9.toByte(),
    0x00, 0xAA.toByte(), 0x00, 0x62, 0xCE.toByte(), 0x6C
)
private val ASF_FILE_PROPERTIES_GUID = byteArrayOf(
    0xA1.toByte(), 0xDC.toByte(), 0xAB.toByte(), 0x8C.toByte(),
    0x47, 0xA9.toByte(), 0xCF.toByte(), 0x11, 0x8E.toByte(),
    0xE4.toByte(), 0x00, 0xC0.toByte(), 0x0C, 0x20, 0x53, 0x65
)

internal fun isAsf(bytes: ByteArray): Boolean =
    bytes.size >= ASF_HEADER_GUID.size &&
        ASF_HEADER_GUID.indices.all { bytes[it] == ASF_HEADER_GUID[it] }

private fun u64le(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 8 > bytes.size) return null
    var value = 0L
    for (i in 7 downTo 0) {
        value = (value shl 8) or (bytes[offset + i].toLong() and 0xFF)
    }
    return value
}

/**
 * ASF duration: Header Object > File Properties Object.
 * Play Duration is in 100 ns units and includes the
 * preroll, so the real runtime is play minus preroll.
 */
internal fun parseAsfDurationMs(bytes: ByteArray): Long? {
    if (!isAsf(bytes)) return null
    // Header object: GUID, size, sub-object count, reserved.
    val headerSize = u64le(bytes, 16) ?: return null
    if (headerSize < 30) return null
    val headerEnd = minOf(bytes.size.toLong(), headerSize).toInt()
    var offset = 30
    while (offset + 24 <= headerEnd) {
        val objectSize = u64le(bytes, offset + 16) ?: return null
        if (objectSize < 24) return null
        val isFileProperties = ASF_FILE_PROPERTIES_GUID.indices.all {
            bytes[offset + it] == ASF_FILE_PROPERTIES_GUID[it]
        }
        if (isFileProperties) {
            // Content: file id 16, file size 8, creation 8,
            // data packets 8, play duration 8, send
            // duration 8, preroll 8 (milliseconds).
            val content = offset + 24
            val play100ns = u64le(bytes, content + 40) ?: return null
            val send100ns = u64le(bytes, content + 48) ?: return null
            val prerollMs = u64le(bytes, content + 56) ?: return null
            // Some muxers leave Play Duration zero and state
            // only Send Duration; both include the preroll.
            val stated100ns =
                if (play100ns > 0) play100ns else send100ns
            if (stated100ns <= 0) return null
            val seconds = stated100ns / 10_000_000.0 -
                prerollMs.coerceAtMost(60_000L) / 1000.0
            return saneProbedSeconds(seconds)
        }
        val next = offset + objectSize
        if (next <= offset || next > headerEnd) return null
        offset = next.toInt()
    }
    return null
}

// --- FLV ---

internal fun isFlv(bytes: ByteArray): Boolean =
    bytes.size >= 9 &&
        bytes[0] == 'F'.code.toByte() &&
        bytes[1] == 'L'.code.toByte() &&
        bytes[2] == 'V'.code.toByte() &&
        bytes[3].toInt() == 1

/**
 * FLV duration from the script-data metadata: an AMF0
 * `duration` key (2-byte key length, key, 0x00 number
 * type, 8-byte big-endian double, in seconds). Only a
 * key with that exact framing counts, so the word
 * "duration" inside other metadata or media data does
 * not. Files muxed without metadata return null.
 */
internal fun parseFlvDurationMs(bytes: ByteArray): Long? {
    if (!isFlv(bytes)) return null
    val key = "duration".toByteArray(Charsets.US_ASCII)
    var from = 0
    while (true) {
        val at = indexOfBytes(bytes, key, from)
        if (at < 0) return null
        from = at + key.size
        // AMF0 framing: 0x00 0x08 <key> 0x00 <double>.
        if (at < 2 || bytes[at - 2].toInt() != 0 ||
            bytes[at - 1].toInt() != key.size
        ) continue
        val typeAt = at + key.size
        if (typeAt + 9 > bytes.size ||
            bytes[typeAt].toInt() != 0
        ) continue
        var bits = 0L
        for (i in 0 until 8) {
            bits = (bits shl 8) or
                (bytes[typeAt + 1 + i].toLong() and 0xFF)
        }
        val seconds = java.lang.Double.longBitsToDouble(bits)
        saneProbedSeconds(seconds)?.let { return it }
    }
}

private fun indexOfBytes(
    bytes: ByteArray,
    needle: ByteArray,
    from: Int
): Int {
    var i = maxOf(0, from)
    while (i + needle.size <= bytes.size) {
        var matched = true
        for (j in needle.indices) {
            if (bytes[i + j] != needle[j]) {
                matched = false
                break
            }
        }
        if (matched) return i
        i++
    }
    return -1
}

// --- TS / M2TS / MPG timestamp span ---

private const val TIMESTAMP_MODULUS = 1L shl 33 // 90 kHz, 33 bits

/** Packet size and sync offset of a TS window, or null. */
internal fun tsPacketLayout(bytes: ByteArray): Pair<Int, Int>? {
    for ((packetSize, syncOffset) in listOf(188 to 0, 192 to 4)) {
        var syncs = 0
        var packets = 0
        var at = syncOffset
        while (at < bytes.size) {
            packets++
            if (bytes[at] == 0x47.toByte()) syncs++
            at += packetSize
        }
        // A tail window starts mid-packet: its first sync
        // can be anywhere, so also accept a layout whose
        // syncs line up from some offset in the first
        // packet. The caller passes windows re-aligned by
        // [alignTsWindow] for that case.
        if (packets >= 3 && syncs == packets) {
            return packetSize to syncOffset
        }
    }
    return null
}

/**
 * [bytes] from its first TS sync byte onward, so a tail
 * window that starts mid-packet can be walked. Null when
 * no sync pattern (0x47 every 188 or 192 bytes, at least
 * three in a row) exists near the start.
 */
internal fun alignTsWindow(bytes: ByteArray): ByteArray? {
    for (packetSize in listOf(188, 192)) {
        val syncOffset = if (packetSize == 192) 4 else 0
        val limit = minOf(bytes.size, packetSize)
        for (start in 0 until limit) {
            val first = start + syncOffset
            if (first + 2 * packetSize >= bytes.size) break
            if (bytes[first] == 0x47.toByte() &&
                bytes[first + packetSize] == 0x47.toByte() &&
                bytes[first + 2 * packetSize] == 0x47.toByte()
            ) {
                return bytes.copyOfRange(start, bytes.size)
            }
        }
    }
    return null
}

internal fun isTsWindow(bytes: ByteArray): Boolean =
    tsPacketLayout(bytes) != null

/**
 * PCR (90 kHz base) per PID in a TS window: the first
 * value per PID, or the last when [last] is true, with
 * packet counts so a PID present in both windows can be
 * chosen by evidence. Discontinuity-flagged PCRs are
 * skipped — their clock jumped.
 */
internal fun tsPcrByPid(
    bytes: ByteArray,
    last: Boolean
): Map<Int, Pair<Long, Int>> {
    val aligned = alignTsWindow(bytes) ?: return emptyMap()
    val (packetSize, syncOffset) = tsPacketLayout(aligned)
        ?: return emptyMap()
    val result = mutableMapOf<Int, Pair<Long, Int>>()
    var at = 0
    while (at + syncOffset + 4 <= aligned.size) {
        val p = at + syncOffset
        if (aligned[p] != 0x47.toByte()) break
        val pid = ((aligned[p + 1].toInt() and 0x1F) shl 8) or
            (aligned[p + 2].toInt() and 0xFF)
        val adaptationControl =
            (aligned[p + 3].toInt() shr 4) and 0x3
        if (adaptationControl == 2 || adaptationControl == 3) {
            val adaptationLength =
                aligned[p + 4].toInt() and 0xFF
            if (adaptationLength >= 7 &&
                p + 12 <= aligned.size
            ) {
                val flags = aligned[p + 5].toInt() and 0xFF
                if (flags and 0x10 != 0 && flags and 0x80 == 0) {
                    val b = p + 6
                    val base =
                        ((aligned[b].toLong() and 0xFF) shl 25) or
                            ((aligned[b + 1].toLong() and 0xFF) shl 17) or
                            ((aligned[b + 2].toLong() and 0xFF) shl 9) or
                            ((aligned[b + 3].toLong() and 0xFF) shl 1) or
                            ((aligned[b + 4].toLong() and 0xFF) shr 7)
                    val previous = result[pid]
                    result[pid] = if (previous == null) {
                        base to 1
                    } else {
                        (if (last) base else previous.first) to
                            previous.second + 1
                    }
                }
            }
        }
        at += packetSize
    }
    return result
}

/**
 * PES PTS values (90 kHz) in window order, validated by
 * the PES header flag/marker bits so a start-code pattern
 * inside compressed payload rarely counts. Used for MPG
 * program streams and as a TS fallback when no PCR PID
 * spans both windows.
 */
internal fun pesPtsValues(bytes: ByteArray): List<Long> {
    val values = mutableListOf<Long>()
    var i = 0
    while (i + 14 <= bytes.size) {
        if (bytes[i].toInt() != 0 || bytes[i + 1].toInt() != 0 ||
            bytes[i + 2].toInt() != 1
        ) {
            i++
            continue
        }
        val streamId = bytes[i + 3].toInt() and 0xFF
        val isPes = streamId in 0xC0..0xDF ||
            streamId in 0xE0..0xEF || streamId == 0xBD
        if (!isPes ||
            bytes[i + 6].toInt() and 0xC0 != 0x80
        ) {
            i++
            continue
        }
        val ptsDtsFlag = (bytes[i + 7].toInt() shr 6) and 0x3
        if (ptsDtsFlag != 2 && ptsDtsFlag != 3) {
            i++
            continue
        }
        val b = i + 9
        if (bytes[b].toInt() and 1 == 0 ||
            bytes[b + 2].toInt() and 1 == 0 ||
            bytes[b + 4].toInt() and 1 == 0
        ) {
            i++
            continue
        }
        val pts = (((bytes[b].toLong() shr 1) and 0x7) shl 30) or
            ((bytes[b + 1].toLong() and 0xFF) shl 22) or
            (((bytes[b + 2].toLong() shr 1) and 0x7F) shl 15) or
            ((bytes[b + 3].toLong() and 0xFF) shl 7) or
            ((bytes[b + 4].toLong() shr 1) and 0x7F)
        values += pts
        i += 14
    }
    return values
}

private fun timestampSpanMs(first: Long, last: Long): Long? {
    val diff = Math.floorMod(last - first, TIMESTAMP_MODULUS)
    // A span over the sane bound is a wrap/discontinuity
    // artefact, not a duration.
    return saneProbedSeconds(diff / 90_000.0)
}

/**
 * Duration of a TS/M2TS/MPG file from its head and tail
 * windows: PCR span on a PID present in both windows
 * (the best-evidenced one), else PES PTS span using the
 * earliest of the head's first values and the latest of
 * the tail's last values (audio/video interleave and
 * B-frame reorder move individual PTS by well under a
 * second, far below display rounding).
 */
internal fun parseTimestampSpanDurationMs(
    head: ByteArray,
    tail: ByteArray
): Long? {
    val headPcr = tsPcrByPid(head, last = false)
    val tailPcr = tsPcrByPid(tail, last = true)
    val common = headPcr.keys intersect tailPcr.keys
    if (common.isNotEmpty()) {
        val pid = common.maxByOrNull {
            minOf(headPcr.getValue(it).second,
                tailPcr.getValue(it).second)
        }
        if (pid != null) {
            timestampSpanMs(
                headPcr.getValue(pid).first,
                tailPcr.getValue(pid).first
            )?.let { return it }
        }
    }
    val headPts = pesPtsValues(head)
    val tailPts = pesPtsValues(tail)
    if (headPts.isEmpty() || tailPts.isEmpty()) return null
    val first = headPts.take(10).minOrNull() ?: return null
    val last = tailPts.takeLast(10).maxOrNull() ?: return null
    return timestampSpanMs(first, last)
}

/** True for an MPEG program-stream window (pack/system/PES). */
internal fun isMpegPsWindow(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    // Pack header 00 00 01 BA, or a PES start near the
    // front. A lone start code deep in random data is not
    // evidence, so only the first bytes count here; the
    // PTS validation does the rest.
    return bytes[0].toInt() == 0 && bytes[1].toInt() == 0 &&
        bytes[2].toInt() == 1 &&
        (bytes[3].toInt() and 0xFF) in
        listOf(0xBA, 0xBB, 0xBD) + (0xC0..0xEF).toList()
}

// --- DASH MPD ---

internal fun isMpd(bytes: ByteArray): Boolean {
    val text = bytes.toString(Charsets.UTF_8).trimStart()
    return text.startsWith("<MPD") ||
        (text.startsWith("<?xml") && text.contains("<MPD"))
}

/**
 * Static DASH manifest duration from
 * `mediaPresentationDuration` (ISO-8601). A dynamic
 * (live) manifest's value is a window, not a duration.
 */
internal fun parseMpdDurationMs(bytes: ByteArray): Long? {
    if (!isMpd(bytes)) return null
    val text = bytes.toString(Charsets.UTF_8)
    if (Regex("""type\s*=\s*["']dynamic["']""")
            .containsMatchIn(text)
    ) {
        return null
    }
    // mediaPresentationDuration first; a static manifest
    // that omits it usually states the Period duration.
    val value = Regex(
        """mediaPresentationDuration\s*=\s*["']([^"']+)["']"""
    ).find(text)?.groupValues?.get(1) ?: Regex(
        """<Period\b[^>]*\bduration\s*=\s*["']([^"']+)["']"""
    ).find(text)?.groupValues?.get(1) ?: return null
    val match = Regex(
        """^P(?:(\d+(?:\.\d+)?)W)?(?:(\d+(?:\.\d+)?)D)?""" +
            """(?:T(?:(\d+(?:\.\d+)?)H)?""" +
            """(?:(\d+(?:\.\d+)?)M)?""" +
            """(?:(\d+(?:\.\d+)?)S)?)?$"""
    ).matchEntire(value.trim()) ?: return null
    val weeks = match.groupValues[1].toDoubleOrNull() ?: 0.0
    val days = match.groupValues[2].toDoubleOrNull() ?: 0.0
    val hours = match.groupValues[3].toDoubleOrNull() ?: 0.0
    val minutes = match.groupValues[4].toDoubleOrNull() ?: 0.0
    val seconds = match.groupValues[5].toDoubleOrNull() ?: 0.0
    return saneProbedSeconds(
        weeks * 604_800.0 + days * 86_400.0 + hours * 3600.0 +
            minutes * 60.0 + seconds
    )
}

// --- HLS master variant ---

/**
 * The variant playlist to probe for a master playlist:
 * the lowest declared BANDWIDTH (its #EXTINF sum is the
 * same duration and the playlist itself is smallest to
 * fetch), resolved against [baseUrl]. Null when [bytes]
 * is not a master playlist.
 */
internal fun hlsVariantUrl(bytes: ByteArray, baseUrl: String): String? {
    val text = bytes.toString(Charsets.UTF_8)
    if (!text.trimStart().startsWith("#EXTM3U")) return null
    var bestUrl: String? = null
    var bestBandwidth = Long.MAX_VALUE
    var pendingBandwidth: Long? = null
    for (line in text.lineSequence()) {
        val trimmed = line.trim()
        when {
            trimmed.startsWith("#EXT-X-STREAM-INF:") -> {
                pendingBandwidth = Regex("""BANDWIDTH=(\d+)""")
                    .find(trimmed)?.groupValues?.get(1)
                    ?.toLongOrNull() ?: Long.MAX_VALUE
            }
            trimmed.isNotEmpty() && !trimmed.startsWith("#") -> {
                val bandwidth = pendingBandwidth
                if (bandwidth != null &&
                    bandwidth < bestBandwidth
                ) {
                    bestBandwidth = bandwidth
                    bestUrl = trimmed
                }
                pendingBandwidth = null
            }
        }
    }
    val variant = bestUrl ?: return null
    return try {
        URI(baseUrl).resolve(variant).toString()
    } catch (e: Exception) {
        null
    }
}

// --- MKV SeekHead / tail Info / DURATION tag ---

/** One EBML element header: id, size (null = unknown), payload offset. */
internal class EbmlHeader(
    val id: Long,
    val size: Long?,
    val payload: Int
)

internal fun ebmlHeaderAt(bytes: ByteArray, offset: Int): EbmlHeader? {
    fun vint(at: Int, keepMarker: Boolean): Pair<Long, Int>? {
        if (at >= bytes.size) return null
        val first = bytes[at].toInt() and 0xFF
        if (first == 0) return null
        var length = 1
        var mask = 0x80
        while (length <= 8 && first and mask == 0) {
            length++
            mask = mask shr 1
        }
        if (length > 8 || at + length > bytes.size) return null
        var value = if (keepMarker) {
            first.toLong()
        } else {
            (first and (mask - 1)).toLong()
        }
        for (i in 1 until length) {
            value = (value shl 8) or (bytes[at + i].toLong() and 0xFF)
        }
        return value to length
    }
    val (id, idLength) = vint(offset, keepMarker = true) ?: return null
    val (size, sizeLength) = vint(offset + idLength, false)
        ?: return null
    val unknown = size == (1L shl (7 * sizeLength)) - 1
    return EbmlHeader(
        id,
        if (unknown) null else size,
        offset + idLength + sizeLength
    )
}

private const val EBML_SEGMENT_ID = 0x18538067L
private const val EBML_SEEK_HEAD_ID = 0x114D9B74L
private const val EBML_SEEK_ID = 0x4DBBL
private const val EBML_SEEK_ID_ID = 0x53ABL
private const val EBML_SEEK_POSITION_ID = 0x53ACL
private const val EBML_INFO_ID = 0x1549A966L
private const val EBML_CLUSTER_ID = 0x1F43B675L

private val EBML_INFO_ID_BYTES =
    byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66)
private val EBML_TRACKS_ID_BYTES =
    byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B)

/**
 * Absolute file offset of the MKV Info element named by
 * the SeekHead in [bytes] (a head window), or null when
 * there is no usable SeekHead entry. Seek positions are
 * relative to the Segment element's payload start.
 */
internal fun matroskaInfoSeekPosition(bytes: ByteArray): Long? =
    matroskaSeekPosition(bytes, EBML_INFO_ID_BYTES)

/**
 * Absolute file offset of the MKV Tracks element named by
 * the SeekHead in [bytes] (a head window), or null — the
 * teaser-quality probe's route to PixelWidth/PixelHeight
 * when Tracks sits past the head window.
 */
internal fun matroskaTracksSeekPosition(bytes: ByteArray): Long? =
    matroskaSeekPosition(bytes, EBML_TRACKS_ID_BYTES)

private fun matroskaSeekPosition(
    bytes: ByteArray,
    targetIdBytes: ByteArray
): Long? {
    if (!isEbml(bytes)) return null
    var offset = 0
    var segmentPayload: Long? = null
    while (offset < bytes.size) {
        val header = ebmlHeaderAt(bytes, offset) ?: return null
        when (header.id) {
            EBML_SEGMENT_ID -> {
                segmentPayload = header.payload.toLong()
                offset = header.payload
            }
            EBML_SEEK_HEAD_ID -> {
                val segmentStart = segmentPayload ?: return null
                val size = header.size ?: return null
                val end = minOf(
                    bytes.size.toLong(), header.payload + size
                ).toInt()
                return seekHeadPosition(
                    bytes, header.payload, end, targetIdBytes
                )?.plus(segmentStart)
            }
            // Info may precede the SeekHead; skip it by size
            // (the else branch) and keep looking. A Cluster
            // first means no SeekHead is coming.
            EBML_CLUSTER_ID -> return null
            else -> {
                val size = header.size ?: return null
                val next = header.payload + size
                if (next <= offset || next > bytes.size) return null
                offset = next.toInt()
            }
        }
    }
    return null
}

private fun seekHeadPosition(
    bytes: ByteArray,
    start: Int,
    end: Int,
    targetIdBytes: ByteArray
): Long? {
    var offset = start
    while (offset < end) {
        val seek = ebmlHeaderAt(bytes, offset) ?: return null
        val seekSize = seek.size ?: return null
        val seekEnd = seek.payload + seekSize
        if (seekEnd <= offset || seekEnd > end) return null
        if (seek.id == EBML_SEEK_ID) {
            var child = seek.payload
            var isTarget = false
            var position: Long? = null
            while (child < seekEnd) {
                val entry = ebmlHeaderAt(bytes, child) ?: break
                val entrySize = entry.size ?: break
                val entryEnd = entry.payload + entrySize
                if (entryEnd <= child || entryEnd > seekEnd) break
                when (entry.id) {
                    EBML_SEEK_ID_ID -> {
                        // The stored element ID bytes.
                        isTarget =
                            entrySize == targetIdBytes.size.toLong() &&
                                targetIdBytes.indices.all { i ->
                                    bytes[entry.payload + i] ==
                                        targetIdBytes[i]
                                }
                    }
                    EBML_SEEK_POSITION_ID -> {
                        var value = 0L
                        for (i in 0 until entrySize.toInt()) {
                            value = (value shl 8) or
                                (bytes[entry.payload + i]
                                    .toLong() and 0xFF)
                        }
                        position = value
                    }
                }
                child = entryEnd.toInt()
            }
            if (isTarget) return position
        }
        offset = seekEnd.toInt()
    }
    return null
}

/**
 * MKV duration from an Info element found anywhere in
 * [bytes] (a SeekHead-guided window or a tail window):
 * the element ID bytes must head a well-formed Info whose
 * TimestampScale/Duration children fit inside it.
 */
internal fun parseMatroskaInfoWindowMs(bytes: ByteArray): Long? {
    val idBytes = byteArrayOf(
        0x15, 0x49, 0xA9.toByte(), 0x66
    )
    var from = 0
    while (true) {
        val at = indexOfBytes(bytes, idBytes, from)
        if (at < 0) return null
        from = at + idBytes.size
        val info = ebmlHeaderAt(bytes, at) ?: continue
        if (info.id != EBML_INFO_ID) continue
        val infoSize = info.size ?: continue
        val infoEnd = info.payload + infoSize
        if (infoEnd <= at || infoEnd > bytes.size) continue
        var timestampScale = 1_000_000L
        var durationUnits: Double? = null
        var offset = info.payload
        var wellFormed = true
        while (offset < infoEnd) {
            val child = ebmlHeaderAt(bytes, offset)
            if (child == null || child.size == null) {
                wellFormed = false
                break
            }
            val childEnd = child.payload + child.size
            if (childEnd <= offset || childEnd > infoEnd) {
                wellFormed = false
                break
            }
            when (child.id) {
                0x2AD7B1L -> {
                    var value = 0L
                    for (i in 0 until child.size.toInt()) {
                        value = (value shl 8) or
                            (bytes[child.payload + i]
                                .toLong() and 0xFF)
                    }
                    if (value > 0) timestampScale = value
                }
                0x4489L -> {
                    durationUnits = when (child.size) {
                        4L -> {
                            var bits = 0
                            for (i in 0 until 4) {
                                bits = (bits shl 8) or
                                    (bytes[child.payload + i]
                                        .toInt() and 0xFF)
                            }
                            java.lang.Float.intBitsToFloat(bits)
                                .toDouble()
                        }
                        8L -> {
                            var bits = 0L
                            for (i in 0 until 8) {
                                bits = (bits shl 8) or
                                    (bytes[child.payload + i]
                                        .toLong() and 0xFF)
                            }
                            java.lang.Double.longBitsToDouble(bits)
                        }
                        else -> null
                    }
                }
            }
            offset = childEnd.toInt()
        }
        if (!wellFormed) continue
        val units = durationUnits ?: continue
        saneProbedSeconds(
            units * timestampScale / 1_000_000_000.0
        )?.let { return it }
    }
}

/**
 * MKV duration from the muxer's DURATION tag (mkvmerge
 * writes one per track, in the Tags element usually at
 * the end of the file): the tag name followed shortly by
 * its `HH:MM:SS.mmm` value. The longest sane value wins
 * (the video track's, when audio is shorter).
 */
internal fun parseMatroskaDurationTagMs(bytes: ByteArray): Long? {
    val name = "DURATION".toByteArray(Charsets.US_ASCII)
    val timePattern = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})(?:\.(\d{1,3}))?"""
    )
    var best: Long? = null
    var from = 0
    while (true) {
        val at = indexOfBytes(bytes, name, from)
        if (at < 0) return best
        from = at + name.size
        val windowEnd = minOf(bytes.size, at + name.size + 96)
        val window = bytes.copyOfRange(at + name.size, windowEnd)
            .toString(Charsets.US_ASCII)
        val match = timePattern.find(window) ?: continue
        val hours = match.groupValues[1].toLongOrNull() ?: continue
        val minutes = match.groupValues[2].toLongOrNull() ?: continue
        val seconds = match.groupValues[3].toLongOrNull() ?: continue
        if (minutes >= 60 || seconds >= 60) continue
        val millis = match.groupValues[4]
            .padEnd(3, '0').toLongOrNull() ?: 0
        val totalSeconds = hours * 3600.0 + minutes * 60.0 +
            seconds + millis / 1000.0
        val ms = saneProbedSeconds(totalSeconds) ?: continue
        val currentBest = best
        if (currentBest == null || ms > currentBest) best = ms
    }
}

// --- MP4 moov location ---

/**
 * Offset of the top-level `moov` box, and its size when
 * known, from walking box headers in [head] by their
 * declared sizes. When a box (the usual non-faststart
 * `mdat`) spans past the head window, the walk cannot see
 * the next box's type — but its offset is still known
 * exactly, by arithmetic, and that box is `moov` in the
 * overwhelmingly common layout (or a small `free`/`uuid`
 * with `moov` right behind it, inside the same fetched
 * window). Returning that candidate offset is what lets
 * one bounded window land on `mvhd` even when `moov` is
 * larger than a tail window; the caller validates by
 * parsing, and falls back to the tail when the candidate
 * window carries no duration. Null when the walk itself
 * is impossible (a box extending to EOF, corrupt sizes).
 */
internal fun mp4MoovLocation(
    head: ByteArray,
    totalBytes: Long?
): Pair<Long, Long>? {
    if (!isMp4Family(head)) return null
    var offset = 0L
    while (true) {
        if (offset + 8 > head.size) {
            // The next box starts at or past the head
            // window's end; its offset came from the
            // declared sizes above, so it is exact.
            if (offset <= 0) return null
            if (totalBytes != null && offset >= totalBytes) {
                return null
            }
            val remaining = totalBytes?.minus(offset)
                ?: Long.MAX_VALUE
            return offset to remaining
        }
        val at = offset.toInt()
        val size32 = u32beOrNull(head, at) ?: return null
        val type = head.copyOfRange(at + 4, at + 8)
            .toString(Charsets.US_ASCII)
        val headerSize: Long
        val boxSize: Long
        when (size32) {
            1L -> { // 64-bit largesize follows the type
                boxSize = u64beOrNull(head, at + 8) ?: return null
                headerSize = 16
            }
            0L -> { // box extends to end of file: no moov after it
                return null
            }
            else -> {
                boxSize = size32
                headerSize = 8
            }
        }
        if (boxSize < headerSize) return null
        if (type == "moov") return offset to boxSize
        val next = offset + boxSize
        if (next <= offset) return null
        if (totalBytes != null && next >= totalBytes) return null
        offset = next
    }
}

private fun u32beOrNull(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return ((bytes[offset].toLong() and 0xFF) shl 24) or
        ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
        ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
        (bytes[offset + 3].toLong() and 0xFF)
}

private fun u64beOrNull(bytes: ByteArray, offset: Int): Long? {
    val high = u32beOrNull(bytes, offset) ?: return null
    val low = u32beOrNull(bytes, offset + 4) ?: return null
    if (high > (Long.MAX_VALUE shr 32)) return null
    return (high shl 32) or low
}

// --- OGV / OGG / Opus granule position ---

internal fun isOgg(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
        bytes[0] == 'O'.code.toByte() &&
        bytes[1] == 'g'.code.toByte() &&
        bytes[2] == 'g'.code.toByte() &&
        bytes[3] == 'S'.code.toByte()

private fun u32leAt(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return (bytes[offset].toLong() and 0xFF) or
        ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
        ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
        ((bytes[offset + 3].toLong() and 0xFF) shl 24)
}

/**
 * Ogg duration from the head and tail windows: the head
 * names each stream's codec and rate (Vorbis sample rate
 * from its identification header; Opus is always 48 kHz
 * granules minus the pre-skip), and the tail's last page
 * per stream carries the granule position — samples for
 * Vorbis/Opus — so the duration is granule / rate, read
 * from the file itself. A Theora stream's granule needs
 * its keyframe shift and is not guessed; an OGV's Vorbis
 * stream, when present, answers instead. Pages are
 * validated by their capture pattern, version and segment
 * table fitting the window, so an "OggS" pattern inside
 * compressed payload does not count.
 */
internal fun parseOggDurationMs(
    head: ByteArray,
    tail: ByteArray
): Long? {
    if (!isOgg(head)) return null
    // Stream serial -> (granule rate, pre-skip granules).
    val streams = mutableMapOf<Long, Pair<Long, Long>>()
    var offset = 0
    while (offset + 27 <= head.size) {
        val page = oggPageAt(head, offset) ?: break
        val payload = page.payloadStart
        when {
            startsWithAt(
                head, payload,
                byteArrayOf(1) +
                    "vorbis".toByteArray(Charsets.US_ASCII)
            ) -> {
                val rate = u32leAt(head, payload + 12)
                if (rate != null && rate in 1_000..384_000) {
                    streams[page.serial] = rate to 0L
                }
            }
            startsWithAt(
                head, payload,
                "OpusHead".toByteArray(Charsets.US_ASCII)
            ) -> {
                val preSkip = if (payload + 12 <= head.size) {
                    (head[payload + 10].toLong() and 0xFF) or
                        ((head[payload + 11].toLong() and 0xFF) shl 8)
                } else 0L
                streams[page.serial] = 48_000L to preSkip
            }
        }
        if (page.end <= offset) break
        offset = page.end
    }
    if (streams.isEmpty()) return null
    // Last granule per known stream in the tail window.
    val lastGranule = mutableMapOf<Long, Long>()
    var from = 0
    while (true) {
        val at = indexOfBytes(
            tail, "OggS".toByteArray(Charsets.US_ASCII), from
        )
        if (at < 0) break
        from = at + 4
        val page = oggPageAt(tail, at) ?: continue
        if (page.serial in streams && page.granule > 0) {
            lastGranule[page.serial] = page.granule
        }
    }
    var best: Long? = null
    for ((serial, granule) in lastGranule) {
        val (rate, preSkip) = streams.getValue(serial)
        val samples = granule - preSkip
        if (samples <= 0) continue
        val ms = saneProbedSeconds(
            samples.toDouble() / rate.toDouble()
        ) ?: continue
        val current = best
        if (current == null || ms > current) best = ms
    }
    return best
}

private class OggPage(
    val granule: Long,
    val serial: Long,
    val payloadStart: Int,
    val end: Int
)

/** One validated Ogg page header at [offset], or null. */
private fun oggPageAt(bytes: ByteArray, offset: Int): OggPage? {
    if (offset < 0 || offset + 27 > bytes.size) return null
    if (!isOgg(bytes.copyOfRange(offset, offset + 4))) return null
    if (bytes[offset + 4].toInt() != 0) return null // version
    var granule = 0L
    for (i in 7 downTo 0) {
        granule = (granule shl 8) or
            (bytes[offset + 6 + i].toLong() and 0xFF)
    }
    val serial = u32leAt(bytes, offset + 14) ?: return null
    val segments = bytes[offset + 26].toInt() and 0xFF
    val payloadStart = offset + 27 + segments
    if (payloadStart > bytes.size) return null
    var payloadSize = 0
    for (i in 0 until segments) {
        payloadSize += bytes[offset + 27 + i].toInt() and 0xFF
    }
    val end = payloadStart + payloadSize
    if (end > bytes.size) return null
    return OggPage(granule, serial, payloadStart, end)
}

private fun startsWithAt(
    bytes: ByteArray,
    offset: Int,
    prefix: ByteArray
): Boolean {
    if (offset < 0 || offset + prefix.size > bytes.size) {
        return false
    }
    return prefix.indices.all { bytes[offset + it] == prefix[it] }
}

// --- MKV Cluster timestamp span ---

private const val EBML_TIMESTAMP_ID = 0xE7L

/** TimestampScale stated by an Info element in [bytes]. */
internal fun matroskaTimestampScale(bytes: ByteArray): Long {
    val idBytes = byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66)
    var from = 0
    while (true) {
        val at = indexOfBytes(bytes, idBytes, from)
        if (at < 0) return 1_000_000L
        from = at + idBytes.size
        val info = ebmlHeaderAt(bytes, at) ?: continue
        if (info.id != EBML_INFO_ID) continue
        val infoSize = info.size ?: continue
        val infoEnd = info.payload + infoSize
        if (infoEnd <= at || infoEnd > bytes.size) continue
        var offset = info.payload
        while (offset < infoEnd) {
            val child = ebmlHeaderAt(bytes, offset) ?: break
            val childSize = child.size ?: break
            val childEnd = child.payload + childSize
            if (childEnd <= offset || childEnd > infoEnd) break
            if (child.id == 0x2AD7B1L && childSize in 1..8) {
                var value = 0L
                for (i in 0 until childSize.toInt()) {
                    value = (value shl 8) or
                        (bytes[child.payload + i]
                            .toLong() and 0xFF)
                }
                if (value > 0) return value
            }
            offset = childEnd.toInt()
        }
    }
}

/**
 * Cluster Timestamps (in TimestampScale units) found in
 * [bytes], in order: a Cluster element whose first child
 * is a Timestamp uint. The framing check keeps a Cluster
 * ID pattern inside compressed payload from counting.
 */
internal fun matroskaClusterTimestamps(
    bytes: ByteArray
): List<Long> {
    val idBytes = byteArrayOf(
        0x1F, 0x43, 0xB6.toByte(), 0x75
    )
    val result = mutableListOf<Long>()
    var from = 0
    while (true) {
        val at = indexOfBytes(bytes, idBytes, from)
        if (at < 0) return result
        from = at + idBytes.size
        val cluster = ebmlHeaderAt(bytes, at) ?: continue
        if (cluster.id != EBML_CLUSTER_ID) continue
        val child = ebmlHeaderAt(bytes, cluster.payload)
            ?: continue
        if (child.id != EBML_TIMESTAMP_ID) continue
        val size = child.size ?: continue
        if (size !in 1..8) continue
        if (child.payload + size > bytes.size) continue
        var value = 0L
        for (i in 0 until size.toInt()) {
            value = (value shl 8) or
                (bytes[child.payload + i].toLong() and 0xFF)
        }
        result += value
    }
}

/**
 * MKV/WebM duration from the span between the first
 * Cluster Timestamp in [head] and the last in [tail],
 * scaled by the Info TimestampScale — for a stream-muxed
 * file whose Info carries no Duration and which has no
 * DURATION tag. Both timestamps are the file's own;
 * nothing is estimated. The span ends at the last
 * cluster's start, so it can read a few seconds under
 * the true runtime, exactly as the TS PCR span does.
 */
internal fun parseMatroskaClusterSpanMs(
    head: ByteArray,
    tail: ByteArray
): Long? {
    if (!isEbml(head)) return null
    val first = matroskaClusterTimestamps(head)
        .firstOrNull() ?: return null
    val last = matroskaClusterTimestamps(tail)
        .lastOrNull() ?: return null
    if (last <= first) return null
    val scale = matroskaTimestampScale(head)
    return saneProbedSeconds(
        (last - first).toDouble() * scale / 1_000_000_000.0
    )
}
