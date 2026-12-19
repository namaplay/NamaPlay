package com.namaplay.app

import kotlinx.coroutines.delay

internal const val CONTROLS_AUTO_HIDE_DELAY_MS = 2_000L
internal const val CONTROLS_AUTO_HIDE_POLL_MS = 250L

/** What a player event should do to the controls overlay. */
internal enum class ControlsVisibilityDecision { SHOW, HIDE, KEEP }

/** Playback phase, mapped from Media3 states at the call site. */
internal enum class ControlsPlaybackPhase { BUFFERING, READY, ENDED, IDLE }

/**
 * Round 88 — buffering must not keep the controls up for the whole
 * stall. A stall is `playWhenReady` still true while the player is
 * not actually playing: the centre spinner is the feedback, so the
 * overlay hides. It only stays as it is when something the user is
 * actively using needs it — the lock icon while locked, an open
 * panel/dialog, scrubbing, a double-tap seek (whose rebuffer must
 * neither pop nor drop the controls), or a hold-for-speed gesture —
 * and it is never touched while an error/retry is in flight, whose
 * own paths show the controls and the retrying label. Buffering
 * while genuinely paused (`playWhenReady` false, e.g. a seek while
 * paused) shows the controls, unless a blocker above says keep the
 * current visibility (a stall must not pop the lock icon either).
 * A tap during the stall still shows the controls; the auto-hide
 * deadline then hides them again even if still buffering (see
 * [canAutoHideControls]).
 */
internal fun bufferingControlsDecision(
    playWhenReady: Boolean,
    isLocked: Boolean,
    isPanelOrDialogOpen: Boolean,
    isScrubbing: Boolean,
    isDoubleTapSeekActive: Boolean,
    isHoldingForSpeed: Boolean,
    hasPlayerError: Boolean,
    isRetrying: Boolean
): ControlsVisibilityDecision = when {
    hasPlayerError || isRetrying -> ControlsVisibilityDecision.KEEP
    isLocked || isPanelOrDialogOpen || isScrubbing ||
        isDoubleTapSeekActive || isHoldingForSpeed ->
        ControlsVisibilityDecision.KEEP
    playWhenReady -> ControlsVisibilityDecision.HIDE
    else -> ControlsVisibilityDecision.SHOW
}

/**
 * `onIsPlayingChanged(false)` fires for a genuine pause, a buffering
 * stall, the end of the media, an error and a suppression alike —
 * only the stall hides the controls. Everything else keeps the old
 * behaviour: pause/ended/idle/suppressed show them (the ENDED and
 * error handlers also show them), while an error/retry in flight
 * and a double-tap seek leave visibility exactly as it is.
 */
internal fun stoppedPlayingControlsDecision(
    playWhenReady: Boolean,
    phase: ControlsPlaybackPhase,
    isLocked: Boolean,
    isPanelOrDialogOpen: Boolean,
    isScrubbing: Boolean,
    isDoubleTapSeekActive: Boolean,
    isHoldingForSpeed: Boolean,
    hasPlayerError: Boolean,
    isRetrying: Boolean
): ControlsVisibilityDecision = when {
    hasPlayerError || isRetrying -> ControlsVisibilityDecision.KEEP
    isDoubleTapSeekActive -> ControlsVisibilityDecision.KEEP
    phase == ControlsPlaybackPhase.BUFFERING -> bufferingControlsDecision(
        playWhenReady = playWhenReady,
        isLocked = isLocked,
        isPanelOrDialogOpen = isPanelOrDialogOpen,
        isScrubbing = isScrubbing,
        isDoubleTapSeekActive = isDoubleTapSeekActive,
        isHoldingForSpeed = isHoldingForSpeed,
        hasPlayerError = hasPlayerError,
        isRetrying = isRetrying
    )
    else -> ControlsVisibilityDecision.SHOW
}

