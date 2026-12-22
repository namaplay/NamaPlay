package com.namaplay.app.utils

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Series
import com.namaplay.app.utils.SimilarTitlesRanking.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 43 (item 4): Similar Titles ranking.
 *
 * The ranker is pure (no I/O, no Android APIs) — these tests pin the
 * documented scoring contract:
 *   score = 10 * sharedGenres + 0.5 * countryOverlap
 *         + 0.6 * quality + 0.3 * yearProximity + 0.1 * sameType
 * with the tail (max 1.5) always smaller than one shared genre (10),
 * so shared-genre count strictly dominates.
 */
class SimilarTitlesRankingTest {

    private fun cand(
        id: Int,
        genres: Set<Int> = emptySet(),
        countries: Set<Int> = emptySet(),
        year: Int = 2020,
        imdb: Double = 7.0,
        rating: Double = 0.0,
        type: String = "movie"
    ) = Candidate(
        id = id, type = type, year = year, imdb = imdb, rating = rating,
        genreIds = genres, countryIds = countries
    )

    private val sourceGenres = setOf(1, 2, 3)
    private val sourceCountries = setOf(10)
    private val sourceYear = 2020
    private val sourceType = "movie"

    private fun rank(vararg cands: Candidate, limit: Int = 10) =
        SimilarTitlesRanking.rankSimilar(
            sourceId = 0, sourceGenreIds = sourceGenres,
            sourceCountryIds = sourceCountries, sourceYear = sourceYear,
            sourceType = sourceType, candidates = cands.toList(), limit = limit
        ).map { it.id }

    // ---- score components ----

    @Test
    fun `quality uses IMDb, falls back to app rating doubled`() {
        assertEquals(0.85, SimilarTitlesRanking.qualityScore(cand(1, imdb = 8.5)), 1e-9)
        // IMDb 0 -> rating 4.0/5 counts as 8.0/10.
        assertEquals(0.8, SimilarTitlesRanking.qualityScore(cand(1, imdb = 0.0, rating = 4.0)), 1e-9)
        // IMDb 0 and rating 0 -> 0.
        assertEquals(0.0, SimilarTitlesRanking.qualityScore(cand(1, imdb = 0.0, rating = 0.0)), 1e-9)
        // Clamped at 1 even for an out-of-range IMDb.
        assertEquals(1.0, SimilarTitlesRanking.qualityScore(cand(1, imdb = 11.0)), 1e-9)
    }

    @Test
    fun `year proximity is 1 at same year, 0 at 25+ gap, 0_5 unknown`() {
        assertEquals(1.0, SimilarTitlesRanking.yearProximity(2020, 2020), 1e-9)
        assertEquals(0.0, SimilarTitlesRanking.yearProximity(2020, 1995), 1e-9)
        assertEquals(0.0, SimilarTitlesRanking.yearProximity(2020, 1980), 1e-9)
        assertEquals(0.6, SimilarTitlesRanking.yearProximity(2020, 2010), 1e-9)
        assertEquals(0.5, SimilarTitlesRanking.yearProximity(2020, 0), 1e-9)
        assertEquals(0.5, SimilarTitlesRanking.yearProximity(0, 2020), 1e-9)
    }

    @Test
    fun `shared genre count and country overlap are counted`() {
        assertEquals(
            2,
            SimilarTitlesRanking.sharedGenreCount(sourceGenres, cand(1, genres = setOf(2, 3, 9)))
        )
        assertEquals(
            0,
            SimilarTitlesRanking.sharedGenreCount(sourceGenres, cand(1, genres = setOf(9)))
        )
        assertTrue(
            SimilarTitlesRanking.hasCountryOverlap(sourceCountries, cand(1, countries = setOf(10, 99)))
        )
        assertTrue(
            !SimilarTitlesRanking.hasCountryOverlap(sourceCountries, cand(1, countries = setOf(99)))
        )
    }

    // ---- ordering contract ----

    @Test
    fun `one extra shared genre beats best possible rating year country and type`() {
        // 2 shared genres, worst everything else.
        val twoGenre = cand(1, genres = setOf(1, 2), year = 1990, imdb = 1.0)
        // 1 shared genre, best everything else (same country, same year, top IMDb).
        val oneGenre = cand(2, genres = setOf(1), countries = setOf(10), year = 2020, imdb = 10.0)
        assertEquals(listOf(1, 2), rank(twoGenre, oneGenre))
    }

    @Test
    fun `country overlap breaks ties within the same genre count`() {
        val sameCountry = cand(1, genres = setOf(1), countries = setOf(10), imdb = 5.0)
        val otherCountry = cand(2, genres = setOf(1), countries = setOf(99), imdb = 9.0)
        assertEquals(listOf(1, 2), rank(sameCountry, otherCountry))
    }

