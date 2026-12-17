package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 59 item 10: director filter mirrors the actor filter —
 * union within the set, AND with actors, Clear-all (empty
 * ExploreFilters) resets it, director-line parsing for the
 * popular-list harvest / Similar Titles.
 */
class DirectorFilterRound59Test {

    private val desc =
        "نام فیلم: Example\nکارگردان: Jane Director, John Maker\n" +
            "ستارگان: Ann Actor, Bob Actor\nزبان: انگلیسی"

    @Test
    fun `empty director set matches everything`() {
        assertTrue(matchesDirectors(desc, emptySet()))
        assertTrue(matchesDirectors(null, emptySet()))
    }

    @Test
    fun `union within directors, normalised substring`() {
        assertTrue(matchesDirectors(desc, setOf("jane director")))
        assertTrue(matchesDirectors(desc, setOf("Nobody Here", "John Maker")))
        assertFalse(matchesDirectors(desc, setOf("Nobody Here")))
        assertFalse(matchesDirectors(null, setOf("Jane Director")))
        assertFalse(matchesDirectors("", setOf("Jane Director")))
    }

    @Test
    fun `directors AND with actors in ExploreFilters`() {
        val movie = Movie(
            id = 1, type = "movie", title = "Example", description = desc,
            year = 2020, imdb = 7.0, rating = 0.0, duration = null,
            image = "", cover = "", genres = emptyList(),
            sources = emptyList(), country = emptyList()
        )
        assertTrue(
            ExploreFilters(
                actors = setOf("Ann Actor"), directors = setOf("Jane Director")
            ).matchesMovie(movie)
        )
        assertFalse(
            ExploreFilters(
                actors = setOf("Ann Actor"), directors = setOf("Other Director")
            ).matchesMovie(movie)
        )
        assertFalse(
            ExploreFilters(
                actors = setOf("Other Actor"), directors = setOf("Jane Director")
            ).matchesMovie(movie)
        )
        // Director-only and actor-only still work alone.
        assertTrue(ExploreFilters(directors = setOf("John Maker")).matchesMovie(movie))
        assertTrue(ExploreFilters(actors = setOf("Bob Actor")).matchesMovie(movie))
    }

    @Test
    fun `clear all resets directors`() {
        val active = ExploreFilters(directors = setOf("Jane Director"))
        assertTrue(active.hasActiveFilters)
        assertFalse(ExploreFilters().hasActiveFilters)
        assertTrue(ExploreFilters().directors.isEmpty())
    }

    @Test
    fun `parseDirectorNames reads director lines only`() {
        assertEquals(
            listOf("Jane Director", "John Maker"),
            parseDirectorNames(desc)
        )
        assertEquals(
            listOf("Solo Maker"),
            parseDirectorNames("به کارگردانی: Solo Maker\nبازیگران: Ann Actor")
        )
        // Mixed-role labels are skipped; cast lines are not directors.
        assertEquals(
            emptyList<String>(),
            parseDirectorNames("نویسنده و کارگردان: Mixed Role\nستارگان: Ann Actor")
        )
        assertEquals(emptyList<String>(), parseDirectorNames(null))
        assertEquals(emptyList<String>(), parseDirectorNames(""))
    }

    @Test
    fun `popular directors are verified, sorted, searchable`() {
        val all = PopularDirectors.all
        assertTrue("popular directors list must not be empty", all.isNotEmpty())
        assertTrue(all.all { it.second > 0 })
        assertEquals(all.sortedByDescending { it.second }, all)
        assertEquals(all, PopularDirectors.suggestions(""))
        val first = all.first().first
        assertTrue(
            PopularDirectors.suggestions(first.take(4))
                .any { it.first == first }
        )
    }
}
