package com.namaplay.app.utils

import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FavoritesSort
import com.namaplay.app.data.model.sortFavorites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 59, Worker A — items 1 + 8.
 *
 * Item 1: grid/list mode and the 2/3 column choice are independent
 * per section (Favourites vs Explore; Movies/Series/Search/Country/
 * Genre share Explore). The old shared value seeds both sections on
 * upgrade and in old backups, so nothing changes until the user
 * picks differently in one section. New backups carry each
 * section's own choice (columns 0 = never picked in that section,
 * distinct from an absent field in an old backup).
 *
 * Item 8: favourites sort by manual order, real added-at moment
 * (newest/oldest), or displayed IMDb rating (low→high, high→low).
 * Sorting never rewrites the manual order; items with no timestamp
 * or no rating keep file order after the sorted ones — no invented
 * dates or ratings.
 */
class IndependentGridStateSortRound59Test {

    // ---- Item 1: on-device migration ----

    @Test
    fun `legacy shared view mode seeds both sections`() {
        // Neither section stored its own mode yet: both inherit the
        // pre-round-59 shared pick, whatever it was.
        assertEquals(ViewMode.LIST, resolveSectionViewMode(null, "LIST"))
        assertEquals(ViewMode.GRID, resolveSectionViewMode(null, "GRID"))
        assertEquals(ViewMode.GRID, resolveSectionViewMode(null, null))
    }

    @Test
    fun `a section's own view mode wins over the legacy seed`() {
        assertEquals(ViewMode.GRID, resolveSectionViewMode("GRID", "LIST"))
        assertEquals(ViewMode.LIST, resolveSectionViewMode("LIST", "GRID"))
    }

    @Test
    fun `legacy shared column pick seeds both sections`() {
        assertEquals(3, resolveSectionGridColumns(null, 3))
        assertEquals(2, resolveSectionGridColumns(null, 2))
        // Never picked anywhere: null, so section defaults apply
        // (Favourites 2, Explore 3 — pinned by the round-58 test).
        assertNull(resolveSectionGridColumns(null, null))
        assertNull(resolveSectionGridColumns(null, 0))
    }

    @Test
    fun `a section's own column pick wins over the legacy seed`() {
        assertEquals(2, resolveSectionGridColumns(2, 3))
        assertEquals(3, resolveSectionGridColumns(3, 2))
    }

    // ---- Item 1: backup resolution ----

    @Test
    fun `old backup shared view mode seeds both sections`() {
        val (favorites, explore) = sectionViewModesFromBackup(null, null, "LIST")
        assertEquals(ViewMode.LIST, favorites)
        assertEquals(ViewMode.LIST, explore)
        val (favGrid, expGrid) = sectionViewModesFromBackup(null, null, null)
        assertEquals(ViewMode.GRID, favGrid)
        assertEquals(ViewMode.GRID, expGrid)
    }

    @Test
    fun `new backup restores each section's own view mode`() {
        val (favorites, explore) = sectionViewModesFromBackup("LIST", "GRID", "GRID")
        assertEquals(ViewMode.LIST, favorites)
        assertEquals(ViewMode.GRID, explore)
    }

    @Test
    fun `old backup shared columns seed both sections`() {
        val (favorites, explore) = sectionGridColumnsFromBackup(null, null, 3)
        assertEquals(3, favorites)
        assertEquals(3, explore)
        // Pre-round-58 backup: no columns anywhere, defaults apply.
        val (favNone, expNone) = sectionGridColumnsFromBackup(null, null, null)
        assertNull(favNone)
        assertNull(expNone)
    }

    @Test
    fun `new backup restores each section's own columns incl never-picked`() {
        val (favorites, explore) = sectionGridColumnsFromBackup(2, 3, 3)
        assertEquals(2, favorites)
        assertEquals(3, explore)
        // 0 = never picked in that section: it must NOT inherit the
        // legacy/Explore value the same backup carries.
        val (favNever, expPicked) = sectionGridColumnsFromBackup(0, 3, 3)
        assertNull(favNever)
        assertEquals(3, expPicked)
        val (favPicked, expNever) = sectionGridColumnsFromBackup(3, 0, 3)
        assertEquals(3, favPicked)
        assertNull(expNever)
    }

