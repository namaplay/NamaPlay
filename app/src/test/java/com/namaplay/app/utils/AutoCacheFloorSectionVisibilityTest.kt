package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 71, Worker C — items 5, 6 and 7.
 *
 * Item 6: the auto-cache-clear floor drops from 50 MB to 5 MB
 * (5/10/50 MB presets, custom minimum 5 MB) while every previously
 * valid stored value stays valid and is never clamped up.
 * Item 7: section visibility (Similar titles / Search countries /
 * Explore carousel) defaults to all shown, and the backup fields
 * round-trip while a pre-round-71 backup (fields absent) still
 * imports as all shown.
 * Item 5's collapsible card state mirrors the bottom-bar card
 * (round 84, item 3: in-memory only, closed by default); it has no
 * pure logic to pin here beyond that default living in
 * [CardDisplaySettings] (covered by the code, not a JVM test).
 */
class AutoCacheFloorSectionVisibilityTest {

    private val mb = 1024L * 1024

    // ---- Item 6: cache floor ----

    @Test
    fun customMinimumIsFiveMb() {
        assertEquals(5, AutoCacheClear.MIN_CUSTOM_MB)
        assertEquals(10 * 1024, AutoCacheClear.MAX_CUSTOM_MB)
        assertNull(AutoCacheClear.parseCustomMb("4"))
        assertEquals(5, AutoCacheClear.parseCustomMb("5"))
        assertEquals(5, AutoCacheClear.parseCustomMb("۵"))
        assertEquals(10, AutoCacheClear.parseCustomMb("10"))
        assertNull(AutoCacheClear.sanitizedCustomMb(4))
        assertEquals(5, AutoCacheClear.sanitizedCustomMb(5))
        assertEquals("5 MB", AutoCacheClear.formatCustomMb(
            AutoCacheClear.MIN_CUSTOM_MB, "en"))
        assertEquals("۵ مگابایت", AutoCacheClear.formatCustomMb(
            AutoCacheClear.MIN_CUSTOM_MB, "fa"))
    }

    @Test
    fun lowPresetsJoinTheLadder() {
        assertEquals(5 * mb, AutoCacheClear.Threshold.MB_5.bytes)
        assertEquals(10 * mb, AutoCacheClear.Threshold.MB_10.bytes)
        assertEquals(50 * mb, AutoCacheClear.Threshold.MB_50.bytes)
        // Ladder stays ascending and the default is unchanged.
        val bytes = AutoCacheClear.Threshold.entries.map { it.bytes }
        assertEquals(bytes.sorted(), bytes)
        assertEquals(AutoCacheClear.Threshold.MB_500, AutoCacheClear.Threshold.DEFAULT)
        // Stored names resolve back (persist + backup round-trip).
        for (threshold in AutoCacheClear.Threshold.entries) {
            assertEquals(
                threshold,
                AutoCacheClear.Threshold.fromStoredValue(threshold.name)
            )
            assertEquals(
                threshold,
                AutoCacheClear.Choice.fromStored(threshold.name, null).threshold
            )
        }
    }

    @Test
    fun existingStoredValuesArePreservedNotClamped() {
        // Every previously valid custom amount (>= 50 MB) stays exact.
        for (value in listOf(50, 100, 250, 500, 750, 10240)) {
            assertEquals(value, AutoCacheClear.sanitizedCustomMb(value))
            val choice = AutoCacheClear.Choice.fromStored("CUSTOM", value)
            assertTrue(choice.isCustom)
            assertEquals(value, choice.customMb)
            assertEquals(value * mb, choice.effectiveBytes)
        }
        // Previously valid presets stay exact too.
        for (name in listOf("MB_100", "MB_250", "MB_500", "GB_1")) {
            assertEquals(name, AutoCacheClear.Choice.fromStored(name, null).storedValue)
        }
        // A new low custom amount round-trips through stored form.
        val low = AutoCacheClear.Choice.fromStored("CUSTOM", 5)
        assertTrue(low.isCustom)
        assertEquals(5 * mb, low.effectiveBytes)
        assertEquals("CUSTOM", low.storedValue)
        // Below the new floor still falls back safely, never clamps.
        val broken = AutoCacheClear.Choice.fromStored("CUSTOM", 4)
        assertFalse(broken.isCustom)
        assertEquals(500 * mb, broken.effectiveBytes)
    }

