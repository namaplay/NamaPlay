package com.namaplay.app.data.model

import androidx.compose.ui.unit.dp
import com.namaplay.app.screens.ChannelCardMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 82, Worker C, items 3/8/9 — TV card uniform info height
 * + smaller star; delete preselection by section; movie +
 * trailer as two records in one group with a checkbox choice,
 * trailer-only deletion removing only the trailer.
 */
class PlaybackDeleteRound82Test {

    private fun episode(episodeId: Int, finished: Boolean, updatedAt: Long) = PlaybackRecord(
        type = "series", contentId = 10, title = "Series",
        image = "", url = "https://example.invalid/$episodeId",
        quality = "720", sourceType = null,
        seasonId = 1, seasonTitle = "Season 1",
        episodeId = episodeId, episodeTitle = "Episode $episodeId",
        positionMs = if (finished) 3_600_000L else 900_000L,
        durationMs = 3_600_000L, updatedAt = updatedAt, ended = finished
    )

    private fun movie(finished: Boolean, updatedAt: Long, quality: String = "1080 زیرنویس") =
        PlaybackRecord(
            type = "movie", contentId = 7, title = "Movie",
            image = "", url = "https://example.invalid/m",
            quality = quality, sourceType = null,
            positionMs = if (finished) 3_600_000L else 900_000L,
            durationMs = 3_600_000L, updatedAt = updatedAt, ended = finished
        )

    private fun trailer(finished: Boolean, updatedAt: Long) =
        movie(finished, updatedAt, quality = "تیزر")

    // ---- Item 8: preselection follows the section ----

    @Test
    fun preselect_unfinishedOrigin_ticksUnfinishedOnly() {
        val records = listOf(
            episode(1, finished = true, updatedAt = 100L),
            episode(2, finished = false, updatedAt = 300L),
            episode(3, finished = true, updatedAt = 200L)
        )
        assertEquals(
            setOf(records[1].key),
            preselectedDeleteKeys(records, PlaybackDeleteOrigin.UNFINISHED)
        )
    }

    @Test
    fun preselect_finishedOrigin_ticksFinishedOnly() {
        val records = listOf(
            episode(1, finished = true, updatedAt = 100L),
            episode(2, finished = false, updatedAt = 300L),
            episode(3, finished = true, updatedAt = 200L)
        )
        assertEquals(
            setOf(records[0].key, records[2].key),
            preselectedDeleteKeys(records, PlaybackDeleteOrigin.FINISHED)
        )
    }

    @Test
    fun preselect_allSameState_ticksAllFromThatSection() {
        val finished = listOf(
            episode(1, finished = true, updatedAt = 100L),
            episode(2, finished = true, updatedAt = 200L)
        )
        assertEquals(
            finished.map { it.key }.toSet(),
            preselectedDeleteKeys(finished, PlaybackDeleteOrigin.FINISHED)
        )
        val unfinished = listOf(episode(1, finished = false, updatedAt = 100L))
        assertEquals(
            unfinished.map { it.key }.toSet(),
            preselectedDeleteKeys(unfinished, PlaybackDeleteOrigin.UNFINISHED)
        )
    }

    // ---- Item 9: movie + trailer ----

    @Test
    fun trailerQuality_wordLabelsOnly() {
        assertTrue(isTrailerQuality("تیزر"))
        assertTrue(isTrailerQuality("تیزر 720"))
        assertTrue(isTrailerQuality("تریلر"))
        assertTrue(isTrailerQuality("Trailer"))
        assertTrue(isTrailerQuality("teaser 480"))
        assertFalse(isTrailerQuality("1080 زیرنویس"))
        assertFalse(isTrailerQuality("720 دوبله"))
        assertFalse(isTrailerQuality(""))
        assertFalse(isTrailerQuality(null))
        // A series teaser episode keeps its episode identity.
        assertFalse(episode(9, finished = true, updatedAt = 1L).copy(quality = "تیزر").isTrailer)
    }

    @Test
    fun movieAndTrailer_distinctKeys_bothSurviveSaveFilter() {
        val m = movie(finished = true, updatedAt = 100L)
        val t = trailer(finished = true, updatedAt = 200L)
        assertFalse(m.isTrailer)
        assertTrue(t.isTrailer)
        assertTrue(m.key != t.key)
        // The save path drops only the same key: saving the
        // trailer no longer overwrites the movie record.
        val afterTrailerSave = listOf(t) + listOf(m).filterNot { it.key == t.key }
        assertEquals(2, afterTrailerSave.size)
    }

