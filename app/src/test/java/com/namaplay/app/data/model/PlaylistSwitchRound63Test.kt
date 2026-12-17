package com.namaplay.app.data.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 63, item 1 — tapping one playlist chip then another wiped
 * the playlists to zero («وقتی روی یکی از دکمه‌های لیست پخش و بعد
 * روی یکی دیگه کلیک میشه لیست های پخش پاک و به صفر تبدیل می‌شوند»).
 *
 * The chip tap itself only reads, so the wipe had to come from the
 * write paths a switch can trigger or reveal, none of which were
 * guarded against a subset/stale in-memory list:
 *  - a whole-file favourites save carrying a playlist subset
 *    (drag-reorder save after a mid-drag chip switch) truncated
 *    favorites.json, emptying every other playlist;
 *  - a playlist write carrying shrunk/empty membership (stale chip
 *    drag order) persisted counts of ۰ while the chips survived —
 *    preserveMissing guarded missing playlists, not membership;
 *  - an empty pre-drag/drag-order list (header remember state
 *    resets when the empty/non-empty branch switches) restored
 *    into state wiped the chips to «۰» in memory.
 *
 * This test simulates the on-disk files as their JSON strings and
 * the screen state exactly as FavoritesScreen drives it: chip
 * A → chip B → «همه» → A (plus a rapid repeat), each switch
 * re-reading both files, with the dangerous writes interleaved.
 * Groups and favourites must stay intact on disk and in state;
 * only the explicit remove/delete paths may shrink anything.
 */
class PlaylistSwitchRound63Test {

    private val json = Json { ignoreUnknownKeys = true }

    private fun item(id: Int, type: String) = FavoriteItem(
        id = id, type = type, title = "$type-$id", description = "",
        year = 2020, imdb = 7.0, rating = 7.0, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList()
    )

    private val movie1 = item(1, "movie")
    private val movie2 = item(2, "movie")
    private val series3 = item(3, "series")
    private val movie4 = item(4, "movie") // in no playlist

    private fun seedGroups() = listOf(
        FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
        FavoriteGroup(
            id = "a", name = "فیلم",
            movieIds = mutableListOf(1, 2)
        ),
        FavoriteGroup(
            id = "b", name = "سریال",
            seriesIds = mutableListOf(3)
        )
    )

    private fun seedFavorites() = listOf(movie1, movie2, series3, movie4)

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

        /** StorageUtils.saveAllFavorites, minus Context/file IO. */
        fun writeFavorites(
            incoming: List<FavoriteItem>,
            allowDroppingKeys: Set<String> = emptySet()
        ) {
            favoritesJson = json.encodeToString(
                preserveMissingFavorites(readFavorites(), incoming, allowDroppingKeys)
            )
        }

