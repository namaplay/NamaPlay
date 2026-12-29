package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 80, item 8 — scroll-to-top carousel bounce: reaching
 * the carousel area, the page quickly bounced down then up
 * once. Cause: the round-79 leg scrolled a fixed 1.15x the
 * ESTIMATED remaining distance, then snapped if short. In
 * Explore, item 0 is one huge span (header + 296dp carousel +
 * Continue Watching + filters, ~850dp) but the estimate counts
 * it as one ~220dp poster row, so from the anchor ~1100dp was
 * estimated while ~1600dp remained: the glide eased to rest
 * inside the header/carousel area and the snap jumped the
 * last ~300-500dp in one frame.
 *
 * The leg is now velocity-driven off the remaining distance
 * re-read every frame (exact once item 0 is visible). These
 * tests simulate that frame loop against the pure profile in
 * [ScrollToTopLogic], including the moment the exact remaining
 * replaces the estimate mid-glide.
 */
class ScrollToTopCarouselBounceTest {

    /**
     * Simulate the glide frame loop (16ms frames). [revealAtMs]
     * / [revealedExtraDp] model item 0 entering the layout: the
     * exact remaining turns out that much larger than the
     * estimate the leg started with. Returns (frames, totalMs,
     * steps) and asserts the motion invariants inline.
     */
    private fun simulate(
        initialRemainingDp: Float,
        revealAtMs: Long = -1L,
        revealedExtraDp: Float = 0f
    ): Triple<Int, Long, List<Float>> {
        val deceleration =
            ScrollToTopLogic.glideDecelerationDpPerSec2(initialRemainingDp)
        var remaining = initialRemainingDp
        var revealed = false
        var elapsedMs = 0L
        val steps = mutableListOf<Float>()
        while (remaining > 0f) {
            if (!revealed && revealAtMs >= 0 && elapsedMs >= revealAtMs) {
                remaining += revealedExtraDp
                revealed = true
            }
            val step = ScrollToTopLogic.glideStepDp(
                remaining, deceleration, 16L)
            // Never overshoots the top (no pull-to-refresh push),
            // never stalls short of it (no snap needed).
            assertTrue(step > 0f)
            assertTrue(step <= remaining)
            steps += step
            remaining -= step
            elapsedMs += 16L
            assertTrue(elapsedMs <= 1500L)
        }
        assertEquals(0f, remaining, 0.001f)
        return Triple(steps.size, elapsedMs, steps)
    }

    @Test
    fun exploreCarouselLegLandsExactlyWithoutSnap() {
        // Anchor estimate 1100dp; when the header/carousel span
        // enters the layout the exact remaining is ~500dp more
        // than the estimate had left. The same motion must
        // absorb it and land exactly at the top, bounded.
        val (_, totalMs, steps) = simulate(
            initialRemainingDp = 1100f,
            revealAtMs = 160L,
            revealedExtraDp = 500f
        )
        assertTrue(totalMs in 250L..700L)
        // Speed cap: no frame step exceeds the capped speed.
        val maxStep = ScrollToTopLogic.MAX_GLIDE_SPEED_DP_PER_SEC *
            16f / 1000f
        assertTrue(steps.all { it <= maxStep + 0.01f })
        // No settle-then-jump: after the reveal the steps decay
        // smoothly to a small final step instead of ending on a
        // hundreds-of-dp snap.
        assertTrue(steps.last() < 20f)
    }

    @Test
    fun shortHopAndPlainLegLandExactly() {
        // Sections without a tall span (Favourites/Search) and
        // short hops: exact remaining throughout, same profile.
        val (_, shortMs, _) = simulate(320f)
        assertTrue(shortMs in 100L..400L)
        val (_, legMs, _) = simulate(1200f)
        assertTrue(legMs in 200L..600L)
    }

    @Test
    fun estimateOvershootCannotScrollPastTop() {
        // Where the estimate overshoots (small header), the
        // exact remaining is smaller; steps are capped at it,
        // so nothing scrolls past the top into pull-to-refresh.
        val deceleration =
            ScrollToTopLogic.glideDecelerationDpPerSec2(1100f)
        for (remaining in listOf(500f, 100f, 20f, 5f, 0.5f)) {
            val step = ScrollToTopLogic.glideStepDp(
                remaining, deceleration, 16L)
            assertTrue(step <= remaining)
        }
        assertEquals(
            0f,
            ScrollToTopLogic.glideStepDp(0f, deceleration, 16L),
            0.001f
        )
    }

    @Test
    fun hitchFrameDoesNotDoubleStep() {
        val deceleration =
            ScrollToTopLogic.glideDecelerationDpPerSec2(1200f)
        val hitch = ScrollToTopLogic.glideStepDp(
            1200f, deceleration, 250L)
        val clamped = ScrollToTopLogic.glideStepDp(
            1200f, deceleration, ScrollToTopLogic.MAX_GLIDE_FRAME_MS)
        assertEquals(clamped, hitch, 0.001f)
    }

    @Test
    fun exactRemainingFromItem0Offset() {
        // At the top item 0's offset is the before-content
        // padding (16dp at density 2.625 = 42px): nothing left.
        assertEquals(
            0f, ScrollToTopLogic.exactRemainingPx(42, 42), 0.001f)
        // Header span mostly above the viewport: offset -800px
        // means 842px still to scroll — the distance the old
        // pitch estimate missed.
        assertEquals(
            842f, ScrollToTopLogic.exactRemainingPx(-800, 42), 0.001f)
        // Exact wins over the estimate whenever it is known.
        assertEquals(
            842f, ScrollToTopLogic.remainingPx(842f, 300f), 0.001f)
        assertEquals(
            300f, ScrollToTopLogic.remainingPx(null, 300f), 0.001f)
    }

    @Test
    fun glideSpeedDecaysTowardTop() {
        val deceleration =
            ScrollToTopLogic.glideDecelerationDpPerSec2(1200f)
        val speeds = listOf(1200f, 800f, 400f, 100f, 25f).map {
            ScrollToTopLogic.glideSpeedDpPerSec(it, deceleration)
        }
        // Non-increasing: the speed cap flattens the first
        // values, then it decays strictly toward the top.
        assertTrue(speeds.zipWithNext().all { (a, b) -> a >= b })
        assertTrue(speeds.last() < speeds.first())
        assertTrue(
            speeds.first() <=
                ScrollToTopLogic.MAX_GLIDE_SPEED_DP_PER_SEC)
        assertEquals(
            0f,
            ScrollToTopLogic.glideSpeedDpPerSec(0f, deceleration),
            0.001f
        )
    }
}
