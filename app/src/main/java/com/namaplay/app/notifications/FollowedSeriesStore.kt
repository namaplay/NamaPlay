package com.namaplay.app.notifications

import android.content.Context
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.utils.StorageUtils
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Round 48 (item 5) — persistence for followed series, following the
 * existing SharedPreferences/JSON pattern (see StorageUtils search
 * history).
 *
 * Storage contract (for backup integration):
 *  - SharedPreferences file: "followed_series"
 *  - Key: "followed_series_json"
 *  - Value: JSON array of [FollowedSeries] objects:
 *    [{"seriesId":123,"title":"…","faTitle":"…"|null,
 *      "posterUrl":"https://…","followedAt":1730000000000,
 *      "lastSeenTotalEpisodes":24|null,"lastSeenSeason":2|null,
 *      "lastSeenEpisode":5|null,"lastCheckedAt":1730000000000}]
 *    Unknown keys are ignored on read, so older/newer shapes coexist.
 */
object FollowedSeriesStore {

    const val PREFS_NAME = "followed_series"
    const val KEY_FOLLOWED_SERIES_JSON = "followed_series_json"

    private val json = Json { ignoreUnknownKeys = true }

    // The UI thread (follow toggle, list screen) and the WorkManager
    // worker can touch the store concurrently; every read-modify-write
    // goes through this lock so a worker baseline update cannot clobber
    // a just-followed series (or vice versa).
    private val lock = Any()

    fun loadAll(context: Context): List<FollowedSeries> = synchronized(lock) {
        // Round 94 (item 2): a series followed before faTitle
        // existed (or from a favourite that had lost it) heals its
        // Persian title from the same series' favourite, so the
        // followed list and new-episode notifications show Persian
        // with the Persian-titles option ON. Read-side only; the
        // next follow/worker write persists it.
        val followed = loadAllLocked(context)
        if (followed.none { it.faTitle == null }) followed
        else backfillFollowedFaTitles(
            followed,
            StorageUtils.loadAllFavorites(context)
        )
    }

    /** Round 94 (item 2): fill a missing faTitle from the same
     * series' favourite; a stored faTitle always wins. Pure. */
    internal fun backfillFollowedFaTitles(
        followed: List<FollowedSeries>,
        favorites: List<FavoriteItem>
    ): List<FollowedSeries> {
        if (followed.none { it.faTitle == null }) return followed
        val known = favorites
            .filter { it.type != "movie" && it.faTitle != null }
            .associate { it.id to it.faTitle!! }
        if (known.isEmpty()) return followed
        return followed.map { series ->
            if (series.faTitle != null) series
            else known[series.seriesId]?.let { series.copy(faTitle = it) } ?: series
        }
    }

    /**
     * Round 110: the new-episode baseline never moves backwards.
     * A transient partial catalogue answer (fewer episodes than
     * the baseline), a same-total swap to an older latest
     * episode, a re-follow from a surface holding an older
     * snapshot, or a worker write-back built from a stale copy
     * used to lower the baseline — and the next full check then
     * reported already-known episodes as new. [incoming] wins
     * for identity fields; the baseline fields merge
     * monotonically against [existing]. Pure.
     */
    internal fun monotonicBaseline(
        existing: FollowedSeries,
        incoming: FollowedSeries
    ): FollowedSeries {
        val total = listOfNotNull(
            existing.lastSeenTotalEpisodes,
            incoming.lastSeenTotalEpisodes
        ).maxOrNull()
        // Latest (season, episode) pair: lexicographic max, a
        // known pair always beats an unknown one.
        val existingPair = existing.lastSeenSeason?.let {
            it to (existing.lastSeenEpisode ?: 0)
        }
        val incomingPair = incoming.lastSeenSeason?.let {
            it to (incoming.lastSeenEpisode ?: 0)
        }
        val latestPair = listOfNotNull(existingPair, incomingPair)
            .maxWithOrNull(
                compareBy<Pair<Int, Int>> { it.first }
                    .thenBy { it.second }
            )
        return incoming.copy(
            faTitle = incoming.faTitle ?: existing.faTitle,
            followedAt = minOf(existing.followedAt, incoming.followedAt),
            lastSeenTotalEpisodes = total,
            lastSeenSeason = latestPair?.first,
            lastSeenEpisode = latestPair?.second?.takeIf { it > 0 }
                ?: incoming.lastSeenEpisode ?: existing.lastSeenEpisode,
            lastCheckedAt = maxOf(
                existing.lastCheckedAt, incoming.lastCheckedAt
            )
        )
    }

    fun isFollowed(context: Context, seriesId: Int): Boolean =
        loadAll(context).any { it.seriesId == seriesId }

    /** Adds (or replaces, keeping the original followedAt) one series. */
    fun follow(context: Context, followed: FollowedSeries) {
        synchronized(lock) {
            val current = loadAllLocked(context)
            val existing = current.firstOrNull { it.seriesId == followed.seriesId }
            val merged = if (existing != null) {
                // Re-following must not reset (or lower, round
                // 110) an established baseline, nor erase a known
                // Persian title (round 94, item 2).
                monotonicBaseline(existing, followed)
            } else followed
            saveAllLocked(
                context,
                current.filterNot { it.seriesId == followed.seriesId } + merged
            )
        }
    }

    fun unfollow(context: Context, seriesId: Int) {
        synchronized(lock) {
            saveAllLocked(
                context,
                loadAllLocked(context).filterNot { it.seriesId == seriesId }
            )
        }
    }

    /**
     * Worker write-back: replaces the stored entry only if the series
     * is still followed (the user may have unfollowed mid-check — a
     * worker must never resurrect it).
     */
    fun updateIfFollowed(context: Context, updated: FollowedSeries) {
        synchronized(lock) {
            val current = loadAllLocked(context)
            val existing = current.firstOrNull { it.seriesId == updated.seriesId }
                ?: return
            // Round 94 (item 2): a worker write-back built from a
            // stale copy must not erase a known Persian title.
            // Round 110: nor lower the baseline (monotonic merge).
            val merged = monotonicBaseline(existing, updated)
            saveAllLocked(
                context,
                current.map { if (it.seriesId == merged.seriesId) merged else it }
            )
        }
    }

    private fun loadAllLocked(context: Context): List<FollowedSeries> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FOLLOWED_SERIES_JSON, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<FollowedSeries>>(raw)
                .filter { it.seriesId > 0 }
                .distinctBy { it.seriesId }
        } catch (_: Exception) {
            // Corrupt value: behave as "nothing followed" rather than
            // crashing the worker / details screen; the next follow
            // rewrites the key cleanly.
            emptyList()
        }
    }

    private fun saveAllLocked(context: Context, followed: List<FollowedSeries>) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOLLOWED_SERIES_JSON, json.encodeToString(followed))
            .apply()
    }
}
