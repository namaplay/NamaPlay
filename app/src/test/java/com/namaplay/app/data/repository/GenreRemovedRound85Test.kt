package com.namaplay.app.data.repository

import com.namaplay.app.components.genreIconForTitle
import com.namaplay.app.data.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 85, item 1 — «چینی ژاپنی» (genre id 37) removed from
 * the UI entirely at Jason's explicit request: no details chip,
 * no picker row, no icon, no display-table entry, and stale
 * selections drop it gracefully. «چینی» (57) and «ژاپنی» (58)
 * stay exactly as before (details chips, translations, icons);
 * the API data itself is untouched.
 */
class GenreRemovedRound85Test {

    private val removed = Genre(37, "چینی ژاپنی")

    @Test
    fun removedGenreIsHiddenByIdAndByTitle() {
        assertTrue(GenreTranslations.isHiddenGenreId(37))
        assertTrue(GenreTranslations.isHiddenGenre(removed))
        // Title match guards against an API renumbering, and is
        // ZWNJ/spacing tolerant like every other genre lookup.
        assertTrue(
            GenreTranslations.isHiddenGenre(Genre(999, "چینی ژاپنی"))
        )
        assertTrue(
            GenreTranslations.isHiddenGenre(Genre(999, "چینی‌ژاپنی"))
        )
        assertFalse(GenreTranslations.isHiddenGenreId(57))
        assertFalse(GenreTranslations.isHiddenGenreId(58))
    }

    @Test
    fun noDetailsChipAndNoPickerRow() {
        assertFalse(GenreTranslations.isGenreChip(removed))
        assertFalse(GenreTranslations.isDisplayGenre(37))
        // Neighbours keep chipping exactly as round 22 restored.
        assertTrue(
            GenreTranslations.isGenreChip(Genre(57, "چینی"))
        )
        assertTrue(
            GenreTranslations.isGenreChip(Genre(58, "ژاپنی"))
        )
        assertTrue(
            GenreTranslations.isGenreChip(Genre(1, "اکشن"))
        )
        assertTrue(GenreTranslations.isDisplayGenre(1))
    }

    @Test
    fun staleSelectionsDropItGracefully() {
        assertEquals(
            setOf(1, 57),
            GenreTranslations.sanitizeGenreIds(setOf(1, 37, 57))
        )
        assertEquals(
            emptySet<Int>(),
            GenreTranslations.sanitizeGenreIds(setOf(37))
        )
        // Untouched selections pass through unchanged.
        val clean = setOf(1, 57, 58)
        assertEquals(clean, GenreTranslations.sanitizeGenreIds(clean))
        assertEquals(
            emptySet<Int>(),
            GenreTranslations.sanitizeGenreIds(emptySet())
        )
    }

    @Test
    fun displayTableAndIconEntriesAreGone() {
        // No fa->en entry: translation falls back to the original
        // title (the surface that would show it is filtered out
        // before display, so this is never rendered).
        assertEquals(
            "چینی ژاپنی",
            GenreTranslations.translateGenre("چینی ژاپنی")
        )
        assertNull(genreIconForTitle("چینی ژاپنی"))
        // «چینی» / «ژاپنی» keep their entries and icons.
        assertEquals(
            "Chinese", GenreTranslations.translateGenre("چینی")
        )
        assertEquals(
            "Japanese", GenreTranslations.translateGenre("ژاپنی")
        )
        assertEquals(
            "چینی", GenreTranslations.displayGenre("چینی", "fa")
        )
        assertNotNull(genreIconForTitle("چینی"))
        assertNotNull(genreIconForTitle("ژاپنی"))
    }
}
