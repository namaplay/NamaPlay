package com.namaplay.app.data.repository

import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** A raw API page may contain records which could not be parsed. Only the feed's
 * own end marker (an empty raw page), not an empty filtered result, ends paging. */
internal data class FeedPage<T>(val items: List<T>, val hasMore: Boolean)

data class FilteredPage<T>(
    val items: List<T>,
    /** First page not yet requested; use this for the next infinite-scroll batch. */
    val nextPage: Int,
    val hasMore: Boolean
)

/**
 * Round 69 — raw pages one batch may scan. The ad-only budget (5)
 * stays for the unfiltered feed; with client-side filters active
 * (see [ExploreFilters.hasClientSideFilters]) a batch scans up to
 * 30 raw pages (900 items), fetched in parallel chunks, because
 * sparse predicates (a network on movies, a rare language, status
 * تمدید شده, most combinations) returned zero survivors from the
 * old 150-item batch and the UI reported «نتیجه‌ای یافت نشد» for
 * filters with real matches deeper in the feed. The ViewModels
 * additionally auto-continue empty batches (bounded), so an empty
 * result means a deep scan found nothing or the feed ended.
 */
internal fun filterBatchMaxRequests(filters: ExploreFilters): Int =
    if (filters.hasClientSideFilters) 30 else 5

/** Pages fetched concurrently within one batch chunk. */
private const val BATCH_PARALLELISM = 6

/** Fetch up to [maxRequests] pages in one batch. A feed with five consecutive
 * all-ad pages returns an empty but *loadable* batch instead of looping forever.
 * [stopWhen] ends paging early (hasMore = false) as soon as a fetched item
 * matches — used by the year filter on year-ordered feeds, where everything
 * past the target year can never match again.
 *
 * Round 69: pages are fetched in parallel chunks of
 * [BATCH_PARALLELISM] and processed strictly in page order, so a
 * deep sparse-filter scan costs a handful of round-trips instead of
 * one per page. A chunk may speculatively fetch a few pages past
 * the one that fills the batch; those pages are simply re-fetched
 * as the next batch's start (the cursor only advances past pages
 * actually processed), never skipped. */
internal suspend fun <T> fetchFilteredPages(
    startPage: Int,
    minItems: Int = 20,
    maxRequests: Int = 5,
    fetchPage: suspend (Int) -> FeedPage<T>,
    isExcluded: (T) -> Boolean,
    onExcluded: (T) -> Unit = {},
    stopWhen: (T) -> Boolean = { false }
): FilteredPage<T> {
    require(startPage >= 0 && minItems > 0 && maxRequests > 0)
    val collected = mutableListOf<T>()
    var page = startPage
    var remaining = maxRequests
    // First chunk is a single page: the common unfiltered batch
    // fills from page one and must not speculatively fetch five
    // more; deeper scans widen to parallel chunks.
    var chunkLimit = 1
    while (remaining > 0) {
        val chunkSize = minOf(chunkLimit, remaining)
        chunkLimit = BATCH_PARALLELISM
        val chunkPages = (page until page + chunkSize).toList()
        val chunk = coroutineScope {
            chunkPages.map { p -> async { fetchPage(p) } }.awaitAll()
        }
        for (raw in chunk) {
            page++
            remaining--
            for (item in raw.items) {
                if (stopWhen(item)) return FilteredPage(collected, page, false)
                if (isExcluded(item)) onExcluded(item) else collected.add(item)
            }
            if (!raw.hasMore) return FilteredPage(collected, page, false)
            if (collected.size >= minItems) return FilteredPage(collected, page, true)
        }
    }
    return FilteredPage(collected, page, true)
}

/**
 * Oldest-first paging for a newest-first feed.
 *
 * There is NO ascending-year endpoint: `year_asc` / `oldest` / `asc` all
 * return HTTP 500 (probed live 2026-12-06), and the `year` feed is newest
 * years first — its first ~11 pages are all 2026, so sorting only the
 * loaded pages can never show an old item first. The only way OLDEST can
 * visibly reorder is to start at the END of the feed ([findLastPage]) and
 * walk raw pages DOWN. Otherwise identical to [fetchFilteredPages]:
 * up to [maxRequests] raw pages per batch, ads filtered out, and an empty
 * but loadable batch (instead of looping forever) when a bounded batch
 * yields no new items. [FilteredPage.nextPage] is the next raw page not
 * yet requested (going down); [FilteredPage.hasMore] is false once raw
 * page 0 has been consumed. Callers translate the raw cursor into their
 * own logical page numbers.
 */
