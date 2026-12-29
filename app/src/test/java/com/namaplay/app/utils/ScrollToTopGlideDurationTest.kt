package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 78, item 3 — scroll-to-top glide duration: fast for a
 * short hop, distance-aware as the section gets deeper, and
 * hard-capped so a very deep grid still flies back instead of
 * trudging (the old animateScrollToItem default spec grew
 * without bound and felt stiff/slow).
 */
class ScrollToTopGlideDurationTest {

    @Test
    fun shortHopIsQuick() {
        // Just past the show threshold: well under a third of a
        // second, never below the floor.
        assertEquals(
            ScrollToTopLogic.MIN_DURATION_MS,
            ScrollToTopLogic.durationMs(0f)
        )
        assertEquals(
            ScrollToTopLogic.MIN_DURATION_MS,
            ScrollToTopLogic.durationMs(-100f)
        )
        assertTrue(ScrollToTopLogic.durationMs(320f) < 250)
    }

    @Test
    fun durationGrowsWithDistance() {
        val distances = listOf(320f, 800f, 1500f, 2500f)
        val durations = distances.map { ScrollToTopLogic.durationMs(it) }
        assertEquals(durations.sorted(), durations)
        assertTrue(durations.first() < durations.last())
    }

    @Test
    fun deepScrollIsCapped() {
        // However deep, the trip back never exceeds the cap.
        assertEquals(
            ScrollToTopLogic.MAX_DURATION_MS,
            ScrollToTopLogic.durationMs(10_000f)
        )
        assertEquals(
            ScrollToTopLogic.MAX_DURATION_MS,
            ScrollToTopLogic.durationMs(1_000_000f)
        )
        assertTrue(ScrollToTopLogic.MAX_DURATION_MS <= 450)
    }
}
