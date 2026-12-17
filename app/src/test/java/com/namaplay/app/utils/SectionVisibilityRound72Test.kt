package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 72, Worker A (as narrowed by Jason) — section visibility
 * keeps only the useful toggles: the round-71 three (Similar
 * titles, Search countries, Explore carousel) plus the two Live
 * TV categories surfaces (main button, chips under the network
 * search). All default to shown, resolve independently from a
 * backup, and a pre-round-72 backup (category fields absent)
 * imports as all shown. The collapsible Settings card defaults
 * to closed since round 84, item 3 (reset on leaving Settings).
 */
class SectionVisibilityRound72Test {

    @Test
    fun defaultsAreAllShown() {
        val defaults = SectionVisibilityValues()
        assertTrue(defaults.showSimilarTitles)
        assertTrue(defaults.showSearchCountries)
        assertTrue(defaults.showExploreCarousel)
        assertTrue(defaults.showLiveTvCategoryButton)
        assertTrue(defaults.showLiveTvCategoryChips)
        // Live state also starts shown; the card itself starts
        // closed (round 84, item 3).
        assertTrue(SectionVisibilitySettings.showLiveTvCategoryButton.value)
        assertTrue(SectionVisibilitySettings.showLiveTvCategoryChips.value)
        SectionVisibilitySettings.resetSettingsCardExpanded()
        assertFalse(SectionVisibilitySettings.settingsCardExpanded.value)
    }

    @Test
    fun backupResolutionDefaultsAndMixed() {
        // Pre-round-72 call shape: category fields default shown.
        val fromOld = SectionVisibilityLogic.valuesFromBackup(null, null, null)
        assertEquals(SectionVisibilityValues(), fromOld)
        // Each field resolves on its own; null means shown.
        val mixed = SectionVisibilityLogic.valuesFromBackup(
            showSimilarTitles = false,
            showSearchCountries = null,
            showExploreCarousel = true,
            showLiveTvCategoryButton = false,
            showLiveTvCategoryChips = null
        )
        assertFalse(mixed.showSimilarTitles)
        assertTrue(mixed.showSearchCountries)
        assertTrue(mixed.showExploreCarousel)
        assertFalse(mixed.showLiveTvCategoryButton)
        assertTrue(mixed.showLiveTvCategoryChips)
    }

    @Test
    fun categoryBackupFieldsRoundTrip() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                showLiveTvCategoryButton = false,
                showLiveTvCategoryChips = true
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"showLiveTvCategoryButton\": false"))
        assertTrue(exported.contains("\"showLiveTvCategoryChips\": true"))
        val prefs = parseOk(exported).preferences!!
        assertEquals(false, prefs.showLiveTvCategoryButton)
        assertEquals(true, prefs.showLiveTvCategoryChips)
    }

    @Test
    fun preRound72BackupImportsAsAllShown() {
        // A round-71 backup: only the three original fields.
        val text = """
            {
              "formatVersion": 1,
              "appVersion": "2.71.0",
              "preferences": {
                "showSimilarTitles": false,
                "showSearchCountries": true,
                "showExploreCarousel": false
              }
            }
        """.trimIndent()
        val prefs = parseOk(text).preferences!!
        assertNull(prefs.showLiveTvCategoryButton)
        assertNull(prefs.showLiveTvCategoryChips)
        val values = SectionVisibilityLogic.valuesFromBackup(
            prefs.showSimilarTitles,
            prefs.showSearchCountries,
            prefs.showExploreCarousel,
            prefs.showLiveTvCategoryButton,
            prefs.showLiveTvCategoryChips
        )
        assertFalse(values.showSimilarTitles)
        assertTrue(values.showSearchCountries)
        assertFalse(values.showExploreCarousel)
        assertTrue(values.showLiveTvCategoryButton)
        assertTrue(values.showLiveTvCategoryChips)
    }

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue(result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }
}