    @Test
    fun `higher IMDb wins when genre country and year are equal`() {
        val high = cand(1, genres = setOf(1), imdb = 9.0)
        val low = cand(2, genres = setOf(1), imdb = 5.0)
        assertEquals(listOf(1, 2), rank(high, low))
    }

    @Test
    fun `closer year wins when genre country and quality are equal`() {
        val near = cand(1, genres = setOf(1), year = 2021, imdb = 7.0)
        val far = cand(2, genres = setOf(1), year = 1995, imdb = 7.0)
        assertEquals(listOf(1, 2), rank(near, far))
    }

    @Test
    fun `tie-break is deterministic by IMDb then id`() {
        val a = cand(5, genres = setOf(1), imdb = 7.0)
        val b = cand(3, genres = setOf(1), imdb = 7.0)
        val c = cand(9, genres = setOf(1), imdb = 8.0)
        assertEquals(listOf(9, 3, 5), rank(a, b, c))
    }

    // ---- exclusion, dedup, limit ----

    @Test
    fun `source item is excluded and duplicate ids are dropped`() {
        val source = cand(0, genres = setOf(1))
        val dupA = cand(7, genres = setOf(1, 2), imdb = 9.0)
        val dupB = cand(7, genres = setOf(1), imdb = 1.0)
        val ranked = SimilarTitlesRanking.rankSimilar(
            sourceId = 0, sourceGenreIds = sourceGenres,
            sourceCountryIds = sourceCountries, sourceYear = sourceYear,
            sourceType = sourceType, candidates = listOf(source, dupA, dupB)
        )
        assertEquals(listOf(7), ranked.map { it.id })
        // First occurrence wins the dedup.
        assertEquals(9.0, ranked.single().imdb, 1e-9)
    }

    @Test
    fun `limit is respected and zero-genre filler is dropped`() {
        // Round 93: honest empty over weak filler — titles sharing
        // no real genre (99 is not a source genre) never pad the row.
        val many = (1..15).map { cand(it, genres = setOf(99), imdb = 5.0 + it * 0.1) }
        assertEquals(emptyList<Int>(), rank(*many.toTypedArray()))
        val relevant = (1..15).map { cand(it, genres = setOf(1), imdb = 5.0 + it * 0.1) }
        val ranked = rank(*relevant.toTypedArray())
        assertEquals(10, ranked.size)
        assertEquals(15, ranked.first())
    }

    // ---- model overloads ----

    private fun movie(
        id: Int,
        genres: List<Int>,
        countries: List<Int> = listOf(10),
        year: Int = 2020,
        imdb: Double = 7.0
    ) = Movie(
        id = id, type = "movie", title = "T$id", description = "",
        year = year, imdb = imdb, rating = 0.0, duration = null,
        image = "", cover = "",
        genres = genres.map { Genre(it, "G$it") },
        sources = emptyList(),
        country = countries.map { Country(it, "C$it", "") }
    )

    private fun series(
        id: Int,
        genres: List<Int>,
        countries: List<Int> = listOf(10),
        year: Int = 2020,
        imdb: Double = 7.0
    ) = Series(
        id = id, type = "serie", title = "S$id", description = "",
        year = year, imdb = imdb, rating = 0.0, duration = null,
        image = "", cover = "",
        genres = genres.map { Genre(it, "G$it") },
        country = countries.map { Country(it, "C$it", "") }
    )

    @Test
    fun `movie overload ranks by shared genres and excludes source`() {
        val source = movie(0, genres = listOf(1, 2, 3))
        val twoGenre = movie(1, genres = listOf(1, 2), imdb = 3.0)
        val oneGenre = movie(2, genres = listOf(1), imdb = 9.5)
        val self = movie(0, genres = listOf(1, 2, 3), imdb = 10.0)
        val ranked = SimilarTitlesRanking.rankSimilarMovies(source, listOf(oneGenre, self, twoGenre))
        assertEquals(listOf(1, 2), ranked.map { it.id })
    }

    @Test
    fun `series overload ranks by shared genres and excludes source`() {
        val source = series(0, genres = listOf(1, 2, 3))
        val twoGenre = series(1, genres = listOf(2, 3), imdb = 3.0)
        val oneGenre = series(2, genres = listOf(1), imdb = 9.5)
        val self = series(0, genres = listOf(1, 2, 3), imdb = 10.0)
        val ranked = SimilarTitlesRanking.rankSimilarSeries(source, listOf(oneGenre, self, twoGenre))
        assertEquals(listOf(1, 2), ranked.map { it.id })
    }
}
