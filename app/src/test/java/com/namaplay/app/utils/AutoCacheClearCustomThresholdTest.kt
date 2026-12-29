package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 56, item 2 — custom auto-cache threshold.
 *
 * Pins the typed-amount parsing/validation (bounds, Persian and
 * Arabic-Indic digits, grouping separators, junk rejected rather
 * than clamped), the effective-threshold rule (custom only while
 * selected and valid; a remembered amount never overrides a preset),
 * and the backup behaviour: custom choices round-trip, while a
 * preset-only backup from before the custom field existed restores
 * exactly its preset.
 */
class AutoCacheClearCustomThresholdTest {

    private val mb = 1024L * 1024

    // ---- Parsing / validation ----

    @Test
    fun boundsAreInclusive() {
        assertEquals(5, AutoCacheClear.MIN_CUSTOM_MB) // round 71, item 6
        assertEquals(10 * 1024, AutoCacheClear.MAX_CUSTOM_MB)
        assertNull(AutoCacheClear.parseCustomMb("4"))
        assertEquals(49, AutoCacheClear.parseCustomMb("49"))
        assertEquals(50, AutoCacheClear.parseCustomMb("50"))
        assertEquals(750, AutoCacheClear.parseCustomMb("750"))
        assertEquals(10240, AutoCacheClear.parseCustomMb("10240"))
        assertNull(AutoCacheClear.parseCustomMb("10241"))
        assertNull(AutoCacheClear.sanitizedCustomMb(4))
        assertEquals(49, AutoCacheClear.sanitizedCustomMb(49))
        assertEquals(50, AutoCacheClear.sanitizedCustomMb(50))
        assertEquals(10240, AutoCacheClear.sanitizedCustomMb(10240))
        assertNull(AutoCacheClear.sanitizedCustomMb(10241))
        assertNull(AutoCacheClear.sanitizedCustomMb(null))
    }

    @Test
    fun persianAndArabicDigitsParse() {
        assertEquals(750, AutoCacheClear.parseCustomMb("۷۵۰"))
        assertEquals(50, AutoCacheClear.parseCustomMb("۵۰"))
        assertEquals(10240, AutoCacheClear.parseCustomMb("۱۰۲۴۰"))
        assertEquals(750, AutoCacheClear.parseCustomMb("٧٥٠"))
        // Mixed scripts and grouping separators.
        assertEquals(1024, AutoCacheClear.parseCustomMb("۱٬۰۲۴"))
        assertEquals(1024, AutoCacheClear.parseCustomMb("1,024"))
        assertEquals(750, AutoCacheClear.parseCustomMb(" 750 "))
        assertEquals(750, AutoCacheClear.parseCustomMb("0750"))
    }

    @Test
    fun junkIsRejectedNotClamped() {
        for (input in listOf(
            "", " ", "abc", "750MB", "12.5", "-100", "+100", "0",
            "99999999999999999999", "۷۵۰ مگابایت"
        )) {
            assertNull("expected null for \"$input\"", AutoCacheClear.parseCustomMb(input))
        }
    }

    // ---- Effective threshold ----

    @Test
    fun customCountsOnlyWhileSelectedAndValid() {
        val preset = AutoCacheClear.Choice(
            threshold = AutoCacheClear.Threshold.MB_250, customMb = 750
        )
        assertFalse(preset.isCustom)
        assertEquals(250 * mb, preset.effectiveBytes)
        assertEquals("MB_250", preset.storedValue)

        val custom = preset.copy(customSelected = true)
        assertTrue(custom.isCustom)
        assertEquals(750 * mb, custom.effectiveBytes)
        assertEquals(AutoCacheClear.CUSTOM_STORED_VALUE, custom.storedValue)

        // Selected but missing/out-of-bounds amount: preset wins,
        // never a nonsense ceiling.
        for (bad in listOf(null, 4, 99999)) {
            val broken = AutoCacheClear.Choice(
                threshold = AutoCacheClear.Threshold.MB_100,
                customMb = bad, customSelected = true
            )
            assertFalse(broken.isCustom)
            assertEquals(100 * mb, broken.effectiveBytes)
            assertEquals("MB_100", broken.storedValue)
        }
        assertEquals(500 * mb, AutoCacheClear.Choice().effectiveBytes)
    }