    @Test
    fun `backup round-trip carries per-section presentation`() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.59.0",
            preferences = BackupUtils.BackupPreferences(
                viewMode = "GRID",
                favoritesViewMode = "LIST",
                exploreViewMode = "GRID",
                gridColumns = 3,
                favoritesGridColumns = 0,
                exploreGridColumns = 3
            )
        )
        val parsed = BackupUtils.parseBackupData(BackupUtils.encodeBackupData(data))
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertEquals("LIST", prefs?.favoritesViewMode)
        assertEquals("GRID", prefs?.exploreViewMode)
        assertEquals(0, prefs?.favoritesGridColumns)
        assertEquals(3, prefs?.exploreGridColumns)
    }

    @Test
    fun `old backup without per-section fields decodes them null`() {
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.58.0","favorites":[],
                "preferences":{"viewMode":"LIST","gridColumns":3}}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertNull(prefs?.favoritesViewMode)
        assertNull(prefs?.exploreViewMode)
        assertNull(prefs?.favoritesGridColumns)
        assertNull(prefs?.exploreGridColumns)
        // …and the shared values seed both sections on import.
        val (favMode, expMode) = sectionViewModesFromBackup(
            prefs?.favoritesViewMode, prefs?.exploreViewMode, prefs?.viewMode)
        assertEquals(ViewMode.LIST, favMode)
        assertEquals(ViewMode.LIST, expMode)
        val (favCols, expCols) = sectionGridColumnsFromBackup(
            prefs?.favoritesGridColumns, prefs?.exploreGridColumns, prefs?.gridColumns)
        assertEquals(3, favCols)
        assertEquals(3, expCols)
    }

    // ---- Item 8: favourites sorting ----

    private fun fav(id: Int, imdb: Double = 0.0, addedAt: Long = 0L) = FavoriteItem(
        id = id, type = "movie", title = "Title $id", description = "",
        year = 2020, imdb = imdb, rating = 0.0, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList(),
        addedAt = addedAt
    )

    private fun ids(items: List<FavoriteItem>) = items.map { it.id }

    @Test
    fun `manual sort is the stored order untouched`() {
        val items = listOf(fav(3, imdb = 9.0), fav(1, imdb = 5.0), fav(2, imdb = 7.0))
        assertEquals(listOf(3, 1, 2), ids(sortFavorites(items, FavoritesSort.CUSTOM)))
    }

    @Test
    fun `rating low to high and high to low by displayed imdb`() {
        val items = listOf(
            fav(1, imdb = 7.5), fav(2, imdb = 9.1), fav(3, imdb = 5.0), fav(4, imdb = 7.5)
        )
        // Equal ratings keep file order (1 before 4).
        assertEquals(listOf(3, 1, 4, 2), ids(sortFavorites(items, FavoritesSort.RATING_LOW)))
        assertEquals(listOf(2, 1, 4, 3), ids(sortFavorites(items, FavoritesSort.RATING_HIGH)))
    }

    @Test
    fun `missing rating sorts last in both directions keeping file order`() {
        val items = listOf(
            fav(1, imdb = 0.0), fav(2, imdb = 6.0), fav(3, imdb = -1.0), fav(4, imdb = 8.0)
        )
        assertEquals(listOf(2, 4, 1, 3), ids(sortFavorites(items, FavoritesSort.RATING_LOW)))
        assertEquals(listOf(4, 2, 1, 3), ids(sortFavorites(items, FavoritesSort.RATING_HIGH)))
    }

    @Test
    fun `newest and oldest use the real added-at moment`() {
        val items = listOf(
            fav(1, addedAt = 300L), fav(2, addedAt = 100L), fav(3, addedAt = 200L)
        )
        assertEquals(listOf(1, 3, 2), ids(sortFavorites(items, FavoritesSort.NEWEST)))
        assertEquals(listOf(2, 3, 1), ids(sortFavorites(items, FavoritesSort.OLDEST)))
    }

    @Test
    fun `no timestamp keeps file order after timestamped items`() {
        // Pre-timestamp favourites (addedAt = 0): stable position
        // fallback, never an invented date interleaved with real ones.
        val items = listOf(
            fav(1, addedAt = 0L), fav(2, addedAt = 100L),
            fav(3, addedAt = 0L), fav(4, addedAt = 200L)
        )
        assertEquals(listOf(4, 2, 1, 3), ids(sortFavorites(items, FavoritesSort.NEWEST)))
        assertEquals(listOf(2, 4, 1, 3), ids(sortFavorites(items, FavoritesSort.OLDEST)))
    }

    @Test
    fun `sorting never mutates the manual order`() {
        val items = listOf(
            fav(1, imdb = 5.0, addedAt = 100L),
            fav(2, imdb = 9.0, addedAt = 300L),
            fav(3, imdb = 7.0, addedAt = 200L)
        )
        for (sort in FavoritesSort.entries) sortFavorites(items, sort)
        // Returning to manual shows the drag order exactly as left.
        assertEquals(listOf(1, 2, 3), ids(items))
        assertEquals(listOf(1, 2, 3), ids(sortFavorites(items, FavoritesSort.CUSTOM)))
    }

    @Test
    fun `sort choice names round-trip incl the new rating values`() {
        for (sort in FavoritesSort.entries) {
            assertEquals(sort, FavoritesSort.valueOf(sort.name))
        }
        // Older persisted/backup values keep their exact names.
        assertEquals(FavoritesSort.CUSTOM, FavoritesSort.valueOf("CUSTOM"))
        assertEquals(FavoritesSort.NEWEST, FavoritesSort.valueOf("NEWEST"))
        assertEquals(FavoritesSort.OLDEST, FavoritesSort.valueOf("OLDEST"))
    }
}
