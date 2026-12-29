package com.namaplay.app.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.namaplay.app.data.model.Source
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A teaser's real frame size, read from the file's own
 * header, for the common case where its label is just
 * «تیزر» and its URL names no quality either — the label
 * and URL witnesses in TeaserQuality.kt both come up
 * empty and the card showed no quality at all.
 *
 * Bounded exactly like the duration probe, whose window
 * fetcher this reuses: one Range GET of the first
 * [EpisodeDurationProbe.HEAD_BYTES], then — only when the
 * header element sits past that window — one window at
 * the MP4 `moov` offset the box walk names / the MKV
 * Tracks offset the SeekHead names, and/or a staged tail
 * window. Never the whole file; a Range-ignoring 200 is
 * read only up to the same cap, and a tail window is
 * refused unread when the file does not fit it. The
 * container is sniffed from the bytes: MP4/MOV `tkhd`
 * width/height, MKV/WebM Tracks > TrackEntry > Video >
 * PixelWidth/PixelHeight. Anything else — another
 * container, an unreadable or absent header, a malformed
 * catalogue URL — yields null and the label stays exactly
 * as before; a quality is never invented.
 *
 * Most teasers need no request of their own here at all:
 * the duration probe already reads the same head window
 * for the card, and every window it fetches records the
 * dimensions it carries ([noteDimensionsFromWindow]); a
 * dimensions probe that starts while that duration probe
 * is in flight waits for it and only fetches when it
 * landed nothing. Successes are cached by the full
 * normalised URL ([normalizeProbeUrl]) in memory and
 * persisted across restarts ([ProbeResultCache]), so a
 * changed link can never inherit a stale frame size;
 * failures keep in-memory TTLs by kind and are never
 * persisted. One detached in-flight probe per URL is
 * shared by every surface asking.
 */
object TeaserQualityProbe {

    // Teaser-only and usually one card: two at once is
    // plenty beside the size/duration probes.
    private const val MAX_CONCURRENT = 2
    private const val MAX_CACHE_ENTRIES = 256
    private const val FAILURE_TTL_MS = 5 * 60_000L

    private val permits = PriorityGate(MAX_CONCURRENT)
    private val probeScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight =
        ConcurrentHashMap<String, Deferred<VideoDimensions?>>()

    private class CacheEntry(
        val dimensions: VideoDimensions?,
        val atMs: Long,
        val failureTtlMs: Long = FAILURE_TTL_MS
    ) {
        fun failureExpired(nowMs: Long): Boolean =
            dimensions == null && nowMs - atMs >= failureTtlMs
    }

    /** One probe verdict: dimensions, or why there are none. */
    private class ProbeOutcome(
        val dimensions: VideoDimensions?,
        val failureTtlMs: Long = FAILURE_TTL_MS
    )

    private val cache =
        object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CacheEntry>?
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    /** Cached dimensions for [url], or null when unknown. */
    fun peek(url: String): VideoDimensions? =
        peekKey(normalizeProbeUrl(url))

    private fun peekKey(key: String): VideoDimensions? {
        synchronized(cache) {
            val entry = cache[key]
            if (entry?.dimensions != null) return entry.dimensions
            if (entry != null &&
                entry.failureExpired(System.currentTimeMillis())
            ) {
                cache.remove(key)
            }
        }
        // A persisted success (an earlier process probed
        // this exact URL) answers without a request and is
        // promoted into memory; it also wins over a failure
        // this process recorded before the load landed.
        val persisted = ProbeResultCache.dimensionsFor(key)
            ?: return null
        synchronized(cache) {
            if (cache[key]?.dimensions == null) {
                cache[key] =
                    CacheEntry(persisted, System.currentTimeMillis())
            }
            return cache[key]?.dimensions ?: persisted
        }
    }

    private fun hasFreshFailure(key: String): Boolean {
        synchronized(cache) {
            val entry = cache[key] ?: return false
            return entry.dimensions == null &&
                !entry.failureExpired(System.currentTimeMillis())
        }
    }

