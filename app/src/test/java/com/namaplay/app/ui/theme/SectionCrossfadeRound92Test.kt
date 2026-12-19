package com.namaplay.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 92: soft crossfade + very slight rise. */
class SectionCrossfadeRound92Test {
    @Test fun alphaSoftNeverDim() {
        assertTrue(NamaMotion.SectionEnterStartAlpha in 0.80f..0.95f)
        assertEquals(NamaMotion.SectionEnterStartAlpha,
            NamaMotion.sectionEnterAlpha(0f), 0.001f)
        assertEquals(1f, NamaMotion.sectionEnterAlpha(1f), 0.001f)
        var prev = 0f
        for (i in 0..20) {
            val a = NamaMotion.sectionEnterAlpha(i / 20f)
            assertTrue(a >= prev && a in 0.80f..1f); prev = a
        }
    }
    @Test fun riseVerySlight() {
        assertTrue(NamaMotion.SectionEnterRiseDp in 2f..5f)
        assertEquals(0f, NamaMotion.sectionRiseOffsetPx(1f, 12f), 0.001f)
    }
}
