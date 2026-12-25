package com.namaplay.app.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.namaplay.app.utils.livePlayerVisibility
import java.io.File

/**
 * Round 122 — every bookmark surface uses the Bookmark icon:
 * bottom bar, tabs, cards, menus, detail toggles, empty states
 * and Live TV channel bookmarks. Rating stars and the romance
 * genre heart are not bookmarks and stay as they are.
 */
class BookmarkIconsRound122Test {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("source not found: $relative")
    }

    @Test
    fun `bookmark surfaces use bookmark icons`() {
        val bookmarkFiles = listOf(
            "app/src/main/java/com/namaplay/app/components/CompactPosterCard.kt",
            "app/src/main/java/com/namaplay/app/components/ListView.kt",
            "app/src/main/java/com/namaplay/app/components/ContinueWatchingCard.kt",
            "app/src/main/java/com/namaplay/app/navigation/AppScreens.kt",
            "app/src/main/java/com/namaplay/app/screens/TvFavoritesContent.kt",
            "app/src/main/java/com/namaplay/app/screens/FavoritesScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/SingleMovieScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/SingleSeriesScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/TvLiveTvContent.kt",
            "app/src/main/java/com/namaplay/app/screens/LiveTvScreen.kt"
        )
        for (path in bookmarkFiles) {
            val src = sourceText(path)
            assertTrue(path, src.contains("Icons.Default.Bookmark") ||
                src.contains("Icons.Outlined.BookmarkBorder"))
            assertFalse(path, src.contains("Icons.Default.Favorite"))
            assertFalse(path, src.contains("Icons.Default.FavoriteBorder"))
        }
        // Live TV channel bookmarks are no longer stars.
        for (path in bookmarkFiles.takeLast(2)) {
            val src = sourceText(path)
            assertFalse(path, src.contains("Icons.Default.Star"))
            assertFalse(path, src.contains("Icons.Outlined.StarBorder"))
        }
    }

    @Test
    fun `rating stars and romance heart stay`() {
        val genre = sourceText(
            "app/src/main/java/com/namaplay/app/components/GenreFilterComponents.kt"
        )
        assertTrue(genre.contains("\"عاشقانه\" to Icons.Default.Favorite"))
        assertTrue(genre.contains("FilterType.BY_IMDB -> Icons.Default.Star"))
        val card = sourceText(
            "app/src/main/java/com/namaplay/app/components/CompactPosterCard.kt"
        )
        assertTrue(card.contains("Icon(Icons.Default.Star"))
    }

    @Test
    fun `empty hints name the bookmark icon`() {
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        val en = sourceText("app/src/main/res/values/strings.xml")
        assertTrue(fa.contains("روی نشانک یک فیلم یا سریال بزنید"))
        assertTrue(fa.contains("نشانک شبکه را بزنید"))
        assertFalse(fa.contains("روی قلب"))
        assertFalse(fa.contains("ستارهٔ شبکه"))
        assertTrue(en.contains("Tap the bookmark on a movie or series"))
        assertTrue(en.contains("Tap the bookmark to add a channel"))
        assertFalse(en.contains("Tap the heart"))
        assertFalse(en.contains("Tap the star to add"))
    }

    @Test
    fun `live tv hides inapplicable player controls`() {
        val single = livePlayerVisibility(
            isLiveTv = true, videoTrackCount = 1, audioTrackCount = 1
        )
        assertFalse(single.showSubtitleTab)
        assertFalse(single.showQualityTab)
        assertFalse(single.showAudioTrackSelector)
        assertFalse(single.showSpeedControls)
        assertFalse(single.showSeekControls)
        assertFalse(single.showEpisodeControls)
        assertFalse(single.showAutoplay)
        assertFalse(single.showSubtitleLockAndRise)

        val multi = livePlayerVisibility(
            isLiveTv = true, videoTrackCount = 3, audioTrackCount = 2
        )
        assertTrue(multi.showQualityTab)
        assertTrue(multi.showAudioTrackSelector)
        assertFalse(multi.showSubtitleTab)
        assertFalse(multi.showSpeedControls)

        val vod = livePlayerVisibility(
            isLiveTv = false, videoTrackCount = 1, audioTrackCount = 1
        )
        assertTrue(vod.showSubtitleTab)
        assertTrue(vod.showQualityTab)
        assertTrue(vod.showAudioTrackSelector)
        assertTrue(vod.showSpeedControls)
        assertTrue(vod.showSeekControls)
        assertTrue(vod.showEpisodeControls)
        assertTrue(vod.showAutoplay)
        assertTrue(vod.showSubtitleLockAndRise)
    }

    @Test
    fun `live tv keeps applicable controls wired`() {
        val activity = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(activity.contains("EXTRA_IS_LIVE_TV"))
        assertTrue(activity.contains("putExtra(EXTRA_IS_LIVE_TV, true)"))
        assertTrue(activity.contains("isLiveTv = isLiveTv"))
        // Round 123: channel name reaches the player header
        // title from every Live TV entry point.
        assertTrue(activity.contains("putExtra(EXTRA_TITLE, channelName)"))
        for (caller in listOf(
            "app/src/main/java/com/namaplay/app/screens/LiveTvScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/HomeScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/TvLiveTvContent.kt"
        )) {
            assertTrue(caller, sourceText(caller)
                .contains("channelName = channel.name"))
        }
        // Kept surfaces stay present and ungated by live.
        for (marker in listOf(
            "captureScreenshot()",
            "cycleResizeMode()",
            "enterPictureInPicture()",
            "PanicCloseButton(",
            "Icons.Default.Lock",
            "showBrightnessIndicator",
            "showVolumeIndicator"
        )) {
            assertTrue(marker, activity.contains(marker))
        }
        val panel = sourceText(
            "app/src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )
        for (marker in listOf(
            "R.string.player_sleep_timer",
            "R.string.player_volume_boost",
            "R.string.player_night_mode",
            "R.string.player_controls_opacity",
            "R.string.player_pip_lock"
        )) {
            assertTrue(marker, panel.contains(marker))
        }
        assertTrue(panel.contains("visibility.showSubtitleTab"))
        assertTrue(panel.contains("visibility.showQualityTab"))
        assertTrue(panel.contains("visibility.showAudioTrackSelector"))
    }
}
