package com.namaplay.app.notifications

import android.content.Context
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
        loadAllLocked(context)
    }

    fun isFollowed(context: Context, seriesId: Int): Boolean =
        loadAll(context).any { it.seriesId == seriesId }

    /** Adds (or replaces, keeping the original followedAt) one series. */
    fun follow(context: Context, followed: FollowedSeries) {
        synchronized(lock) {
            val current = loadAllLocked(context)
            val existing = current.firstOrNull { it.seriesId == followed.seriesId }
            val merged = if (existing != null) {
                // Re-following must not reset an established baseline.
                followed.copy(
                    followedAt = existing.followedAt,
                    lastSeenTotalEpisodes = followed.lastSeenTotalEpisodes
                        ?: existing.lastSeenTotalEpisodes,
                    lastSeenSeason = followed.lastSeenSeason ?: existing.lastSeenSeason,
                    lastSeenEpisode = followed.lastSeenEpisode ?: existing.lastSeenEpisode,
                    lastCheckedAt = maxOf(followed.lastCheckedAt, existing.lastCheckedAt)
                )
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
            if (current.none { it.seriesId == updated.seriesId }) return
            saveAllLocked(
                context,
                current.map { if (it.seriesId == updated.seriesId) updated else it }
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
