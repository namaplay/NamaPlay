package com.namaplay.app.components

import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.canonicalFavoriteType
import com.namaplay.app.data.model.toFavoriteItem
import com.namaplay.app.data.model.withoutFavorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Discovery bookmark mark + Last Watched clear disc.
 *
 * The filled bookmark mark shows ONLY on already-bookmarked
 * posters and ONLY where a discovery surface opts in with
 * showBookmarkBadge = true (Home rows, Explore Movies/Series
 * including the banner, Search, Countries, genre/person
 * results, Similar Titles — grid and list, phone and TV).
 * Bookmarks, Last Watched, Continue Watching and Downloads
 * never opt in, and unbookmarked titles get no outline
 * placeholder. The mark is purely visual.
 *
 * Last Watched: the old full-width clear pill row is gone on
 * phone and TV; a compact trash disc (end of the
 * All/Movies/Series filter row on phone, end of its row on
 * TV) opens the panel's existing confirmation dialog.
 */
class BookmarkBadgeTest {

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel"),
            File("../src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun badgeGateNeedsOptInAndBookmarked() {
        assertTrue(shouldShowBookmarkBadge(
            showBookmarkBadge = true, isBookmarked = true))
        assertFalse(shouldShowBookmarkBadge(
            showBookmarkBadge = true, isBookmarked = false))
        assertFalse(shouldShowBookmarkBadge(
            showBookmarkBadge = false, isBookmarked = true))
        assertFalse(shouldShowBookmarkBadge(
            showBookmarkBadge = false, isBookmarked = false))
    }

    @Test
    fun seriesTypeCanonicalisedAcrossCatalogueAndDetails() {
        // Catalogue posters say «serie», the details screen
        // saves «series»: both must key the same favourite,
        // or a series bookmarked from its details page never
        // shows the badge on discovery posters.
        assertEquals("series", canonicalFavoriteType("serie"))
        assertEquals("series", canonicalFavoriteType("series"))
        assertEquals("series", canonicalFavoriteType(" Series "))
        assertEquals("movie", canonicalFavoriteType("movie"))
        val poster = Poster(
            id = 42, title = "Show", type = "serie",
            description = "", year = 2024, imdb = 8.0,
            rating = 8.0, duration = null, image = "",
            cover = "", genres = emptyList(),
            sources = emptyList(), country = emptyList()
        )
        assertEquals("series", poster.toFavoriteItem().type)
        // Removal by either spelling removes the stored item.
        val stored = listOf(
            FavoriteItem(id = 42, type = "series", title = "Show"),
            FavoriteItem(id = 7, type = "movie", title = "Film")
        )
        assertEquals(
            listOf(7),
            withoutFavorite(stored, 42, "serie").map { it.id }
        )
        // The poster state keys canonical types on both sides.
        val card = mainSource("components/CompactPosterCard.kt")
        assertTrue(card.contains("canonicalFavoriteType(it.type)"))
        assertTrue(card.contains("canonicalFavoriteType(target.type)"))
    }

    @Test
    fun discoverySurfacesOptInGridAndList() {
        // Each discovery file opts in exactly at its grid + list
        // call sites (Home: two rows; Similar: one row each).
        val expected = mapOf(
            "screens/HomeScreen.kt" to 2,
            "screens/MoviesScreen.kt" to 2,
            "screens/SeriesScreen.kt" to 2,
            "screens/SearchScreen.kt" to 2,
            "screens/CountryScreen.kt" to 2,
            "screens/GenreResultsScreen.kt" to 2,
            "screens/SingleMovieScreen.kt" to 1,
            "screens/SingleSeriesScreen.kt" to 1
        )
        for ((file, count) in expected) {
            val src = mainSource(file)
            assertEquals(
                file, count,
                src.split("showBookmarkBadge = true").size - 1
            )
        }
    }

