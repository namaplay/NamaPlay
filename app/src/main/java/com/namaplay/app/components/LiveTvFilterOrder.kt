package com.namaplay.app.components

import android.content.Context

/**
 * Round 76, item 4 — reorderable Live TV filter buttons, like the
 * round-48 Search/Explore filter pills and the round-56 Explore tabs.
 *
 * Two rows reorder independently:
 * - the browse-mode buttons (علاقه‌مندی‌ها / فارسی / کشور / دسته‌بندی),
 *   fixed ids below;
 * - the Persian category chips («همه» + the feed's category names),
 *   where «همه» is [ALL_CATEGORIES] and every other id is the raw
 *   category name exactly as the feed sends it (display names are
 *   localised at render time, ids never are).
 *
 * Same merge rules as [FilterPillOrder]: the stored order is
 * restricted to the ids a surface currently offers and any offered
 * id missing from it is appended in default order, so a stored order
 * from a newer version, a corrupted one, a hidden category button
 * (round-72 visibility toggle) or a category the feed dropped can
 * never drop or duplicate a button. Reordering folds the visible
 * subsequence back into the stored order
 * ([FilterPillOrder.mergeVisibleIntoStored]), so a hidden button
 * keeps its slot. The drag math is [FilterPillOrder.chipStep] /
 * [FilterPillOrder.move], reused unchanged (centre-entry swaps, RTL
 * sign flip, no pinned button — «همه» moves like every other chip).
 */
internal object LiveTvFilterOrder {

    const val FAVORITES = "favorites"
    const val PERSIAN = "persian"
    const val COUNTRY = "country"
    const val CATEGORY = "category"

    /** Pre-round-76 browse-button order; what a fresh install shows. */
    val DEFAULT_BROWSE_ORDER: List<String> =
        listOf(FAVORITES, PERSIAN, COUNTRY, CATEGORY)

    /** The «همه» chip's id in the category-chip order. */
    const val ALL_CATEGORIES = "all"

    /**
     * The browse buttons to show: [stored] restricted to the
     * [available] ids (the category button drops out when its
     * round-72 visibility toggle is off), missing ones appended in
     * [available] order.
     */
    fun mergeBrowse(stored: List<String>, available: List<String>): List<String> =
        FilterPillOrder.merge(stored, available)

    /**
     * The category chips to show for the feed's current
     * [categories]: «همه» plus those names, in [stored] order where
     * known; a category the feed added since the order was stored
     * appends at the end, one it dropped is ignored.
     */
    fun mergeCategories(stored: List<String>, categories: List<String>): List<String> =
        FilterPillOrder.merge(stored, listOf(ALL_CATEGORIES) + categories.distinct())

    /**
     * Fold a reordered visible row back into its stored order
     * (hidden/unavailable ids keep their slots). For the category
     * chips the stored order may still name categories the feed no
     * longer sends; they keep their slots too, so if the feed brings
     * one back it returns where the user left it.
     */
    fun foldVisibleIntoStored(
        stored: List<String>,
        visibleOrder: List<String>,
        knownIds: List<String>
    ): List<String> {
        // Stored order verbatim (hidden buttons and dropped feed
        // categories keep their exact slots), with any known id the
        // stored order predates appended at the end.
        val base = stored.distinct() + knownIds.filter { it !in stored }
        return FilterPillOrder.mergeVisibleIntoStored(base, visibleOrder)
    }

    /**
     * Category-chip stored form: newline-joined ids. Category names
     * come from the feed and could contain a comma, so the
     * comma encoding the fixed-id orders use
     * ([FilterPillOrder.encode]) is not safe here; a group title
     * never contains a newline.
     */
    fun encodeCategories(ids: List<String>): String =
        ids.distinct().joinToString("\n")

    /** Inverse of [encodeCategories]; tolerant of blanks/dupes. */
    fun decodeCategories(raw: String?): List<String> =
        raw.orEmpty().split('\n').map { it.trim() }
            .filter { it.isNotEmpty() }.distinct()
}

/**
 * Persistence for the Live TV filter orders, following the
 * [FilterPillOrderStore] one-purpose-SharedPreferences-file pattern.
 * Backup integration reads/writes exactly this — preferences file
 * [PREFS_NAME], browse buttons under [KEY_BROWSE] (comma-joined ids,
 * [FilterPillOrder] encoding) and category chips under
 * [KEY_CATEGORIES] (newline-joined, [LiveTvFilterOrder.encodeCategories]).
 * An absent key means the default order.
 */
internal object LiveTvFilterOrderStore {
    const val PREFS_NAME = "live_tv_filter_order"
    const val KEY_BROWSE = "live_tv_browse_order"
    const val KEY_CATEGORIES = "live_tv_category_order"

    fun loadBrowse(context: Context): List<String> = try {
        FilterPillOrder.decode(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_BROWSE, null)
        )
    } catch (e: Exception) {
        emptyList()
    }

    fun saveBrowse(context: Context, ids: List<String>) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_BROWSE, FilterPillOrder.encode(ids)).apply()
        } catch (e: Exception) {
            // Order is a convenience; a failed write keeps the old one.
        }
    }

    fun loadCategories(context: Context): List<String> = try {
        LiveTvFilterOrder.decodeCategories(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CATEGORIES, null)
        )
    } catch (e: Exception) {
        emptyList()
    }

    fun saveCategories(context: Context, ids: List<String>) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_CATEGORIES, LiveTvFilterOrder.encodeCategories(ids)).apply()
        } catch (e: Exception) {
            // Order is a convenience; a failed write keeps the old one.
        }
    }
}
