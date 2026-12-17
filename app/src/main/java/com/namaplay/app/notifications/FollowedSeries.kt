package com.namaplay.app.notifications

import kotlinx.serialization.Serializable

/**
 * Round 48 (item 5) — a series the user follows for new-episode
 * notifications. Device-only: no account, no push service; a periodic
 * WorkManager check (see [NewEpisodeWorker]) compares the catalogue
 * against [lastSeenTotalEpisodes] and posts a local notification when
 * the count grows.
 *
 * Persisted as a JSON array in SharedPreferences — see
 * [FollowedSeriesStore] for the exact file/key (backup integration
 * reads the same shape).
 */
@Serializable
data class FollowedSeries(
    val seriesId: Int,
    val title: String,
    val faTitle: String? = null,
    val posterUrl: String = "",
    val followedAt: Long = System.currentTimeMillis(),
    /**
     * Distinct real-episode count at the last successful check (logical
     * counting, quality variants de-duplicated — see
     * [NewEpisodeDetector.snapshotOf]). Null until a baseline exists:
     * following a series whose seasons have not loaded yet stores null,
     * and the first successful background check then sets the baseline
     * WITHOUT notifying about episodes that already existed.
     */
    val lastSeenTotalEpisodes: Int? = null,
    /** Logical season number of the latest known episode, when parseable. */
    val lastSeenSeason: Int? = null,
    /** Episode number within [lastSeenSeason], when parseable. */
    val lastSeenEpisode: Int? = null,
    /** Epoch millis of the last successful check; 0 = never checked. */
    val lastCheckedAt: Long = 0L
)