    @Test
    fun movieAndTrailerBothFinished_oneFinishedCard_movieListedFirst() {
        val records = listOf(trailer(true, 200L), movie(true, 100L))
        val groups = consolidatePlaybackHistory(records)
        assertEquals(1, groups.size)
        assertEquals(
            listOf(false, true),
            groups[0].episodesSorted.map { it.isTrailer }
        )
        val (unfinished, finished) = splitHistorySections(groups)
        assertTrue(unfinished.isEmpty())
        assertEquals(1, finished.size)
        // From تمام‌شده both start ticked; user may untick either.
        assertEquals(
            records.map { it.key }.toSet(),
            preselectedDeleteKeys(groups[0].episodesSorted, PlaybackDeleteOrigin.FINISHED)
        )
    }

    @Test
    fun trailerOnlyDelete_keepsMovieRecord() {
        // The trailer-only deletion bug: one shared key removed
        // both records. Now the ticked trailer key matches only it.
        val records = listOf(movie(true, 100L), trailer(true, 200L))
        val remaining = records.filterNot { it.key == trailer(true, 200L).key }
        assertEquals(listOf(false), remaining.map { it.isTrailer })
        val groups = consolidatePlaybackHistory(remaining)
        assertEquals(1, groups.size)
        assertFalse(groups[0].representative.isTrailer)
    }

    @Test
    fun movieUnfinishedTrailerFinished_visibleInBothSections() {
        val records = listOf(movie(false, 300L), trailer(true, 200L))
        val (unfinished, finished) = splitHistorySections(consolidatePlaybackHistory(records))
        assertEquals(1, unfinished.size)
        assertEquals(1, finished.size)
        assertFalse(unfinished[0].representative.isTrailer)
        assertTrue(finished[0].finishedEntry!!.isTrailer)
        // Preselect per section: movie from ناتمام, trailer from تمام‌شده.
        assertEquals(
            setOf(movie(false, 300L).key),
            preselectedDeleteKeys(records, PlaybackDeleteOrigin.UNFINISHED)
        )
        assertEquals(
            setOf(trailer(true, 200L).key),
            preselectedDeleteKeys(records, PlaybackDeleteOrigin.FINISHED)
        )
        // Home CW knows both records behind the card.
        val cw = continueWatchingGroups(records, "movie")
        assertEquals(1, cw.size)
        assertEquals(2, cw[0].episodes.size)
    }

    @Test
    fun trailerOnly_ownCardInItsSection() {
        val (unfinished, finished) = splitHistorySections(
            consolidatePlaybackHistory(listOf(trailer(true, 100L)))
        )
        assertTrue(unfinished.isEmpty())
        assertEquals(1, finished.size)
        assertTrue(finished[0].representative.isTrailer)
    }

    // ---- Item 3: TV card metrics ----

    @Test
    fun channelCard_nameReserveIsExactTwoLines() {
        // titleSmall line height 20sp -> 20dp at fontScale 1;
        // the old 36dp minimum made 1-line cards shorter.
        assertEquals(40.dp, ChannelCardMetrics.reservedHeight(20.dp, ChannelCardMetrics.NAME_LINES))
        assertEquals(2, ChannelCardMetrics.NAME_LINES)
        // Scales with the font: 20sp at fontScale 1.3 -> 26dp lines.
        assertEquals(52.dp, ChannelCardMetrics.reservedHeight(26.dp, ChannelCardMetrics.NAME_LINES))
    }

    @Test
    fun channelCard_starSmallerThanRound81() {
        assertTrue(ChannelCardMetrics.starChipPhone <= 30.dp)
        assertTrue(ChannelCardMetrics.starIconPhone <= 16.dp)
        assertTrue(ChannelCardMetrics.starChipTv < 44.dp)
        assertTrue(ChannelCardMetrics.starIconTv < 16.dp)
        // Icon still fits inside its chip.
        assertTrue(ChannelCardMetrics.starIconPhone < ChannelCardMetrics.starChipPhone)
        assertTrue(ChannelCardMetrics.starIconTv < ChannelCardMetrics.starChipTv)
    }
}
