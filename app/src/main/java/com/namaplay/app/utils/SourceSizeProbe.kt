package com.namaplay.app.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.isTrailerQuality
import java.util.concurrent.TimeUnit
import java.io.IOException
import kotlin.coroutines.resume
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Round 122 — exact file size for one source, probed from the
 * file server itself.
 *
 * Why: a teaser's label is usually just «تیزر» with no numeric
 * quality, so the description's حجم sizes (keyed by numeric
 * quality) never attach to it; and a series description states
 * ONE size/range per quality, which used to be copied onto
 * every episode and rendered as if exact. The honest fix is
 * the file's own length: HEAD Content-Length first, and when
 * HEAD is refused or carries no length, a bounded 1-byte Range
 * GET. Every honest exact answer that GET can carry counts:
 * a 206 Content-Range total, a 416 Content-Range total, and
 * — the Range-ignored case that used to be discarded — a 200
 * Content-Length, which is the whole file's length stated in
 * the headers; the body is closed unread either way, so
 * accepting it downloads nothing. When a WAF refuses HEAD
 * and Range outright (the file itself plays fine), one plain
 * GET is tried for its Content-Length header alone, body
 * likewise closed unread. Any failure (offline, 404, no
 * length anywhere) returns null and the caller keeps
 * whatever it already showed — the approximate per-quality
 * size/range for episodes, nothing for a teaser. A size is
 * never invented.
 *
 * Probing is non-blocking (IO dispatcher), bounded to
 * [MAX_CONCURRENT] in flight however many visible rows ask at
 * once, and cached by normalised URL: successes for the
 * process and persisted across restarts ([ProbeResultCache]),
 * failures for a TTL by kind (a stall/timeout retries far
 * sooner than a link that is gone) so a dead link is not
 * re-probed on every scroll pass but can recover later.
 * Visible rows queue ahead of background prefetch
 * ([ProbePriority]); a visible row joining a probe that
 * prefetch started promotes it. The duration probe's Range
 * answers carry the same total and are recorded here too
 * ([noteExactSize]), so an episode row does not need both
 * probes to land for its size to show — and a background
 * size request for a URL whose duration probe is already in
 * flight waits for that probe's headers instead of issuing
 * a duplicate request for the same file.
 */
object SourceSizeProbe {

    internal const val MAX_CONCURRENT = 4
    private const val MAX_CACHE_ENTRIES = 256

    // Failure lifetimes by kind, as in EpisodeDurationProbe:
    // a timeout/5xx may succeed a minute later (the uniform
    // five minutes used to keep every row sizeless long after
    // a stall or VPN toggle had passed); a link that is gone
    // is not re-probed for half an hour.
    internal const val TRANSIENT_FAILURE_TTL_MS = 20_000L
    private const val FAILURE_TTL_MS = 5 * 60_000L
    internal const val DEFINITIVE_FAILURE_TTL_MS = 30 * 60_000L

    private val permits = PriorityGate(MAX_CONCURRENT)

    // Detached, shared per URL, like EpisodeDurationProbe:
    // a row scrolling away must not cancel a size probe
    // other rows are waiting on, and duplicates queue
    // behind one probe instead of each taking a permit.
    private val probeScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight =
        ConcurrentHashMap<String, Deferred<Long?>>()

    private class CacheEntry(
        val bytes: Long?,
        val atMs: Long,
        val failureTtlMs: Long = FAILURE_TTL_MS
    ) {
        fun failureExpired(nowMs: Long): Boolean =
            bytes == null && nowMs - atMs >= failureTtlMs
    }

    /** One probe verdict: a size, or why there is none. */
    private class ProbeOutcome(
        val bytes: Long?,
        val failureTtlMs: Long = FAILURE_TTL_MS
    )

    // Access-ordered, bounded; guarded by synchronized(cache).
    private val cache = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CacheEntry>?
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /** Cached exact size for [url], or null when unknown/expired-failure. */
    fun peek(url: String): Long? = peekKey(normalizeProbeUrl(url))

