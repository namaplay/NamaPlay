package com.namaplay.app.utils

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.PlaybackMetadataHint
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.consolidatePlaybackHistory
import com.namaplay.app.data.model.toMovieStub
import com.namaplay.app.data.model.toSeriesStub
import com.namaplay.app.notifications.FollowedSeries
import com.namaplay.app.notifications.FollowedSeriesStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Existing Continue Watching records saved before year
 * capture decode year = 0; the year beside the country must
 * heal from a sibling record, a bookmark, a followed series
 * or a catalogue hint — without replay, and without moving
 * the record's position or timestamp.
 */
class ContinueWatchingYearBackfillTest {

    private val usa = Country(1, "United States", "")

    private fun record(
        type: String = "series",
        contentId: Int = 7,
        episodeId: Int? = 1,
        year: Int = 0,
        countries: List<Country> = listOf(usa),
        faTitle: String? = null,
        positionMs: Long = 60_000L,
        updatedAt: Long = 1_000L
    ): PlaybackRecord = PlaybackRecord(
        type = type,
        contentId = contentId,
        title = "Breaking Bad",
        faTitle = faTitle,
        image = "poster",
        url = "https://x/ep.mkv",
        quality = "720",
        sourceType = "mkv",
        seasonId = if (type == "series") 1 else null,
        episodeId = episodeId,
        positionMs = positionMs,
        durationMs = 3_000_000L,
        updatedAt = updatedAt,
        countries = countries,
        year = year
    )

    private fun favorite(
        id: Int,
        type: String,
        year: Int,
        faTitle: String? = null
    ): FavoriteItem = FavoriteItem(
        id = id,
        type = type,
        title = "Breaking Bad",
        description = "",
        year = year,
        imdb = 9.5,
        rating = 0.0,
        duration = null,
        image = "poster",
        cover = "poster",
        genres = emptyList(),
        country = listOf(usa),
        faTitle = faTitle
    )

    @Test
    fun existingSeriesRecordHealsYearFromSiblingEpisode() {
        val records = listOf(
            record(episodeId = 2, year = 0, updatedAt = 2_000L),
            record(episodeId = 1, year = 2008, updatedAt = 1_000L)
        )
        val healed = StorageUtils.backfillPlaybackMetadata(
            records, emptyList()
        )
        assertEquals(2008, healed[0].year)
        // Healing never looks like a replay.
        assertEquals(60_000L, healed[0].positionMs)
        assertEquals(2_000L, healed[0].updatedAt)
    }

    @Test
    fun existingMovieAndSeriesRecordsHealYearFromBookmarks() {
        val records = listOf(
            record(type = "movie", contentId = 9, episodeId = null),
            record(type = "series", contentId = 7, episodeId = 1)
        )
        val favorites = listOf(
            favorite(id = 9, type = "movie", year = 2010),
            // Search-stored series bookmark type still matches.
            favorite(id = 7, type = "serie", year = 2008)
        )
        val healed = StorageUtils.backfillPlaybackFaTitles(
            records, favorites
        )
        assertEquals(2010, healed[0].year)
        assertEquals(2008, healed[1].year)
        assertEquals(listOf(usa), healed[1].countries)
    }

    @Test
    fun catalogueHintHealsYearAndCountries() {
        val records = listOf(
            record(year = 0, countries = emptyList())
        )
        val healed = StorageUtils.backfillPlaybackMetadata(
            records,
            listOf(
                PlaybackMetadataHint(
                    type = "series",
                    contentId = 7,
                    faTitle = "برکینگ بد",
                    year = 2008,
                    countries = listOf(usa)
                )
            )
        )
        assertEquals(2008, healed[0].year)
        assertEquals(listOf(usa), healed[0].countries)
        assertEquals("برکینگ بد", healed[0].faTitle)
    }

    @Test
    fun ownYearWinsAndUnknownStaysUnknown() {
        val records = listOf(
            record(contentId = 7, year = 2008),
            record(contentId = 8, year = 0, countries = emptyList())
        )
        val healed = StorageUtils.backfillPlaybackMetadata(
            records,
            listOf(
                PlaybackMetadataHint(
                    type = "series", contentId = 7, year = 1999
                )
            )
        )
        assertEquals(2008, healed[0].year)
        assertEquals(0, healed[1].year)
        assertNull(healed[1].faTitle)
    }

    @Test
    fun followedSeriesHealsYearFromBookmarkAndKeepsItsOwn() {
        val followed = listOf(
            FollowedSeries(seriesId = 7, title = "Breaking Bad"),
            FollowedSeries(
                seriesId = 8, title = "Other", year = 2011,
                countries = listOf(usa)
            )
        )
        val favorites = listOf(
            favorite(id = 7, type = "series", year = 2008),
            favorite(id = 8, type = "series", year = 1999)
        )
        val healed = FollowedSeriesStore.backfillFollowedFaTitles(
            followed, favorites
        )
        assertEquals(2008, healed[0].year)
        assertEquals(listOf(usa), healed[0].countries)
        assertEquals(2011, healed[1].year)
    }

    @Test
    fun consolidatedCardShowsSiblingYearBesideCountry() {
        val groups = consolidatePlaybackHistory(
            listOf(
                record(
                    episodeId = 2, year = 0, updatedAt = 2_000L
                ),
                record(
                    episodeId = 1, year = 2008, updatedAt = 1_000L
                )
            )
        )
        assertEquals(1, groups.size)
        assertEquals(2008, groups[0].representative.year)
        assertEquals(listOf(usa), groups[0].representative.countries)
    }

    @Test
    fun detailsStubKeepsKnownYear() {
        assertEquals(
            2008, record(year = 2008).toSeriesStub().year
        )
        assertEquals(
            2010,
            record(
                type = "movie", episodeId = null, year = 2010
            ).toMovieStub().year
        )
    }
}