    private fun store(
        key: String,
        dimensions: VideoDimensions?,
        failureTtlMs: Long = FAILURE_TTL_MS
    ) {
        if (dimensions != null) {
            synchronized(cache) {
                cache[key] = CacheEntry(
                    dimensions, System.currentTimeMillis(),
                    failureTtlMs
                )
            }
            ProbeResultCache.recordDimensions(key, dimensions)
            return
        }
        // A failure never overwrites a success already
        // known for this URL, in memory or persisted;
        // failures themselves are never persisted.
        if (peekKey(key) != null) return
        synchronized(cache) {
            if (cache[key]?.dimensions != null) return
            cache[key] = CacheEntry(
                null, System.currentTimeMillis(), failureTtlMs
            )
        }
    }

    /**
     * Dimensions another probe's window already carried
     * (the duration probe's head/moov read): record them
     * so the teaser card shows its quality from whichever
     * probe landed, with no second request. Only a sane
     * frame counts, and a recorded success is never
     * replaced.
     */
    internal fun noteDimensions(
        url: String,
        dimensions: VideoDimensions?
    ) {
        if (dimensions == null) return
        val sane = saneVideoDimensions(
            dimensions.width, dimensions.height
        ) ?: return
        val key = normalizeProbeUrl(url)
        if (key.isEmpty() || peekKey(key) != null) return
        store(key, sane)
    }

    /**
     * [noteDimensions] from one fetched window's bytes.
     * Only a window that starts as MP4/MKV can carry the
     * header structurally (a head or moov-offset window);
     * anything else is left to this probe's own windows.
     * Never throws into the fetching probe.
     */
    internal fun noteDimensionsFromWindow(
        url: String,
        bytes: ByteArray
    ) {
        try {
            if (!isMp4Family(bytes) && !isEbml(bytes)) return
            if (peek(url) != null) return
            noteDimensions(url, parseVideoDimensions(bytes))
        } catch (e: Exception) {
            // Opportunistic only: the dimensions probe
            // itself remains the fallback.
        }
    }

