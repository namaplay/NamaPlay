package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 95, item 1 — the details meta redesigned from round
 * 94's flowing glass bar (Jason's screenshots: ragged rows,
 * «·» dots stranded at wrapped line starts, in both the
 * Default and glass styles) into tidy aligned rows with NO
 * box or container at all — text and icons directly over the
 * backdrop gradient. These pin the grid (country|year over
 * seasons-or-duration|rating, missing facts closing up), the
 * rating star staying readable on the light backdrop, and the
 * stacked compound facts in the narrow phone title column.
 */
class DetailsMetaBarFramelessRowsTest {

    private fun segment(kind: DetailsMetaKind, text: String) =
        DetailsMetaSegmentData(kind = kind, text = text)

    private fun allFour() = listOf(
        segment(DetailsMetaKind.Country, "روسیه"),
        segment(DetailsMetaKind.Year, "۲۰۲۶"),
        segment(DetailsMetaKind.SeasonsOrDuration, "۱ فصل · ۲۰ قسمت"),
        segment(DetailsMetaKind.Rating, "۷.۱ IMDb")
    )

    @Test
    fun `series facts form a vertical list`() {
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Country),
                listOf(DetailsMetaKind.Year),
                listOf(DetailsMetaKind.SeasonsOrDuration),
                listOf(DetailsMetaKind.Rating)
            ),
            detailsMetaRows(allFour(), hasFlag = true)
        )
    }

    @Test
    fun `movie facts form the same vertical list`() {
        val movie = listOf(
            segment(DetailsMetaKind.Country, "Denmark"),
            segment(DetailsMetaKind.Year, "2013"),
            segment(DetailsMetaKind.SeasonsOrDuration, "1h 55m"),
            segment(DetailsMetaKind.Rating, "8.3 IMDb · 12,345 votes")
        )
        assertEquals(
            detailsMetaRows(allFour(), hasFlag = true),
            detailsMetaRows(movie, hasFlag = true)
        )
    }

    @Test
    fun `missing facts close up without ragged rows`() {
        // No year, no rating: each present fact takes its row.
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Country),
                listOf(DetailsMetaKind.SeasonsOrDuration)
            ),
            detailsMetaRows(
                listOf(
                    segment(DetailsMetaKind.Country, "روسیه"),
                    segment(
                        DetailsMetaKind.SeasonsOrDuration, "۱ فصل · ۲۰ قسمت"
                    )
                ),
                hasFlag = true
            )
        )
        // No country at all: year leads its row, rating closes.
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Year),
                listOf(DetailsMetaKind.SeasonsOrDuration),
                listOf(DetailsMetaKind.Rating)
            ),
            detailsMetaRows(
                allFour().filter { it.kind != DetailsMetaKind.Country },
                hasFlag = false
            )
        )
        // One fact only, and none.
        assertEquals(
            listOf(listOf(DetailsMetaKind.Rating)),
            detailsMetaRows(
                listOf(segment(DetailsMetaKind.Rating, "۷.۱ IMDb")),
                hasFlag = false
            )
        )
        assertEquals(
            emptyList<List<DetailsMetaKind>>(),
            detailsMetaRows(emptyList(), hasFlag = false)
        )
    }

    @Test
    fun `a flag with no country segment keeps the country cell`() {
        assertEquals(
            listOf(
                listOf(DetailsMetaKind.Country),
                listOf(DetailsMetaKind.Year)
            ),
            detailsMetaRows(
                listOf(segment(DetailsMetaKind.Year, "۲۰۲۶")),
                hasFlag = true
            )
        )
        assertEquals(
            listOf(listOf(DetailsMetaKind.Country)),
            detailsMetaRows(emptyList(), hasFlag = true)
        )
    }

    @Test
    fun `rating star stays readable on light and dark backdrops`() {
        val accent = Color(0xFFE0656F)
        // Dark page backgrounds (Default / Glass / Neon): the
        // caller's pure yellow stands.
        for (dark in listOf(
            Color(0xFF121212), Color(0xFF101624), Color(0xFF060919)
        )) {
            assertEquals(
                Color.Yellow,
                detailsMetaIconTint(Color.Yellow, dark, accent)
            )
        }
        // Light page backgrounds: yellow deepens to amber so
        // the star does not wash out on the pale gradient.
        for (light in listOf(
            Color(0xFFFFFBFE), Color(0xFFE5EEFA), Color(0xFFEAF0FF)
        )) {
            assertEquals(
                Color(0xFFF9A825),
                detailsMetaIconTint(Color.Yellow, light, accent)
            )
        }
        // Accent icons and the no-tint fallback pass through.
        assertEquals(
            accent,
            detailsMetaIconTint(accent, Color(0xFFE5EEFA), Color.Red)
        )
        assertEquals(
            accent,
            detailsMetaIconTint(null, Color(0xFF101624), accent)
        )
    }

    @Test
    fun `compound facts stack in the narrow title column`() {
        // Seasons/episodes and rating/votes: two neat lines,
        // no dangling dot, fa and en alike.
        assertEquals(
            "۱ فصل · ۲۰ قسمت",
            detailsMetaDisplayText("۱ فصل · ۲۰ قسمت", stacked = true)
        )
        assertEquals(
            "1 season · 20 episodes",
            detailsMetaDisplayText("1 season · 20 episodes", stacked = true)
        )
        assertEquals(
            "8.3 IMDb · 12,345 votes",
            detailsMetaDisplayText("8.3 IMDb · 12,345 votes", stacked = true)
        )
        // Wide panel keeps the one-line form with its dot.
        assertEquals(
            "۱ فصل · ۲۰ قسمت",
            detailsMetaDisplayText("۱ فصل · ۲۰ قسمت", stacked = false)
        )
        // Plain facts pass through untouched either way.
        for (plain in listOf("روسیه", "۲۰۲۶", "1h 55m", "۷.۱ IMDb")) {
            assertEquals(plain, detailsMetaDisplayText(plain, stacked = true))
            assertEquals(plain, detailsMetaDisplayText(plain, stacked = false))
        }
    }
}
