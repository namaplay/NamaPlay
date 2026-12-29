package com.namaplay.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.namaplay.app.data.model.ConnectionTimeoutPreset
import com.namaplay.app.data.model.ServerSettings
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** Allows the failover interceptor to be tested without Android preferences. */
interface ServerSelection {
    fun snapshot(): ServerSettings
    fun promoteIfAuto(expectedServer: Int, workingServer: Int): Boolean
}

/** The UI observes server changes without a network layer dependency on Android widgets. */
object ServerSwitchEvents {
    // Buffer the first switch even if it happens before MainActivity starts collecting.
    private val queue = Channel<Int>(Channel.BUFFERED)
    val switches = queue.receiveAsFlow()

    fun announce(server: Int) { queue.trySend(server) }
}

/** SharedPreferences is also used by ThemeManager; synchronous reads work in OkHttp threads. */
class ServerSettingsRepository private constructor(context: Context) : ServerSelection {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(snapshot())
    val settings = _settings.asStateFlow()

    // A repository request can switch servers while the settings page is open.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = snapshot()
    }

    init { preferences.registerOnSharedPreferenceChangeListener(listener) }

    override fun snapshot(): ServerSettings {
        // Raw map reads, never typed getters: this snapshot
        // runs in the constructor (first catalogue request)
        // and on every preference change, so a key stored
        // under another type by an older/buggy writer must
        // degrade to that field's default instead of
        // throwing ClassCastException into composition or
        // an OkHttp thread. URLs still pass the normalizer,
        // so a malformed stored origin falls back to the
        // built-in default and can never reach the failover
        // interceptor's toHttpUrl() unvalidated.
        val stored = try {
            preferences.all
        } catch (_: Exception) {
            emptyMap<String, Any?>()
        }
        return ServerSettings(
            automatic = stored[AUTO] as? Boolean ?: true,
            currentServer = ((stored[CURRENT] as? Number)?.toInt() ?: 1)
                .coerceIn(1, 3),
            server2Url = ServerSettings.normalizeEditableUrl(
                stored[SERVER_2] as? String ?: ServerSettings.DEFAULT_SERVER_2
            ) ?: ServerSettings.DEFAULT_SERVER_2,
            server3Url = ServerSettings.normalizeEditableUrl(
                stored[SERVER_3] as? String ?: ServerSettings.DEFAULT_SERVER_3
            ) ?: ServerSettings.DEFAULT_SERVER_3,
            // Unknown stored values coerce to Normal inside fromName.
            timeoutPreset = ConnectionTimeoutPreset.fromName(
                stored[TIMEOUT_PRESET] as? String
            )
        )
    }

    fun setAutomatic(enabled: Boolean) = synchronized(preferences) {
        preferences.edit().putBoolean(AUTO, enabled).apply()
        _settings.value = snapshot()
    }

    fun selectServer(number: Int) = synchronized(preferences) {
        require(number in 1..3)
        preferences.edit().putInt(CURRENT, number).apply()
        _settings.value = snapshot()
    }

    fun setTimeoutPreset(preset: ConnectionTimeoutPreset) = synchronized(preferences) {
        preferences.edit().putString(TIMEOUT_PRESET, preset.name).apply()
        _settings.value = snapshot()
    }

    /**
     * Round 37 — restore of backed-up custom server URLs. Each URL is
     * re-validated through [ServerSettings.normalizeEditableUrl]; a value
     * that fails it falls back to the built-in default, so a tampered or
     * hand-edited backup can never smuggle a credential-bearing URL in
     * (userinfo / path / query are rejected by the normalizer itself).
     */
    fun setServerUrls(server2Url: String, server3Url: String) = synchronized(preferences) {
        preferences.edit()
            .putString(SERVER_2, ServerSettings.normalizeEditableUrl(server2Url)
                ?: ServerSettings.DEFAULT_SERVER_2)
            .putString(SERVER_3, ServerSettings.normalizeEditableUrl(server3Url)
                ?: ServerSettings.DEFAULT_SERVER_3)
            .apply()
        _settings.value = snapshot()
    }

    fun reset() {
        synchronized(preferences) {
            preferences.edit().clear().commit()
            _settings.value = snapshot()
        }
    }

    /** Never overwrite a newer manual choice or a switch made by another request. */
    override fun promoteIfAuto(expectedServer: Int, workingServer: Int): Boolean =
        synchronized(preferences) {
            val current = snapshot()
            if (!current.automatic || current.currentServer != expectedServer ||
                workingServer !in 1..3 || expectedServer == workingServer
            ) return@synchronized false
            val saved = preferences.edit().putInt(CURRENT, workingServer).commit()
            if (saved) _settings.value = snapshot()
            saved
        }

    companion object {
        private const val PREFS = "server_prefs"
        private const val AUTO = "auto"
        private const val CURRENT = "current_server"
        private const val SERVER_2 = "server_2_url"
        private const val SERVER_3 = "server_3_url"
        private const val TIMEOUT_PRESET = "timeout_preset"

        @Volatile private var instance: ServerSettingsRepository? = null

        fun get(context: Context): ServerSettingsRepository = instance ?: synchronized(this) {
            instance ?: ServerSettingsRepository(context.applicationContext).also { instance = it }
        }
    }
}