    /**
     * Real frame dimensions of [source]'s file, or null
     * when they cannot be derived. Probes only a teaser
     * whose label and URL name no quality
     * ([needsTeaserQualityProbe]); any other source
     * answers from the cache alone. Never throws except
     * on caller cancellation.
     */
    suspend fun dimensions(source: Source): VideoDimensions? {
        if (!needsTeaserQualityProbe(source)) {
            return peek(source.url)
        }
        val url = source.url.trim()
        val key = normalizeProbeUrl(url)
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            store(
                key, null,
                EpisodeDurationProbe.DEFINITIVE_FAILURE_TTL_MS
            )
            return null
        }
        peekKey(key)?.let { return it }
        // A persisted success may still be loading at cold
        // start; it answers without a request, so wait for
        // the (bounded, local) load before any network work.
        ProbeResultCache.awaitLoaded()
        peekKey(key)?.let { return it }
        if (hasFreshFailure(key)) return null
        // A catalogue URL is provider data, not a validated
        // address: a malformed host/port or a control
        // character makes OkHttp's Request.Builder.url()
        // throw IllegalArgumentException, which crashed the
        // app while merely browsing when the other probes
        // let it escape. An unparseable URL is a probe
        // failure (null, cached like any other), never an
        // exception.
        if (url.toHttpUrlOrNull() == null) {
            store(
                key, null,
                EpisodeDurationProbe.DEFINITIVE_FAILURE_TTL_MS
            )
            return null
        }
        // The duration probe reads the same head window
        // and records the dimensions it carries: when one
        // is already in flight for this URL, wait for it
        // instead of duplicating the request.
        EpisodeDurationProbe.inFlightOutcome(key)?.let { running ->
            try {
                running.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The duration verdict is not this probe's;
                // fall through to probing the header itself.
            }
            peekKey(key)?.let { return it }
            if (hasFreshFailure(key)) return null
        }
        val existing = inFlight[key]
        if (existing != null && existing.isCompleted) {
            inFlight.remove(key, existing)
        }
        val candidate = probeScope.async {
            permits.withPermit(ProbePriority.VISIBLE, token = key) {
                peekKey(key)?.let { return@withPermit it }
                if (hasFreshFailure(key)) {
                    return@withPermit null
                }
                val outcome = try {
                    probe(url)
                } catch (e: Exception) {
                    // Request construction, transport setup,
                    // response handling, container parsing:
                    // every probe failure is "dimensions
                    // unknown" — nothing here may escape
                    // into composition.
                    ProbeOutcome(
                        null,
                        EpisodeDurationProbe
                            .TRANSIENT_FAILURE_TTL_MS
                    )
                }
                store(key, outcome.dimensions, outcome.failureTtlMs)
                // The duration probe may have recorded the
                // dimensions from its own window meanwhile.
                outcome.dimensions ?: peekKey(key)
            }
        }
        val shared = inFlight.putIfAbsent(key, candidate) ?: candidate
        if (shared !== candidate) candidate.cancel()
        try {
            return shared.await()
        } finally {
            if (shared.isCompleted) {
                inFlight.remove(key, shared)
                permits.forget(key)
            }
        }
    }

    private suspend fun probe(url: String): ProbeOutcome {
        val headBytes = EpisodeDurationProbe.HEAD_BYTES
        var head = EpisodeDurationProbe.fetchRange(
            url, "bytes=0-${headBytes - 1}", headBytes,
            allowFullBody = true,
            stopWhen = { parseVideoDimensions(it) != null }
        ) ?: return ProbeOutcome(
            null, EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
        )
        if (head.bytes.isEmpty() &&
            head.code in EpisodeDurationProbe.RANGE_REFUSED_CODES
        ) {
            // The server refuses the Range header itself
            // (a WAF rule) while playback's plain GET is
            // served: one plain capped GET, as the duration
            // probe does for its head window.
            head = EpisodeDurationProbe.fetchRange(
                url, range = null, headBytes,
                allowFullBody = true,
                stopWhen = { parseVideoDimensions(it) != null }
            ) ?: return ProbeOutcome(
                null,
                EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
            )
        }
        if (head.bytes.isEmpty()) {
            return ProbeOutcome(null, head.failureTtlMs)
        }
        parseVideoDimensions(head.bytes)?.let {
            return ProbeOutcome(it)
        }
        val total = head.totalBytes
        if (!isMp4Family(head.bytes) && !isEbml(head.bytes)) {
            // An HTML error/interstitial page or a container
            // whose header states no frame size we read:
            // keep the ordinary TTL, it may be transient.
            return ProbeOutcome(null, FAILURE_TTL_MS)
        }
        if (total != null && total <= head.bytes.size &&
            !head.truncated
        ) {
            // The whole file was in the head window and
            // carried no readable dimensions.
            return ProbeOutcome(
                null,
                EpisodeDurationProbe.DEFINITIVE_FAILURE_TTL_MS
            )
        }
        if (isEbml(head.bytes)) {
            // Tracks past the head window is named by the
            // SeekHead; one bounded window lands on it.
            matroskaTracksSeekPosition(head.bytes)
                ?.let { position ->
                    // The head parse already failed, so Tracks
                    // either starts past the head or runs past
                    // its end (starting inside the last bytes
                    // with its TrackEntry beyond): fetch the
                    // named window either way.
                    if (position > 0 &&
                        (total == null || position < total)
                    ) {
                        val window =
                            EpisodeDurationProbe.fetchRange(
                                url,
                                "bytes=$position-" +
                                    "${EpisodeDurationProbe
                                        .windowEnd(position, total)}",
                                headBytes,
                                stopWhen = {
                                    parseVideoDimensionsWindow(it) !=
                                        null
                                }
                            )
                        window?.bytes
                            ?.let { parseVideoDimensionsWindow(it) }
                            ?.let { return ProbeOutcome(it) }
                    }
                }
        }
        if (isMp4Family(head.bytes)) {
            // Non-faststart: the box walk names the exact
            // offset after a head-spanning `mdat`, where
            // `moov` (and its `tkhd`) sits.
            mp4MoovLocation(head.bytes, total)
                ?.let { (offset, moovSize) ->
                    val moovPastHead =
                        offset >= head.bytes.size ||
                            moovSize > head.bytes.size - offset
                    if (offset > 0 && moovPastHead &&
                        (total == null || offset < total)
                    ) {
                        val window =
                            EpisodeDurationProbe.fetchRange(
                                url,
                                "bytes=$offset-" +
                                    "${EpisodeDurationProbe
                                        .windowEnd(offset, total)}",
                                headBytes,
                                stopWhen = {
                                    parseVideoDimensionsWindow(it) !=
                                        null
                                }
                            )
                        window?.bytes
                            ?.let { parseVideoDimensionsWindow(it) }
                            ?.let { return ProbeOutcome(it) }
                    }
                }
        }
        return fetchTailDimensions(url, total)
    }

    /**
     * Tail dimensions in two stages, like the duration
     * probe's: the half-megabyte stage first, read only
     * until the header parses; the full cap only when the
     * first arrived whole and carried none. A truncated
     * first stage is a slow host, not a missing header.
     */
    private suspend fun fetchTailDimensions(
        url: String,
        total: Long?
    ): ProbeOutcome {
        val first = EpisodeDurationProbe.fetchTail(
            url, total, EpisodeDurationProbe.FIRST_TAIL_BYTES,
            stopWhen = { parseVideoDimensionsWindow(it) != null }
        ) ?: return ProbeOutcome(
            null, EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
        )
        if (first.bytes.isNotEmpty()) {
            parseVideoDimensionsWindow(first.bytes)?.let {
                return ProbeOutcome(it)
            }
            if (first.truncated) {
                return ProbeOutcome(
                    null,
                    EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
                )
            }
            val knownTotal = total ?: first.totalBytes
            if (knownTotal != null &&
                knownTotal <= EpisodeDurationProbe.FIRST_TAIL_BYTES
            ) {
                return ProbeOutcome(
                    null,
                    EpisodeDurationProbe.DEFINITIVE_FAILURE_TTL_MS
                )
            }
        } else if (first.code != 200) {
            return ProbeOutcome(null, first.failureTtlMs)
        }
        val tail = EpisodeDurationProbe.fetchTail(
            url, total, EpisodeDurationProbe.TAIL_BYTES,
            stopWhen = { parseVideoDimensionsWindow(it) != null }
        ) ?: return ProbeOutcome(
            null, EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
        )
        if (tail.bytes.isEmpty()) {
            return ProbeOutcome(null, tail.failureTtlMs)
        }
        parseVideoDimensionsWindow(tail.bytes)?.let {
            return ProbeOutcome(it)
        }
        return ProbeOutcome(
            null,
            if (tail.truncated) {
                EpisodeDurationProbe.TRANSIENT_FAILURE_TTL_MS
            } else {
                EpisodeDurationProbe.DEFINITIVE_FAILURE_TTL_MS
            }
        )
    }

    /**
     * Test seam: forget every cached verdict, including
     * the persisted store's in-process state.
     */
    internal fun clearCacheForTest() {
        synchronized(cache) { cache.clear() }
        inFlight.clear()
        ProbeResultCache.resetForTest()
    }
}

