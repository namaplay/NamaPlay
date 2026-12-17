package com.namaplay.app.utils

import kotlin.math.abs

/**
 * Round 52, item 2 — swipe-to-dismiss math for the full-screen poster
 * view. Jason: «در نمای تمام صفحه پوستر باید با کشیدن انگشت از بالا به
 * پایین بشود ازش خارج شد» — and, asked about the opposite direction,
 * he confirmed bottom-to-top should exit too. So the poster follows the
 * finger in EITHER vertical direction; releasing past the distance
 * threshold (or with a fast enough fling in the drag direction)
 * dismisses, releasing early springs back.
 *
 * Pure functions over pixel distances/velocities so the decision and
 * the fade/scale curves are unit-testable on the JVM; the viewer owns
 * the gesture detection and animation.
 */
object PosterSwipeDismiss {

    /** Drag distance (dp) past which release dismisses. */
    const val DISMISS_DISTANCE_DP = 110f

    /**
     * A shorter drag still dismisses when flicked: at least this far
     * (dp) with at least [FLING_VELOCITY_DP_PER_SEC] in the same
     * direction as the drag.
     */
    const val FLING_MIN_DISTANCE_DP = 36f
    const val FLING_VELOCITY_DP_PER_SEC = 700f

    /** Poster shrinks to this fraction at full drag progress. */
    const val MIN_POSTER_SCALE = 0.92f

    /**
     * Should releasing at [dragYPx] (signed; positive = dragged down)
     * with vertical velocity [velocityYPxPerSec] (signed, same
     * convention) dismiss the viewer? [density] converts the dp
     * thresholds to px. A fling back toward the centre never dismisses,
     * however fast — only motion continuing away from rest counts.
     */
    fun shouldDismiss(dragYPx: Float, velocityYPxPerSec: Float, density: Float): Boolean {
        val distance = abs(dragYPx)
        if (distance >= DISMISS_DISTANCE_DP * density) return true
        val sameDirection = (dragYPx > 0f && velocityYPxPerSec > 0f) ||
            (dragYPx < 0f && velocityYPxPerSec < 0f)
        return sameDirection &&
            distance >= FLING_MIN_DISTANCE_DP * density &&
            abs(velocityYPxPerSec) >= FLING_VELOCITY_DP_PER_SEC * density
    }

    /**
     * Drag progress 0..1 toward dismissal, for fading the ambient
     * background and toolbar. Reaches 1 at twice the dismiss distance
     * (so at the release threshold the background is half-faded, and
     * the exit animation carries it the rest of the way to invisible).
     */
    fun fadeProgress(dragYPx: Float, density: Float): Float =
        (abs(dragYPx) / (DISMISS_DISTANCE_DP * 2f * density)).coerceIn(0f, 1f)

    /** Background/toolbar alpha for the current drag offset. */
    fun backgroundAlpha(dragYPx: Float, density: Float): Float =
        1f - fadeProgress(dragYPx, density)

    /** Poster scale for the current drag offset (1 at rest). */
    fun posterScale(dragYPx: Float, density: Float): Float =
        1f - (1f - MIN_POSTER_SCALE) * fadeProgress(dragYPx, density)

    /**
     * Is this movement a vertical swipe (either direction) rather than
     * a horizontal pan or a diagonal? Used to decide when the dismiss
     * drag engages; horizontal-dominant movement never engages, so it
     * cannot fight panning or feel like the poster is being pulled
     * sideways.
     */
    fun isVerticalSwipe(dxPx: Float, dyPx: Float): Boolean =
        abs(dyPx) > abs(dxPx) * 1.2f
}
