package com.namaplay.app.data.repository

import com.namaplay.app.data.model.LanguageFilterValues
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 81, item 6 — spelling/punctuation census (fa + en).
 *
 * The strings.xml corrections are pinned by the census itself; the
 * display-table corrections are pinned here. API titles/values stay
 * the match keys everywhere — only what the user reads is corrected:
 *  - genre FA display overrides for the API titles with spacing /
 *    wording errors (keys untouched, EN translation unchanged, the
 *    corrected wording works as a translation alias);
 *  - country canonical spellings («ایسند» -> «ایسلند»,
 *    «هنگ کنگ» -> «هنگ‌کنگ») with ISO lookup by the API title intact;
 *  - language picker FA display («کره ای» -> «کره‌ای») with the
 *    match value untouched.
 */
class SpellingCensusRound81Test {

    @Test
    fun genreFaDisplayIsCorrected() {
        val cases = mapOf(
            "زندگی نامه" to "زندگی‌نامه",
            "علمی تخیلی" to "علمی‌تخیلی",
            "هیجان انگیز" to "هیجان‌انگیز",
            "رئالیتی شو" to "رئالیتی‌شو",
            "کره ای" to "کره‌ای",
            "زیر نویس انگلیسی" to "زیرنویس انگلیسی",
            "سریال های برتر" to "سریال‌های برتر",
            "سریال های بروز شده" to "سریال‌های به‌روز شده",
            // Digits localise to Persian in FA display (round 13).
            "بهترین ها در 5 ماه گذشته" to "بهترین‌ها در ۵ ماه گذشته",
            "بیشترین دانلود ها" to "بیشترین دانلودها",
            "محبوب ترین ها" to "محبوب‌ترین‌ها",
            "آخر الزمانی" to "آخرالزمانی"
        )
        for ((apiTitle, shown) in cases) {
            assertEquals(shown, GenreTranslations.displayGenre(apiTitle, "fa"))
        }
    }

    @Test
    fun genreEnglishAndAliasesAreUnchanged() {
        assertEquals("Biography", GenreTranslations.displayGenre("زندگی نامه", "en"))
        assertEquals("Sci-Fi", GenreTranslations.displayGenre("علمی تخیلی", "en"))
        assertEquals("Updated Series", GenreTranslations.displayGenre("سریال های بروز شده", "en"))
        // The corrected Persian wording translates as an alias.
        assertEquals("Biography", GenreTranslations.translateGenre("زندگی‌نامه"))
        assertEquals("Top Series", GenreTranslations.translateGenre("سریال‌های برتر"))
        // Untouched genres still show as before.
        assertEquals("اکشن", GenreTranslations.displayGenre("اکشن", "fa"))
        assertEquals("تازه‌های منتخب", GenreTranslations.displayGenre("تازه های باحال", "fa"))
    }

    @Test
    fun countryFaDisplayIsCanonicalised() {
        assertEquals("ایسلند", CountryNames.displayCountry("ایسند", "fa"))
        assertEquals("هنگ‌کنگ", CountryNames.displayCountry("هنگ کنگ", "fa"))
        assertEquals("آمریکا", CountryNames.displayCountry("امریکا", "fa"))
        // EN display and ISO lookup by the API title are untouched.
        assertEquals("Iceland", CountryNames.displayCountry("ایسند", "en"))
        assertEquals("Hong Kong", CountryNames.displayCountry("هنگ کنگ", "en"))
        assertEquals("IS", CountryNames.isoCodeFor("ایسند"))
        assertEquals("HK", CountryNames.isoCodeFor("هنگ کنگ"))
    }

    @Test
    fun languageFaDisplayIsCorrected() {
        assertEquals("کره‌ای", LanguageFilterValues.displayName("کره ای", "fa"))
        assertEquals("Korean", LanguageFilterValues.displayName("کره ای", "en"))
        assertEquals("انگلیسی", LanguageFilterValues.displayName("انگلیسی", "fa"))
        // The match value itself is unchanged.
        assertEquals(true, LanguageFilterValues.all.contains("کره ای"))
    }
}
