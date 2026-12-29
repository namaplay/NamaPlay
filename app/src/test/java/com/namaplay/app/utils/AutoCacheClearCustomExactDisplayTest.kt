package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 57, item 5 — custom auto-cache amount showed rounded:
 * typing 9800 and saving displayed "9.6 GB" (Jason read it back
 * as 9600), 6000 displayed "5.9 GB" (5900).
 *
 * Root cause: storage was always an exact whole number of MB,
 * but the selected Custom chip labelled itself through
 * [CacheUtils.formatSize] on the byte count, which switches to
 * one-decimal GB at 1024 MB. The fix is a unit convention: the
 * custom amount is MB end to end — typed, stored, backed up
 * and shown ([AutoCacheClear.formatCustomMb]) — while the
 * presets keep their round-55 labels.
 *
 * These tests pin the exact round-trip for representative
 * values and both bounds, in English and Persian digits, plus
 * the unchanged preset labels.
 */
class AutoCacheClearCustomExactDisplayTest {

    private val mb = 1024L * 1024

    /** Typed -> parsed -> stored -> restored -> displayed. */
    @Test
    fun enteredValueRoundTripsExactly() {
        for (value in listOf(50, 100, 750, 1024, 6000, 9800, 10240)) {
            val parsed = AutoCacheClear.parseCustomMb(value.toString())
            assertEquals(value, parsed)

            val choice = AutoCacheClear.Choice(
                customMb = parsed, customSelected = true
            )
            assertTrue(choice.isCustom)
            assertEquals(value * mb, choice.effectiveBytes)

            val restored = AutoCacheClear.Choice.fromStored(
                choice.storedValue, choice.customMb
            )
            assertEquals(choice, restored)
            assertEquals(value, restored.customMb)

            // The chip/dialog label is the typed number itself,
            // in MB, at every size — never a GB conversion.
            assertEquals(
                "$value MB",
                AutoCacheClear.formatCustomMb(restored.customMb!!, "en")
            )
        }
    }

    @Test
    fun reportedValuesDisplayAsTyped() {
        // Jason's exact reports: 9800 showed 9600, 6000 showed 5900.
        assertEquals("9800 MB", AutoCacheClear.formatCustomMb(9800, "en"))
        assertEquals("6000 MB", AutoCacheClear.formatCustomMb(6000, "en"))
        assertEquals("۹۸۰۰ مگابایت", AutoCacheClear.formatCustomMb(9800, "fa"))
        assertEquals("۶۰۰۰ مگابایت", AutoCacheClear.formatCustomMb(6000, "fa"))
        // And the Persian label's digits parse back to the value.
        assertEquals(9800, AutoCacheClear.parseCustomMb("۹۸۰۰"))
        assertEquals(6000, AutoCacheClear.parseCustomMb("۶۰۰۰"))
    }

    @Test
    fun boundsDisplayInTheFieldsUnit() {
        // Dialog hint/error bounds: same unit the field takes.
        assertEquals(
            "5 MB", // round 71, item 6: floor dropped from 50 MB
            AutoCacheClear.formatCustomMb(AutoCacheClear.MIN_CUSTOM_MB, "en")
        )
        assertEquals(
            "10240 MB",
            AutoCacheClear.formatCustomMb(AutoCacheClear.MAX_CUSTOM_MB, "en")
        )
        assertEquals(
            "۱۰۲۴۰ مگابایت",
            AutoCacheClear.formatCustomMb(AutoCacheClear.MAX_CUSTOM_MB, "fa")
        )
    }

    @Test
    fun backupRoundTripsExactCustomValues() {
        for (value in listOf(50, 6000, 9800, 10240)) {
            val data = BackupUtils.BackupData(
                preferences = BackupUtils.BackupPreferences(
                    autoCacheClearEnabled = true,
                    autoCacheClearThreshold = AutoCacheClear.CUSTOM_STORED_VALUE,
                    autoCacheClearCustomMb = value
                )
            )
            val result = BackupUtils.parseBackupData(
                BackupUtils.encodeBackupData(data)
            )
            assertTrue(
                "expected Ok, was $result",
                result is BackupUtils.BackupParseResult.Ok
            )
            val parsed = (result as BackupUtils.BackupParseResult.Ok).data
            assertEquals(data, parsed)
            val choice = AutoCacheClear.Choice.fromStored(
                parsed.preferences!!.autoCacheClearThreshold,
                parsed.preferences!!.autoCacheClearCustomMb
            )
            assertTrue(choice.isCustom)
            assertEquals(value, choice.customMb)
            assertEquals(
                "$value MB",
                AutoCacheClear.formatCustomMb(choice.customMb!!, "en")
            )
        }
    }

    @Test
    fun presetLabelsUnchanged() {
        // Presets still label through CacheUtils.formatSize,
        // exactly as rounds 55/56 showed them.
        val labels = AutoCacheClear.Threshold.entries.map {
            CacheUtils.formatSize(it.bytes, "en")
        }
        assertEquals(listOf("5 MB", "10 MB", "50 MB", "100 MB", "250 MB", "500 MB", "1 GB"), labels)
        assertEquals(
            "۱ گیگابایت",
            CacheUtils.formatSize(AutoCacheClear.Threshold.GB_1.bytes, "fa")
        )
    }
}
