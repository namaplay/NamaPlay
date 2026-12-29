package com.namaplay.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.data.model.ConnectionTimeoutPreset
import com.namaplay.app.data.model.ServerSettings
import com.namaplay.app.data.repository.ApiConfig
import com.namaplay.app.data.repository.ServerSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Per-server result of a connection test; transient state, never persisted. */
sealed interface ServerProbeResult {
    data object Unknown : ServerProbeResult
    data object Testing : ServerProbeResult
    data class Reachable(val latencyMs: Long) : ServerProbeResult
    data object Unreachable : ServerProbeResult
}

/** All server-setting writes pass through the repository (including the hub's global reset). */
class ServerSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ServerSettingsRepository.get(application)
    val settings = repository.settings

    private val _testResults =
        MutableStateFlow<List<ServerProbeResult>>(List(3) { ServerProbeResult.Unknown })
    val testResults = _testResults.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting = _isTesting.asStateFlow()

    // Same 2s connect / 3s read probe budget as the failover interceptor's health check.
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun setAutomatic(enabled: Boolean) = repository.setAutomatic(enabled)
    fun selectServer(number: Int) = repository.selectServer(number)
    fun setTimeoutPreset(preset: ConnectionTimeoutPreset) = repository.setTimeoutPreset(preset)
    fun reset() = repository.reset()

    /**
     * Probes all three servers concurrently against the real health endpoint, so the
     * whole test takes ~3s instead of ~9s. A failed test never crashes and never
     * changes the selected server.
     */
    private var testJob: Job? = null

    fun testConnections() {
        if (_isTesting.value) return
        _isTesting.value = true
        _testResults.value = List(3) { ServerProbeResult.Testing }
        testJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                val snapshot = repository.snapshot()
                val results = (1..3).map { number ->
                    async(Dispatchers.IO) { probeServer(snapshot, number) }
                }.map { it.await() }
                if (testJob === self) _testResults.value = results
            } catch (cancelled: CancellationException) {
                // A cancelled test is not "all servers unreachable".
                throw cancelled
            } catch (_: Exception) {
                if (testJob === self) {
                    _testResults.value = List(3) { ServerProbeResult.Unreachable }
                }
            } finally {
                if (testJob === self) _isTesting.value = false
            }
        }
    }

    /**
     * Same health definition as the failover interceptor: a 2xx response to
     * GET {base}/api/genre/all/{key} whose body starts with "[".
     */
    private fun probeServer(settings: ServerSettings, number: Int): ServerProbeResult {
        val url = "${settings.urlFor(number)}/api/genre/all/${ApiConfig.KEY}"
        val startNanos = System.nanoTime()
        return try {
            val request = Request.Builder().url(url).get().build()
            probeClient.newCall(request).execute().use { response ->
                val healthy = response.isSuccessful &&
                    response.peekBody(64).string().trimStart().startsWith("[")
                if (healthy) ServerProbeResult.Reachable((System.nanoTime() - startNanos) / 1_000_000)
                else ServerProbeResult.Unreachable
            }
        } catch (_: Exception) {
            ServerProbeResult.Unreachable
        }
    }
}
