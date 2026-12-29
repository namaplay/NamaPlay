package com.namaplay.app.utils

import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.MediaSourceSelection
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.detailsSearchQueries
import com.namaplay.app.data.model.detailsTypeMatches
import com.namaplay.app.data.model.isDetailsStub
import com.namaplay.app.data.model.matchDetailsPoster
import com.namaplay.app.data.model.toMovieDetails
import com.namaplay.app.data.model.toMovieStub
import com.namaplay.app.data.model.toSeriesStub
import com.namaplay.app.data.repository.MediaSourceParser
import com.namaplay.app.downloads.downloadQualityLabel
import com.namaplay.app.downloads.storageUsedBytes
import com.namaplay.app.downloads.storageUsedFraction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 113, slice A — items 1–5 pure logic:
 * 1 Continue Watching details fallback, 2 literal-null quality,
 * 3 storage-card used/total maths, 4 Advanced group headings,
 * 5 mirrored player settings (shared delay format; the settings
 * themselves are the existing VideoPlayerSettings /
 * SubtitleSettings fields, already in backup).
 */
class ContinueWatchingQualityStorageHeadingsTest {

    // ---- Item 1: details fallback ----

    private fun record(type: String = "movie") = PlaybackRecord(
        type = type, contentId = 42, title = "Dune",
        faTitle = "تل‌ماسه", image = "poster.jpg",
        url = "https://example.invalid/dune.mp4",
        quality = "1080", sourceType = "mp4",
        seasonId = if (type == "series") 1 else null,
        episodeId = if (type == "series") 3 else null,
        updatedAt = 100L
    )

    private fun poster(id: Int, type: String) = Poster(
        id = id, title = "Dune", type = type, description = "desc",
        year = 2021, imdb = 8.0, rating = 4.0, duration = "155",
        image = "p.jpg", cover = "c.jpg", genres = emptyList(),
        sources = emptyList(), country = emptyList()
    )

    @Test
    fun movieStubKeepsPlayedSourceAndIdentity() {
        val stub = record().toMovieStub()
        assertEquals(42, stub.id)
        assertEquals("Dune", stub.title)
        assertEquals("تل‌ماسه", stub.faTitle)
        assertEquals(1, stub.sources.size)
        assertEquals("https://example.invalid/dune.mp4", stub.sources[0].url)
        assertTrue(stub.isDetailsStub())
    }

    @Test
    fun seriesStubIsStubAndKeepsIdentity() {
        val stub = record("series").toSeriesStub()
        assertEquals(42, stub.id)
        assertEquals("series", stub.type)
        assertTrue(stub.isDetailsStub())
    }

    @Test
    fun yearAloneDoesNotMakeAStubComplete() {
        // The backup-import Continue Watching shape: year (and
        // country) healed onto the playback record, but no
        // description/genres — still incomplete, so the details
        // screen refreshes it from the catalogue.
        val movie = Movie(
            id = 1, type = "movie", title = "X", description = "",
            year = 2020, imdb = 0.0, rating = 0.0, duration = null,
            image = "", cover = "", genres = emptyList(),
            sources = emptyList(), country = emptyList()
        )
        assertTrue(movie.isDetailsStub())
    }

    @Test
    fun catalogueMatchNeedsSameIdAndKind() {
        val posters = listOf(
            poster(42, "serie"), poster(42, "movie"), poster(7, "movie")
        )
        assertEquals("movie", matchDetailsPoster(posters, 42, "movie")?.type)
        // Catalogue "serie" is the playback "series".
        assertEquals("serie", matchDetailsPoster(posters, 42, "series")?.type)
        assertNull(matchDetailsPoster(posters, 99, "movie"))
        assertTrue(detailsTypeMatches("serie", "series"))
        assertFalse(detailsTypeMatches("movie", "series"))
    }

    @Test
    fun searchQueriesSkipBlankNullAndDuplicates() {
        assertEquals(
            listOf("Dune", "تل‌ماسه"),
            detailsSearchQueries(" Dune ", "تل‌ماسه")
        )
        assertEquals(listOf("Dune"), detailsSearchQueries("Dune", "dune"))
        assertEquals(emptyList<String>(), detailsSearchQueries("null", " "))
        assertEquals(emptyList<String>(), detailsSearchQueries(null, null))
    }

    @Test
    fun favouriteBecomesFullMovieDetails() {
        val favourite = FavoriteItem(
            id = 5, type = "movie", title = "Heat", description = "d",
            year = 1995, imdb = 8.3, rating = 4.0, duration = "170",
            image = "i", cover = "c", genres = emptyList(),
            country = emptyList(),
            sources = listOf(Source(1, "720", "mp4", "https://x.invalid")),
            faTitle = "مخمصه"
        )
        val details = favourite.toMovieDetails()
        assertEquals(1, details.sources.size)
        assertEquals("مخمصه", details.faTitle)
        // No genres on this favourite: still incomplete, so
        // opening it refreshes (and heals) it from the catalogue.
        assertTrue(details.isDetailsStub())
    }

    // ---- Item 2: literal-null quality ----

