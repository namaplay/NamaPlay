package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 75, item 4 — «شخصی‌سازی کارت‌ها»: the consolidated section
 * keeps every round-70 option and adds the Live TV channel-card
 * parts (logo / name / category). Defaults reproduce the current
 * look exactly (all shown); backup fields are nullable, so a
 * pre-round-75 backup restores channel cards as before.
 */
class CardPersonalisationRound75Test {

    @Test
    fun defaultsAreCurrentLookIncludingChannelCards() {
        val defaults = CardDisplayValues()
        assertEquals(CardCountryDisplay.FLAG_AND_NAME, defaults.countryDisplay)
        assertTrue(defaults.showYear)
        assertTrue(defaults.showRating)
        assertTrue(defaults.showType)
        assertTrue(defaults.showDetailsFlag)
        assertTrue(defaults.showChannelLogo)
        assertTrue(defaults.showChannelName)
        assertTrue(defaults.showChannelCategory)
    }

    @Test
    fun oldBackupWithoutChannelFieldsRestoresAllShown() {
        // The exact pre-round-75 call shape (five fields).
        assertEquals(
            CardDisplayValues(),
            CardDisplayLogic.valuesFromBackup(null, null, null, null, null)
        )
        assertEquals(
            CardDisplayValues(showChannelLogo = false),
            CardDisplayLogic.valuesFromBackup(
                null, null, null, null, null,
                showChannelLogo = false
            )
        )
    }

    @Test
    fun channelFieldsRoundTripThroughBackupValues() {
        val values = CardDisplayLogic.valuesFromBackup(
            "FLAG_ONLY", false, true, false, true,
            showChannelLogo = false,
            showChannelName = true,
            showChannelCategory = false
        )
        assertEquals(CardCountryDisplay.FLAG_ONLY, values.countryDisplay)
        assertFalse(values.showYear)
        assertTrue(values.showRating)
        assertFalse(values.showType)
        assertTrue(values.showDetailsFlag)
        assertFalse(values.showChannelLogo)
        assertTrue(values.showChannelName)
        assertFalse(values.showChannelCategory)
    }

    @Test
    fun backupPreferencesCarryChannelFieldsAndOldFilesDecode() {
        val encoded = BackupUtils.encodeBackupData(
            BackupUtils.BackupData(
                preferences = BackupUtils.BackupPreferences(
                    cardShowChannelLogo = false,
                    cardShowChannelName = false,
                    cardShowChannelCategory = true
                )
            )
        )
        val parsed = BackupUtils.parseBackupData(encoded)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences!!
        assertEquals(false, prefs.cardShowChannelLogo)
        assertEquals(false, prefs.cardShowChannelName)
        assertEquals(true, prefs.cardShowChannelCategory)

        // A pre-round-75 preferences object has none of the fields.
        val old = BackupUtils.parseBackupData(
            """{"formatVersion":1,"preferences":{"cardShowYear":false}}"""
        )
        assertTrue(old is BackupUtils.BackupParseResult.Ok)
        val oldPrefs = (old as BackupUtils.BackupParseResult.Ok).data.preferences!!
        assertEquals(false, oldPrefs.cardShowYear)
        assertEquals(null, oldPrefs.cardShowChannelLogo)
        assertEquals(null, oldPrefs.cardShowChannelName)
        assertEquals(null, oldPrefs.cardShowChannelCategory)
    }
}
