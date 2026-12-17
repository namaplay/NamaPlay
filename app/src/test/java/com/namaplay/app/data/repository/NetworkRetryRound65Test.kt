package com.namaplay.app.data.repository

import com.namaplay.app.data.model.ConnectionTimeoutPreset
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Round 65, item 2 — network resilience. Jason: servers work but
 * Search especially showed the full «خطا: اتصال را بررسی و دوباره
 * تلاش کنید» screen. Root causes pinned here: one attempt only
 * (manual server) with a 6 s Normal read timeout, and blocking
 * calls that ignored cancellation so superseded searches kept
 * competing. The shared policy ([retryTransientNetwork]) must
 * retry transient failures with backoff, never retry a genuine
 * 4xx or cancellation, and stop within its elapsed budget.
 */
class NetworkRetryRound65Test {

    @Test
    fun `transient failures then success returns result with backoff`() = runBlocking {
        val attempts = AtomicInteger(0)
        val delays = mutableListOf<Long>()
        val result = retryTransientNetwork(delayMillis = { delays += it }) {
            when (attempts.incrementAndGet()) {
                1 -> throw SocketTimeoutException("read timed out")
                2 -> throw HttpStatusException(503)
                else -> "ok"
            }
        }
        assertEquals("ok", result)
        assertEquals(3, attempts.get())
        assertEquals(DEFAULT_BACKOFF_MS, delays)
    }

    @Test
    fun `persistent transient failure gives up after max attempts`() = runBlocking {
        val attempts = AtomicInteger(0)
        try {
            retryTransientNetwork(delayMillis = {}) {
                attempts.incrementAndGet()
                throw IOException("connection reset")
            }
            fail("expected IOException")
        } catch (expected: IOException) {
            assertEquals("connection reset", expected.message)
        }
        assertEquals(DEFAULT_MAX_ATTEMPTS, attempts.get())
    }

    @Test
    fun `genuine 4xx is not retried`() = runBlocking {
        for (code in listOf(400, 401, 403, 404, 410)) {
            val attempts = AtomicInteger(0)
            try {
                retryTransientNetwork(delayMillis = {}) {
                    attempts.incrementAndGet()
                    throw HttpStatusException(code)
                }
                fail("expected HttpStatusException for $code")
            } catch (expected: HttpStatusException) {
                assertEquals(code, expected.code)
            }
            assertEquals("HTTP $code attempts", 1, attempts.get())
        }
    }

    @Test
    fun `408 429 and 5xx are transient, other errors are not`() {
        for (code in listOf(408, 429, 500, 502, 503, 504)) {
            assertTrue("$code", isTransientNetworkFailure(HttpStatusException(code)))
        }
        for (code in listOf(400, 401, 403, 404, 422)) {
            assertFalse("$code", isTransientNetworkFailure(HttpStatusException(code)))
        }
        assertTrue(isTransientNetworkFailure(IOException("reset")))
        assertTrue(isTransientNetworkFailure(SocketTimeoutException()))
        assertFalse(isTransientNetworkFailure(IllegalStateException("parse")))
        assertFalse(isTransientNetworkFailure(CancellationException()))
    }

