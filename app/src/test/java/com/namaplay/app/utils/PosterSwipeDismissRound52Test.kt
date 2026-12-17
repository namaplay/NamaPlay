package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 52, item 2 — swipe-to-dismiss in the full-screen poster view.
 *
 * Jason: dragging top-to-bottom must exit the poster view, and he
 * confirmed bottom-to-top should exit too. These tests pin the pure
 * decision math: either direction dismisses past the distance
 * threshold, a flick dismisses from a shorter drag only when it
 * continues away from rest, early release springs back, and the
 * background fade / poster shrink curves are symmetric in both
 * directions.
 */
class PosterSwipeDismissRound52Test {

    private val density = 3f // typical xxhdpi phone

    private fun dp(value: Float): Float = value * density

    @Test
    fun longDragDismissesBothDirections() {
        assertTrue(
            PosterSwipeDismiss.shouldDismiss(dp(150f), 0f, density)
        )
        assertTrue(
            PosterSwipeDismiss.shouldDismiss(-dp(150f), 0f, density)
        )
        assertTrue(
            PosterSwipeDismiss.shouldDismiss(
                dp(PosterSwipeDismiss.DISMISS_DISTANCE_DP), 0f, density
            )
        )
    }

    @Test
    fun shortSlowDragSpringsBack() {
        assertFalse(PosterSwipeDismiss.shouldDismiss(dp(60f), 0f, density))
        assertFalse(PosterSwipeDismiss.shouldDismiss(-dp(60f), 0f, density))
        assertFalse(PosterSwipeDismiss.shouldDismiss(0f, 0f, density))
    }

    @Test
    fun flickDismissesOnlyAwayFromRest() {
        val flick = PosterSwipeDismiss.FLING_VELOCITY_DP_PER_SEC * density
        // Short drag + fast fling continuing the same way: dismiss.
        assertTrue(PosterSwipeDismiss.shouldDismiss(dp(50f), flick, density))
        assertTrue(PosterSwipeDismiss.shouldDismiss(-dp(50f), -flick, density))
        // Fast fling back toward the centre: never dismiss.
        assertFalse(PosterSwipeDismiss.shouldDismiss(dp(50f), -flick * 2, density))
        assertFalse(PosterSwipeDismiss.shouldDismiss(-dp(50f), flick * 2, density))
        // Flick from almost no drag: not a swipe, spring back.
        assertFalse(PosterSwipeDismiss.shouldDismiss(dp(10f), flick * 2, density))
    }

    @Test
    fun fadeAndScaleAreSymmetricAndBounded() {
        assertEquals(1f, PosterSwipeDismiss.backgroundAlpha(0f, density), 0.001f)
        assertEquals(1f, PosterSwipeDismiss.posterScale(0f, density), 0.001f)
        val down = dp(110f)
        assertEquals(
            PosterSwipeDismiss.backgroundAlpha(down, density),
            PosterSwipeDismiss.backgroundAlpha(-down, density),
            0.001f
        )
        assertEquals(
            PosterSwipeDismiss.posterScale(down, density),
            PosterSwipeDismiss.posterScale(-down, density),
            0.001f
        )
        // Half-faded at the release threshold, fully gone by 2x,
        // never negative however far the exit animation travels.
        assertEquals(0.5f, PosterSwipeDismiss.backgroundAlpha(down, density), 0.001f)
        assertEquals(0f, PosterSwipeDismiss.backgroundAlpha(dp(400f), density), 0.001f)
        assertEquals(
            PosterSwipeDismiss.MIN_POSTER_SCALE,
            PosterSwipeDismiss.posterScale(dp(400f), density),
            0.001f
        )
    }

    @Test
    fun onlyVerticalMovementEngages() {
        assertTrue(PosterSwipeDismiss.isVerticalSwipe(10f, 100f))
        assertTrue(PosterSwipeDismiss.isVerticalSwipe(10f, -100f))
        assertFalse(PosterSwipeDismiss.isVerticalSwipe(100f, 10f))
        assertFalse(PosterSwipeDismiss.isVerticalSwipe(100f, 100f))
    }
}
