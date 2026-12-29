package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 79, item 1 — scroll-to-top still laggy/stuttery after
 * round 78 capped the tween duration. The frame cost was the
 * problem: one tween over the whole distance composes a new
 * viewport of poster cards (and starts their image loads) every
 * frame deep in a grid. The animated distance is now bounded:
 * deep trips jump instantly to an anchor and glide only the
 * bounded remainder in one leg, no correction legs.
 */
class ScrollToTopBoundedGlideTest {

    @Test
    fun shortHopsAnimateWholeDeepTripsJump() {
        assertFalse(ScrollToTopLogic.needsJump(0f))
        assertFalse(ScrollToTopLogic.needsJump(320f))
        assertFalse(
            ScrollToTopLogic.needsJump(
                ScrollToTopLogic.MAX_ANIMATED_DISTANCE_DP))
        assertTrue(
            ScrollToTopLogic.needsJump(
                ScrollToTopLogic.MAX_ANIMATED_DISTANCE_DP + 1f))
        assertTrue(ScrollToTopLogic.needsJump(40_000f))
    }

    @Test
    fun anchorLegIsShorterThanTheAnimatedBound() {
        // After the jump the glide covers the anchor leg, which
        // must itself be inside the animated bound — otherwise
        // the jump would land still too far out and the leg
        // would stutter like round 78.
        assertTrue(
            ScrollToTopLogic.ANCHOR_LEG_DP <
                ScrollToTopLogic.MAX_ANIMATED_DISTANCE_DP)
        assertFalse(ScrollToTopLogic.needsJump(
            ScrollToTopLogic.ANCHOR_LEG_DP))
    }

    @Test
    fun legDurationIsBoundedHoweverDeep() {
        // Whole trip = instant jump + one leg, so even a huge
        // distance finishes within the anchor leg's duration —
        // no correction legs stacking extra time (round 78 could
        // reach ~810ms with two corrections).
        val deep = ScrollToTopLogic.legDurationMs(1_000_000f)
        assertEquals(
            ScrollToTopLogic.durationMs(ScrollToTopLogic.ANCHOR_LEG_DP),
            deep)
        assertTrue(deep <= 350)
        // Short hops keep the round-78 distance-aware duration.
        assertEquals(
            ScrollToTopLogic.durationMs(320f),
            ScrollToTopLogic.legDurationMs(320f))
        assertTrue(
            ScrollToTopLogic.legDurationMs(320f) <
                ScrollToTopLogic.legDurationMs(1200f))
    }

    @Test
    fun anchorUnitsCoverTheAnchorLeg() {
        // Poster row pitch 260px at density 2.625 (A26-class):
        // anchor rows × pitch ≈ ANCHOR_LEG_DP in px, never 0.
        val pxPerDp = 2.625f
        val pitchPx = 260f
        val units = ScrollToTopLogic.anchorUnits(pitchPx, pxPerDp)
        assertTrue(units >= 1)
        val coveredDp = units * pitchPx / pxPerDp
        assertTrue(coveredDp <= ScrollToTopLogic.ANCHOR_LEG_DP)
        assertTrue(
            coveredDp > ScrollToTopLogic.ANCHOR_LEG_DP -
                pitchPx / pxPerDp)
        // Tall items: still at least one unit of travel.
        assertEquals(1, ScrollToTopLogic.anchorUnits(10_000f, pxPerDp))
        // Unknown pitch/density: no anchor (animate whole).
        assertEquals(0, ScrollToTopLogic.anchorUnits(0f, pxPerDp))
        assertEquals(0, ScrollToTopLogic.anchorUnits(pitchPx, 0f))
    }

    // Round 80, item 8 superseded the 1.15x overshoot leg: in
    // Explore the estimate undershoots by far more than 15%
    // (the tall header/carousel span counts as one poster row),
    // so the leg stopped short inside the carousel and snapped.
    // The velocity-driven exact-remaining glide is pinned in
    // ScrollToTopCarouselBounceTest.
}
