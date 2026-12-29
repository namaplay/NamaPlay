package com.namaplay.app

import com.namaplay.app.data.repository.IptvRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveTvPlaylistMirrorsTest {
    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun playlistMirrorsRaceThreeHosts() {
        assertEquals(
            listOf(
                "https://iptv-org.github.io/iptv/languages/fas.m3u",
                "https://cdn.jsdelivr.net/gh/iptv-org/iptv@gh-pages/languages/fas.m3u",
                "https://raw.githubusercontent.com/iptv-org/iptv/gh-pages/languages/fas.m3u"
            ),
            IptvRepository.playlistMirrorUrls(
                IptvRepository.PERSIAN_PLAYLIST_URL
            )
        )
        assertEquals(
            "https://cdn.jsdelivr.net/gh/iptv-org/iptv@gh-pages/countries/bh.m3u",
            IptvRepository.playlistMirrorUrls(
                IptvRepository.countryPlaylistUrl("Bahrain")!!
            )[1]
        )
        // Unknown hosts are fetched as-is, never rewritten.
        assertEquals(
            listOf("https://example.com/list.m3u"),
            IptvRepository.playlistMirrorUrls("https://example.com/list.m3u")
        )
        val repo = source(
            "src/main/java/com/namaplay/app/data/repository/IptvRepository.kt"
        )
        // No stacked retries on the playlist path any more.
        assertFalse(repo.contains("retryTransientNetwork {"))
        assertTrue(repo.contains("pending.forEach { it.cancel() }"))
    }

    @Test
    fun pickersFillSynchronously() {
        val vm = source(
            "src/main/java/com/namaplay/app/ui/tv/LiveTvViewModel.kt"
        )
        // The immediate-coroutine self-check that left the
        // picker spinner on forever is gone.
        assertFalse(vm.contains("private var countryListJob"))
        assertFalse(vm.contains("private var categoryListJob"))
        assertTrue(vm.contains("countryList = CountryNames.iranFirst("))
        assertTrue(vm.contains("categoryList = IptvRepository.categoryNames"))
        assertTrue(vm.contains("LOAD_TIMEOUT_MS = 15_000L"))
    }

    @Test
    fun channelSwitchRebindsPlayerView() {
        val player = source(
            "src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(player.contains("if (playerView.player !== exoPlayer)"))
        assertTrue(player.contains("playerView.player = exoPlayer"))
        assertTrue(player.contains("fun switchLiveChannel(delta: Int)"))
    }

    @Test
    fun largeFontCardTitleReserveContainsGlyphs() {
        // Superseded geometry: round 125 stretched every line to
        // 1.9 x fontSize and the info area ballooned. Round 129:
        // the uniform slot is exactly two compact lines (at most
        // 1.36 x fontSize, no glyph allowance — the gaps around
        // the slot absorb overflow; see CardTitleReserveTest for
        // the exact heights).
        val title = source(
            "src/main/java/com/namaplay/app/components/CardTitleText.kt"
        )
        assertTrue(title.contains("fun cardTextSlotHeight("))
        assertTrue(title.contains("CARD_TITLE_LINES = 1"))
        assertFalse(title.contains("1.9f"))
        listOf(
            "src/main/java/com/namaplay/app/components/CompactPosterCard.kt",
            "src/main/java/com/namaplay/app/components/ContinueWatchingCard.kt"
        ).forEach { path ->
            // Row-aligned cards reserve the compact slot.
            assertTrue(path, source(path).contains("CardTitleReserve("))
        }
        // Full-width list rows are not row-aligned: no slot.
        assertFalse(
            source("src/main/java/com/namaplay/app/components/ListView.kt")
                .contains("CardTitleReserve(")
        )
    }

    @Test
    fun nightModeHasItsOwnPanelCard() {
        val panel = source(
            "src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )
        val boost = panel.indexOf("PanelSectionLabel(stringResource(R.string.player_volume_boost)")
        val nightLabel = panel.indexOf("stringResource(R.string.player_night_mode),\n        Icons.Default.DarkMode")
        val nightToggle = panel.indexOf("label = stringResource(R.string.player_night_mode)")
        assertTrue(boost >= 0)
        assertTrue(nightLabel > boost)
        assertTrue(nightToggle > nightLabel)
        // A card closes between the boost stepper and night mode.
        assertTrue(panel.substring(boost, nightLabel).contains("    }\n"))
    }
}
