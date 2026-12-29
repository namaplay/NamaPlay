package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 75, item 6 — custom background image: default off (current
 * look), dim clamped, active only with a copied image on device,
 * import downscale maths, and backup carrying the setting only
 * (nullable; never image bytes, old backups restore off/defaults).
 */
class CustomBackgroundSettingsTest {

    @Test
    fun defaultsAreOffWithSensibleDimAndBlur() {
        val defaults = CustomBackgroundValues()
        assertFalse(defaults.enabled)
        assertEquals(
            CustomBackgroundLogic.DEFAULT_DIM_PERCENT, defaults.dimPercent
        )
        assertTrue(defaults.blurEnabled)
        assertEquals(
            defaults,
            CustomBackgroundLogic.valuesFromBackup(null, null, null)
        )
    }

    @Test
    fun dimIsClampedToRange() {
        assertEquals(0, CustomBackgroundLogic.clampDim(-10))
        assertEquals(80, CustomBackgroundLogic.clampDim(100))
        assertEquals(45, CustomBackgroundLogic.clampDim(45))
        // A hand-edited backup cannot push dim out of range either.
        assertEquals(
            80,
            CustomBackgroundLogic.valuesFromBackup(true, 500, false).dimPercent
        )
    }

    @Test
    fun activeOnlyWhenEnabledAndImageOnDevice() {
        assertTrue(CustomBackgroundLogic.isActive(enabled = true, hasImage = true))
        // Restored backup on a device without the (device-only)
        // image: enabled but inactive — plain background, no break.
        assertFalse(CustomBackgroundLogic.isActive(enabled = true, hasImage = false))
        assertFalse(CustomBackgroundLogic.isActive(enabled = false, hasImage = true))
        assertFalse(CustomBackgroundLogic.isActive(enabled = false, hasImage = false))
    }

    @Test
    fun sampleSizeNeverDecodesHugePhotosAtFullSize() {
        assertEquals(1, CustomBackgroundLogic.sampleSizeFor(800, 600))
        assertEquals(1, CustomBackgroundLogic.sampleSizeFor(1600, 900))
        assertEquals(2, CustomBackgroundLogic.sampleSizeFor(4000, 3000))
        assertEquals(4, CustomBackgroundLogic.sampleSizeFor(8000, 6000))
        assertEquals(1, CustomBackgroundLogic.sampleSizeFor(0, 0))
        assertEquals(1, CustomBackgroundLogic.sampleSizeFor(-5, 100))
    }

    @Test
    fun scaledDimensionsCapLongEdgeAndKeepAspect() {
        assertEquals(800 to 600, CustomBackgroundLogic.scaledDimensions(800, 600))
        assertEquals(
            1600 to 1200, CustomBackgroundLogic.scaledDimensions(4000, 3000)
        )
        assertEquals(
            900 to 1600, CustomBackgroundLogic.scaledDimensions(1080, 1920)
        )
        // Never upscale, never zero.
        assertEquals(100 to 50, CustomBackgroundLogic.scaledDimensions(100, 50))
        assertEquals(1 to 1, CustomBackgroundLogic.scaledDimensions(0, 0))
        val (w, h) = CustomBackgroundLogic.scaledDimensions(10000, 10)
        assertEquals(1600, w)
        assertTrue(h >= 1)
    }

    @Test
    fun backupCarriesSettingOnlyAndOldFilesDecode() {
        val encoded = BackupUtils.encodeBackupData(
            BackupUtils.BackupData(
                preferences = BackupUtils.BackupPreferences(
                    customBackgroundEnabled = true,
                    customBackgroundDimPercent = 60,
                    customBackgroundBlur = false
                )
            )
        )
        // No image bytes / path in the file, by construction.
        assertFalse(encoded.contains("background.jpg"))
        val parsed = BackupUtils.parseBackupData(encoded)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences!!
        assertEquals(true, prefs.customBackgroundEnabled)
        assertEquals(60, prefs.customBackgroundDimPercent)
        assertEquals(false, prefs.customBackgroundBlur)

        val old = BackupUtils.parseBackupData(
            """{"formatVersion":1,"preferences":{}}"""
        )
        assertTrue(old is BackupUtils.BackupParseResult.Ok)
        val oldPrefs = (old as BackupUtils.BackupParseResult.Ok).data.preferences!!
        assertEquals(null, oldPrefs.customBackgroundEnabled)
        assertEquals(null, oldPrefs.customBackgroundDimPercent)
        assertEquals(null, oldPrefs.customBackgroundBlur)
    }
}
