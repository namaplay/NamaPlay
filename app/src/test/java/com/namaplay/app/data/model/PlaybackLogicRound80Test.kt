package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 80, Worker A, items 1/2/5/9 logic — standard Continue
 * Watching / Last Watched behaviour on the read-only consolidation:
 * finished episodes stay visible beside an unfinished one, the
 * resume point is the most recent unfinished episode, Home CW
 * keeps finished episodes known to the card, and a subset delete
 * keeps the rest. Storage format is untouched by all of this.
 */
class PlaybackLogicRound80Test {

    private fun episode(
        seriesId: Int = 10,
        seasonId: Int = 2,
        episodeId: Int,
        positionMs: Long,
        durationMs: Long = 3_600_000L,
        updatedAt: Long,
        ended: Boolean = false
    ) = PlaybackRecord(
        type = "series", contentId = seriesId, title = "Series $seriesId",
        image = "", url = "https://example.invalid/$episodeId",
        quality = "720", sourceType = null,
        seasonId = seasonId, seasonTitle = "Season $seasonId",
        episodeId = episodeId, episodeTitle = "Episode $episodeId",
        positionMs = positionMs, durationMs = durationMs,
        updatedAt = updatedAt, ended = ended
    )

    private fun movie(id: Int, positionMs: Long, updatedAt: Long, ended: Boolean = false) =
        PlaybackRecord(
            type = "movie", contentId = id, title = "Movie $id",
            image = "", url = "https://example.invalid/m$id",
            quality = "720", sourceType = null,
            positionMs = positionMs, durationMs = 3_600_000L,
            updatedAt = updatedAt, ended = ended
        )

    /** Jason's screenshot case: ep1 + ep3 at 100%, ep2 at 57%. */
    private fun dexter() = listOf(
        episode(episodeId = 1, positionMs = 3_600_000L, updatedAt = 100L, ended = true),
        episode(episodeId = 2, positionMs = 2_052_000L, updatedAt = 300L),
        episode(episodeId = 3, positionMs = 3_600_000L, updatedAt = 200L, ended = true)
    )

    @Test
    fun jasonCase_finishedEpisodesVisibleInFinishedSection_resumeIsEp2() {
        val groups = consolidatePlaybackHistory(dexter())
        assertEquals(1, groups.size)
        val group = groups[0]
        // Resume point: the unfinished ep2, not a finished episode.
        assertEquals(2, group.representative.episodeId)
        assertTrue(group.hasUnfinished)
        assertTrue(group.hasFinished)
        assertFalse(group.isFinished)
        // Finished episodes tracked, in episode order.
        assertEquals(listOf(1, 3), group.finishedEpisodes.map { it.episodeId })
        assertEquals(listOf(2), group.unfinishedEpisodes.map { it.episodeId })
        // Finished card entry: most recently finished (ep3).
        assertEquals(3, group.finishedEntry?.episodeId)

        val (unfinished, finished) = splitHistorySections(groups)
        // Once in ناتمام (resume ep2) and once in تمام‌شده — the
        // finished episodes no longer vanish.
        assertEquals(listOf("series-10"), unfinished.map { it.groupKey })
        assertEquals(listOf("series-10"), finished.map { it.groupKey })
        assertEquals(2, unfinished[0].representative.episodeId)
        assertEquals(3, finished[0].finishedEntry?.episodeId)
    }

    @Test
    fun fullyFinishedTitle_onlyInFinishedSection_replaysLatestFinished() {
        val records = listOf(
            episode(episodeId = 1, positionMs = 3_600_000L, updatedAt = 100L, ended = true),
            episode(episodeId = 2, positionMs = 3_600_000L, updatedAt = 200L, ended = true)
        )
        val (unfinished, finished) = splitHistorySections(consolidatePlaybackHistory(records))
        assertTrue(unfinished.isEmpty())
        assertEquals(1, finished.size)
        assertTrue(finished[0].isFinished)
        assertEquals(2, finished[0].representative.episodeId)
        assertEquals(2, finished[0].finishedEntry?.episodeId)
    }

    @Test
    fun nothingFinished_onlyInUnfinishedSection_noFinishedEntry() {
        val records = listOf(episode(episodeId = 4, positionMs = 600_000L, updatedAt = 100L))
        val (unfinished, finished) = splitHistorySections(consolidatePlaybackHistory(records))
        assertEquals(1, unfinished.size)
        assertTrue(finished.isEmpty())
        assertNull(unfinished[0].finishedEntry)
    }

