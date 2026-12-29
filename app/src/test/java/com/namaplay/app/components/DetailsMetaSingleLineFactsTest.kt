package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailsMetaSingleLineFactsTest {
    @Test fun seasonsEpisodesStayOneLine() {
        assertEquals("۱ فصل · ۲۴ قسمت", detailsMetaDisplayText("۱ فصل · ۲۴ قسمت", true, DetailsMetaKind.SeasonsOrDuration))
        assertEquals("1 season · 24 episodes", detailsMetaDisplayText("1 season · 24 episodes", true, DetailsMetaKind.SeasonsOrDuration))
    }
    @Test fun ratingVotesOneLine() {
        assertEquals("8.3 IMDb · 12,345 votes", detailsMetaDisplayText("8.3 IMDb · 12,345 votes", true, DetailsMetaKind.Rating))
    }
}
