package com.namaplay.app.data.repository

import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.QualityFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 69 item 7 — many filters returned «نتیجه‌ای یافت نشد».
 * Live root cause (2026-12-15): client-side filters scanned only
 * the first 5 raw pages (150 items) of the DEFAULT created feed;
 * sparse filters (older year, IMDb 9, rare language/network,
 * status تمدید شده, combinations) had zero survivors there.
 * Fixes under test: effective feed selection, year seek, IMDb
 * stop, deeper batch budget, parallel-chunk paging order/cursor,
 * and the actor/director fallback-scan selection.
 */
class FilterPagingRound69Test {

    // ---------- effective feed ----------

    @Test
    fun yearRangeUnderDefaultFetchesYearFeed() {
        val filters = ExploreFilters(yearFrom = 2020, yearTo = 2020)
        assertEquals(FilterType.BY_YEAR, filters.effectiveFeedSort(FilterType.DEFAULT))
    }

    @Test
    fun minImdbUnderDefaultFetchesImdbFeed() {
        val filters = ExploreFilters(minImdb = 8.0)
        assertEquals(FilterType.BY_IMDB, filters.effectiveFeedSort(FilterType.DEFAULT))
    }

    @Test
    fun explicitSortIsRespected() {
        val filters = ExploreFilters(yearFrom = 2020, yearTo = 2020, minImdb = 8.0)
        assertEquals(FilterType.OLDEST, filters.effectiveFeedSort(FilterType.OLDEST))
        assertEquals(FilterType.BY_IMDB, filters.effectiveFeedSort(FilterType.BY_IMDB))
        assertEquals(FilterType.DEFAULT, ExploreFilters().effectiveFeedSort(FilterType.DEFAULT))
    }

    @Test
    fun batchBudgetDeepensOnlyWithClientSideFilters() {
        assertEquals(5, filterBatchMaxRequests(ExploreFilters()))
        assertEquals(5, filterBatchMaxRequests(ExploreFilters(genreIds = setOf(10))))
        assertEquals(30, filterBatchMaxRequests(ExploreFilters(yearTo = 2020)))
        assertEquals(30, filterBatchMaxRequests(ExploreFilters(quality = QualityFilter.DUBBED)))
        assertEquals(30, filterBatchMaxRequests(ExploreFilters(genreIds = setOf(10, 13))))
        assertEquals(30, filterBatchMaxRequests(ExploreFilters(platformIds = setOf("netflix"))))
    }

    // ---------- paging ----------

    private fun pageOf(items: List<Int>, hasMore: Boolean = true) =
        FeedPage(items, hasMore)

    @Test
    fun deepBatchScansPastSparsePagesInOrder() = runBlocking {
        // 30 raw pages; matches only from page 12 on (sparse filter).
        val batch = fetchFilteredPages(
            startPage = 0, minItems = 20, maxRequests = 30,
            fetchPage = { p -> pageOf((p * 30 until p * 30 + 30).toList()) },
            isExcluded = { it < 12 * 30 }
        )
        // Whole page 12 survives (30 ≥ minItems 20; batch is not trimmed).
        assertEquals(30, batch.items.size)
        assertEquals(12 * 30, batch.items.first())
        assertTrue(batch.hasMore)
        // Cursor advances only past processed pages: filling on
        // page 12 means next batch starts at 13, nothing skipped.
        assertEquals(13, batch.nextPage)
    }

    @Test
    fun emptyBatchStillReportsHasMore() = runBlocking {
        val batch = fetchFilteredPages(
            startPage = 0, minItems = 20, maxRequests = 30,
            fetchPage = { p -> pageOf(listOf(p)) },
            isExcluded = { true }
        )
        assertTrue(batch.items.isEmpty())
        assertTrue(batch.hasMore)
        assertEquals(30, batch.nextPage)
    }

    @Test
    fun feedEndEndsPaging() = runBlocking {
        val batch = fetchFilteredPages(
            startPage = 0, minItems = 20, maxRequests = 30,
            fetchPage = { p -> if (p < 3) pageOf(listOf(p)) else pageOf(emptyList(), false) },
            isExcluded = { true }
        )
        assertTrue(batch.items.isEmpty())
        assertFalse(batch.hasMore)
    }

    @Test
    fun descendingBatchWalksDownInOrder() = runBlocking {
        val batch = fetchFilteredPagesDescending(
            startPage = 10, minItems = 3, maxRequests = 30,
            fetchPage = { p -> pageOf(listOf(p)) },
            isExcluded = { it > 5 }
        )
        assertEquals(listOf(5, 4, 3), batch.items)
        assertEquals(2, batch.nextPage)
        assertTrue(batch.hasMore)
    }

    // ---------- year seek ----------

    /** Fake year feed: page p holds years (2026 - p/10), 30 items. */
    private fun yearFeed(p: Int): FeedPage<Int> {
        if (p >= 600) return FeedPage(emptyList(), false)
        val year = 2026 - p / 10
        return FeedPage(List(30) { year }, true)
    }

    @Test
    fun yearSeekFindsBoundaryPage() = runBlocking {
        // 2020 starts at page 60 (2026 - 60/10 = 2020).
        assertEquals(
            60,
            findFirstPageWithMinYearAtMost(2020, { yearFeed(it) }, { it })
        )
        assertEquals(
            0,
            findFirstPageWithMinYearAtMost(2026, { yearFeed(it) }, { it })
        )
        // Bound below the whole feed: first empty page.
        assertEquals(
            600,
            findFirstPageWithMinYearAtMost(1900, { yearFeed(it) }, { it })
        )
    }

    @Test
    fun yearSeekOnEmptyFeed() = runBlocking {
        assertEquals(
            -1,
            findFirstPageWithMinYearAtMost(
                2020, { FeedPage(emptyList<Int>(), false) }, { it }
            )
        )
    }

    // ---------- stops ----------

    @Test
    fun imdbStopOnlyOnImdbFeedAndKnownValues() {
        val filters = ExploreFilters(minImdb = 8.0)
        val stop = imdbStopWhen(filters, FilterType.BY_IMDB) { it: Double -> it }
        assertFalse(stop(8.5))
        assertFalse(stop(8.0))
        assertTrue(stop(7.9))
        assertFalse(stop(0.0)) // missing IMDb never stops
        val createdStop = imdbStopWhen(filters, FilterType.DEFAULT) { it: Double -> it }
        assertFalse(createdStop(7.0))
    }

    // ---------- actor/director fallback selection ----------

    private fun poster(id: Int, description: String) = Poster(
        id = id, title = "T$id", type = "movie", description = description,
        year = 2020, imdb = 7.0, rating = 3.0, duration = null,
        image = "", cover = "", genres = emptyList(), sources = emptyList(),
        country = emptyList()
    )

    @Test
    fun nameScanSelectsDescriptionMatchesDeduped() {
        val posters = listOf(
            poster(1, "ستارگان: Tom Hanks, Someone Else"),
            poster(2, "ستارگان: Another Person"),
            poster(1, "ستارگان: Tom Hanks"), // duplicate id
            poster(3, "کارگردان: Christopher Nolan")
        )
        assertEquals(
            listOf(1),
            selectNameMatches(posters, setOf("Tom Hanks")).map { it.id }
        )
        assertEquals(
            listOf(3),
            selectNameMatches(posters, setOf("Christopher Nolan")).map { it.id }
        )
        assertTrue(selectNameMatches(posters, emptySet()).isEmpty())
    }
}
