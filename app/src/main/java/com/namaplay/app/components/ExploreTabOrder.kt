package com.namaplay.app.components

import android.content.Context

/**
 * Round 56, item 6 — reorderable Explore (Discover) top tabs:
 * Movies / Series / Live TV.
 *
 * Same pattern as the round-48 filter pills ([FilterPillOrder]):
 * the stored order holds tab ids, [sanitize] restricts it to the
 * known tabs and appends any missing one in default order, so a
 * stored order from a newer version — or a corrupted one — can
 * never drop or duplicate a tab. The drag math itself is
 * [FilterPillOrder.chipStep] / [FilterPillOrder.move], reused
 * unchanged (centre-entry swaps, RTL sign flip, no pinned tab).
 */
internal object ExploreTabOrder {

    const val MOVIES = "movies"
    const val SERIES = "series"
    const val LIVE_TV = "live-tv"

    /** Pre-round-56 tab order; what a fresh install shows. */
    val DEFAULT_ORDER: List<String> = listOf(MOVIES, SERIES, LIVE_TV)

    /**
     * The tabs to show for a [stored] order: known ids in stored
     * order, then any missing known id appended in default order.
     * Unknown or duplicated stored ids are ignored.
     */
    fun sanitize(stored: List<String>): List<String> =
        FilterPillOrder.merge(stored, DEFAULT_ORDER)
}

/**
 * Persistence for the Explore tab order, following the
 * [FilterPillOrderStore] one-purpose-SharedPreferences-file pattern.
 * Backup integration reads/writes exactly this — preferences file
 * [PREFS_NAME], key [KEY], a String of comma-joined tab ids in
 * [FilterPillOrder] encoding. An absent key means the default order.
 */
internal object ExploreTabOrderStore {
    const val PREFS_NAME = "explore_tab_order"
    const val KEY = "explore_tab_order"

    fun load(context: Context): List<String> = try {
        FilterPillOrder.decode(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY, null)
        )
    } catch (e: Exception) {
        emptyList()
    }

    fun save(context: Context, ids: List<String>) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY, FilterPillOrder.encode(ids)).apply()
        } catch (e: Exception) {
            // Order is a convenience; a failed write keeps the old one.
        }
    }
}
