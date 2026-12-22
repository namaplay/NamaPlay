package com.namaplay.app.notifications

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.notifications.NewEpisodeDetector.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 48 (item 5): pure new-episode detection contract.
 *
 * The API returns one season object per quality/dub variant of the
 * same logical season, so snapshots must count distinct logical
 * episodes — a new 1080 track of old episodes is NOT a new episode.
 */
class NewEpisodeDetectorTest {

    private fun episode(number: Int, title: String = "قسمت $number") = Episode(
        id = number, title = title, description = "",
        duration = null, image = "", sources = emptyList()
    )

    private fun season(id: Int, title: String, episodes: IntRange) = Season(
        id = id, title = title, episodes = episodes.map { episode(it) }
    )

    @Test
    fun `first follow sets baseline without notifying`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(season(1, "فصل اول 720 زیرنویس", 1..8))
        )
        val result = NewEpisodeDetector.evaluate(null, snapshot)
        assertTrue(result is Result.Baseline)
        assertEquals(8, (result as Result.Baseline).snapshot.totalEpisodes)
    }

    @Test
    fun `increase reports the number of new episodes`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(season(1, "فصل اول 720 زیرنویس", 1..10))
        )
        val result = NewEpisodeDetector.evaluate(8, snapshot)
        assertTrue(result is Result.NewEpisodes)
        assertEquals(2, (result as Result.NewEpisodes).newCount)
        assertEquals(1, result.snapshot.latestSeason)
        assertEquals(10, result.snapshot.latestEpisode)
    }

    @Test
    fun `no change does not notify`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(season(1, "فصل اول 720 زیرنویس", 1..8))
        )
        assertTrue(NewEpisodeDetector.evaluate(8, snapshot) is Result.NoChange)
    }

    @Test
    fun `decrease re-baselines silently`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(season(1, "فصل اول 720 زیرنویس", 1..6))
        )
        val result = NewEpisodeDetector.evaluate(8, snapshot)
        assertTrue(result is Result.Decreased)
        assertEquals(6, (result as Result.Decreased).snapshot.totalEpisodes)
    }

    @Test
    fun `removed series keeps the old baseline`() {
        val empty = NewEpisodeDetector.snapshotOf(emptyList())
        assertEquals(0, empty.totalEpisodes)
        assertTrue(NewEpisodeDetector.evaluate(8, empty) is Result.Unavailable)
        // Round 93: an empty snapshot is never a baseline — a
        // series followed before seasons loaded must not store 0
        // and then report every existing episode as new.
        assertTrue(NewEpisodeDetector.evaluate(null, empty) is Result.Unavailable)
        assertTrue(NewEpisodeDetector.evaluate(0, empty) is Result.Unavailable)
    }

    @Test
    fun `quality variants of the same season are not double counted`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(
                season(1, "فصل اول 720 زیرنویس", 1..8),
                season(2, "فصل اول 1080 زیرنویس", 1..8),
                season(3, "فصل اول 720 دوبله پارسی", 1..8)
            )
        )
        assertEquals(8, snapshot.totalEpisodes)
        assertTrue(NewEpisodeDetector.evaluate(8, snapshot) is Result.NoChange)
    }

    @Test
    fun `new season counts once across variants and reports latest`() {
        val snapshot = NewEpisodeDetector.snapshotOf(
            listOf(
                season(1, "فصل اول 720 زیرنویس", 1..8),
                season(2, "فصل اول 1080 زیرنویس", 1..8),
                season(3, "فصل دوم 720 زیرنویس", 1..3),
                season(4, "فصل دوم 1080 زیرنویس", 1..3)
            )
        )
        assertEquals(11, snapshot.totalEpisodes)
        assertEquals(2, snapshot.latestSeason)
        assertEquals(3, snapshot.latestEpisode)
        val result = NewEpisodeDetector.evaluate(8, snapshot)
        assertTrue(result is Result.NewEpisodes)
        assertEquals(3, (result as Result.NewEpisodes).newCount)
    }

    @Test
    fun `teasers do not count as episodes`() {
        val withTeaser = Season(
            id = 1, title = "فصل اول 720 زیرنویس",
            episodes = (1..8).map { episode(it) } +
                episode(99, title = "تیزر")
        )
        assertEquals(8, NewEpisodeDetector.snapshotOf(listOf(withTeaser)).totalEpisodes)
    }

    @Test
    fun `persian digit episode numbers parse`() {
        assertEquals(12, NewEpisodeDetector.episodeNumberOf("قسمت ۱۲"))
        assertEquals(5, NewEpisodeDetector.episodeNumberOf("S02E05"))
        assertEquals(null, NewEpisodeDetector.episodeNumberOf("پایان"))
    }
}