/**
 * A teaser's probed frame dimensions once they land, null
 * until then (and forever on failure or when the label/URL
 * already name the quality, so no probe runs at all).
 * Non-blocking: the card renders its numberless label
 * first and gains the quality when the probe lands; a
 * cached verdict shows on the first frame. A null verdict
 * is retried while the card stays composed, exactly like
 * the size/duration probes; retries that hit a fresh
 * failure cache cost no request.
 */
@Composable
fun rememberTeaserVideoDimensions(
    source: Source?
): VideoDimensions? {
    val url = source?.url?.trim().orEmpty()
    val enabled = source != null && needsTeaserQualityProbe(source)
    var dimensions by remember(url, enabled) {
        mutableStateOf(
            if (enabled) TeaserQualityProbe.peek(url) else null
        )
    }
    LaunchedEffect(url, enabled) {
        if (enabled && source != null) {
            var attempts = 0
            while (dimensions == null && attempts < 10) {
                if (attempts > 0) delay(21_000L)
                // Another surface (or the duration probe's
                // window) may have landed it meanwhile.
                dimensions = TeaserQualityProbe.peek(url)
                if (dimensions != null) break
                // The probe itself never throws (see
                // dimensions); this guard keeps even an
                // unforeseen probe failure from crashing
                // composition — the card simply keeps its
                // numberless label.
                dimensions = try {
                    TeaserQualityProbe.dimensions(source)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                attempts++
            }
        }
    }
    return dimensions
}

// --- Pure container parsers (unit-tested on synthetic bytes) ---

/**
 * Frame dimensions from a window that starts at the file's
 * beginning (or at `moov`): dispatch on the bytes' own
 * magic, not the extension.
 */
internal fun parseVideoDimensions(
    bytes: ByteArray
): VideoDimensions? = when {
    isEbml(bytes) -> parseMatroskaVideoDimensions(bytes)
    isMp4Family(bytes) -> parseMp4VideoDimensions(bytes)
    else -> null
}

/**
 * Frame dimensions from an arbitrary window (a SeekHead/
 * moov-offset window or a tail window, neither of which
 * starts with the file magic): the MP4 `tkhd` scan and
 * the MKV Tracks-element scan, both structurally
 * validated so a stray byte pattern in media data does
 * not count.
 */
internal fun parseVideoDimensionsWindow(
    bytes: ByteArray
): VideoDimensions? =
    parseVideoDimensions(bytes)
        ?: parseMp4VideoDimensions(bytes)
        ?: parseMatroskaVideoDimensionsWindow(bytes)

/**
 * MP4/MOV frame size from a `tkhd` box found anywhere in
 * [bytes] (head, moov or tail window): width/height are
 * the box's last two 16.16 fixed-point fields. The box
 * size, version, transformation matrix and sane-bounds
 * checks keep a stray "tkhd" pattern inside media data
 * from counting; an audio track's 0x0 never counts, and
 * the largest enabled video track wins when several state
 * a size (a disabled alternate/cover track must not win;
 * when no track states the enabled flag, all candidates
 * count, as some muxers leave the flags zero). A
 * quarter-turn matrix swaps width/height — the displayed
 * frame is what the quality names. A fractional stated
 * size is not rounded into a quality it is not — that
 * candidate is skipped.
 */
internal fun parseMp4VideoDimensions(
    bytes: ByteArray
): VideoDimensions? {
    val candidates = mutableListOf<Pair<VideoDimensions, Boolean>>()
    var from = 0
    while (true) {
        val at = indexOfAscii(bytes, "tkhd", from)
        if (at < 0) break
        from = at + 4
        // Box header: 4-byte size, then the type at [at].
        val boxStart = at - 4
        val boxSize = u32be(bytes, boxStart) ?: continue
        if (boxSize < 84 || boxSize > 256) continue
        val boxEnd = boxStart + boxSize.toInt()
        if (boxEnd > bytes.size) continue
        val content = at + 4
        val version = bytes[content].toInt() and 0xFF
        if (version != 0 && version != 1) continue
        if (!tkhdMatrixIsPlausible(bytes, content, version)) {
            continue
        }
        val widthFixed = u32be(bytes, boxEnd - 8) ?: continue
        val heightFixed = u32be(bytes, boxEnd - 4) ?: continue
        if (widthFixed and 0xFFFF != 0L ||
            heightFixed and 0xFFFF != 0L
        ) continue
        val statedWidth = (widthFixed shr 16).toInt()
        val statedHeight = (heightFixed shr 16).toInt()
        val quarterTurn = tkhdIsQuarterTurn(bytes, content, version)
        val dimensions = saneVideoDimensions(
            if (quarterTurn) statedHeight else statedWidth,
            if (quarterTurn) statedWidth else statedHeight
        ) ?: continue
        // tkhd flags (after the version byte): bit 0 = enabled.
        val flags = ((bytes[content + 1].toInt() and 0xFF) shl 16) or
            ((bytes[content + 2].toInt() and 0xFF) shl 8) or
            (bytes[content + 3].toInt() and 0xFF)
        candidates += dimensions to (flags and 0x1 != 0)
    }
    val pool = candidates.filter { it.second }
        .ifEmpty { candidates }
    return pool.maxByOrNull {
        it.first.width.toLong() * it.first.height
    }?.first
}

/** True when the `tkhd` matrix is a quarter turn (90°/270°). */
private fun tkhdIsQuarterTurn(
    bytes: ByteArray,
    content: Int,
    version: Int
): Boolean {
    val matrix = content + if (version == 0) 40 else 52
    val a = u32be(bytes, matrix) ?: return false
    val b = u32be(bytes, matrix + 4) ?: return false
    val c = u32be(bytes, matrix + 12) ?: return false
    val d = u32be(bytes, matrix + 16) ?: return false
    val unit = 0x0001_0000L
    val negUnit = 0xFFFF_0000L
    return a == 0L && d == 0L &&
        ((b == unit && c == negUnit) ||
            (b == negUnit && c == unit))
}

/**
 * The `tkhd` transformation matrix (after the reserved/
 * layer/volume fields) of a real track header: identity,
 * a quarter/half turn, or all-zero from a muxer that left
 * it unspecified. Anything else is not a `tkhd` that
 * happened to spell itself inside media data.
 */
private fun tkhdMatrixIsPlausible(
    bytes: ByteArray,
    content: Int,
    version: Int
): Boolean {
    val matrix = content + if (version == 0) 40 else 52
    val entries = LongArray(9) { i ->
        u32be(bytes, matrix + i * 4) ?: return false
    }
    if (entries.all { it == 0L }) return true
    val unit = 0x0001_0000L
    val negUnit = 0xFFFF_0000L
    // {a, b, u} / {c, d, v} / {x, y, w}: u, v, x, y are
    // zero and w is 0x40000000 in every real header.
    if (entries[2] != 0L || entries[5] != 0L ||
        entries[6] != 0L || entries[7] != 0L ||
        entries[8] != 0x4000_0000L
    ) return false
    val a = entries[0]
    val b = entries[1]
    val c = entries[3]
    val d = entries[4]
    return (a == unit && d == unit && b == 0L && c == 0L) ||
        (a == negUnit && d == negUnit && b == 0L && c == 0L) ||
        (a == 0L && d == 0L &&
            ((b == unit && c == negUnit) ||
                (b == negUnit && c == unit)))
}

private const val EBML_SEGMENT_ID = 0x18538067L
private const val EBML_TRACKS_ID = 0x1654AE6BL
private const val EBML_TRACK_ENTRY_ID = 0xAEL
private const val EBML_TRACK_TYPE_ID = 0x83L
private const val EBML_VIDEO_ID = 0xE0L
private const val EBML_PIXEL_WIDTH_ID = 0xB0L
private const val EBML_PIXEL_HEIGHT_ID = 0xBAL
private const val EBML_FLAG_ENABLED_ID = 0xB9L
private const val EBML_FLAG_DEFAULT_ID = 0x88L
private const val EBML_CLUSTER_ID = 0x1F43B675L

/**
 * MKV/WebM frame size: EBML Segment > Tracks > TrackEntry
 * (video) > Video > PixelWidth/PixelHeight. Walks element
 * headers only, skipping payloads by their declared size;
 * an element running past the buffer, an unknown-size
 * element before Tracks, or a Cluster before Tracks ends
 * the search with null — Tracks precedes the first
 * Cluster in every normally-muxed file. DisplayWidth/
 * Height (an anamorphic display size) never substitutes
 * for the pixel size the quality names.
 */
internal fun parseMatroskaVideoDimensions(
    bytes: ByteArray
): VideoDimensions? {
    if (!isEbml(bytes)) return null
    var offset = 0
    while (offset < bytes.size) {
        val header = ebmlHeaderAt(bytes, offset) ?: return null
        when (header.id) {
            EBML_SEGMENT_ID -> {
                val segmentEnd = header.size?.let { size ->
                    minOf(
                        bytes.size.toLong(), header.payload + size
                    ).toInt()
                } ?: bytes.size
                return parseMatroskaSegmentDimensions(
                    bytes, header.payload, segmentEnd
                )
            }
            EBML_TRACKS_ID -> return parseMatroskaTracksElement(
                bytes, header, bytes.size
            )
            EBML_CLUSTER_ID -> return null
            else -> {
                // The EBML header element and anything else
                // before the Segment: skip by declared size.
                val size = header.size ?: return null
                val next = header.payload + size
                if (next <= offset || next > bytes.size) return null
                offset = next.toInt()
            }
        }
    }
    return null
}

private fun parseMatroskaSegmentDimensions(
    bytes: ByteArray,
    start: Int,
    end: Int
): VideoDimensions? {
    var offset = start
    while (offset < end) {
        val header = ebmlHeaderAt(bytes, offset) ?: return null
        when (header.id) {
            EBML_TRACKS_ID -> return parseMatroskaTracksElement(
                bytes, header, end
            )
            EBML_CLUSTER_ID -> return null
            else -> {
                val size = header.size ?: return null
                val next = header.payload + size
                if (next <= offset || next > end) return null
                offset = next.toInt()
            }
        }
    }
    return null
}

/**
 * MKV frame size from a window that does not start at the
 * file's beginning (a SeekHead Tracks window or a tail
 * window): find a Tracks element by its ID bytes and walk
 * it with the same structural validation as the head
 * parse, so a coincidental ID pattern in cluster data
 * does not count.
 */
internal fun parseMatroskaVideoDimensionsWindow(
    bytes: ByteArray
): VideoDimensions? {
    parseMatroskaVideoDimensions(bytes)?.let { return it }
    val idBytes = byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B)
    var from = 0
    while (true) {
        val at = indexOfBytePattern(bytes, idBytes, from)
        if (at < 0) return null
        from = at + idBytes.size
        val header = ebmlHeaderAt(bytes, at) ?: continue
        if (header.id != EBML_TRACKS_ID) continue
        parseMatroskaTracksElement(bytes, header, bytes.size)
            ?.let { return it }
    }
}

