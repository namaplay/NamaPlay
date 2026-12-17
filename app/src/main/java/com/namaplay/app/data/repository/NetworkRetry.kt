package com.namaplay.app.data.repository

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Round 65, item 2 — shared network resilience for catalogue and
 * playlist requests.
 *
 * Before this, a catalogue request got exactly one attempt per
 * server (and, with a manually chosen server, exactly one attempt
 * in total): `retryOnConnectionFailure(false)`, no same-server
 * retry, and a 6 s read timeout on the Normal preset. A single
 * transient blip — a reset pooled connection, a slow search scan,
 * one HTTP 500/429 — therefore surfaced immediately as the full
 * «خطا: اتصال را بررسی و دوباره تلاش کنید» screen even though the
 * servers were working. Search hit it most: it is the slowest
 * endpoint, and every keystroke superseded the previous request
 * while the blocking `Call.execute()` kept that stale request
 * running on the server anyway (coroutine cancellation cannot
 * interrupt a blocking socket read), so stale searches competed
 * with the live one.
 *
 * [retryTransientNetwork] is the one retry policy for every
 * idempotent GET in the data layer (catalogue via
 * [BaseRepository.executeRequest], Live TV playlists via
 * [IptvRepository]): up to [DEFAULT_MAX_ATTEMPTS] attempts with
 * short exponential backoff, honouring `Retry-After` on 429/503,
 * and never starting another attempt once [maxElapsedMs] has
 * passed, so a genuinely unreachable server still errors in
 * bounded time instead of stacking full timeouts. Only transient
 * failures retry: [IOException]s (timeouts, resets, DNS) and HTTP
 * 408/429/5xx. A genuine 4xx, a parse error, or any other
 * exception fails immediately. Cancellation is never retried and
 * never converted into a network error.
 */
internal class HttpStatusException(
    val code: Int,
    val retryAfterMs: Long? = null
) : IOException("HTTP $code")

internal const val DEFAULT_MAX_ATTEMPTS = 3

/** Backoff before the 2nd / 3rd attempt (Retry-After may raise it). */
internal val DEFAULT_BACKOFF_MS = listOf(600L, 1_500L)

/** Cap for a server-provided Retry-After, so 429 cannot park the UI. */
internal const val MAX_RETRY_AFTER_MS = 5_000L

/**
 * Do not start a further attempt after this long. A fast transient
 * failure retries at once; a failure that already burned a full
 * failover chain / read timeout does not stack another one.
 */
internal const val DEFAULT_RETRY_BUDGET_MS = 30_000L

internal fun isTransientNetworkFailure(error: Throwable): Boolean = when (error) {
    is CancellationException -> false
    is HttpStatusException -> error.code == 408 || error.code == 429 || error.code >= 500
    is IOException -> true
    else -> false
}

/** `Retry-After` in delta-seconds form; HTTP-date form is ignored. */
internal fun parseRetryAfterMs(header: String?): Long? =
    header?.trim()?.toLongOrNull()
        ?.takeIf { it >= 0 }
        ?.let { (it * 1_000L).coerceAtMost(MAX_RETRY_AFTER_MS) }

internal suspend fun <T> retryTransientNetwork(
    maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    backoffMs: List<Long> = DEFAULT_BACKOFF_MS,
    maxElapsedMs: Long = DEFAULT_RETRY_BUDGET_MS,
    nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    delayMillis: suspend (Long) -> Unit = { delay(it) },
    block: suspend (attempt: Int) -> T
): T {
    require(maxAttempts >= 1)
    val startedAt = nowMs()
    var attempt = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        try {
            return block(attempt)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            // A failure that lands after the caller cancelled (e.g.
            // the socket error from cancelling the call) is
            // cancellation, not a connection error to show/retry.
            if (!currentCoroutineContext().isActive) throw CancellationException()
            attempt++
            if (attempt >= maxAttempts || !isTransientNetworkFailure(error)) throw error
            if (nowMs() - startedAt >= maxElapsedMs) throw error
            val backoff = backoffMs.getOrElse(attempt - 1) { backoffMs.lastOrNull() ?: 0L }
            val retryAfter = (error as? HttpStatusException)?.retryAfterMs ?: 0L
            // delay() is cancellable: a superseded request stops
            // here with CancellationException instead of retrying.
            delayMillis(maxOf(backoff, retryAfter))
        }
    }
}

/**
 * Execute this call so coroutine cancellation really cancels the
 * HTTP call. The old blocking `execute()` inside `withContext(IO)`
 * ignored cancellation: a superseded search kept running to
 * completion on the server, competing with its replacement.
 */
internal suspend fun Call.executeCancellable(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isCancelled) return
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isCancelled) {
                    response.close()
                    return
                }
                continuation.resume(response)
            }
        })
    }

internal class CancellableHttpResult(
    val code: Int,
    val retryAfterMs: Long?,
    val body: String?
)

/**
 * Like [executeCancellable] but reads the whole body before
 * resuming, so cancellation also interrupts the body download
 * (Live TV playlists are large; a superseded playlist must not
 * keep downloading). The body is read on OkHttp's dispatcher
 * thread, as the catalogue failover interceptor already does.
 */
internal suspend fun Call.executeCancellableBodyString(): CancellableHttpResult =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isCancelled) return
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use {
                        CancellableHttpResult(
                            code = it.code,
                            retryAfterMs = parseRetryAfterMs(it.header("Retry-After")),
                            body = if (it.isSuccessful) it.body?.string() else null
                        )
                    }
                } catch (e: IOException) {
                    if (!continuation.isCancelled) continuation.resumeWithException(e)
                    return
                }
                if (!continuation.isCancelled) continuation.resume(result)
            }
        })
    }
