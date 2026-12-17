package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 82, item 7 — header drag was difficult to start:
 * per-element detectDragGesturesAfterLongPress needed a
 * ~500ms perfectly-still hold on the element's own small
 * bounds. Pickup is now pill-level (MainSectionHeader): a
 * [HeaderOrderLogic.PICKUP_MS] hold anywhere on the pill
 * grabs the nearest element by physical centre, tolerating
 * [HeaderOrderLogic.PICKUP_SLOP_FACTOR] × touch-slop drift,
 * with the extra action's slot excluded.
 *
 * Physical centres make RTL and LTR the same math; these
 * tests pin both edges in both directions (the skill's
 * drag-at-both-edges rule), gaps, ties and the exclusion.
 */
class HeaderPickupRound82Test {

    // LTR pill 1000px: title start, logo centre, language and
    // theme cluster at the end (default order).
    private val ltrCenters = mapOf(
        HeaderOrderLogic.TITLE to 120f,
        HeaderOrderLogic.LOGO to 500f,
        HeaderOrderLogic.LANGUAGE to 880f,
        HeaderOrderLogic.THEME to 960f
    )

    // RTL: the same logical order mirrored physically — title
    // at the right edge, theme at the left.
    private val rtlCenters = mapOf(
        HeaderOrderLogic.TITLE to 880f,
        HeaderOrderLogic.LOGO to 500f,
        HeaderOrderLogic.LANGUAGE to 120f,
        HeaderOrderLogic.THEME to 40f
    )

    @Test
    fun `pickup is quicker and more tolerant than the old hold`() {
        assertTrue(HeaderOrderLogic.PICKUP_MS in 250L..350L)
        assertTrue(HeaderOrderLogic.PICKUP_SLOP_FACTOR > 1f)
    }

    @Test
    fun `press on an element grabs that element`() {
        for ((id, center) in ltrCenters) {
            assertEquals(id, HeaderOrderLogic.nearestElementId(ltrCenters, center))
        }
        for ((id, center) in rtlCenters) {
            assertEquals(id, HeaderOrderLogic.nearestElementId(rtlCenters, center))
        }
    }

    @Test
    fun `press in a gap grabs the nearest element`() {
        // Between title and logo, closer to the logo.
        assertEquals(
            HeaderOrderLogic.LOGO,
            HeaderOrderLogic.nearestElementId(ltrCenters, 380f)
        )
        // Empty segment between logo and cluster, closer to logo.
        assertEquals(
            HeaderOrderLogic.LOGO,
            HeaderOrderLogic.nearestElementId(ltrCenters, 640f)
        )
        assertEquals(
            HeaderOrderLogic.LANGUAGE,
            HeaderOrderLogic.nearestElementId(ltrCenters, 780f)
        )
    }

    @Test
    fun `both pill edges grab the end element in LTR and RTL`() {
        // LTR: left edge = title, right edge = theme.
        assertEquals(
            HeaderOrderLogic.TITLE,
            HeaderOrderLogic.nearestElementId(ltrCenters, 0f)
        )
        assertEquals(
            HeaderOrderLogic.THEME,
            HeaderOrderLogic.nearestElementId(ltrCenters, 1000f)
        )
        // RTL: right edge = title, left edge = theme.
        assertEquals(
            HeaderOrderLogic.TITLE,
            HeaderOrderLogic.nearestElementId(rtlCenters, 1000f)
        )
        assertEquals(
            HeaderOrderLogic.THEME,
            HeaderOrderLogic.nearestElementId(rtlCenters, 0f)
        )
    }

    @Test
    fun `tie resolves deterministically and empty is null`() {
        val tied = mapOf(
            HeaderOrderLogic.LOGO to 400f,
            HeaderOrderLogic.TITLE to 600f
        )
        // Equidistant: DEFAULT_ORDER puts title first.
        assertEquals(
            HeaderOrderLogic.TITLE,
            HeaderOrderLogic.nearestElementId(tied, 500f)
        )
        assertNull(HeaderOrderLogic.nearestElementId(emptyMap(), 500f))
    }

    @Test
    fun `extra action slot is excluded from pickup`() {
        // Help button occupying 700..740 physical.
        assertTrue(HeaderOrderLogic.isInExtraSlot(720f, 700f, 40f))
        assertTrue(HeaderOrderLogic.isInExtraSlot(700f, 700f, 40f))
        assertTrue(HeaderOrderLogic.isInExtraSlot(740f, 700f, 40f))
        assertFalse(HeaderOrderLogic.isInExtraSlot(699f, 700f, 40f))
        assertFalse(HeaderOrderLogic.isInExtraSlot(741f, 700f, 40f))
        // No extra action shown: nothing is excluded.
        assertFalse(HeaderOrderLogic.isInExtraSlot(720f, 0f, 0f))
    }
}
