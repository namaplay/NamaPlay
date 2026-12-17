package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 67, item 1 — Jason: «این پرچم خرچنگی رو به پرچم شیر و
 * خورشید تغییر بده» (and anywhere else it appears). Iran is shown
 * with the bundled Lion and Sun flag image (CountryFlagLabel /
 * IranLionSunFlag), never the 🇮🇷 emoji and never the catalogue
 * server's flag image. These tests pin the detection every flag
 * site relies on, and that the emoji path can no longer produce
 * the Islamic Republic emblem for Iran.
 */
class IranFlagRound67Test {

    @Test
    fun iranDetectedInEveryReceivedForm() {
        // Catalogue Persian title (/api/country/all, id 35).
        assertTrue(CountryNames.isIranName("ایران"))
        assertTrue(CountryNames.isIranName(" ایران "))
        // iptv-org English group-title.
        assertTrue(CountryNames.isIranName("Iran"))
        assertTrue(CountryNames.isIranName("iran"))
        // CLDR long forms.
        assertTrue(CountryNames.isIranName("Iran (Islamic Republic of)"))
        assertTrue(CountryNames.isIranName("جمهوری اسلامی ایران"))
    }

    @Test
    fun otherCountriesAreNotIran() {
        assertFalse(CountryNames.isIranName("عراق"))
        assertFalse(CountryNames.isIranName("Iraq"))
        assertFalse(CountryNames.isIranName("آمریکا"))
        assertFalse(CountryNames.isIranName(""))
        // A name merely containing the word is a different country
        // entry and must keep its own flag.
        assertFalse(CountryNames.isIranName("ایرانشهر"))
    }

    @Test
    fun emojiPathNeverYieldsIranEmblem() {
        // The Lion and Sun is an image; the string path returns ""
        // so a missed call site shows the name, not 🇮🇷.
        assertEquals("", IptvRepository.flagFor("Iran"))
        assertEquals("", IptvRepository.flagFor("ایران"))
        // Other countries unchanged.
        assertEquals("🇮🇶", IptvRepository.flagFor("Iraq"))
        assertEquals("🇺🇸", IptvRepository.flagFor("United States"))
    }
}
