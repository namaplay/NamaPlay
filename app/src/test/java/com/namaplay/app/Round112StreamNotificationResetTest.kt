package com.namaplay.app

import com.namaplay.app.data.model.FavoriteChannel
import com.namaplay.app.data.model.TvChannel
import com.namaplay.app.data.model.isSupportedLiveStreamUrl
import com.namaplay.app.data.model.refreshFavoriteChannels
import com.namaplay.app.data.repository.IptvRepository
import com.namaplay.app.notifications.NewEpisodeNotifications
import com.namaplay.app.notifications.NewEpisodeNotifications.PermissionAction
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 112: unsupported live-stream schemes filtered honestly
 * (no RTSP/RTMP Media3 modules in the offline cache),
 * new-episode notification permission handling, and reset
 * scope/title clarity in fa/en.
 */
class Round112StreamNotificationResetTest {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    // ---- Unsupported streams ----

    @Test
    fun supportedSchemes_areHttpAndHttpsOnly() {
        assertTrue(isSupportedLiveStreamUrl("https://example.com/a.m3u8"))
        assertTrue(isSupportedLiveStreamUrl("http://example.com/a"))
        assertTrue(isSupportedLiveStreamUrl("  HTTPS://example.com/a"))
        assertFalse(isSupportedLiveStreamUrl("rtmp://example.com/a"))
        assertFalse(isSupportedLiveStreamUrl("rtmps://example.com/a"))
        assertFalse(isSupportedLiveStreamUrl("rtsp://example.com/a"))
        assertFalse(isSupportedLiveStreamUrl("udp://239.0.0.1:1234"))
        assertFalse(isSupportedLiveStreamUrl("rtp://239.0.0.1:1234"))
        assertFalse(isSupportedLiveStreamUrl(""))
        assertFalse(isSupportedLiveStreamUrl("example.com/a.m3u8"))
    }

