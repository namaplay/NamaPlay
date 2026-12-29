package com.namaplay.app.data.model

enum class FilterType {
    DEFAULT,
    BY_YEAR,
    BY_IMDB,
    NEWEST,
    OLDEST
}

/**
 * Client-side year ordering for [FilterType.NEWEST] / [FilterType.OLDEST].
 *
 * The API has no ascending-year feed: its `year` path returns newest years
 * first (verified live 2026-12-06), so NEWEST/OLDEST both fetch that feed
 * and the loaded items are ordered here. Sorting is stable, so items from
 * the same year keep the server's order; items with no year (<= 0) sort
 * last in both directions. As more pages load, the accumulated list is
 * re-sorted, so the order stays correct for everything loaded so far.
 * Other filter types keep the server's order untouched.
 */
fun <T> sortByYear(items: List<T>, yearOf: (T) -> Int, filterType: FilterType): List<T> =
    when (filterType) {
        FilterType.NEWEST ->
            items.sortedByDescending { yearOf(it).takeIf { y -> y > 0 } ?: Int.MIN_VALUE }
        FilterType.OLDEST ->
            items.sortedBy { yearOf(it).takeIf { y -> y > 0 } ?: Int.MAX_VALUE }
        else -> items
    }

