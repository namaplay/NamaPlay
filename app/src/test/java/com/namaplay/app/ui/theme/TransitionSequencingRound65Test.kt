package com.namaplay.app.ui.theme

import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 65, items 1+3 — full-screen transition sequencing.
 *
 * Jason reported the round-64 fade-through still showed the
 * sections lying over each other («هنوز کمی صفحات روی هم می
 * افتند») and the header trembling on section switches. Same-
 * level switches (sections, Explore tabs) are now instant cuts
 * with no spec to test; what remains testable is the forward /
 * back sequencing invariant that keeps the two screens from
 * ever being visible in the same frame: the incoming leg's
 * delay must be at least the outgoing leg's full duration, the
 * specs handed to the NavHost must actually carry those
 * timings, and both totals stay snappy (<= 200ms, back quicker
 * than forward). The header stability itself (pinned,
 * pixel-identical position, alpha never below 1 on a cut) is a
 * composition property with no UI-test harness in this repo.
 */
class TransitionSequencingRound65Test {

    @Test
    fun `forward enter starts only after exit has fully finished`() {
        assertTrue(
            "enter delay ${NamaMotion.ScreenEnterDelayMs}ms must cover " +
                "the whole ${NamaMotion.ScreenExitMs}ms exit, or both " +
                "screens are visible at once",
            NamaMotion.ScreenEnterDelayMs >= NamaMotion.ScreenExitMs
        )
    }

    @Test
    fun `pop enter starts only after pop exit has fully finished`() {
        assertTrue(
            "pop enter delay ${NamaMotion.PopEnterDelayMs}ms must cover " +
                "the whole ${NamaMotion.PopExitMs}ms pop exit, or the " +
                "list shows through the sinking details page",
            NamaMotion.PopEnterDelayMs >= NamaMotion.PopExitMs
        )
    }

    @Test
    fun `specs carry the sequenced timings`() {
        val screenEnter = NamaMotion.screenEnter<Float>() as TweenSpec<Float>
        assertEquals(NamaMotion.ScreenEnterMs, screenEnter.durationMillis)
        assertEquals(NamaMotion.ScreenEnterDelayMs, screenEnter.delay)

        val screenExit = NamaMotion.screenExit() as TweenSpec<Float>
        assertEquals(NamaMotion.ScreenExitMs, screenExit.durationMillis)
        assertEquals(0, screenExit.delay)

        val popEnter = NamaMotion.popEnter() as TweenSpec<Float>
        assertEquals(NamaMotion.PopEnterMs, popEnter.durationMillis)
        assertEquals(NamaMotion.PopEnterDelayMs, popEnter.delay)

        val popExit = NamaMotion.popExit<Float>() as TweenSpec<Float>
        assertEquals(NamaMotion.PopExitMs, popExit.durationMillis)
        assertEquals(0, popExit.delay)
    }

    @Test
    fun `totals stay snappy and back is quicker than forward`() {
        val forwardTotal = NamaMotion.ScreenEnterDelayMs + NamaMotion.ScreenEnterMs
        val popTotal = NamaMotion.PopEnterDelayMs + NamaMotion.PopEnterMs
        assertTrue("forward total ${forwardTotal}ms", forwardTotal <= 200)
        assertTrue("pop total ${popTotal}ms", popTotal <= 200)
        assertTrue(
            "back (${popTotal}ms) must settle quicker than forward " +
                "(${forwardTotal}ms)",
            popTotal < forwardTotal
        )
    }

    @Test
    fun `no leg is degenerate`() {
        // A zero exit would make the sequencing vacuous and the
        // tap feel unanswered; a zero enter would pop the new
        // screen in after the delay instead of arriving.
        assertTrue(NamaMotion.ScreenExitMs > 0)
        assertTrue(NamaMotion.ScreenEnterMs > 0)
        assertTrue(NamaMotion.PopExitMs > 0)
        assertTrue(NamaMotion.PopEnterMs > 0)
    }
}
