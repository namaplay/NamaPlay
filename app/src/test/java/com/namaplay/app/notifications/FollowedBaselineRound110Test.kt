package com.namaplay.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 110 — the followed-series new-episode baseline never
 * moves backwards, so a transient partial catalogue answer (or a
 * stale write-back) cannot make already-known episodes look new
 * on the next check.
 */
class FollowedBaselineRound110Test {

    private fun series(
        total: Int?,
        season: Int?,
        episode: Int?,
        checkedAt: Long = 1000L
    ) = FollowedSeries(
        seriesId = 7,
        title = "Series",
        followedAt = 500L,
        lastSeenTotalEpisodes = total,
        lastSeenSeason = season,
        lastSeenEpisode = episode,
        lastCheckedAt = checkedAt
    )

    @Test
    fun `decreased total keeps the higher baseline`() {
        val merged = FollowedSeriesStore.monotonicBaseline(
            existing = series(24, 2, 12),
            incoming = series(18, 2, 6, checkedAt = 2000L)
        )
        assertEquals(24, merged.lastSeenTotalEpisodes)
        assertEquals(2, merged.lastSeenSeason)
        assertEquals(12, merged.lastSeenEpisode)
        // The check stamp still advances.
        assertEquals(2000L, merged.lastCheckedAt)
    }

    @Test
    fun `genuine increase advances the baseline`() {
        val merged = FollowedSeriesStore.monotonicBaseline(
            existing = series(24, 2, 12),
            incoming = series(25, 3, 1)
        )
        assertEquals(25, merged.lastSeenTotalEpisodes)
        assertEquals(3, merged.lastSeenSeason)
        assertEquals(1, merged.lastSeenEpisode)
    }

    @Test
    fun `same total older latest does not move the pair back`() {
        val merged = FollowedSeriesStore.monotonicBaseline(
            existing = series(24, 2, 12),
            incoming = series(24, 2, 11)
        )
        assertEquals(24, merged.lastSeenTotalEpisodes)
        assertEquals(12, merged.lastSeenEpisode)
    }

    @Test
    fun `unknown incoming baseline never erases a known one`() {
        val merged = FollowedSeriesStore.monotonicBaseline(
            existing = series(24, 2, 12),
            incoming = series(null, null, null)
        )
        assertEquals(24, merged.lastSeenTotalEpisodes)
        assertEquals(2, merged.lastSeenSeason)
        assertEquals(12, merged.lastSeenEpisode)
    }

    @Test
    fun `first baseline is adopted as-is`() {
        val merged = FollowedSeriesStore.monotonicBaseline(
            existing = series(null, null, null),
            incoming = series(10, 1, 10)
        )
        assertEquals(10, merged.lastSeenTotalEpisodes)
        assertEquals(1, merged.lastSeenSeason)
        assertEquals(10, merged.lastSeenEpisode)
        val stillUnknown = FollowedSeriesStore.monotonicBaseline(
            existing = series(null, null, null),
            incoming = series(null, null, null)
        )
        assertNull(stillUnknown.lastSeenTotalEpisodes)
    }

    @Test
    fun `detector still reports a decrease without notifying`() {
        val result = NewEpisodeDetector.evaluate(
            previousTotal = 24,
            previousSeason = 2,
            previousEpisode = 12,
            current = NewEpisodeDetector.EpisodeSnapshot(18, 2, 6)
        )
        assertTrue(result is NewEpisodeDetector.Result.Decreased)
    }
}
