package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 82, item 5 — header heart removed, theme restored
 * (supersedes the round-81, item 4 heart/theme swap test).
 *
 * There is no heart button in any header; the main section
 * headers (Home / Explore / Favourites) carry the theme-cycle
 * button again in the pill's fourth element, and the Settings
 * header keeps only the language button.
 *
 * The pill element id is "theme" again. Stored orders and
 * backups from v2.81.0 carry the round-81 heart id
 * "favorites", and older ones carry "theme"; both must land
 * the theme button exactly where the user had put that
 * element — same slot, no reset to default, no dropped or
 * duplicated element.
 */
class HeaderHeartRemovedTest {

    @Test
    fun defaultOrderPutsThemeBackInFourthSlot() {
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            HeaderOrderLogic.DEFAULT_ORDER
        )
    }

    @Test
    fun legacyStoredOrderMapsFavoritesToThemeInPlace() {
        // Default-position v2.81.0 order keeps its positions.
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.sanitize(
                listOf("title", "logo", "language", "favorites")
            )
        )
        // Custom v2.81.0 order: the theme button keeps the
        // heart's exact position, wherever the user put it.
        assertEquals(
            listOf("theme", "title", "logo", "language"),
            HeaderOrderLogic.sanitize(
                listOf("favorites", "title", "logo", "language")
            )
        )
        assertEquals(
            listOf("logo", "theme", "language", "title"),
            HeaderOrderLogic.sanitize(
                listOf("logo", "favorites", "language", "title")
            )
        )
    }

    @Test
    fun legacyStoredOrderKeepsThemeInPlace() {
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.sanitize(
                listOf("title", "logo", "language", "theme")
            )
        )
        assertEquals(
            listOf("theme", "language", "logo", "title"),
            HeaderOrderLogic.resolveBackup(
                listOf("theme", "language", "logo", "title")
            )
        )
    }

    @Test
    fun backupOrdersFromEitherEraResolve() {
        // v2.81.0 backup (heart id) and pre-round-72 backup (null).
        assertEquals(
            listOf("theme", "language", "logo", "title"),
            HeaderOrderLogic.resolveBackup(
                listOf("favorites", "language", "logo", "title")
            )
        )
        assertEquals(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.resolveBackup(null)
        )
    }

    @Test
    fun mixedLegacyAndNewIdsNeverDuplicate() {
        // A stored order somehow carrying both ids collapses to
        // one theme element; nothing is dropped.
        assertEquals(
            listOf("theme", "title", "logo", "language"),
            HeaderOrderLogic.sanitize(
                listOf("favorites", "theme", "title", "logo", "language")
            )
        )
        assertEquals(
            listOf("theme", "title", "logo", "language"),
            HeaderOrderLogic.sanitize(
                listOf("theme", "favorites", "title", "logo", "language")
            )
        )
    }

    @Test
    fun encodedOrdersDecodeAndSanitize() {
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.sanitize(
                HeaderOrderLogic.decode("title,logo,language,favorites")
            )
        )
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.sanitize(
                HeaderOrderLogic.decode("title,logo,language,theme")
            )
        )
        // New orders encode the theme id.
        assertEquals(
            "logo,title,language,theme",
            HeaderOrderLogic.encode(HeaderOrderLogic.DEFAULT_ORDER)
        )
    }

    @Test
    fun versionNameUsesPersianDigitsInFaOnly() {
        // Round 82, item 6: Advanced shows versionName; the
        // Persian UI renders its digits in Persian, English
        // keeps them as-is, dots untouched either way.
        assertEquals("۲.۸۲.۰", "2.82.0".localizeDigits("fa"))
        assertEquals("2.82.0", "2.82.0".localizeDigits("en"))
    }
}
