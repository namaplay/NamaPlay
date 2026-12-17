package com.namaplay.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 53, item 4 — share/copy offer the same real quality choice
 * as download (round 52, item 3). These tests pin the shared
 * decision: identical files never present a fake «کیفیت اصلی» /
 * «حجم کمتر» choice, a genuinely bigger original does, and a
 * failed/partial probe still offers both rows (without the unknown
 * sizes), exactly as the download picker behaved.
 */
class PosterQualityChoiceRound53Test {

    @Test
    fun biggerOriginalOffersChoice() {
        assertTrue(
            PosterDownloadQuality.shouldOfferQualityChoice(
                originalBytes = 430_000L, thumbBytes = 49_000L
            )
        )
    }

    @Test
    fun identicalFilesActDirectly() {
        assertFalse(
            PosterDownloadQuality.shouldOfferQualityChoice(
                originalBytes = 49_000L, thumbBytes = 49_000L
            )
        )
        // Original somehow smaller: still no real choice to offer.
        assertFalse(
            PosterDownloadQuality.shouldOfferQualityChoice(
                originalBytes = 40_000L, thumbBytes = 49_000L
            )
        )
    }

    @Test
    fun probeFailureOffersBothRowsWithoutSizes() {
        assertTrue(
            PosterDownloadQuality.shouldOfferQualityChoice(null, null)
        )
        assertTrue(
            PosterDownloadQuality.shouldOfferQualityChoice(null, 49_000L)
        )
        assertTrue(
            PosterDownloadQuality.shouldOfferQualityChoice(430_000L, null)
        )
    }
}
