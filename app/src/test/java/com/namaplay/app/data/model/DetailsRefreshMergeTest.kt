package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Incomplete-details refresh: a backup-restored Continue
 * Watching / bookmark / download record carries only identity
 * (title, year, country, played/downloaded link), so opening
 * its details must recognise it as incomplete, merge the full
 * catalogue record in without losing the local link or state,
 * and heal the bookmark in place. Offline, the stub stays.
 */
class DetailsRefreshMergeTest {

    private val playedUrl = "https://example.invalid/after-silence.mkv"

    private fun playbackStub() = PlaybackRecord(
        type = "movie", contentId = 77, title = "After Silence",
        faTitle = "پس از سکوت", image = "poster.jpg",
        url = playedUrl, quality = "720", sourceType = "mkv",
        positionMs = 600_000L, durationMs = 5_400_000L,
        updatedAt = 100L,
        countries = listOf(Country(1, "Iran", "")),
        year = 2024
    ).toMovieStub()

    private fun catalogueMovie() = Movie(
        id = 77, type = "movie", title = "After Silence",
        description = "خلاصه: داستان فیلم\nستارگان: A, B\nژانر: درام",
        year = 2024, imdb = 7.5, rating = 4.0, duration = "90",
        image = "poster.jpg", cover = "cover.jpg",
        genres = listOf(Genre(3, "Drama")),
        sources = listOf(
            Source(1, "1080", "mp4", "https://example.invalid/1080.mp4")
        ),
        country = listOf(Country(1, "Iran", "")),
        faTitle = "پس از سکوت"
    )

    @Test
    fun continueWatchingStubWithYearIsIncomplete() {
        val stub = playbackStub()
        assertEquals(2024, stub.year)
        assertTrue(stub.country.isNotEmpty())
        assertEquals(listOf(playedUrl), stub.sources.map { it.url })
        // Year/country/link present, summary/genres/cast missing:
        // this is exactly the page Jason saw, and it must refresh.
        assertTrue(stub.isDetailsStub())
    }

    @Test
    fun catalogueMergeCompletesStubAndKeepsPlayedLink() {
        val merged = playbackStub().mergedWithDetails(catalogueMovie())
        assertFalse(merged.isDetailsStub())
        assertTrue(merged.description.contains("خلاصه"))
        assertEquals(listOf("Drama"), merged.genres.map { it.title })
        // Catalogue links first, the played mkv link kept after.
        assertEquals(
            listOf("https://example.invalid/1080.mp4", playedUrl),
            merged.sources.map { it.url }
        )
        assertEquals("پس از سکوت", merged.faTitle)
    }

    @Test
    fun poorerCatalogueRecordNeverErasesLocalDetails() {
        val local = catalogueMovie()
        val poor = Movie(
            id = 77, type = "movie", title = "After Silence",
            sources = listOf(Source(2, "480", "mp4", playedUrl))
        )
        val merged = local.mergedWithDetails(poor)
        assertEquals(local.description, merged.description)
        assertEquals(local.genres, merged.genres)
        assertEquals(2024, merged.year)
        assertEquals("پس از سکوت", merged.faTitle)
        assertEquals(2, merged.sources.size)
    }

    @Test
    fun differentIdNeverMerges() {
        val stub = playbackStub()
        val other = catalogueMovie().copy(id = 78)
        assertEquals(stub, stub.mergedWithDetails(other))
        val series = downloadSeriesStub(9, "S", null, "p.jpg")
        assertEquals(
            series,
            series.mergedWithDetails(series.copy(id = 10, year = 2020))
        )
    }

    @Test
    fun knownSizeFillsMissingCatalogueSize() {
        val local = playbackStub().copy(
            sources = listOf(
                Source(0, "720", "mkv", playedUrl, size = 123L)
            )
        )
        val catalogue = catalogueMovie().copy(
            sources = listOf(Source(1, "720", "mkv", playedUrl))
        )
        val merged = local.mergedWithDetails(catalogue)
        assertEquals(1, merged.sources.size)
        assertEquals(123L, merged.sources[0].size)
    }

