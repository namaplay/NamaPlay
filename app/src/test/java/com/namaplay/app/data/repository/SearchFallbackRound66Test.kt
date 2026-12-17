package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Poster
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Round 66, item 2 — search showed the connection-error screen
 * for every query (e.g. "breaking bad"). Live probes 2026-12-15:
 * `/api/search/<query>/<key>/` returns HTTP 500 (HTML 404 page)
 * on all three servers for every query shape, while genre /
 * movie / serie / poster / country feeds return 200. Not an
 * encoding, timeout or retry/cancel bug — a single isolated
 * request fails. The fix: one failover chain (not three) for
 * the search endpoint, a memoised endpoint-down window, and a
 * title-feed binary-search fallback ([TitleSearchFallback])
 * over the healthy `sort=title` poster feed.
 */
class SearchFallbackRound66Test {

    private fun poster(id: Int, title: String, year: Int = 2000, description: String = "") =
        Poster(
            id = id, title = title, type = "serie", description = description,
            year = year, imdb = 8.0, rating = 4.0, duration = null,
            image = "", cover = "", genres = emptyList(), sources = emptyList(),
            country = emptyList()
        )

    /** Synthetic title-sorted catalogue, [pageSize] posters per page. */
    private class FakeCatalogue(titles: List<String>, private val pageSize: Int = 3) {
        val pages: List<List<Poster>> = titles
            .mapIndexed { index, title -> posterFor(index, title) }
            .chunked(pageSize)
        val fetches = AtomicInteger(0)

        suspend fun fetch(page: Int): List<Poster> {
            fetches.incrementAndGet()
            return pages.getOrElse(page) { emptyList() }
        }

        fun anchors(): List<TitleSearchFallback.Anchor> =
            pages.mapIndexed { page, items ->
                TitleSearchFallback.Anchor(
                    page,
                    TitleSearchFallback.sortKey(items.first().title),
                    TitleSearchFallback.sortKey(items.last().title)
                )
            }

        companion object {
            fun posterFor(id: Int, title: String) = Poster(
                id = id, title = title, type = "serie", description = "",
                year = 2000, imdb = 8.0, rating = 4.0, duration = null,
                image = "", cover = "", genres = emptyList(),
                sources = emptyList(), country = emptyList()
            )
        }
    }

    private val catalogueTitles = listOf(
        "  Polar 2019", "  Despite Everything 2019", "  Play or Die 2019",
        "1917", "2001 A Space Odyssey", "Avatar",
        "Batman Begins", "Breaking Away", "Breaking Bad",
        "Breaking Bad Origins", "Brooklyn Nine Nine", "Casablanca",
        "Dark", "Dune", "El Camino A Breaking Bad Movie",
        "Fargo", "Heat", "Inception",
        "Jaws", "Kingdom", "Loki",
        "Memento", "Narcos", "Ozark",
        "Parasite", "Queen Gambit", "Rocky",
        "Severance", "The Dark Knight", "The Office",
        "Utopia", "Vikings", "Westworld",
        "X Files", "Yellowstone", "Zodiac"
    )

    @Test
    fun `query encoding keeps spaces as percent20 and escapes slashes`() {
        assertEquals("breaking%20bad", SearchRepository.encodeQuery("breaking bad"))
        assertEquals("a%2Fb", SearchRepository.encodeQuery("a/b"))
        assertEquals("tom%20%26%20jerry", SearchRepository.encodeQuery("tom & jerry"))
    }

    @Test
    fun `fallback finds breaking bad by title prefix`() = runBlocking {
        val catalogue = FakeCatalogue(catalogueTitles)
        val results = TitleSearchFallback.search(
            "breaking bad", catalogue.anchors(), catalogue::fetch
        )!!
        val titles = results.map { it.title }
        assertEquals("Breaking Bad", titles.first()) // exact match ranks first
        assertTrue(titles.contains("Breaking Bad Origins"))
        assertFalse(titles.contains("Breaking Away"))
    }

    @Test
    fun `fallback finds the-prefixed title without the article`() = runBlocking {
        val catalogue = FakeCatalogue(catalogueTitles)
        val results = TitleSearchFallback.search(
            "dark knight", catalogue.anchors(), catalogue::fetch
        )!!
        assertTrue(results.map { it.title }.contains("The Dark Knight"))
    }

