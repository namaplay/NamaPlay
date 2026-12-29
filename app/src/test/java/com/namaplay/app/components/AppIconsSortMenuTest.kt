package com.namaplay.app.components

import com.namaplay.app.data.model.FavoritesSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Round 69 — menu / heading / tab icons (Worker A).
 *
 * Mapping completeness for the new shared mappings in AppIcons:
 * every favourites sort resolves to a distinct icon, the move
 * earlier/later pair is distinct, and details genre chips reuse
 * the round-68 mapping for genres, collections and the
 * country/language rows (unknown titles still resolve, to the
 * generic icon — never null, never a wrong specific icon).
 */
class AppIconsSortMenuTest {

    @Test
    fun everyFavoritesSortHasADistinctIcon() {
        val icons = FavoritesSort.values().map { favoritesSortIcon(it) }
        assertEquals(FavoritesSort.values().size, icons.toSet().size)
        icons.forEach { assertNotNull(it) }
    }

    @Test
    fun moveEarlierAndLaterIconsAreDistinct() {
        assertNotEquals(MoveEarlierIcon, MoveLaterIcon)
    }

    @Test
    fun genreChipsReuseGenreCollectionMapping() {
        // Real genre, collection, award year and country/language
        // row titles all resolve to their round-68 icon.
        for (title in listOf(
            "اکشن", "کمدی", "250 برتر تاریخ", "اسکار 2026",
            "گلدن گلوب 2025", "مسابقات ورزشی", "کره ای", "صوتی"
        )) {
            assertEquals(
                "chip icon differs from filter icon for $title",
                genreIconForTitle(title), genreChipIcon(title)
            )
        }
        // Unknown future title: generic fallback, still non-null.
        assertNotNull(genreChipIcon("ژانر ناموجود"))
    }
}
