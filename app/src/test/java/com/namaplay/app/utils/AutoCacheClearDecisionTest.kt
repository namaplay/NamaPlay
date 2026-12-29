package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 55, item 6 — automatic cache clearing.
 *
 * Pins the pure decision ([AutoCacheClear.shouldClear]: on + at/over
 * the chosen size ceiling, nothing else), the threshold storage
 * fallback, and the backup round-trip of the two new preference
 * fields — including that a backup written before the fields existed
 * still imports and restores the app defaults (ON, 500 MB).
 */
class AutoCacheClearDecisionTest {

    private val mb = 1024L * 1024

    // ---- Decision logic ----

    @Test
    fun disabledNeverClearsHoweverLargeTheCache() {
        for (threshold in AutoCacheClear.Threshold.entries) {
            assertFalse(AutoCacheClear.shouldClear(false, 0L, threshold))
            assertFalse(AutoCacheClear.shouldClear(false, threshold.bytes, threshold))
            assertFalse(AutoCacheClear.shouldClear(false, 10L * 1024 * mb, threshold))
        }
    }

    @Test
    fun enabledClearsOnlyAtOrAboveTheThreshold() {
        for (threshold in AutoCacheClear.Threshold.entries) {
            assertFalse(AutoCacheClear.shouldClear(true, 0L, threshold))
            assertFalse(AutoCacheClear.shouldClear(true, threshold.bytes - 1, threshold))
            // Exactly at the ceiling clears, keeping the cache
            // strictly below the chosen size.
            assertTrue(AutoCacheClear.shouldClear(true, threshold.bytes, threshold))
            assertTrue(AutoCacheClear.shouldClear(true, threshold.bytes + 1, threshold))
        }
    }

    @Test
    fun defaultsAreOnAnd500Mb() {
        assertTrue(AutoCacheClear.DEFAULT_ENABLED)
        assertEquals(AutoCacheClear.Threshold.MB_500, AutoCacheClear.Threshold.DEFAULT)
        assertEquals(500 * mb, AutoCacheClear.Threshold.DEFAULT.bytes)
        // A normal poster cache stays untouched under the default.
        assertFalse(
            AutoCacheClear.shouldClear(
                AutoCacheClear.DEFAULT_ENABLED, 120 * mb, AutoCacheClear.Threshold.DEFAULT
            )
        )
    }

    @Test
    fun thresholdSizesAreTheAdvertisedOnes() {
        assertEquals(100 * mb, AutoCacheClear.Threshold.MB_100.bytes)
        assertEquals(250 * mb, AutoCacheClear.Threshold.MB_250.bytes)
        assertEquals(500 * mb, AutoCacheClear.Threshold.MB_500.bytes)
        assertEquals(1024 * mb, AutoCacheClear.Threshold.GB_1.bytes)
        // Chip order in Settings is declaration order, smallest first.
        assertEquals(
            listOf(
                AutoCacheClear.Threshold.MB_5,
                AutoCacheClear.Threshold.MB_10,
                AutoCacheClear.Threshold.MB_50,
                AutoCacheClear.Threshold.MB_100,
                AutoCacheClear.Threshold.MB_250,
                AutoCacheClear.Threshold.MB_500,
                AutoCacheClear.Threshold.GB_1
            ),
            AutoCacheClear.Threshold.entries.toList()
        )
    }

    @Test
    fun storedThresholdFallsBackToDefault() {
        for (threshold in AutoCacheClear.Threshold.entries) {
            assertEquals(threshold, AutoCacheClear.Threshold.fromStoredValue(threshold.name))
        }
        assertEquals(
            AutoCacheClear.Threshold.DEFAULT,
            AutoCacheClear.Threshold.fromStoredValue(null)
        )
        assertEquals(
            AutoCacheClear.Threshold.DEFAULT,
            AutoCacheClear.Threshold.fromStoredValue("")
        )
        assertEquals(
            AutoCacheClear.Threshold.DEFAULT,
            AutoCacheClear.Threshold.fromStoredValue("MB_999")
        )
    }

    // ---- Backup round-trip ----

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }

    @Test
    fun backupRoundTripsNonDefaultChoice() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                autoCacheClearEnabled = false,
                autoCacheClearThreshold = AutoCacheClear.Threshold.MB_100.name
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"autoCacheClearEnabled\": false"))
        assertTrue(exported.contains("\"autoCacheClearThreshold\": \"MB_100\""))
        val parsed = parseOk(exported)
        assertEquals(data, parsed)
        assertEquals(false, parsed.preferences!!.autoCacheClearEnabled)
        assertEquals(
            AutoCacheClear.Threshold.MB_100,
            AutoCacheClear.Threshold.fromStoredValue(parsed.preferences!!.autoCacheClearThreshold)
        )
    }

    @Test
    fun oldBackupWithoutTheFieldsLeavesCurrentChoiceUnchanged() {
        // Round 81 (item 9): absent fields decode as null and import
        // leaves the current choice alone, instead of overwriting
        // it with the app default.
        // Pre-round-55 shape: preferences present, no auto-cache fields.
        val oldShape = """
            {
                "formatVersion": 1,
                "appVersion": "2.54.0",
                "exportedAt": 1765600000000,
                "preferences": {
                    "favoritesSort": "CUSTOM",
                    "viewMode": "grid",
                    "hideSystemBarsEnabled": true
                }
            }
        """.trimIndent()
        val parsed = parseOk(oldShape)
        assertEquals(null, parsed.preferences!!.autoCacheClearEnabled)
        assertEquals(null, parsed.preferences!!.autoCacheClearThreshold)
    }

    @Test
    fun backupWithoutPreferencesSectionStillImports() {
        val parsed = parseOk("""{"formatVersion": 1, "favorites": []}""")
        assertEquals(null, parsed.preferences)
    }

    @Test
    fun unknownThresholdInBackupFallsBackInsteadOfFailing() {
        // A hand-edited / future threshold name must not reject the
        // whole backup; import maps it through fromStoredValue.
        val parsed = parseOk(
            """
            {
                "formatVersion": 1,
                "preferences": {
                    "autoCacheClearEnabled": true,
                    "autoCacheClearThreshold": "GB_9"
                }
            }
            """.trimIndent()
        )
        assertEquals(true, parsed.preferences!!.autoCacheClearEnabled)
        assertEquals(
            AutoCacheClear.Threshold.DEFAULT,
            AutoCacheClear.Threshold.fromStoredValue(parsed.preferences!!.autoCacheClearThreshold)
        )
    }
}
