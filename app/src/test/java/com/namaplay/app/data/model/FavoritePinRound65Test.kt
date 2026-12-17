package com.namaplay.app.data.model

import com.namaplay.app.utils.BackupUtils
import com.namaplay.app.utils.StorageUtils
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 65, item 5 — pin/unpin in Favourites (⋮ card menu).
 *
 * Design under test: the pin is [FavoriteItem.pinnedAt] on the
 * favourite itself (0 = unpinned), so it persists in favorites.json,
 * rides in backup export/import (plain + encrypted share the JSON)
 * and is removed with the title on unfavourite. Display is
 * pinned-first under every sort, each group ordered by the active
 * sort (manual/file order in CUSTOM — multiple pins keep their
 * existing relative order; pin time is recorded, not an ordering
 * key). Manual drag is clamped inside the dragged title's pin group.
 */
class FavoritePinRound65Test {

    private fun fav(
        id: Int,
        imdb: Double = 0.0,
        addedAt: Long = 0L,
        pinnedAt: Long = 0L,
        type: String = "movie"
    ) = FavoriteItem(
        id = id, type = type, title = "Title $id", description = "",
        year = 2020, imdb = imdb, rating = 0.0, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList(),
        addedAt = addedAt, pinnedAt = pinnedAt
    )

    private fun ids(items: List<FavoriteItem>) = items.map { it.id }

    // Stored (manual) order 1,2,3,4,5; 2 and 4 pinned.
    private val mixed = listOf(
        fav(1, imdb = 7.0, addedAt = 100L),
        fav(2, imdb = 9.0, addedAt = 300L, pinnedAt = 5_000L),
        fav(3, imdb = 5.0, addedAt = 200L),
        fav(4, imdb = 6.0, addedAt = 400L, pinnedAt = 6_000L),
        fav(5, imdb = 8.0, addedAt = 500L)
    )

    // ---- Pinned-first ordering under each sort ----

    @Test
    fun `custom sort puts pinned first keeping manual order in each group`() {
        assertEquals(listOf(2, 4, 1, 3, 5),
            ids(sortFavorites(mixed, FavoritesSort.CUSTOM)))
    }

    @Test
    fun `newest sort orders each group by added-at with pinned first`() {
        // Sorted: 5,4,2,3,1 → pinned 4,2 then unpinned 5,3,1.
        assertEquals(listOf(4, 2, 5, 3, 1),
            ids(sortFavorites(mixed, FavoritesSort.NEWEST)))
    }

    @Test
    fun `oldest sort orders each group by added-at with pinned first`() {
        // Sorted: 1,3,2,4,5 → pinned 2,4 then unpinned 1,3,5.
        assertEquals(listOf(2, 4, 1, 3, 5),
            ids(sortFavorites(mixed, FavoritesSort.OLDEST)))
    }

    @Test
    fun `rating sorts order each group by rating with pinned first`() {
        // Low→high sorted: 3,4,1,5,2 → pinned 4,2 then 3,1,5.
        assertEquals(listOf(4, 2, 3, 1, 5),
            ids(sortFavorites(mixed, FavoritesSort.RATING_LOW)))
        // High→low sorted: 2,5,1,4,3 → pinned 2,4 then 5,1,3.
        assertEquals(listOf(2, 4, 5, 1, 3),
            ids(sortFavorites(mixed, FavoritesSort.RATING_HIGH)))
    }

    @Test
    fun `pinned first inside a playlist subset too`() {
        // A playlist view shows a subset of the same list; the rule
        // runs on whatever subset is displayed.
        val playlist = listOf(mixed[2], mixed[3], mixed[0]) // 3, 4(pinned), 1
        assertEquals(listOf(4, 3, 1),
            ids(sortFavorites(playlist, FavoritesSort.CUSTOM)))
        assertEquals(listOf(4, 1, 3),
            ids(sortFavorites(playlist, FavoritesSort.RATING_HIGH)))
    }

    @Test
    fun `no pins means every sort is exactly as before`() {
        val plain = listOf(
            fav(1, imdb = 7.0, addedAt = 100L),
            fav(2, imdb = 9.0, addedAt = 300L),
            fav(3, imdb = 5.0, addedAt = 200L)
        )
        assertEquals(listOf(1, 2, 3), ids(sortFavorites(plain, FavoritesSort.CUSTOM)))
        assertEquals(listOf(2, 3, 1), ids(sortFavorites(plain, FavoritesSort.NEWEST)))
        assertEquals(listOf(3, 1, 2), ids(sortFavorites(plain, FavoritesSort.RATING_LOW)))
    }

