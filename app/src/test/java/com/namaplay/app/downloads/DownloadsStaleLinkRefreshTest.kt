package com.namaplay.app.downloads

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.screens.DownloadCardTapAction
import com.namaplay.app.screens.downloadInnerRowLongPressAction
import com.namaplay.app.screens.downloadInnerRowTapAction
import com.namaplay.app.screens.downloadsToolbarDiscHasRing
import com.namaplay.app.screens.downloadsToolbarDiscIconDp
import com.namaplay.app.screens.downloadsToolbarDiscSizeDp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 106 (Worker C) — a favourite's stale stored link
 * (HTTP 404) is refreshed before download and before retry,
 * the inner download row gestures (round 106: tap
 * «نمایش جزئیات»; swapped in round 107 — tap now
 * «اطلاعات دانلود», long-press «نمایش جزئیات», poster
 * stays fullscreen), and the
 * glass/neon sort + multi-select discs are smaller with no
 * transparent ring.
 */
class DownloadsStaleLinkRefreshTest {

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

    private fun src(
        quality: String,
        type: String,
        url: String
    ) = Source(id = 0, quality = quality, type = type, url = url)

    private fun poster(
        id: Int,
        type: String,
        sources: List<Source>
    ) = Poster(
        id = id, title = "Title $id", type = type,
        description = "", year = 2020, imdb = 0.0, rating = 0.0,
        duration = null, image = "", cover = "",
        genres = emptyList(), sources = sources,
        country = emptyList()
    )

    // ---- 1. Fresh-link matching ----

    @Test
    fun pickFreshSourceMatchesQualityAndType() {
        val sources = listOf(
            src("720", "mp4", "https://x/720.mp4"),
            src("1080p", "mkv", "https://x/1080.mkv"),
            src("1080P", "mp4", "https://x/1080.mp4")
        )
        assertEquals(
            "https://x/1080.mp4",
            pickFreshSource(sources, "1080p", "mp4")?.url
        )
        assertEquals(
            "https://x/720.mp4",
            pickFreshSource(sources, "720", null)?.url
        )
    }

    @Test
    fun pickFreshSourceNeverSubstitutesAnotherQuality() {
        val sources = listOf(src("720", "mp4", "https://x/720.mp4"))
        assertNull(pickFreshSource(sources, "1080", "mp4"))
        assertNull(pickFreshSource(emptyList(), "720", "mp4"))
        // Blank URLs are not links.
        assertNull(
            pickFreshSource(
                listOf(src("720", "mp4", "  ")), "720", "mp4"
            )
        )
    }

    @Test
    fun pickFreshSourceMatchesRelabelledQuality() {
        // The Hunt 2012 (round 106): the favourite's stored
        // link is 404, searching the same quality works — even
        // when the catalogue re-labelled it meanwhile.
        val sources = listOf(
            src("480", "mp4", "https://x/hunt-480.mp4"),
            src("720", "mp4", "https://x/hunt-720.mp4"),
            src("1080", "mp4", "https://x/hunt-1080.mp4")
        )
        assertEquals(
            "https://x/hunt-720.mp4",
            pickFreshSource(sources, "720p", "mp4")?.url
        )
        assertEquals(720, qualityResolution("BluRay 720p"))
        assertEquals(1080, qualityResolution("۱۰۸۰"))
        assertNull(qualityResolution("2012"))
        // A teaser at the same resolution is not the quality.
        val withTeaser = listOf(
            src("Teaser 720", "mp4", "https://x/teaser.mp4")
        )
        assertNull(pickFreshSource(withTeaser, "720p", "mp4"))
    }

    @Test
    fun pickFreshSourceUnnamedQuality() {
        val single = listOf(src("null", "mp4", "https://x/a.mp4"))
        assertEquals(
            "https://x/a.mp4",
            pickFreshSource(single, null, null)?.url
        )
        // Several unnamed links with nothing to tell them apart
        // stay ambiguous; the type narrows them.
        val many = listOf(
            src("", "mkv", "https://x/a.mkv"),
            src("", "mp4", "https://x/a.mp4")
        )
        assertNull(pickFreshSource(many, null, null))
        assertEquals(
            "https://x/a.mp4",
            pickFreshSource(many, null, "mp4")?.url
        )
    }

