package com.namaplay.app

import kotlinx.coroutines.delay

internal const val CONTROLS_AUTO_HIDE_DELAY_MS = 2_000L
internal const val CONTROLS_AUTO_HIDE_POLL_MS = 250L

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
 * stall-prone stream the controls are also force-shown on every
 * STATE_BUFFERING and each resume re-marks the interaction, so the
 * countdown kept dying or restarting and the overlay stayed up.
 *
 * This is a deadline loop instead, and it never gives up while active:
 *
 * - [isActive] covers every condition that must keep the controls up
 *   (hidden already, paused/ended, seeking, hold-speed, a panel/dialog
 *   or the speed dropdown open, playback error, auto-retrying). Every
 *   input to it is a LaunchedEffect key at the call site, so when it
 *   flips back to true the effect relaunches and this loop runs again;
 *   returning while inactive is therefore safe.
 * - [canHide] is the one condition that is NOT a key — the player
 *   actually playing right now, read directly from the player. It is
 *   polled, never one-shot: buffering at the deadline only postpones
 *   the hide until playback is really running again, with no reliance
 *   on a listener-fed flag staying in sync.
 * - The deadline is [CONTROLS_AUTO_HIDE_DELAY_MS] after the last
 *   interaction, re-read on every poll, so any tap, scrub, button or
 *   remote key during the countdown pushes the hide out by a full
 *   delay. It is also never earlier than one delay after this loop
 *   launched, so controls force-shown long after the last interaction
 *   (stall pop, PiP exit) get their full visible time instead of
 *   hiding in the same frame they appeared.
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
            // Deadline reached but the player is not actually playing
            // (buffering): keep waiting and recheck, do not die.
            delay(pollMs)
        } else {
            // Wake at the deadline, or sooner to notice a new
            // interaction pushing it out / a condition going inactive.
            delay(minOf(pollMs, remainingMs))
        }
    }
}
