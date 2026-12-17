package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 77, item 4 — Live TV logos missing even with a VPN on.
 * Census (2026-12-16, details in ChannelLogo.kt): fas.m3u 201
 * channels, 37 with tvg-logo="" and no logo anywhere in iptv-org
 * (4 Music, Afra Film/Series — Jason's screenshot), 4Kurd's logo
 * host seized serving HTML, Wikia logos 403ing the browser UA,
 * i.ibb.co disconnecting transiently. These tests pin the URL /
 * fallback logic that answers each cause.
 */
class ChannelLogoRound77Test {

    @Test
    fun emptyPlaylistLogoUsesVerifiedOfficialOverride() {
        // Persiana Series: tvg-logo="" in fas.m3u, real logo on the
        // broadcaster's own site.
        assertEquals(
            listOf("https://persianagroup.tv/assets/logos/series.png"),
            ChannelLogoUrls.candidates("PersianaSeries.fr@HD", "")
        )
        assertEquals(
            listOf("https://persianagroup.tv/assets/logos/turkey.png"),
            ChannelLogoUrls.candidates("PersianaTurkiye.fr@SD", "")
        )
    }

    @Test
    fun seizedDomainLogoIsDemotedBehindOfficialOverride() {
        // 4Kurd: playlist logo is aparatchi.com (seized, 200 HTML);
        // the official kurd4.png must be tried first, playlist last.
        assertEquals(
            listOf(
                "https://persianagroup.tv/assets/logos/kurd4.png",
                "https://www.aparatchi.com/images/chanells-logo/4kurd.svg"
            ),
            ChannelLogoUrls.candidates(
                "4Kurd.fr@SD",
                "https://www.aparatchi.com/images/chanells-logo/4kurd.svg"
            )
        )
    }

    @Test
    fun genuinelyLogolessChannelMakesNoAttempt() {
        // Afra Film/Series, 4 Music: no playlist logo, no override,
        // no logos.json entry — TV icon, zero network.
        assertTrue(ChannelLogoUrls.candidates("AfraFilm.ir@SD", "").isEmpty())
        assertTrue(ChannelLogoUrls.candidates("AfraSeries.ir@SD", "  ").isEmpty())
        assertTrue(ChannelLogoUrls.candidates("4Music.fr@SD", "").isEmpty())
        assertNull(ChannelLogoUrls.officialOverride("AfraFilm.ir@SD"))
    }

    @Test
    fun playlistLogoPassesThroughUnchanged() {
        val imgur = "https://i.imgur.com/PexhKwp.png"
        assertEquals(
            listOf(imgur),
            ChannelLogoUrls.candidates("4UTV.tr@SD", imgur)
        )
        val wikimedia = "https://upload.wikimedia.org/wikipedia/fa/3/39/Abadan_tv.png"
        assertEquals(
            listOf(wikimedia),
            ChannelLogoUrls.candidates("AbadanTV.ir@SD", wikimedia)
        )
    }

    @Test
    fun normalizeUpgradesHttpButKeepsOriginalAsFallback() {
        assertEquals(
            listOf("https://example.com/logo.png", "http://example.com/logo.png"),
            ChannelLogoUrls.normalize("http://example.com/logo.png")
        )
        assertEquals(
            listOf("https://example.com/logo.png"),
            ChannelLogoUrls.normalize("//example.com/logo.png")
        )
        assertEquals(
            listOf("https://example.com/logo.png"),
            ChannelLogoUrls.normalize("  https://example.com/logo.png  ")
        )
        assertTrue(ChannelLogoUrls.normalize("").isEmpty())
        assertTrue(ChannelLogoUrls.normalize("data:image/png;base64,AAAA").isEmpty())
        assertTrue(ChannelLogoUrls.normalize("not a url").isEmpty())
    }

    @Test
    fun baseChannelIdStripsFeedSuffix() {
        assertEquals("4Kurd.fr", ChannelLogoUrls.baseChannelId("4Kurd.fr@SD"))
        assertEquals("4Kurd.fr", ChannelLogoUrls.baseChannelId("4Kurd.fr"))
    }

    @Test
    fun wikiaGetsAppUaAndRefererOthersKeepBrowserUa() {
        // Proven by UA matrix: browser UA -> Wikia 403, app UA -> 200;
        // Wikimedia/imgur need the descriptive browser UA.
        val browserUa = "Mozilla/5.0 (Linux; Android 10; Mobile) NamaPlay/2.56.0"
        val wikia = ChannelLogoUrls.imageHeadersForHost(
            "static.wikia.nocookie.net", browserUa
        )
        assertEquals("NamaPlay (Android)", wikia["User-Agent"])
        assertEquals("https://logos.fandom.com/", wikia["Referer"])

        for (host in listOf(
            "upload.wikimedia.org", "i.imgur.com", "i.ibb.co",
            "images.pluto.tv", "persianagroup.tv", null
        )) {
            val headers = ChannelLogoUrls.imageHeadersForHost(host, browserUa)
            assertEquals(browserUa, headers["User-Agent"])
            assertNull(headers["Referer"])
        }
    }

    @Test
    fun cacheKeyIsVersionedAndRetryBustsIt() {
        val url = "https://www.aparatchi.com/images/chanells-logo/4kurd.svg"
        val first = ChannelLogoUrls.cacheKey(url)
        val retry = ChannelLogoUrls.cacheKey(url, retry = 1)
        // Never the bare URL: pre-r77 disk entries (200-HTML bodies)
        // must be orphaned, and the transient retry must re-fetch.
        assertFalse(first == url)
        assertFalse(first == retry)
        assertTrue(first.contains(url))
    }

    @Test
    fun recentlyFailedMemoExpires() {
        val key = "test-channel|logo"
        assertFalse(ChannelLogoUrls.recentlyFailed(key, nowMs = 1_000))
        ChannelLogoUrls.markFailed(key, nowMs = 1_000)
        assertTrue(ChannelLogoUrls.recentlyFailed(key, nowMs = 30_000))
        assertFalse(ChannelLogoUrls.recentlyFailed(key, nowMs = 61_000))
    }

    @Test
    fun alternateChoiceExcludesPrimaryAndPrefersRasterHttps() {
        val json = """
            [
              {"channel":"Example.tv","feed":null,"in_use":true,
               "format":"PNG","width":512,"url":"https://i.imgur.com/primary.png"},
              {"channel":"Example.tv","feed":"HD","in_use":false,
               "format":"SVG","width":512,"url":"https://example.com/logo.svg"},
              {"channel":"Example.tv","feed":null,"in_use":false,
               "format":"PNG","width":300,"url":"https://example.com/logo.png"},
              {"channel":"Other.tv","feed":null,"in_use":true,
               "format":"PNG","width":300,"url":"https://example.com/other.png"}
            ]
        """.trimIndent()
        val entries = ChannelLogoUrls.parseLogosJson(json)
        assertEquals(4, entries.size)
        assertEquals(
            "https://example.com/logo.png",
            ChannelLogoUrls.chooseAlternate(
                entries, "Example.tv@SD",
                excludeUrls = setOf("https://i.imgur.com/primary.png")
            )
        )
        // Nothing left once every Example.tv URL is excluded.
        assertNull(
            ChannelLogoUrls.chooseAlternate(
                entries, "Example.tv@SD",
                excludeUrls = setOf(
                    "https://i.imgur.com/primary.png",
                    "https://example.com/logo.svg",
                    "https://example.com/logo.png"
                )
            )
        )
        // fas.m3u reality: channel absent from logos.json entirely.
        assertNull(
            ChannelLogoUrls.chooseAlternate(entries, "AfraFilm.ir@SD", emptySet())
        )
    }

    @Test
    fun alternateChoiceNormalizesHttpAlternate() {
        val entries = listOf(
            ChannelLogoUrls.LogoEntry(
                channel = "Example.tv", feed = null, inUse = false,
                format = "PNG", width = 300, url = "http://example.com/logo.png"
            )
        )
        assertEquals(
            "https://example.com/logo.png",
            ChannelLogoUrls.chooseAlternate(entries, "Example.tv", emptySet())
        )
    }
}