    @Test
    fun freshMovieSourceNeedsExactIdAndMovieType() {
        val posters = listOf(
            poster(7, "serie", listOf(src("720", "mp4", "https://x/s.mp4"))),
            poster(8, "movie", listOf(src("720", "mp4", "https://x/o.mp4"))),
            poster(7, "movie", listOf(src("720", "mp4", "https://x/m.mp4")))
        )
        assertEquals(
            "https://x/m.mp4",
            freshMovieSource(posters, 7, "720", "mp4")?.url
        )
        assertNull(freshMovieSource(posters, 9, "720", "mp4"))
        assertNull(freshMovieSource(posters, 0, "720", "mp4"))
    }

    @Test
    fun freshEpisodeSourceNeedsExactSeasonAndEpisode() {
        val seasons = listOf(
            Season(
                id = 1, title = "S1",
                episodes = listOf(
                    Episode(
                        id = 11, title = "E1", description = "",
                        duration = null, image = "",
                        sources = listOf(
                            src("480", "mp4", "https://x/e1.mp4")
                        )
                    )
                )
            )
        )
        assertEquals(
            "https://x/e1.mp4",
            freshEpisodeSource(seasons, 1, 11, "480", "mp4")?.url
        )
        assertNull(freshEpisodeSource(seasons, 1, 12, "480", "mp4"))
        assertNull(freshEpisodeSource(seasons, 2, 11, "480", "mp4"))
        assertNull(freshEpisodeSource(seasons, null, 11, "480", "mp4"))
    }

    @Test
    fun onlyHttp404CountsAsStaleLink() {
        assertTrue(isStaleDownloadLinkError("HTTP 404"))
        assertTrue(isStaleDownloadLinkError("failed: HTTP 404 Not Found"))
        assertFalse(isStaleDownloadLinkError("HTTP 500"))
        assertFalse(isStaleDownloadLinkError("timeout"))
        assertFalse(isStaleDownloadLinkError(null))
        assertFalse(isStaleDownloadLinkError("14040 bytes"))
    }

    @Test
    fun onlyGoneProbeVerdictTriggersRefresh() {
        assertTrue(probeSaysLinkGone(404))
        assertTrue(probeSaysLinkGone(410))
        assertFalse(probeSaysLinkGone(200))
        assertFalse(probeSaysLinkGone(206))
        assertFalse(probeSaysLinkGone(403))
        assertFalse(probeSaysLinkGone(405))
        assertFalse(probeSaysLinkGone(500))
        assertFalse(probeSaysLinkGone(null))
    }

    // ---- 2. Download entry refreshes before every action ----

