package com.namaplay.app.data.repository

import com.namaplay.app.components.extraCountriesSuffix
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.decodePlaybackCountries
import com.namaplay.app.data.model.encodePlaybackCountries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Round 69, items 3+4 — production country on cards and the flag
 * in the details header. The flag is derived from the catalogue
 * Persian title (title -> ISO -> regional-indicator emoji), because
 * the feed's flag image is blank for every series entry (round-21
 * census raw: 6,600/6,600 titles carry a country, 2,400/2,400
 * series flag images blank). Iran never gets an emoji — its flag is
 * the bundled Lion and Sun image. */
class CardCountryRound69Test {

    @Test fun `census country titles all resolve to an ISO code`() {
        // The 76 distinct country titles in the round-21 census raw
        // (6,600 titles), so every real card can show its flag.
        val censusTitles = listOf(
            "امریکا", "چین", "ژاپن", "هند", "کره جنوبی", "انگلستان",
            "ترکیه", "فرانسه", "اسپانیا", "آلمان", "کانادا", "تایلند",
            "هنگ کنگ", "ایتالیا", "استرالیا", "پاکستان", "مکزیک",
            "سوئد", "روسیه", "اندونزی", "دانمارک", "برزیل", "آرژانتین",
            "نروژ", "لهستان", "هلند", "فیلیپین", "تایوان", "بلژیک",
            "فنلاند", "مالزی", "آفریقای جنوبی", "کلمبیا", "ایرلند",
            "لبنان", "نیوزیلند", "رومانی", "مصر", "جمهوری چک",
            "اوکراین", "مجارستان", "سوئیس", "سوریه", "پرتغال", "شیلی",
            "عربستان", "اسلواکی", "یونان", "صربستان", "ایسند", "تونس",
            "لیتوانی", "ایران", "اتریش", "بنگلادش", "بلاروس",
            "قزاقستان", "ویتنام", "اردن", "کویت", "عراق", "بلغارستان",
            "کرواسی", "لتونی", "گرجستان", "نیجریه", "استونی",
            "دومینیکن", "سنگاپور", "تاجیکستان", "اسکاتلند", "قبرس",
            "نپال", "سنت کیتس و نویس", "ونزوئلا", "امارات"
        )
        for (title in censusTitles) {
            assertNotNull("no ISO code for $title", CountryNames.isoCodeFor(title))
        }
    }

    @Test fun `known titles map to the right flag`() {
        assertEquals("HU", CountryNames.isoCodeFor("مجارستان"))
        assertEquals("🇭🇺", CountryNames.flagEmojiFor("مجارستان"))
        assertEquals("US", CountryNames.isoCodeFor("امریکا"))
        assertEquals("🇺🇸", CountryNames.flagEmojiFor("امریکا"))
        assertEquals("GB", CountryNames.isoCodeFor("انگلستان"))
        assertEquals("KR", CountryNames.isoCodeFor("کره جنوبی"))
        assertEquals("HK", CountryNames.isoCodeFor("هنگ کنگ"))
        // API typo / subdivision still get their real flag.
        assertEquals("IS", CountryNames.isoCodeFor("ایسند"))
        assertEquals("GB", CountryNames.isoCodeFor("اسکاتلند"))
    }

    @Test fun `Iran gets no emoji - Lion and Sun image instead`() {
        assertEquals("IR", CountryNames.isoCodeFor("ایران"))
        assertNull(CountryNames.flagEmojiFor("ایران"))
        assertNull(CountryNames.flagEmojiForIso("IR"))
    }

    @Test fun `unknown titles get no invented flag`() {
        assertNull(CountryNames.isoCodeFor(""))
        assertNull(CountryNames.isoCodeFor("نامشخص"))
        assertNull(CountryNames.flagEmojiFor("نامشخص"))
        assertNull(CountryNames.flagEmojiForIso(null))
        assertNull(CountryNames.flagEmojiForIso("USA"))
        assertNull(CountryNames.flagEmojiForIso("U1"))
    }

    @Test fun `extra countries suffix localises digits`() {
        assertEquals("", extraCountriesSuffix(0, "fa"))
        assertEquals("", extraCountriesSuffix(1, "fa"))
        assertEquals(" +۱", extraCountriesSuffix(2, "fa"))
        assertEquals(" +۲", extraCountriesSuffix(3, "fa"))
        assertEquals(" +2", extraCountriesSuffix(3, "en"))
    }

    @Test fun `playback country codec round-trips`() {
        val countries = listOf(
            Country(35, "ایران", ""),
            Country(9, "مجارستان", "https://example.invalid/hu.png")
        )
        assertEquals(
            countries,
            decodePlaybackCountries(encodePlaybackCountries(countries))
        )
        assertEquals(emptyList<Country>(), decodePlaybackCountries(null))
        assertEquals(emptyList<Country>(), decodePlaybackCountries(""))
        // Malformed lines are skipped, never crash playback.
        assertEquals(
            listOf(Country(9, "مجارستان", "")),
            decodePlaybackCountries("garbage\n9\tمجارستان\t\n\t\t")
        )
    }
}
