package com.namaplay.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 60, item 2 — scrub boundary hysteresis (see
 * [scrubTargetIndex] in BottomNavigation.kt). Dragging on the
 * selected home tab with wobble across its edge used to bounce
 * navigation away and back, flashing the content blank; a
 * neighbour now only takes over once the finger is 28% of a tab
 * width into it.
 *
 * Geometry: 400px row, 4 tabs of 100px. LTR logical slots run
 * left→right; RTL mirrors them (logical 0 = home at physical
 * right, x 300–400).
 */
class Round60ScrubHysteresisTest {

    @Test
    fun wobbleAcrossBoundaryKeepsCurrentTabLtr() {
        // Current tab 0, finger 10px into tab 1: no switch.
        assertEquals(0, scrubTargetIndex(110f, 400f, 4, isRtl = false, currentIndex = 0))
        // 27px in: still inside the hysteresis band.
        assertEquals(0, scrubTargetIndex(127f, 400f, 4, isRtl = false, currentIndex = 0))
        // Back inside tab 0: obviously stays.
        assertEquals(0, scrubTargetIndex(95f, 400f, 4, isRtl = false, currentIndex = 0))
    }

    @Test
    fun deliberateDragIntoNeighbourSwitchesLtr() {
        assertEquals(1, scrubTargetIndex(128f, 400f, 4, isRtl = false, currentIndex = 0))
        assertEquals(1, scrubTargetIndex(180f, 400f, 4, isRtl = false, currentIndex = 0))
        // And back: from tab 1, 28px into tab 0 switches home again.
        assertEquals(0, scrubTargetIndex(72f, 400f, 4, isRtl = false, currentIndex = 1))
        assertEquals(1, scrubTargetIndex(90f, 400f, 4, isRtl = false, currentIndex = 1))
    }

    @Test
    fun rtlHomeTabWobbleKeepsHome() {
        // RTL: home (logical 0) occupies x 300–400, next tab x 200–300.
        // Finger dragged left 10px past home's edge: still home.
        assertEquals(0, scrubTargetIndex(290f, 400f, 4, isRtl = true, currentIndex = 0))
        // 28px past the edge: switches to logical 1.
        assertEquals(1, scrubTargetIndex(272f, 400f, 4, isRtl = true, currentIndex = 0))
        // From logical 1 back toward home: wobble keeps 1, depth switches.
        assertEquals(1, scrubTargetIndex(310f, 400f, 4, isRtl = true, currentIndex = 1))
        assertEquals(0, scrubTargetIndex(328f, 400f, 4, isRtl = true, currentIndex = 1))
    }

    @Test
    fun fastFlickAcrossBarSwitchesImmediately() {
        // More than one tab away: no hysteresis delay.
        assertEquals(2, scrubTargetIndex(205f, 400f, 4, isRtl = false, currentIndex = 0))
        assertEquals(3, scrubTargetIndex(5f, 400f, 4, isRtl = true, currentIndex = 0))
    }

    @Test
    fun edgesAndDegenerateInputsClamp() {
        assertEquals(0, scrubTargetIndex(-50f, 400f, 4, isRtl = false, currentIndex = 0))
        assertEquals(3, scrubTargetIndex(900f, 400f, 4, isRtl = false, currentIndex = 2))
        assertEquals(0, scrubTargetIndex(100f, 0f, 4, isRtl = false, currentIndex = 0))
        assertEquals(0, scrubTargetIndex(100f, 400f, 0, isRtl = false, currentIndex = 0))
    }
}
