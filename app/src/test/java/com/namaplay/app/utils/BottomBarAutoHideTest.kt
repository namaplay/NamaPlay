package com.namaplay.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 51, item 5 — hide the bottom pill while scrolling down.
 *
 * These tests pin the pure hysteresis logic in [BottomBarScrollTracker]:
 * deltas are nested-scroll `available.y` values (negative = scrolling
 * down through content, positive = scrolling back up). The pill flips
 * only after a full threshold of travel in one direction, reversing
 * direction restarts the accumulation (jitter never flickers it), and
 * [BottomBarScrollTracker.show] always brings it back.
 */
class BottomBarAutoHideTest {

    private fun tracker() = BottomBarScrollTracker(thresholdPx = 100f)

    @Test
    fun `starts visible`() {
        assertTrue(tracker().visible)
    }

    @Test
    fun `small downward scroll does not hide`() {
        val tracker = tracker()
        assertTrue(tracker.onScroll(-40f))
        assertTrue(tracker.onScroll(-40f))
        assertTrue(tracker.visible)
    }

    @Test
    fun `cumulative downward scroll past threshold hides`() {
        val tracker = tracker()
        tracker.onScroll(-40f)
        tracker.onScroll(-40f)
        assertFalse(tracker.onScroll(-40f)) // 120 >= 100
        assertFalse(tracker.visible)
    }

    @Test
    fun `one big downward fling delta hides at once`() {
        assertFalse(tracker().onScroll(-250f))
    }

    @Test
    fun `small upward scroll does not show again - hysteresis`() {
        val tracker = tracker()
        tracker.onScroll(-150f)
        assertFalse(tracker.visible)
        assertFalse(tracker.onScroll(40f))
        assertFalse(tracker.onScroll(40f))
        assertFalse(tracker.visible)
    }

    @Test
    fun `cumulative upward scroll past threshold shows again`() {
        val tracker = tracker()
        tracker.onScroll(-150f)
        tracker.onScroll(40f)
        tracker.onScroll(40f)
        assertTrue(tracker.onScroll(40f)) // 120 >= 100
        assertTrue(tracker.visible)
    }

    @Test
    fun `long downward scroll does not make it harder to bring back`() {
        val tracker = tracker()
        repeat(20) { tracker.onScroll(-100f) }
        assertFalse(tracker.visible)
        // One threshold of upward travel is enough, not 20 thresholds.
        assertTrue(tracker.onScroll(100f))
    }

    @Test
    fun `back and forth jitter never flips it`() {
        val tracker = tracker()
        repeat(50) {
            assertTrue(tracker.onScroll(-30f))
            assertTrue(tracker.onScroll(30f))
        }
        assertTrue(tracker.visible)
    }

    @Test
    fun `reversing direction restarts accumulation`() {
        val tracker = tracker()
        tracker.onScroll(-90f) // almost hidden
        tracker.onScroll(10f) // reverse: accumulation restarts
        // 90 more down is not enough now (10 was discarded, not netted).
        assertTrue(tracker.onScroll(-90f))
        assertFalse(tracker.onScroll(-10f)) // 90 + 10 reaches the threshold
    }

    @Test
    fun `zero and horizontal-only deltas are ignored`() {
        val tracker = tracker()
        tracker.onScroll(-90f)
        assertTrue(tracker.onScroll(0f))
        // The zero did not reset the accumulation either.
        assertFalse(tracker.onScroll(-10f))
    }

    @Test
    fun `show forces visible and clears accumulated travel`() {
        val tracker = tracker()
        tracker.onScroll(-150f)
        assertFalse(tracker.visible)
        tracker.show()
        assertTrue(tracker.visible)
        // Travel from before the reset must not hide it again at once.
        assertTrue(tracker.onScroll(-90f))
        assertTrue(tracker.visible)
    }

    @Test
    fun `continued downward scroll while hidden stays hidden`() {
        val tracker = tracker()
        tracker.onScroll(-150f)
        repeat(10) { assertFalse(tracker.onScroll(-50f)) }
        assertFalse(tracker.visible)
    }

    @Test
    fun `upward scroll while visible stays visible and does not bank credit`() {
        val tracker = tracker()
        repeat(10) { assertTrue(tracker.onScroll(50f)) }
        // No banked upward credit: a threshold of downward travel hides.
        assertFalse(tracker.onScroll(-100f))
    }
}