    @Test
    fun sections_noDuplicateTitleWithinSection_orderedBySectionActivity() {
        val older = episode(
            seriesId = 11, episodeId = 1, positionMs = 3_600_000L,
            updatedAt = 500L, ended = true
        )
        val movieFinished = movie(id = 7, positionMs = 3_600_000L, updatedAt = 400L, ended = true)
        val movieUnfinished = movie(id = 8, positionMs = 900_000L, updatedAt = 600L)
        val groups = consolidatePlaybackHistory(dexter() + older + movieFinished + movieUnfinished)
        val (unfinished, finished) = splitHistorySections(groups)
        assertEquals(unfinished.size, unfinished.map { it.groupKey }.distinct().size)
        assertEquals(finished.size, finished.map { it.groupKey }.distinct().size)
        // ناتمام by resume activity: movie 600, then Dexter ep2 300.
        assertEquals(listOf("movie-8-null-null", "series-10"), unfinished.map { it.groupKey })
        // تمام‌شده by finished activity: series 11 at 500, movie 400,
        // Dexter's latest finished ep3 at 200.
        assertEquals(
            listOf("series-11", "movie-7-null-null", "series-10"),
            finished.map { it.groupKey }
        )
    }

    @Test
    fun episodesSorted_seasonEpisodeOrder_forDeleteChoiceList() {
        val records = listOf(
            episode(seasonId = 2, episodeId = 1, positionMs = 100L, updatedAt = 300L),
            episode(seasonId = 1, episodeId = 9, positionMs = 100L, updatedAt = 100L),
            episode(seasonId = 1, episodeId = 2, positionMs = 100L, updatedAt = 200L)
        )
        val group = consolidatePlaybackHistory(records)[0]
        assertEquals(
            listOf(1 to 2, 1 to 9, 2 to 1),
            group.episodesSorted.map { it.seasonId to it.episodeId }
        )
    }

    @Test
    fun subsetDelete_keepsUntickedEpisodesAndTheirState() {
        // Mirrors removePlaybackGroup(tickedKeys): only ticked
        // records leave; the rest keep progress/finished state.
        val records = dexter()
        val ticked = records.filter { it.episodeId == 1 }.map { it.key }.toSet()
        val remaining = records.filterNot { it.key in ticked }
        val group = consolidatePlaybackHistory(remaining)[0]
        assertEquals(listOf(2, 3), group.episodesSorted.map { it.episodeId })
        assertEquals(2, group.representative.episodeId)
        assertEquals(listOf(3), group.finishedEpisodes.map { it.episodeId })
        // Deleting the unfinished episode instead leaves a finished
        // title that replays its latest finished episode.
        val tickedUnfinished = records.filter { it.episodeId == 2 }.map { it.key }.toSet()
        val finishedOnly = consolidatePlaybackHistory(
            records.filterNot { it.key in tickedUnfinished }
        )[0]
        assertTrue(finishedOnly.isFinished)
        assertEquals(3, finishedOnly.representative.episodeId)
    }

    @Test
    fun homeContinueWatching_oneCard_finishedEpisodesStillKnown() {
        val row = continueWatchingGroups(dexter(), "series")
        assertEquals(1, row.size)
        assertEquals(2, row[0].representative.episodeId)
        // Not filtered away before consolidation: the delete-choice
        // dialog can list (and keep) the finished episodes.
        assertEquals(listOf(1, 2, 3), row[0].episodesSorted.map { it.episodeId })
    }

    @Test
    fun homeContinueWatching_excludesFinishedOnlyAndUnstartedAndOtherType() {
        val records = listOf(
            // Finished-only series: no CW card.
            episode(seriesId = 20, episodeId = 1, positionMs = 3_600_000L, updatedAt = 300L, ended = true),
            // Unstarted (position 0) only: no CW card.
            episode(seriesId = 21, episodeId = 1, positionMs = 0L, updatedAt = 200L),
            // Started unfinished movie: not in the series row.
            movie(id = 22, positionMs = 600_000L, updatedAt = 400L)
        )
        assertTrue(continueWatchingGroups(records, "series").isEmpty())
        val movieRow = continueWatchingGroups(records, "movie")
        assertEquals(1, movieRow.size)
        assertEquals(22, movieRow[0].representative.contentId)
    }

    @Test
    fun resumePoint_mostRecentUnfinishedWins_overOlderUnfinishedAndNewerFinished() {
        val records = listOf(
            episode(episodeId = 1, positionMs = 600_000L, updatedAt = 100L),
            episode(episodeId = 2, positionMs = 900_000L, updatedAt = 200L),
            episode(episodeId = 3, positionMs = 3_600_000L, updatedAt = 300L, ended = true)
        )
        val group = consolidatePlaybackHistory(records)[0]
        assertEquals(2, group.representative.episodeId)
        assertEquals(3, group.finishedEntry?.episodeId)
    }
}
