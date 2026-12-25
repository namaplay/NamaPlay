package com.namaplay.app.data.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Connection-timeout preset for catalogue requests (round 30;
 * values raised round 65, item 2). The old Normal read timeout
 * (6 s) failed slow-but-working requests — search is a substring
 * scan and regularly needs longer — and the full connection-error
 * screen appeared while the servers were up. Read timeouts now
 * give a working server room to answer; call timeouts still cap
 * the whole failover chain, and the retry budget in
 * NetworkRetry.kt bounds the total wait before an error shows.
 * Fast suits good connections, Slow suits slow networks.
 */
enum class ConnectionTimeoutPreset(
    val connectSeconds: Long,
    val readSeconds: Long,
    val callSeconds: Long
) {
    FAST(3, 8, 30),
    NORMAL(6, 15, 45),
    SLOW(12, 30, 90);

    companion object {
        /** Unknown stored values (e.g. written by a future build) fall back to Normal. */
        fun fromName(name: String?): ConnectionTimeoutPreset =
            values().firstOrNull { it.name == name } ?: NORMAL
    }
}

/** Only the catalogue API uses these servers; media URLs and IPTV have their own hosts. */
data class ServerSettings(
    val automatic: Boolean = true,
    val currentServer: Int = 1,
    val server2Url: String = DEFAULT_SERVER_2,
    val server3Url: String = DEFAULT_SERVER_3,
    val timeoutPreset: ConnectionTimeoutPreset = ConnectionTimeoutPreset.NORMAL
) {
    fun urlFor(number: Int): String = when (number) {
        1 -> DEFAULT_SERVER_1
        2 -> server2Url
        3 -> server3Url
        else -> throw IllegalArgumentException("Unknown server number")
    }

    companion object {
        const val DEFAULT_SERVER_1 = "https://server-hi-speed-iran.info"
        // Round 110: servers 2/3 were plain HTTP. Both hosts
        // serve the same origin over HTTPS (verified 2026-12-23:
        // valid TLS, root redirects stay on https, same as
        // server 1), so the defaults are HTTPS now and no
        // catalogue request needs cleartext.
        const val DEFAULT_SERVER_2 = "https://server-majazi-iran.info"
        const val DEFAULT_SERVER_3 = "https://server-win-iran.info"

        /** Built-in catalogue hosts (for the HTTP→HTTPS upgrade). */
        private val BUILTIN_HOSTS = setOf(
            "server-hi-speed-iran.info",
            "server-majazi-iran.info",
            "server-win-iran.info"
        )

        /**
         * A server is an origin, not an arbitrary URL/path.
         * User-supplied hosts must use HTTPS. The built-in hosts
         * typed/stored as HTTP (every install before round 110
         * persisted the old HTTP defaults) are upgraded to their
         * HTTPS origin instead of being kept on cleartext or
         * rejected.
         */
        fun normalizeEditableUrl(input: String): String? {
            val url = input.trim().toHttpUrlOrNull() ?: return null
            if (url.username.isNotEmpty() || url.password.isNotEmpty() ||
                url.encodedPath != "/" || url.encodedQuery != null || url.fragment != null
            ) return null
            if (url.scheme == "http" && url.host in BUILTIN_HOSTS) {
                return "https://${url.host}" +
                    if (url.port != 80) ":${url.port}" else ""
            }
            if (url.scheme != "https") return null
            return url.toString().removeSuffix("/")
        }
    }
}
