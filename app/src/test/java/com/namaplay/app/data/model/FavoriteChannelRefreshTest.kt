package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 110 — stale favourite-channel stream URLs refresh from a
 * fresh playlist (strict id+name match only), and country /
 * category selections are remembered distinctly (source census
 * in PlayerPipRetryLiveSelectionTest covers the ViewModel wiring).
 */
class FavoriteChannelRefreshTest {

    private fun favorite(
        id: String = "chan.ir",
        name: String = "Channel One",
        url: String = "https://old.example.com/one.m3u8"
    ) = FavoriteChannel(
        id = id, name = name, logo = "old.png",
        group = "Iran", url = url
    )

    private fun playlistChannel(
        id: String = "chan.ir",
        name: String = "Channel One",
        url: String = "https://new.example.com/one.m3u8?token=abc",
        userAgent: String? = "UA",
        referer: String? = "https://ref.example.com"
    ) = TvChannel(
        id = id, name = name, logo = "new.png",
        group = "Iran", url = url,
        userAgent = userAgent, referer = referer
    )

    @Test
    fun `moved stream url refreshes with its headers`() {
        val refreshed = refreshFavoriteChannels(
            listOf(favorite()), listOf(playlistChannel())
        ).single()
        assertEquals(
            "https://new.example.com/one.m3u8?token=abc", refreshed.url
        )
        assertEquals("UA", refreshed.userAgent)
        assertEquals("https://ref.example.com", refreshed.referer)
        assertEquals("new.png", refreshed.logo)
        // Identity/order fields are untouched.
        assertEquals("chan.ir", refreshed.id)
        assertEquals("Channel One", refreshed.name)
    }

    @Test
    fun `same id different name never refreshes`() {
        val fav = favorite()
        assertEquals(
            listOf(fav),
            refreshFavoriteChannels(
                listOf(fav),
                listOf(playlistChannel(name = "Other Channel"))
            )
        )
    }

    @Test
    fun `ambiguous playlist id never refreshes`() {
        val fav = favorite()
        assertEquals(
            listOf(fav),
            refreshFavoriteChannels(
                listOf(fav),
                listOf(
                    playlistChannel(url = "https://a.example.com/1.m3u8"),
                    playlistChannel(url = "https://b.example.com/2.m3u8")
                )
            )
        )
    }

    @Test
    fun `duplicate favourite ids and blank ids never refresh`() {
        val fav = favorite()
        assertEquals(
            listOf(fav, fav),
            refreshFavoriteChannels(
                listOf(fav, fav), listOf(playlistChannel())
            )
        )
        val blank = favorite(id = "")
        assertEquals(
            listOf(blank),
            refreshFavoriteChannels(
                listOf(blank), listOf(playlistChannel(id = ""))
            )
        )
    }

    @Test
    fun `unmatched and unchanged favourites stay as stored`() {
        val fav = favorite()
        assertEquals(
            listOf(fav),
            refreshFavoriteChannels(listOf(fav), emptyList())
        )
        assertEquals(
            listOf(fav),
            refreshFavoriteChannels(
                listOf(fav),
                listOf(
                    playlistChannel(
                        url = fav.url, userAgent = null, referer = null
                    )
                )
            )
        )
    }

    @Test
    fun `name matching ignores case and extra spaces`() {
        val refreshed = refreshFavoriteChannels(
            listOf(favorite(name = "Channel  One")),
            listOf(playlistChannel(name = "channel one"))
        ).single()
        assertEquals(
            "https://new.example.com/one.m3u8?token=abc", refreshed.url
        )
    }
}
