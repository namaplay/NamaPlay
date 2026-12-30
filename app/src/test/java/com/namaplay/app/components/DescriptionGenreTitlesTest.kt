package com.namaplay.app.components

import org.junit.Assert.assertEquals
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
}