    @Test
    fun `fallback finds leading-space titles`() = runBlocking {
        val catalogue = FakeCatalogue(catalogueTitles)
        val results = TitleSearchFallback.search(
            "polar", catalogue.anchors(), catalogue::fetch
        )!!
        assertTrue(results.map { it.title }.contains("  Polar 2019"))
    }

    @Test
    fun `fallback returns empty for a title that does not exist`() = runBlocking {
        val catalogue = FakeCatalogue(catalogueTitles)
        val results = TitleSearchFallback.search(
            "qqqq nonexistent", catalogue.anchors(), catalogue::fetch
        )!!
        assertTrue(results.isEmpty())
    }

    @Test
    fun `persian query is not applicable and returns null`() = runBlocking {
        assertFalse(TitleSearchFallback.isApplicable("برکینگ بد"))
        assertTrue(TitleSearchFallback.isApplicable("breaking bad"))
        assertTrue(TitleSearchFallback.isApplicable("1917"))
        val catalogue = FakeCatalogue(catalogueTitles)
        assertNull(
            TitleSearchFallback.search("برکینگ بد", catalogue.anchors(), catalogue::fetch)
        )
        assertEquals(0, catalogue.fetches.get()) // no page fetches wasted
    }

    @Test
    fun `stale anchors still find the title via bracket expansion`() = runBlocking {
        val catalogue = FakeCatalogue(catalogueTitles)
        // Anchors measured for a much smaller catalogue: every
        // boundary is wrong, expansion must recover.
        val stale = listOf(
            TitleSearchFallback.Anchor(0, "", ""),
            TitleSearchFallback.Anchor(2, "avatar", "breaking away"),
            TitleSearchFallback.Anchor(4, "casablanca", "dune")
        )
        val results = TitleSearchFallback.search(
            "westworld", stale, catalogue::fetch
        )!!
        assertTrue(results.map { it.title }.contains("Westworld"))
    }

    @Test
    fun `sort key puts leading-space titles before a and strips diacritics`() {
        assertEquals("", TitleSearchFallback.sortKey("  Polar 2019"))
        assertEquals("amelie", TitleSearchFallback.sortKey("Amélie"))
        assertEquals("breaking bad", TitleSearchFallback.sortKey("Breaking Bad"))
    }

    @Test
    fun `cancellation during fallback page fetch propagates`() = runBlocking {
        val job = async {
            TitleSearchFallback.search("breaking bad", emptyList()) {
                delay(10_000)
                emptyList()
            }
        }
        delay(100)
        job.cancel()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // expected: superseded query, not a connection error
        }
    }

    @Test
    fun `endpoint-down memo expires after its ttl`() {
        SearchRepository.markSearchEndpointUp()
        assertFalse(SearchRepository.isSearchEndpointDown(1_000L))
        SearchRepository.markSearchEndpointDown(1_000L)
        assertTrue(SearchRepository.isSearchEndpointDown(1_000L))
        assertTrue(SearchRepository.isSearchEndpointDown(1_000L + 9 * 60 * 1000L))
        assertFalse(SearchRepository.isSearchEndpointDown(1_000L + 11 * 60 * 1000L))
        SearchRepository.markSearchEndpointUp()
        assertFalse(SearchRepository.isSearchEndpointDown(1_000L))
    }

    @Test
    fun `http 500 is transient but search chain is bounded by maxAttempts`() = runBlocking {
        // The retry policy itself is unchanged (round 65); search
        // passes maxAttempts = 1 so a dead handler is hit once per
        // server, not nine times, before the fallback runs.
        assertTrue(isTransientNetworkFailure(HttpStatusException(500)))
        val attempts = AtomicInteger(0)
        try {
            retryTransientNetwork(maxAttempts = 1, delayMillis = {}) {
                attempts.incrementAndGet()
                throw HttpStatusException(500)
            }
            fail("expected HttpStatusException")
        } catch (expected: HttpStatusException) {
            assertEquals(500, expected.code)
        }
        assertEquals(1, attempts.get())
        assertTrue(isTransientNetworkFailure(IOException("reset")))
    }
}
