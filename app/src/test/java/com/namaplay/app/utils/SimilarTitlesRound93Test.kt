package com.namaplay.app.utils

import com.namaplay.app.utils.SimilarTitlesRanking.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 93 — Similar Titles much stronger: every signal
 * (genre coverage, collection, country, network, cast/director,
 * year, rating, type, Persian-title kinship), deduplicated,
 * and NO weak filler — honest short/empty over irrelevant.
 * Fixture titles only.
 */
class SimilarTitlesRound93Test {

    private fun cand(
        id: Int,
        genres: Set<Int> = emptySet(),
        countries: Set<Int> = emptySet(),
        year: Int = 2020,
        imdb: Double = 7.0,
        type: String = "movie",
        title: String = "Title $id",
        faTitle: String? = null,
        description: String = ""
    ) = Candidate(
        id = id, type = type, year = year, imdb = imdb, rating = 0.0,
        genreIds = genres, countryIds = countries,
        title = title, faTitle = faTitle, description = description
    )

    private fun rank(
        cands: List<Candidate>,
        sourceGenres: Set<Int> = setOf(1, 2),
        sourceCountries: Set<Int> = setOf(10),
        sourceYear: Int = 2020,
        sourceType: String = "movie",
        sourceTitle: String = "Source Film",
        sourceFaTitle: String? = null,
        sourceDescription: String = "",
        sourceImdb: Double = 8.0,
        limit: Int = 10
    ) = SimilarTitlesRanking.rankSimilar(
        sourceId = 0, sourceGenreIds = sourceGenres,
        sourceCountryIds = sourceCountries, sourceYear = sourceYear,
        sourceType = sourceType, candidates = cands, limit = limit,
        sourceTitle = sourceTitle, sourceFaTitle = sourceFaTitle,
        sourceDescription = sourceDescription, sourceImdb = sourceImdb
    ).map { it.id }

    @Test
    fun `weak filler never pads the row`() {
        val strong = cand(1, genres = setOf(1, 2), countries = setOf(10), imdb = 8.2)
        val collectionOnly = cand(2, genres = setOf(32), imdb = 9.6)
        val ratingOnly = cand(3, genres = setOf(99), countries = setOf(77), imdb = 9.8)
        val countryOnly = cand(4, genres = setOf(98), countries = setOf(10), imdb = 9.0)
        val yearOnly = cand(5, genres = setOf(97), year = 2020, imdb = 8.0)
        assertEquals(
            listOf(1),
            rank(listOf(collectionOnly, ratingOnly, countryOnly, yearOnly, strong))
        )
    }

    @Test
    fun `honest empty when nothing is relevant`() {
        val pool = (1..12).map {
            cand(it, genres = setOf(90 + it), imdb = 9.0)
        }
        assertEquals(emptyList<Int>(), rank(pool))
    }

    @Test
    fun `type mismatch never recommends`() {
        val seriesTwin = cand(
            1, genres = setOf(1, 2), countries = setOf(10),
            type = "serie", imdb = 9.5
        )
        val movieMatch = cand(2, genres = setOf(1), imdb = 6.5)
        assertEquals(listOf(2), rank(listOf(seriesTwin, movieMatch)))
        // And the mirror: a series source gets series only.
        assertEquals(
            listOf(1),
            rank(
                listOf(seriesTwin, movieMatch),
                sourceType = "serie"
            )
        )
    }

    @Test
    fun `genre coverage beats partial genre match`() {
        val bothGenres = cand(1, genres = setOf(1, 2), imdb = 6.0)
        val oneGenre = cand(2, genres = setOf(1), imdb = 9.0)
        val filler = (10..17).map { cand(it, genres = setOf(1, 50)) }
        val ranked = rank(listOf(oneGenre, bothGenres) + filler)
        assertEquals(1, ranked.first())
    }

    @Test
    fun `director and cast together beat genre-only`() {
        val sourceDesc =
            "کارگردان: Jane Director\nستارگان: Ann Actor, Bob Actor, Cy Actor"
        val sameTeam = cand(
            1, genres = setOf(1), imdb = 6.2,
            description = "کارگردان: Jane Director\nستارگان: Ann Actor, Bob Actor"
        )
        val genreOnly = cand(2, genres = setOf(1, 2), imdb = 8.8)
        val ranked = rank(
            listOf(genreOnly, sameTeam), sourceDescription = sourceDesc
        )
        assertEquals(1, ranked.first())
    }

