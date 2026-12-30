package com.namaplay.app.components

import org.junit.Assert.assertEquals
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.utils.SimilarTitlesRanking
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionGenreTitlesTest {

    @Test
    fun gameNightTopicGenresCollected() {
        // Game Night: genres exist only as «موضوع» in the
        // description (hidden in the card, kept in copy);
        // the chips above the plot summary collect them.
        val description = """
            نام اصلی: Game Night 2018
            نام پارسی: شب بازی
            موضوع: اکشن، کمدی، جنایی
            خلاصه داستان: گروهی از دوستان برای شب بازی دور هم جمع می شوند.
        """.trimIndent()
        assertEquals(
            listOf("اکشن", "کمدی", "جنایی"),
            descriptionGenreTitles(description)
        )
    }

    @Test
    fun genreLabelVariantsAndSeparators() {
        val description = """
            نام پارسی: تست
            ژانر فیلم: درام | هیجان انگیز / معمایی
            ژانر: درام، انیمیشن و انیمه
        """.trimIndent()
        assertEquals(
            listOf("درام", "هیجان انگیز", "معمایی", "انیمیشن و انیمه"),
            descriptionGenreTitles(description)
        )
    }

    @Test
    fun noGenreFieldNoTitles() {
        assertEquals(
            emptyList<String>(),
            descriptionGenreTitles("نام پارسی: تست\nزبان: انگلیسی")
        )
        assertEquals(emptyList<String>(), descriptionGenreTitles(""))
    }

    @Test
    fun proseTopicIsNotAGenre() {
        val description =
            "موضوع: داستان مردی که در شهری غریب به دنبال گذشته خود می گردد و رازی قدیمی را کشف می کند"
        assertEquals(
            emptyList<String>(),
            descriptionGenreTitles(description)
        )
    }

    @Test
    fun descriptionGenresResolveToCatalogueIds() {
        // Game Night: API genres empty, description موضوع
        // resolves against the catalogue genre list
        // (Persian, ZWNJ variant and English spellings).
        val catalogue = listOf(
            Genre(1, "اکشن"), Genre(3, "کمدی"),
            Genre(8, "جنایی"), Genre(2, "درام"),
            Genre(37, "چینی ژاپنی")
        )
        assertEquals(
            listOf(1, 3, 8),
            GenreTranslations.resolveGenres(
                listOf("اکشن", "کمدی", "Crime", "ناشناخته"),
                catalogue
            ).map { it.id }
        )
        assertEquals(
            emptyList<Genre>(),
            GenreTranslations.resolveGenres(
                listOf("چینی ژاپنی"), catalogue
            )
        )
    }

    @Test
    fun resolvedGenresLetSimilarTitlesShow() {
        // With no API genres the relevance gate dropped
        // every unfiltered candidate; resolved description
        // genres restore the shared-genre signal.
        val source = Movie(
            id = 1, title = "Game Night", type = "movie",
            year = 2018, imdb = 6.9,
            description = "موضوع: اکشن، کمدی، جنایی",
            genres = listOf(
                Genre(1, "اکشن"), Genre(3, "کمدی"),
                Genre(8, "جنایی")
            )
        )
        val candidate = Movie(
            id = 2, title = "Tag", type = "movie",
            year = 2018, imdb = 6.5,
            genres = listOf(Genre(3, "کمدی"), Genre(1, "اکشن"))
        )
        val ranked = SimilarTitlesRanking.rankSimilarMoviesSafely(
            source, listOf(candidate)
        )
        assertTrue(ranked.map { it.id } == listOf(2))
    }
}