/**
 * Whether the auto-hide deadline may hide the controls right now.
 * Round 88: a buffering stall with `playWhenReady` true counts —
 * controls a tap showed during a stall hide again after the delay
 * instead of staying up until playback resumes. A genuine pause,
 * ended/idle playback and an error/retry never auto-hide. Panels,
 * dialogs, scrubbing and hold-speed are gated by the call site's
 * `isActive`; locked is deliberately not gated, so the lock icon
 * keeps its existing show/auto-hide cycle during a stall too.
 */
internal fun canAutoHideControls(
    playWhenReady: Boolean,
    phase: ControlsPlaybackPhase,
    hasPlayerError: Boolean,
    isRetrying: Boolean
): Boolean = playWhenReady && !hasPlayerError && !isRetrying &&
    (phase == ControlsPlaybackPhase.BUFFERING ||
        phase == ControlsPlaybackPhase.READY)

/**
 * Round 51, item 3 — controls shown by a tap did not hide again.
 *
 * The old timer was one-shot: it returned immediately when its hide
 * conditions were false at launch and never rechecked. Re-arming then
 * depended on every condition also being a LaunchedEffect key, but
 * `ExoPlayer.isPlaying` was not a key — it was proxied by a listener-fed
 * state flag. A tap that showed the controls while the player was
 * momentarily not actually playing (buffering stall, seek rebuffer,
 * resume transition) launched a timer that died on the spot; on a
 * stall-prone stream each resume also re-marks the interaction, so
 * the countdown kept dying or restarting and the overlay stayed up.
 * (Round 88 additionally stopped STATE_BUFFERING force-showing the
 * controls at all — see [bufferingControlsDecision].)
 *
 * This is a deadline loop instead, and it never gives up while active:
 *
 * - [isActive] covers every condition that must keep the controls up
 *   (hidden already, paused/ended, seeking, hold-speed, a panel/dialog
 *   or the speed dropdown open, playback error, auto-retrying). Every
 *   input to it is a LaunchedEffect key at the call site, so when it
 *   flips back to true the effect relaunches and this loop runs again;
 *   returning while inactive is therefore safe.
 * - [canHide] is the one condition that is NOT a key — the player's
 *   live playWhenReady/phase, read directly from the player (see
 *   [canAutoHideControls]). It is polled, never one-shot: a phase
 *   that must not hide (ended/idle, error/retry) at the deadline
 *   only postpones the hide, with no reliance on a listener-fed
 *   flag staying in sync. Buffering with playWhenReady true can
 *   hide (round 88), so a tap during a stall auto-hides again.
 * - The deadline is [CONTROLS_AUTO_HIDE_DELAY_MS] after the last
 *   interaction, re-read on every poll, so any tap, scrub, button or
 *   remote key during the countdown pushes the hide out by a full
 *   delay. It is also never earlier than one delay after this loop
 *   launched, so controls shown long after the last interaction
 *   (PiP exit, a tap during a stall) get their full visible time
 *   instead of hiding in the same frame they appeared.
 */
internal suspend fun awaitControlsAutoHide(
    lastInteractionNanos: () -> Long,
    isActive: () -> Boolean,
    canHide: () -> Boolean,
    hide: () -> Unit,
    nowNanos: () -> Long,
    delayMs: Long = CONTROLS_AUTO_HIDE_DELAY_MS,
    pollMs: Long = CONTROLS_AUTO_HIDE_POLL_MS
) {
    val launchedAtNanos = nowNanos()
    while (isActive()) {
        val deadlineNanos =
            maxOf(lastInteractionNanos(), launchedAtNanos) + delayMs * 1_000_000L
        val remainingMs = (deadlineNanos - nowNanos()) / 1_000_000L
        if (remainingMs <= 0L) {
            if (canHide()) {
                hide()
                return
            }
            // Deadline reached but hiding is not allowed right now
            // (ended/idle, error/retry): keep waiting and recheck,
            // do not die. Buffering alone no longer blocks (round 88).
            delay(pollMs)
        } else {
            // Wake at the deadline, or sooner to notice a new
            // interaction pushing it out / a condition going inactive.
            delay(minOf(pollMs, remainingMs))
        }
    }
}
