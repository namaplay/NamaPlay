package com.namaplay.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 51, item 3: controls shown by a tap must hide again after
 * [CONTROLS_AUTO_HIDE_DELAY_MS] of no interaction while playing, and
 * must stay while paused / a panel is open / an error is showing
 * (modelled here by `isActive` going false). The regression case is
 * the old one-shot timer dying when the player was momentarily not
 * actually playing (buffering) at the moment the timer launched or
 * expired: the deadline loop must postpone, never give up.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerControlsAutoHideTest {

    @Test
    fun `hides after the delay with no interaction, not before`() = runTest {
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { true },
                canHide = { true },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 1)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(CONTROLS_AUTO_HIDE_DELAY_MS, hiddenAtMs)
    }

    @Test
    fun `an interaction during the countdown pushes the hide out a full delay`() = runTest {
        var lastInteractionMs = 0L
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { lastInteractionMs * 1_000_000L },
                isActive = { true },
                canHide = { true },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        // Tap again 1.5s in: the original deadline must not hide.
        advanceTimeBy(1_500)
        lastInteractionMs = 1_500
        advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 1)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1_500 + CONTROLS_AUTO_HIDE_DELAY_MS, hiddenAtMs)
    }

    @Test
    fun `buffering at the deadline postpones the hide instead of killing the timer`() = runTest {
        // Regression: the old timer returned for good when the player
        // was not actually playing at launch/expiry, so a tap during a
        // stall left the controls up. Playback resumes at 5s with no
        // new interaction; the hide must follow as soon as the player
        // is really playing again.
        var playing = false
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { true },
                canHide = { playing },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        playing = true
        advanceTimeBy(CONTROLS_AUTO_HIDE_POLL_MS)
        runCurrent()
        assertTrue(hiddenAtMs != null)
        assertTrue(hiddenAtMs!! <= 5_000 + CONTROLS_AUTO_HIDE_POLL_MS)
    }

    @Test
    fun `resume marking the interaction grants a full delay after a stall`() = runTest {
        // The player listener marks an interaction when playback
        // resumes, so after a stall the controls stay for one full
        // delay from the resume, then hide.
        var playing = false
        var lastInteractionMs = 0L
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { lastInteractionMs * 1_000_000L },
                isActive = { true },
                canHide = { playing },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(5_000)
        playing = true
        lastInteractionMs = 5_000
        advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 1)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(5_000 + CONTROLS_AUTO_HIDE_DELAY_MS, hiddenAtMs)
    }

    @Test
    fun `inactive from the start never hides and returns`() = runTest {
        // Paused, a panel/dialog open, or an error showing: the call
        // site relaunches the effect when the condition clears, so
        // returning here is correct — but it must never hide.
        var hidden = false
        val job = backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { false },
                canHide = { true },
                hide = { hidden = true },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(60_000)
        runCurrent()
        assertFalse(hidden)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `going inactive mid-countdown cancels the hide`() = runTest {
        var active = true
        var hidden = false
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { active },
                canHide = { true },
                hide = { hidden = true },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(1_000)
        active = false // e.g. user paused, or opened the settings panel
        advanceTimeBy(60_000)
        runCurrent()
        assertFalse(hidden)
    }

    @Test
    fun `controls force-shown long after the last interaction get a full delay`() = runTest {
        // Stall pop / PiP exit: the last interaction is ancient, but
        // the controls must not hide in the frame they appear.
        var hiddenAtMs: Long? = null
        advanceTimeBy(120_000)
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { true },
                canHide = { true },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 1)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(120_000 + CONTROLS_AUTO_HIDE_DELAY_MS, hiddenAtMs)
    }
}
