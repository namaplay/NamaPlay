package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 94, items 1+3 — details meta assembled as one segment
 * set (flag + country + year + seasons/duration + rating)
 * instead of round 93's separate pill per fact. These pin the
 * segment assembly that round 95's container-less rows still use:
 * fixed fact order, blank/duplicate facts dropped. (Round 94's
 * flowing glass bar and its «·» separators were replaced in
 * round 95 — see DetailsMetaBarFramelessRowsTest.)
 */
class DetailsMetaBarSegmentsTest {

    private fun segment(kind: DetailsMetaKind, text: String) =
        DetailsMetaSegmentData(kind = kind, text = text)

    @Test
    fun `segments draw in fixed country year seasons rating order`() {
        val shuffled = listOf(
            segment(DetailsMetaKind.Rating, "9.2 IMDb"),
            segment(DetailsMetaKind.SeasonsOrDuration, "2 seasons"),
            segment(DetailsMetaKind.Year, "2025"),
            segment(DetailsMetaKind.Country, "آمریکا")
        )
        assertEquals(
            listOf(
                DetailsMetaKind.Country, DetailsMetaKind.Year,
                DetailsMetaKind.SeasonsOrDuration, DetailsMetaKind.Rating
            ),
            detailsMetaSegments(shuffled).map { it.kind }
        )
    }

    @Test
    fun `blank and duplicate facts never reach the bar`() {
        val segments = listOf(
            segment(DetailsMetaKind.Country, "دانمارک"),
            segment(DetailsMetaKind.Year, "  "),
            segment(DetailsMetaKind.Country, "Denmark"),
            segment(DetailsMetaKind.Rating, "8.3 IMDb")
        )
        val visible = detailsMetaSegments(segments)
        assertEquals(
            listOf(DetailsMetaKind.Country, DetailsMetaKind.Rating),
            visible.map { it.kind }
        )
        // The first country wins; the duplicate is dropped.
        assertEquals("دانمارک", visible.first().text)
    }

    @Test
    fun `movie shape - country year duration rating`() {
        val visible = detailsMetaSegments(
            listOf(
                segment(DetailsMetaKind.Country, "دانمارک"),
                segment(DetailsMetaKind.Year, "۲۰۱۳"),
                segment(DetailsMetaKind.SeasonsOrDuration, "1h 55m"),
                segment(DetailsMetaKind.Rating, "۸٫۳ IMDb")
            )
        )
        assertEquals(4, visible.size)
        assertEquals("1h 55m", visible[2].text)
    }
}
