package com.namaplay.app.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Round 77, item 4 — Live TV channel logos missing (Jason's screenshot:
 * 4 Music / Afra Film / Afra Series on the TV-icon placeholder, 4Kurd
 * on the NamaPlay splash mark, even with a VPN on).
 *
 * Live census 2026-12-16, fetched exactly as the app fetches
 * (iptv-org playlists + the app's image User-Agent):
 *
 * Persian playlist (languages/fas.m3u, the screenshot): 201 channels.
 *  - 37 (18.4%) have `tvg-logo=""` — no logo exists in iptv-org at
 *    all (verified against api/logos.json: 0 of the 37 have any logo
 *    entry, and none has a logo in index.m3u / index.country.m3u
 *    either). 4 Music, Afra Film and Afra Series are three of these:
 *    the TV icon was the honest fallback, not a loading failure.
 *  - 164 logo URLs (162 unique), all https: i.imgur.com 82,
 *    upload.wikimedia.org 54, i.ibb.co 9, static.telewebion.com 8,
 *    gemgroup.tv 7, 4 singletons. Probed individually: 151/162 return
 *    a real PNG/JPEG (median 24 KB, max 298 KB, 0 redirects).
 *  - Dead: 4Kurd's aparatchi.com SVG returns 200 text/html (domain
 *    seized — the HTML body is what Coil failed to decode, hence the
 *    splash-mark error painter), TM TV 404, GEM Pixel (i.ibb.co) 404.
 *  - static.telewebion.com (8) closes the connection from a foreign
 *    egress regardless of UA/Referer/HTTP version — geo/IP filtering:
 *    a foreign VPN exit can break these while it fixes imgur (which
 *    is filtered from Iranian IPs; no-UA imgur also 429s). No proxy
 *    is used (Jason rejected it).
 *  - i.ibb.co disconnects transiently (2/9 in the parallel census,
 *    both fine/404 on sequential retry) — a single Coil attempt with
 *    no retry turns that into a permanent-looking placeholder.
 *
 * Category playlist (index.m3u): 11,548 channels, 131 empty logos,
 * 9,983 unique logo URLs, all https. Stratified probe of 456
 * (every SVG/WebP/AVIF/GIF + top-host samples): 400 OK, 45x 403 —
 * 44 of them static.wikia.nocookie.net (126 channels here, 138 in
 * index.country.m3u). Root cause proven by UA matrix on the same
 * URL: the app's browser-like UA -> 403, no UA -> 200,
 * `NamaPlay (Android)` -> 200, browser UA + fandom Referer -> 200.
 * Wikimedia is the opposite (no UA / okhttp UA -> 403, descriptive
 * UA -> 200), which is why the browser UA was added in round 22.
 * Fix: per-host headers in NamaPlayApp's interceptor (see
 * [imageHeadersForHost]), not a global UA change, so poster hosts
 * keep the proven browser UA.
 *
 * Alternate logos: api/logos.json (35,978 entries, ~866 KB on the
 * wire gzipped) holds a second logo for 2,221 index.m3u channels
 * (2,612 in index.country.m3u) but for 0 fas.m3u channels. It is
 * therefore fetched lazily, only after a channel's own logo has
 * actually failed, and disk-cached for a week — Persian-mode users
 * with working logos never download it. Empty-logo channels never
 * trigger it either (census: they have no entry to find).
 *
 * Official-logo overrides below cover the fas.m3u channels whose
 * logo is empty/dead in iptv-org but whose broadcaster publishes a
 * real logo (each URL verified 200 image/png and eyeballed
 * 2026-12-16). Persiana's own site API (persianagroup.tv
 * /api/v1/channels) lists assets/logos/<id>.png per channel; the
 * eight empty-logo Persiana channels + 4Kurd (kurd4.png) come from
 * there. Persiana Latino / Teen / Vibe and 4 Music have no such
 * file (404) and stay on the TV icon — no invented logos.
 *
 * Cache poisoning: Coil writes a 200 response body to its disk
 * cache before decoding, so 4Kurd's seized-domain HTML is cached
 * under the logo URL and would keep failing even if the host
 * recovered. Channel logos therefore use a versioned cache key
 * ([cacheKey]) that orphans pre-round-77 entries.
 */
object ChannelLogoUrls {

