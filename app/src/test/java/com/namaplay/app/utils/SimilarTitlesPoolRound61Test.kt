package com.namaplay.app.utils

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.Source
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Round 61, item 3 — Similar Titles («عناوین مشابه») regression
 * guard. The section vanished as if deleted because the details
 * screens fetched up to five genre batches sequentially inside
 * ONE catch-all: a single failing genre request discarded the
 * whole pool and hid the section, and an item with no genres
 * fetched nothing at all. These tests pin the hardened pool
 * fetch ([SimilarTitlesPool]): per-genre failure isolation,
 * fallback widening (remaining genres, then the unfiltered
 * feed), and a non-empty ranked result from a realistic,
 * API-shaped fixture (genre ids/titles and description lines as
 * in the round-59 live sample: 10 درام, 8 جنگی, 5 تاریخی,
 * 38 هندی, 16/32 collections).
 */
class SimilarTitlesPoolRound61Test {

    // ---- genreFetchOrder ----

    @Test
    fun `real genres fetch before collections, deduped, invalid dropped`() {
        // 16 = تازه های باحال, 32 = 250 برتر تاریخ (collections);
        // 10 = درام, 8 = جنگی, 5 = تاریخی (real genres).
        assertEquals(
            listOf(10, 8, 5, 16, 32),
            SimilarTitlesPool.genreFetchOrder(listOf(16, 10, 32, 8, 10, 0, -1, 5))
        )
        assertEquals(emptyList<Int>(), SimilarTitlesPool.genreFetchOrder(emptyList()))
        assertEquals(emptyList<Int>(), SimilarTitlesPool.genreFetchOrder(listOf(0)))
    }

    // ---- fetchPool failure isolation (the regression) ----

