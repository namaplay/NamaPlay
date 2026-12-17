package com.namaplay.app.data.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 46 — Favourites playlist reordering.
 *
 * «همه» (the default group) is pinned first and immovable; other
 * playlists reorder by long-press drag on phone / move-earlier-later on
 * TV. Order is the favorite_groups.json list order, so these tests pin
 * the pure rules behind persistence: normalize (pin default), move
 * (clamped to the non-default range), upsert (rename/member updates keep
 * position instead of jumping to the end), the JSON round-trip that
 * carries order across restarts, and the backup merge (imported order
 * wins, local-only playlists kept, member union, no second «همه»).
 */
class PlaylistOrderRound46Test {

    private fun group(
        id: String,
        name: String = id,
        isDefault: Boolean = false,
        movies: List<Int> = emptyList(),
        series: List<Int> = emptyList()
    ) = FavoriteGroup(
        id = id,
        name = name,
        isDefault = isDefault,
        movieIds = movies.toMutableList(),
        seriesIds = series.toMutableList()
    )

    private val all = group("default", "Favorites", isDefault = true)
    private val a = group("a", "اکشن")
    private val b = group("b", "کمدی")
    private val c = group("c", "درام")
    private val d = group("d", "ترسناک")

    private fun ids(groups: List<FavoriteGroup>) = groups.map { it.id }

    // ---- normalize: default pinned first ----

    @Test
    fun normalizePinsDefaultFirstPreservingRestOrder() {
        val normalized = FavoriteGroupOrder.normalize(listOf(b, all, c, a))
        assertEquals(listOf("default", "b", "c", "a"), ids(normalized))
        assertTrue(normalized.first().isDefault)
    }

    @Test
    fun normalizeInsertsDefaultWhenMissing() {
        val normalized = FavoriteGroupOrder.normalize(listOf(a, b))
        assertEquals(listOf("default", "a", "b"), ids(normalized))
        assertTrue(normalized.first().isDefault)
        assertEquals(listOf("default"), ids(FavoriteGroupOrder.normalize(emptyList())))
    }

    @Test
    fun normalizeWithoutEnsureDefaultDoesNotInventOne() {
        val normalized = FavoriteGroupOrder.normalize(listOf(b, a), ensureDefault = false)
        assertEquals(listOf("b", "a"), ids(normalized))
        assertTrue(normalized.none { it.isDefault })
    }

    @Test
    fun normalizeDemotesExtraDefaultsAndPromotesDefaultId() {
        val secondDefault = group("other", "Favorites", isDefault = true)
        val normalized = FavoriteGroupOrder.normalize(listOf(secondDefault, all, a))
        // First default in the list wins the pin; the other becomes a
        // normal (renamable/deletable) playlist, never a second «همه».
        assertEquals(listOf("other", "default", "a"), ids(normalized))
        assertEquals(1, normalized.count { it.isDefault })

        val demoted = group("default", "Favorites", isDefault = false)
        val promoted = FavoriteGroupOrder.normalize(listOf(a, demoted, b))
        assertEquals(listOf("default", "a", "b"), ids(promoted))
        assertTrue(promoted.first().isDefault)
    }

    @Test
    fun normalizeCollapsesDuplicateIdsToFirst() {
        val normalized = FavoriteGroupOrder.normalize(
            listOf(all, a, group("a", "تکراری"), b)
        )
        assertEquals(listOf("default", "a", "b"), ids(normalized))
        assertEquals("اکشن", normalized[1].name)
    }

    // ---- move: default immovable, target clamped ----

