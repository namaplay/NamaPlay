package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 50, item 1: the player seek bar is always left-to-right, in
 * every UI language (current time left, total duration right, progress
 * growing rightward — Persian matches English). These tests pin the
 * physical mapping behind that: the bar's left edge is position 0 and
 * its right edge is the full duration, with scrub positions clamped
 * to the bar, and TV step-seeking clamped to the duration.
 */
class PlayerSeekBarTest {

    @Test
    fun `left edge is zero and right edge is the full duration`() {
        assertEquals(0L, seekPosition(0f, 1_000f, 60_000L))
        assertEquals(60_000L, seekPosition(1_000f, 1_000f, 60_000L))
        assertEquals(30_000L, seekPosition(500f, 1_000f, 60_000L))
        assertEquals(15_000L, seekPosition(250f, 1_000f, 60_000L))
    }

    @Test
    fun `scrubbing past either end clamps to the bar`() {
        assertEquals(0L, seekPosition(-50f, 1_000f, 60_000L))
        assertEquals(60_000L, seekPosition(1_050f, 1_000f, 60_000L))
    }

    @Test
    fun `unmeasured bar or unknown duration seeks nowhere`() {
        assertEquals(0L, seekPosition(500f, 0f, 60_000L))
        assertEquals(0L, seekPosition(500f, 1_000f, 0L))
        assertEquals(0L, seekPosition(500f, 1_000f, -1L))
    }

    /**
     * Round 74, item 3: the thumb is slightly larger than before
     * (6dp/8.5dp radii) in both states, grows while scrubbing, and
     * even with its 5dp scrub halo fits the unchanged 40dp canvas,
     * so the player footer does not grow. The ring/disc colour is
     * the [PlayerSeekBar] `color` argument itself (the user's
     * progress colour) — canvas painting, not unit-testable here.
     */
    @Test
    fun `thumb is slightly larger and fits the 40dp bar`() {
        assertEquals(7.5f, SEEK_THUMB_REST_RADIUS_DP, 0f)
        assertEquals(10f, SEEK_THUMB_DRAGGING_RADIUS_DP, 0f)
        assertTrue(SEEK_THUMB_REST_RADIUS_DP > 6f)
        assertTrue(SEEK_THUMB_DRAGGING_RADIUS_DP > 8.5f)
        assertTrue(SEEK_THUMB_DRAGGING_RADIUS_DP > SEEK_THUMB_REST_RADIUS_DP)
        // Dragging disc + 5dp halo, doubled, within the 40dp canvas.
        assertTrue((SEEK_THUMB_DRAGGING_RADIUS_DP + 5f) * 2f <= 40f)
    }

    @Test
    fun `step seeking moves by the step and clamps to the duration`() {
        assertEquals(20_000L, steppedSeekPosition(10_000L, 60_000L, 10_000L, forward = true))
        assertEquals(0L, steppedSeekPosition(10_000L, 60_000L, 10_000L, forward = false))
        assertEquals(60_000L, steppedSeekPosition(55_000L, 60_000L, 10_000L, forward = true))
        assertEquals(0L, steppedSeekPosition(5_000L, 60_000L, 10_000L, forward = false))
        assertEquals(0L, steppedSeekPosition(5_000L, 0L, 10_000L, forward = true))
    }
}
