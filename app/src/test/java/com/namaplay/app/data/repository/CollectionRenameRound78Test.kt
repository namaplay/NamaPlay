package com.namaplay.app.data.repository

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberNew
import com.namaplay.app.components.genreIconForTitle
import com.namaplay.app.data.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 78, item 5 — collection id 16 renamed for display:
 * «تازه های باحال» (the API title, untouched) now shows as
 * «تازه‌های منتخب» in Persian and "Fresh Picks" in English,
 * everywhere displayGenre is used (Collections filter, active
 * chips, details chips, genre-results header). The new wording is
 * also an alias for translation/icon lookup, so search finds the
 * collection under its old name, new Persian name or English name.
 */
class CollectionRenameRound78Test {

    private val apiTitle = "تازه های باحال"

    @Test
    fun persianDisplayIsTheNewName() {
        assertEquals("تازه‌های منتخب", GenreTranslations.displayGenre(apiTitle, "fa"))
        // ZWNJ/spacing variants of the API title rename too.
        assertEquals(
            "تازه‌های منتخب",
            GenreTranslations.displayGenre("تازه‌های باحال", "fa")
        )
        assertEquals(
            "تازه‌های منتخب",
            GenreTranslations.displayGenre(Genre(16, apiTitle), "fa")
        )
    }

    @Test
    fun englishDisplayIsFreshPicks() {
        assertEquals("Fresh Picks", GenreTranslations.displayGenre(apiTitle, "en"))
        assertEquals("Fresh Picks", GenreTranslations.translateGenre(apiTitle))
        // The new Persian wording translates as an alias (search).
        assertEquals(
            "Fresh Picks",
            GenreTranslations.translateGenre("تازه‌های منتخب")
        )
    }

    @Test
    fun iconResolvesUnderOldAndNewNames() {
        assertEquals(Icons.Default.FiberNew, genreIconForTitle(apiTitle))
        assertEquals(Icons.Default.FiberNew, genreIconForTitle("تازه‌های منتخب"))
    }

    @Test
    fun otherGenresAreUnchanged() {
        assertEquals("اکشن", GenreTranslations.displayGenre("اکشن", "fa"))
        assertEquals("Action", GenreTranslations.displayGenre("اکشن", "en"))
        assertEquals(
            "انیمیشن و انیمه",
            GenreTranslations.displayGenre("انیمیشن + انیمه", "fa")
        )
    }
}