private fun parseMatroskaTracksElement(
    bytes: ByteArray,
    tracks: EbmlHeader,
    boundEnd: Int
): VideoDimensions? {
    // A Tracks element running past the window still
    // answers when its TrackEntry/Video children landed.
    val tracksEnd = tracks.size?.let { size ->
        minOf(boundEnd.toLong(), tracks.payload + size).toInt()
    } ?: boundEnd
    // (dimensions, enabled, isDefault) per video track: a
    // disabled alternate/cover track never wins over an
    // enabled one, and the default track outranks a larger
    // non-default one — it is the frame playback shows.
    val candidates =
        mutableListOf<Triple<VideoDimensions, Boolean, Boolean>>()
    var offset = tracks.payload
    while (offset < tracksEnd) {
        val entry = ebmlHeaderAt(bytes, offset) ?: break
        val entrySize = entry.size ?: break
        val entryEndLong = entry.payload + entrySize
        if (entryEndLong <= offset) break
        val entryEnd = minOf(tracksEnd.toLong(), entryEndLong)
            .toInt()
        if (entry.id == EBML_TRACK_ENTRY_ID) {
            parseMatroskaTrackEntry(bytes, entry.payload, entryEnd)
                ?.let { candidates += it }
        }
        if (entryEndLong > tracksEnd) break
        offset = entryEndLong.toInt()
    }
    val pool = candidates.filter { it.second }
        .ifEmpty { candidates }
    return pool.maxWithOrNull(
        compareBy<Triple<VideoDimensions, Boolean, Boolean>> {
            if (it.third) 1 else 0
        }.thenBy {
            it.first.width.toLong() * it.first.height
        }
    )?.first
}

