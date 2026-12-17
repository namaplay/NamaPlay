package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 70, items 1+2 — card country/year spacing and the Advanced
 * card-display settings: defaults reproduce the pre-round-70 look
 * (flag + name, year / rating / type / details flag all shown),
 * stored/backup values resolve safely (unknown or absent = default),
 * the year line reserves a guaranteed gap the country name can
 * never eat into, and the backup fields round-trip while a
 * pre-round-70 backup (fields absent) still imports as defaults.
 */
class CardDisplayRound70Test {

    // ---- defaults = current (pre-round-70) look ----

    @Test
    fun defaultsArePreRound70Look() {
        assertEquals(
            CardCountryDisplay.FLAG_AND_NAME,
            CardDisplaySettings.DEFAULT_COUNTRY_DISPLAY
        )
        val defaults = CardDisplayValues()
        assertEquals(CardCountryDisplay.FLAG_AND_NAME, defaults.countryDisplay)
        assertTrue(defaults.showYear)
        assertTrue(defaults.showRating)
        assertTrue(defaults.showType)
        assertTrue(defaults.showDetailsFlag)
    }

    @Test
    fun countryModesShowTheRightParts() {
        assertTrue(CardCountryDisplay.FLAG_AND_NAME.showsFlag)
        assertTrue(CardCountryDisplay.FLAG_AND_NAME.showsName)
        assertTrue(CardCountryDisplay.FLAG_ONLY.showsFlag)
        assertFalse(CardCountryDisplay.FLAG_ONLY.showsName)
        assertFalse(CardCountryDisplay.NAME_ONLY.showsFlag)
        assertTrue(CardCountryDisplay.NAME_ONLY.showsName)
        assertFalse(CardCountryDisplay.NONE.showsFlag)
        assertFalse(CardCountryDisplay.NONE.showsName)
    }

    @Test
    fun storedCountryDisplayResolvesSafely() {
        for (mode in CardCountryDisplay.entries) {
            assertEquals(mode, CardCountryDisplay.fromStored(mode.name))
        }
        // Absent (never picked / old backup) and unknown values are
        // the default, never a crash or a hidden country.
        assertEquals(
            CardCountryDisplay.FLAG_AND_NAME,
            CardCountryDisplay.fromStored(null)
        )
        assertEquals(
            CardCountryDisplay.FLAG_AND_NAME,
            CardCountryDisplay.fromStored("")
        )
        assertEquals(
            CardCountryDisplay.FLAG_AND_NAME,
            CardCountryDisplay.fromStored("flag_and_name")
        )
        assertEquals(
            CardCountryDisplay.FLAG_AND_NAME,
            CardCountryDisplay.fromStored("SOMETHING_ELSE")
        )
    }

    // ---- item 1: guaranteed year/country gap, name ellipsises first ----

    @Test
    fun countryWidthLeavesYearAndGapUntouched() {
        // A 140dp info line (152dp row card minus padding) with a
        // ~30dp year: the country group gets the rest minus the
        // guaranteed gap, however long its name is.
        assertEquals(
            140f - 30f - CardDisplayLogic.YEAR_COUNTRY_GAP_DP,
            CardDisplayLogic.countryMaxWidthDp(140f, 30f),
            0.001f
        )
        assertTrue(CardDisplayLogic.YEAR_COUNTRY_GAP_DP >= 8f)
    }

    @Test
    fun countryWidthWithoutYearUsesWholeLine() {
        // Year hidden or unknown: no gap is reserved for it.
        assertEquals(140f, CardDisplayLogic.countryMaxWidthDp(140f, 0f), 0.001f)
    }

    @Test
    fun countryWidthNeverNegativeOnNarrowCards() {
        // Even if the year alone overflows a very narrow card, the
        // country width floors at 0 instead of going negative and
        // overlapping the year.
        assertEquals(0f, CardDisplayLogic.countryMaxWidthDp(20f, 30f), 0.001f)
        assertEquals(0f, CardDisplayLogic.countryMaxWidthDp(0f, 30f), 0.001f)
    }

    // ---- backup: nullable fields, old backups restore defaults ----

    @Test
    fun backupValuesResolveNullsToDefaults() {
        // Pre-round-70 backup: every field absent.
        assertEquals(
            CardDisplayValues(),
            CardDisplayLogic.valuesFromBackup(null, null, null, null, null)
        )
        // A real choice round-trips through the resolver unchanged.
        assertEquals(
            CardDisplayValues(
                countryDisplay = CardCountryDisplay.FLAG_ONLY,
                showYear = false,
                showRating = false,
                showType = true,
                showDetailsFlag = false
            ),
            CardDisplayLogic.valuesFromBackup("FLAG_ONLY", false, false, true, false)
        )
        // Unknown mode name in a hand-edited backup: default mode,
        // the explicit toggles still apply.
        assertEquals(
            CardDisplayValues(showYear = false),
            CardDisplayLogic.valuesFromBackup("NOPE", false, null, null, null)
        )
    }

    @Test
    fun backupFieldsRoundTripThroughJson() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                cardCountryDisplay = CardCountryDisplay.NAME_ONLY.name,
                cardShowYear = false,
                cardShowRating = false,
                cardShowType = false,
                cardShowDetailsFlag = false
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertEquals("NAME_ONLY", prefs?.cardCountryDisplay)
        assertEquals(false, prefs?.cardShowYear)
        assertEquals(false, prefs?.cardShowRating)
        assertEquals(false, prefs?.cardShowType)
        assertEquals(false, prefs?.cardShowDetailsFlag)
        assertEquals(
            CardDisplayValues(
                countryDisplay = CardCountryDisplay.NAME_ONLY,
                showYear = false,
                showRating = false,
                showType = false,
                showDetailsFlag = false
            ),
            CardDisplayLogic.valuesFromBackup(
                prefs?.cardCountryDisplay,
                prefs?.cardShowYear,
                prefs?.cardShowRating,
                prefs?.cardShowType,
                prefs?.cardShowDetailsFlag
            )
        )
    }

    @Test
    fun preRound70BackupDecodesCardFieldsAsNull() {
        // A backup written before round 70: preferences without any
        // card-display keys must still parse, with the new fields
        // null so import restores the defaults.
        val oldBackup = """
            {
              "formatVersion": 1,
              "appVersion": "2.69.0",
              "preferences": {
                "favoritesSort": "CUSTOM",
                "viewMode": "GRID",
                "bottomBarLabelMode": "LABELED"
              }
            }
        """.trimIndent()
        val parsed = BackupUtils.parseBackupData(oldBackup)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertNull(prefs?.cardCountryDisplay)
        assertNull(prefs?.cardShowYear)
        assertNull(prefs?.cardShowRating)
        assertNull(prefs?.cardShowType)
        assertNull(prefs?.cardShowDetailsFlag)
        assertEquals(
            CardDisplayValues(),
            CardDisplayLogic.valuesFromBackup(
                prefs?.cardCountryDisplay,
                prefs?.cardShowYear,
                prefs?.cardShowRating,
                prefs?.cardShowType,
                prefs?.cardShowDetailsFlag
            )
        )
    }
}
