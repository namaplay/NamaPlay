package com.namaplay.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Application class: owns the app-wide Coil [ImageLoader].
 *
 * Round 22 (G) — Live TV channel logos not loading.
 *
 * Root causes found (live census, 2026-12-08, fas.m3u = 202 channels):
 *
 * 1. NO User-Agent -> Wikimedia 403 (PROVEN, in-app bug).
 *    Coil/OkHttp send no `User-Agent` header by default. Wikimedia
 *    rejects such requests with HTTP 403 (verified with curl: empty UA
 *    -> 403, browser UA -> 200 on the same URL seconds apart). 54 of the
 *    165 logo URLs (32.7%) are upload.wikimedia.org, so a third of all
 *    logos could never load in any network. Fixed here: every image
 *    request carries a browser-like UA with the app token appended.
 *
 * 2. SVG logos undecodable (category/country playlists).
 *    Coil 2 decodes PNG/JPEG/WebP out of the box, but SVG needs the
 *    coil-svg artifact + SvgDecoder. fas.m3u has only 1 SVG (4Kurd —
 *    its host domain is seized anyway, so it stays on the fallback),
 *    but index.m3u (category mode, 11,458 channels) has 125 SVG logos,
 *    so the decoder is registered generally here.
 *
 * 3. i.imgur.com filtered in Iran — NOT fixable in-app by headers.
 *    82 of 165 logo URLs (49.7%) are i.imgur.com. They return 200 from
 *    a clean network with any UA, at 32-way parallelism, so nothing in
 *    the app or the URLs is wrong with them; they are network-filtered
 *    for Iranian IPs. Public image proxies were tested as a fallback
 *    and all fail for imgur (images.weserv.nl -> imgur 429s its
 *    fetcher; api.allorigins.win -> 522; api.codetabs.com -> 521;
 *    corsproxy.io -> 401), so no proxy fallback is wired in — it would
 *    only add a flaky third-party dependency with no proven benefit.
 *    The remaining option for imgur is a proxy the user controls
 *    (e.g. a tiny Cloudflare Worker image proxy, like the Workers
 *    already used for Lexy) — a follow-up, not built here.
 *
 * What this loader deliberately does NOT change:
 * - No custom cache dir: Coil keeps its defaults (cacheDir/image_cache),
 *   so CacheUtils.clearCache() keeps working unchanged.
 * - Channels with genuinely no logo (tvg-logo="" — 37/201 in fas.m3u)
 *   still show the LiveTv icon from ChannelCard, not this loader.
 *
 * Round 77, item 4 — logos still missing even with a VPN on.
 * Full census in data/repository/ChannelLogo.kt. The one loader-level
 * cause: static.wikia.nocookie.net (126 index.m3u / 138
 * index.country.m3u logos) 403s this browser-like UA (bot filter)
 * while serving `NamaPlay (Android)` and no-UA requests with 200 —
 * proven by UA matrix on identical URLs. The interceptor below now
 * sends per-host headers (ChannelLogoUrls.imageHeadersForHost):
 * app UA + fandom Referer for Wikia, the round-22 browser UA
 * everywhere else (Wikimedia/imgur need a descriptive UA).
 * The rest of round 77 item 4 (empty/dead playlist logos, official
 * overrides, alternate-logo fallback, transient retry, versioned
 * cache keys, TV-icon instead of splash-mark error) lives in
 * ChannelLogo.kt + ChannelCard.
 */
class NamaPlayApp : Application(), ImageLoaderFactory {

    companion object {
        /**
         * Browser-like UA (Wikimedia requires a descriptive UA and 403s
         * requests without one) with the app token appended so the
         * traffic is identifiable.
         */
        // Round 112: derived from the real version, never stale.
        val IMAGE_USER_AGENT: String
            get() = com.namaplay.app.utils.browserAppUserAgent
    }

    override fun onCreate() {
        super.onCreate()
        // Round 65 (item 4): decode favourites/history/watched
        // into their in-memory caches off the main thread, so
        // first composition and card taps never wait on them.
        com.namaplay.app.utils.StorageUtils.prewarmCaches(this)
        // Exact size/duration probe successes survive restarts
        // (ProbeResultCache); the load is asynchronous and the
        // probes await it before any network work.
        com.namaplay.app.utils.ProbeResultCache.init(this)
        // Round 81, item 8: keep the automatic-backup schedule
        // alive and run one now if it is due (device was off, or
        // the setting arrived via a restored backup).
        com.namaplay.app.utils.AutoBackup.syncSchedule(this)
        // Round 100: restore in-app download records; anything that
        // was downloading when the process died resumes (or parks as
        // paused when Android refuses the foreground-service start).
        com.namaplay.app.downloads.DownloadManager.ensureLoaded(this)
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            // Slow / filtered networks: Coil/OkHttp defaults are 10s
            // connect + 10s read; give logo fetches more room before
            // they fall back to the error placeholder.
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                // Round 77, item 4: per-host headers — Wikia's CDN
                // 403s the browser-like UA, everything else needs it.
                val original = chain.request()
                val builder = original.newBuilder()
                com.namaplay.app.data.repository.ChannelLogoUrls
                    .imageHeadersForHost(original.url.host, IMAGE_USER_AGENT)
                    .forEach { (name, value) -> builder.header(name, value) }
                chain.proceed(builder.build())
            })
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .components {
                // SVG channel logos (see class doc, cause 2).
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .build()
            }
            // Round 61, item 2: explicit 160ms, not Coil's 400ms
            // default — poster crossfades stacked under the screen
            // transition + card stagger and made every arrival feel
            // like it was still loading long after the tap.
            .crossfade(120)
            .build()
    }
}