    @Test
    fun embeddedNullTokenIsStrippedFromQuality() {
        assertEquals(
            "720 (سرور سریع)",
            sanitizeSourceQuality("720 (سرور سریع) null")
        )
        assertEquals("1080 زیرنویس", sanitizeSourceQuality("1080 null زیرنویس"))
        assertEquals("", sanitizeSourceQuality("null"))
        assertEquals("", sanitizeSourceQuality("(null)"))
        // A real word containing the letters is untouched.
        assertEquals("720 Nullable", sanitizeSourceQuality("720 Nullable"))
    }

    @Test
    fun formatQualityNeverShowsNullOrUnknown() {
        assertEquals("", formatQuality("null", "en"))
        assertEquals("", formatQuality("Unknown", "en"))
        assertEquals("720", formatQuality("720 null", "en"))
        assertEquals("", formatQuality("(سرور سریع) null", "en")
            .replace("(سرور سریع)", "").trim())
    }

    @Test
    fun hasNamedQualityJudgesSanitisedLabel() {
        assertFalse(MediaSourceSelection.hasNamedQuality("null"))
        assertFalse(MediaSourceSelection.hasNamedQuality("(null)"))
        assertFalse(MediaSourceSelection.hasNamedQuality("Unknown"))
        assertTrue(MediaSourceSelection.hasNamedQuality("720 null"))
    }

    @Test
    fun parserNormalisesJsonNullQualityAndType() {
        val source = MediaSourceParser.parse(
            JSONObject(
                """{"id":1,"quality":null,"type":null,"url":"https://x.invalid"}"""
            )
        )
        assertEquals("", source.quality)
        assertEquals("Unknown", source.type)
        val embedded = MediaSourceParser.parse(
            JSONObject(
                """{"id":2,"quality":"720 (سرور سریع) null","type":"mp4","url":"u"}"""
            )
        )
        assertEquals("720 (سرور سریع)", embedded.quality)
        assertEquals(
            "720 (سرور سریع)",
            downloadQualityLabel("720 (سرور سریع) null")
        )
        assertNull(downloadQualityLabel("null"))
    }

    // ---- Item 3: storage card maths ----

    @Test
    fun storageUsedFractionClamps() {
        assertEquals(0.75f, storageUsedFraction(25L, 100L), 0.0001f)
        assertEquals(0f, storageUsedFraction(100L, 100L), 0.0001f)
        assertEquals(1f, storageUsedFraction(0L, 100L), 0.0001f)
        assertEquals(0f, storageUsedFraction(10L, 0L), 0.0001f)
        // Free above total (StatFs race) never goes negative.
        assertEquals(0f, storageUsedFraction(150L, 100L), 0.0001f)
        assertEquals(75L, storageUsedBytes(25L, 100L))
        assertEquals(0L, storageUsedBytes(150L, 100L))
        assertEquals(0L, storageUsedBytes(10L, 0L))
    }

    // ---- Item 4: Advanced headings ----

    @Test
    fun everyAdvancedCardHasAGroup() {
        SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.forEach { id ->
            assertTrue(
                "no group for $id",
                SettingsSectionOrderLogic.advancedGroupOf(id) != null
            )
        }
    }

    @Test
    fun defaultOrderHeadingsAppearOnceEach() {
        val ids = SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        val headings = ids.indices.mapNotNull { index ->
            SettingsSectionOrderLogic.advancedHeadingAt(ids, index)
        }
        assertEquals(
            SettingsSectionOrderLogic.AdvancedGroup.entries.toList(),
            headings
        )
    }

    @Test
    fun reorderedHeadingsFollowCurrentOrder() {
        // Round 115 (supersedes the round-114 dedupe, which left
        // card-display sitting under the Privacy heading): a raw
        // interleaved list heads every contiguous run, so a card
        // is never under another group's heading. The composed
        // list itself is regrouped by sanitize, where each
        // heading appears exactly once (Round115 test).
        val ids = listOf(
            "title-language", "app-lock", "card-display", "server"
        )
        val headings = ids.indices.map {
            SettingsSectionOrderLogic.advancedHeadingAt(ids, it)
        }
        assertEquals(
            listOf(
                SettingsSectionOrderLogic.AdvancedGroup.DISPLAY,
                SettingsSectionOrderLogic.AdvancedGroup.PRIVACY_SAFETY,
                SettingsSectionOrderLogic.AdvancedGroup.DISPLAY,
                SettingsSectionOrderLogic.AdvancedGroup.SERVER_DOWNLOADS
            ),
            headings
        )
        assertNull(SettingsSectionOrderLogic.advancedHeadingAt(ids, 99))
    }

    // ---- Item 5: mirrored player settings ----

    @Test
    fun subtitleDelayFormatMatchesPanel() {
        assertEquals("0", formatSubtitleDelaySeconds(0))
        assertEquals("+0.25", formatSubtitleDelaySeconds(250))
        assertEquals("-1.5", formatSubtitleDelaySeconds(-1500))
        assertEquals("+2", formatSubtitleDelaySeconds(2000))
        assertEquals("-0.75", formatSubtitleDelaySeconds(-750))
    }
}
