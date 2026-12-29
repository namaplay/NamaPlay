package com.namaplay.app

import com.namaplay.app.data.repository.IptvRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveTvPlaylistLoadingTest {
    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun smallPlaylistsPerCountryAndCategory() {
        assertEquals(
            "https://iptv-org.github.io/iptv/countries/bh.m3u",
            IptvRepository.countryPlaylistUrl("Bahrain")
        )
        assertEquals(
            "https://iptv-org.github.io/iptv/countries/ir.m3u",
            IptvRepository.countryPlaylistUrl("Iran")
        )
        assertEquals(
            "https://iptv-org.github.io/iptv/countries/uk.m3u",
            IptvRepository.countryPlaylistUrl("United Kingdom")
        )
        assertEquals(
            "https://iptv-org.github.io/iptv/countries/int.m3u",
            IptvRepository.countryPlaylistUrl("International")
        )
        assertEquals(
            "https://iptv-org.github.io/iptv/categories/news.m3u",
            IptvRepository.categoryPlaylistUrl("News")
        )
    }

    @Test
    fun pickerNamesAreBuiltIn() {
        assertTrue(IptvRepository.countryNames.contains("Bahrain"))
        assertTrue(IptvRepository.countryNames.contains("Iran"))
        assertFalse(IptvRepository.countryNames.contains("Undefined"))
        assertFalse(IptvRepository.countryNames.contains("Turkey"))
        assertTrue(IptvRepository.categoryNames.contains("News"))
        assertFalse(IptvRepository.categoryNames.contains("Undefined"))
        val vm = source(
            "src/main/java/com/namaplay/app/ui/tv/LiveTvViewModel.kt"
        )
        assertFalse(vm.contains("COUNTRY_PLAYLIST_URL"))
        assertFalse(vm.contains("CATEGORY_PLAYLIST_URL"))
    }

    @Test
    fun httpTimeoutsBelowSpinnerBudget() {
        val repo = source(
            "src/main/java/com/namaplay/app/data/repository/IptvRepository.kt"
        )
        assertTrue(repo.contains(".connectTimeout(6, TimeUnit.SECONDS)"))
        assertTrue(repo.contains(".readTimeout(8, TimeUnit.SECONDS)"))
        assertTrue(repo.contains(".callTimeout(12, TimeUnit.SECONDS)"))
    }

    @Test
    fun prevNextChannelAndLiveBadge() {
        val player = source(
            "src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(player.contains("fun switchLiveChannel(delta: Int)"))
        assertTrue(player.contains("R.string.player_previous_channel"))
        assertTrue(player.contains("R.string.player_next_channel"))
        assertTrue(player.contains("private fun LiveBadge()"))
        assertTrue(player.contains("R.string.player_live_badge"))
        // Screenshot stays in the Live TV player (Jason).
        assertTrue(player.contains("onClick = { captureScreenshot() }"))
        assertFalse(player.contains("if (!isLiveTv) {\n                            IconButton(\n                                onClick = { captureScreenshot() }"))
    }

    @Test
    fun liveResumeJumpsToLiveEdgeAfterAnyPause() {
        val player = source(
            "src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(player.contains("private var livePaused = false"))
        assertTrue(player.contains("player.isCurrentMediaItemLive"))
        assertTrue(player.contains("player.seekToDefaultPosition()"))
    }

    @Test
    fun allEntryPointsPassChannelList() {
        listOf(
            "src/main/java/com/namaplay/app/screens/LiveTvScreen.kt",
            "src/main/java/com/namaplay/app/screens/HomeScreen.kt",
            "src/main/java/com/namaplay/app/screens/TvLiveTvContent.kt"
        ).forEach { path ->
            assertTrue(path, source(path).contains("channelIndex = index"))
        }
    }
}
