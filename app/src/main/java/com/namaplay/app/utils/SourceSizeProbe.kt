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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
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
 * GET whose Content-Range total is the exact size. The body
 * is never read beyond that one byte. Any failure (offline,
 * 403/404, no length anywhere) returns null and the caller
 * keeps whatever it already showed — the approximate
 * per-quality size/range for episodes, nothing for a teaser.
 * A size is never invented.
 *
 * Probing is non-blocking (IO dispatcher), bounded to
 * [MAX_CONCURRENT] in flight however many visible rows ask at
 * once, and cached by URL: successes for the process, failures
 * for [FAILURE_TTL_MS] so a dead link is not re-probed on
 * every scroll pass but can recover later.
 */
object SourceSizeProbe {

    internal const val MAX_CONCURRENT = 4
    private const val MAX_CACHE_ENTRIES = 256
    private const val FAILURE_TTL_MS = 5 * 60_000L

    private val permits = Semaphore(MAX_CONCURRENT)

    private class CacheEntry(val bytes: Long?, val atMs: Long)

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
    fun peek(url: String): Long? {
        val key = url.trim()
        synchronized(cache) {
            val entry = cache[key] ?: return null
            if (entry.bytes == null &&
                System.currentTimeMillis() - entry.atMs >= FAILURE_TTL_MS
            ) {
                cache.remove(key)
                return null
            }
            return entry.bytes
        }
    }

    private fun hasFreshFailure(url: String): Boolean {
        synchronized(cache) {
            val entry = cache[url] ?: return false
            return entry.bytes == null &&
                System.currentTimeMillis() - entry.atMs < FAILURE_TTL_MS
        }
    }

    private fun store(url: String, bytes: Long?) {
        synchronized(cache) {
            cache[url] = CacheEntry(bytes, System.currentTimeMillis())
        }
    }

    /**
     * Exact byte length of [url], or null when it cannot be
     * derived. Never throws except on caller cancellation.
     */
    suspend fun exactSize(url: String): Long? {
        val key = url.trim()
        if (!key.startsWith("http://", ignoreCase = true) &&
            !key.startsWith("https://", ignoreCase = true)
        ) return null
        peek(key)?.let { return it }
        if (hasFreshFailure(key)) return null
        return permits.withPermit {
            // Another row may have probed the same URL while
            // this call waited for a permit.
            peek(key)?.let { return@withPermit it }
            if (hasFreshFailure(key)) return@withPermit null
            val bytes = probe(key)
            store(key, bytes)
            bytes
        }
    }

    private suspend fun probe(url: String): Long? {
        // HEAD first: no body at all.
        execute(request(url).head().build())?.use { response ->
            exactSizeFromHead(response.code, response.header("Content-Length"))
                ?.let { return it }
        }
        // Bounded fallback: exactly one byte requested, and
        // only a 206 Content-Range total is accepted — a 200
        // means the server ignored Range, so its body is the
        // whole file and is closed unread. Some servers refuse
        // HEAD outright yet answer Range fine, hence the
        // fallback on any HEAD failure too.
        return execute(
            request(url).header("Range", "bytes=0-0").build()
        )?.use { response ->
            if (response.code == 206) {
                parseContentRangeTotal(response.header("Content-Range"))
            } else {
                null
            }
        }
    }

    /**
     * One request, cancellable: leaving composition (row
     * scrolled away, dialog closed) cancels the call instead
     * of holding a concurrency permit until timeout. Null on
     * any transport failure.
     */
    private suspend fun execute(request: Request): Response? =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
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
        }

    private fun request(url: String): Request.Builder =
        Request.Builder().url(url)
            // Same UA the download engine sends, so the probe
            // verdict matches the download's own verdict.
            .header("User-Agent", browserAppUserAgent)

    /** Test seam: forget every cached verdict. */
    internal fun clearCacheForTest() {
        synchronized(cache) { cache.clear() }
    }
}

/** HEAD verdict: a 2xx Content-Length above zero is exact. */
internal fun exactSizeFromHead(code: Int, contentLength: String?): Long? {
    if (code !in 200..299) return null
    return contentLength?.trim()?.toLongOrNull()?.takeIf { it > 0 }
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
 * exact probe (round 122). Only the two honest cases: an
 * episode source ([episodeContext]) whose size is the
 * approximate per-quality description value or absent, and a
 * teaser/trailer source with no size of its own. A movie
 * source with a description size, and any source with an
 * API/embedded size, already shows its own size and is not
 * probed.
 */
fun shouldProbeExactSize(source: Source, episodeContext: Boolean): Boolean {
    if (source.url.isBlank()) return false
    if (source.size != null && !source.sizeIsApproximate) return false
    return episodeContext || source.sizeIsApproximate ||
        isTrailerQuality(source.quality)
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
fun rememberExactSourceSize(source: Source?, enabled: Boolean): Long? {
    val url = source?.url?.trim().orEmpty()
    var exact by remember(url, enabled) {
        mutableStateOf(if (enabled && url.isNotEmpty()) SourceSizeProbe.peek(url) else null)
    }
    LaunchedEffect(url, enabled) {
        if (enabled && url.isNotEmpty() && exact == null) {
            exact = SourceSizeProbe.exactSize(url)
        }
    }
    return exact
}