    @Test
    fun fromStoredRestoresEveryShape() {
        assertEquals(
            AutoCacheClear.Choice(customMb = 750, customSelected = true),
            AutoCacheClear.Choice.fromStored("CUSTOM", 750)
        )
        // CUSTOM without a usable amount falls back to the default.
        for (bad in listOf(null, 4, 99999)) {
            val choice = AutoCacheClear.Choice.fromStored("CUSTOM", bad)
            assertFalse(choice.isCustom)
            assertEquals(AutoCacheClear.Threshold.DEFAULT, choice.threshold)
            assertNull(choice.customMb)
        }
        // Preset + remembered custom amount.
        assertEquals(
            AutoCacheClear.Choice(
                threshold = AutoCacheClear.Threshold.MB_100, customMb = 750
            ),
            AutoCacheClear.Choice.fromStored("MB_100", 750)
        )
        // Old preset-only backup shape, and nothing stored at all.
        assertEquals(
            AutoCacheClear.Choice(threshold = AutoCacheClear.Threshold.GB_1),
            AutoCacheClear.Choice.fromStored("GB_1", null)
        )
        assertEquals(
            AutoCacheClear.Choice(),
            AutoCacheClear.Choice.fromStored(null, null)
        )
        // Unknown preset name keeps a valid remembered amount.
        assertEquals(
            AutoCacheClear.Choice(customMb = 750),
            AutoCacheClear.Choice.fromStored("GB_9", 750)
        )
    }

    @Test
    fun workerDecisionUsesTheCustomCeiling() {
        val bytes = AutoCacheClear.Choice(
            customMb = 750, customSelected = true
        ).effectiveBytes
        assertFalse(AutoCacheClear.shouldClear(true, 750 * mb - 1, bytes))
        assertTrue(AutoCacheClear.shouldClear(true, 750 * mb, bytes))
        assertFalse(AutoCacheClear.shouldClear(false, 750 * mb, bytes))
    }

    // ---- Backup round-trip ----

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }

    @Test
    fun backupRoundTripsCustomSelection() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                autoCacheClearEnabled = true,
                autoCacheClearThreshold = AutoCacheClear.CUSTOM_STORED_VALUE,
                autoCacheClearCustomMb = 750
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"autoCacheClearThreshold\": \"CUSTOM\""))
        assertTrue(exported.contains("\"autoCacheClearCustomMb\": 750"))
        val parsed = parseOk(exported)
        assertEquals(data, parsed)
        val choice = AutoCacheClear.Choice.fromStored(
            parsed.preferences!!.autoCacheClearThreshold,
            parsed.preferences!!.autoCacheClearCustomMb
        )
        assertTrue(choice.isCustom)
        assertEquals(750 * mb, choice.effectiveBytes)
    }

    @Test
    fun backupRoundTripsPresetWithRememberedCustom() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                autoCacheClearThreshold = AutoCacheClear.Threshold.MB_100.name,
                autoCacheClearCustomMb = 750
            )
        )
        val parsed = parseOk(BackupUtils.encodeBackupData(data))
        assertEquals(data, parsed)
        val choice = AutoCacheClear.Choice.fromStored(
            parsed.preferences!!.autoCacheClearThreshold,
            parsed.preferences!!.autoCacheClearCustomMb
        )
        assertFalse(choice.isCustom)
        assertEquals(750, choice.customMb)
        assertEquals(100 * mb, choice.effectiveBytes)
    }

    @Test
    fun oldPresetOnlyBackupRestoresItsPreset() {
        // Round-55 shape: threshold present, no custom field.
        val parsed = parseOk(
            """
            {
                "formatVersion": 1,
                "preferences": {
                    "autoCacheClearEnabled": true,
                    "autoCacheClearThreshold": "MB_250"
                }
            }
            """.trimIndent()
        )
        assertNull(parsed.preferences!!.autoCacheClearCustomMb)
        val choice = AutoCacheClear.Choice.fromStored(
            parsed.preferences!!.autoCacheClearThreshold,
            parsed.preferences!!.autoCacheClearCustomMb
        )
        assertFalse(choice.isCustom)
        assertEquals(AutoCacheClear.Threshold.MB_250, choice.threshold)
        assertEquals(250 * mb, choice.effectiveBytes)
    }

    @Test
    fun invalidCustomInBackupFallsBackInsteadOfFailing() {
        val parsed = parseOk(
            """
            {
                "formatVersion": 1,
                "preferences": {
                    "autoCacheClearEnabled": true,
                    "autoCacheClearThreshold": "CUSTOM",
                    "autoCacheClearCustomMb": 99999
                }
            }
            """.trimIndent()
        )
        val choice = AutoCacheClear.Choice.fromStored(
            parsed.preferences!!.autoCacheClearThreshold,
            parsed.preferences!!.autoCacheClearCustomMb
        )
        assertFalse(choice.isCustom)
        assertEquals(AutoCacheClear.Threshold.DEFAULT, choice.threshold)
    }
}
