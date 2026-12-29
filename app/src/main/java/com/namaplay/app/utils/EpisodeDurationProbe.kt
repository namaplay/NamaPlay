package com.namaplay.app.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.formatDuration
import com.namaplay.app.data.model.isTrailerQuality
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Real duration probed from the file's own container
 * header, for episodes and for movies whose catalogue
 * record carries no runtime. Never invented from the
 * catalogue: the season API's episode `duration` is always
 * JSON null (see DurationFormat), a series-level «مدت هر
 * قسمت» line is a typical value rather than this episode's
 * runtime, and many movies arrive with a missing or
 * placeholder duration and no مدت line in the description —
 * none of those is shown as if it were a real runtime.
 * A movie's duration resolves in priority order: the
 * catalogue/description value when it is a real runtime,
 * then playback history's measured duration, then this
 * probe of one representative non-teaser link (see
 * [movieDurationProbeCandidates]); a teaser is always
 * probed and shown separately from the film itself.
 *
 * The probe is bounded like SourceSizeProbe: one Range GET
 * of the first [HEAD_BYTES], plus further bounded windows
 * when the duration is not in the head (a SeekHead-guided
 * MKV Info window, an MP4 `moov` window, an HLS variant
 * playlist completed to a capped whole, and/or a tail
 * window staged [FIRST_TAIL_BYTES] then [TAIL_BYTES]) —
 * never the whole file. Every window read stops as soon
 * as the bytes received carry the duration, and one
 * detached in-flight probe per URL is shared by every
 * surface asking, so rows probing at once against a slow
 * host land instead of timing out whole windows,
 * cancelling on scroll, or queueing behind duplicates. A server that ignores Range
 * (200 instead of 206) is read only up to the same cap
 * and then closed — the bytes read are exactly the head
 * window a 206 would have sent, never the whole file;
 * a tail window is only accepted from a 200 when the
 * whole file fits the cap, otherwise it is refused
 * unread. A server that refuses the Range header itself
 * (400/403/405/416…) gets one plain capped GET for the
 * head window — playback's own request shape. When the
 * head answer states no total (a 206 with an unknown
 * Content-Range total, a chunked 200), the tail is still
 * fetched as a suffix Range (`bytes=-N`) instead of
 * giving up: the total is not needed to address the end
 * of the file. Every window's stated total is also the
 * file's exact size and is recorded for SourceSizeProbe,
 * so one probe landing shows both values on the row. The
 * container is sniffed from the bytes themselves, not
 * trusted from the extension:
 *
 * - MP4 / M4V / MOV / 3GP: `mvhd` (or `mdhd`) timescale
 *   + duration, in the head, at the walked `moov` offset,
 *   or in the tail; a fragmented file whose `mvhd`
 *   duration is zero falls back to `tkhd` / `mehd` in the
 *   movie timescale, and a file whose first box is not
 *   `ftyp` (`wide`/`mdat`/`moov` QuickTime layouts) is
 *   still recognised.
 * - MKV / WebM: EBML Segment > Info > Duration, scaled
 *   by TimestampScale; past the head via the SeekHead
 *   position, and in the tail via an Info element or the
 *   muxer's DURATION tag when Info carries none; a
 *   stream-muxed file with neither falls back to the
 *   first-to-last Cluster timestamp span.
 * - AVI: `avih` microseconds-per-frame x total frames,
 *   or a stream header's length x scale / rate when the
 *   main header states neither (OpenDML).
 * - WMV/ASF: File Properties play duration minus preroll.
 * - FLV: the `onMetaData` duration, when present.
 * - TS / M2TS / MPG: no duration field exists, so the
 *   span between the first timestamp in the head window
 *   and the last in the tail window (PCR, else PES PTS).
 * - HLS (.m3u8): summed #EXTINF, only for a finished VOD
 *   playlist (#EXT-X-ENDLIST or PLAYLIST-TYPE:VOD) — a
 *   live window's sum is not a duration. A master
 *   playlist is followed to its lowest-bandwidth variant,
 *   once.
 * - DASH (.mpd): `mediaPresentationDuration` (or the
 *   Period duration), static manifests only.
 * - OGV/OGG/Opus: last Ogg page granule over the rate
 *   the head window names (see DurationContainerParsers).
 *
 * Anything unparseable, out of sane bounds, or absent
 * returns null and the row simply shows no duration.
 * Results are cached by normalised URL (successes for the
 * process and persisted across restarts, [ProbeResultCache];
 * failures for a TTL by kind — a transient network
 * failure retries sooner than a container that provably
 * carries no duration, and are never persisted) and at most
 * [MAX_CONCURRENT] probes run at once, however many visible
 * rows ask. Visible rows queue ahead of background prefetch
 * (nearby-episode pre-reads, the series average sample);
 * a visible row joining a probe prefetch started promotes
 * it ([ProbePriority]).
 */
object EpisodeDurationProbe {

    internal const val MAX_CONCURRENT = 4
    internal const val HEAD_BYTES = 256 * 1024
    internal const val TAIL_BYTES = 2 * 1024 * 1024

    // First tail stage for MP4/MKV: half a megabyte holds
    // most `moov` boxes and Matroska Tags elements, and is
    // four times likelier than the full cap to land inside
    // the call timeout while several rows probe at once —
    // a 2 MB tail read that timed out part-way never
    // reached the `mvhd`/DURATION tag at its end, so the
    // row showed the exact size (HEAD) and no duration,
    // while the same link probed alone from a dialog
    // landed. The full cap is fetched only when this
    // stage arrived whole and carried no duration.
    internal const val FIRST_TAIL_BYTES = 512 * 1024

    // Tail window for containers whose last timestamp/page
    // is frequent or at EOF (TS/M2TS/MPG, Ogg): a quarter
    // megabyte is plenty and far likelier to land inside
    // the call timeout on a slow host than the full cap.
    internal const val SMALL_TAIL_BYTES = 256 * 1024

    /** Whole-playlist cap when completing a long HLS list. */
    private const val PLAYLIST_MAX_BYTES = 1024 * 1024
    private const val MAX_CACHE_ENTRIES = 256

    // Failure cache lifetimes by kind: a timeout/5xx may
    // succeed seconds later once the rows that were
    // contending for the host have landed (a minute kept
    // a stared-at row durationless long after the stall
    // passed); an unrecognised answer keeps the original
    // five minutes; a link that is gone or a container
    // that provably carries no duration is not re-probed
    // on every scroll pass for half an hour.
    internal const val TRANSIENT_FAILURE_TTL_MS = 20_000L
    private const val FAILURE_TTL_MS = 5 * 60_000L
    internal const val DEFINITIVE_FAILURE_TTL_MS = 30 * 60_000L

    /** Containers whose bytes can carry a real duration. */
    private val PROBEABLE_FORMATS = setOf(
        "MP4", "M4V", "MOV", "3GP", "MKV", "WEBM", "AVI",
        "WMV", "FLV", "TS", "M2TS", "MPG", "MPEG",
        "M3U8", "MPD", "OGV", "OGG", "OPUS"
    )

    /** Representative links tried for one movie, at most. */
    internal const val MAX_MOVIE_CANDIDATES = 4

    /** Mirror links tried for one episode, at most. */
    internal const val MAX_EPISODE_CANDIDATES = 3

    /**
     * Other-quality links tried for one episode when the
     * chosen quality's links carry no duration, at most:
     * the runtime is the episode's, not the quality's, so
     * a headerless 720 file must not hide the duration
     * the same episode's 480 file states.
     */
    internal const val MAX_EPISODE_FALLBACK_CANDIDATES = 2

    private val permits = PriorityGate(MAX_CONCURRENT)

    /**
     * Probes run detached from the row that asked: a row
     * scrolling out of composition used to cancel its
     * probe mid-window, discarding the bytes already read
     * and restarting from zero on return, so a list
     * scrolled at reading pace never landed a duration.
     * One in-flight probe per URL is shared by every
     * surface asking (row, picker, dialog, header) instead
     * of each queueing for a permit behind the others,
     * and it completes into the cache whoever asked.
     */
    private val probeScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight =
        ConcurrentHashMap<String, Deferred<ProbeOutcome>>()

    private class CacheEntry(
        val durationMs: Long?,
        val atMs: Long,
        val failureTtlMs: Long = FAILURE_TTL_MS,
        /** Candidate URLs a title verdict was reached from. */
        val signature: String? = null
    ) {
        fun failureExpired(nowMs: Long): Boolean =
            durationMs == null && nowMs - atMs >= failureTtlMs
    }

    /** One probe verdict: a duration, or why there is none. */
    internal class ProbeOutcome(
        val durationMs: Long?,
        val failureTtlMs: Long = FAILURE_TTL_MS
    )

    private val cache =
        object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CacheEntry>?
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    /**
     * Movie verdicts by title key («movie:<id>»), so the
     * details header, the play/download sheet and a list row
     * share one probe instead of each re-deriving it from
     * whichever representative link they happen to pick.
     * Same lifetime rules as the URL cache: successes for
     * the process, failures for their kind's TTL. A
     * failure is only reused for the candidate set it was
     * reached from — refreshed links re-probe at once.
     */
    private val titleCache =
        object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CacheEntry>?
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /** True when [source]'s container can carry a duration. */
    fun canProbe(source: Source): Boolean =
        source.url.isNotBlank() &&
            sourceContainerFormat(source) in PROBEABLE_FORMATS

    /** Cached duration for [url], or null when unknown. */
    fun peek(url: String): Long? {
        val key = normalizeProbeUrl(url)
        synchronized(cache) {
            val entry = cache[key]
            if (entry?.durationMs != null) return entry.durationMs
            if (entry != null &&
                entry.failureExpired(System.currentTimeMillis())
            ) {
                cache.remove(key)
            }
        }
        // A persisted success (an earlier process probed this
        // exact URL) answers without a request and is
        // promoted into memory; it also wins over a failure
        // this process recorded before the load landed.
        val persisted = ProbeResultCache.durationFor(key) ?: return null
        synchronized(cache) {
            if (cache[key]?.durationMs == null) {
                cache[key] =
                    CacheEntry(persisted, System.currentTimeMillis())
            }
            return cache[key]?.durationMs ?: persisted
        }
    }

    /**
     * The in-flight probe for a normalised [urlKey], if any:
     * the size probe's background path awaits it instead of
     * duplicating a request whose headers already carry the
     * exact total (see SourceSizeProbe.exactSize).
     */
    internal fun inFlightOutcome(
        urlKey: String
    ): Deferred<ProbeOutcome>? =
        inFlight[urlKey]?.takeUnless { it.isCompleted }

    private fun hasFreshFailure(key: String): Boolean {
        synchronized(cache) {
            val entry = cache[key] ?: return false
            return entry.durationMs == null &&
                !entry.failureExpired(System.currentTimeMillis())
        }
    }

    private fun store(
        key: String,
        durationMs: Long?,
        failureTtlMs: Long = FAILURE_TTL_MS
    ) {
        if (durationMs != null) {
            synchronized(cache) {
                cache[key] = CacheEntry(
                    durationMs, System.currentTimeMillis(), failureTtlMs
                )
            }
            ProbeResultCache.recordDuration(key, durationMs)
            return
        }
        // A failure never overwrites a success already known
        // for this URL, in memory or persisted; failures
        // themselves are never persisted (ProbeResultCache).
        if (peek(key) != null) return
        synchronized(cache) {
            if (cache[key]?.durationMs != null) return
            cache[key] = CacheEntry(
                null, System.currentTimeMillis(), failureTtlMs
            )
        }
    }

    /**
     * Exact duration of [source] in milliseconds, or null
     * when it cannot be derived. Never throws except on
     * caller cancellation. [allowUnknownFormat] is for a
     * movie candidate or a teaser link whose URL and API
     * type name no container at all (extensionless/signed
     * links): the
     * head window is sniffed, so a real container behind
     * such a link still answers, bounded exactly as a
     * named one. Episode candidates get the same allowance
     * as a last tier (see [episodeDurationMs]): an
     * extensionless/signed episode mirror used to be the
     * one surface that never probed at all, so its row
     * showed the exact size from HEAD and no duration.
     */
    suspend fun durationMs(
        source: Source,
        allowUnknownFormat: Boolean = false,
        priority: ProbePriority = ProbePriority.VISIBLE
    ): Long? = durationOutcome(
        source, allowUnknownFormat, priority
    ).durationMs

    internal suspend fun durationOutcome(
        source: Source,
        allowUnknownFormat: Boolean = false,
        priority: ProbePriority = ProbePriority.VISIBLE
    ): ProbeOutcome {
        val url = source.url.trim()
        // Cache/in-flight identity; the request itself keeps
        // the catalogue's exact URL.
        val key = normalizeProbeUrl(url)
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        if (!canProbe(source) &&
            !(allowUnknownFormat &&
                sourceContainerFormat(source) == null)
        ) return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        peek(url)?.let { return ProbeOutcome(it) }
        // A persisted success may still be loading at cold
        // start; it answers without a request, so wait for
        // the (bounded, local) load before any network work.
        ProbeResultCache.awaitLoaded()
        peek(url)?.let { return ProbeOutcome(it) }
        if (hasFreshFailure(key)) {
            return ProbeOutcome(null, cachedFailureTtl(key))
        }
        // A catalogue URL is provider data, not a validated
        // address: a malformed host/port or a control
        // character makes OkHttp's Request.Builder.url()
        // throw IllegalArgumentException. Probes run
        // automatically from list rows, details and the
        // play/download sheets, so that throw crashed the
        // app while merely browsing. An unparseable URL is a
        // probe failure (null, cached like any other), never
        // an exception.
        if (url.toHttpUrlOrNull() == null) {
            store(key, null, DEFINITIVE_FAILURE_TTL_MS)
            return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        }
        val format = sourceContainerFormat(source)
        // A completed entry nobody awaited to removal (its
        // only caller was cancelled) must not answer a
        // later retry after the failure TTL: replace it.
        val existing = inFlight[key]
        if (existing != null && existing.isCompleted) {
            inFlight.remove(key, existing)
        }
        val candidate = probeScope.async {
                permits.withPermit(priority, token = key) {
                    peek(url)?.let {
                        return@withPermit ProbeOutcome(it)
                    }
                    if (hasFreshFailure(key)) {
                        return@withPermit ProbeOutcome(
                            null, cachedFailureTtl(key)
                        )
                    }
                    val outcome = try {
                        probe(url, format)
                    } catch (e: Exception) {
                        // Request construction, transport
                        // setup, response handling, container
                        // parsing: every probe failure is
                        // "duration unknown", as documented —
                        // nothing here may escape into
                        // composition. The probe is detached,
                        // so caller cancellation never reaches
                        // it; only process death ends it.
                        ProbeOutcome(
                            null, TRANSIENT_FAILURE_TTL_MS
                        )
                    }
                    store(
                        key, outcome.durationMs,
                        outcome.failureTtlMs
                    )
                    outcome
                }
        }
        val shared = inFlight.putIfAbsent(key, candidate) ?: candidate
        if (shared !== candidate) {
            candidate.cancel()
            // A visible row joining a probe background work
            // started promotes it ahead of the prefetch queue.
            if (priority == ProbePriority.VISIBLE) permits.promote(key)
        }
        try {
            return shared.await()
        } finally {
            if (shared.isCompleted) {
                inFlight.remove(key, shared)
                permits.forget(key)
            }
        }
    }

    private fun cachedFailureTtl(key: String): Long =
        synchronized(cache) {
            cache[key]?.failureTtlMs ?: FAILURE_TTL_MS
        }

    private suspend fun probe(
        url: String,
        format: String?
    ): ProbeOutcome {
        val head = fetchHead(url)
            ?: return ProbeOutcome(null, TRANSIENT_FAILURE_TTL_MS)
        if (head.bytes.isEmpty()) {
            return ProbeOutcome(null, head.failureTtlMs)
        }
        // Playlists/manifests are text: a master playlist is
        // followed once to its lowest-bandwidth variant. A
        // media playlist longer than the head window has no
        // #EXT-X-ENDLIST in it yet, so it is completed with
        // further bounded windows (playlists are text; the
        // whole playlist is capped) instead of reading as a
        // live window and caching that as definitive.
        if (format == "M3U8" || isHlsPlaylist(head.bytes)) {
            val playlist = completePlaylist(url, head)
            parseHlsDurationMs(playlist)?.let {
                return ProbeOutcome(it)
            }
            val variant = hlsVariantUrl(playlist, url)
                ?: return ProbeOutcome(
                    null,
                    if (head.truncated) {
                        TRANSIENT_FAILURE_TTL_MS
                    } else {
                        DEFINITIVE_FAILURE_TTL_MS
                    }
                )
            if (variant == url) {
                return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
            }
            val variantHead = fetchHead(variant)
                ?: return ProbeOutcome(
                    null, TRANSIENT_FAILURE_TTL_MS
                )
            if (variantHead.bytes.isEmpty()) {
                return ProbeOutcome(null, variantHead.failureTtlMs)
            }
            val duration = parseHlsDurationMs(
                completePlaylist(variant, variantHead)
            )
            return if (duration != null) {
                ProbeOutcome(duration)
            } else {
                ProbeOutcome(
                    null,
                    if (variantHead.truncated) {
                        TRANSIENT_FAILURE_TTL_MS
                    } else {
                        DEFINITIVE_FAILURE_TTL_MS
                    }
                )
            }
        }
        if (format == "MPD" || isMpd(head.bytes)) {
            val duration = parseMpdDurationMs(head.bytes)
            return if (duration != null) {
                ProbeOutcome(duration)
            } else {
                ProbeOutcome(
                    null,
                    if (head.truncated) {
                        TRANSIENT_FAILURE_TTL_MS
                    } else {
                        DEFINITIVE_FAILURE_TTL_MS
                    }
                )
            }
        }
        parseContainerDurationMs(head.bytes)?.let {
            return ProbeOutcome(it)
        }
        val total = head.totalBytes
        val recognised = isMp4Family(head.bytes) ||
            isEbml(head.bytes) || isAvi(head.bytes) ||
            isAsf(head.bytes) || isFlv(head.bytes) ||
            isOgg(head.bytes) ||
            isTsWindow(head.bytes) || isMpegPsWindow(head.bytes)
        if (!recognised) {
            // An HTML error/interstitial page or a container
            // with no readable duration: keep the ordinary
            // TTL, it may be a transient page. The exact size
            // can still have landed from HEAD — that probe
            // never reads a body, this one must.
            return ProbeOutcome(null, FAILURE_TTL_MS)
        }
        if (total != null && total <= head.bytes.size &&
            !head.truncated
        ) {
            // The whole file was in the head window: the
            // container provably carries no duration we can
            // read. An unknown total is NOT that proof — the
            // tail below is addressed as a suffix Range,
            // which needs no total. (Giving up on an unknown
            // total used to lose every duration whose head
            // answer was a chunked 200 or a 206 with an
            // unknown Content-Range total, and cached that
            // loss as definitive for half an hour.)
            if (isEbml(head.bytes)) {
                parseMatroskaClusterSpanMs(
                    head.bytes, head.bytes
                )?.let { return ProbeOutcome(it) }
            }
            return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        }

        // MKV/WebM: an Info element or DURATION tag already
        // inside the head window (Info after a Cluster, tags
        // muxed at the front) answers without another
        // fetch; Info past the head is named by the
        // SeekHead; the tail tag is the last hope.
        if (isEbml(head.bytes)) {
            parseMatroskaInfoWindowMs(head.bytes)?.let {
                return ProbeOutcome(it)
            }
            parseMatroskaDurationTagMs(head.bytes)?.let {
                return ProbeOutcome(it)
            }
            matroskaInfoSeekPosition(head.bytes)?.let { position ->
                // Skip when Info already sat well inside the
                // head window: it was parsed and carried no
                // Duration, so the tail tag is the next hope.
                if (position > head.bytes.size - 1024 &&
                    (total == null || position < total)
                ) {
                    val window = fetchRange(
                        url,
                        "bytes=$position-" +
                            "${windowEnd(position, total)}",
                        HEAD_BYTES,
                        stopWhen = {
                            parseMatroskaInfoWindowMs(it) != null
                        }
                    )
                    window?.bytes?.let {
                        parseMatroskaInfoWindowMs(it)
                    }?.let { return ProbeOutcome(it) }
                }
            }
            // Tail Info/DURATION tag, else the first-to-last
            // Cluster timestamp span: a stream-muxed MKV
            // whose Info carries no Duration and which has
            // no Tags element still states its runtime in
            // its own cluster timestamps, exactly as a TS
            // file does in PCR/PTS.
            return fetchTailParsed(url, total) { tail ->
                parseMatroskaInfoWindowMs(tail)
                    ?: parseMatroskaDurationTagMs(tail)
                    ?: parseMatroskaClusterSpanMs(
                        head.bytes, tail
                    )
            }
        }

        // MP4/MOV without faststart: the box walk names the
        // exact offset after a head-spanning `mdat` — in
        // the common layout that is `moov` itself — so one
        // bounded window lands on `mvhd` even when `moov`
        // is larger than the tail window (whose start then
        // sat past `mvhd`). The tail remains the fallback
        // when the candidate window carries no duration.
        if (isMp4Family(head.bytes)) {
            mp4MoovLocation(head.bytes, total)
                ?.let { (offset, moovSize) ->
                    // Skip when moov already sat wholly
                    // inside the head window and carried
                    // no duration.
                    val moovPastHead = offset >= head.bytes.size ||
                        moovSize > head.bytes.size - offset
                    if (offset > 0 && moovPastHead &&
                        (total == null || offset < total)
                    ) {
                        val window = fetchRange(
                            url,
                            "bytes=$offset-" +
                                "${windowEnd(offset, total)}",
                            HEAD_BYTES,
                            stopWhen = {
                                parseMp4DurationMs(it) != null
                            }
                        )
                        window?.bytes
                            ?.let { parseMp4DurationMs(it) }
                            ?.let { return ProbeOutcome(it) }
                    }
                }
            return fetchTailParsed(url, total) { tail ->
                parseMp4DurationMs(tail)
            }
        }

        // OGV/OGG/Opus: the last page's granule position
        // over the rate the head named. The last page sits
        // at EOF, so a small tail window suffices.
        if (isOgg(head.bytes)) {
            val tail = fetchTail(url, total, SMALL_TAIL_BYTES)
                ?: return ProbeOutcome(
                    null, TRANSIENT_FAILURE_TTL_MS
                )
            if (tail.bytes.isEmpty()) {
                return ProbeOutcome(null, tail.failureTtlMs)
            }
            val duration = parseOggDurationMs(
                head.bytes, tail.bytes
            )
            return if (duration != null) {
                ProbeOutcome(duration)
            } else {
                ProbeOutcome(
                    null,
                    if (tail.truncated) {
                        TRANSIENT_FAILURE_TTL_MS
                    } else {
                        DEFINITIVE_FAILURE_TTL_MS
                    }
                )
            }
        }

        // TS/M2TS/MPG: duration is the head-to-tail
        // timestamp span; there is no header field. PCR/PES
        // timestamps are frequent, so a small tail window
        // carries the last one — fetching the full tail cap
        // here only timed out on slow hosts.
        if (isTsWindow(head.bytes) || isMpegPsWindow(head.bytes) ||
            format in setOf("TS", "M2TS", "MPG", "MPEG")
        ) {
            val tail = fetchTail(url, total, SMALL_TAIL_BYTES)
                ?: return ProbeOutcome(
                    null, TRANSIENT_FAILURE_TTL_MS
                )
            if (tail.bytes.isEmpty()) {
                return ProbeOutcome(null, tail.failureTtlMs)
            }
            val duration = parseTimestampSpanDurationMs(
                head.bytes, tail.bytes
            )
            return if (duration != null) {
                ProbeOutcome(duration)
            } else {
                ProbeOutcome(
                    null,
                    if (tail.truncated) {
                        TRANSIENT_FAILURE_TTL_MS
                    } else {
                        DEFINITIVE_FAILURE_TTL_MS
                    }
                )
            }
        }

        // AVI/ASF/FLV headers were fully in the head window
        // and carried no duration.
        return ProbeOutcome(
            null,
            if (head.truncated) {
                TRANSIENT_FAILURE_TTL_MS
            } else {
                DEFINITIVE_FAILURE_TTL_MS
            }
        )
    }

    /**
     * A playlist longer than the head window, completed
     * with further bounded windows up to
     * [PLAYLIST_MAX_BYTES] total. Stops as soon as the
     * playlist is finished (#EXT-X-ENDLIST seen), a window
     * comes back short, or the server will not serve the
     * next window — the bytes gathered so far are returned
     * either way and simply parse to no duration.
     */
    private suspend fun completePlaylist(
        url: String,
        head: RangeResult
    ): ByteArray {
        var bytes = head.bytes
        val total = head.totalBytes
        // A head window short of the cap is the whole
        // playlist already; only a cap-full window can be
        // a truncated one.
        while (bytes.size >= HEAD_BYTES &&
            bytes.size < PLAYLIST_MAX_BYTES &&
            (total == null || bytes.size < total) &&
            !bytes.toString(Charsets.UTF_8)
                .contains("#EXT-X-ENDLIST") &&
            // A master playlist has no ENDLIST to complete
            // to; its variant is followed instead.
            !bytes.toString(Charsets.UTF_8)
                .contains("#EXT-X-STREAM-INF")
        ) {
            val cap = minOf(
                HEAD_BYTES, PLAYLIST_MAX_BYTES - bytes.size
            )
            val end = if (total != null) {
                minOf(bytes.size + cap - 1L, total - 1)
            } else {
                bytes.size + cap - 1L
            }
            val window = fetchRange(
                url,
                "bytes=${bytes.size}-$end",
                cap
            ) ?: break
            if (window.bytes.isEmpty()) break
            bytes += window.bytes
            if (window.bytes.size < cap) break
        }
        return bytes
    }

    /**
     * Head window: Range first; when the server refuses the
     * Range header itself (400/403/405/406/416/501 — a WAF
     * rule, while playback's plain GET is served), one plain
     * GET read only up to the same cap. Null on transport
     * failure of the attempt that decided the verdict.
     */
    private suspend fun fetchHead(url: String): RangeResult? {
        // Stop reading as soon as the bytes received carry
        // the duration: an MKV Info element or a faststart
        // `mvhd` sits in the first kilobytes, and reading
        // the whole 256 KB window anyway kept the permit —
        // and the host connection — busy long after the
        // answer had arrived, starving the other rows.
        val ranged = fetchRange(
            url, "bytes=0-${HEAD_BYTES - 1}", HEAD_BYTES,
            allowFullBody = true,
            stopWhen = ::headDurationParseable
        ) ?: return null
        if (ranged.bytes.isNotEmpty() ||
            ranged.code !in RANGE_REFUSED_CODES
        ) return ranged
        return fetchRange(
            url, range = null, HEAD_BYTES, allowFullBody = true,
            stopWhen = ::headDurationParseable
        )
    }

    /**
     * Last [cap] window, or null on transport failure.
     * With a known [total] the Range is closed
     * (`bytes=start-(total-1)`): some file-host scripts
     * mishandle an open-ended range while answering the
     * size probe's one-byte closed range and HEAD fine —
     * exactly the size-shows-duration-doesn't split. With
     * no known total the window is a suffix Range
     * (`bytes=-N`): the end of the file is addressable
     * without knowing its size, and a 206 answer then
     * states the total in Content-Range.
     */
    internal suspend fun fetchTail(
        url: String,
        total: Long?,
        cap: Int = TAIL_BYTES,
        stopWhen: ((ByteArray) -> Boolean)? = null
    ): RangeResult? {
        val range = if (total != null) {
            "bytes=${maxOf(0L, total - cap)}-${total - 1}"
        } else {
            "bytes=-$cap"
        }
        val tail = fetchRange(url, range, cap, stopWhen = stopWhen)
            ?: return null
        // A refused tail (200 with a file larger than the
        // cap, or an HTTP error) yields no tail bytes; the
        // caller treats that as no duration, and the empty
        // window parses to null like any other.
        return tail
    }

    /**
     * MP4/MKV tail duration in two stages (see
     * [FIRST_TAIL_BYTES]): the half-megabyte stage first,
     * read only until [parse] succeeds; the full
     * [TAIL_BYTES] stage only when the first arrived whole
     * (or was refused as a 200 the larger cap would fit)
     * and carried no duration. A truncated first stage is
     * a slow host, not a missing duration — a larger
     * window would fare worse, so it retries on the
     * transient clock instead.
     */
    private suspend fun fetchTailParsed(
        url: String,
        total: Long?,
        parse: (ByteArray) -> Long?
    ): ProbeOutcome {
        val first = fetchTail(
            url, total, FIRST_TAIL_BYTES,
            stopWhen = { parse(it) != null }
        ) ?: return ProbeOutcome(
            null, TRANSIENT_FAILURE_TTL_MS
        )
        if (first.bytes.isNotEmpty()) {
            parse(first.bytes)?.let { return ProbeOutcome(it) }
            if (first.truncated) {
                return ProbeOutcome(
                    null, TRANSIENT_FAILURE_TTL_MS
                )
            }
            // The whole file fit the first stage: a larger
            // window is the same bytes.
            val knownTotal = total ?: first.totalBytes
            if (knownTotal != null &&
                knownTotal <= FIRST_TAIL_BYTES
            ) {
                return ProbeOutcome(
                    null, DEFINITIVE_FAILURE_TTL_MS
                )
            }
        } else if (first.code != 200) {
            // Refused/error tail: a larger Range meets the
            // same answer.
            return ProbeOutcome(null, first.failureTtlMs)
        }
        val tail = fetchTail(
            url, total, TAIL_BYTES,
            stopWhen = { parse(it) != null }
        ) ?: return ProbeOutcome(
            null, TRANSIENT_FAILURE_TTL_MS
        )
        if (tail.bytes.isEmpty()) {
            return ProbeOutcome(null, tail.failureTtlMs)
        }
        val duration = parse(tail.bytes)
        return if (duration != null) {
            ProbeOutcome(duration)
        } else {
            ProbeOutcome(
                null,
                if (tail.truncated) {
                    TRANSIENT_FAILURE_TTL_MS
                } else {
                    DEFINITIVE_FAILURE_TTL_MS
                }
            )
        }
    }

    /**
     * End of a [HEAD_BYTES] window at [offset], clamped to
     * the known total: a strict range script answers 416
     * to an end past EOF instead of clamping it, although
     * HEAD and in-file ranges answer fine.
     */
    internal fun windowEnd(offset: Long, total: Long?): Long {
        val end = offset + HEAD_BYTES - 1
        return if (total != null) minOf(end, total - 1) else end
    }

    /**
     * Statuses that refuse the Range header itself, plus
     * redirects OkHttp did not follow (a ranged request
     * bounced where playback's plain GET is served).
     */
    internal val RANGE_REFUSED_CODES = setOf(
        301, 302, 303, 307, 308,
        400, 401, 403, 405, 406, 416, 501
    )

    internal class RangeResult(
        val bytes: ByteArray,
        /** True only for a 206: the server honoured Range. */
        val partial: Boolean,
        val totalBytes: Long?,
        val failureTtlMs: Long = FAILURE_TTL_MS,
        /** HTTP status, when a response arrived at all. */
        val code: Int? = null,
        /**
         * The body read failed part-way (slow host, call
         * timeout) and [bytes] is what arrived: enough to
         * parse when the header was in it, and a failure to
         * parse is transient, never definitive.
         */
        val truncated: Boolean = false
    )

    /**
     * One bounded window. [allowFullBody] (head windows and
     * playlists) accepts a 200 — Range ignored — reading
     * only [cap] bytes and closing, exactly the window a
     * 206 would have sent; the total then comes from
     * Content-Length. Without it (tail/offset windows) a
     * 200 is refused unread unless the whole file fits
     * [cap], in which case the capped body is the file.
     * Null only on transport failure; an HTTP error is an
     * empty result carrying its failure TTL.
     */
    internal suspend fun fetchRange(
        url: String,
        /** Null = a plain GET (the Range-refused fallback). */
        range: String?,
        cap: Int,
        allowFullBody: Boolean = false,
        /** Stop reading once the received bytes satisfy it. */
        stopWhen: ((ByteArray) -> Boolean)? = null
    ): RangeResult? {
        val request = try {
            Request.Builder().url(url)
                .header("User-Agent", browserAppUserAgent)
                .apply {
                    if (range != null) header("Range", range)
                }
                .build()
        } catch (e: IllegalArgumentException) {
            return RangeResult(
                ByteArray(0), false, null,
                DEFINITIVE_FAILURE_TTL_MS
            )
        }
        val response = execute(request) ?: return null
        response.use {
            if (it.code != 206 && it.code != 200) {
                val ttl = when {
                    it.code == 404 || it.code == 410 ->
                        DEFINITIVE_FAILURE_TTL_MS
                    it.code == 408 || it.code == 429 ||
                        it.code >= 500 ->
                        TRANSIENT_FAILURE_TTL_MS
                    // 403 included: a WAF verdict can lift
                    // (VPN toggle, rate window) long before a
                    // definitive half hour is up.
                    else -> FAILURE_TTL_MS
                }
                // A 416 still states the exact total.
                val total = if (it.code == 416) {
                    parseContentRangeTotal(
                        it.header("Content-Range")
                    )
                } else null
                SourceSizeProbe.noteExactSize(url, total)
                return RangeResult(
                    ByteArray(0), false, total, ttl, it.code
                )
            }
            val contentLength = it.header("Content-Length")
                ?.trim()?.toLongOrNull()?.takeIf { length ->
                    length > 0
                }
            val total = parseContentRangeTotal(
                it.header("Content-Range")
            ) ?: if (it.code == 200) contentLength else null
            // The window's stated total is the file's exact
            // size: record it for the size probe, so the row
            // shows size and duration from whichever probe
            // landed, not only when both did.
            SourceSizeProbe.noteExactSize(url, total)
            if (it.code == 200 && !allowFullBody &&
                (contentLength == null || contentLength > cap)
            ) {
                return RangeResult(
                    ByteArray(0), false, contentLength,
                    FAILURE_TTL_MS, it.code
                )
            }
            val read = readCapped(it, cap, stopWhen)
                ?: return null
            // A head/moov window that carries the frame
            // size records it for the teaser-quality probe,
            // so a teaser whose duration probe already read
            // its header needs no second request for its
            // quality. Never throws into this probe.
            TeaserQualityProbe.noteDimensionsFromWindow(
                url, read.bytes
            )
            return RangeResult(
                bytes = read.bytes,
                partial = it.code == 206,
                totalBytes = total,
                code = it.code,
                truncated = read.truncated
            )
        }
    }

    internal class CappedRead(
        val bytes: ByteArray,
        val truncated: Boolean
    )

    /**
     * At most [cap] bytes of the body. A read that fails
     * part-way (a slow host hitting the call timeout
     * mid-window) returns what arrived, marked truncated:
     * the container header is usually in the first bytes,
     * and discarding a nearly-complete window turned a
     * slow-but-working host into no duration at all while
     * HEAD still answered the exact size instantly. Null
     * only when nothing at all could be read. When
     * [stopWhen] is satisfied by the bytes received, the
     * read stops there — the answer is already in hand,
     * and the rest of the window would only hold the
     * permit and the host connection against other rows.
     */
    private fun readCapped(
        response: Response,
        cap: Int,
        stopWhen: ((ByteArray) -> Boolean)? = null
    ): CappedRead? {
        val stream = try {
            response.body?.byteStream()
        } catch (e: Exception) {
            null
        } ?: return null
        return readCappedStream(stream, cap, stopWhen)
    }

    internal fun readCappedStream(
        stream: java.io.InputStream,
        cap: Int,
        stopWhen: ((ByteArray) -> Boolean)? = null
    ): CappedRead? {
        // Grow with what actually arrives instead of
        // allocating the whole cap (2 MB for a tail read)
        // plus a copy, four probes at a time, while the
        // user is only browsing a list.
        val out = ByteArrayOutputStream(minOf(cap, 64 * 1024))
        val chunk = ByteArray(32 * 1024)
        var read = 0
        var nextStopCheck = 64 * 1024
        try {
            while (read < cap) {
                val count = stream.read(
                    chunk, 0, minOf(chunk.size, cap - read)
                )
                if (count < 0) break
                out.write(chunk, 0, count)
                read += count
                if (stopWhen != null && read >= nextStopCheck) {
                    nextStopCheck += 64 * 1024
                    val bytes = out.toByteArray()
                    if (stopWhen(bytes)) {
                        return CappedRead(bytes, truncated = false)
                    }
                }
            }
        } catch (e: Exception) {
            if (read == 0) return null
            return CappedRead(out.toByteArray(), truncated = true)
        }
        return CappedRead(out.toByteArray(), truncated = false)
    }

    private suspend fun execute(request: Request): Response? =
        suspendCancellableCoroutine { continuation ->
            val call = try {
                client.newCall(request)
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation { call.cancel() }
            try {
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (continuation.isActive) {
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                })
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resume(null)
            }
        }

    /** Cached movie duration for [titleKey], or null. */
    fun peekMovie(titleKey: String): Long? {
        synchronized(titleCache) {
            val entry = titleCache[titleKey] ?: return null
            if (entry.failureExpired(System.currentTimeMillis())) {
                titleCache.remove(titleKey)
                return null
            }
            return entry.durationMs
        }
    }

    /**
     * A duration already cached for any of [sources]'
     * non-teaser links, whichever surface probed it.
     */
    fun peekMovieSources(sources: List<Source>): Long? =
        sources.asSequence()
            .filter { !isTrailerQuality(it.quality) }
            .firstNotNullOfOrNull { peek(it.url) }

    /**
     * True when a fresh title failure was reached from
     * exactly [signature]'s candidate set. A refreshed
     * link set is a new question and re-probes at once,
     * instead of inheriting the old links' verdict.
     */
    private fun hasFreshMovieFailure(
        titleKey: String,
        signature: String
    ): Boolean {
        synchronized(titleCache) {
            val entry = titleCache[titleKey] ?: return false
            return entry.durationMs == null &&
                entry.signature == signature &&
                !entry.failureExpired(System.currentTimeMillis())
        }
    }

    /**
     * A movie's real duration from its own links: the
     * representative candidates (never a teaser) are probed
     * in order — each one bounded and URL-cached exactly as
     * an episode probe — until one yields a duration, at
     * most [MAX_MOVIE_CANDIDATES] of them, so one dead or
     * headerless link does not hide a duration another link
     * carries. Null when no candidate knows; nothing is
     * invented. Never throws except on caller cancellation.
     */
    suspend fun movieDurationMs(
        titleKey: String,
        sources: List<Source>,
        priority: ProbePriority = ProbePriority.VISIBLE
    ): Long? {
        peekMovie(titleKey)?.let { return it }
        // A duration another surface already landed for one
        // of this movie's own links — the play/download
        // dialog probing the exact link alone, say — is the
        // movie's duration even when that link was not one
        // of the representative candidates, and even while
        // a title failure from those candidates is fresh:
        // the dialog showed it, the header must not keep
        // hiding it behind the candidates' verdict.
        peekMovieSources(sources)?.let { landed ->
            synchronized(titleCache) {
                titleCache[titleKey] = CacheEntry(
                    landed, System.currentTimeMillis()
                )
            }
            return landed
        }
        val candidates = movieDurationProbeCandidates(sources)
        if (candidates.isEmpty()) return null
        val signature = candidates.joinToString("\n") {
            it.url.trim()
        }
        if (hasFreshMovieFailure(titleKey, signature)) return null
        var duration: Long? = null
        // The title failure lasts as long as its most
        // recoverable candidate failure: if any candidate
        // merely timed out, the title retries on the
        // transient clock, not the definitive one.
        var failureTtlMs = DEFINITIVE_FAILURE_TTL_MS
        for (candidate in candidates) {
            // One bad candidate (malformed URL, dead host)
            // must not hide a duration another link carries,
            // and must never throw into the list row that
            // asked — durationMs already guarantees that;
            // this keeps the guarantee at this layer too.
            val outcome = try {
                durationOutcome(
                    candidate,
                    allowUnknownFormat =
                        sourceContainerFormat(candidate) == null,
                    priority = priority
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ProbeOutcome(null, TRANSIENT_FAILURE_TTL_MS)
            }
            duration = outcome.durationMs
            if (duration != null) break
            failureTtlMs = minOf(failureTtlMs, outcome.failureTtlMs)
        }
        synchronized(titleCache) {
            titleCache[titleKey] = CacheEntry(
                duration, System.currentTimeMillis(),
                failureTtlMs, signature
            )
        }
        return duration
    }

    /**
     * One episode's real duration from its mirror links:
     * the candidates (see [episodeDurationProbeCandidates])
     * are probed in order until one yields a duration, at
     * most [MAX_EPISODE_CANDIDATES] of them. A row used to
     * probe only the first link whose container could
     * carry a duration, so one dead, range-refusing or
     * headerless mirror hid the duration every other
     * mirror carried — while the exact size, probed by
     * HEAD on that same first link, showed fine. An
     * extensionless/signed mirror is a last-tier candidate
     * whose head window is sniffed, exactly as for a movie
     * or a teaser. When the chosen links carry nothing,
     * up to [MAX_EPISODE_FALLBACK_CANDIDATES] of
     * [fallbackSources] (the same episode's other-quality
     * links, which a row does not play but whose runtime
     * is this episode's) are tried before giving up. Null
     * when no candidate knows; nothing is invented. Never
     * throws except on cancellation.
     */
    suspend fun episodeDurationMs(
        sources: List<Source>,
        fallbackSources: List<Source> = emptyList(),
        priority: ProbePriority = ProbePriority.VISIBLE
    ): Long? {
        val chosen = episodeDurationProbeCandidates(sources)
        val chosenUrls = chosen.mapTo(mutableSetOf()) {
            it.url.trim()
        }
        val fallback = episodeDurationProbeCandidates(
            fallbackSources.filter {
                it.url.trim() !in chosenUrls
            }
        ).take(MAX_EPISODE_FALLBACK_CANDIDATES)
        for (candidate in chosen + fallback) {
            val outcome = try {
                durationOutcome(
                    candidate,
                    allowUnknownFormat =
                        sourceContainerFormat(candidate) == null,
                    priority = priority
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ProbeOutcome(null, TRANSIENT_FAILURE_TTL_MS)
            }
            outcome.durationMs?.let { return it }
        }
        return null
    }

    /**
     * Test seam: forget every cached verdict, including the
     * persisted store's in-process state — as a fresh process
     * would see it, so a test can re-initialise the store
     * over the same file and prove restart survival.
     */
    internal fun clearCacheForTest() {
        synchronized(cache) { cache.clear() }
        synchronized(titleCache) { titleCache.clear() }
        inFlight.clear()
        ProbeResultCache.resetForTest()
    }
}

/**
 * The links worth probing for a movie's duration, best
 * first. A teaser is never a candidate — its runtime is
 * not the film's. A link naming no container at all
 * (extensionless/signed URL, unknown API type) is a
 * last-tier candidate: its head window is sniffed, so a
 * real container behind it still answers. Among named
 * containers, ones whose header carries the duration
 * (MP4/MKV/AVI/…) and whose size the catalogue states go
 * before playlists; a header container of unknown size
 * goes after a playlist (whose exact EXTINF/manifest sum
 * is the cheaper, surer answer) but before containers
 * needing a head-to-tail span or optional metadata
 * (TS/FLV/Ogg); within a tier the smallest
 * known file goes first (its header answers fastest and
 * a tail read is the same bounded cap whatever the
 * file), then the lowest named quality, then the
 * catalogue's own order. Duplicate URLs collapse to one
 * candidate, and the capped set is picked for
 * host/format diversity after the best link, so one dead
 * host or one headerless format does not burn every
 * candidate slot.
 */
internal fun movieDurationProbeCandidates(
    sources: List<Source>
): List<Source> = durationProbeCandidates(
    sources,
    EpisodeDurationProbe.MAX_MOVIE_CANDIDATES,
    excludeTeasers = true,
    smallestFirst = true
)

/**
 * The mirror links worth probing for one episode's
 * duration, best first: the same tiers as a movie's, but
 * the catalogue's own mirror order is kept within a tier
 * (episode sizes are per-quality approximations copied to
 * every mirror, so they cannot rank mirrors), and no
 * link is excluded as a teaser — an episode's links are
 * the episode. Capped and diversity-picked like a
 * movie's, so one dead mirror does not hide the duration
 * another carries.
 */
internal fun episodeDurationProbeCandidates(
    sources: List<Source>
): List<Source> = durationProbeCandidates(
    sources,
    EpisodeDurationProbe.MAX_EPISODE_CANDIDATES,
    excludeTeasers = false,
    smallestFirst = false
)

private fun durationProbeCandidates(
    sources: List<Source>,
    maxCandidates: Int,
    excludeTeasers: Boolean,
    smallestFirst: Boolean
): List<Source> {
    fun knownSize(source: Source): Long? =
        (source.size ?: source.sizeMax)?.takeIf { it > 0 }
    fun qualityRank(source: Source): Int {
        val label = source.quality.lowercase()
        return when {
            "8k" in label -> 4320
            "4k" in label || "uhd" in label -> 2160
            else -> Regex("""(?<!\d)(\d{3,4})(?!\d)""")
                .find(label)?.groupValues?.get(1)?.toIntOrNull()
                ?: Int.MAX_VALUE
        }
    }
    // Scaled by two so a movie's unknown-size header
    // container can sit between playlists (2) and the
    // span/optional-metadata containers (4) at 3, while
    // a known-size header container (0) still leads and
    // an unknown-format link (6) still trails. Episodes
    // keep mirror order (smallestFirst false), so their
    // ranking is the plain tier order.
    fun rank(source: Source): Int {
        val tier = when (sourceContainerFormat(source)) {
            null -> 3
            "M3U8", "MPD" -> 1
            "TS", "M2TS", "MPG", "MPEG", "FLV",
            "OGV", "OGG", "OPUS" -> 2
            else -> 0
        }
        return if (smallestFirst && tier == 0 &&
            knownSize(source) == null
        ) {
            3
        } else {
            tier * 2
        }
    }
    fun hostOf(source: Source): String =
        source.url.trim()
            .substringAfter("://", "")
            .substringBefore('/')
            .substringAfterLast('@')
            .substringBefore(':')
            .lowercase()
    val ranked = sources
        .filter { !excludeTeasers || !isTrailerQuality(it.quality) }
        .filter {
            it.url.isNotBlank() &&
                (EpisodeDurationProbe.canProbe(it) ||
                    sourceContainerFormat(it) == null)
        }
        .distinctBy { it.url.trim() }
        .withIndex()
        .sortedWith(
            compareBy<IndexedValue<Source>> { rank(it.value) }
                .thenBy {
                    if (smallestFirst) {
                        knownSize(it.value) == null
                    } else {
                        false
                    }
                }
                .thenBy {
                    if (smallestFirst) {
                        knownSize(it.value) ?: Long.MAX_VALUE
                    } else {
                        0L
                    }
                }
                .thenBy {
                    if (smallestFirst) {
                        qualityRank(it.value)
                    } else {
                        0
                    }
                }
                .thenBy { it.index }
        )
        .map { it.value }
    if (ranked.size <= maxCandidates) {
        return ranked
    }
    val picked = mutableListOf(ranked.first())
    val rest = ranked.drop(1).toMutableList()
    while (picked.size < maxCandidates && rest.isNotEmpty()) {
        val next = rest.firstOrNull { candidate ->
            picked.none { hostOf(it) == hostOf(candidate) }
        } ?: rest.firstOrNull { candidate ->
            picked.none {
                sourceContainerFormat(it) ==
                    sourceContainerFormat(candidate)
            }
        } ?: rest.first()
        picked += next
        rest.remove(next)
    }
    return picked
}

/**
 * A title's display duration («1h 27m» shape, digits
 * localised by the caller) in priority order: the
 * catalogue/description value when it really is a runtime
 * (a passthrough fragment such as «نامشخص» is not), then
 * playback history's measured duration, then the probed
 * duration. Null when none of them knows — the surface
 * shows nothing rather than a guess.
 */
fun resolveDurationText(
    apiDuration: String?,
    historyDurationMs: Long?,
    probedDurationMs: Long?
): String? {
    // A bare "100" is the provider's unknown-placeholder
    // (see CatalogueParsing), "0m" is unknown spelled as a
    // runtime, and an absurd total is a leaked non-duration
    // field: none of them is a runtime, and each used to
    // disable the probe that would have found the real
    // one, leaving the details header with no duration.
    val api = formatDuration(apiDuration)?.takeIf { formatted ->
        if (apiDuration?.trim() == "100") {
            false
        } else {
            val match = Regex(
                """^(?:(\d+)h(?: (\d+)m)?|(\d+)m)$"""
            ).matchEntire(formatted)
            val minutes = match?.let {
                (it.groupValues[1].toLongOrNull() ?: 0L) * 60L +
                    (it.groupValues[2].toLongOrNull() ?: 0L) +
                    (it.groupValues[3].toLongOrNull() ?: 0L)
            }
            minutes != null && minutes in 1L..720L
        }
    }
    if (api != null) return api
    return formatProbedDurationMs(
        historyDurationMs?.takeIf { it > 0 } ?: probedDurationMs
    )
}

/**
 * Duration of [source] once probed, null until then (and
 * forever on failure). [knownDurationMs] — a real duration
 * the app already holds, e.g. from playback history — wins
 * and no probe runs. Non-blocking: the row renders without
 * a duration first and gains it when the probe lands; a
 * cached verdict shows on the first frame.
 *
 * [allowUnknownFormat] is for a single link card whose
 * duration has no other witness — a teaser: its URL is
 * often extensionless/signed with an unknown API type, and
 * the named-container gate alone left such a teaser with
 * no duration at all (and, when its size probe was refused
 * too, no exact size either, because this probe's Range
 * answer is what records that total). Like a movie
 * candidate, the head window is sniffed instead; a known
 * container with no readable duration still never probes.
 *
 * A null verdict is retried while the row stays composed
 * (bounded, on the transient-failure clock): a probe that
 * timed out, queued behind other rows and was cancelled,
 * or landed during a VPN toggle used to leave the row
 * durationless until it left and re-entered composition,
 * although the failure cache would have allowed a retry
 * a minute later. Retries that hit a fresh failure cache
 * cost no request.
 */
@Composable
fun rememberSourceDurationMs(
    source: Source?,
    enabled: Boolean,
    knownDurationMs: Long? = null,
    allowUnknownFormat: Boolean = false
): Long? {
    val url = source?.url?.trim().orEmpty()
    val probeable = enabled && source != null &&
        (EpisodeDurationProbe.canProbe(source) ||
            (allowUnknownFormat &&
                sourceContainerFormat(source) == null))
    var probed by remember(url, probeable) {
        mutableStateOf(
            if (probeable) EpisodeDurationProbe.peek(url) else null
        )
    }
    LaunchedEffect(url, probeable) {
        if (probeable && source != null) {
            var attempts = 0
            while (probed == null && attempts < PROBE_RETRY_ATTEMPTS) {
                if (attempts > 0) delay(PROBE_RETRY_DELAY_MS)
                // Another surface may have landed it meanwhile.
                probed = EpisodeDurationProbe.peek(url)
                if (probed != null) break
                // The probe itself never throws (see
                // durationMs); this guard keeps even an
                // unforeseen probe failure from crashing
                // composition — the row simply shows no
                // duration.
                probed = try {
                    EpisodeDurationProbe.durationMs(
                        source, allowUnknownFormat
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                attempts++
            }
        }
    }
    return knownDurationMs?.takeIf { it > 0 } ?: probed
}

/** Retries of a null verdict while a row stays composed. */
private const val PROBE_RETRY_ATTEMPTS = 10
private const val PROBE_RETRY_DELAY_MS = 21_000L

/**
 * One episode's duration once probed, from its mirror
 * [sources] in candidate order (see
 * [EpisodeDurationProbe.episodeDurationMs]) — not only
 * the first mirror, whose failure used to hide the
 * duration the others carried. Null until it lands;
 * retried while composed exactly like
 * [rememberSourceDurationMs].
 */
@Composable
fun rememberEpisodeDurationMs(
    sources: List<Source>,
    enabled: Boolean,
    knownDurationMs: Long? = null,
    fallbackSources: List<Source> = emptyList()
): Long? {
    val urls = (sources + fallbackSources)
        .joinToString("\n") { it.url.trim() }
    var probed by remember(urls, enabled) {
        mutableStateOf<Long?>(
            if (enabled) {
                episodeDurationProbeCandidates(
                    sources + fallbackSources
                ).firstNotNullOfOrNull {
                    EpisodeDurationProbe.peek(it.url)
                }
            } else {
                null
            }
        )
    }
    LaunchedEffect(urls, enabled) {
        if (enabled && sources.isNotEmpty()) {
            var attempts = 0
            while (probed == null && attempts < PROBE_RETRY_ATTEMPTS) {
                if (attempts > 0) delay(PROBE_RETRY_DELAY_MS)
                probed = try {
                    EpisodeDurationProbe.episodeDurationMs(
                        sources, fallbackSources
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                attempts++
            }
        }
    }
    return knownDurationMs?.takeIf { it > 0 } ?: probed
}

/**
 * A movie's probed duration once it lands, null until then
 * (and forever on failure): one representative non-teaser
 * link is probed (see [movieDurationProbeCandidates]) and
 * the verdict is cached by [titleKey] as well as by URL,
 * so the header, sheet and list rows share it.
 * [knownDurationMs] — playback history's measured duration
 * — wins and no probe runs; callers pass [enabled] false
 * when the catalogue already carries a real runtime.
 * Non-blocking, exactly like the episode probe, including
 * the bounded retry while composed: a details screen left
 * open through a transient failure gains its duration
 * instead of keeping the first verdict forever.
 */
@Composable
fun rememberMovieDurationMs(
    titleKey: String,
    sources: List<Source>,
    enabled: Boolean,
    knownDurationMs: Long? = null
): Long? {
    val urls = sources.joinToString("\n") { it.url.trim() }
    var probed by remember(titleKey, urls, enabled) {
        mutableStateOf(
            if (enabled) {
                EpisodeDurationProbe.peekMovie(titleKey)
                    ?: EpisodeDurationProbe
                        .peekMovieSources(sources)
            } else {
                null
            }
        )
    }
    LaunchedEffect(titleKey, urls, enabled) {
        if (enabled && sources.isNotEmpty()) {
            var attempts = 0
            while (probed == null && attempts < PROBE_RETRY_ATTEMPTS) {
                if (attempts > 0) delay(PROBE_RETRY_DELAY_MS)
                probed = EpisodeDurationProbe.peekMovie(titleKey)
                    ?: EpisodeDurationProbe
                        .peekMovieSources(sources)
                if (probed != null) break
                probed = try {
                    EpisodeDurationProbe.movieDurationMs(
                        titleKey, sources
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                attempts++
            }
        }
    }
    return knownDurationMs?.takeIf { it > 0 } ?: probed
}

// --- Pure container parsers (unit-tested on synthetic bytes) ---

/**
 * Sane bounds: reject parse noise, never guess. The floor
 * is one second, not twenty — a teaser is legitimately
 * shorter than that (a 21.8 MB MP4 teaser showed its
 * exact size and no duration), and the structural
 * validation in each parser is what keeps noise out.
 */
private fun saneDurationMs(seconds: Double): Long? {
    if (!seconds.isFinite() || seconds < 1.0 ||
        seconds > 12.0 * 3600.0
    ) return null
    return (seconds * 1000.0).toLong()
}

/** Dispatch on the bytes' own magic, not the extension. */
internal fun parseContainerDurationMs(bytes: ByteArray): Long? = when {
    isEbml(bytes) -> parseMatroskaDurationMs(bytes)
    isMp4Family(bytes) -> parseMp4DurationMs(bytes)
    isAvi(bytes) -> parseAviDurationMs(bytes)
    isAsf(bytes) -> parseAsfDurationMs(bytes)
    isFlv(bytes) -> parseFlvDurationMs(bytes)
    isHlsPlaylist(bytes) -> parseHlsDurationMs(bytes)
    isMpd(bytes) -> parseMpdDurationMs(bytes)
    else -> null
}

/**
 * True when a head window's bytes already carry the real
 * duration, so the bounded read can stop instead of
 * draining the whole window. Matroska requires the whole
 * Info element (a Duration read before its
 * TimestampScale sibling arrived would scale wrong);
 * MP4 requires the movie header itself, not only a track
 * header that a later `mvhd` would supersede.
 */
internal fun headDurationParseable(bytes: ByteArray): Boolean =
    when {
        isEbml(bytes) ->
            parseMatroskaInfoWindowMs(bytes) != null
        isMp4Family(bytes) ->
            indexOfAscii(bytes, "mvhd", 0) >= 0 &&
                parseMp4DurationMs(bytes) != null
        else -> parseContainerDurationMs(bytes) != null
    }

internal fun isEbml(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
        bytes[0] == 0x1A.toByte() && bytes[1] == 0x45.toByte() &&
        bytes[2] == 0xDF.toByte() && bytes[3] == 0xA3.toByte()

private val MP4_FIRST_BOX_TYPES = setOf(
    "ftyp", "styp", "moov", "mdat", "free", "skip",
    "wide", "pnot", "moof", "sidx", "uuid"
)

/**
 * MP4-family magic: a sane first box whose type is one a
 * real file can start with. `ftyp` is the common case,
 * but QuickTime-era and some muxer layouts start with
 * `wide`, `free`, `mdat` or `moov` — requiring `ftyp`
 * made those files unrecognised, so no tail/moov window
 * was ever fetched and the row showed the exact size
 * (HEAD) with no duration. The declared box size must be
 * sane, and random data starting with a coincidental type
 * word must not count: an `ftyp`/`styp` first box proves
 * itself by its printable major brand, while any other
 * first box needs a printable second box type when that
 * header is inside the window. (Requiring the second
 * type for `ftyp` too rejected real non-faststart files
 * whose next box type is not plain printable ASCII, so
 * no tail window was ever fetched for them.)
 */
internal fun isMp4Family(bytes: ByteArray): Boolean {
    if (bytes.size < 8) return false
    val size32 = u32be(bytes, 0) ?: return false
    val type = bytes.copyOfRange(4, 8).toString(Charsets.US_ASCII)
    if (type !in MP4_FIRST_BOX_TYPES) return false
    val headerSize = when (size32) {
        1L -> 16L // 64-bit largesize
        0L -> 8L // extends to EOF
        else -> {
            if (size32 < 8) return false
            8L
        }
    }
    if (size32 == 1L) {
        val largeSize = u64be(bytes, 8) ?: return false
        if (largeSize < headerSize) return false
    }
    val boxSize = when (size32) {
        1L -> u64be(bytes, 8) ?: return false
        0L -> Long.MAX_VALUE
        else -> size32
    }
    // ftyp/styp: size + type + major brand + minor
    // version is at least 16 bytes, and the brand
    // («isom», «mp42», «M4V », «qt  »…) is printable
    // ASCII — that, not whatever box follows, is the
    // magic. A largesize (size32 == 1) or to-EOF
    // (size32 == 0) ftyp has no brand at offset 8.
    if ((type == "ftyp" || type == "styp") &&
        size32 >= 16 && bytes.size >= 12
    ) {
        val brand = bytes.copyOfRange(8, 12)
            .toString(Charsets.US_ASCII)
        if (brand.all { it.code in 0x20..0x7E }) return true
    }
    if (boxSize in 8..(bytes.size - 8).toLong()) {
        val secondType = bytes.copyOfRange(
            boxSize.toInt() + 4, boxSize.toInt() + 8
        ).toString(Charsets.US_ASCII)
        if (!secondType.all { it.code in 0x20..0x7E }) {
            return false
        }
    }
    return true
}

internal fun isAvi(bytes: ByteArray): Boolean =
    bytes.size >= 12 &&
        bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
        bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII)
            .let { it == "AVI " || it == "AVIX" }

internal fun isHlsPlaylist(bytes: ByteArray): Boolean =
    bytes.toString(Charsets.UTF_8).trimStart()
        .startsWith("#EXTM3U")

internal fun u32be(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return ((bytes[offset].toLong() and 0xFF) shl 24) or
        ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
        ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
        (bytes[offset + 3].toLong() and 0xFF)
}

private fun u64be(bytes: ByteArray, offset: Int): Long? {
    val high = u32be(bytes, offset) ?: return null
    val low = u32be(bytes, offset + 4) ?: return null
    if (high > (Long.MAX_VALUE shr 32)) return null
    return (high shl 32) or low
}

private fun u32le(bytes: ByteArray, offset: Int): Long? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return (bytes[offset].toLong() and 0xFF) or
        ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
        ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
        ((bytes[offset + 3].toLong() and 0xFF) shl 24)
}

/**
 * MP4/MOV duration from an `mvhd`/`mdhd` box found anywhere
 * in [bytes] (head, moov or tail window): the box size
 * before the type and the version/timescale sanity checks
 * keep a stray "mvhd" byte pattern inside media data from
 * counting. The longest sane track/movie duration wins.
 *
 * A fragmented MP4 (and some streaming muxers) states a
 * zero `mvhd`/`mdhd` duration: the real runtime then sits
 * in `tkhd` (per track) or `mvex`/`mehd` (the fragment
 * duration), both in the movie timescale the `mvhd` does
 * state, so those are read as a fallback whenever the
 * `mvhd` timescale is known.
 */
internal fun parseMp4DurationMs(bytes: ByteArray): Long? {
    var best: Long? = null
    var movieTimescale: Long? = null
    fun consider(ms: Long?) {
        if (ms == null) return
        val current = best
        if (current == null || ms > current) best = ms
    }
    for (type in listOf("mvhd", "mdhd")) {
        var from = 0
        while (true) {
            val at = indexOfAscii(bytes, type, from)
            if (at < 0) break
            from = at + 4
            // Box header: 4-byte size, then the type at [at].
            val boxSize = u32be(bytes, at - 4) ?: continue
            if (boxSize < 32 || boxSize > 256) continue
            val content = at + 4
            if (content >= bytes.size) continue
            val version = bytes[content].toInt() and 0xFF
            val timescale: Long
            val duration: Long
            when (version) {
                0 -> {
                    timescale = u32be(bytes, content + 12) ?: continue
                    duration = u32be(bytes, content + 16) ?: continue
                }
                1 -> {
                    timescale = u32be(bytes, content + 20) ?: continue
                    duration = u64be(bytes, content + 24) ?: continue
                }
                else -> continue
            }
            if (timescale <= 0 || timescale > 10_000_000L) continue
            if (type == "mvhd" && movieTimescale == null) {
                movieTimescale = timescale
            }
            if (duration <= 0) continue
            consider(
                saneDurationMs(
                    duration.toDouble() / timescale.toDouble()
                )
            )
        }
    }
    val timescale = movieTimescale ?: return best
    // tkhd: duration in the movie timescale, after the
    // track id and reserved word (v0) or the 64-bit
    // timestamps (v1).
    var from = 0
    while (true) {
        val at = indexOfAscii(bytes, "tkhd", from)
        if (at < 0) break
        from = at + 4
        val boxSize = u32be(bytes, at - 4) ?: continue
        if (boxSize < 80 || boxSize > 256) continue
        val content = at + 4
        if (content >= bytes.size) continue
        val duration = when (bytes[content].toInt() and 0xFF) {
            0 -> u32be(bytes, content + 20)
            1 -> u64be(bytes, content + 28)
            else -> null
        } ?: continue
        if (duration <= 0) continue
        consider(
            saneDurationMs(
                duration.toDouble() / timescale.toDouble()
            )
        )
    }
    // mehd: the fragmented file's total fragment duration,
    // in the movie timescale, right after version/flags.
    from = 0
    while (true) {
        val at = indexOfAscii(bytes, "mehd", from)
        if (at < 0) break
        from = at + 4
        val boxSize = u32be(bytes, at - 4) ?: continue
        if (boxSize < 16 || boxSize > 64) continue
        val content = at + 4
        if (content >= bytes.size) continue
        val duration = when (bytes[content].toInt() and 0xFF) {
            0 -> u32be(bytes, content + 4)
            1 -> u64be(bytes, content + 4)
            else -> null
        } ?: continue
        if (duration <= 0) continue
        consider(
            saneDurationMs(
                duration.toDouble() / timescale.toDouble()
            )
        )
    }
    return best
}

internal fun indexOfAscii(
    bytes: ByteArray,
    needle: String,
    from: Int
): Int {
    val pattern = needle.toByteArray(Charsets.US_ASCII)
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

/**
 * MKV/WebM duration: EBML Segment > Info > Duration
 * (float, in TimestampScale units). Walks element headers
 * only, skipping payloads by their declared size; an
 * element running past the buffer, an unknown-size element
 * before Info, or a Cluster before Info ends the search
 * with null — the Info element is at the front of every
 * normally-muxed file.
 */
internal fun parseMatroskaDurationMs(bytes: ByteArray): Long? {
    if (!isEbml(bytes)) return null
    var timestampScale = 1_000_000L
    var durationUnits: Double? = null

    // One EBML element header at [offset]: id, payload size
    // (null = unknown size), and where the payload starts.
    fun header(offset: Int): Triple<Long, Long?, Int>? {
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
                value = (value shl 8) or
                    (bytes[at + i].toLong() and 0xFF)
            }
            return value to length
        }
        val (id, idLength) = vint(offset, keepMarker = true)
            ?: return null
        val (size, sizeLength) = vint(offset + idLength, false)
            ?: return null
        val unknown = size == (1L shl (7 * sizeLength)) - 1
        return Triple(
            id,
            if (unknown) null else size,
            offset + idLength + sizeLength
        )
    }

    // Walk [start, end) looking for Info; returns its payload
    // range, or null. Segment is entered, everything else
    // skipped; Cluster means Info is not coming.
    fun findInfo(start: Int, end: Int, depth: Int = 0): IntRange? {
        // A crafted/corrupt head nesting Segment inside
        // Segment must end the search, not recurse until the
        // stack overflows inside a list row's probe.
        if (depth > 4) return null
        var offset = start
        while (offset < end) {
            val (id, size, payload) = header(offset) ?: return null
            when (id) {
                0x1549A966L -> { // Info
                    val infoEnd = if (size == null) {
                        end
                    } else {
                        minOf(end.toLong(), payload + size).toInt()
                    }
                    return payload until infoEnd
                }
                0x18538067L -> { // Segment: enter it
                    val segmentEnd = if (size == null) {
                        end
                    } else {
                        minOf(end.toLong(), payload + size).toInt()
                    }
                    return findInfo(payload, segmentEnd, depth + 1)
                }
                0x1F43B675L -> return null // Cluster
                else -> {
                    if (size == null) return null
                    val next = payload + size
                    if (next <= offset || next > end) return null
                    offset = next.toInt()
                }
            }
        }
        return null
    }

    val info = findInfo(0, bytes.size) ?: return null
    var offset = info.first
    while (offset <= info.last) {
        val (id, size, payload) = header(offset) ?: break
        if (size == null) break
        val next = payload + size
        if (next <= offset || next > bytes.size) break
        when (id) {
            0x2AD7B1L -> { // TimestampScale (uint, nanoseconds)
                var value = 0L
                // A uint wider than 8 bytes is corrupt; reading
                // it would overflow the scale into nonsense.
                if (size in 1..8) {
                    for (i in 0 until size.toInt()) {
                        value = (value shl 8) or
                            (bytes[payload + i].toLong() and 0xFF)
                    }
                    if (value > 0) timestampScale = value
                }
            }
            0x4489L -> { // Duration (float32 / float64)
                durationUnits = when (size) {
                    4L -> u32be(bytes, payload)?.let {
                        java.lang.Float.intBitsToFloat(it.toInt())
                            .toDouble()
                    }
                    8L -> u64be(bytes, payload)?.let {
                        java.lang.Double.longBitsToDouble(it)
                    }
                    else -> null
                }
            }
        }
        offset = next.toInt()
    }
    val units = durationUnits ?: return null
    return saneDurationMs(units * timestampScale / 1_000_000_000.0)
}

/**
 * AVI duration: the `avih` main header's
 * microseconds-per-frame x total frames, and each stream
 * header's length x scale / rate — OpenDML files can
 * state a zero or first-chunk-only frame count in `avih`
 * while the video `strh` carries the whole stream. The
 * longest sane candidate wins; a chunk whose size/type
 * framing does not check out does not count.
 */
internal fun parseAviDurationMs(bytes: ByteArray): Long? {
    if (!isAvi(bytes)) return null
    var best: Long? = null
    fun consider(ms: Long?) {
        if (ms == null) return
        val current = best
        if (current == null || ms > current) best = ms
    }
    val avihAt = indexOfAscii(bytes, "avih", 0)
    if (avihAt >= 0) {
        // Chunk layout: type, 4-byte size, then the content.
        val content = avihAt + 8
        val microSecPerFrame = u32le(bytes, content)
        val totalFrames = u32le(bytes, content + 16)
        if (microSecPerFrame != null && totalFrames != null &&
            microSecPerFrame > 0 && totalFrames > 0
        ) {
            consider(
                saneDurationMs(
                    microSecPerFrame.toDouble() *
                        totalFrames / 1_000_000.0
                )
            )
        }
    }
    var from = 0
    while (true) {
        val at = indexOfAscii(bytes, "strh", from)
        if (at < 0) break
        from = at + 4
        val chunkSize = u32le(bytes, at + 4) ?: continue
        if (chunkSize < 56 || chunkSize > 256) continue
        val content = at + 8
        if (content + 36 > bytes.size) continue
        val streamType = bytes.copyOfRange(content, content + 4)
            .toString(Charsets.US_ASCII)
        if (streamType != "vids" && streamType != "auds") continue
        // AVISTREAMHEADER: scale at +20, rate at +24,
        // length (in scale units) at +32.
        val scale = u32le(bytes, content + 20) ?: continue
        val rate = u32le(bytes, content + 24) ?: continue
        val length = u32le(bytes, content + 32) ?: continue
        if (scale <= 0 || rate <= 0 || length <= 0) continue
        consider(
            saneDurationMs(
                length.toDouble() * scale / rate
            )
        )
    }
    return best
}

/**
 * HLS VOD duration: summed #EXTINF of a finished playlist.
 * A master playlist (no #EXTINF) or a live window (no
 * #EXT-X-ENDLIST) yields null.
 */
internal fun parseHlsDurationMs(bytes: ByteArray): Long? {
    val text = bytes.toString(Charsets.UTF_8)
    if (!text.trimStart().startsWith("#EXTM3U")) return null
    // A finished playlist states #EXT-X-ENDLIST; some VOD
    // packagers state PLAYLIST-TYPE:VOD and omit it. A
    // live window states neither, and its sum is not a
    // duration.
    if (!text.contains("#EXT-X-ENDLIST") &&
        !text.contains("#EXT-X-PLAYLIST-TYPE:VOD")
    ) return null
    var totalSeconds = 0.0
    var segments = 0
    for (line in text.lineSequence()) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("#EXTINF:")) continue
        val value = trimmed.removePrefix("#EXTINF:")
            .substringBefore(',').trim().toDoubleOrNull()
            ?: return null
        if (value < 0) return null
        totalSeconds += value
        segments++
    }
    if (segments == 0) return null
    return saneDurationMs(totalSeconds)
}

/**
 * Display form of a probed/known duration beside the size:
 * «42m» / «1h 5m», digits localised by the caller. Null for
 * a non-positive value; a real sub-minute video still
 * reads «1m», never «0m».
 */
fun formatProbedDurationMs(durationMs: Long?): String? {
    if (durationMs == null || durationMs <= 0) return null
    val minutes = maxOf(1L, (durationMs + 30_000L) / 60_000L)
    return com.namaplay.app.data.model.formatDurationMinutes(
        minutes.toInt()
    )
}

/** [formatProbedDurationMs] for an episode row. */
fun formatEpisodeDurationMs(durationMs: Long?): String? =
    formatProbedDurationMs(durationMs)
