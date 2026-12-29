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
class HomeBannerTest {

    @Test
    fun cardIsWiderThanBefore() {
        // 360dp phone: Explore grid item viewport is 360-32=328dp.
        // Before: 16dp pager padding → 296dp card. Now: 10dp.
        assertEquals(328, HomeBannerGeometry.cardWidthDp(328))
        assertTrue(
            HomeBannerGeometry.cardWidthDp(328) > 328 - 16 * 2
        )
        // Total inset from the screen edge: 16 (grid) + 10
        // (pager) = 26dp, was 32dp — wider, but still detached
        // from the grid edge.
        assertTrue(HomeBannerGeometry.PHONE_PADDING_DP < 16)
        assertEquals(0, HomeBannerGeometry.PHONE_PADDING_DP)
    }

    @Test
    fun heightIsCinematicNotAlmostSquare() {
        // Round 136: height follows screen width so the
        // poster fills the card with no letterbox bands.
        // Round 138, item 3: ~10% shorter — 1.035x width
        // (was 1.15x), clamped 311..468 (was 345..520).
        assertEquals(373, HomeBannerGeometry.phoneHeightDp(360))
        assertEquals(311, HomeBannerGeometry.phoneHeightDp(280))
        assertEquals(468, HomeBannerGeometry.phoneHeightDp(600))
        assertTrue(HomeBannerGeometry.phoneHeightDp(360) > 360)
    }

    @Test
    fun neighbourStillPeeks() {
        assertEquals(8, HomeBannerGeometry.PHONE_PAGE_SPACING_DP)
        assertEquals(-8, HomeBannerGeometry.peekDp)
        assertTrue(HomeBannerGeometry.peekDp < 0)
    }

    @Test
    fun cornersAreSofter() {
        assertEquals(28, HomeBannerGeometry.CORNER_RADIUS_DP)
        assertTrue(HomeBannerGeometry.CORNER_RADIUS_DP > 24)
    }
}