    @Test
    fun `all pinned keeps the active sort order`() {
        val allPinned = mixed.map { it.copy(pinnedAt = 1_000L) }
        assertEquals(listOf(1, 2, 3, 4, 5),
            ids(sortFavorites(allPinned, FavoritesSort.CUSTOM)))
        assertEquals(listOf(5, 4, 2, 3, 1),
            ids(sortFavorites(allPinned, FavoritesSort.NEWEST)))
    }

    // ---- Pin/unpin toggle ----

    @Test
    fun `toggle pins with a stamp then unpins back to zero, order untouched`() {
        val pinned = toggleFavoritePinned(mixed, "movie:3", now = 9_000L)
        assertEquals(ids(mixed), ids(pinned))
        assertEquals(9_000L, pinned.first { it.id == 3 }.pinnedAt)
        assertTrue(pinned.first { it.id == 3 }.isPinned)
        // Other pins are not disturbed.
        assertEquals(5_000L, pinned.first { it.id == 2 }.pinnedAt)

        val unpinned = toggleFavoritePinned(pinned, "movie:3", now = 9_500L)
        assertEquals(0L, unpinned.first { it.id == 3 }.pinnedAt)
        assertFalse(unpinned.first { it.id == 3 }.isPinned)
        assertEquals(mixed, unpinned)
    }

    @Test
    fun `toggle for a title that is not a favourite changes nothing`() {
        // Pin for a title no longer favourited is ignored safely —
        // it can never resurrect or attach to another title.
        assertEquals(mixed, toggleFavoritePinned(mixed, "movie:99", now = 9_000L))
        assertEquals(mixed, toggleFavoritePinned(mixed, "series:2", now = 9_000L))
    }

    @Test
    fun `re-saving an already favourited title keeps its pin`() {
        val existing = fav(2, pinnedAt = 5_000L)
        val freshFromCatalogue = fav(2) // pinnedAt = 0
        assertEquals(5_000L, resavedFavorite(freshFromCatalogue, existing).pinnedAt)
        assertEquals(0L, resavedFavorite(freshFromCatalogue, null).pinnedAt)
    }

    // ---- Persistence round-trip (favorites.json shape) ----

    @Test
    fun `pin survives the favorites file encode-decode round-trip`() {
        val json = StorageUtils.savedJson.encodeToString(mixed)
        assertTrue(json.contains("\"pinnedAt\":5000"))
        val restored = StorageUtils.savedJson.decodeFromString<List<FavoriteItem>>(json)
        assertEquals(mixed, restored)
        assertEquals(listOf(2, 4), ids(restored.filter { it.isPinned }))
    }

    @Test
    fun `favorites file written before pins existed decodes unpinned`() {
        val oldJson = """
            [{"id":7,"type":"series","title":"Old","description":"",
              "year":2019,"imdb":8.0,"rating":4.0,"duration":null,
              "image":"","cover":"","genres":[],"country":[]}]
        """.trimIndent()
        val restored = StorageUtils.savedJson.decodeFromString<List<FavoriteItem>>(oldJson)
        assertEquals(1, restored.size)
        assertEquals(0L, restored[0].pinnedAt)
        assertFalse(restored[0].isPinned)
    }

    @Test
    fun `subset write guard preserves pinned titles outside the subset`() {
        // Round-63 guard interplay: writing a playlist subset must
        // keep the pinned title that is not in the subset, pin intact.
        val existing = listOf(fav(1), fav(2, pinnedAt = 5_000L), fav(3))
        val written = preserveMissingFavorites(existing, listOf(fav(1)))
        assertEquals(listOf(1, 2, 3), ids(written))
        assertEquals(5_000L, written.first { it.id == 2 }.pinnedAt)
    }

    // ---- Unfavourite clears the pin ----

    @Test
    fun `unfavouriting a pinned title removes its pin with it`() {
        val after = withoutFavorite(mixed, id = 2, type = "movie")
        assertEquals(listOf(1, 3, 4, 5), ids(after))
        assertTrue(after.none { it.id == 2 })
        // Re-favouriting the same title later starts unpinned.
        val refavourited = after + fav(2)
        assertFalse(refavourited.first { it.id == 2 }.isPinned)
        assertEquals(listOf(4, 1, 3, 5, 2),
            ids(sortFavorites(refavourited, FavoritesSort.CUSTOM)))
    }

    // ---- Manual drag stays inside the pin group ----