    @Test
    fun downloadEntryRefreshesLinkBeforeAllActions() {
        val dialog = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "DownloadOptionsDialog.kt"
        )
        // One refresh wrapper feeds in-app / copy / browser / ADM,
        // and every action consumes the fresh link, not the
        // stored (possibly stale favourite) one.
        assertTrue(dialog.contains("refreshSourceBeforeDownload"))
        assertTrue(dialog.contains("url = fresh.url"))
        assertTrue(dialog.contains("copyToClipboard(context, fresh.url)"))
        assertTrue(dialog.contains("openUrl(context, fresh.url)"))
        assertTrue(dialog.contains("openWithADM(context, fresh.url)"))
        assertFalse(dialog.contains("url = source.url"))
        assertFalse(dialog.contains("copyToClipboard(context, source.url)"))
        // While refreshing, the dialog cannot be dismissed or
        // re-tapped into consuming the stale link.
        assertTrue(dialog.contains("busy = refreshing"))
        assertTrue(dialog.contains("if (!busy) onDismiss()"))
        assertTrue(dialog.contains("enabled = !busy"))
        // The refresh helper itself is soft-failing: any error
        // keeps the original link (Favourites/navigation intact).
        val helper = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "FreshDownloadLink.kt"
        )
        assertTrue(helper.contains("probeDownloadLink(source.url)"))
        assertTrue(helper.contains("withTimeoutOrNull"))
        assertTrue(helper.contains("catch (_: Exception)"))
        assertTrue(helper.contains("?: return source"))
    }

    @Test
    fun favouritesClickCannotBreakTheTab() {
        val favourites = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "FavoritesScreen.kt"
        )
        val click = favourites.substring(
            favourites.indexOf("val handleFavoriteClick")
        ).take(1800)
        assertTrue(click.contains("try {"))
        assertTrue(click.contains("catch (_: Exception)"))
        assertTrue(click.contains("saveFavoriteToDatabase"))
        assertTrue(click.contains("navController.navigate"))
        // No network refresh on the favourite tap itself.
        assertFalse(click.contains("refreshSourceBeforeDownload"))
        assertFalse(click.contains("SearchRepository"))
    }

    // ---- 3. Retry refreshes a dead link ----

    @Test
    fun retryAfter404RefreshesBeforeReenqueue() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        assertTrue(screen.contains("isStaleDownloadLinkError"))
        assertTrue(screen.contains("refreshDownloadSource"))
        // The dead entry is removed only after the fresh
        // download actually started.
        val started = screen.indexOf("EnqueueResult.Started ->")
        val delete = screen.indexOf(
            "DownloadManager.delete(", started
        )
        assertTrue(started in 0 until delete)
        // No fresh link: the plain retry still runs.
        assertTrue(
            screen.contains(
                "fresh.url == item.sourceUrl"
            )
        )
    }

    // ---- 4. Inner row tap/long-press (round 107 swap) ----

    @Test
    fun innerRowTapOpensInfoLongPressOpensDetails() {
        // Tap: «اطلاعات دانلود», whatever the status or
        // identity (the decision takes neither).
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadInnerRowTapAction(selectionMode = false)
        )
        // Selection still toggles and never opens a sheet.
        assertEquals(
            DownloadCardTapAction.TOGGLE_SELECTION,
            downloadInnerRowTapAction(selectionMode = true)
        )
        // Long-press: «نمایش جزئیات» with an identity, the
        // info sheet without one, toggle while selecting.
        assertEquals(
            DownloadCardTapAction.VIEW_DETAILS,
            downloadInnerRowLongPressAction(
                selectionMode = false,
                hasDetailsRoute = true
            )
        )
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadInnerRowLongPressAction(
                selectionMode = false,
                hasDetailsRoute = false
            )
        )
        assertEquals(
            DownloadCardTapAction.TOGGLE_SELECTION,
            downloadInnerRowLongPressAction(
                selectionMode = true,
                hasDetailsRoute = true
            )
        )
    }

    @Test
    fun longPressDetailsAndPosterFullscreenUnchanged() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        // Long-press navigates to «نمایش جزئیات», with the
        // info sheet as the no-identity fallback.
        val longPress = screen.substring(
            screen.indexOf("fun onItemLongPress")
        ).take(900)
        assertTrue(longPress.contains("downloadInnerRowLongPressAction("))
        assertTrue(longPress.contains("navController?.navigate(it)"))
        assertTrue(longPress.contains("detailsId = item.id"))
        // Poster taps still go fullscreen (group + inner row).
        assertTrue(screen.contains("onPosterTap(url, displayTitle)"))
        assertTrue(screen.contains("onPosterTap(url, item.title.localizeTitleDigits(language))"))
        // The inner tap is wired through the tap decision.
        assertTrue(screen.contains("downloadInnerRowTapAction("))
    }

    // ---- 5. Glass/neon discs smaller, no transparent ring ----

    @Test
    fun glassDiscsAreSmallerWithNoRing() {
        assertEquals(32, downloadsToolbarDiscSizeDp(isGlassStyle = true))
        assertEquals(16, downloadsToolbarDiscIconDp(isGlassStyle = true))
        assertFalse(
            downloadsToolbarDiscHasRing(
                isGlassStyle = true, selected = true
            )
        )
        assertFalse(
            downloadsToolbarDiscHasRing(
                isGlassStyle = true, selected = false
            )
        )
        // DEFAULT is untouched: 36dp disc, selected ring only.
        assertEquals(36, downloadsToolbarDiscSizeDp(isGlassStyle = false))
        assertEquals(18, downloadsToolbarDiscIconDp(isGlassStyle = false))
        assertTrue(
            downloadsToolbarDiscHasRing(
                isGlassStyle = false, selected = true
            )
        )
        assertFalse(
            downloadsToolbarDiscHasRing(
                isGlassStyle = false, selected = false
            )
        )
    }

    @Test
    fun discUiUsesGlassDecisionAndNoGlassBorder() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        val disc = screen.substring(
            screen.indexOf("private fun DownloadsIconAction")
        ).take(2200)
        assertTrue(disc.contains("LocalVisualStyle.current"))
        assertTrue(disc.contains("downloadsToolbarDiscSizeDp"))
        assertTrue(disc.contains("downloadsToolbarDiscHasRing"))
        // The faint transparent glass ring is gone from the disc.
        assertFalse(disc.contains("glassBorder"))
    }
}
