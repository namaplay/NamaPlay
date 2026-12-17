package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 45 — actor filter. The API has no actor endpoint / cast
 * field (probed live 2026-12-11); names match the description
 * text, the same signal /api/search uses. These tests pin the
 * normalisation + union matching, the cast-line parser, the
 * verified popular list, and AND-combination with other filters
 * through ExploreFilters (movie / series / poster / search paths).
 */
class ActorFilterRound45Test {

    private val cruiseDesc = """
        نام اصلی: Top Gun

        ستارگان : Tom Cruise , Kelly McGillis , Val Kilmer

        زبان: انگلیسی

        خلاصه داستان: فیلمی به بازی تام کروز است.
    """.trimIndent()

    private val stoneDesc = """
        نام اصلی: La La Land

        بازیگران : Ryan Gosling , Emma Stone

        زبان: انگلیسی
    """.trimIndent()

    @Test
    fun emptySelectionMatchesEverything() {
        assertTrue(matchesActors(cruiseDesc, emptySet()))
        assertTrue(matchesActors(null, emptySet()))
        assertTrue(matchesActors("", emptySet()))
    }

    @Test
    fun latinNameMatchesCastLineCaseInsensitively() {
        assertTrue(matchesActors(cruiseDesc, setOf("Tom Cruise")))
        assertTrue(matchesActors(cruiseDesc, setOf("tom cruise")))
        assertTrue(matchesActors(cruiseDesc, setOf("  TOM   CRUISE ")))
        assertFalse(matchesActors(cruiseDesc, setOf("Emma Stone")))
    }

    @Test
    fun persianNameMatchesPlotProse() {
        assertTrue(matchesActors(cruiseDesc, setOf("تام کروز")))
        // Arabic-script variants fold to Persian forms.
        assertTrue(matchesActors(cruiseDesc, setOf("تام كروز")))
        assertFalse(matchesActors(stoneDesc, setOf("تام کروز")))
    }

    @Test
    fun diacriticsAndPunctuationAreNormalised() {
        val desc = "ستارگان : Björn Gustafsson , Chloë Grace Moretz , Samuel L. Jackson"
        assertTrue(matchesActors(desc, setOf("Bjorn Gustafsson")))
        assertTrue(matchesActors(desc, setOf("Chloe Grace Moretz")))
        assertTrue(matchesActors(desc, setOf("Samuel L Jackson")))
        assertTrue(matchesActors(desc, setOf("Samuel L. Jackson")))
    }

    @Test
    fun substringMatchesLikeTheSearchEndpoint() {
        // /api/search "Tom Cru" returns Tom Cruise films; the
        // predicate must not drop them.
        assertTrue(matchesActors(cruiseDesc, setOf("Tom Cru")))
    }

    @Test
    fun unionSemanticsAnySelectedActorMatches() {
        val both = setOf("Tom Cruise", "Emma Stone")
        assertTrue(matchesActors(cruiseDesc, both))
        assertTrue(matchesActors(stoneDesc, both))
        assertFalse(matchesActors("ستارگان : Ryan Gosling", setOf("Tom Cruise", "Emma Stone")))
    }

    @Test
    fun blankActorNamesNeverMatch() {
        assertFalse(matchesActors(cruiseDesc, setOf("   ")))
        assertFalse(matchesActors(null, setOf("Tom Cruise")))
    }

    @Test
    fun parseCastNamesReadsAllLabelVariants() {
        assertEquals(
            listOf("Tom Cruise", "Kelly McGillis", "Val Kilmer"),
            parseCastNames(cruiseDesc)
        )
        assertEquals(
            listOf("Ryan Gosling", "Emma Stone"),
            parseCastNames(stoneDesc)
        )
        // Voice cast with "Name — Character" and Persian commas.
        val voice = "صداپیشگان: Peyton Elizabeth Lee — Prue، Jacob Tremblay — Curtis"
        assertEquals(
            listOf("Peyton Elizabeth Lee", "Jacob Tremblay"),
            parseCastNames(voice)
        )
        assertEquals(emptyList<String>(), parseCastNames("نام اصلی: X\n\nزبان: انگلیسی"))
        assertEquals(emptyList<String>(), parseCastNames(null))
    }