    @Test
    fun seriesStubWithYearIsIncompleteAndMergeCompletesIt() {
        val stub = PlaybackRecord(
            type = "series", contentId = 5, title = "Show",
            url = "https://example.invalid/ep.mkv",
            seasonId = 1, episodeId = 2, year = 2023,
            countries = listOf(Country(2, "USA", ""))
        ).toSeriesStub()
        assertTrue(stub.isDetailsStub())
        val merged = stub.mergedWithDetails(
            Series(
                id = 5, type = "serie", title = "Show",
                description = "خلاصهٔ سریال", year = 2023,
                genres = listOf(Genre(1, "Crime")),
                country = listOf(Country(2, "USA", ""))
            )
        )
        assertFalse(merged.isDetailsStub())
        assertEquals("خلاصهٔ سریال", merged.description)
    }

    @Test
    fun movieWithoutSourcesIsIncomplete() {
        val noSources = catalogueMovie().copy(sources = emptyList())
        assertTrue(noSources.isDetailsStub())
        assertFalse(catalogueMovie().isDetailsStub())
    }

    @Test
    fun localCandidatesMergeRichestFirst() {
        // Cached stub + full bookmark on the same device: the
        // merged local record is already complete, so no
        // catalogue search is needed (and offline still works).
        val bookmark = FavoriteItem(
            id = 77, type = "movie", title = "After Silence",
            description = catalogueMovie().description,
            year = 2024, genres = catalogueMovie().genres,
            sources = catalogueMovie().sources
        ).toMovieDetails()
        val candidates = listOf(playbackStub(), bookmark)
        val merged = candidates.asReversed()
            .reduce { acc, next -> acc.mergedWithDetails(next) }
        assertFalse(merged.isDetailsStub())
        assertTrue(merged.sources.any { it.url == playedUrl })
    }

    @Test
    fun bookmarkHealingPreservesOrderPinAndDates() {
        val stubBookmark = FavoriteItem(
            id = 77, type = "movie", title = "After Silence",
            year = 2024, addedAt = 111L, pinnedAt = 222L
        )
        val other = FavoriteItem(
            id = 1, type = "series", title = "Other", addedAt = 333L
        )
        val favorites = listOf(other, stubBookmark)
        val healed = healFavoriteDetails(
            favorites,
            stubBookmark.healedWithDetails(catalogueMovie())
        )
        assertEquals(listOf(1, 77), healed.map { it.id })
        assertEquals(111L, healed[1].addedAt)
        assertEquals(222L, healed[1].pinnedAt)
        assertEquals(catalogueMovie().description, healed[1].description)
        assertEquals(catalogueMovie().genres, healed[1].genres)
        assertTrue(healed[1].sources.isNotEmpty())
    }

    @Test
    fun seriesBookmarkHealingKeepsSerieSpelling() {
        val bookmark = FavoriteItem(
            id = 5, type = "serie", title = "Show",
            addedAt = 10L, pinnedAt = 20L,
            sources = listOf(Source(1, "720", "mkv", playedUrl))
        )
        val healed = bookmark.healedWithDetails(
            Series(
                id = 5, type = "series", title = "Show",
                description = "خلاصه", year = 2023,
                genres = listOf(Genre(1, "Crime"))
            )
        )
        assertEquals("serie", healed.type)
        assertEquals(10L, healed.addedAt)
        assertEquals(20L, healed.pinnedAt)
        assertEquals("خلاصه", healed.description)
        // Bookmark sources are never dropped by a series heal.
        assertEquals(listOf(playedUrl), healed.sources.map { it.url })
    }

    @Test
    fun healingUnknownBookmarkChangesNothing() {
        val favorites = listOf(
            FavoriteItem(id = 1, type = "movie", title = "Other")
        )
        val healed = healFavoriteDetails(
            favorites,
            FavoriteItem(id = 99, type = "movie", title = "Nope")
        )
        assertSame(favorites, healed)
    }

    @Test
    fun downloadStubsCarryIdentityAndLink() {
        val movie = downloadMovieStub(
            contentId = 77, title = "After Silence",
            faTitle = "پس از سکوت", image = "poster.jpg",
            url = playedUrl, quality = "720", sourceType = "mkv"
        )
        assertEquals(77, movie.id)
        assertEquals(listOf(playedUrl), movie.sources.map { it.url })
        assertTrue(movie.isDetailsStub())
        assertEquals(
            listOf("After Silence", "پس از سکوت"),
            detailsSearchQueries(movie.title, movie.faTitle)
        )

        val series = downloadSeriesStub(5, "Show", null, "p.jpg")
        assertEquals("series", series.type)
        assertTrue(series.isDetailsStub())
    }
}
