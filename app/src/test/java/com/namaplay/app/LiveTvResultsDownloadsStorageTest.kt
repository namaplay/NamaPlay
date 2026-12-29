package com.namaplay.app

import com.namaplay.app.data.model.TvBrowseMode
import com.namaplay.app.screens.DownloadCardActionHeightDp
import com.namaplay.app.screens.DownloadsStorageButtonHeightDp
import com.namaplay.app.screens.FavoritesHeaderLogic
import com.namaplay.app.screens.resultsTabsCollapsed
import com.namaplay.app.ui.tv.LiveTvViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 134, items 7-9 (Jason's phone feedback):
 *  7. Live TV: Bookmarks -> Persian stuck on loading.
 *  8. Genre/person results: the Movies/Series + sort row
 *     hides on scroll down, returns on scroll up / top.
 *  9. Downloads: storage buttons/card shorter, fa + en.
 */
class LiveTvResultsDownloadsStorageTest {
    private fun source(path: String): String {
        val candidates = listOf(
            File(path), File("app/$path"), File("../$path")
        )
        return candidates.first { it.exists() }.readText()
    }

    // ---- Item 7: Live TV bookmarks -> Persian -------------

    @Test
    fun retainedPlaylistKeyIsPerModeAndSelection() {
        assertEquals(
            "persian",
            LiveTvViewModel.playlistCacheKey(
                TvBrowseMode.PERSIAN, "Iran", "News"
            )
        )
        // A country list never restores as another country,
        // and never as the Persian list.
        assertEquals(
            "country:Bahrain",
            LiveTvViewModel.playlistCacheKey(
                TvBrowseMode.COUNTRY, "Bahrain", null
            )
        )
        assertEquals(
            "category:News",
            LiveTvViewModel.playlistCacheKey(
                TvBrowseMode.CATEGORY, null, "News"
            )
        )
    }

    @Test
    fun bookmarksToPersianRestoresRetainedPlaylist() {
        val vm = source(
            "src/main/java/com/namaplay/app/ui/tv/" +
                "LiveTvViewModel.kt"
        )
        // Leaving for Bookmarks retains the loaded playlist.
        assertTrue(vm.contains("retainedPlaylists[playlistCacheKey("))
        // Returning restores it before the refresh fetch, so
        // channels show at once instead of a bare spinner.
        val restore = vm.indexOf("val retained = retainedPlaylists[")
        val fetch = vm.indexOf("repository.getChannels(url")
        assertTrue(restore >= 0)
        assertTrue(fetch > restore)
        assertTrue(vm.contains("allChannels = retained"))
        // A successful load refreshes the retained copy.
        assertTrue(vm.contains("] = result"))
        // The spinner can never outlive its job: the
        // already-there early returns require a live job,
        // otherwise the tap reloads (self-healing).
        assertEquals(
            3,
            vm.split("(isLoading && loadJob?.isActive == true)")
                .size - 1
        )
    }

    // ---- Item 8: genre/person tabs + sort row collapse ----

    @Test
    fun resultsRowCollapsesDownRestoresUpAndTop() {
        // Phone collapses, TV never (focus may sit in row).
        assertTrue(resultsTabsCollapsed(true, isTv = false))
        assertFalse(resultsTabsCollapsed(true, isTv = true))
        assertFalse(resultsTabsCollapsed(false, isTv = false))

        // The shared hysteresis the row is wired to:
        // steady scroll down collapses, scroll up restores,
        // the very top always restores.
        val threshold = 48f
        var state = FavoritesHeaderLogic.CollapseState()
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 0f, atTop = true,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 200f, atTop = false,
            thresholdPx = threshold
        )
        assertTrue(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 100f, atTop = false,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 400f, atTop = false,
            thresholdPx = threshold
        )
        assertTrue(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 0f, atTop = true,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
    }

    @Test
    fun resultsScreenWiresCollapseToTabsSortRow() {
        val screen = source(
            "src/main/java/com/namaplay/app/screens/" +
                "GenreResultsScreen.kt"
        )
        // One screen serves genre AND person results, so
        // both get the behaviour from this wiring.
        assertTrue(screen.contains("fun GenreResultsScreen("))
        assertTrue(screen.contains("fun PersonResultsScreen("))
        // Row animated with the shared 220/180 timing,
        // content only observed via nested scroll.
        assertTrue(screen.contains("AnimatedVisibility("))
        assertTrue(
            screen.contains(
                "expandVertically(tween(220)) + fadeIn(tween(220))"
            )
        )
        assertTrue(
            screen.contains(
                "shrinkVertically(tween(220)) + fadeOut(tween(180))"
            )
        )
        assertTrue(
            screen.contains(".nestedScroll(tabsCollapseConnection)")
        )
        // Observing only: nothing consumed from the scroll.
        assertTrue(screen.contains("return Offset.Zero"))
        // Switching Movies/Series tab restores the row.
        assertTrue(screen.contains("LaunchedEffect(selectedTab)"))
    }

    // ---- Item 9: Downloads storage buttons/card shorter ---

    @Test
    fun storageButtonsAreCompactSingleLine() {
        assertEquals(
            DownloadCardActionHeightDp,
            DownloadsStorageButtonHeightDp
        )
        assertTrue(DownloadsStorageButtonHeightDp < 38)

        val screen = source(
            "src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        val card = screen.substring(
            screen.indexOf("private fun StorageSummaryCard("),
            screen.indexOf("/** Localised status label")
        )
        // Both storage buttons compact (exact shorter
        // height, single-line auto-fit label — fa + en),
        // no two-line wrapping stretching the card.
        assertEquals(2, card.split("compact = true").size - 1)
        assertFalse(card.contains("maxLines = 2"))
        assertFalse(card.contains("IntrinsicSize.Min"))
        // The long clear-completed label keeps its wider
        // share; open-folder keeps the rest.
        assertTrue(card.contains("Modifier.weight(1.4f)"))
        assertTrue(card.contains("Modifier.weight(1f)"))
        // Card itself shorter: 8dp vertical padding.
        assertTrue(
            card.contains("horizontal = 14.dp, vertical = 8.dp")
        )
        // Free-space headline stays large green (spec).
        assertTrue(card.contains("headlineSmall"))
        assertTrue(card.contains("color = freeGreen"))
    }
}