    @Test
    fun moveReordersWithinNonDefaultRange() {
        val groups = listOf(all, a, b, c, d)
        assertEquals(
            listOf("default", "c", "a", "b", "d"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 3, toIndex = 1))
        )
        assertEquals(
            listOf("default", "b", "c", "d", "a"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 1, toIndex = 4))
        )
        assertEquals(
            listOf("default", "a", "c", "b", "d"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 2, toIndex = 3))
        )
    }

    @Test
    fun moveCannotMoveDefaultOrCrossIt() {
        val groups = listOf(all, a, b, c)
        // Dragging «همه» itself: no-op.
        assertEquals(ids(groups), ids(FavoriteGroupOrder.move(groups, 0, 2)))
        // Dragging another playlist in front of «همه»: clamped to index 1.
        assertEquals(
            listOf("default", "c", "a", "b"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 3, toIndex = 0))
        )
        assertEquals(
            listOf("default", "c", "a", "b"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 3, toIndex = -5))
        )
    }

    @Test
    fun moveClampsPastTheEndAndIgnoresBadIndices() {
        val groups = listOf(all, a, b, c)
        assertEquals(
            listOf("default", "b", "c", "a"),
            ids(FavoriteGroupOrder.move(groups, fromIndex = 1, toIndex = 99))
        )
        assertEquals(ids(groups), ids(FavoriteGroupOrder.move(groups, 7, 1)))
        assertEquals(ids(groups), ids(FavoriteGroupOrder.move(groups, -1, 1)))
        assertEquals(ids(groups), ids(FavoriteGroupOrder.move(groups, 2, 2)))
        // Only «همه» + one playlist: nowhere to move.
        assertEquals(
            listOf("default", "a"),
            ids(FavoriteGroupOrder.move(listOf(all, a), 1, 5))
        )
    }

    @Test
    fun stepwiseDragSwapsReachAnyOrder() {
        // The phone drag swaps one neighbour at a time; a full drag of
        // the last chip to the front is a chain of adjacent moves.
        var groups = listOf(all, a, b, c, d)
        groups = FavoriteGroupOrder.move(groups, 4, 3)
        groups = FavoriteGroupOrder.move(groups, 3, 2)
        groups = FavoriteGroupOrder.move(groups, 2, 1)
        assertEquals(listOf("default", "d", "a", "b", "c"), ids(groups))
    }

    // ---- upsert: save/update preserves position ----

    @Test
    fun upsertRenameKeepsPosition() {
        val groups = listOf(all, a, b, c)
        val renamed = FavoriteGroupOrder.upsert(groups, group("b", "کمدی جدید"))
        assertEquals(listOf("default", "a", "b", "c"), ids(renamed))
        assertEquals("کمدی جدید", renamed[2].name)
    }

    @Test
    fun upsertMemberUpdateKeepsPosition() {
        val groups = listOf(all, a, b, c)
        val updated = FavoriteGroupOrder.upsert(
            groups, group("a", "اکشن", movies = listOf(10, 11), series = listOf(20))
        )
        assertEquals(listOf("default", "a", "b", "c"), ids(updated))
        assertEquals(listOf(10, 11), updated[1].movieIds)
        assertEquals(listOf(20), updated[1].seriesIds)
    }

    @Test
    fun upsertNewPlaylistAppendsAtEnd() {
        val groups = listOf(all, c, a)
        val updated = FavoriteGroupOrder.upsert(groups, b)
        assertEquals(listOf("default", "c", "a", "b"), ids(updated))
    }

    @Test
    fun upsertCannotCreateSecondDefault() {
        val groups = listOf(all, a, b)
        val intruder = group("zzz", "Favorites", isDefault = true)
        val updated = FavoriteGroupOrder.upsert(groups, intruder)
        assertEquals(listOf("default", "a", "b", "zzz"), ids(updated))
        assertEquals(1, updated.count { it.isDefault })
        assertFalse(updated.last().isDefault)
    }

    // ---- persistence shape: JSON list order round-trips ----

    @Test
    fun orderSurvivesJsonRoundTrip() {
        // favorite_groups.json is exactly this encode/decode; a restart
        // (and the backup export) must see the dragged order unchanged.
        val arranged = FavoriteGroupOrder.move(listOf(all, a, b, c), 3, 1)
        val json = Json.encodeToString(arranged)
        val decoded = FavoriteGroupOrder.normalize(
            Json.decodeFromString<List<FavoriteGroup>>(json)
        )
        assertEquals(listOf("default", "c", "a", "b"), ids(decoded))
    }

    @Test
    fun legacyFileWithDefaultNotFirstLoadsPinned() {
        // Files written before round 46 could hold the default anywhere
        // (every rename appended the group at the end).
        val legacy = Json.encodeToString(listOf(a, b, all, c))
        val loaded = FavoriteGroupOrder.normalize(
            Json.decodeFromString<List<FavoriteGroup>>(legacy)
        )
        assertEquals(listOf("default", "a", "b", "c"), ids(loaded))
    }

    // ---- backup merge ----

    @Test
    fun backupMergeOnFreshInstallRestoresOrder() {
        // Fresh install: only the synthesized default exists locally.
        val imported = listOf(all, c, a, b)
        val result = FavoriteGroupOrder.mergeForBackup(listOf(all), imported)
        assertEquals(listOf("default", "c", "a", "b"), ids(result.groups))
        assertEquals(3, result.added)
    }

    @Test
    fun backupMergeOnExistingInstallImportedOrderWins() {
        // Same playlists, different local order: the backup's order wins
        // (this is the round-trip that group-by-group saving broke).
        val existing = listOf(all, a, b, c)
        val imported = listOf(all, c, a, b)
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        assertEquals(listOf("default", "c", "a", "b"), ids(result.groups))
        assertEquals(0, result.added)
    }

    @Test
    fun backupMergeKeepsLocalOnlyPlaylistsAfterImported() {
        val existing = listOf(all, a, d, b)
        val imported = listOf(all, b, a)
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        // Imported order first, local-only «ترسناک» kept (never deleted).
        assertEquals(listOf("default", "b", "a", "d"), ids(result.groups))
        assertEquals(0, result.added)
    }

    @Test
    fun backupMergeUnionsMembersAndKeepsLocalName() {
        val existing = listOf(
            all,
            group("a", "نام محلی", movies = listOf(1, 2), series = listOf(7))
        )
        val imported = listOf(
            all,
            group("a", "نام پشتیبان", movies = listOf(2, 3), series = listOf(8, 7))
        )
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        val merged = result.groups.first { it.id == "a" }
        assertEquals("نام محلی", merged.name)
        assertEquals(listOf(1, 2, 3), merged.movieIds)
        assertEquals(listOf(7, 8), merged.seriesIds)
    }

    @Test
    fun backupMergeCountsOnlyGenuinelyNewPlaylists() {
        val existing = listOf(all, a)
        val imported = listOf(all, b, a, c)
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        assertEquals(listOf("default", "b", "a", "c"), ids(result.groups))
        assertEquals(2, result.added)
    }

    @Test
    fun backupWithoutDefaultKeepsLocalDefaultPinned() {
        val existing = listOf(all, a, b)
        val imported = listOf(b, a)
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        assertEquals(listOf("default", "b", "a"), ids(result.groups))
        assertEquals(0, result.added)
    }

    @Test
    fun backupDefaultWithDifferentIdMatchesLocalDefault() {
        val foreignDefault = group("some-other-id", "Favorites", isDefault = true,
            movies = listOf(42))
        val existing = listOf(all, a)
        val imported = listOf(foreignDefault, a)
        val result = FavoriteGroupOrder.mergeForBackup(existing, imported)
        // Still exactly one «همه» — the local one, members unioned.
        assertEquals(listOf("default", "a"), ids(result.groups))
        assertEquals(1, result.groups.count { it.isDefault })
        assertEquals(listOf(42), result.groups.first().movieIds)
        assertEquals(0, result.added)
    }

    @Test
    fun backupExportImportRoundTripPreservesDraggedOrder() {
        // Arrange on device 1, export (JSON), import on device 2 which
        // already has the same playlists in creation order.
        val arranged = FavoriteGroupOrder.move(listOf(all, a, b, c, d), 4, 1)
        val exported = Json.decodeFromString<List<FavoriteGroup>>(
            Json.encodeToString(arranged)
        )
        val device2 = listOf(all, a, b, c, d)
        val restored = FavoriteGroupOrder.mergeForBackup(device2, exported)
        assertEquals(ids(arranged), ids(restored.groups))
        assertEquals(0, restored.added)
    }
}
