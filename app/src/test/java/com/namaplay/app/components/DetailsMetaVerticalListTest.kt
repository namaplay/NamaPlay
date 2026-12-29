package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 99: details meta is a vertical list, one fact per line. */
class DetailsMetaVerticalListTest {
    private fun segment(kind: DetailsMetaKind, text: String) =
        DetailsMetaSegmentData(kind = kind, text = text)

    @Test fun seriesFactsStackVerticallyInOrder() {
        val rows = detailsMetaRows(
            listOf(
                segment(DetailsMetaKind.Rating, "۹.۲ IMDb"),
                segment(DetailsMetaKind.SeasonsOrDuration, "۲ فصل · ۱۹ قسمت"),
                segment(DetailsMetaKind.Year, "۲۰۲۵"),
                segment(DetailsMetaKind.Country, "آمریکا")
            ),
            hasFlag = true
        )
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Country),
                listOf(DetailsMetaKind.Year),
                listOf(DetailsMetaKind.SeasonsOrDuration),
                listOf(DetailsMetaKind.Rating)
            ),
            rows
        )
        assertTrue(rows.all { it.size == 1 })
    }

    @Test fun movieFactsStackVerticallyAndMissingCloseUp() {
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Country),
                listOf(DetailsMetaKind.Rating)
            ),
            detailsMetaRows(
                listOf(
                    segment(DetailsMetaKind.Country, "Denmark"),
                    segment(DetailsMetaKind.Rating, "8.3 IMDb")
                ),
                hasFlag = true
            )
        )
    }

    @Test fun iconSlotIsFixedForAlignment() {
        assertEquals(22.dp, DetailsMetaIconSlotWidth)
    }
}