    @Test
    fun `dragging a pinned title down stops at the pinned block edge`() {
        // Displayed CUSTOM: 2,4,1,3,5. Drag 2 (index 0) to index 4.
        val result = reorderFavoritesForDrag(mixed, fromIndex = 0, toIndex = 4)
        assertEquals(listOf(4, 2, 1, 3, 5), ids(result))
        // Stored result is already pinned-first.
        assertEquals(result, sortFavorites(result, FavoritesSort.CUSTOM))
    }

    @Test
    fun `dragging an unpinned title up stops below the pinned block`() {
        // Displayed CUSTOM: 2,4,1,3,5. Drag 5 (index 4) to index 0.
        val result = reorderFavoritesForDrag(mixed, fromIndex = 4, toIndex = 0)
        assertEquals(listOf(2, 4, 5, 1, 3), ids(result))
        assertEquals(result, sortFavorites(result, FavoritesSort.CUSTOM))
    }

    @Test
    fun `drag inside each group reorders normally`() {
        // Pinned group: 4 (index 1) to the front.
        assertEquals(listOf(4, 2, 1, 3, 5),
            ids(reorderFavoritesForDrag(mixed, fromIndex = 1, toIndex = 0)))
        // Unpinned group: 1 (index 2) to the end.
        assertEquals(listOf(2, 4, 3, 5, 1),
            ids(reorderFavoritesForDrag(mixed, fromIndex = 2, toIndex = 4)))
    }

    @Test
    fun `drag with no pins behaves exactly as before`() {
        val plain = listOf(fav(1), fav(2), fav(3))
        assertEquals(listOf(2, 3, 1),
            ids(reorderFavoritesForDrag(plain, fromIndex = 0, toIndex = 2)))
        assertEquals(listOf(3, 1, 2),
            ids(reorderFavoritesForDrag(plain, fromIndex = 2, toIndex = 0)))
    }

    // ---- Backup export/import ----

    @Test
    fun `backup export carries pins and import parse restores them`() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.65.0",
            favorites = mixed
        )
        val text = BackupUtils.encodeBackupData(data)
        assertTrue(text.contains("\"pinnedAt\": 5000"))
        val parsed = BackupUtils.parseBackupData(text)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val favorites = (parsed as BackupUtils.BackupParseResult.Ok).data.favorites
        assertEquals(mixed, favorites)
    }

    @Test
    fun `backup written before pins existed still imports, unpinned`() {
        val oldBackup = """
            {"formatVersion":1,"appVersion":"2.64.0","favorites":[
              {"id":7,"type":"movie","title":"Old","description":"",
               "year":2019,"imdb":8.0,"rating":4.0,"duration":null,
               "image":"","cover":"","genres":[],"country":[],
               "addedAt":1000}]}
        """.trimIndent()
        val parsed = BackupUtils.parseBackupData(oldBackup)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val favorites = (parsed as BackupUtils.BackupParseResult.Ok).data.favorites
        assertEquals(1, favorites?.size)
        assertEquals(0L, favorites?.first()?.pinnedAt)
    }

    @Test
    fun `import merge applies imported pins and never clears local ones`() {
        val existing = listOf(fav(1), fav(2, pinnedAt = 5_000L))
        val imported = listOf(
            fav(1, pinnedAt = 9_000L), // gains the backup's pin
            fav(2),                    // pre-pin backup view: local pin kept
            fav(3, pinnedAt = 7_000L)  // new title arrives with its pin
        )
        val result = mergeFavoritesForBackup(existing, imported)
        assertEquals(1, result.added)
        assertEquals(listOf(1, 2, 3), ids(result.favorites))
        assertEquals(9_000L, result.favorites.first { it.id == 1 }.pinnedAt)
        assertEquals(5_000L, result.favorites.first { it.id == 2 }.pinnedAt)
        assertEquals(7_000L, result.favorites.first { it.id == 3 }.pinnedAt)
    }

    @Test
    fun `import merge with nothing new is a no-op`() {
        val result = mergeFavoritesForBackup(mixed, mixed.map { it.copy(pinnedAt = 0L) })
        assertEquals(0, result.added)
        assertEquals(mixed, result.favorites)
    }

    @Test
    fun `duplicate keys inside a backup collapse keeping the latest pin`() {
        val imported = listOf(fav(3, pinnedAt = 100L), fav(3, pinnedAt = 200L), fav(3))
        val result = mergeFavoritesForBackup(emptyList(), imported)
        assertEquals(1, result.added)
        assertEquals(1, result.favorites.size)
        assertEquals(200L, result.favorites[0].pinnedAt)
    }
}