private fun parseMatroskaTrackEntry(
    bytes: ByteArray,
    start: Int,
    end: Int
): Triple<VideoDimensions, Boolean, Boolean>? {
    var trackType: Long? = null
    // FlagEnabled/FlagDefault both default to 1 in Matroska.
    var enabled = true
    var isDefault = true
    var dimensions: VideoDimensions? = null
    var offset = start
    while (offset < end) {
        val child = ebmlHeaderAt(bytes, offset) ?: break
        val childSize = child.size ?: break
        val childEndLong = child.payload + childSize
        if (childEndLong <= offset) break
        val childEnd = minOf(end.toLong(), childEndLong).toInt()
        when (child.id) {
            EBML_TRACK_TYPE_ID -> trackType =
                ebmlUint(bytes, child.payload, childSize, childEnd)
            EBML_FLAG_ENABLED_ID -> enabled =
                ebmlUint(bytes, child.payload, childSize, childEnd) != 0L
            EBML_FLAG_DEFAULT_ID -> isDefault =
                ebmlUint(bytes, child.payload, childSize, childEnd) != 0L
            EBML_VIDEO_ID -> dimensions =
                parseMatroskaVideoElement(
                    bytes, child.payload, childEnd
                )
        }
        if (childEndLong > end) break
        offset = childEndLong.toInt()
    }
    // A stated non-video track never counts, even when it
    // carries a Video element; an unstated type with a
    // Video element is video evidence enough.
    if (trackType != null && trackType != 1L) return null
    return dimensions?.let { Triple(it, enabled, isDefault) }
}

