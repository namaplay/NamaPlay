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
 * actually playing at the moment the timer launched or expired: the
 * deadline loop must postpone, never give up.
 *
 * Round 88: a buffering stall (`playWhenReady` true, not actually
 * playing) hides the controls instead of force-showing them for the
 * whole stall, and the auto-hide deadline may hide controls a tap
 * showed during a stall. Genuine pause/ended still show them;
 * locked, an open panel/dialog, scrubbing, a double-tap seek,
 * hold-for-speed and an error/retry keep the current visibility.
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
    fun `canHide false at the deadline postpones the hide instead of killing the timer`() = runTest {
        // Regression: the old timer returned for good when hiding was
        // not allowed at launch/expiry. Since round 88 buffering
        // alone allows hiding, so this now models an ended/idle or
        // error phase clearing at 5s with no new interaction; the
        // hide must follow as soon as hiding is allowed again.
        var hideAllowed = false
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { true },
                canHide = { hideAllowed },
                hide = { hiddenAtMs = testScheduler.currentTime },
                nowNanos = { testScheduler.currentTime * 1_000_000L }
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(null, hiddenAtMs)
        hideAllowed = true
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
        // PiP exit / tap during a stall: the last interaction is
        // ancient, but the controls must not hide in the frame they
        // appear.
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

    // ---- Round 88: buffering decisions ----

    private fun buffering(
        playWhenReady: Boolean = true,
        isLocked: Boolean = false,
        isPanelOrDialogOpen: Boolean = false,
        isScrubbing: Boolean = false,
        isDoubleTapSeekActive: Boolean = false,
        isHoldingForSpeed: Boolean = false,
        hasPlayerError: Boolean = false,
        isRetrying: Boolean = false
    ) = bufferingControlsDecision(
        playWhenReady, isLocked, isPanelOrDialogOpen, isScrubbing,
        isDoubleTapSeekActive, isHoldingForSpeed, hasPlayerError, isRetrying
    )

    private fun stoppedPlaying(
        playWhenReady: Boolean = true,
        phase: ControlsPlaybackPhase = ControlsPlaybackPhase.BUFFERING,
        isLocked: Boolean = false,
        isPanelOrDialogOpen: Boolean = false,
        isScrubbing: Boolean = false,
        isDoubleTapSeekActive: Boolean = false,
        isHoldingForSpeed: Boolean = false,
        hasPlayerError: Boolean = false,
        isRetrying: Boolean = false
    ) = stoppedPlayingControlsDecision(
        playWhenReady, phase, isLocked, isPanelOrDialogOpen, isScrubbing,
        isDoubleTapSeekActive, isHoldingForSpeed, hasPlayerError, isRetrying
    )

    @Test
    fun `buffering stall with playWhenReady hides the controls`() {
        assertEquals(ControlsVisibilityDecision.HIDE, buffering())
        // Same stall seen through onIsPlayingChanged(false).
        assertEquals(ControlsVisibilityDecision.HIDE, stoppedPlaying())
    }

    @Test
    fun `genuine pause shows the controls`() {
        // Buffering while paused (seek while paused) and the plain
        // pause transition both show; only a stall hides.
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            buffering(playWhenReady = false)
        )
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            stoppedPlaying(
                playWhenReady = false,
                phase = ControlsPlaybackPhase.READY
            )
        )
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            stoppedPlaying(playWhenReady = false)
        )
    }

    @Test
    fun `ended and idle still show the controls`() {
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            stoppedPlaying(phase = ControlsPlaybackPhase.ENDED)
        )
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            stoppedPlaying(phase = ControlsPlaybackPhase.IDLE)
        )
        // Suppression (ready, playWhenReady true, not playing) too.
        assertEquals(
            ControlsVisibilityDecision.SHOW,
            stoppedPlaying(phase = ControlsPlaybackPhase.READY)
        )
    }

    @Test
    fun `stall keeps visibility while locked panel scrubbing or holding`() {
        assertEquals(
            ControlsVisibilityDecision.KEEP, buffering(isLocked = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(isPanelOrDialogOpen = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP, buffering(isScrubbing = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(isHoldingForSpeed = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP, stoppedPlaying(isLocked = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            stoppedPlaying(isPanelOrDialogOpen = true)
        )
        // A stall must not pop the lock icon while paused either.
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(playWhenReady = false, isLocked = true)
        )
    }

    @Test
    fun `double-tap seek rebuffer neither pops nor drops the controls`() {
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(isDoubleTapSeekActive = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            stoppedPlaying(isDoubleTapSeekActive = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            stoppedPlaying(
                playWhenReady = false, isDoubleTapSeekActive = true
            )
        )
    }

    @Test
    fun `error and retry paths are untouched by buffering`() {
        // Manual/auto retry: error still set, retry in flight, the
        // player rebuffers — controls and the retrying label stay.
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(hasPlayerError = true, isRetrying = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            buffering(isRetrying = true)
        )
        assertEquals(
            ControlsVisibilityDecision.KEEP,
            stoppedPlaying(
                phase = ControlsPlaybackPhase.IDLE,
                hasPlayerError = true,
                isRetrying = true
            )
        )
    }

    @Test
    fun `auto-hide is allowed during a stall but not paused ended or error`() {
        assertTrue(
            canAutoHideControls(
                playWhenReady = true,
                phase = ControlsPlaybackPhase.BUFFERING,
                hasPlayerError = false,
                isRetrying = false
            )
        )
        assertTrue(
            canAutoHideControls(
                playWhenReady = true,
                phase = ControlsPlaybackPhase.READY,
                hasPlayerError = false,
                isRetrying = false
            )
        )
        assertFalse(
            canAutoHideControls(
                playWhenReady = false,
                phase = ControlsPlaybackPhase.BUFFERING,
                hasPlayerError = false,
                isRetrying = false
            )
        )
        assertFalse(
            canAutoHideControls(
                playWhenReady = true,
                phase = ControlsPlaybackPhase.ENDED,
                hasPlayerError = false,
                isRetrying = false
            )
        )
        assertFalse(
            canAutoHideControls(
                playWhenReady = true,
                phase = ControlsPlaybackPhase.IDLE,
                hasPlayerError = false,
                isRetrying = false
            )
        )
        assertFalse(
            canAutoHideControls(
                playWhenReady = true,
                phase = ControlsPlaybackPhase.BUFFERING,
                hasPlayerError = true,
                isRetrying = true
            )
        )
    }

    @Test
    fun `tap during a stall shows then auto-hides while still buffering`() = runTest {
        // The tap itself is the gesture handler (showControls toggle
        // + markInteraction, untouched); this models what follows:
        // still buffering at the deadline, the controls hide again
        // instead of staying up for the whole stall.
        var hiddenAtMs: Long? = null
        backgroundScope.launch {
            awaitControlsAutoHide(
                lastInteractionNanos = { 0L },
                isActive = { true },
                canHide = {
                    canAutoHideControls(
                        playWhenReady = true,
                        phase = ControlsPlaybackPhase.BUFFERING,
                        hasPlayerError = false,
                        isRetrying = false
                    )
                },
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
}
