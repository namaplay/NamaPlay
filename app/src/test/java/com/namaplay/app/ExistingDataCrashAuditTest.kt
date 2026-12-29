package com.namaplay.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.repository.PersonPhotoRepository
import com.namaplay.app.downloads.DownloadLogic
import com.namaplay.app.downloads.DownloadStore
import com.namaplay.app.notifications.FollowedSeriesStore
import com.namaplay.app.ui.theme.defaultPrimaryColor
import com.namaplay.app.ui.theme.defaultSecondaryColor
import com.namaplay.app.ui.theme.normalizeStoredThemeColors
import com.namaplay.app.ui.theme.storedOptionalThemeColor
import com.namaplay.app.utils.JsonSalvage
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import java.io.File
import java.nio.file.Files
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Existing-data crash audit: a fresh install was fine while
 * an upgraded install crashed, so every stored value an old
 * build, a corrupt write or a hand-edited backup could have
 * left behind must degrade per-field/per-record instead of
 * throwing into startup or composition.
 */
class ExistingDataCrashAuditTest {

    // ---- Wrong-typed / unknown preference values ----

    @Test
    fun `saved language ignores wrong typed and unknown values`() {
        assertEquals("fa", LanguageUtils.resolveSavedLanguage("fa", "en"))
        assertEquals("en", LanguageUtils.resolveSavedLanguage("en", "fa"))
        // Wrong type (getString would have thrown in
        // attachBaseContext), retired code, absent: device.
        assertEquals("fa", LanguageUtils.resolveSavedLanguage(42, "fa"))
        assertEquals("fa", LanguageUtils.resolveSavedLanguage(true, "fa"))
        assertEquals("en", LanguageUtils.resolveSavedLanguage("ar", "en"))
        assertEquals("en", LanguageUtils.resolveSavedLanguage(null, "en"))
    }

    @Test
    fun `theme colours ignore wrong typed and transparent values`() {
        // Optional picks: absent/wrong-typed/transparent = no pick.
        assertNull(storedOptionalThemeColor(null))
        assertNull(storedOptionalThemeColor("pink"))
        assertNull(storedOptionalThemeColor(0))
        assertNull(storedOptionalThemeColor(true))
        assertEquals(
            Color(0xFF123456),
            storedOptionalThemeColor(Color(0xFF123456).toArgb())
        )
        assertEquals(
            Color(0xFF123456),
            storedOptionalThemeColor(Color(0xFF123456).toArgb().toLong())
        )
        // Primary/secondary: same values fall back to the
        // fresh defaults instead of an invisible UI.
        val (primary, secondary) = normalizeStoredThemeColors(0, "junk") { _, _ -> }
        assertEquals(defaultPrimaryColor, primary)
        assertEquals(defaultSecondaryColor, secondary)
        val (keptPrimary, keptSecondary) = normalizeStoredThemeColors(
            Color(0xFF838FDA).toArgb().toLong(),
            Color(0xFF4F46E5).toArgb()
        ) { _, _ -> }
        assertEquals(Color(0xFF838FDA), keptPrimary)
        assertEquals(Color(0xFF4F46E5), keptSecondary)
    }

    // ---- Legacy partial records ----

    @Test
    fun `legacy records missing or null non identity fields decode`() {
        val favorite = StorageUtils.savedJson.decodeFromString<FavoriteItem>(
            """{"id":7,"type":"movie","title":"Old","description":null,""" +
                """"year":null,"genres":null,"country":null,"sources":null}"""
        )
        assertEquals(7, favorite.id)
        assertEquals("", favorite.description)
        assertEquals(0, favorite.year)
        assertTrue(favorite.genres.isEmpty())
        assertTrue(favorite.sources.isEmpty())

        val movie = StorageUtils.savedJson.decodeFromString<Movie>(
            """{"id":8,"type":"movie","title":"Old"}"""
        )
        assertTrue(movie.sources.isEmpty())
        assertEquals("", movie.image)

        val series = StorageUtils.savedJson.decodeFromString<Series>(
            """{"id":9,"type":"series","title":"Old","cover":null}"""
        )
        assertEquals("", series.cover)

        val record = StorageUtils.savedJson.decodeFromString<PlaybackRecord>(
            """{"type":"movie","contentId":10,"title":"Old",""" +
                """"url":"https://example.com/x.mp4","image":null}"""
        )
        assertEquals("", record.image)
        assertEquals("", record.quality)
        assertEquals(0, record.year)
    }

    // ---- Duplicate identities (lazy-list keys) ----

    @Test
    fun `search history sanitize dedupes trims and caps`() {
        val stored = listOf(" Dexter ", "dexter", "", "  ", "Dark") +
            (1..30).map { "query $it" }
        val clean = StorageUtils.sanitizeSearchHistory(stored)
        assertEquals(listOf("Dexter", "Dark"), clean.take(2))
        assertEquals(20, clean.size)
        assertEquals(clean.size, clean.distinctBy { it.lowercase() }.size)
    }

