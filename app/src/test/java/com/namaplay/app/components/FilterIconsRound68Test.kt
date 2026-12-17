package com.namaplay.app.components

import com.namaplay.app.data.model.ContentTypeFilter
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.DurationFilter
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.LanguageFilterValues
import com.namaplay.app.data.model.QualityFilter
import com.namaplay.app.data.model.SeriesStatusFilter
import com.namaplay.app.data.model.StreamingPlatforms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 68 — filter icons / flags / network logos + Iran first.
 *
 * Mapping completeness: every genre, collection, status, sort,
 * quality, duration, content-type, language and network the
 * filters offer resolves to a real visual (Material icon, flag or
 * the network's own bundled logo). Iran is first in the country
 * filter with the rest of the order unchanged, and the Persian
 * language row never resolves to the 🇮🇷 emoji.
 */
class FilterIconsRound68Test {

    /** The 25 real genres in the All Genres picker (API titles). */
    private val realGenres = listOf(
        "اکشن", "انیمیشن + انیمه", "ترسناک", "جنگی", "خانوادگی",
        "ماجراجویی", "کمدی", "جنایی", "معمایی", "درام", "زندگی نامه",
        "ورزشی", "علمی تخیلی", "فانتزی", "هیجان انگیز", "کلاسیک",
        "تاریخی", "وسترن", "موزیک", "عاشقانه", "مستند", "رئالیتی شو",
        "آخر الزمانی", "پخش زنده", "صوتی"
    )

    /** The 17 Collections entries (COLLECTION_GENRE_IDS titles). */
    private val collections = listOf(
        "250 برتر تاریخ", "محبوب ترین ها", "پیشنهاد سردبیر",
        "سریال های برتر", "سریال های بروز شده", "تازه های باحال",
        "بهترین ها در 5 ماه گذشته", "بیشترین دانلود ها",
        "پیشنهادی هفته", "مسابقات ورزشی",
        "اسکار 2021", "اسکار 2023", "اسکار 2024", "اسکار 2025",
        "اسکار 2026", "گلدن گلوب 2024", "گلدن گلوب 2025"
    )

    @Test
    fun everyRealGenreHasAnIcon() {
        assertEquals(25, realGenres.size)
        for (title in realGenres) {
            assertNotNull("no icon for genre $title", genreIconForTitle(title))
        }
    }

    @Test
    fun everyCollectionHasAnIcon() {
        assertEquals(17, collections.size)
        assertEquals(17, COLLECTION_GENRE_IDS.size)
        for (title in collections) {
            assertNotNull("no icon for collection $title", genreIconForTitle(title))
        }
        // Future award years / list sizes are covered by pattern.
        assertNotNull(genreIconForTitle("اسکار 2027"))
        assertNotNull(genreIconForTitle("گلدن گلوب 2026"))
        assertNotNull(genreIconForTitle("100 برتر تاریخ"))
        assertNotNull(genreIconForTitle("بهترین ها در 12 ماه گذشته"))
        // ZWNJ spelling variants resolve the same.
        assertNotNull(genreIconForTitle("سریال‌های برتر"))
        assertNotNull(genreIconForTitle("انیمیشن و انیمه"))
    }

    @Test
    fun unknownGenreFallsBackToGenericIcon() {
        assertNull(genreIconForTitle("ژانر ناموجود"))
        assertTrue(genreLeading("ژانر ناموجود") is FilterLeading.Icon)
    }

    @Test
    fun everyStatusSortQualityDurationContentTypeHasAnIcon() {
        for (status in SeriesStatusFilter.values()) assertNotNull(statusIcon(status))
        for (sort in FilterType.values()) assertNotNull(sortIcon(sort))
        for (quality in QualityFilter.values()) assertNotNull(qualityIcon(quality))
        for (duration in DurationFilter.values()) assertNotNull(durationIcon(duration))
        for (type in ContentTypeFilter.values()) assertNotNull(contentTypeIcon(type))
        // Distinct icons within status and sort (no accidental dupes).
        assertEquals(
            SeriesStatusFilter.values().size,
            SeriesStatusFilter.values().map { statusIcon(it) }.toSet().size
        )
        assertEquals(
            FilterType.values().size,
            FilterType.values().map { sortIcon(it) }.toSet().size
        )
    }

    @Test
    fun everyNetworkHasItsOwnBundledLogo() {
        assertEquals(40, StreamingPlatforms.all.size)
        assertEquals(
            StreamingPlatforms.all.map { it.id }.toSet(),
            NETWORK_LOGO_DRAWABLES.keys
        )
        // Distinct drawable per network (no shared placeholder).
        assertEquals(40, NETWORK_LOGO_DRAWABLES.values.toSet().size)
        // Monogram fallback derivation stays sane for future networks.
        assertEquals("AP", StreamingPlatforms.platform("amazon-prime-video")!!.monogram)
        assertEquals("N", StreamingPlatforms.platform("netflix")!!.monogram)
        assertEquals("T", StreamingPlatforms.platform("tvn")!!.monogram)
    }

    @Test
    fun everyLanguageHasAFlagAndPersianIsLionAndSun() {
        assertEquals(32, LanguageFilterValues.all.size)
        for (language in LanguageFilterValues.all) {
            val leading = languageLeading(language)
            if (language == "فارسی") {
                // Never the 🇮🇷 emoji: the bundled Lion and Sun image.
                assertEquals(FilterLeading.IranFlag, leading)
            } else {
                assertTrue(
                    "no flag for language $language",
                    leading is FilterLeading.FlagEmoji
                )
            }
        }
    }

    @Test
    fun iranIsFirstAndRestOfCountryOrderUnchanged() {
        val countries = listOf(
            Country(1, "آذربایجان", "az.png"),
            Country(2, "آمریکا", "us.png"),
            Country(35, "ایران", "ir.png"),
            Country(3, "ترکیه", "tr.png")
        )
        assertEquals(
            listOf(35, 1, 2, 3),
            iranFirstCountries(countries).map { it.id }
        )
        // Iran recognised by title even without the catalogue id.
        val byTitle = listOf(
            Country(1, "آذربایجان", ""), Country(99, "ایران", "")
        )
        assertEquals(listOf(99, 1), iranFirstCountries(byTitle).map { it.id })
        // No Iran in the list: order untouched.
        val noIran = countries.filter { it.id != 35 }
        assertEquals(noIran, iranFirstCountries(noIran))
        assertEquals(emptyList<Country>(), iranFirstCountries(emptyList()))
    }
}
