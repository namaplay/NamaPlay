package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 40: FA country display canonicalises the API's plain-ا
 * spelling "امریکا" to standard "آمریکا" everywhere a country name
 * is shown; EN translations are untouched.
 */
class CountryNamesRound40Test {

    @Test
    fun faDisplayCountry_canonicalisesAmerika() {
        assertEquals("آمریکا", CountryNames.displayCountry("امریکا", "fa"))
        assertEquals("آمریکا", CountryNames.displayCountry("آمریکا", "fa"))
        assertEquals("ژاپن", CountryNames.displayCountry("ژاپن", "fa"))
        assertEquals("ایالات متحده امریکا", CountryNames.displayCountry("ایالات متحده امریکا", "fa"))
    }

    @Test
    fun faDisplayCountryList_canonicalisesPerToken() {
        assertEquals(
            "آمریکا، انگلستان",
            CountryNames.displayCountryList("امریکا، انگلستان", "fa")
        )
        assertEquals(
            "آمریکا و انگلستان",
            CountryNames.displayCountryList("امریکا و انگلستان", "fa")
        )
        assertEquals("آمریکا", CountryNames.displayCountryList("امریکا", "fa"))
        assertEquals("ژاپن، آلمان", CountryNames.displayCountryList("ژاپن، آلمان", "fa"))
    }

    @Test
    fun enDisplayCountry_untouched() {
        assertEquals("United States", CountryNames.displayCountry("امریکا", "en"))
        assertEquals("United States", CountryNames.displayCountry("آمریکا", "en"))
        assertEquals("Japan", CountryNames.displayCountry("ژاپن", "en"))
        assertEquals(
            "United States, United Kingdom",
            CountryNames.displayCountryList("امریکا، انگلستان", "en")
        )
    }
}
