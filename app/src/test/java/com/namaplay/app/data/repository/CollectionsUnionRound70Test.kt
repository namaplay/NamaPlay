package com.namaplay.app.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 70 item 4 — Oscars / «تازه های باحال» collections empty.
 * Live root cause (2026-12-15): a single collection uses its own
 * server feed and works (movie page 0: اسکار 2021=19, 2023=26,
 * 2024=15, 2025=26, 2026=11, تازه های باحال=30; series page 0 is
 * genuinely 0 for those movie-only collections), but 2+ selected
 * genre/collection ids fell back to client-scanning the
 * unfiltered created feed, where the first 900 movies contained
 * zero items tagged اسکار 2021/2023/2024/2026. The union now
 * fetches each selected genre's server feed (UnionCursorStore).
 */
class CollectionsUnionRound70Test {

    private fun feedOf(pages: List<List<Int>>): suspend (Int) -> FeedPage<Int> =
        { page ->
            val items = pages.getOrElse(page) { emptyList() }
            FeedPage(items, hasMore = items.isNotEmpty())
        }

    @Test
    fun oscarYearsUnionReturnsEveryCollection() = runBlocking {
        // Two single-page collections, like اسکار 2021 (19) + 2023 (26).
        val store = UnionCursorStore()
        val feeds = listOf(
            feedOf(listOf((1..19).toList())),
            feedOf(listOf((101..126).toList()))
        )
        val batch = store.batch(
            key = "t", logicalPage = 0, minItems = 20, maxRequests = 30,
            startPages = { intArrayOf(0, 0) }, feeds = feeds,
            idOf = { it }, isExcluded = { false }
        )
        assertEquals(45, batch.items.size)
        assertEquals(1, batch.nextPage)
        // Partial first pages are non-empty, so one more (empty)
        // page per feed is needed before the union honestly ends.
        assertTrue(batch.hasMore)
        val tail = store.batch(
            key = "t", logicalPage = 1, minItems = 20, maxRequests = 30,
            startPages = { intArrayOf(0, 0) }, feeds = feeds,
            idOf = { it }, isExcluded = { false }
        )
        assertTrue(tail.items.isEmpty())
        assertFalse(tail.hasMore)
    }

    @Test
    fun overlapIsDedupedAndFeedsInterleave() = runBlocking {
        val store = UnionCursorStore()
        val batch = store.batch(
            key = "t", logicalPage = 0, minItems = 20, maxRequests = 30,
            startPages = { intArrayOf(0, 0) },
            feeds = listOf(
                feedOf(listOf(listOf(1, 2, 3))),
                feedOf(listOf(listOf(2, 4, 5)))
            ),
            idOf = { it }, isExcluded = { false }
        )
        // Round-robin: 1,2 then 2(dup skipped),4 then 3,5.
        assertEquals(listOf(1, 2, 4, 3, 5), batch.items)
    }

    @Test
    fun sparsePredicateStepsDeeperWithinRequestBudget() = runBlocking {
        var requests = 0
        val counting: (List<List<Int>>) -> suspend (Int) -> FeedPage<Int> = { pages ->
            { page ->
                requests++
                val items = pages.getOrElse(page) { emptyList() }
                FeedPage(items, hasMore = items.isNotEmpty())
            }
        }
        val store = UnionCursorStore()
        val batch = store.batch(
            key = "t", logicalPage = 0, minItems = 4, maxRequests = 8,
            startPages = { intArrayOf(0, 0) },
            feeds = listOf(
                counting(listOf(listOf(1), listOf(2), listOf(100), listOf(101))),
                counting(listOf(listOf(3), listOf(4), listOf(102), listOf(103)))
            ),
            idOf = { it }, isExcluded = { it < 100 }
        )
        assertEquals(listOf(100, 102, 101, 103), batch.items)
        assertTrue(requests <= 8)
    }

    @Test
    fun endedFeedDoesNotBlockTheOther() = runBlocking {
        // Start -1 = feed already empty (e.g. a movie-only
        // collection inside a series union): the other feed alone
        // must still return its items.
        val store = UnionCursorStore()
        val batch = store.batch(
            key = "t", logicalPage = 0, minItems = 20, maxRequests = 30,
            startPages = { intArrayOf(-1, 0) },
            feeds = listOf(
                feedOf(emptyList()),
                feedOf(listOf(listOf(7, 8, 9)))
            ),
            idOf = { it }, isExcluded = { false }
        )
        assertEquals(listOf(7, 8, 9), batch.items)
    }

    @Test
    fun descendingUnionWalksEachFeedDownFromItsOwnStart() = runBlocking {
        val store = UnionCursorStore()
        val feeds = listOf(
            feedOf(listOf(listOf(10), listOf(11), listOf(12))),
            feedOf(listOf(listOf(20)))
        )
        val first = store.batch(
            key = "t", logicalPage = 0, descending = true,
            minItems = 2, maxRequests = 30,
            startPages = { intArrayOf(2, 0) }, feeds = feeds,
            idOf = { it }, isExcluded = { false }
        )
        assertEquals(listOf(12, 20), first.items)
        assertTrue(first.hasMore)
        val second = store.batch(
            key = "t", logicalPage = 1, descending = true,
            minItems = 2, maxRequests = 30,
            startPages = { intArrayOf(2, 0) }, feeds = feeds,
            idOf = { it }, isExcluded = { false }
        )
        // Feed 2 ended at page 0; feed 1 continues 11 then 10.
        assertEquals(listOf(11, 10), second.items)
        assertFalse(second.hasMore)
    }
}