    @Test
    fun `download records dedupe ids and clamp corrupt numbers`() {
        val json = """{"version":1,"items":[""" +
            """{"id":"a","title":"A","url":"https://e/a.mp4",""" +
            """"fileName":"a.mp4","status":"PAUSED","totalBytes":-99,""" +
            """"outputSizeBytes":-5,"retryAttempts":2147483647},""" +
            """{"id":"a","title":"A copy","url":"https://e/a2.mp4",""" +
            """"fileName":"a2.mp4","status":"QUEUED"}]}"""
        val records = DownloadStore.deserialize(json)
        assertEquals(1, records.size)
        assertEquals("A", records[0].title)
        assertEquals(-1L, records[0].totalBytes)
        assertEquals(0L, records[0].outputSizeBytes)
        assertEquals(1000, records[0].retryAttempts)
        // A corrupt huge attempt count saturates, never spins.
        assertEquals(
            DownloadLogic.DownloadRetryPolicy.MAX_BACKOFF_MS,
            DownloadLogic.DownloadRetryPolicy.backoffMs(Int.MAX_VALUE)
        )
    }

    @Test
    fun `followed series salvage complete records from corrupt json`() {
        val raw = """[{"seriesId":1,"title":"One","year":2001},""" +
            """{"seriesId":1,"title":"Duplicate"},""" +
            """{"seriesId":2,"title":"Two"},""" +
            """{"seriesId":3,"title":"Truncated"""
        val (followed, corrupted) =
            FollowedSeriesStore.decodeFollowedSeries(raw)
        assertTrue(corrupted)
        assertEquals(listOf(1, 2), followed.map { it.seriesId })
        assertEquals("One", followed[0].title)

        val (clean, cleanCorrupted) =
            FollowedSeriesStore.decodeFollowedSeries(
                """[{"seriesId":5,"title":"Five"}]"""
            )
        assertEquals(listOf(5), clean.map { it.seriesId })
        assertTrue(!cleanCorrupted)
        assertTrue(
            FollowedSeriesStore.decodeFollowedSeries("").first.isEmpty()
        )
    }

    // ---- Bounded reads + salvage complexity ----

    @Test
    fun `bounded store read refuses oversized files unread`() {
        val dir = Files.createTempDirectory("bounded-store").toFile()
        try {
            val small = File(dir, "small.json").apply { writeText("{}") }
            assertEquals(
                "{}",
                StorageUtils.readFileTextBounded(small, 1024L)
            )
            val big = File(dir, "big.json").apply {
                writeText("x".repeat(4096))
            }
            assertNull(StorageUtils.readFileTextBounded(big, 1024L))
            assertNull(
                StorageUtils.readFileTextBounded(
                    File(dir, "missing.json"), 1024L
                )
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `salvage keeps top level records among deep nesting`() {
        val nested = (1..200).joinToString("") { """{"n":$it,"child":""" } +
            "null" + "}".repeat(200)
        val text = """[{"id":1,"deep":$nested},{"id":2}]"""
        val objects = JsonSalvage.salvageJsonObjects(text)
        assertEquals(2, objects.size)
        assertTrue(objects[0].startsWith("""{"id":1"""))
        assertEquals("""{"id":2}""", objects[1])
    }

    // ---- Person-photo cache entries ----

    @Test
    fun `person photo cache entries are validated on load`() {
        val now = 1_000_000L
        // Stored negative answer.
        assertEquals(
            null to 500L,
            PersonPhotoRepository.validatedCacheEntry("", 500L, now)
        )
        // Trusted hosts keep serving.
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/en/thumb/a/ab/X.jpg/250px-X.jpg" to 500L,
            PersonPhotoRepository.validatedCacheEntry(
                "https://thumb.wikimedia.org/wikipedia/en/thumb/a/ab/X.jpg/250px-X.jpg",
                500L, now
            )
        )
        // Literal "null", removed-source hosts, future and
        // missing timestamps are dropped and re-resolved.
        assertNull(
            PersonPhotoRepository.validatedCacheEntry("null", 500L, now)
        )
        assertNull(
            PersonPhotoRepository.validatedCacheEntry(
                "https://m.media-amazon.com/images/x.jpg", 500L, now
            )
        )
        assertNull(
            PersonPhotoRepository.validatedCacheEntry(
                "https://static.tvmaze.com/uploads/images/medium_portrait/1/x.jpg",
                now + 1, now
            )
        )
        assertNull(
            PersonPhotoRepository.validatedCacheEntry("", 0L, now)
        )
    }
}
