package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 75, Worker A:
 *
 * Item 1 — the «همه» (All) playlist chip shows the total
 * favourites count, same style as the other chips.
 * [FavoriteGroupOrder.chipCounts] derives it live from the
 * favourites (like the round-74 playlist counts), so deletes and
 * delete-all reset it; the default group's stored membership —
 * which the All view ignores — never influences it.
 *
 * Item 2 — search in Favourites: [filterFavoritesByTitle] over
 * the original + Persian titles, case/diacritic-insensitive with
 * Arabic-script and digit folding, applied after
 * [sortFavorites] so sort order and pinned-first survive.
 */
class FavoritesSearchRound75Test {

    private fun item(
        id: Int,
        type: String = "movie",
        title: String = "$type-$id",
        faTitle: String? = null,
        addedAt: Long = 0L,
        pinnedAt: Long = 0L,
        imdb: Double = 7.0
    ) = FavoriteItem(
        id = id, type = type, title = title, description = "",
        year = 2020, imdb = imdb, rating = imdb, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList(),
        faTitle = faTitle, addedAt = addedAt, pinnedAt = pinnedAt
    )

    // ---- Item 1: All count ----

    private fun groups(defaultMembers: Boolean = false) = listOf(
        FavoriteGroup(
            id = "default", name = "Favorites", isDefault = true,
            // Stale stored membership on the default group: the All
            // view ignores it, so the count must too.
            movieIds = if (defaultMembers) mutableListOf(99) else mutableListOf()
        ),
        FavoriteGroup(id = "a", name = "فیلم", movieIds = mutableListOf(1, 2)),
        FavoriteGroup(id = "b", name = "سریال", seriesIds = mutableListOf(3))
    )

    @Test
    fun allChipCountsEveryFavourite() {
        val favorites = listOf(
            item(1), item(2), item(3, "series"), item(4, "series")
        )
        assertEquals(
            mapOf("default" to 4, "a" to 2, "b" to 1),
            FavoriteGroupOrder.chipCounts(groups(), favorites)
        )
        // A favourite in no playlist still counts toward All.
        assertEquals(4, FavoriteGroupOrder.allFavoritesCount(favorites))
        // The same id as a movie and as a series is two titles.
        assertEquals(
            2,
            FavoriteGroupOrder.allFavoritesCount(
                listOf(item(1), item(1, "series"))
            )
        )
    }

    @Test
    fun allCountIgnoresStoredDefaultMembershipAndDuplicates() {
        val favorites = listOf(item(1), item(1), item(2))
        assertEquals(
            mapOf("default" to 2, "a" to 2, "b" to 0),
            FavoriteGroupOrder.chipCounts(
                groups(defaultMembers = true), favorites
            )
        )
    }

    @Test
    fun allCountResetsWithDeletesAndDeleteAll() {
        val favorites = listOf(item(1), item(2), item(3, "series"))
        assertEquals(
            3, FavoriteGroupOrder.chipCounts(groups(), favorites)["default"]
        )
        // One delete: total drops in the same derivation.
        val afterDelete = withoutFavorite(favorites, 2, "movie")
        assertEquals(
            mapOf("default" to 2, "a" to 1, "b" to 1),
            FavoriteGroupOrder.chipCounts(groups(), afterDelete)
        )
        // Delete-all: every chip, All included, resets to 0 while
        // the playlists themselves stay.
        assertEquals(
            mapOf("default" to 0, "a" to 0, "b" to 0),
            FavoriteGroupOrder.chipCounts(groups(), emptyList())
        )
        assertEquals(0, FavoriteGroupOrder.allFavoritesCount(emptyList()))
    }

    // ---- Item 2: title search ----

    private val darkKnight = item(
        1, title = "The Dark Knight", faTitle = "شوالیه تاریکی"
    )
    private val amelie = item(2, title = "Amélie", faTitle = "سرنوشت شگفت‌انگیز املی پولن")
    private val bjorn = item(3, "series", title = "Björn Borg: Against All Odds")
    private val dune = item(4, title = "Dune: Part Two 2024", faTitle = "تلماسه ۲۰۲۴")
    private val favorites = listOf(darkKnight, amelie, bjorn, dune)

