package com.namaplay.app.data.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Round 74, item 1 — Favourites empty («هنوز علاقه‌مندی‌ای
 * ندارید») but the playlist chips still showed «فیلم ۲» /
 * «سریال ۲». Chip counts were the raw stored member ids, while
 * the playlist itself shows the intersection with favorites.json;
 * delete-all, bulk remove and the Favourites/TV single remove
 * deleted the favourite without pruning its playlist membership,
 * and the screen never reloaded the playlists after deleting, so
 * the counts never reset — same session or after restart.
 *
 * Fix under test: counts are derived from the live favourites
 * ([FavoriteGroupOrder.liveMemberCounts], so already-orphaned
 * memberships stop counting too), and explicit deletes prune
 * membership ([FavoriteGroupOrder.withoutMembers] /
 * [FavoriteGroupOrder.withClearedMembers]) through the guarded
 * write. The guards are re-asserted here: no subset, empty or
 * default-only (failed-decode signature) write may drop a
 * playlist or a member — explicit delete is the only shrink.
 */
class FavoriteCountsRound74Test {

    private fun item(id: Int, type: String) = FavoriteItem(
        id = id, type = type, title = "$type-$id", description = "",
        year = 2020, imdb = 7.0, rating = 7.0, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList()
    )

    private val movie1 = item(1, "movie")
    private val movie2 = item(2, "movie")
    private val series3 = item(3, "series")
    private val series4 = item(4, "series")

    /** Jason's screenshot: «فیلم» holds 2, «سریال» holds 2. */
    private fun seedGroups() = listOf(
        FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
        FavoriteGroup(id = "a", name = "فیلم", movieIds = mutableListOf(1, 2)),
        FavoriteGroup(id = "b", name = "سریال", seriesIds = mutableListOf(3, 4))
    )

    private fun seedFavorites() = listOf(movie1, movie2, series3, series4)

    /** The two files on disk, as their exact JSON bytes. */
    private class Disk(groups: List<FavoriteGroup>, favorites: List<FavoriteItem>) {
        private val json = Json { ignoreUnknownKeys = true }
        var groupsJson: String = json.encodeToString(groups)
        var favoritesJson: String = json.encodeToString(favorites)

        fun readGroups(): List<FavoriteGroup> =
            FavoriteGroupOrder.normalize(
                json.decodeFromString<List<FavoriteGroup>>(groupsJson)
            )

        fun readFavorites(): List<FavoriteItem> =
            json.decodeFromString<List<FavoriteItem>>(favoritesJson)

        /** StorageUtils.writeFavoriteGroups, minus Context/file IO. */
        fun writeGroups(
            incoming: List<FavoriteGroup>,
            allowDroppingIds: Set<String> = emptySet(),
            allowShrinkingIds: Set<String> = emptySet()
        ) {
            groupsJson = json.encodeToString(
                FavoriteGroupOrder.preserveMissing(
                    readGroups(), incoming, allowDroppingIds, allowShrinkingIds
                )
            )
        }

        /** StorageUtils.pruneFavoriteMembersFromGroups, minus IO. */
        fun pruneMembers(removedKeys: Set<String>) {
            if (removedKeys.isEmpty()) return
            val groups = readGroups()
            val pruned = FavoriteGroupOrder.withoutMembers(groups, removedKeys)
            if (pruned == groups) return
            writeGroups(pruned, allowShrinkingIds = groups.map { it.id }.toSet())
        }

        /** StorageUtils.saveAllFavorites, minus Context/file IO. */
        fun writeFavorites(
            incoming: List<FavoriteItem>,
            allowDroppingKeys: Set<String> = emptySet()
        ) {
            favoritesJson = json.encodeToString(
                preserveMissingFavorites(readFavorites(), incoming, allowDroppingKeys)
            )
            pruneMembers(allowDroppingKeys)
        }

        /** StorageUtils.removeFavorite, minus Context/file IO. */
        fun removeFavorite(id: Int, type: String) {
            favoritesJson = json.encodeToString(
                withoutFavorite(readFavorites(), id, type)
            )
            pruneMembers(setOf("$type:$id"))
        }

        /** StorageUtils.clearAllFavorites, minus Context/file IO. */
        fun clearAllFavorites() {
            favoritesJson = json.encodeToString(emptyList<FavoriteItem>())
            val groups = readGroups()
            val cleared = FavoriteGroupOrder.withClearedMembers(groups)
            if (cleared != groups) {
                writeGroups(cleared, allowShrinkingIds = groups.map { it.id }.toSet())
            }
        }

        /** The counts the chips render. */
        fun counts(): Map<String, Int> =
            FavoriteGroupOrder.liveMemberCounts(readGroups(), readFavorites())
    }

    @Test
    fun deleteAllResetsEveryChipCountAndKeepsThePlaylists() {
        val disk = Disk(seedGroups(), seedFavorites())
        assertEquals(mapOf("default" to 0, "a" to 2, "b" to 2), disk.counts())

        disk.clearAllFavorites()

        // Screenshot state, fixed: empty list, every count ۰…
        assertEquals(emptyList<FavoriteItem>(), disk.readFavorites())
        assertEquals(mapOf("default" to 0, "a" to 0, "b" to 0), disk.counts())
        // …and the playlists themselves survive, order and names
        // intact (so the playlists-count badge is unchanged).
        val groups = disk.readGroups()
        assertEquals(listOf("default", "a", "b"), groups.map { it.id })
        assertEquals(listOf("Favorites", "فیلم", "سریال"), groups.map { it.name })
        assertEquals(emptyList<Int>(), groups.first { it.id == "a" }.movieIds)
        assertEquals(emptyList<Int>(), groups.first { it.id == "b" }.seriesIds)
    }

