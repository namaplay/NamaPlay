package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoplayNextEpisodeRound102Test {
    private fun ep(id: Int, vararg q: String) = Episode(
        id, "E$id", "", null, "",
        q.mapIndexed { i, quality -> Source(i, quality, "mp4", "https://x/$id/$quality") }
    )

    @Test fun nextAcrossSeasonsPreferredQuality() {
        val seasons = listOf(
            Season(1, "S1", listOf(ep(1, "720"), ep(2))),
            Season(2, "S2", listOf(ep(3, "480", "720")))
        )
        val next = AutoplayNextEpisode.find(seasons, 1, 1, "720", "mp4")
        assertEquals(3, next?.episode?.id)
        assertEquals("720", next?.source?.quality)
    }

    @Test fun endOfSeriesIsNull() {
        val seasons = listOf(Season(1, "S1", listOf(ep(1, "720"))))
        assertNull(AutoplayNextEpisode.find(seasons, 1, 1, "720", "mp4"))
    }
}