private fun parseMatroskaVideoElement(
    bytes: ByteArray,
    start: Int,
    end: Int
): VideoDimensions? {
    var width: Long? = null
    var height: Long? = null
    var offset = start
    while (offset < end) {
        val child = ebmlHeaderAt(bytes, offset) ?: break
        val childSize = child.size ?: break
        val childEndLong = child.payload + childSize
        if (childEndLong <= offset) break
        val childEnd = minOf(end.toLong(), childEndLong).toInt()
        when (child.id) {
            EBML_PIXEL_WIDTH_ID -> width =
                ebmlUint(bytes, child.payload, childSize, childEnd)
            EBML_PIXEL_HEIGHT_ID -> height =
                ebmlUint(bytes, child.payload, childSize, childEnd)
        }
        if (childEndLong > end) break
        offset = childEndLong.toInt()
    }
    val w = width ?: return null
    val h = height ?: return null
    if (w > Int.MAX_VALUE || h > Int.MAX_VALUE) return null
    return saneVideoDimensions(w.toInt(), h.toInt())
}

/** An EBML unsigned integer element's value, or null. */
private fun ebmlUint(
    bytes: ByteArray,
    payload: Int,
    size: Long,
    end: Int
): Long? {
    if (size !in 1..8 || payload + size > end) return null
    var value = 0L
    for (i in 0 until size.toInt()) {
        value = (value shl 8) or (bytes[payload + i].toLong() and 0xFF)
    }
    return value
}

private fun indexOfBytePattern(
    bytes: ByteArray,
    pattern: ByteArray,
    from: Int
): Int {
    var i = maxOf(0, from)
    while (i + pattern.size <= bytes.size) {
        var matched = true
        for (j in pattern.indices) {
            if (bytes[i + j] != pattern[j]) {
                matched = false
                break
            }
        }
        if (matched) return i
        i++
    }
    return -1
}