        /** StorageUtils.getFavoritesInGroup / loadAllFavorites. */
        fun favoritesIn(group: FavoriteGroup): List<FavoriteItem> =
            if (group.isDefault) readFavorites()
            else readFavorites().filter { favorite ->
                (favorite.type == "movie" && favorite.id in group.movieIds) ||
                    (favorite.type == "series" && favorite.id in group.seriesIds)
            }
    }

    /** Screen state, driven the way the chip onClick drives it. */
    private class Screen(private val disk: Disk) {
        var groups: List<FavoriteGroup> = disk.readGroups()
        var selected: FavoriteGroup = groups.first { it.isDefault }
        var favorites: List<FavoriteItem> = disk.favoritesIn(selected)

        fun tapChip(id: String) {
            val group = groups.first { it.id == id }
            selected = group
            groups = FavoriteGroupOrder.groupsAfterSwitch(groups, disk.readGroups())
            favorites = disk.favoritesIn(group)
        }

        fun counts(): Map<String, Int> = groups.associate {
            it.id to (it.movieIds.size + it.seriesIds.size)
        }
    }

    private fun assertIntact(disk: Disk, screen: Screen) {
        // In state: all three chips, counts ۲/۱, never zeroed.
        assertEquals(listOf("default", "a", "b"), screen.groups.map { it.id })
        assertEquals(2, screen.counts()["a"])
        assertEquals(1, screen.counts()["b"])
        // On disk: same playlists with the same membership, all titles.
        val diskGroups = disk.readGroups()
        assertEquals(listOf("default", "a", "b"), diskGroups.map { it.id })
        assertEquals(listOf(1, 2), diskGroups.first { it.id == "a" }.movieIds)
        assertEquals(listOf(3), diskGroups.first { it.id == "b" }.seriesIds)
        assertEquals(
            listOf("movie:1", "movie:2", "series:3", "movie:4"),
            disk.readFavorites().map { favoriteItemKey(it) }
        )
    }

    @Test
    fun switchingChipsAThenBThenAllThenANeverLosesData() {
        val disk = Disk(seedGroups(), seedFavorites())
        val screen = Screen(disk)
        val groupsBefore = disk.groupsJson
        val favoritesBefore = disk.favoritesJson

        screen.tapChip("a")
        assertEquals(listOf(movie1, movie2), screen.favorites)
        assertIntact(disk, screen)

        screen.tapChip("b")
        assertEquals(listOf(series3), screen.favorites)
        assertIntact(disk, screen)

        screen.tapChip("default")
        assertEquals(seedFavorites(), screen.favorites)
        assertIntact(disk, screen)

        screen.tapChip("a")
        assertEquals(listOf(movie1, movie2), screen.favorites)
        assertIntact(disk, screen)

        // Pure switching writes nothing at all.
        assertEquals(groupsBefore, disk.groupsJson)
        assertEquals(favoritesBefore, disk.favoritesJson)
    }

    @Test
    fun rapidChipSwitchingNeverLosesData() {
        val disk = Disk(seedGroups(), seedFavorites())
        val screen = Screen(disk)
        repeat(25) {
            screen.tapChip("a")
            screen.tapChip("b")
            screen.tapChip("default")
            screen.tapChip("b")
            screen.tapChip("a")
        }
        assertEquals(listOf(movie1, movie2), screen.favorites)
        assertIntact(disk, screen)
    }

    @Test
    fun subsetFavoritesSaveCannotTruncateTheFile() {
        val disk = Disk(seedGroups(), seedFavorites())
        val screen = Screen(disk)

        // Chip A selected, then a drag-reorder save fires with the
        // playlist subset as the whole in-memory list.
        screen.tapChip("a")
        disk.writeFavorites(screen.favorites)
        assertIntact(disk, screen)

        // The other playlist still has its title on the next switch.
        screen.tapChip("b")
        assertEquals(listOf(series3), screen.favorites)
        screen.tapChip("default")
        assertEquals(4, screen.favorites.size)
        assertIntact(disk, screen)
    }

    @Test
    fun emptyOrShrunkPlaylistWritesCannotZeroCounts() {
        val disk = Disk(seedGroups(), seedFavorites())
        val screen = Screen(disk)
        screen.tapChip("a")

        // Empty drag order persisted (reset header state).
        disk.writeGroups(emptyList())
        // Stale drag order: chips present, membership empty.
        disk.writeGroups(
            listOf(
                FavoriteGroup(id = "default", name = "Favorites", isDefault = true),
                FavoriteGroup(id = "a", name = "فیلم"),
                FavoriteGroup(id = "b", name = "سریال")
            )
        )
        // Default-only write.
        disk.writeGroups(
            listOf(FavoriteGroup(id = "default", name = "Favorites", isDefault = true))
        )

        screen.tapChip("b")
        assertEquals(listOf(series3), screen.favorites)
        screen.tapChip("a")
        assertEquals(listOf(movie1, movie2), screen.favorites)
        assertIntact(disk, screen)
    }

    @Test
    fun defaultOnlyFreshReadNeverWipesHeldPlaylistsOnSwitch() {
        val held = seedGroups()
        val unreadableSignature = listOf(
            FavoriteGroup(id = "default", name = "Favorites", isDefault = true)
        )
        assertEquals(
            held,
            FavoriteGroupOrder.groupsAfterSwitch(held, unreadableSignature)
        )
        // A genuine fresh list (rename/member change on disk) is adopted.
        val fresh = seedGroups().map {
            if (it.id == "a") it.copy(name = "فیلم‌های من") else it
        }
        assertEquals(
            "فیلم‌های من",
            FavoriteGroupOrder.groupsAfterSwitch(held, fresh)
                .first { it.id == "a" }.name
        )
        // With nothing held, the fresh list is adopted as-is.
        assertEquals(
            unreadableSignature,
            FavoriteGroupOrder.groupsAfterSwitch(unreadableSignature, unreadableSignature)
        )
    }

    @Test
    fun explicitRemovalsStillWork() {
        val disk = Disk(seedGroups(), seedFavorites())

        // Remove-from-playlist: the one shrinking write.
        val shrunk = disk.readGroups().map { group ->
            if (group.id == "a") FavoriteGroup(
                id = "a", name = "فیلم", movieIds = mutableListOf(2)
            ) else group
        }
        disk.writeGroups(shrunk, allowShrinkingIds = setOf("a"))
        assertEquals(
            listOf(2),
            disk.readGroups().first { it.id == "a" }.movieIds
        )
        // The other playlist's membership is untouched by that write.
        assertEquals(
            listOf(3),
            disk.readGroups().first { it.id == "b" }.seriesIds
        )

        // Bulk remove: the one dropping favourites write.
        disk.writeFavorites(
            disk.readFavorites().filterNot { it.id == 1 },
            allowDroppingKeys = setOf("movie:1")
        )
        assertEquals(
            listOf("movie:2", "series:3", "movie:4"),
            disk.readFavorites().map { favoriteItemKey(it) }
        )

        // Delete playlist: the one dropping groups write.
        disk.writeGroups(
            disk.readGroups().filterNot { it.id == "b" },
            allowDroppingIds = setOf("b")
        )
        assertEquals(listOf("default", "a"), disk.readGroups().map { it.id })
        assertTrue(disk.readGroups().none { it.id == "b" })
    }
}
