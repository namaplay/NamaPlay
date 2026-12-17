package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 60, item 4 — playlists sometimes showed «۰» and disappeared.
 *
 * The display half was an unloaded empty list rendered before the
 * first load. The data-loss half: every playlist write is a
 * read-modify-write of favorite_groups.json, so a transient
 * empty/default-only read persisted back would erase all user
 * playlists. [FavoriteGroupOrder.preserveMissing] is the pure guard
 * StorageUtils applies to every write: on-disk playlists missing
 * from the incoming list survive, except an explicit delete.
 */
class PlaylistPreserveRound60Test {

    private fun group(id: String, isDefault: Boolean = false) = FavoriteGroup(
        id = id, name = id, isDefault = isDefault
    )

    private val all = group("default", isDefault = true)
    private val a = group("a")
    private val b = group("b")

    private fun ids(groups: List<FavoriteGroup>) = groups.map { it.id }

    @Test
    fun emptyIncomingNeverWipesOnDiskPlaylists() {
        assertEquals(
            listOf("default", "a", "b"),
            ids(FavoriteGroupOrder.preserveMissing(listOf(all, a, b), emptyList()))
        )
    }

    @Test
    fun defaultOnlyIncomingNeverWipesOnDiskPlaylists() {
        assertEquals(
            listOf("default", "a", "b"),
            ids(FavoriteGroupOrder.preserveMissing(listOf(all, a, b), listOf(all)))
        )
    }

    @Test
    fun explicitDeleteDropsOnlyThatPlaylist() {
        assertEquals(
            listOf("default", "b"),
            ids(
                FavoriteGroupOrder.preserveMissing(
                    existing = listOf(all, a, b),
                    incoming = listOf(all, b),
                    allowDroppingIds = setOf("a")
                )
            )
        )
    }

    @Test
    fun normalReorderAndRenamePassThroughUnchanged() {
        val renamedB = b.copy(name = "کمدی")
        assertEquals(
            listOf("default", "b", "a"),
            ids(
                FavoriteGroupOrder.preserveMissing(
                    existing = listOf(all, a, b),
                    incoming = listOf(all, renamedB, a)
                )
            )
        )
    }

    @Test
    fun newPlaylistAppendsAndMissingOnesArePreservedAfterIt() {
        val c = group("c")
        assertEquals(
            listOf("default", "c", "a", "b"),
            ids(
                FavoriteGroupOrder.preserveMissing(
                    existing = listOf(all, a, b),
                    incoming = listOf(all, c)
                )
            )
        )
    }
}