internal suspend fun <T> fetchFilteredPagesDescending(
    startPage: Int,
    minItems: Int = 20,
    maxRequests: Int = 5,
    fetchPage: suspend (Int) -> FeedPage<T>,
    isExcluded: (T) -> Boolean,
    onExcluded: (T) -> Unit = {},
    stopWhen: (T) -> Boolean = { false }
): FilteredPage<T> {
    require(startPage >= 0 && minItems > 0 && maxRequests > 0)
    val collected = mutableListOf<T>()
    var page = startPage
    var remaining = maxRequests
    var chunkLimit = 1
    while (remaining > 0) {
        if (page < 0) return FilteredPage(collected, page, false)
        // Parallel chunks, processed in descending page order (see
        // fetchFilteredPages); the cursor only moves past pages
        // actually processed. First chunk single-page, as there.
        val chunkSize = minOf(chunkLimit, remaining, page + 1)
        chunkLimit = BATCH_PARALLELISM
        val chunkPages = (page downTo page - chunkSize + 1).toList()
        val chunk = coroutineScope {
            chunkPages.map { p -> async { fetchPage(p) } }.awaitAll()
        }
        for (raw in chunk) {
            page--
            remaining--
            for (item in raw.items) {
                if (stopWhen(item)) return FilteredPage(collected, page, false)
                if (isExcluded(item)) onExcluded(item) else collected.add(item)
            }
            if (!raw.hasMore) return FilteredPage(collected, page, false)
            if (collected.size >= minItems) {
                return FilteredPage(collected, page, page >= 0)
            }
        }
    }
    return FilteredPage(collected, page, page >= 0)
}

/**
 * Round 12 — stop predicate for a year filter on a year-ordered feed.
 * Round 13 — the filter is a RANGE: the ascending (newest-first) walk
 * stops once an item's known year passes BELOW [ExploreFilters.yearFrom]
 * and the descending (OLDEST) walk once it passes ABOVE
 * [ExploreFilters.yearTo]. A one-sided range only stops on its bounded
 * side (from-only still stops ascending; to-only still stops
 * descending); with no year filter this is never true.
 *
 * The `year` feed is newest-first (each page a single year or two
 * adjacent), so once an item's known year passes the bound, nothing
 * later in the feed can match. Only year-ordered feeds (BY_YEAR /
 * NEWEST / OLDEST) may stop early — the `created` and `imdb` feeds
 * are not year-ordered, so a year filter on those just filters the
 * loaded pages. Years <= 0 or > MAX_YEAR are unknown and never
 * trigger a stop (nor match). With no year filter this is never true.
 */
internal fun <T> yearStopWhen(
    filters: ExploreFilters,
    filterType: FilterType,
    yearOf: (T) -> Int,
    descending: Boolean = false
): (T) -> Boolean {
    val bound = (if (descending) filters.yearTo else filters.yearFrom)
        ?: return { false }
    if (filterType != FilterType.BY_YEAR && filterType != FilterType.NEWEST &&
        filterType != FilterType.OLDEST
    ) return { false }
    return { item ->
        val year = yearOf(item)
        year in 1..ExploreFilters.MAX_YEAR &&
            if (descending) year > bound else year < bound
    }
}

/**
 * Round 69 — stop predicate for a min-IMDb filter on the
 * IMDb-descending feed: once an item's known IMDb falls below the
 * threshold, nothing later in the feed can match. Only valid when
 * the feed actually fetched is the IMDb feed ([effectiveSort] from
 * [ExploreFilters.effectiveFeedSort] is BY_IMDB); IMDb 0 means
 * missing and never triggers the stop (missing-IMDb items cluster
 * at the feed's tail, past every real match).
 */
internal fun <T> imdbStopWhen(
    filters: ExploreFilters,
    effectiveSort: FilterType,
    imdbOf: (T) -> Double
): (T) -> Boolean {
    val threshold = filters.minImdb ?: return { false }
    if (effectiveSort != FilterType.BY_IMDB) return { false }
    return { item ->
        val imdb = imdbOf(item)
        imdb > 0.0 && imdb < threshold
    }
}

/** Combined year/IMDb stop for one batch (either may end the feed). */
internal fun <T> filterStopWhen(
    filters: ExploreFilters,
    effectiveSort: FilterType,
    yearOf: (T) -> Int,
    imdbOf: (T) -> Double,
    descending: Boolean = false
): (T) -> Boolean {
    val yearStop = yearStopWhen(filters, effectiveSort, yearOf, descending)
    val imdbStop = if (descending) ({ _: T -> false })
    else imdbStopWhen(filters, effectiveSort, imdbOf)
    return { item -> yearStop(item) || imdbStop(item) }
}