    @Test
    fun parseM3u_filtersUnsupportedWithoutMergingEntries() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="a" group-title="News",Channel A
            rtmp://example.com/a
            #EXTINF:-1 tvg-id="b" group-title="Sports",Channel B
            rtsp://example.com/b
            #EXTINF:-1 tvg-id="c" group-title="Kids",Channel C
            https://example.com/c.m3u8
            #EXTINF:-1 tvg-id="d",Channel D
            udp://239.0.0.1:1234
            #EXTINF:-1 tvg-id="e" group-title="Music",Channel E
            http://example.com/e
        """.trimIndent()
        val channels = IptvRepository().parseM3u(playlist)
        // Only the playable two, with their own name/group —
        // a filtered entry must not bleed into the next one.
        assertEquals(listOf("c", "e"), channels.map { it.id })
        assertEquals("Channel C", channels[0].name)
        assertEquals("Kids", channels[0].group)
        assertEquals("Channel E", channels[1].name)
        assertEquals("Music", channels[1].group)
    }

    @Test
    fun unsupportedFavorite_healsWhenPlaylistMovesToHttps() {
        // Hidden, not deleted: a stored rtmp favourite whose
        // channel now serves https refreshes to the playable
        // URL (strict id+name match, round 110 logic).
        val favorite = FavoriteChannel(
            id = "a", name = "Channel A", url = "rtmp://example.com/a"
        )
        val playlist = listOf(
            TvChannel(
                id = "a", name = "Channel A", logo = "", group = "News",
                url = "https://example.com/a.m3u8"
            )
        )
        val refreshed = refreshFavoriteChannels(listOf(favorite), playlist)
        assertEquals("https://example.com/a.m3u8", refreshed[0].url)
        assertTrue(isSupportedLiveStreamUrl(refreshed[0].url))
    }

    @Test
    fun liveTvViewModel_hidesUnsupportedFavoritesButKeepsStorage() {
        val viewModel = sourceText(
            "app/src/main/java/com/namaplay/app/ui/tv/LiveTvViewModel.kt"
        )
        // Display list filtered; refresh/persist uses the full
        // stored list so hidden favourites are never deleted.
        assertTrue(viewModel.contains("storedFavoriteChannels"))
        assertTrue(
            viewModel.contains(
                "refreshFavoriteChannels(\n                    storedFavoriteChannels"
            )
        )
        assertFalse(
            viewModel.contains(
                "refreshFavoriteChannels(\n                    favoriteChannels"
            )
        )
    }

    // ---- New-episode notification permission ----

    @Test
    fun permissionAction_everyGateCombination() {
        fun action(
            sdk: Int, granted: Boolean, enabled: Boolean, blocked: Boolean
        ) = NewEpisodeNotifications.permissionAction(
            sdk, granted, enabled, blocked
        )
        // API 33+: all gates open.
        assertEquals(PermissionAction.NONE, action(33, true, true, false))
        // Grant missing: ask, even if the switch is also off
        // (callback re-checks and then points at settings).
        assertEquals(
            PermissionAction.REQUEST_PERMISSION,
            action(33, false, true, false)
        )
        assertEquals(
            PermissionAction.REQUEST_PERMISSION,
            action(35, false, false, true)
        )
        // Grant held but switch off / channel blocked: only
        // system settings can fix it — never re-ask.
        assertEquals(
            PermissionAction.OPEN_SETTINGS, action(33, true, false, false)
        )
        assertEquals(
            PermissionAction.OPEN_SETTINGS, action(33, true, true, true)
        )
        // Pre-33: no runtime grant; switch/channel still gate.
        assertEquals(PermissionAction.NONE, action(32, false, true, false))
        assertEquals(
            PermissionAction.OPEN_SETTINGS, action(32, false, false, false)
        )
        assertEquals(
            PermissionAction.OPEN_SETTINGS, action(26, false, true, true)
        )
    }

    @Test
    fun worker_advancesBaselineOnlyWhenAlertPosted() {
        val worker = sourceText(
            "app/src/main/java/com/namaplay/app/notifications/" +
                "NewEpisodeWorker.kt"
        )
        assertTrue(worker.contains("val posted ="))
        assertTrue(worker.contains("if (posted)"))
        val notifications = sourceText(
            "app/src/main/java/com/namaplay/app/notifications/" +
                "NewEpisodeNotifications.kt"
        )
        assertTrue(notifications.contains("): Boolean {"))
    }

    @Test
    fun followToggle_asksOnlyForMissingGrant() {
        val menu = sourceText(
            "app/src/main/java/com/namaplay/app/notifications/" +
                "FollowSeriesMenu.kt"
        )
        assertTrue(menu.contains("PermissionAction.REQUEST_PERMISSION"))
        assertTrue(menu.contains("PermissionAction.OPEN_SETTINGS"))
        // Granted-but-blocked must not claim success.
        assertTrue(menu.contains("canPostNotifications(context)"))
    }

    // ---- Reset scope/title clarity ----

    @Test
    fun resetStrings_nameExactScopeInBothLanguages() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        assertTrue(
            en.contains(
                "name=\"reset_defaults\">Reset theme, font, player and server<"
            )
        )
        assertTrue(
            fa.contains(
                "name=\"reset_defaults\">بازنشانی تم، فونت، پخش‌کننده و سرور<"
            )
        )
        // Dialog message names what is kept, not only what goes.
        assertTrue(en.contains("Language, bottom bar, downloads"))
        assertTrue(fa.contains("زبان، نوار پایین، بارگیری‌ها"))
        // Bottom-bar reset has its own scoped label in both.
        assertTrue(en.contains("name=\"bottom_bar_reset_defaults\""))
        assertTrue(fa.contains("name=\"bottom_bar_reset_defaults\""))
        val settings = sourceText(
            "app/src/main/java/com/namaplay/app/screens/SettingsScreen.kt"
        )
        assertTrue(settings.contains("R.string.bottom_bar_reset_defaults"))
    }
}