    /** tvg-id base (before '@') -> verified official logo URL. */
    private val OFFICIAL_OVERRIDES: Map<String, String> = mapOf(
        // Persiana Media Group (persianagroup.tv/assets/logos/).
        "4Kurd.fr" to "https://persianagroup.tv/assets/logos/kurd4.png",
        "PersianaDocs.fr" to "https://persianagroup.tv/assets/logos/docs.png",
        "PersianaFight.fr" to "https://persianagroup.tv/assets/logos/fight.png",
        "PersianaFolk.fr" to "https://persianagroup.tv/assets/logos/folk.png",
        "PersianaMedical.fr" to "https://persianagroup.tv/assets/logos/medical.png",
        "PersianaReality.fr" to "https://persianagroup.tv/assets/logos/reality.png",
        "PersianaSeries.fr" to "https://persianagroup.tv/assets/logos/series.png",
        "PersianaTravel.fr" to "https://persianagroup.tv/assets/logos/travel.png",
        "PersianaTurkiye.fr" to "https://persianagroup.tv/assets/logos/turkey.png",
        // Broadcaster sites (website field in iptv-org channels.json).
        "PMCRoyale.ae" to "https://pmc.live/assets/fav/android-icon-192x192.png",
        "icnet3.ca" to
            "https://icnet.tv/wp-content/themes/icnet/img/favicons/android-icon-192x192.png",
        "IranNationalRevolutionTV.us" to "https://iranopasmigirim.com/images/tv-logo.png"
    )

    /** `4Kurd.fr@SD` -> `4Kurd.fr`; ids without a feed pass through. */
    fun baseChannelId(channelId: String): String =
        channelId.substringBefore('@').trim()

    fun officialOverride(channelId: String): String? =
        OFFICIAL_OVERRIDES[baseChannelId(channelId)]

    /**
     * Ordered logo candidates for a channel: the verified official
     * override first when one exists (for 4Kurd the playlist URL is
     * a seized domain serving HTML), then the playlist logo itself.
     * Empty when the playlist has no logo and no override exists —
     * the caller shows the TV icon without any network attempt.
     */
    fun candidates(channelId: String, playlistLogo: String): List<String> {
        val out = LinkedHashSet<String>()
        officialOverride(channelId)?.let { out.addAll(normalize(it)) }
        out.addAll(normalize(playlistLogo))
        return out.toList()
    }

    /**
     * One raw logo value -> attempt URLs. Protocol-relative values
     * gain https; plain http is tried over https first and as-is
     * second (cleartext is permitted app-wide, and some legacy logo
     * hosts have no working TLS). Non-http(s) values are dropped.
     * The current playlists are 100% https, so this is armour for
     * future playlist entries, not a census fix.
     */
    fun normalize(raw: String): List<String> {
        val url = raw.trim()
        return when {
            url.isEmpty() -> emptyList()
            url.startsWith("//") -> listOf("https:$url")
            url.startsWith("https://", ignoreCase = true) -> listOf(url)
            url.startsWith("http://", ignoreCase = true) ->
                listOf("https://" + url.substring(7), url)
            else -> emptyList()
        }
    }

    /**
     * Versioned Coil cache key for a channel logo. [retry] > 0 busts
     * both caches for the one transient-failure retry; the r77
     * prefix orphans entries cached before this round (including
     * 200-HTML bodies cached under the bare URL, see class doc).
     */
    fun cacheKey(url: String, retry: Int = 0): String =
        "channel-logo-r77|$retry|$url"

    /**
     * Headers for an image host. Wikia's CDN 403s browser-like UAs
     * (bot filter) but serves a descriptive app UA; every other host
     * keeps [defaultUserAgent] (Wikimedia 403s without a descriptive
     * UA, imgur 429s with none — both proven in the census).
     */
    fun imageHeadersForHost(host: String?, defaultUserAgent: String): Map<String, String> {
        val h = host?.lowercase().orEmpty()
        return if (h == "static.wikia.nocookie.net" || h.endsWith(".wikia.nocookie.net")) {
            mapOf(
                "User-Agent" to "NamaPlay (Android)",
                "Referer" to "https://logos.fandom.com/"
            )
        } else {
            mapOf("User-Agent" to defaultUserAgent)
        }
    }

    // -- Recently-failed memo -------------------------------------------------
    // Coil does not cache errors, so without this a dead logo is
    // re-fetched every time its card scrolls back into the grid.
    // 60 s is short enough that toggling a VPN and returning still
    // retries promptly.

    private val failedAtMs = HashMap<String, Long>()

    @Synchronized
    fun markFailed(key: String, nowMs: Long) {
        failedAtMs[key] = nowMs
    }

    @Synchronized
    fun recentlyFailed(key: String, nowMs: Long, windowMs: Long = 60_000): Boolean {
        val at = failedAtMs[key] ?: return false
        return nowMs - at in 0 until windowMs
    }

    // -- Alternate logo choice (api/logos.json) -------------------------------

    data class LogoEntry(
        val channel: String,
        val feed: String?,
        val inUse: Boolean,
        val format: String,
        val width: Int,
        val url: String
    )

