package com.namaplay.app.notifications

import android.content.Context
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.utils.JsonSalvage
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
 *      "lastSeenEpisode":5|null,"lastCheckedAt":1730000000000,
 *      "year":2008,"countries":[…]}]
 *    Unknown keys are ignored on read, so older/newer shapes coexist.
 */
object FollowedSeriesStore {

    const val PREFS_NAME = "followed_series"
    const val KEY_FOLLOWED_SERIES_JSON = "followed_series_json"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Where corrupt bytes are quarantined before a save replaces them. */
    private const val KEY_FOLLOWED_SERIES_JSON_CORRUPT =
        "followed_series_json_corrupt"

    // The UI thread (follow toggle, list screen) and the WorkManager
    // worker can touch the store concurrently; every read-modify-write
    // goes through this lock so a worker baseline update cannot clobber
    // a just-followed series (or vice versa).
    private val lock = Any()

    fun loadAll(context: Context): List<FollowedSeries> {
        // A series followed before faTitle/year existed (or from
        // a favourite that had lost them) heals its Persian
        // title, year and countries from the same series'
        // favourite. Read-side only; the next follow/worker
        // write persists it. The favourites read happens
        // OUTSIDE [lock]: playback-history loading reads this
        // store while holding StorageUtils' monitor, so taking
        // that monitor under [lock] would invert the order.
        val followed = synchronized(lock) { loadAllLocked(context) }
        if (followed.none {
                it.faTitle == null || it.year <= 0 ||
                    it.countries.isEmpty()
            }
        ) return followed
        return backfillFollowedFaTitles(
            followed,
            StorageUtils.loadAllFavorites(context)
        )
    }

    /** Fill a missing faTitle/year/countries from the same
     * series' favourite; stored values always win. Pure. */
    internal fun backfillFollowedFaTitles(
        followed: List<FollowedSeries>,
        favorites: List<FavoriteItem>
    ): List<FollowedSeries> {
        if (followed.none {
                it.faTitle == null || it.year <= 0 ||
                    it.countries.isEmpty()
            }
        ) return followed
        val known = favorites
            .filter { it.type != "movie" }
            .associateBy { it.id }
        if (known.isEmpty()) return followed
        return followed.map { series ->
            val favorite = known[series.seriesId] ?: return@map series
            series.copy(
                faTitle = series.faTitle ?: favorite.faTitle,
                year = series.year.takeIf { it > 0 }
                    ?: favorite.year.takeIf { it > 0 } ?: 0,
                countries = series.countries.ifEmpty {
                    favorite.country
                }
            )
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
            ),
            // A write-back that never knew the year/countries
            // must not erase the ones already stored.
            year = incoming.year.takeIf { it > 0 }
                ?: existing.year,
            countries = incoming.countries.ifEmpty {
                existing.countries
            }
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

    /**
     * Decode the stored array, salvaging every complete
     * record from a corrupt/truncated value (the history/
     * downloads rule). The old decode-or-empty meant one
     * bad record read as "nothing followed" and the next
     * follow/worker write persisted that empty transient
     * over every followed series. Returns the records plus
     * whether the stored bytes were corrupt, so the caller
     * can quarantine them before any save replaces them.
     * Pure, so the rule is unit-tested without a Context.
     */
    internal fun decodeFollowedSeries(
        raw: String
    ): Pair<List<FollowedSeries>, Boolean> {
        if (raw.isBlank()) return emptyList<FollowedSeries>() to false
        return try {
            val decoded = json.decodeFromString<List<FollowedSeries>>(raw)
            val clean = decoded
                .filter { it.seriesId > 0 }
                .distinctBy { it.seriesId }
            clean to (clean.size != decoded.size)
        } catch (_: Exception) {
            val salvaged = JsonSalvage.salvageJsonObjects(raw)
                .mapNotNull { obj ->
                    runCatching {
                        json.decodeFromString<FollowedSeries>(obj)
                    }.getOrNull()
                }
                .filter { it.seriesId > 0 }
                .distinctBy { it.seriesId }
            salvaged to true
        }
    }

    private fun loadAllLocked(context: Context): List<FollowedSeries> {
        // Raw read inside the guard: getString threw
        // ClassCastException on a wrong-typed value, and
        // this load runs at app start (schedule sync), in
        // the worker and inside playback-history backfill.
        val prefs = try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            return emptyList()
        }
        val raw = prefs.all[KEY_FOLLOWED_SERIES_JSON] as? String
            ?: return emptyList()
        val (followed, corrupted) = decodeFollowedSeries(raw)
        if (corrupted) {
            runCatching {
                if (prefs.all[KEY_FOLLOWED_SERIES_JSON_CORRUPT] != raw) {
                    prefs.edit()
                        .putString(KEY_FOLLOWED_SERIES_JSON_CORRUPT, raw)
                        .commit()
                }
            }
        }
        return followed
    }

    private fun saveAllLocked(context: Context, followed: List<FollowedSeries>) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOLLOWED_SERIES_JSON, json.encodeToString(followed))
            .apply()
    }
}
