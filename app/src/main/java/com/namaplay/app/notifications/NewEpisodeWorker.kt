package com.namaplay.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.namaplay.app.data.repository.SeasonsRepository
import kotlinx.coroutines.CancellationException

/**
 * Round 48 (item 5) — periodic background check for new episodes of
 * followed series (scheduled by [NewEpisodeNotifications.syncSchedule],
 * every 6 hours with a connected-network constraint).
 *
 * Per series: fetch seasons through the existing repository, snapshot
 * the logical episode count, compare with the persisted baseline
 * ([NewEpisodeDetector]). The baseline is written back only after a
 * successful fetch, so a failed check never swallows a new episode;
 * a series that returns no episodes keeps its old baseline
 * ([NewEpisodeDetector.Result.Unavailable]).
 */
class NewEpisodeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val followed = FollowedSeriesStore.loadAll(applicationContext)
        if (followed.isEmpty()) {
            // Nothing followed any more: make sure no schedule lingers.
            NewEpisodeNotifications.syncSchedule(applicationContext)
            return Result.success()
        }

        val repository = SeasonsRepository(applicationContext)
        var anyFailure = false

        for (series in followed) {
            try {
                val seasons = repository.getSeasons(series.seriesId)
                val snapshot = NewEpisodeDetector.snapshotOf(seasons)
                when (val result = NewEpisodeDetector.evaluate(
                    series.lastSeenTotalEpisodes,
                    series.lastSeenSeason,
                    series.lastSeenEpisode,
                    snapshot
                )) {
                    is NewEpisodeDetector.Result.NewEpisodes -> {
                        // Round 112: advance the baseline only
                        // when the alert really posted. If
                        // notifications are off/revoked/blocked,
                        // keep the old baseline (stamp the check
                        // only) so the episode is announced once
                        // alerts can appear again, instead of
                        // being swallowed for good.
                        val posted = NewEpisodeNotifications.postNewEpisode(
                            applicationContext, series, result.newCount, result.snapshot
                        )
                        FollowedSeriesStore.updateIfFollowed(
                            applicationContext,
                            if (posted) {
                                series.withSnapshot(result.snapshot)
                            } else {
                                series.copy(
                                    lastCheckedAt = System.currentTimeMillis()
                                )
                            }
                        )
                    }
                    is NewEpisodeDetector.Result.Baseline ->
                        FollowedSeriesStore.updateIfFollowed(
                            applicationContext, series.withSnapshot(result.snapshot)
                        )
                    is NewEpisodeDetector.Result.NoChange ->
                        FollowedSeriesStore.updateIfFollowed(
                            applicationContext, series.withSnapshot(result.snapshot)
                        )
                    is NewEpisodeDetector.Result.Decreased ->
                        // Round 110: episodes removed / season
                        // re-cut / a transient partial catalogue
                        // answer. The baseline never moves
                        // backwards (re-baselining down made the
                        // next full answer report known episodes
                        // as new); keep it and only stamp the
                        // check, like Unavailable. A genuine new
                        // episode still notifies once the total
                        // passes the kept baseline.
                        FollowedSeriesStore.updateIfFollowed(
                            applicationContext,
                            series.copy(lastCheckedAt = System.currentTimeMillis())
                        )
                    NewEpisodeDetector.Result.Unavailable ->
                        // Series gone or empty response: keep the old
                        // baseline, only stamp the check time.
                        FollowedSeriesStore.updateIfFollowed(
                            applicationContext,
                            series.copy(lastCheckedAt = System.currentTimeMillis())
                        )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // One series failing (network, removed series, parse)
                // must not block the others; its baseline stays put and
                // the whole run retries with backoff. Series already
                // updated above will simply read as NoChange on retry,
                // so no duplicate notifications.
                anyFailure = true
            }
        }

        // Round 93 audit: bounded retries. A permanently failing
        // series (removed from the catalogue) used to retry with
        // backoff forever, re-fetching every followed series each
        // time; after MAX_ATTEMPTS the next periodic run tries
        // again instead.
        return if (anyFailure && runAttemptCount < MAX_ATTEMPTS) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }

    private fun FollowedSeries.withSnapshot(
        snapshot: NewEpisodeDetector.EpisodeSnapshot
    ): FollowedSeries = copy(
        lastSeenTotalEpisodes = snapshot.totalEpisodes,
        lastSeenSeason = snapshot.latestSeason ?: lastSeenSeason,
        lastSeenEpisode = snapshot.latestEpisode ?: lastSeenEpisode,
        lastCheckedAt = System.currentTimeMillis()
    )
}