    @Test
    fun lowThresholdClearsAtItsSize() {
        assertFalse(AutoCacheClear.shouldClear(true, 5 * mb - 1, AutoCacheClear.Threshold.MB_5))
        assertTrue(AutoCacheClear.shouldClear(true, 5 * mb, AutoCacheClear.Threshold.MB_5))
        assertFalse(AutoCacheClear.shouldClear(false, 5 * mb, AutoCacheClear.Threshold.MB_5))
    }

    @Test
    fun lowCacheChoiceBackupRoundTrips() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                autoCacheClearEnabled = true,
                autoCacheClearThreshold = AutoCacheClear.Threshold.MB_5.name,
                autoCacheClearCustomMb = 5
            )
        )
        val parsed = parseOk(BackupUtils.encodeBackupData(data))
        val prefs = parsed.preferences!!
        val choice = AutoCacheClear.Choice.fromStored(
            prefs.autoCacheClearThreshold, prefs.autoCacheClearCustomMb)
        assertEquals(AutoCacheClear.Threshold.MB_5, choice.threshold)
        assertEquals(5, choice.customMb)
    }

    // ---- Item 7: section visibility ----

    @Test
    fun sectionVisibilityDefaultsAreAllShown() {
        val defaults = SectionVisibilityValues()
        assertTrue(defaults.showSimilarTitles)
        assertTrue(defaults.showSearchCountries)
        assertTrue(defaults.showExploreCarousel)
        // Live state also starts shown (pre-round-71 look).
        assertTrue(SectionVisibilitySettings.showSimilarTitles.value)
        assertTrue(SectionVisibilitySettings.showSearchCountries.value)
        assertTrue(SectionVisibilitySettings.showExploreCarousel.value)
    }

    @Test
    fun sectionVisibilityBackupResolution() {
        // Old backup: all fields absent -> all shown.
        val fromOld = SectionVisibilityLogic.valuesFromBackup(null, null, null)
        assertEquals(SectionVisibilityValues(), fromOld)
        // Mixed: each field resolves on its own.
        val mixed = SectionVisibilityLogic.valuesFromBackup(false, null, false)
        assertFalse(mixed.showSimilarTitles)
        assertTrue(mixed.showSearchCountries)
        assertFalse(mixed.showExploreCarousel)
    }

    @Test
    fun sectionVisibilityBackupRoundTrips() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                showSimilarTitles = false,
                showSearchCountries = true,
                showExploreCarousel = false
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"showSimilarTitles\": false"))
        assertTrue(exported.contains("\"showSearchCountries\": true"))
        assertTrue(exported.contains("\"showExploreCarousel\": false"))
        val prefs = parseOk(exported).preferences!!
        assertEquals(false, prefs.showSimilarTitles)
        assertEquals(true, prefs.showSearchCountries)
        assertEquals(false, prefs.showExploreCarousel)
    }

    @Test
    fun legacyBackupImportsAsAllShown() {
        // A backup written before round 71: preferences section with
        // none of the new fields.
        val text = """
            {
              "formatVersion": 1,
              "appVersion": "2.70.0",
              "preferences": {
                "searchHistoryEnabled": true,
                "cardShowYear": false
              }
            }
        """.trimIndent()
        val prefs = parseOk(text).preferences!!
        assertNull(prefs.showSimilarTitles)
        assertNull(prefs.showSearchCountries)
        assertNull(prefs.showExploreCarousel)
        val values = SectionVisibilityLogic.valuesFromBackup(
            prefs.showSimilarTitles,
            prefs.showSearchCountries,
            prefs.showExploreCarousel
        )
        assertEquals(SectionVisibilityValues(), values)
    }

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue(result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }
}
