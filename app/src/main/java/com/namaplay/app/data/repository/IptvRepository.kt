package com.namaplay.app.data.repository

import com.namaplay.app.data.model.TvChannel
import com.namaplay.app.utils.appUserAgent
import com.namaplay.app.data.model.isSupportedLiveStreamUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Repository for fetching and parsing live TV channels from the
 * iptv-org public playlists (https://github.com/iptv-org/iptv).
 */
class IptvRepository {

    companion object {
        // Default playlist: Persian language channels
        const val PERSIAN_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/fas.m3u"

        // Grouped by country
        const val COUNTRY_PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.country.m3u"

        // Grouped by category
        const val CATEGORY_PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.m3u"

        // Simple in-memory cache so switching tabs doesn't re-download
        // playlists. Concurrent: playlist fetches run on IO threads and
        // can race (country + category pickers, tab switches).
        // Round 110: entries expire — before, a playlist was
        // cached for the whole process lifetime, so channel /
        // stream-URL changes never arrived until the app was
        // killed. [forceRefresh] still bypasses at once.
        private val cache =
            ConcurrentHashMap<String, Pair<Long, List<TvChannel>>>()

        // Round 122: one shared download per playlist URL.
        // Filter switches cancel their caller, not this work:
        // switching away and back joins the same fetch instead
        // of restarting a multi-megabyte playlist from zero
        // (the stuck-spinner report). Picker + channel loads
        // for the same URL also share it.
        private val inFlight =
            ConcurrentHashMap<String, Deferred<List<TvChannel>>>()
        private val fetchScope =
            CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private const val BASE_URL = "https://iptv-org.github.io/iptv"

        /** Small per-country playlist (instead of the whole index). */
        fun countryPlaylistUrl(country: String): String? {
            val code = when (country) {
                "International" -> "int"
                "United Kingdom" -> "uk" // iptv-org uses uk, not gb
                else -> ENGLISH_NAME_TO_ISO[country]?.lowercase()
            } ?: return null
            return "$BASE_URL/countries/$code.m3u"
        }

        /** Small per-category playlist. */
        fun categoryPlaylistUrl(category: String): String =
            "$BASE_URL/categories/${category.lowercase()}.m3u"

        /**
         * Round 125: the same generated playlist on three hosts.
         * iptv-org.github.io is slow/blocked on Jason's network
         * (Persian list and pickers spun forever), so the fetch
         * races the Pages host against the jsDelivr and raw
         * GitHub mirrors of the gh-pages branch and takes the
         * first answer. Paths verified on gh-pages 2026-12-25:
         * languages/, countries/, categories/ at branch root.
         */
        internal fun playlistMirrorUrls(playlistUrl: String): List<String> {
            if (!playlistUrl.startsWith("$BASE_URL/")) {
                return listOf(playlistUrl)
            }
            val path = playlistUrl.removePrefix("$BASE_URL/")
            return listOf(
                playlistUrl,
                "https://cdn.jsdelivr.net/gh/iptv-org/iptv@gh-pages/$path",
                "https://raw.githubusercontent.com/iptv-org/iptv/gh-pages/$path"
            )
        }

        /** Picker names, built in: opening a picker needs no network. */
        val countryNames: List<String> by lazy {
            (COUNTRY_FLAGS.keys + "Iran")
                .filter { it != "Undefined" && it != "Turkey" }
                .sorted()
        }

        val categoryNames: List<String> by lazy {
            CATEGORY_FA.keys.filter { it != "Undefined" }.sorted()
        }

        internal const val CACHE_TTL_MS = 6L * 60 * 60 * 1000

        internal fun cacheFresh(
            storedAtMs: Long,
            nowMs: Long
        ): Boolean = nowMs - storedAtMs in 0 until CACHE_TTL_MS

        /**
         * Emoji flag for a country name used by iptv-org group-titles.
         * Falls back to a generic globe if the country is unknown.
         *
         * Round 67, item 1: Iran returns "" — its flag is the bundled
         * Lion and Sun image, rendered by CountryFlagLabel
         * (components/CountryFlag.kt), never the 🇮🇷 emoji (Islamic
         * Republic emblem). Returning empty here means a call site
         * that still concatenates flagFor into a string shows just
         * the country name instead of the wrong flag.
         */
        fun flagFor(country: String): String =
            if (CountryNames.isIranName(country)) ""
            else COUNTRY_FLAGS[country] ?: "\uD83C\uDF10" // 🌐

        /**
         * Localised display name for an iptv-org country group-title.
         *
         * The playlists (index.country.m3u) carry English country names only
         * (190 distinct values, verified live 2026-12-07). In FA locale the
         * real Persian country name is used, resolved through
         * [java.util.Locale] display names (CLDR data, no hardcoded list of
         * ~190 translations): English name -> ISO code -> Persian name.
         * "International" / "Undefined" are not countries and are handled
         * explicitly. Unknown names fall back to the raw English value.
         * In EN locale the name is returned unchanged.
         */
        fun displayCountryName(country: String, language: String): String {
            if (language != "fa") return country
            when (country.trim()) {
                "International" -> return "بین‌المللی"
                "Undefined" -> return "تعریف‌نشده"
            }
            val code = ENGLISH_NAME_TO_ISO[country.trim()] ?: return country
            return try {
                java.util.Locale("", code).getDisplayCountry(java.util.Locale("fa"))
                    .takeIf { it.isNotBlank() } ?: country
            } catch (_: Exception) {
                country
            }
        }

        /**
         * Localised display name for an iptv-org category group-title.
         *
         * Category group-titles (index.m3u, languages/fas.m3u) are English,
         * a closed set of ~29 base categories, sometimes joined with ';'
         * ("Animation;Kids"). Each segment is translated via [CATEGORY_FA]
         * and re-joined with "، " in FA locale; unknown segments are left
         * as-is. In EN locale the value is returned unchanged.
         */
        fun displayCategoryName(category: String, language: String): String {
            if (language != "fa") return category
            return category.split(';').joinToString("، ") { segment ->
                val name = segment.trim()
                CATEGORY_FA[name] ?: name
            }
        }

        /** English country name -> ISO 3166 code, built from Locale data. */
        private val ENGLISH_NAME_TO_ISO: Map<String, String> by lazy {
            val map = mutableMapOf<String, String>()
            for (code in java.util.Locale.getISOCountries()) {
                val name = java.util.Locale("", code)
                    .getDisplayCountry(java.util.Locale.ENGLISH)
                if (name.isNotBlank()) map[name] = code
            }
            // iptv-org spellings that CLDR display names do not match
            // (CLDR: "Côte d'Ivoire", "Czechia", "Cabo Verde", "Türkiye",
            // "Congo - Kinshasa"/"Congo - Brazzaville", "Hong Kong SAR China",
            // "Macao SAR China", "Réunion", "Curaçao", "St. Kitts & Nevis",
            // "St. Lucia", "St. Vincent & Grenadines", "Caribbean Netherlands",
            // "Vatican", "Palestine, State of", "Myanmar (Burma)",
            // "Antigua & Barbuda", "Bosnia & Herzegovina", "Trinidad & Tobago";
            // "Kosovo" has no ISO 3166 code (XK is user-assigned), so
            // getISOCountries() never yields it).
            map.putAll(
                mapOf(
                    "Ivory Coast" to "CI", "Czech Republic" to "CZ", "Cape Verde" to "CV",
                    "Turkey" to "TR", "Turkiye" to "TR",
                    "Democratic Republic of the Congo" to "CD",
                    "Republic of the Congo" to "CG",
                    "Hong Kong" to "HK", "Macao" to "MO", "Reunion" to "RE",
                    "Curacao" to "CW",
                    "Saint Kitts and Nevis" to "KN", "Saint Lucia" to "LC",
                    "Saint Vincent and the Grenadines" to "VC",
                    "Bonaire" to "BQ", "Vatican City" to "VA",
                    "Palestine" to "PS", "Myanmar" to "MM",
                    "Antigua and Barbuda" to "AG", "Bosnia and Herzegovina" to "BA",
                    "Trinidad and Tobago" to "TT", "Kosovo" to "XK"
                )
            )
            map
        }

        /** Base iptv-org category -> Persian name (closed set, live 2026-12-07). */
        private val CATEGORY_FA: Map<String, String> = mapOf(
            "Animation" to "انیمیشن", "Auto" to "خودرو", "Business" to "کسب‌وکار",
            "Classic" to "کلاسیک", "Comedy" to "کمدی", "Cooking" to "آشپزی",
            "Culture" to "فرهنگ", "Documentary" to "مستند", "Education" to "آموزش",
            "Entertainment" to "سرگرمی", "Family" to "خانوادگی", "General" to "عمومی",
            "Interactive" to "تعاملی", "Kids" to "کودکان", "Legislative" to "قانون‌گذاری",
            "Lifestyle" to "سبک زندگی", "Movies" to "فیلم‌ها", "Music" to "موسیقی",
            "News" to "اخبار", "Outdoor" to "فضای باز", "Public" to "دسترسی عمومی",
            "Relax" to "آرامش", "Religious" to "مذهبی", "Science" to "علمی",
            "Series" to "سریال‌ها", "Shop" to "خرید", "Sports" to "ورزشی",
            "Travel" to "سفر", "Undefined" to "تعریف‌نشده", "Weather" to "هواشناسی"
        )

        private val COUNTRY_FLAGS: Map<String, String> = mapOf(
            "Afghanistan" to "🇦🇫", "Albania" to "🇦🇱", "Algeria" to "🇩🇿", "Andorra" to "🇦🇩",
            "Angola" to "🇦🇴", "Antigua and Barbuda" to "🇦🇬", "Argentina" to "🇦🇷", "Armenia" to "🇦🇲",
            "Aruba" to "🇦🇼", "Australia" to "🇦🇺", "Austria" to "🇦🇹", "Azerbaijan" to "🇦🇿",
            "Bahamas" to "🇧🇸", "Bahrain" to "🇧🇭", "Bangladesh" to "🇧🇩", "Barbados" to "🇧🇧",
            "Belarus" to "🇧🇾", "Belgium" to "🇧🇪", "Belize" to "🇧🇿", "Benin" to "🇧🇯",
            "Bolivia" to "🇧🇴", "Bonaire" to "🇧🇶", "Bosnia and Herzegovina" to "🇧🇦", "Brazil" to "🇧🇷",
            "British Virgin Islands" to "🇻🇬", "Brunei" to "🇧🇳", "Bulgaria" to "🇧🇬", "Burkina Faso" to "🇧🇫",
            "Burundi" to "🇧🇮", "Cambodia" to "🇰🇭", "Cameroon" to "🇨🇲", "Canada" to "🇨🇦", "Cape Verde" to "🇨🇻",
            "Chad" to "🇹🇩", "Chile" to "🇨🇱", "China" to "🇨🇳", "Colombia" to "🇨🇴",
            "Comoros" to "🇰🇲", "Costa Rica" to "🇨🇷", "Croatia" to "🇭🇷", "Cuba" to "🇨🇺",
            "Curacao" to "🇨🇼", "Cyprus" to "🇨🇾", "Czech Republic" to "🇨🇿",
            "Democratic Republic of the Congo" to "🇨🇩", "Denmark" to "🇩🇰", "Dominica" to "🇩🇲",
            "Dominican Republic" to "🇩🇴", "Ecuador" to "🇪🇨", "Egypt" to "🇪🇬", "El Salvador" to "🇸🇻",
            "Equatorial Guinea" to "🇬🇶", "Eritrea" to "🇪🇷", "Estonia" to "🇪🇪", "Ethiopia" to "🇪🇹",
            "Fiji" to "🇫🇯", "Finland" to "🇫🇮", "France" to "🇫🇷", "French Guiana" to "🇬🇫",
            "French Polynesia" to "🇵🇫", "Gabon" to "🇬🇦", "Gambia" to "🇬🇲", "Georgia" to "🇬🇪",
            "Germany" to "🇩🇪", "Ghana" to "🇬🇭", "Greece" to "🇬🇷", "Greenland" to "🇬🇱",
            "Grenada" to "🇬🇩", "Guadeloupe" to "🇬🇵", "Guam" to "🇬🇺", "Guatemala" to "🇬🇹",
            "Guernsey" to "🇬🇬", "Guinea" to "🇬🇳", "Guinea-Bissau" to "🇬🇼", "Guyana" to "🇬🇾",
            "Haiti" to "🇭🇹", "Honduras" to "🇭🇳", "Hong Kong" to "🇭🇰", "Hungary" to "🇭🇺",
            "Iceland" to "🇮🇸", "India" to "🇮🇳", "Indonesia" to "🇮🇩", "International" to "🌍",
            // No "Iran" entry: Lion and Sun image, never 🇮🇷 (round 67).
            "Iraq" to "🇮🇶", "Ireland" to "🇮🇪", "Israel" to "🇮🇱",
            "Italy" to "🇮🇹", "Ivory Coast" to "🇨🇮", "Jamaica" to "🇯🇲", "Japan" to "🇯🇵",
            "Jersey" to "🇯🇪", "Jordan" to "🇯🇴", "Kazakhstan" to "🇰🇿", "Kenya" to "🇰🇪",
            "Kiribati" to "🇰🇮", "Kosovo" to "🇽🇰", "Kuwait" to "🇰🇼", "Kyrgyzstan" to "🇰🇬",
            "Laos" to "🇱🇦", "Latvia" to "🇱🇻", "Lebanon" to "🇱🇧", "Lesotho" to "🇱🇸",
            "Liberia" to "🇱🇷", "Libya" to "🇱🇾", "Liechtenstein" to "🇱🇮", "Lithuania" to "🇱🇹",
            "Luxembourg" to "🇱🇺", "Macao" to "🇲🇴", "Madagascar" to "🇲🇬", "Malawi" to "🇲🇼",
            "Malaysia" to "🇲🇾", "Maldives" to "🇲🇻", "Mali" to "🇲🇱", "Malta" to "🇲🇹",
            "Martinique" to "🇲🇶", "Mauritania" to "🇲🇷", "Mauritius" to "🇲🇺", "Mexico" to "🇲🇽",
            "Moldova" to "🇲🇩", "Monaco" to "🇲🇨", "Mongolia" to "🇲🇳", "Montenegro" to "🇲🇪",
            "Montserrat" to "🇲🇸", "Morocco" to "🇲🇦", "Mozambique" to "🇲🇿", "Myanmar" to "🇲🇲",
            "Namibia" to "🇳🇦", "Nepal" to "🇳🇵", "Netherlands" to "🇳🇱", "New Caledonia" to "🇳🇨",
            "New Zealand" to "🇳🇿", "Nicaragua" to "🇳🇮", "Niger" to "🇳🇪", "Nigeria" to "🇳🇬", "North Korea" to "🇰🇵",
            "North Macedonia" to "🇲🇰", "Norway" to "🇳🇴", "Oman" to "🇴🇲", "Pakistan" to "🇵🇰",
            "Palestine" to "🇵🇸", "Panama" to "🇵🇦", "Papua New Guinea" to "🇵🇬", "Paraguay" to "🇵🇾",
            "Peru" to "🇵🇪", "Philippines" to "🇵🇭", "Poland" to "🇵🇱", "Portugal" to "🇵🇹",
            "Puerto Rico" to "🇵🇷", "Qatar" to "🇶🇦", "Republic of the Congo" to "🇨🇬",
            "Reunion" to "🇷🇪", "Romania" to "🇷🇴", "Russia" to "🇷🇺", "Rwanda" to "🇷🇼",
            "Saint Kitts and Nevis" to "🇰🇳", "Saint Lucia" to "🇱🇨",
            "Saint Vincent and the Grenadines" to "🇻🇨", "Samoa" to "🇼🇸", "San Marino" to "🇸🇲",
            "Saudi Arabia" to "🇸🇦", "Senegal" to "🇸🇳", "Serbia" to "🇷🇸", "Seychelles" to "🇸🇨",
            "Sierra Leone" to "🇸🇱", "Singapore" to "🇸🇬", "Sint Maarten" to "🇸🇽",
            "Slovakia" to "🇸🇰", "Slovenia" to "🇸🇮", "Somalia" to "🇸🇴", "South Africa" to "🇿🇦",
            "South Korea" to "🇰🇷", "South Sudan" to "🇸🇸", "Spain" to "🇪🇸", "Sri Lanka" to "🇱🇰",
            "Sudan" to "🇸🇩", "Suriname" to "🇸🇷", "Sweden" to "🇸🇪", "Switzerland" to "🇨🇭",
            "Syria" to "🇸🇾", "Taiwan" to "🇹🇼", "Tajikistan" to "🇹🇯", "Tanzania" to "🇹🇿",
            "Thailand" to "🇹🇭", "Togo" to "🇹🇬", "Tonga" to "🇹🇴", "Trinidad and Tobago" to "🇹🇹",
            "Tunisia" to "🇹🇳", "Turkiye" to "🇹🇷", "Turkey" to "🇹🇷", "Turkmenistan" to "🇹🇲",
            "Uganda" to "🇺🇬", "Ukraine" to "🇺🇦", "Undefined" to "🌐",
            "United Arab Emirates" to "🇦🇪", "United Kingdom" to "🇬🇧", "United States" to "🇺🇸",
            "Uruguay" to "🇺🇾", "Uzbekistan" to "🇺🇿", "Vanuatu" to "🇻🇺", "Vatican City" to "🇻🇦",
            "Venezuela" to "🇻🇪", "Vietnam" to "🇻🇳", "Western Sahara" to "🇪🇭", "Yemen" to "🇾🇪",
            "Zambia" to "🇿🇲", "Zimbabwe" to "🇿🇼"
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        // Whole-call budget: a drip-feeding server must not hold a
        // playlist load (and its spinner) open indefinitely.
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Fetch and parse an M3U playlist into a list of [TvChannel].
     * Results are cached in memory for the lifetime of the process.
     */
    suspend fun getChannels(playlistUrl: String, forceRefresh: Boolean = false): List<TvChannel> {
        val cached = cache[playlistUrl]
        if (!forceRefresh && cached != null) {
            if (cacheFresh(cached.first, System.currentTimeMillis())) {
                return cached.second
            }
            // Stale cache: show it at once and refresh in the
            // background (shared in-flight). A failed refresh
            // keeps the stale channels instead of a spinner /
            // error; the next load picks up the refreshed cache.
            startFetch(playlistUrl)
            return cached.second
        }
        // No cache (or explicit refresh): join the shared
        // fetch. Cancelling this caller does not cancel it.
        return startFetch(playlistUrl).await()
    }

    private fun startFetch(
        playlistUrl: String
    ): Deferred<List<TvChannel>> =
        inFlight[playlistUrl] ?: run {
            val deferred = fetchScope.async {
                fetchChannels(playlistUrl)
            }
            deferred.invokeOnCompletion {
                inFlight.remove(playlistUrl, deferred)
            }
            // API 23: ConcurrentMap.putIfAbsent (API 1) instead
            // of computeIfAbsent (API 24); a racing fetch wins
            // and this one is cancelled unused.
            val winner = inFlight.putIfAbsent(playlistUrl, deferred)
            if (winner != null) {
                deferred.cancel()
                winner
            } else {
                deferred
            }
        }

    private suspend fun fetchChannels(playlistUrl: String): List<TvChannel> {
        // Round 125: race the mirrors, first success wins, the
        // rest are cancelled. No retryTransientNetwork here:
        // its 30s budget let a 25s call start a second and
        // third attempt, so one load could spin past 75s and
        // Retry just rejoined the same stuck fetch. One bounded
        // 12s attempt per mirror, in parallel, is the budget.
        val channels = supervisorScope {
            val pending = playlistMirrorUrls(playlistUrl)
                .map { url ->
                    async(Dispatchers.IO) {
                        runCatching { fetchOne(url) }
                    }
                }
                .toMutableList()
            var lastError: Throwable? = null
            var result: List<TvChannel>? = null
            while (pending.isNotEmpty() && result == null) {
                val (done, outcome) = select {
                    pending.forEach { deferred ->
                        deferred.onAwait { deferred to it }
                    }
                }
                pending.remove(done)
                outcome.onSuccess { result = it }
                    .onFailure { lastError = it }
            }
            pending.forEach { it.cancel() }
            result ?: throw (lastError
                ?: java.io.IOException("Playlist load failed"))
        }
        if (channels.isNotEmpty()) {
            cache[playlistUrl] =
                System.currentTimeMillis() to channels
        }
        return channels
    }

    private suspend fun fetchOne(url: String): List<TvChannel> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 10) $appUserAgent")
            .build()
        val result = client.newCall(request).executeCancellableBodyString()
        if (result.code !in 200..299) {
            throw HttpStatusException(result.code, result.retryAfterMs)
        }
        val body = result.body?.takeIf { it.isNotBlank() }
            ?: throw java.io.IOException("Empty playlist response")
        // Parsing on the IO thread this runs on, never main.
        val channels = parseM3u(body)
        if (channels.isEmpty()) {
            throw java.io.IOException("Playlist had no channels")
        }
        return channels
    }

    /**
     * Parses an extended M3U playlist. Supports:
     *  - #EXTINF attributes: tvg-id, tvg-logo, group-title, http-user-agent, http-referrer
     *  - #EXTVLCOPT:http-user-agent / http-referrer directives
     */
    fun parseM3u(content: String): List<TvChannel> {
        val channels = ArrayList<TvChannel>(4096)
        var name = ""
        var logo = ""
        var group = ""
        var tvgId = ""
        var userAgent: String? = null
        var referer: String? = null
        var pendingInfo = false
        var pendingGroup = ""
        var index = 0

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    tvgId = extractAttr(line, "tvg-id")
                    logo = extractAttr(line, "tvg-logo")
                    // Round 110: an #EXTGRP before the entry is
                    // the group when group-title is absent.
                    group = extractAttr(line, "group-title")
                        .ifEmpty { pendingGroup }
                    userAgent = extractAttr(line, "http-user-agent").ifEmpty { null }
                    referer = extractAttr(line, "http-referrer").ifEmpty { null }
                    name = extInfName(line)
                    pendingInfo = true
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    // Round 110: #EXTGRP was ignored entirely,
                    // so playlists that group only via EXTGRP
                    // showed every channel ungrouped. It applies
                    // to the pending entry (after #EXTINF) or,
                    // before one, to the next entry.
                    val extGroup = line.substringAfter(':').trim()
                    if (pendingInfo) {
                        if (group.isEmpty()) group = extGroup
                    } else {
                        pendingGroup = extGroup
                    }
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    // Round 110: removePrefix is case-sensitive;
                    // a lowercase #extvlcopt: line kept its
                    // prefix and the option never matched.
                    val opt = line.substringAfter(':')
                    when {
                        opt.startsWith("http-user-agent=", ignoreCase = true) ->
                            userAgent = opt.substringAfter('=').trim().ifEmpty { null }
                        opt.startsWith("http-referrer=", ignoreCase = true) ->
                            referer = opt.substringAfter('=').trim().ifEmpty { null }
                    }
                }
                line.startsWith("#") -> {
                    // Other directives (#EXTM3U, #EXTGRP etc.) — ignore
                }
                else -> {
                    // Stream URL line. Round 112: only
                    // http(s) streams are listed — rtmp/rtmps/
                    // rtsp/udp/rtp need Media3 modules that are
                    // not bundled (see isSupportedLiveStreamUrl),
                    // so showing those channels only produced
                    // a player error on tap. The entry state
                    // below still resets, so a filtered channel
                    // never merges into the next one.
                    if (pendingInfo && isSupportedLiveStreamUrl(line)) {
                        channels.add(
                            TvChannel(
                                id = tvgId.ifEmpty { "ch_$index" },
                                name = name.ifEmpty { "Channel ${index + 1}" },
                                logo = logo,
                                group = group,
                                url = line,
                                userAgent = userAgent,
                                referer = referer
                            )
                        )
                        index++
                    }
                    // Reset state for the next entry
                    name = ""
                    logo = ""
                    group = ""
                    tvgId = ""
                    userAgent = null
                    referer = null
                    pendingInfo = false
                    pendingGroup = ""
                }
            }
        }
        return channels
    }

    /**
     * Channel name from an #EXTINF line: everything after the first
     * comma that is outside quoted attribute values. (The old
     * substringAfterLast(',') truncated names containing a comma, and
     * a comma inside e.g. group-title="News, World" must not split.)
     */
    private fun extInfName(line: String): String {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return line.substring(i + 1).trim()
            }
        }
        return ""
    }

    /**
     * Stream schemes a playlist entry may carry, supported or
     * not. Kept for recognising stream lines; [parseM3u] only
     * lists the supported subset (round 112).
     */
    internal fun isStreamUrl(line: String): Boolean {
        val lower = line.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("rtmps://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://")
    }

    private fun extractAttr(line: String, attr: String): String {
        // Round 110: attribute names are case-insensitive in
        // the wild (TVG-ID, Group-Title); exact-case lookup
        // dropped them.
        val key = "$attr=\""
        val start = line.indexOf(key, ignoreCase = true)
        if (start == -1) return ""
        val valueStart = start + key.length
        val end = line.indexOf('"', valueStart)
        if (end == -1) return ""
        return line.substring(valueStart, end).trim()
    }
}