    @Test
    fun `one failing genre does not empty the pool`() = runBlocking {
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = listOf(10, 8, 5),
            sourceId = 1,
            idOf = { it: Int -> it }
        ) { genreId ->
            if (genreId == 8) throw IOException("Catalogue API returned HTTP 500")
            // 12+ distinct titles from the surviving genres, so no
            // widening is needed; includes the source id itself.
            (genreId * 100 until genreId * 100 + 8).toList() + 1
        }
        assertTrue(pool.isNotEmpty())
        assertFalse(1 in pool)
        assertEquals(pool.size, pool.distinct().size)
    }

    @Test
    fun `all genre fetches failing still widens to the unfiltered feed`() = runBlocking {
        val fetched = mutableListOf<Int>()
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = listOf(10, 8),
            sourceId = 1,
            idOf = { it: Int -> it }
        ) { genreId ->
            fetched.add(genreId)
            if (genreId != SimilarTitlesPool.UNFILTERED_GENRE_ID) {
                throw IOException("timeout")
            }
            (100..119).toList()
        }
        assertEquals((100..119).toList(), pool)
        assertTrue(SimilarTitlesPool.UNFILTERED_GENRE_ID in fetched)
    }

    @Test
    fun `thin pool widens to remaining genres then unfiltered`() = runBlocking {
        // Seven real genres: five primary, two widening, then 0.
        val fetched = mutableListOf<Int>()
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = listOf(1, 2, 3, 4, 5, 7, 8),
            sourceId = 999,
            idOf = { it: Int -> it }
        ) { genreId ->
            fetched.add(genreId)
            listOf(genreId * 10 + 1) // one title per genre: always thin
        }
        assertEquals(listOf(1, 2, 3, 4, 5), fetched.take(5).sorted())
        assertTrue(7 in fetched && 8 in fetched)
        assertTrue(SimilarTitlesPool.UNFILTERED_GENRE_ID in fetched)
        assertEquals(8, pool.size)
    }

    @Test
    fun `rich pool does not widen`() = runBlocking {
        val fetched = mutableListOf<Int>()
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = listOf(10, 8, 5, 38, 2, 4, 7),
            sourceId = 1,
            idOf = { it: Int -> it }
        ) { genreId ->
            fetched.add(genreId)
            (genreId * 100 until genreId * 100 + 6).toList()
        }
        assertTrue(pool.size >= SimilarTitlesPool.MIN_POOL)
        assertEquals(5, fetched.size)
        assertFalse(SimilarTitlesPool.UNFILTERED_GENRE_ID in fetched)
    }

    @Test
    fun `no genres at all falls back to the unfiltered feed`() = runBlocking {
        // Empty-genre items exist in the live catalogue, and the
        // followed-series fallback object carries no genres; both
        // must still get a pool.
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = emptyList(),
            sourceId = 1,
            idOf = { it: Int -> it }
        ) { genreId ->
            assertEquals(SimilarTitlesPool.UNFILTERED_GENRE_ID, genreId)
            (100..119).toList()
        }
        assertEquals(20, pool.size)
    }

    @Test
    fun `cancellation propagates instead of becoming an empty pool`() {
        try {
            runBlocking {
                SimilarTitlesPool.fetchPool(
                    genreIds = listOf(10),
                    sourceId = 1,
                    idOf = { it: Int -> it }
                ) { throw CancellationException("left the screen") }
            }
            fail("CancellationException must propagate")
        } catch (expected: CancellationException) {
            // Expected.
        }
    }

    // ---- Realistic fixture: pool + guarded ranking non-empty ----

    private fun movie(
        id: Int,
        title: String,
        genreIds: List<Int>,
        imdb: Double,
        year: Int,
        description: String
    ) = Movie(
        id = id, type = "movie", title = title, description = description,
        year = year, imdb = imdb, rating = 0.0, duration = "1h 52m",
        image = "https://example.invalid/poster/$id.jpg",
        cover = "https://example.invalid/cover/$id.jpg",
        genres = genreIds.map { Genre(it, "G$it") },
        sources = listOf(
            Source(id = id * 10, quality = "1080 زیرنویس", type = "mkv", url = "https://example.invalid/$id.mkv")
        ),
        country = listOf(Country(35, "ایران", ""))
    )

    @Test
    fun `realistic movie fixture ranks non-empty even when a genre fetch fails`() = runBlocking {
        val source = movie(
            id = 36477, title = "Maatrubhumi", genreIds = listOf(5, 8, 38),
            imdb = 8.3, year = 2026,
            description = "نام اصلی: Maatrubhumi\r\n\r\nژانر : جنگی , تاریخی\r\n\r\n" +
                "کارگردان: Apoorva Lakhia\r\n\r\nستارگان: Salman Khan, Chitrangda Singh\r\n\r\n" +
                "زبان: هندی\r\n\r\nمحصول کشور: هندوستان"
        )
        // Genre batches shaped like /api/movie/by/filtres/<id>/created/0:
        // overlapping ids across genres, the source itself included.
        val batches = mapOf(
            5 to (1..8).map {
                movie(1000 + it, "Historical Film $it", listOf(5, 10), 6.0 + it / 10.0, 2020 + it,
                    "کارگردان: Director $it\r\n\r\nزبان: انگلیسی")
            },
            38 to (1..8).map {
                movie(2000 + it, "Hindi Film $it", listOf(38, 10), 6.5 + it / 10.0, 2021,
                    "ستارگان: Salman Khan, Actor $it\r\n\r\nزبان: هندی")
            }
        )
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = source.genres.map { it.id },
            sourceId = source.id,
            idOf = { it.id }
        ) { genreId ->
            // جنگی (8) fails outright — the round-61 regression:
            // this used to discard the whole pool.
            if (genreId == 8) throw IOException("Catalogue API returned HTTP 500")
            (batches[genreId].orEmpty() + source)
        }
        val ranked = SimilarTitlesRanking.rankSimilarMoviesSafely(source, pool)
        assertTrue(ranked.isNotEmpty())
        assertTrue(ranked.size <= 10)
        assertFalse(ranked.any { it.id == source.id })
        assertEquals(ranked.size, ranked.distinctBy { it.id }.size)
    }

    @Test
    fun `series with no signals gets honest empty not filler`() = runBlocking {
        // Round 93 supersedes the round-61 expectation: with no
        // genres, no description, no country/year/rating on the
        // source, candidates share nothing but type — that is
        // weak filler, and honest empty beats irrelevant.
        val source = Series(
            id = 36470, type = "series", title = "Woman At War", description = "",
            year = 0, imdb = 0.0, rating = 0.0, duration = null,
            image = "", cover = "", genres = emptyList(), country = emptyList()
        )
        val unfiltered = (1..15).map {
            Series(
                id = 3000 + it, type = "serie", title = "Series $it",
                description = "پخش از شبکه: Netflix\r\n\r\nزبان: انگلیسی",
                year = 2024, imdb = 7.0 + it / 100.0, rating = 0.0,
                duration = "1 فصل", image = "", cover = "",
                genres = listOf(Genre(10, "درام"), Genre(16, "تازه های باحال")),
                country = listOf(Country(35, "ایران", ""))
            )
        }
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = source.genres.map { it.id },
            sourceId = source.id,
            idOf = { it.id }
        ) { genreId ->
            if (genreId == SimilarTitlesPool.UNFILTERED_GENRE_ID) unfiltered
            else emptyList()
        }
        val ranked = SimilarTitlesRanking.rankSimilarSeriesSafely(source, pool)
        assertEquals(0, ranked.size)
        assertFalse(ranked.any { it.id == source.id })
    }

    // ---- Ranking guard fallback order ----

    @Test
    fun `fallback order dedupes, excludes source, sorts by imdb`() {
        val candidates = listOf(
            1 to 9.9, // the source itself
            2 to 7.0,
            3 to 8.5,
            2 to 7.0, // duplicate id
            4 to 8.5
        )
        val ordered = SimilarTitlesRanking.fallbackOrder(
            candidates, sourceId = 1, limit = 10
        ) { it }
        assertEquals(listOf(3, 4, 2), ordered.map { it.first })
        assertEquals(
            emptyList<Pair<Int, Double>>(),
            SimilarTitlesRanking.fallbackOrder(candidates, sourceId = 1, limit = 0) { it }
        )
    }
}