    private fun titles(query: String, from: List<FavoriteItem> = favorites) =
        filterFavoritesByTitle(from, query).map { it.title }

    @Test
    fun blankQueryReturnsTheListItself() {
        assertSame(favorites, filterFavoritesByTitle(favorites, ""))
        assertSame(favorites, filterFavoritesByTitle(favorites, "   "))
        assertSame(favorites, filterFavoritesByTitle(favorites, "…!"))
        assertTrue(favoriteMatchesSearch(darkKnight, ""))
    }

    @Test
    fun matchesOriginalTitleCaseAndPartialWords() {
        assertEquals(listOf("The Dark Knight"), titles("dark knight"))
        assertEquals(listOf("The Dark Knight"), titles("DARK"))
        assertEquals(listOf("The Dark Knight"), titles("knigh"))
        // Word order does not matter; every word must appear.
        assertEquals(listOf("The Dark Knight"), titles("knight dark"))
        assertEquals(emptyList<String>(), titles("dark returns"))
    }

    @Test
    fun matchesPersianTitleAndMixedQueries() {
        assertEquals(listOf("The Dark Knight"), titles("شوالیه"))
        assertEquals(listOf("The Dark Knight"), titles("تاریکی"))
        // One word from each title.
        assertEquals(listOf("The Dark Knight"), titles("شوالیه knight"))
        // ZWNJ in the stored title, plain space in the query.
        assertEquals(listOf("Amélie"), titles("شگفت انگیز"))
        assertEquals(listOf("Amélie"), titles("شگفت‌انگیز"))
    }

    @Test
    fun diacriticAndArabicScriptVariantsFold() {
        assertEquals(listOf("Amélie"), titles("amelie"))
        assertEquals(
            listOf("Björn Borg: Against All Odds"), titles("bjorn")
        )
        // Arabic ي/ك typed on an Arabic keyboard find Persian ی/ک.
        assertEquals(listOf("The Dark Knight"), titles("تاريكي"))
        assertFalse(favoriteMatchesSearch(dune, "knight"))
    }

    @Test
    fun persianAndLatinDigitsCompareEqual() {
        assertEquals(listOf("Dune: Part Two 2024"), titles("2024"))
        assertEquals(listOf("Dune: Part Two 2024"), titles("۲۰۲۴"))
        assertEquals(listOf("Dune: Part Two 2024"), titles("تلماسه 2024"))
    }

    @Test
    fun noMatchIsEmptyNotEverything() {
        assertEquals(emptyList<String>(), titles("interstellar"))
        assertEquals(
            emptyList<String>(),
            titles("dark", from = listOf(dune, amelie))
        )
    }

    @Test
    fun filterPreservesSortAndPinnedFirst() {
        val pinned = item(
            10, title = "Zebra Knight", addedAt = 100, pinnedAt = 500
        )
        val newer = item(11, title = "Knight and Day", addedAt = 300)
        val older = item(12, title = "Knight Falls", addedAt = 200)
        val other = item(13, title = "Unrelated", addedAt = 400)
        val sorted = sortFavorites(
            listOf(older, other, newer, pinned), FavoritesSort.NEWEST
        )
        // Pinned first, then newest-first; the filter only removes.
        assertEquals(
            listOf("Zebra Knight", "Knight and Day", "Knight Falls"),
            titles("knight", from = sorted)
        )
        // Custom (manual) order is likewise untouched (pinned
        // first, then manual order).
        assertEquals(
            listOf("Zebra Knight", "Knight Falls", "Knight and Day"),
            titles(
                "knight",
                from = sortFavorites(
                    listOf(older, newer, pinned), FavoritesSort.CUSTOM
                )
            )
        )
    }
}