/**
 * Round 69 — first raw page of the newest-first `year` feed that
 * can contain a year <= [boundYear]: the first page whose minimum
 * known year is <= [boundYear]. Earlier pages are entirely newer
 * than the bound, so a year-range filter starting there skips no
 * match; the boundary page itself may mix newer items (filtered
 * out by the predicate) with matches.
 *
 * Without this seek, a year filter under the DEFAULT sort scanned
 * the created feed (matches for e.g. 2020: 0 in the first 150
 * movies, live 2026-12-15), and even on the year feed it would
 * page through every newer year first (~100 pages to reach 2024,
 * ~300 to reach 2019 in the movie feed). The year feed is
 * monotonic (verified live: each probed page spans one year,
 * descending), so a doubling probe + binary search finds the
 * boundary in ~a dozen requests; callers cache it per feed+bound.
 *
 * Returns 0 when even the first page qualifies, the first empty
 * page when the whole feed is newer than [boundYear] (fetching it
 * ends paging honestly), and -1 when the feed itself is empty.
 * Unknown years (<= 0 or > MAX_YEAR) do not count toward a page's
 * minimum; a page with no known year counts as qualifying (its
 * items cannot match a year filter, but paging must not skip past
 * it blindly).
 */
internal suspend fun <T> findFirstPageWithMinYearAtMost(
    boundYear: Int,
    fetchPage: suspend (Int) -> FeedPage<T>,
    yearOf: (T) -> Int
): Int {
    suspend fun qualifies(page: Int): Boolean? {
        val raw = fetchPage(page)
        if (!raw.hasMore) return null // empty page: past the feed's end
        val known = raw.items.map(yearOf)
            .filter { it in 1..ExploreFilters.MAX_YEAR }
        if (known.isEmpty()) return true
        return known.min() <= boundYear
    }
    when (qualifies(0)) {
        null -> return -1
        true -> return 0
        false -> Unit
    }
    // Doubling probe for a qualifying or empty page.
    var lo = 0 // Highest known non-qualifying page.
    var hi = -1 // Lowest known qualifying/empty page.
    var step = 16
    while (hi < 0) {
        val pages = listOf(step, step * 2, step * 4, step * 8).distinct()
        val results = coroutineScope {
            pages.map { page -> async { page to qualifies(page) } }.awaitAll()
        }
        for ((page, q) in results) {
            if (q == false) lo = maxOf(lo, page)
            else hi = if (hi < 0) page else minOf(hi, page)
        }
        if (hi < 0) {
            if (step > 65536) return lo + 1
            step *= 16
        }
    }
    // Binary search: smallest qualifying/empty page in (lo, hi].
    while (hi - lo > 1) {
        val mid = lo + (hi - lo) / 2
        if (qualifies(mid) == false) lo = mid else hi = mid
    }
    return hi
}

/**
 * Highest raw page of a newest-first feed that still returns items.
 *
 * Used by OLDEST sorts: the `year` feed is newest-first with no ascending
 * variant, so oldest-first paging must start here and walk down (see
 * [fetchFilteredPagesDescending]). Probes run in parallel batches so the
 * discovery costs a handful of round-trips, not one per page: a coarse
 * doubling probe finds an empty page, then a parallel binary search
 * narrows to the exact last non-empty page. Returns -1 when even page 0
 * is empty. Callers cache the result per feed; the feed only grows at the
 * front, so a cached value stays a valid (if occasionally one page short)
 * starting point for the session.
 */
internal suspend fun <T> findLastPage(
    fetchPage: suspend (Int) -> FeedPage<T>
): Int {
    if (!fetchPage(0).hasMore) return -1
    var lo = 0 // Highest known non-empty page.
    var hi = -1 // Lowest known empty page; -1 = none found yet.
    var step = 128
    while (hi < 0) {
        val pages = listOf(step, step * 2, step * 4, step * 8).distinct()
        val results = coroutineScope {
            pages.map { page -> async { page to fetchPage(page).hasMore } }.awaitAll()
        }
        results.filter { it.second }.maxOfOrNull { it.first }?.let { lo = maxOf(lo, it) }
        results.filter { !it.second }.minOfOrNull { it.first }?.let { hi = it }
        if (hi < 0) {
            if (step > 65536) return lo // Absurdly large feed; use the best known page.
            step *= 16
        }
    }
    // Parallel binary search: three interior probes per round shrink the
    // bracket to at most a quarter, so ~5 rounds close a 1024-page bracket.
    while (hi - lo > 1) {
        val span = hi - lo
        val mids = listOf(lo + span / 4, lo + span / 2, lo + 3 * span / 4)
            .distinct().filter { it in (lo + 1) until hi }
        if (mids.isEmpty()) break
        val results = coroutineScope {
            mids.map { page -> async { page to fetchPage(page).hasMore } }.awaitAll()
        }
        for ((page, nonEmpty) in results) {
            if (nonEmpty) lo = maxOf(lo, page) else hi = minOf(hi, page)
        }
    }
    return lo
}

