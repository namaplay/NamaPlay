package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 40 — Explore series status filter: the pill existed in
 * Search (and in the "More filters" sheet) but not in the Explore
 * filter row on phone. The pill itself is UI wiring; this test
 * pins the filtering behaviour it drives, reusing the existing
 * [ExploreFilters.matchesSeries] / [matchesPoster] path (no second
 * implementation): status alone, and combined with year + genre.
 */
class ExploreStatusFilterRound40Test {

    private fun series(
        id: Int,
        statusLine: String?,
        year: Int = 2026,
        genreIds: List<Int> = listOf(10)
    ) = Series(
        id = id,
        type = "serie",
        title = "S$id",
        description = listOfNotNull(
            "نام اصلی سریال: S$id",
            statusLine,
            "زبان: انگلیسی"
        ).joinToString("\n\n"),
        year = year,
        imdb = 8.0,
        rating = 4.0,
        duration = "1 فصل",
        image = "",
        cover = "",
        genres = genreIds.map { Genre(it, "G$it") },
        country = listOf(Country(1, "آمریکا", ""))
    )

    private fun poster(id: Int, statusLine: String?, year: Int = 2026) = Poster(
        id = id,
        title = "S$id",
        type = "serie",
        description = listOfNotNull(
            "نام اصلی سریال: S$id",
            statusLine,
            "زبان: انگلیسی"
        ).joinToString("\n\n"),
        year = year,
        imdb = 8.0,
        rating = 4.0,
        duration = "1 فصل",
        image = "",
        cover = "",
        genres = listOf(Genre(10, "درام")),
        sources = emptyList(),
        country = listOf(Country(1, "آمریکا", ""))
    )

    private fun moviePoster(id: Int) = Poster(
        id = id,
        title = "M$id",
        type = "movie",
        description = "نام اصلی: M$id\n\nزبان: انگلیسی",
        year = 2026,
        imdb = 8.0,
        rating = 4.0,
        duration = "120 دقیقه",
        image = "",
        cover = "",
        genres = listOf(Genre(10, "درام")),
        sources = emptyList(),
        country = listOf(Country(1, "آمریکا", ""))
    )

    @Test
    fun parseSeriesStatusValues() {
        assertEquals(
            SeriesStatusFilter.RENEWED,
            parseSeriesStatus("نام اصلی سریال: X\n\nوضعیت سریال: تمدید شده است")
        )
        assertEquals(
            SeriesStatusFilter.COMPLETED,
            parseSeriesStatus("وضعیت سریال: به پایان رسیده است")
        )
        assertEquals(
            SeriesStatusFilter.ONGOING,
            parseSeriesStatus("وضعیت سریال: در حال پخش")
        )
        // Round 39: تمدید wins over پایان in a compound line.
        assertEquals(
            SeriesStatusFilter.RENEWED,
            parseSeriesStatus("وضعیت سریال: پایان فصل سوم و فصل چهارم تمدید شده است")
        )
        assertEquals(
            SeriesStatusFilter.ANY,
            parseSeriesStatus("نام اصلی سریال: X\n\nزبان: انگلیسی")
        )
    }

    @Test
    fun statusAloneFiltersSeries() {
        val renewed = series(1, "وضعیت سریال: تمدید شده است")
        val completed = series(2, "وضعیت سریال: به پایان رسیده است")
        val ongoing = series(3, "وضعیت سریال: در حال پخش")
        val noStatus = series(4, null)

        val filters = ExploreFilters(seriesStatus = SeriesStatusFilter.RENEWED)
        assertTrue(filters.hasActiveFilters)
        assertTrue(filters.matchesSeries(renewed))
        assertFalse(filters.matchesSeries(completed))
        assertFalse(filters.matchesSeries(ongoing))
        assertFalse(filters.matchesSeries(noStatus))

        val any = ExploreFilters(seriesStatus = SeriesStatusFilter.ANY)
        assertTrue(any.matchesSeries(renewed))
        assertTrue(any.matchesSeries(completed))
        assertTrue(any.matchesSeries(noStatus))
    }

    @Test
    fun statusCombinedWithYearAndGenre() {
        // Two genre ids: the client-side union applies (with a
        // single id the feed is server-narrowed and matchesGenres
        // passes everything, so the combination would not be
        // exercised).
        val filters = ExploreFilters(
            seriesStatus = SeriesStatusFilter.RENEWED,
            yearFrom = 2025,
            yearTo = 2026,
            genreIds = setOf(10, 35)
        )
        // Renewed, 2026, genre 10 -> passes everything.
        assertTrue(filters.matchesSeries(series(1, "وضعیت سریال: تمدید شده است")))
        // Renewed, 2026, genre 99 (not in the union) -> out.
        assertFalse(
            filters.matchesSeries(
                series(2, "وضعیت سریال: تمدید شده است", genreIds = listOf(99))
            )
        )
        // Renewed, 2020 (outside the year range) -> out.
        assertFalse(
            filters.matchesSeries(
                series(3, "وضعیت سریال: تمدید شده است", year = 2020)
            )
        )
        // Completed, 2026, genre 10 -> out on status.
        assertFalse(filters.matchesSeries(series(4, "وضعیت سریال: به پایان رسیده است")))
        // Same combination through the poster path (the Explore
        // single-country feed uses posters, not Series objects).
        assertTrue(filters.matchesPoster(poster(1, "وضعیت سریال: تمدید شده است")))
        assertFalse(filters.matchesPoster(poster(4, "وضعیت سریال: به پایان رسیده است")))
        assertFalse(
            filters.matchesPoster(poster(3, "وضعیت سریال: تمدید شده است", year = 2020))
        )
    }

    @Test
    fun statusDoesNotApplyToMovies() {
        // A movie poster passes a RENEWED filter (status is
        // series-only); the Movies tab never shows the pill, so a
        // stale seriesStatus must not hide movies either.
        val filters = ExploreFilters(seriesStatus = SeriesStatusFilter.RENEWED)
        assertTrue(filters.matchesPoster(moviePoster(1)))
    }
}