    @Test
    fun `duplicate people in a description count once`() {
        val sourceDesc = "ستارگان: Ann Actor"
        val duplicated = cand(
            1, genres = setOf(1),
            description = "ستارگان: Ann Actor, Ann Actor, Ann Actor"
        )
        val single = cand(
            2, genres = setOf(1), description = "ستارگان: Ann Actor"
        )
        // Identical evidence after dedupe: deterministic id order.
        assertEquals(
            listOf(1, 2),
            rank(listOf(single, duplicated), sourceDescription = sourceDesc)
        )
    }

    @Test
    fun `persian title kinship lifts a sequel`() {
        val sequel = cand(
            1, genres = setOf(1), title = "Unrelated English",
            faTitle = "سفر ستاره‌ای قسمت دوم", imdb = 6.0
        )
        val unrelated = cand(
            2, genres = setOf(1), title = "Quiet River",
            faTitle = "رود آرام", imdb = 9.0
        )
        val ranked = rank(
            listOf(unrelated, sequel),
            sourceTitle = "Star Voyage", sourceFaTitle = "سفر ستاره‌ای"
        )
        assertEquals(1, ranked.first())
    }

    @Test
    fun `same title year type duplicates collapse to one`() {
        val dupA = cand(1, genres = setOf(1, 2), title = "Same Film", imdb = 7.0)
        val dupB = cand(2, genres = setOf(1, 2), title = "Same Film", imdb = 8.5)
        val remake = cand(
            3, genres = setOf(1, 2), title = "Same Film", year = 1999, imdb = 7.5
        )
        val ranked = rank(listOf(dupA, dupB, remake))
        // One Same Film (2020, the better-scored duplicate) plus
        // the 1999 remake, which is a genuinely different title.
        assertEquals(2, ranked.size)
        assertTrue(2 in ranked && 3 in ranked && 1 !in ranked)
    }

    @Test
    fun `network country year and rating order close matches`() {
        val sourceDesc = "پخش از شبکه: Netflix\nزبان: انگلیسی"
        val close = cand(
            1, genres = setOf(1), countries = setOf(10), year = 2021,
            imdb = 8.1,
            description = "پخش از شبکه: Netflix\nزبان: انگلیسی"
        )
        val far = cand(
            2, genres = setOf(1), countries = setOf(77), year = 1990,
            imdb = 4.5,
            description = "پخش از شبکه: Hulu\nزبان: کره ای"
        )
        assertEquals(
            listOf(1, 2),
            rank(listOf(far, close), sourceDescription = sourceDesc)
        )
    }

    @Test
    fun `collection backed by network and country can pass the gate`() {
        // 32 = collection; with network + country behind it this
        // is a real signal, unlike collection-only filler.
        val sourceDesc = "پخش از شبکه: Netflix"
        val backed = cand(
            1, genres = setOf(32), countries = setOf(10), imdb = 8.4,
            description = "پخش از شبکه: Netflix"
        )
        val genreMatch = cand(2, genres = setOf(1, 2), imdb = 7.0)
        val ranked = rank(
            listOf(backed, genreMatch), sourceGenres = setOf(1, 2, 32),
            sourceDescription = sourceDesc
        )
        assertTrue(1 in ranked && 2 in ranked)
        assertEquals(2, ranked.first())
    }

    @Test
    fun `relevance gate rules`() {
        fun evidence(
            genres: Int = 0, collections: Int = 0, title: Double = 0.0,
            directors: Int = 0, cast: Int = 0,
            network: Boolean = false, country: Boolean = false
        ) = SimilarTitlesRanking.Evidence(
            genres, collections, title, directors, cast, network, country
        )
        assertTrue(SimilarTitlesRanking.isRelevant(evidence(genres = 1), 9.0, 10.0))
        assertFalse(SimilarTitlesRanking.isRelevant(evidence(genres = 1), 2.0, 10.0))
        assertFalse(SimilarTitlesRanking.isRelevant(evidence(collections = 1), 9.0, 10.0))
        assertTrue(
            SimilarTitlesRanking.isRelevant(
                evidence(collections = 1, network = true), 9.0, 10.0
            )
        )
        assertTrue(SimilarTitlesRanking.isRelevant(evidence(directors = 1), 9.0, 10.0))
        assertFalse(SimilarTitlesRanking.isRelevant(evidence(cast = 1), 9.0, 10.0))
        assertTrue(SimilarTitlesRanking.isRelevant(evidence(cast = 2), 9.0, 10.0))
        assertTrue(SimilarTitlesRanking.isRelevant(evidence(title = 3.0), 9.0, 10.0))
        // Dwarfed by the best match: dropped even with a genre.
        assertFalse(SimilarTitlesRanking.isRelevant(evidence(genres = 1), 6.0, 40.0))
    }
}