    private fun peekKey(key: String): Long? {
        synchronized(cache) {
            val entry = cache[key]
            if (entry?.bytes != null) return entry.bytes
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
        val persisted = ProbeResultCache.sizeFor(key) ?: return null
        synchronized(cache) {
            if (cache[key]?.bytes == null) {
                cache[key] =
                    CacheEntry(persisted, System.currentTimeMillis())
            }
            return cache[key]?.bytes ?: persisted
        }
    }

    private fun hasFreshFailure(key: String): Boolean {
        synchronized(cache) {
            val entry = cache[key] ?: return false
            return entry.bytes == null &&
                !entry.failureExpired(System.currentTimeMillis())
        }
    }

    private fun store(
        key: String,
        bytes: Long?,
        failureTtlMs: Long = FAILURE_TTL_MS
    ) {
        if (bytes != null) {
            synchronized(cache) {
                cache[key] = CacheEntry(
                    bytes, System.currentTimeMillis(), failureTtlMs
                )
            }
            ProbeResultCache.recordSize(key, bytes)
            return
        }
        // A failure never overwrites a success another probe
        // recorded for the same URL meanwhile, in memory or
        // persisted by an earlier process; failures themselves
        // are never persisted (see ProbeResultCache).
        if (peekKey(key) != null) return
        synchronized(cache) {
            if (cache[key]?.bytes != null) return
            cache[key] = CacheEntry(
                null, System.currentTimeMillis(), failureTtlMs
            )
        }
    }

    /**
     * An exact total another probe already read from this
     * URL's own response headers (the duration probe's Range
     * windows carry Content-Range/Content-Length): record it
     * so the size shows even when this probe's own HEAD/Range
     * was refused or is still queued. Only a positive total
     * counts, and a recorded success is never replaced by a
     * failure verdict racing it.
     */
    internal fun noteExactSize(url: String, bytes: Long?) {
        if (bytes == null || bytes <= 0) return
        val key = normalizeProbeUrl(url)
        if (key.isEmpty()) return
        synchronized(cache) {
            if (cache[key]?.bytes == null) {
                cache[key] =
                    CacheEntry(bytes, System.currentTimeMillis())
            }
        }
        ProbeResultCache.recordSize(key, bytes)
    }

    /**
     * Cache identity (round 138): a verdict reached under one
     * User-Agent must not answer for another — a cast-photo
     * host that 403s the browser UA may serve the descriptive
     * one, and vice versa. The default-UA entry keeps the bare
     * URL key [peek] has always used.
     */
    private fun cacheKey(url: String, userAgent: String?): String {
        val normalized = normalizeProbeUrl(url)
        return if (userAgent == null) normalized
        else "$normalized\n$userAgent"
    }

    /**
     * Exact byte length of [url], or null when it cannot be
     * derived. Never throws except on caller cancellation.
     *
     * [userAgent] (round 138, optional): sent instead of the
     * default browser-like UA — the fullscreen image viewer's
     * quality dialog passes the descriptive app UA for
     * cast/crew photo hosts (Wikimedia/TVMaze), which reject
     * generic UAs. Null keeps the download engine's UA, so
     * existing source-size probes are unchanged.
     *
     * [priority]: visible rows (the default) queue ahead of
     * background prefetch; joining a probe prefetch started
     * promotes it instead of waiting behind the prefetch queue.
     */
    suspend fun exactSize(
        url: String,
        userAgent: String? = null,
        priority: ProbePriority = ProbePriority.VISIBLE
    ): Long? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) return null
        val key = cacheKey(trimmed, userAgent)
        peekKey(key)?.let { return it }
        // A persisted success may still be loading at cold
        // start; it answers without a request, so wait for
        // the (bounded, local) load before any network work.
        ProbeResultCache.awaitLoaded()
        peekKey(key)?.let { return it }
        if (hasFreshFailure(key)) return null
        // Merge with the duration probe where it is free to
        // do so: background work for a URL whose duration
        // probe is already in flight waits for that probe —
        // its Range headers record the exact total here
        // ([noteExactSize]) — instead of duplicating a request
        // for the same file. A visible row does not wait: its
        // HEAD is the faster answer. Only the default-UA
        // verdict is shared this way.
        if (priority == ProbePriority.PREFETCH && userAgent == null) {
            val durationInFlight =
                EpisodeDurationProbe.inFlightOutcome(key)
            if (durationInFlight != null) {
                try {
                    durationInFlight.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The duration verdict is not this probe's;
                    // fall through to probing the size itself.
                }
                peekKey(key)?.let { return it }
                if (hasFreshFailure(key)) return null
            }
        }
        // A catalogue URL is provider data, not a validated
        // address: a malformed host/port or a control character
        // makes OkHttp's Request.Builder.url() throw
        // IllegalArgumentException. Probes run automatically
        // from list rows and the play/download sheets, so that
        // throw crashed the app while merely browsing. An
        // unparseable URL is a probe failure (null, cached like
        // any other), never an exception.
        if (trimmed.toHttpUrlOrNull() == null) {
            store(key, null, DEFINITIVE_FAILURE_TTL_MS)
            return null
        }
        val existing = inFlight[key]
        if (existing != null && existing.isCompleted) {
            inFlight.remove(key, existing)
        }
        val candidate = probeScope.async {
                permits.withPermit(priority, token = key) {
                    // Another row may have probed the same
                    // URL while this call waited for a permit.
                    peekKey(key)?.let { return@withPermit it }
                    if (hasFreshFailure(key)) {
                        return@withPermit null
                    }
                    val outcome = try {
                        probe(trimmed, userAgent)
                    } catch (e: Exception) {
                        // Request construction (invalid header
                        // value), transport setup, response
                        // handling: every probe failure is
                        // "size unknown", as documented —
                        // nothing here may escape into
                        // composition.
                        ProbeOutcome(
                            null, TRANSIENT_FAILURE_TTL_MS
                        )
                    }
                    store(
                        key, outcome.bytes,
                        outcome.failureTtlMs
                    )
                    // The duration probe may have read the
                    // total from its own Range answer while
                    // this probe ran.
                    outcome.bytes ?: peekKey(key)
                }
        }
        val shared = inFlight.putIfAbsent(key, candidate) ?: candidate
        if (shared !== candidate) {
            candidate.cancel()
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

    private fun failureTtlFor(code: Int?): Long = when {
        code == null -> TRANSIENT_FAILURE_TTL_MS
        code == 404 || code == 410 -> DEFINITIVE_FAILURE_TTL_MS
        code == 408 || code == 429 || code >= 500 ->
            TRANSIENT_FAILURE_TTL_MS
        else -> FAILURE_TTL_MS
    }

    private suspend fun probe(
        url: String,
        userAgent: String?
    ): ProbeOutcome {
        val headRequest = request(url, userAgent)?.head()?.build()
            ?: return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        // HEAD first: no body at all.
        var lastCode: Int? = null
        execute(headRequest)?.use { response ->
            lastCode = response.code
            exactSizeFromHead(
                response.code, response.header("Content-Length")
            )?.let { return ProbeOutcome(it) }
        }
        if (lastCode == 404 || lastCode == 410) {
            return ProbeOutcome(null, DEFINITIVE_FAILURE_TTL_MS)
        }
        // Bounded fallback: exactly one byte requested. A 206
        // (or 416) Content-Range total is exact, and so is a
        // 200 Content-Length — Range ignored means that header
        // states the whole file's length; the body is closed
        // unread in every case, so accepting it downloads
        // nothing. (Discarding the 200 length was the old
        // behaviour: on a Range-ignoring host whose HEAD is
        // refused or lengthless, every row stayed sizeless
        // although the exact size had been sent.) Some servers
        // refuse HEAD outright yet answer Range fine, hence
        // the fallback on any HEAD failure too.
        val rangeRequest = request(url, userAgent)
            ?.header("Range", "bytes=0-0")?.build()
            ?: return ProbeOutcome(null, failureTtlFor(lastCode))
        var rangeCode: Int? = null
        execute(rangeRequest)?.use { response ->
            rangeCode = response.code
            exactSizeFromRangeResponse(
                response.code,
                response.header("Content-Range"),
                response.header("Content-Length")
            )?.let { return ProbeOutcome(it) }
        }
        // Last resort when HEAD and Range were both refused
        // or lengthless but the file itself is served (a WAF
        // rule against those methods/headers; playback's plain
        // GET works): one plain GET for its Content-Length
        // header alone, body closed unread. Skipped when the
        // Range GET already answered 200 without a length —
        // a plain GET would repeat that answer — and when the
        // link is gone.
        if (rangeCode == 200 || rangeCode == 404 ||
            rangeCode == 410
        ) {
            return ProbeOutcome(null, failureTtlFor(rangeCode))
        }
        val plainRequest = request(url, userAgent)?.build()
            ?: return ProbeOutcome(null, failureTtlFor(rangeCode))
        var plainCode: Int? = null
        execute(plainRequest)?.use { response ->
            plainCode = response.code
            exactSizeFromHead(
                response.code, response.header("Content-Length")
            )?.let { return ProbeOutcome(it) }
        }
        return ProbeOutcome(
            null, failureTtlFor(plainCode ?: rangeCode ?: lastCode)
        )
    }

    /**
     * One request, cancellable: leaving composition (row
     * scrolled away, dialog closed) cancels the call instead
     * of holding a concurrency permit until timeout. Null on
     * any transport failure.
     */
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

    /** Null when OkHttp rejects the URL or a header value. */
    private fun request(url: String, userAgent: String?): Request.Builder? =
        try {
            Request.Builder().url(url)
                // Same UA the download engine sends, so the probe
                // verdict matches the download's own verdict —
                // unless the caller named one (round 138 cast hosts).
                .header("User-Agent", userAgent ?: browserAppUserAgent)
        } catch (e: IllegalArgumentException) {
            null
        }

    /**
     * Test seam: forget every cached verdict, including the
     * persisted store's in-process state — as a fresh process
     * would see it, so a test can re-initialise the store
     * over the same file and prove restart survival.
     */
    internal fun clearCacheForTest() {
        synchronized(cache) { cache.clear() }
        inFlight.clear()
        ProbeResultCache.resetForTest()
    }
}

/** HEAD verdict: a 2xx Content-Length above zero is exact. */
internal fun exactSizeFromHead(code: Int, contentLength: String?): Long? {
    if (code !in 200..299) return null
    return contentLength?.trim()?.toLongOrNull()?.takeIf { it > 0 }
}

/**
 * Range-GET verdict: a 206/416 Content-Range total is exact,
 * and a 200 (Range ignored) Content-Length is the whole
 * file's exact length — its body is closed unread, so
 * accepting the header downloads nothing. A 206's own
 * Content-Length is only the range's length and never
 * counts; an error page's length never counts either.
 */
internal fun exactSizeFromRangeResponse(
    code: Int,
    contentRange: String?,
    contentLength: String?
): Long? = when (code) {
    206, 416 -> parseContentRangeTotal(contentRange)
    200 -> contentLength?.trim()?.toLongOrNull()
        ?.takeIf { it > 0 }
    else -> null
}

/**
 * Total from a Content-Range header ("bytes 0-0/123456").
 * Null for a missing header, an unknown total (star instead of a number),
 * or anything malformed — never a guess.
 */
internal fun parseContentRangeTotal(header: String?): Long? {
    val value = header?.trim() ?: return null
    val total = value.substringAfterLast('/', "").trim()
    return total.toLongOrNull()?.takeIf { it > 0 }
}

/**
 * Whether [source]'s displayed size should be refined by an
 * exact probe. Every source that does not already carry its
 * own exact size: an episode source ([episodeContext]) whose
 * size is the approximate per-quality description value or
 * absent, a teaser/trailer with no size of its own, and —
 * the fast-server case — a movie source whose label
 * («(سرور سریع)», or «720 (سرور سریع)» beside other 720
 * tracks) matched no description size, which used to render
 * with no size at all while series links probed theirs. A
 * source with an API/embedded/description size of its own
 * already shows it and is not probed. Probing stays bounded
 * and cached ([SourceSizeProbe]), and failure shows nothing
 * extra — a size is never invented.
 */
fun shouldProbeExactSize(source: Source, episodeContext: Boolean): Boolean {
    if (source.url.isBlank()) return false
    if (source.size != null && !source.sizeIsApproximate) return false
    return episodeContext || source.size == null ||
        source.sizeIsApproximate || isTrailerQuality(source.quality)
}

/**
 * Exact size of [source] once probed, null until then (and
 * forever on failure). Non-blocking: composition shows the
 * existing approximate/absent size immediately and swaps in
 * the exact value when the probe lands. A cached verdict is
 * shown on the first frame, so revisiting a row never
 * flickers back to approximate.
 */
@Composable
fun rememberExactSourceSize(
    source: Source?,
    enabled: Boolean,
    /**
     * A value whose change re-reads the cache: episode rows
     * pass the probed duration, whose Range answer records
     * the exact total here ([SourceSizeProbe.noteExactSize])
     * — when it lands after this probe failed, the recorded
     * size shows instead of waiting for the row to leave and
     * return. A still-unknown size re-asks the probe, which
     * answers from its failure cache without a request.
     */
    refreshKey: Any? = null
): Long? {
    val url = source?.url?.trim().orEmpty()
    var exact by remember(url, enabled, refreshKey) {
        mutableStateOf(if (enabled && url.isNotEmpty()) SourceSizeProbe.peek(url) else null)
    }
    LaunchedEffect(url, enabled, refreshKey) {
        if (enabled && url.isNotEmpty()) {
            // Bounded retry while composed, like the
            // duration probe: a size probe that timed out
            // under contention used to leave the row
            // sizeless until it left and re-entered, although
            // the failure cache would have allowed a retry
            // seconds later. Retries that hit a fresh
            // failure cache cost no request.
            var attempts = 0
            while (exact == null && attempts < 10) {
                if (attempts > 0) delay(21_000L)
                exact = SourceSizeProbe.peek(url)
                if (exact != null) break
                // The probe itself never throws (see
                // exactSize); this guard keeps even an
                // unforeseen probe failure from crashing
                // composition — the row simply keeps the
                // size it already showed.
                exact = try {
                    SourceSizeProbe.exactSize(url)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                attempts++
            }
        }
    }
    return exact
}