    @Test
    fun `retry-after raises backoff and is capped`() = runBlocking {
        assertTrue(parseRetryAfterMs("2") == 2_000L)
        assertTrue(parseRetryAfterMs("120") == MAX_RETRY_AFTER_MS)
        assertTrue(parseRetryAfterMs(null) == null)
        assertTrue(parseRetryAfterMs("Wed, 21 Oct 2015 07:28:00 GMT") == null)

        val attempts = AtomicInteger(0)
        val delays = mutableListOf<Long>()
        val result = retryTransientNetwork(delayMillis = { delays += it }) {
            if (attempts.incrementAndGet() == 1) {
                throw HttpStatusException(429, parseRetryAfterMs("2"))
            }
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(listOf(2_000L), delays)
    }

    @Test
    fun `non-network exception is not retried`() = runBlocking {
        val attempts = AtomicInteger(0)
        try {
            retryTransientNetwork(delayMillis = {}) {
                attempts.incrementAndGet()
                throw IllegalStateException("bad json")
            }
            fail("expected IllegalStateException")
        } catch (expected: IllegalStateException) {
            assertEquals("bad json", expected.message)
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `cancellation from the block is never retried or converted`() = runBlocking {
        val attempts = AtomicInteger(0)
        try {
            retryTransientNetwork(delayMillis = {}) {
                attempts.incrementAndGet()
                throw CancellationException("superseded query")
            }
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            assertEquals("superseded query", expected.message)
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `cancelling during backoff stops instead of retrying`() = runBlocking {
        val attempts = AtomicInteger(0)
        val job = async {
            retryTransientNetwork {
                attempts.incrementAndGet()
                throw IOException("reset")
            }
        }
        delay(100) // first attempt failed; now in the 600 ms backoff
        job.cancel()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // expected: cancellation, not the IOException
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `failure landing after cancellation surfaces as cancellation`() = runBlocking {
        // The socket error caused by cancelling the call must not be
        // shown as a connection error or retried.
        val attempts = AtomicInteger(0)
        val job = async {
            retryTransientNetwork(delayMillis = {}) {
                attempts.incrementAndGet()
                delay(10_000)
                throw IOException("Canceled")
            }
        }
        delay(100)
        job.cancel()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // expected
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `elapsed budget stops further attempts after a long failure`() = runBlocking {
        var now = 0L
        val attempts = AtomicInteger(0)
        try {
            retryTransientNetwork(
                maxElapsedMs = 30_000,
                nowMs = { now },
                delayMillis = { now += it }
            ) {
                attempts.incrementAndGet()
                now += 31_000 // one attempt burned a full failover chain
                throw SocketTimeoutException()
            }
            fail("expected SocketTimeoutException")
        } catch (expected: SocketTimeoutException) {
            // expected
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `executeCancellable really cancels the http call`() = runBlocking {
        val started = CountDownLatch(1)
        val sawCancel = AtomicBoolean(false)
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                started.countDown()
                // Block like a slow server until the call is cancelled.
                val deadline = System.currentTimeMillis() + 10_000
                while (!chain.call().isCanceled() &&
                    System.currentTimeMillis() < deadline
                ) {
                    Thread.sleep(10)
                }
                sawCancel.set(chain.call().isCanceled())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("[]".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()
        val request = Request.Builder().url("https://example.invalid/search").build()
        // Dispatchers.Default: plain async would inherit the
        // runBlocking thread, which the latch await below blocks,
        // so the call would never start.
        val job = async(Dispatchers.Default) { client.newCall(request).executeCancellable() }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        job.cancel()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // expected
        }
        // The interceptor thread observes the cancellation promptly,
        // instead of the stale request running to completion.
        val deadline = System.currentTimeMillis() + 5_000
        while (!sawCancel.get() && System.currentTimeMillis() < deadline) delay(20)
        assertTrue(sawCancel.get())
    }

    @Test
    fun `timeout presets give a slow working server room to answer`() {
        // Was FAST 2/3, NORMAL 4/6, SLOW 10/15 (connect/read seconds):
        // Normal's 6 s read timeout failed slow search scans.
        assertEquals(3L, ConnectionTimeoutPreset.FAST.connectSeconds)
        assertEquals(8L, ConnectionTimeoutPreset.FAST.readSeconds)
        assertEquals(6L, ConnectionTimeoutPreset.NORMAL.connectSeconds)
        assertEquals(15L, ConnectionTimeoutPreset.NORMAL.readSeconds)
        assertEquals(45L, ConnectionTimeoutPreset.NORMAL.callSeconds)
        assertEquals(12L, ConnectionTimeoutPreset.SLOW.connectSeconds)
        assertEquals(30L, ConnectionTimeoutPreset.SLOW.readSeconds)
        assertEquals(90L, ConnectionTimeoutPreset.SLOW.callSeconds)
    }
}
