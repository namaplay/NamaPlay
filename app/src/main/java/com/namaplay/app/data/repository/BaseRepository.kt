package com.namaplay.app.data.repository

import android.content.Context
import com.namaplay.app.data.model.ConnectionTimeoutPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

open class BaseRepository(context: Context) {
    private val serverSettingsRepository = ServerSettingsRepository.get(context)

    // Timeouts are per attempt; callTimeout caps the complete failover (including probes).
    protected val client: OkHttpClient
        get() = sharedClient(serverSettingsRepository)

    protected val API_KEY = ApiConfig.KEY

    /**
     * One catalogue GET, resilient (round 65, item 2): transient
     * failures (timeout, reset, HTTP 408/429/5xx, empty body) retry
     * with backoff via [retryTransientNetwork] — in automatic mode
     * each attempt still fails over across servers inside
     * [ApiFailoverInterceptor], and with a manually chosen server
     * the retry is what a single blip previously lacked. A genuine
     * 4xx fails at once. The call itself is cancellable
     * ([executeCancellable]), so a superseded search/filter request
     * stops on the wire instead of competing with its replacement,
     * and its cancellation never surfaces as a connection error.
     *
     * [maxAttempts] bounds whole-chain retries. Search passes 1
     * (round 66): one chain already fails over across all three
     * servers, and when the search handler itself is down (HTTP
     * 500 on every server, verified 2026-12-15) two more chains
     * only delayed the title-feed fallback by ~20 s and hammered
     * the dead endpoint nine times per query.
     */
    protected suspend fun executeRequest(
        primaryUrl: String,
        maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
        requestBuilder: (String) -> Request
    ): String {
        val request = requestBuilder(primaryUrl).newBuilder()
            .tag(CatalogueApiCall::class.java, CatalogueApiCall)
            .build()
        return retryTransientNetwork(maxAttempts = maxAttempts) {
            withContext(Dispatchers.IO) {
                client.newCall(request).executeCancellable().use { response ->
                    if (!response.isSuccessful) {
                        throw HttpStatusException(
                            response.code,
                            parseRetryAfterMs(response.header("Retry-After"))
                        )
                    }
                    response.body?.string()?.takeIf { it.isNotBlank() }
                        ?: throw IOException("Empty catalogue API response")
                }
            }
        }
    }

    companion object {
        // One client (one connection pool + dispatcher) for every
        // catalogue repository, cached per timeout preset and rebuilt
        // only when the preset changes. Each repository instance used
        // to build its own client, so e.g. Search's genre, country
        // and search calls could not reuse each other's connections.
        @Volatile private var cachedPreset: ConnectionTimeoutPreset? = null
        @Volatile private var cachedClient: OkHttpClient? = null

        private fun sharedClient(settings: ServerSettingsRepository): OkHttpClient {
            val preset = settings.snapshot().timeoutPreset
            cachedClient?.takeIf { cachedPreset == preset }?.let { return it }
            synchronized(this) {
                cachedClient?.takeIf { cachedPreset == preset }?.let { return it }
                return OkHttpClient.Builder()
                    .connectTimeout(preset.connectSeconds, TimeUnit.SECONDS)
                    .readTimeout(preset.readSeconds, TimeUnit.SECONDS)
                    .callTimeout(preset.callSeconds, TimeUnit.SECONDS)
                    // Same-server connection retries are owned by
                    // retryTransientNetwork (bounded, with backoff);
                    // OkHttp's internal retry would multiply attempts
                    // inside the failover chain unpredictably.
                    .retryOnConnectionFailure(false)
                    .addInterceptor(
                        ApiFailoverInterceptor(settings, ServerSwitchEvents::announce)
                    )
                    .build()
                    .also {
                        cachedClient = it
                        cachedPreset = preset
                    }
            }
        }
    }
}
