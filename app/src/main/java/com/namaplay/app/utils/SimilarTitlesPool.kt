package com.namaplay.app.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Round 61, item 3 — Similar Titles pool fetching, hardened.
 *
 * Jason reported the «عناوین مشابه» section no longer displays, as
 * if deleted. The section, its visibility condition and the
 * round-59 ranking were all intact; the defect was the fetch
 * shape in the two details screens: up to five genre batches were
 * fetched SEQUENTIALLY inside ONE try/catch, so a single failing
 * genre request (timeout, HTTP 500, failover exhausted) discarded
 * the entire pool, the catch mapped it to an empty list, and the
 * section hid itself with no retry and no fallback —
 * indistinguishable from deletion. Explore survives the same
 * failure because it fetches one genre and shows an error; the
 * similar row had no such surface. Two more silent-empty paths:
 * an item with no genres (2/1,200 movies and 4/1,200 series in
 * the round-59 live sample, plus the followed-series fallback
 * object, which carries no genres) fetched nothing at all, and a
 * thin pool was never widened.
 *
 * This fetcher removes every silent-empty path short of the
 * catalogue itself being unreachable:
 *
 *  1. Genre ids are ordered real-genres-first (collection ids —
 *     curated lists, see [SimilarTitlesRanking.COLLECTION_GENRE_IDS]
 *     — last), deduped, invalid ids dropped, so the five primary
 *     fetches are spent on actual genres even when an item's genre
 *     list leads with collections.
 *  2. The primary genre batches fetch in PARALLEL and each is
 *     failure-isolated: one genre failing yields an empty batch
 *     for that genre only, never an empty pool. (Sequentially,
 *     five batches × up to five raw pages each also made the
 *     section appear very late on a slow server.)
 *  3. If the merged pool is still thin (< [MIN_POOL] distinct
 *     titles besides the source item), it WIDENS: the item's
 *     remaining genres, then the unfiltered feed (genre 0). The
 *     ranker scores shared-genre titles far above unrelated ones,
 *     so widened titles only fill slots the genre pool left
 *     empty. An item with no genres at all goes straight to the
 *     unfiltered feed, where country / director / cast / network /
 *     language / year / quality still rank it.
 *
 * The pool returns empty only when every fetch failed or returned
 * nothing — then, and only then, the section hides.
 */
object SimilarTitlesPool {

    /** Primary genre batches per details open (round-43 pool size). */
    const val MAX_PRIMARY_GENRES = 5

    /** Extra genre batches tried when widening a thin pool. */
    const val MAX_WIDENING_GENRES = 3

    /** Distinct non-source titles below which the pool widens.
     * Matches the per-genre batch size the screens request. */
    const val MIN_POOL = 12

    /** Genre id of the unfiltered feed (the widening last resort). */
    const val UNFILTERED_GENRE_ID = 0

    /**
     * Fetch order for an item's genre ids: real genres first,
     * collection ids after, first occurrence wins, ids <= 0
     * dropped (0 is the unfiltered feed, fetched only as the
     * widening fallback, never as an item genre).
     */
    fun genreFetchOrder(genreIds: List<Int>): List<Int> {
        val distinct = genreIds.filter { it > 0 }.distinct()
        val (collections, real) = distinct.partition {
            it in SimilarTitlesRanking.COLLECTION_GENRE_IDS
        }
        return real + collections
    }

    /**
     * Fetch and merge the similar-titles pool for [sourceId].
     * [fetchBatch] loads one genre batch (the screens pass the
     * repository batch call); it may throw — failures are isolated
     * per genre. Cancellation always propagates.
     */
    suspend fun <T> fetchPool(
        genreIds: List<Int>,
        sourceId: Int,
        idOf: (T) -> Int,
        fetchBatch: suspend (genreId: Int) -> List<T>
    ): List<T> {
        val ordered = genreFetchOrder(genreIds)
        val primary = ordered.take(MAX_PRIMARY_GENRES)
        val pool = LinkedHashMap<Int, T>()

        fun merge(batch: List<T>) {
            for (item in batch) {
                val id = idOf(item)
                if (id != sourceId && !pool.containsKey(id)) pool[id] = item
            }
        }

        suspend fun fetchAll(ids: List<Int>) {
            if (ids.isEmpty()) return
            val batches = coroutineScope {
                ids.map { genreId ->
                    async {
                        try {
                            fetchBatch(genreId)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // One genre failing must not empty the
                            // pool (round 61, item 3).
                            emptyList()
                        }
                    }
                }.awaitAll()
            }
            batches.forEach(::merge)
        }

        fetchAll(primary)
        if (pool.size < MIN_POOL) {
            val widening = ordered.drop(MAX_PRIMARY_GENRES)
                .take(MAX_WIDENING_GENRES) + UNFILTERED_GENRE_ID
            fetchAll(widening)
        }
        return pool.values.toList()
    }
}