    @Test
    fun bulkRemoveSomeResetsOnlyThoseCounts() {
        val disk = Disk(seedGroups(), seedFavorites())

        // Multi-select delete of one movie and one series.
        val removed = setOf("movie:1", "series:3")
        disk.writeFavorites(
            disk.readFavorites().filterNot { favoriteItemKey(it) in removed },
            allowDroppingKeys = removed
        )

        assertEquals(mapOf("default" to 0, "a" to 1, "b" to 1), disk.counts())
        assertEquals(
            listOf(2), disk.readGroups().first { it.id == "a" }.movieIds
        )
        assertEquals(
            listOf(4), disk.readGroups().first { it.id == "b" }.seriesIds
        )

        // Bulk-remove the rest: counts reach ۰, playlists stay.
        val rest = setOf("movie:2", "series:4")
        disk.writeFavorites(emptyList(), allowDroppingKeys = rest)
        assertEquals(mapOf("default" to 0, "a" to 0, "b" to 0), disk.counts())
        assertEquals(listOf("default", "a", "b"), disk.readGroups().map { it.id })
    }

    @Test
    fun singleRemoveDropsItsChipCount() {
        val disk = Disk(seedGroups(), seedFavorites())

        disk.removeFavorite(1, "movie")
        assertEquals(mapOf("default" to 0, "a" to 1, "b" to 2), disk.counts())

        disk.removeFavorite(3, "series")
        disk.removeFavorite(4, "series")
        assertEquals(mapOf("default" to 0, "a" to 1, "b" to 0), disk.counts())
        assertEquals(listOf("default", "a", "b"), disk.readGroups().map { it.id })
    }

    @Test
    fun alreadyOrphanedMembershipNeverCounts() {
        // Data orphaned before the fix (favourites deleted, member
        // ids left behind): the derived count is already correct
        // with no write at all, and matches what the playlist shows.
        val disk = Disk(seedGroups(), emptyList())
        assertEquals(mapOf("default" to 0, "a" to 0, "b" to 0), disk.counts())

        // Partially orphaned, with a duplicate id and the same id
        // present as the other type: only live, distinct, matching
        // -type members count.
        val groups = listOf(
            FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
            FavoriteGroup(
                id = "a", name = "فیلم",
                movieIds = mutableListOf(1, 1, 2, 99),
                seriesIds = mutableListOf(1)
            )
        )
        assertEquals(
            1,
            FavoriteGroupOrder.liveMemberCount(groups[1], listOf(movie1, series4))
        )
        // Movies 1 (once, despite the duplicate) and 2, plus
        // series 1: 3. The orphan movie 99 never counts.
        assertEquals(
            3,
            FavoriteGroupOrder.liveMemberCount(
                groups[1], listOf(movie1, movie2, item(1, "series"))
            )
        )
    }

    @Test
    fun subsetAndFailedDecodeWritesStillCannotWipePlaylistsOrMembers() {
        val disk = Disk(seedGroups(), seedFavorites())

        // Subset favourites save (drag reorder in a playlist view):
        // no explicit keys, so nothing is dropped or pruned.
        disk.writeFavorites(listOf(movie1, movie2))
        assertEquals(4, disk.readFavorites().size)
        assertEquals(mapOf("default" to 0, "a" to 2, "b" to 2), disk.counts())

        // Empty / default-only playlist writes (the failed-decode
        // signature) and a shrunk-membership write without the
        // explicit-shrink allowance: playlists and members survive.
        disk.writeGroups(emptyList())
        disk.writeGroups(
            listOf(FavoriteGroup(id = "default", name = "Favorites", isDefault = true))
        )
        disk.writeGroups(
            listOf(
                FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
                FavoriteGroup(id = "a", name = "فیلم"),
                FavoriteGroup(id = "b", name = "سریال")
            )
        )
        assertEquals(listOf("default", "a", "b"), disk.readGroups().map { it.id })
        assertEquals(mapOf("default" to 0, "a" to 2, "b" to 2), disk.counts())
        assertEquals(
            listOf(1, 2), disk.readGroups().first { it.id == "a" }.movieIds
        )
        assertEquals(
            listOf(3, 4), disk.readGroups().first { it.id == "b" }.seriesIds
        )
    }

    @Test
    fun withoutMembersOnlyTouchesExplicitKeys() {
        val groups = seedGroups()
        // No keys / malformed keys: the very same list back.
        assertSame(groups, FavoriteGroupOrder.withoutMembers(groups, emptySet()))
        assertSame(
            groups,
            FavoriteGroupOrder.withoutMembers(groups, setOf("movie:x", "book:1"))
        )
        // A title in no playlist changes nothing.
        assertEquals(
            groups,
            FavoriteGroupOrder.withoutMembers(groups, setOf("movie:99"))
        )
        // Untouched playlists keep their identity; order is kept.
        val pruned = FavoriteGroupOrder.withoutMembers(groups, setOf("movie:1"))
        assertEquals(listOf("default", "a", "b"), pruned.map { it.id })
        assertSame(groups[0], pruned[0])
        assertSame(groups[2], pruned[2])
        assertEquals(listOf(2), pruned[1].movieIds)
    }
}
