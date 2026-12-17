package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 76, items 8+9 — settings text that must show in full:
 * the sub-page header title («تنظیمات پخش‌کننده ویدیو» wrapped
 * with «ویدیو» alone on line two) and choice-chip labels
 * («بدون برچسب» clipped to «دون برچسب»). Both now auto-fit on
 * one line via [fittedFontSizeSp]; these tests pin the maths.
 */
class SettingsTextFitRound76Test {

    @Test
    fun fitsUnchangedWhenAlreadyInsideWidth() {
        assertEquals(24f, fittedFontSizeSp(24f, 200f, 230f, 16f), 0.001f)
        assertEquals(12f, fittedFontSizeSp(12f, 78f, 78f, 9f), 0.001f)
    }

    @Test
    fun shrinksProportionallyWhenTooWide() {
        // Header title measured 276px in a 230px slot at 24sp.
        assertEquals(20f, fittedFontSizeSp(24f, 276f, 230f, 16f), 0.001f)
        // Chip label measured 96px in an 80px chip at 12sp.
        assertEquals(10f, fittedFontSizeSp(12f, 96f, 80f, 9f), 0.001f)
    }

    @Test
    fun neverBelowMinimumOrAboveBase() {
        assertEquals(16f, fittedFontSizeSp(24f, 1000f, 100f, 16f), 0.001f)
        assertEquals(9f, fittedFontSizeSp(12f, 1000f, 100f, 9f), 0.001f)
        // A minimum above the base cannot grow the text.
        assertEquals(12f, fittedFontSizeSp(12f, 1000f, 100f, 20f), 0.001f)
    }

    @Test
    fun degenerateMeasurementsKeepBaseSize() {
        assertEquals(24f, fittedFontSizeSp(24f, 0f, 230f, 16f), 0.001f)
        assertEquals(24f, fittedFontSizeSp(24f, 200f, 0f, 16f), 0.001f)
        assertEquals(0f, fittedFontSizeSp(0f, 200f, 230f, 16f), 0.001f)
    }
}
