package com.namaplay.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 92 softening, round 111: alpha exactly 1 (no header dim), rise only. */
class SectionCrossfadeRound92Test {
    @Test fun alphaSoftNeverDim() {
        // Round 111: 0.88 still dimmed the header inside the
        // destination layer; alpha is exactly 1 throughout.
        assertEquals(1f, NamaMotion.SectionEnterStartAlpha, 0f)
        for (i in 0..20) {
            assertEquals(1f, NamaMotion.sectionEnterAlpha(i / 20f), 0f)
        }
    }
    @Test fun riseVerySlight() {
        assertTrue(NamaMotion.SectionEnterRiseDp in 2f..5f)
        assertEquals(0f, NamaMotion.sectionRiseOffsetPx(1f, 12f), 0.001f)
    }
}