    @Test
    fun nonDiscoverySurfacesNeverOptIn() {
        for (file in listOf(
            "screens/FavoritesScreen.kt",
            "screens/LastWatchedPanel.kt",
            "screens/TvFavoritesContent.kt",
            "screens/DownloadsScreen.kt",
            "components/ContinueWatchingCard.kt"
        )) {
            assertFalse(file, mainSource(file)
                .contains("showBookmarkBadge = true"))
        }
        // Continue Watching keeps its round-135 guard: no badge.
        assertTrue(mainSource("components/ContinueWatchingCard.kt")
            .contains("false && isFavoriteEntry"))
    }

    @Test
    fun badgeIsVisualOnlyAndDefaultsOff() {
        val card = mainSource("components/CompactPosterCard.kt")
        val list = mainSource("components/ListView.kt")
        // Default off in both components (and the Home wrapper).
        assertEquals(2, card.split("showBookmarkBadge: Boolean = false")
            .size - 1)
        assertTrue(list.contains("showBookmarkBadge: Boolean = false"))
        // No round-135 blanket guard left in grid/list, and the
        // badge itself carries no clickable.
        assertFalse(card.contains("false && showHeart"))
        assertFalse(list.contains("false && showHeart"))
        val badge = card.substringAfter("internal fun BookmarkBadge")
            .substringBefore("/** Same compact")
        assertTrue(badge.contains("Icons.Default.Bookmark"))
        assertFalse(badge.contains("clickable"))
        assertFalse(badge.contains("IconButton"))
        // Readable size (was 14dp icon in a 22dp disc): 18dp
        // icon on phone, 22dp on TV.
        assertTrue(badge.contains("if (isTv) 22.dp else 18.dp"))
        // No TV suppression left in grid or list.
        assertFalse(card.contains("heartFavorite) && !isTv"))
        assertFalse(list.contains("heartFavorite) && !isTv"))
    }

    @Test
    fun tvSurfacesPassBookmarkedFlagAndBannerShowsBadge() {
        // TV has no long-press menu, so surfaces pass the
        // bookmarked flag itself.
        for (file in listOf(
            "screens/HomeScreen.kt",
            "screens/MoviesScreen.kt",
            "screens/SeriesScreen.kt",
            "screens/CountryScreen.kt",
            "screens/TvSearchResultsContent.kt",
            "screens/GenreResultsScreen.kt"
        )) {
            assertTrue(file, mainSource(file).contains("isFavorite ="))
            assertTrue(file, mainSource(file)
                .contains(".isFavorite("))
        }
        val banner = mainSource("screens/HomeBanner.kt")
        assertEquals(2, banner.split("BannerBookmarkBadge(")
            .size - 1 - 1) // two call sites + the definition
        assertTrue(banner.contains("BookmarkBadge(modifier)"))
    }

    @Test
    fun lastWatchedClearIsTrashDiscInFilterRow() {
        val favorites = mainSource("screens/FavoritesScreen.kt")
        val panel = mainSource("screens/LastWatchedPanel.kt")
        // Trash disc in the filter row, existing string as its
        // accessibility label, same height as the 34dp tabs.
        assertTrue(favorites.contains("Icons.Default.Delete"))
        assertTrue(favorites.contains("R.string.history_clear_all"))
        assertTrue(favorites.contains("size = 34.dp"))
        assertTrue(favorites.contains("focusId = \"history-clear\""))
        // Bookmarks tab passes no clear action.
        assertTrue(favorites.contains("commonHeader(null)"))
        // The panel hands the action up only while records exist
        // and keeps its existing confirmation dialog; the big
        // clear button is gone on phone and TV alike.
        assertTrue(panel.contains(
            "if (records.isNotEmpty()) ({ showClearDialog = true }) else null"))
        assertTrue(panel.contains("R.string.history_clear_title"))
        assertTrue(panel.contains("StorageUtils.clearPlaybackHistory"))
        assertFalse(panel.contains("HistoryClearAllButton"))
        val tvList = mainSource("screens/TvLastWatchedList.kt")
        assertFalse(tvList.contains("HistoryClearAllButton"))
        assertTrue(tvList.contains("Icons.Default.Delete"))
        assertTrue(tvList.contains("R.string.history_clear_all"))
        assertTrue(tvList.contains("Alignment.CenterEnd"))
    }
}
