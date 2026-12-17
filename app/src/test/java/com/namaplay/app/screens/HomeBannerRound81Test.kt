package com.namaplay.app.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 81, item 5 — Explore carousel slightly wider and more
 * modern (Jason's screenshot: narrow, almost-square card inset
 * 32dp from the edge — 16dp Explore grid padding + 16dp pager
 * padding — while the header pill and poster grid sit at 16dp).
 *
 * Pins the phone geometry: wider card, cinematic height, the
 * neighbouring slide still peeking, softer corners. Info and
 * actions (title, type chip, rating, details button,
 * indicators) are composable content and unchanged; the TV
 * banner keeps its own geometry.
 */
class HomeBannerRound81Test {

    @Test
    fun cardIsWiderThanBefore() {
        // 360dp phone: Explore grid item viewport is 360-32=328dp.
        // Before: 16dp pager padding → 296dp card. Now: 10dp.
        assertEquals(308, HomeBannerGeometry.cardWidthDp(328))
        assertTrue(
            HomeBannerGeometry.cardWidthDp(328) > 328 - 16 * 2
        )
        // Total inset from the screen edge: 16 (grid) + 10
        // (pager) = 26dp, was 32dp — wider, but still detached
        // from the grid edge.
        assertTrue(HomeBannerGeometry.PHONE_PADDING_DP < 16)
        assertTrue(HomeBannerGeometry.PHONE_PADDING_DP > 0)
    }

    @Test
    fun heightIsCinematicNotAlmostSquare() {
        assertEquals(272, HomeBannerGeometry.PHONE_HEIGHT_DP)
        // Wider than tall by a clear margin on a 360dp phone
        // (was 296 wide × 296 high).
        val width = HomeBannerGeometry.cardWidthDp(328)
        assertTrue(width.toFloat() / HomeBannerGeometry.PHONE_HEIGHT_DP > 1.1f)
    }

    @Test
    fun neighbourStillPeeks() {
        assertEquals(6, HomeBannerGeometry.PHONE_PAGE_SPACING_DP)
        assertEquals(4, HomeBannerGeometry.peekDp)
        assertTrue(HomeBannerGeometry.peekDp > 0)
    }

    @Test
    fun cornersAreSofter() {
        assertEquals(28, HomeBannerGeometry.CORNER_RADIUS_DP)
        assertTrue(HomeBannerGeometry.CORNER_RADIUS_DP > 24)
    }
}