    fun parseLogosJson(json: String): List<LogoEntry> {
        val array = JSONArray(json)
        val out = ArrayList<LogoEntry>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            val channel = obj.optString("channel").trim()
            if (url.isEmpty() || channel.isEmpty()) continue
            out.add(
                LogoEntry(
                    channel = channel,
                    feed = obj.optString("feed").trim().ifEmpty { null },
                    inUse = obj.optBoolean("in_use", false),
                    format = obj.optString("format").trim().uppercase(),
                    width = obj.optInt("width", 0),
                    url = url
                )
            )
        }
        return out
    }

    /**
     * Best alternate logo for [channelId] that is not one of the
     * already-tried [excludeUrls]: raster formats Coil decodes
     * natively first (PNG > JPEG > WebP > SVG), https over http,
     * feed-agnostic entries over feed-specific ones, and a sane
     * width (a 16 px favicon or a 6000 px press image both make a
     * poor card logo, but either beats the placeholder).
     */
    fun chooseAlternate(
        entries: List<LogoEntry>,
        channelId: String,
        excludeUrls: Set<String>
    ): String? {
        val base = baseChannelId(channelId)
        return entries.asSequence()
            .filter { it.channel == base && it.url !in excludeUrls }
            .flatMap { entry -> normalize(entry.url).map { entry to it } }
            .maxWithOrNull(
                compareBy(
                    { (entry, _) -> formatRank(entry.format) },
                    { (_, url) -> if (url.startsWith("https://")) 1 else 0 },
                    { (entry, _) -> if (entry.feed == null) 1 else 0 },
                    { (entry, _) -> if (entry.width in 100..2000) 1 else 0 },
                    { (entry, _) -> entry.width }
                )
            )?.second
    }

    private fun formatRank(format: String): Int = when (format) {
        "PNG" -> 4
        "JPEG", "JPG" -> 3
        "WEBP" -> 2
        "SVG" -> 1
        else -> 0
    }
}

/**
 * Lazy alternate-logo lookup against iptv-org's api/logos.json.
 * Fetched at most once per process (and disk-cached for a week),
 * only when a channel's own logo has failed — see [ChannelLogoUrls]
 * census notes. Any failure returns null; the card keeps its TV
 * icon. No proxying: the alternate URL is loaded directly.
 */
object ChannelLogoFallbacks {

    private const val LOGOS_URL = "https://iptv-org.github.io/api/logos.json"
    private const val CACHE_FILE = "iptv-logos-v1.json"
    private const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000

    /** Largest logos cache file read back (the real file is a few MB). */
    private const val MAX_CACHE_FILE_BYTES = 32L * 1024 * 1024

    private val mutex = Mutex()
    @Volatile
    private var entries: List<ChannelLogoUrls.LogoEntry>? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun alternateFor(
        context: Context,
        channelId: String,
        excludeUrls: Set<String>
    ): String? {
        val all = loadEntries(context) ?: return null
        return ChannelLogoUrls.chooseAlternate(all, channelId, excludeUrls)
    }

    private suspend fun loadEntries(context: Context): List<ChannelLogoUrls.LogoEntry>? {
        entries?.let { return it }
        return mutex.withLock {
            entries?.let { return it }
            val loaded = withContext(Dispatchers.IO) { loadEntriesBlocking(context) }
            if (loaded != null) entries = loaded
            loaded
        }
    }

    private fun loadEntriesBlocking(context: Context): List<ChannelLogoUrls.LogoEntry>? {
        val cacheFile = File(context.cacheDir, CACHE_FILE)
        val fresh = cacheFile.isFile &&
            System.currentTimeMillis() - cacheFile.lastModified() < CACHE_TTL_MS
        if (fresh) {
            parseOrNull(cacheFile)?.let { return it }
        }
        val downloaded = try {
            val request = Request.Builder()
                .url(LOGOS_URL)
                .header("User-Agent", "${com.namaplay.app.utils.appUserAgent} (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null
                else response.body?.string()?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
        if (downloaded != null) {
            val parsed = try {
                ChannelLogoUrls.parseLogosJson(downloaded)
            } catch (_: Exception) {
                null
            }
            if (parsed != null) {
                try {
                    // Temp + rename, so a kill mid-write cannot
                    // truncate the week-long disk cache.
                    val temp = File(
                        cacheFile.parentFile, cacheFile.name + ".tmp"
                    )
                    temp.writeText(downloaded)
                    if (!temp.renameTo(cacheFile)) {
                        temp.delete()
                        cacheFile.writeText(downloaded)
                    }
                } catch (_: Exception) {
                    // Disk cache is an optimisation; memory copy stands.
                }
                return parsed
            }
        }
        // Stale cache beats no alternate at all.
        return if (cacheFile.isFile) parseOrNull(cacheFile) else null
    }

    private fun parseOrNull(file: File): List<ChannelLogoUrls.LogoEntry>? = try {
        // Bounded: a corrupt/runaway cache file must not be
        // read whole into memory; oversized is dropped and
        // the caller refetches (cacheDir is disposable).
        if (!file.isFile || file.length() > MAX_CACHE_FILE_BYTES) {
            if (file.isFile) file.delete()
            null
        } else {
            ChannelLogoUrls.parseLogosJson(file.readText())
        }
    } catch (_: Exception) {
        null
    }
}
