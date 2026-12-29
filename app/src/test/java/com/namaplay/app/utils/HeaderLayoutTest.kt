package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 89 — equal-gap header layout. SUPERSEDED in
 * round 90: Jason rejected equal gaps (logo off-centre,
 * language/theme unclustered) and asked for the original
 * arrangement as fixed slots in every permutation
 * (HeaderFixedSlotsTest pins all 24). The
 * equal-gap assertions that lived here are obsolete;
 * what remains pins that the resting layout is NOT
 * equal-gap: the default pill is the original one.
 */
class HeaderLayoutTest {

    private val eps = 0.01f

    @Test
    fun equalGapLayoutSupersededByOriginalSlots() {
        val width = 364f
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, width)
        // Logo centred, buttons clustered 8dp apart — the
        // gaps are the original unequal ones, not (364-203)/3.
        assertEquals(0f, starts.getValue("logo"), eps)
        assertEquals(56f, starts.getValue("title"), eps)
        assertEquals(
            8f,
            starts.getValue("theme") -
                (starts.getValue("language") + 40f), eps)
        val equalGap = (width - 203f) / 3f
        assertTrue(
            kotlin.math.abs(
                starts.getValue("title") - (48f + equalGap)) > 1f)
    }
}
