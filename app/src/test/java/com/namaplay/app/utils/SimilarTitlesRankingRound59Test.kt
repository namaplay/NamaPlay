package com.namaplay.app.utils

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.utils.SimilarTitlesRanking.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 59 item 9: rarity-weighted genres, collection ids not
 * counting as genres, franchise title kinship, shared
 * director/cast, same network/language, diversity re-rank.
 */
class SimilarTitlesRankingRound59Test {

    private fun cand(
        id: Int,
        genres: Set<Int> = emptySet(),
        countries: Set<Int> = emptySet(),
        year: Int = 2020,
        imdb: Double = 7.0,
        title: String = "",
        description: String = ""
    ) = Candidate(
        id = id, type = "movie", year = year, imdb = imdb, rating = 0.0,
        genreIds = genres, countryIds = countries,
        title = title, description = description
    )

    private fun rank(
        cands: List<Candidate>,
        sourceGenres: Set<Int> = setOf(1, 2),
        sourceTitle: String = "",
        sourceDescription: String = "",
        limit: Int = 10
    ) = SimilarTitlesRanking.rankSimilar(
        sourceId = 0, sourceGenreIds = sourceGenres,
        sourceCountryIds = setOf(10), sourceYear = 2020,
        sourceType = "movie", candidates = cands, limit = limit,
        sourceTitle = sourceTitle, sourceDescription = sourceDescription,
        sourceImdb = 7.0
    ).map { it.id }

    @Test
    fun `rare shared genre beats ubiquitous shared genre`() {
        // Pool: genre 1 on almost everything, genre 2 rare.
        val pool = (10..19).map { cand(it, genres = setOf(1, 99)) } +
            cand(1, genres = setOf(1)) +
            cand(2, genres = setOf(2))
        val ranked = rank(pool)
        assertTrue(ranked.indexOf(2) < ranked.indexOf(1))
    }

    @Test
    fun `collection id is not a shared genre`() {
        // 32 = "250 برتر" collection. Sharing only that must lose to
        // sharing one real genre, however good the rating.
        val collectionOnly = cand(1, genres = setOf(32), imdb = 9.5)
        val realGenre = cand(2, genres = setOf(1), imdb = 5.0)
        // Round 93: collection-only is weak filler and is dropped
        // entirely, not merely ranked last.
        assertEquals(
            listOf(2),
            rank(listOf(collectionOnly, realGenre), sourceGenres = setOf(1, 32))
        )
        assertEquals(
            0,
            SimilarTitlesRanking.sharedGenreCount(setOf(1, 32), collectionOnly)
        )
    }

    @Test
    fun `franchise sequel beats same-genre unrelated title`() {
        val sequel = cand(1, genres = setOf(1), title = "John Wick: Chapter 4", imdb = 6.0)
        val unrelated = cand(2, genres = setOf(1), title = "Quiet River", imdb = 9.0)
        val filler = (10..15).map { cand(it, genres = setOf(1), title = "Filler $it") }
        val ranked = rank(listOf(unrelated, sequel) + filler, sourceTitle = "John Wick")
        assertEquals(1, ranked.first())
    }

    @Test
    fun `shared director and cast lift a title`() {
        val sourceDesc = "کارگردان: Jane Director\nستارگان: Ann Actor, Bob Actor"
        val samePeople = cand(
            1, genres = setOf(1), imdb = 6.0,
            description = "کارگردان: Jane Director\nستارگان: Ann Actor, Cy Actor"
        )
        val strangers = cand(
            2, genres = setOf(1), imdb = 9.0,
            description = "کارگردان: Other Person\nستارگان: Dee Actor"
        )
        assertEquals(
            listOf(1, 2),
            rank(listOf(strangers, samePeople), sourceDescription = sourceDesc)
        )
    }

    @Test
    fun `same network lifts a series-like candidate`() {
        val sourceDesc = "پخش از شبکه: Netflix\nزبان: انگلیسی"
        val sameNetwork = cand(
            1, genres = setOf(1), imdb = 6.5,
            description = "پخش از شبکه: Netflix\nزبان: انگلیسی"
        )
        val otherNetwork = cand(
            2, genres = setOf(1), imdb = 7.5,
            description = "پخش از شبکه: Hulu\nزبان: کره ای"
        )
        assertEquals(
            listOf(1, 2),
            rank(listOf(otherNetwork, sameNetwork), sourceDescription = sourceDesc)
        )
    }

    @Test
    fun `diversity rerank does not fill the row with one franchise`() {
        val sequels = (1..6).map {
            cand(it, genres = setOf(1, 2), title = "Star Voyage Part $it", imdb = 8.0)
        }
        val others = (11..16).map {
            cand(it, genres = setOf(1, 2), title = "Different Film $it", imdb = 7.9)
        }
        val ranked = rank(sequels + others, sourceTitle = "Star Voyage")
        assertEquals(10, ranked.size)
        // Sequels still lead, but non-franchise titles interleave
        // instead of all six sequels taking the first six slots.
        assertTrue(ranked.take(6).any { it >= 11 })
    }

    @Test
    fun `distinctive title tokens drop stopwords and sequel markers`() {
        assertEquals(
            setOf("john", "wick"),
            SimilarTitlesRanking.distinctiveTitleTokens("John Wick: Chapter 4")
        )
        assertEquals(
            setOf("lord", "rings", "towers"),
            SimilarTitlesRanking.distinctiveTitleTokens(
                "The Lord of the Rings: The Two Towers"
            )
        )
    }

    @Test
    fun `movie overload uses description signals and caps at ten`() {
        fun movie(id: Int, genres: List<Int>, desc: String) = Movie(
            id = id, type = "movie", title = "T$id", description = desc,
            year = 2020, imdb = 7.0, rating = 0.0, duration = "1h 40m",
            image = "", cover = "",
            genres = genres.map { Genre(it, "G$it") },
            sources = emptyList(),
            country = listOf(Country(10, "C10", ""))
        )
        val source = movie(0, listOf(1, 2), "کارگردان: Jane Director")
        val pool = (1..15).map {
            movie(it, listOf(1), if (it == 7) "کارگردان: Jane Director" else "")
        }
        val ranked = SimilarTitlesRanking.rankSimilarMovies(source, pool)
        assertEquals(10, ranked.size)
        assertEquals(7, ranked.first().id)
    }
}
