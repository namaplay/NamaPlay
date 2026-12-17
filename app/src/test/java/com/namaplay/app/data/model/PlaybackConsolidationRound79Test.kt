package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 79, Worker D, item 7 — one CW / Last Watched card per
 * series. Representative = most recently active unfinished
 * episode, else most recently active finished; a series is
 * finished only when every episode is. Consolidation is on read:
 * every episode record is retained behind the card.
 */
class PlaybackConsolidationRound79Test {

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

    private fun movie(id: Int, positionMs: Long, updatedAt: Long) = PlaybackRecord(
        type = "movie", contentId = id, title = "Movie $id",
        image = "", url = "https://example.invalid/m$id",
        quality = "720", sourceType = null,
        positionMs = positionMs, durationMs = 3_600_000L, updatedAt = updatedAt
    )

    @Test
    fun screenshotCase_twoUnfinishedEpisodes_oneCard_latestActivityWins() {
        // Dexter: ep1 52% at 22:09, ep7 ~0% at 18:59.
        val ep1 = episode(episodeId = 1, positionMs = 1_872_000L, updatedAt = 200L)
        val ep7 = episode(episodeId = 7, positionMs = 1_000L, updatedAt = 100L)
        val result = consolidatePlaybackHistory(listOf(ep1, ep7))
        assertEquals(1, result.size)
        assertEquals(1, result[0].representative.episodeId)
        assertFalse(result[0].isFinished)
        // No data loss: both episodes retained, representative first.
        assertEquals(listOf(1, 7), result[0].episodes.map { it.episodeId })
        assertEquals(2, result[0].episodeCount)
    }

    @Test
    fun unfinishedOlderEpisode_beatsFinishedLatest_seriesStaysUnfinished() {
        val finishedLatest = episode(
            episodeId = 10, positionMs = 3_600_000L, updatedAt = 300L, ended = true
        )
        val unfinishedOlder = episode(episodeId = 3, positionMs = 600_000L, updatedAt = 100L)
        val result = consolidatePlaybackHistory(listOf(finishedLatest, unfinishedOlder))
        assertEquals(1, result.size)
        assertEquals(3, result[0].representative.episodeId)
        assertFalse("unfinished episode must not hide in تمام‌شده", result[0].isFinished)
    }

    @Test
    fun allEpisodesFinished_seriesFinished_latestFinishedShown() {
        val ep1 = episode(episodeId = 1, positionMs = 3_600_000L, updatedAt = 100L, ended = true)
        val ep2 = episode(episodeId = 2, positionMs = 3_590_000L, updatedAt = 200L)
        val result = consolidatePlaybackHistory(listOf(ep1, ep2))
        assertEquals(1, result.size)
        assertEquals(2, result[0].representative.episodeId)
        assertTrue(result[0].isFinished)
    }

    @Test
    fun differentSeriesAndMovies_neverGrouped_orderByRepresentativeActivity() {
        val dexterOld = episode(seriesId = 10, episodeId = 1, positionMs = 100L, updatedAt = 100L)
        val dexterNew = episode(seriesId = 10, episodeId = 2, positionMs = 100L, updatedAt = 400L)
        val other = episode(seriesId = 11, episodeId = 1, positionMs = 100L, updatedAt = 300L)
        val film = movie(id = 10, positionMs = 100L, updatedAt = 200L)
        val result = consolidatePlaybackHistory(listOf(dexterOld, other, film, dexterNew))
        assertEquals(3, result.size)
        assertEquals(listOf("series-10", "series-11", "movie-10-null-null"),
            result.map { it.groupKey })
        assertEquals(2, result[0].representative.episodeId)
    }

    @Test
    fun singleEpisodeAndEmpty_unchanged() {
        assertTrue(consolidatePlaybackHistory(emptyList()).isEmpty())
        val only = episode(episodeId = 5, positionMs = 100L, updatedAt = 50L)
        val result = consolidatePlaybackHistory(listOf(only))
        assertEquals(1, result.size)
        assertEquals(only, result[0].representative)
        assertEquals(1, result[0].episodeCount)
    }

    @Test
    fun tieOnUpdatedAt_deterministicHigherEpisodeWins() {
        val ep1 = episode(episodeId = 1, positionMs = 100L, updatedAt = 100L)
        val ep2 = episode(episodeId = 2, positionMs = 100L, updatedAt = 100L)
        assertEquals(2, consolidatePlaybackHistory(listOf(ep1, ep2))[0].representative.episodeId)
        assertEquals(2, consolidatePlaybackHistory(listOf(ep2, ep1))[0].representative.episodeId)
    }

    @Test
    fun cwRowEligibilityFilterThenConsolidate_onePosterPerSeries() {
        // Mirrors ContinueWatchingSection: position>0 + unfinished, then consolidate.
        val records = listOf(
            episode(episodeId = 1, positionMs = 1_872_000L, updatedAt = 200L),
            episode(episodeId = 7, positionMs = 1_000L, updatedAt = 100L),
            episode(episodeId = 8, positionMs = 0L, updatedAt = 300L),
            episode(episodeId = 9, positionMs = 3_600_000L, updatedAt = 400L, ended = true)
        )
        val row = consolidatePlaybackHistory(
            records.filter { it.type == "series" && it.positionMs > 0L && !it.isFinished }
        )
        assertEquals(1, row.size)
        assertEquals(1, row[0].representative.episodeId)
    }
}
