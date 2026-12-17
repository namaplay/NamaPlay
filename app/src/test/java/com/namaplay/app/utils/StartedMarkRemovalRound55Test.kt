package com.namaplay.app.utils

import com.namaplay.app.data.model.PlaybackKey
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.WatchedEpisode
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 55, item 3 — «شروع‌شده» persisted after removing a title from
 * Continue Watching.
 *
 * Root cause: two stores. Playing an episode writes a playback-history
 * record (Continue Watching / Last Watched, progress, resume) AND a
 * watched-episode mark. The episode row shows the history progress /
 * finished / position label while a history record exists and only
 * falls back to the mark («شروع‌شده») when there is none — so removing
 * the history entry unmasked the mark instead of clearing the state.
 *
 * Fix: StorageUtils.removePlayback / clearPlaybackHistory also clear
 * the started mark of exactly the episode(s) removed. These tests pin
 * that pure state logic (the Context-bound file writes around it are
 * the pre-existing ones).
 */
class StartedMarkRemovalRound55Test {

    private fun mark(seriesId: Int, seasonId: Int, episodeId: Int) =
        WatchedEpisode(seriesId, seasonId, episodeId, watchedAt = 1_765_200_000_000L)

    private fun record(
        type: String, contentId: Int, seasonId: Int? = null,
        episodeId: Int? = null, ended: Boolean = false
    ) = PlaybackRecord(
        type = type, contentId = contentId, title = "Title $contentId",
        image = "https://example.invalid/poster.jpg",
        url = "https://example.invalid/v.mp4", quality = "720",
        sourceType = null, seasonId = seasonId, episodeId = episodeId,
        positionMs = 60_000L, durationMs = 2_700_000L,
        updatedAt = 1_765_200_000_000L, ended = ended
    )

    // The reported case: episode 1 removed from Continue Watching must
    // lose its «شروع‌شده» mark; nothing else may lose theirs.
    @Test
    fun removingEpisodeClearsOnlyItsOwnStartedMark() {
        val watched = listOf(
            mark(seriesId = 10, seasonId = 1, episodeId = 1), // removed
            mark(seriesId = 10, seasonId = 1, episodeId = 2), // next episode
            mark(seriesId = 10, seasonId = 2, episodeId = 1), // next season
            mark(seriesId = 11, seasonId = 1, episodeId = 1)  // other series
        )
        val remaining = StorageUtils.watchedEpisodesAfterPlaybackRemoval(
            PlaybackKey("series", contentId = 10, seasonId = 1, episodeId = 1), watched
        )
        assertEquals(watched.drop(1), remaining)
    }

    @Test
    fun removingEpisodeClearsDuplicateMarksOfThatEpisode() {
        val watched = listOf(mark(10, 1, 1), mark(10, 1, 1), mark(10, 1, 2))
        val remaining = StorageUtils.watchedEpisodesAfterPlaybackRemoval(
            PlaybackKey("series", 10, 1, 1), watched
        )
        assertEquals(listOf(mark(10, 1, 2)), remaining)
    }

    @Test
    fun removingEpisodeWithoutAMarkChangesNothing() {
        val watched = listOf(mark(10, 1, 2))
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("series", 10, 1, 1), watched
            )
        )
        assertEquals(
            emptyList<WatchedEpisode>(),
            StorageUtils.watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("series", 10, 1, 1), emptyList()
            )
        )
    }

    // Movies have no started mark; removing one must not touch any
    // episode's mark, even one whose ids coincide with the movie id.
    @Test
    fun removingMovieLeavesAllStartedMarks() {
        val watched = listOf(mark(10, 1, 1), mark(11, 1, 1))
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("movie", contentId = 10), watched
            )
        )
    }

    // A malformed series key (no season/episode) identifies no episode,
    // so it must clear no mark rather than guessing.
    @Test
    fun removingSeriesKeyWithoutEpisodeLeavesAllStartedMarks() {
        val watched = listOf(mark(10, 1, 1))
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("series", contentId = 10), watched
            )
        )
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("series", contentId = 10, seasonId = 1), watched
            )
        )
    }

    // Clear-all Last Watched: marks of the cleared entries go —
    // including a finished episode's, which would otherwise resurface
    // as «شروع‌شده» once its finished label is gone.
    @Test
    fun clearingHistoryClearsMarksOfClearedEpisodes() {
        val cleared = listOf(
            record("series", 10, seasonId = 1, episodeId = 1),
            record("series", 10, seasonId = 1, episodeId = 2, ended = true),
            record("movie", 20)
        )
        val watched = listOf(
            mark(10, 1, 1), mark(10, 1, 2), mark(10, 1, 3), mark(11, 1, 1)
        )
        assertEquals(
            listOf(mark(10, 1, 3), mark(11, 1, 1)),
            StorageUtils.watchedEpisodesAfterPlaybackClear(cleared, watched)
        )
    }

    // A mark with no history entry (legacy mark, or restored from a
    // backup without its history entry) is not part of what clear-all
    // cleared, so it survives; backup/restore of watched episodes is
    // unchanged by this fix.
    @Test
    fun clearingHistoryKeepsMarksWithoutHistoryEntry() {
        val watched = listOf(mark(10, 1, 1), mark(11, 2, 3))
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackClear(emptyList(), watched)
        )
        assertEquals(
            watched,
            StorageUtils.watchedEpisodesAfterPlaybackClear(
                listOf(record("movie", 10), record("series", 12, 1, 1)), watched
            )
        )
    }
}