/**
 * Round 70 item 4 — multi-genre / multi-collection union paging.
 *
 * Root cause of the empty Oscars / «تازه های باحال» collections:
 * with 2+ genre ids selected (several Oscar years, a collection
 * plus a genre, ...) the repositories used to fetch the UNFILTERED
 * feed (genre id 0 — the API takes one genre id per request) and
 * apply the union client-side over its newest-added pages.
 * Collection membership is sparse there: measured live 2026-12-15,
 * the first 30 created-feed pages (900 movies) contained ZERO
 * items tagged اسکار 2021/2023/2024/2026 and one tagged
 * اسکار 2025, so even the round-69 deep scan (30 raw pages per
 * batch, up to 6 auto-batches, 60 s cap) settled on
 * «نتایجی یافت نشد» while each collection's own server feed
 * (`/api/movie/by/filtres/<id>/created/0`) returns its full list
 * on page 0 (اسکار 2021: 19, 2023: 26, 2024: 15, 2025: 26,
 * 2026: 11, تازه های باحال: 30+).
 *
 * The fix fetches EACH selected genre's server feed and unions
 * them here: one step fetches the next raw page of every
 * not-yet-ended feed in parallel, items are interleaved
 * round-robin (each feed's own order preserved; there is no
 * cross-feed created timestamp to sort by), de-duplicated by
 * [idOf] (an item tagged with two selected collections appears
 * once), and the caller's predicate applies every OTHER filter
 * (the genre union itself is already server-narrowed per feed,
 * exactly like the single-genre path, so callers pass filters
 * with genreIds cleared — an item the server returned for a
 * selected genre is never dropped for a missing payload tag).
 * Steps repeat until [minItems] survivors, every feed ends
 * (empty raw page; descending: cursor below 0), or [maxRequests]
 * raw page fetches are spent — the same total request budget a
 * single-feed client-filter batch gets.
 *
 * Per-feed raw cursors live in [UnionCursorStore] because feeds
 * start at different raw pages (year seek / OLDEST last page)
 * and end at different depths; the caller's logical page only
 * distinguishes "restart" (0) from "continue" (>0), mirroring
 * the existing OLDEST cursor maps. A continue with no stored
 * state (repository recreated) restarts the feeds; callers
 * de-duplicate by id, so the worst case is a repeated batch,
 * never a skipped one.
 */
internal class UnionCursorStore {
    private class State(val pages: IntArray, val ended: BooleanArray)

    private val states = java.util.concurrent.ConcurrentHashMap<String, State>()

    suspend fun <T> batch(
        key: String,
        logicalPage: Int,
        descending: Boolean = false,
        minItems: Int = 20,
        maxRequests: Int,
        startPages: suspend () -> IntArray,
        feeds: List<suspend (Int) -> FeedPage<T>>,
        idOf: (T) -> Any,
        isExcluded: (T) -> Boolean,
        onExcluded: (T) -> Unit = {}
    ): FilteredPage<T> {
        require(feeds.size > 1 && minItems > 0 && maxRequests > 0)
        val state = if (logicalPage == 0) {
            val starts = startPages()
            require(starts.size == feeds.size)
            State(starts, BooleanArray(feeds.size) { starts[it] < 0 })
                .also { states[key] = it }
        } else {
            states[key] ?: return batch(
                key, 0, descending, minItems, maxRequests,
                startPages, feeds, idOf, isExcluded, onExcluded
            )
        }
        val collected = mutableListOf<T>()
        val seen = HashSet<Any>()
        var requests = 0
        while (collected.size < minItems && requests < maxRequests) {
            val active = feeds.indices.filter { i ->
                if (state.ended[i]) false
                else if (descending && state.pages[i] < 0) {
                    state.ended[i] = true; false
                } else true
            }
            if (active.isEmpty()) break
            // Respect the request budget even mid-step: feeds not
            // fetched now keep their cursor for the next batch.
            val stepFeeds = active.take(maxRequests - requests)
            val rawPages = coroutineScope {
                stepFeeds.map { i -> async { i to feeds[i](state.pages[i]) } }
                    .awaitAll()
            }
            requests += stepFeeds.size
            for ((i, raw) in rawPages) {
                if (!raw.hasMore) {
                    state.ended[i] = true
                } else {
                    state.pages[i] += if (descending) -1 else 1
                    if (descending && state.pages[i] < 0) state.ended[i] = true
                }
            }
            // Round-robin interleave so no single feed monopolises
            // the batch head; whole step is kept (not trimmed to
            // minItems), like whole raw pages in fetchFilteredPages.
            val longest = rawPages.maxOfOrNull { it.second.items.size } ?: 0
            for (j in 0 until longest) {
                for ((_, raw) in rawPages) {
                    val item = raw.items.getOrNull(j) ?: continue
                    if (!seen.add(idOf(item))) continue
                    if (isExcluded(item)) onExcluded(item) else collected.add(item)
                }
            }
        }
        return FilteredPage(
            collected,
            nextPage = logicalPage + 1,
            hasMore = state.ended.any { !it }
        )
    }
}