    @Test
    fun popularActorsAreVerifiedAndSorted() {
        assertTrue(PopularActors.all.size >= 200)
        // Every entry measured live with at least 3 titles.
        assertTrue(PopularActors.all.all { it.second >= 3 })
        // Sorted by measured count, descending.
        val counts = PopularActors.all.map { it.second }
        assertEquals(counts.sortedDescending(), counts)
        // No duplicates under normalisation.
        val normalised = PopularActors.all.map { normalizeActorText(it.first) }
        assertEquals(normalised.size, normalised.toSet().size)
        // Well-known names Jason would look for are present.
        val names = PopularActors.all.map { it.first }.toSet()
        for (expected in listOf(
            "Tom Cruise", "Leonardo DiCaprio", "Emma Stone",
            "Ryan Gosling", "Shah Rukh Khan", "Aamir Khan",
            "Jackie Chan", "Bryan Cranston"
        )) {
            assertTrue(expected, expected in names)
        }
    }

    @Test
    fun suggestionsFilterByNormalisedSubstring() {
        assertEquals(PopularActors.all, PopularActors.suggestions(""))
        val cruise = PopularActors.suggestions("cruise")
        assertTrue(cruise.any { it.first == "Tom Cruise" })
        assertTrue(PopularActors.suggestions("zzzzqq").isEmpty())
    }

    private fun movie(id: Int, description: String, year: Int = 2020) = Movie(
        id = id, type = "movie", title = "M$id", description = description,
        year = year, imdb = 8.0, rating = 4.0, duration = "1h 40m",
        image = "", cover = "",
        genres = listOf(Genre(10, "درام")), sources = emptyList(),
        country = listOf(Country(1, "آمریکا", ""))
    )

    private fun poster(id: Int, description: String, type: String = "movie") = Poster(
        id = id, title = "P$id", type = type, description = description,
        year = 2020, imdb = 8.0, rating = 4.0, duration = "1h 40m",
        image = "", cover = "",
        genres = listOf(Genre(10, "درام")), sources = emptyList(),
        country = listOf(Country(1, "آمریکا", ""))
    )

    @Test
    fun actorFilterAndCombinesWithOtherFilters() {
        val filters = ExploreFilters(actors = setOf("Tom Cruise"), yearFrom = 2010)
        assertTrue(filters.hasActiveFilters)
        assertTrue(filters.matchesMovie(movie(1, cruiseDesc, year = 2022)))
        // Right actor, wrong year: AND excludes it.
        assertFalse(filters.matchesMovie(movie(2, cruiseDesc, year = 1986)))
        // Right year, wrong actor: AND excludes it.
        assertFalse(filters.matchesMovie(movie(3, stoneDesc, year = 2022)))
    }

    @Test
    fun actorFilterAppliesToSearchResults() {
        val filters = ExploreFilters(actors = setOf("Emma Stone"))
        val results = filters.applyToSearchResults(
            listOf(poster(1, cruiseDesc), poster(2, stoneDesc))
        )
        assertEquals(listOf(2), results.map { it.id })
    }

    @Test
    fun actorFilterAppliesToSeriesPosters() {
        val filters = ExploreFilters(actors = setOf("Bryan Cranston"))
        val desc = "ستارگان : Bryan Cranston , Aaron Paul\n\nوضعیت سریال: پایان پخش"
        assertTrue(filters.matchesPoster(poster(1, desc, type = "serie")))
        assertFalse(filters.matchesPoster(poster(2, stoneDesc, type = "serie")))
    }

    @Test
    fun clearAllResetsActors() {
        // Clear-all is ExploreFilters() everywhere in the UI.
        assertTrue(ExploreFilters().actors.isEmpty())
        assertFalse(ExploreFilters().hasActiveFilters)
    }
}
