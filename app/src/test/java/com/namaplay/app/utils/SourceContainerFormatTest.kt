package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Link rows name quality/type, the real container format
 * and size — never a redundant «پیوند ۱» / "Link 1", and
 * episode rows never a redundant «پیوند مستقیم» /
 * "Direct link". The format comes only from evidence
 * (URL extension, else the API type), never invented.
 */
class SourceContainerFormatTest {

    private fun source(
        quality: String = "720",
        type: String = "Unknown",
        url: String
    ) = Source(id = 1, quality = quality, type = type, url = url)

    @Test
    fun formatComesFromUrlExtension() {
        assertEquals(
            "MKV",
            sourceContainerFormat(
                source(url = "https://cdn.example/movie.720.mkv")
            )
        )
        assertEquals(
            "MP4",
            sourceContainerFormat(
                source(url = "https://cdn.example/teaser.MP4?token=abc")
            )
        )
        assertEquals(
            "M3U8",
            sourceContainerFormat(
                source(url = "https://cdn.example/live/index.m3u8#frag")
            )
        )
    }

    @Test
    fun queryAndFragmentNeverNameTheFormat() {
        // A token that looks like a file in the query says
        // nothing about the actual file.
        assertNull(
            sourceContainerFormat(
                source(url = "https://cdn.example/download?file=movie.mkv")
            )
        )
        assertNull(
            sourceContainerFormat(
                source(url = "https://cdn.example/watch#movie.mp4")
            )
        )
    }

    @Test
    fun unknownExtensionYieldsNoFormat() {
        assertNull(
            sourceContainerFormat(
                source(url = "https://cdn.example/movie.php?id=7")
            )
        )
        assertNull(
            sourceContainerFormat(
                source(url = "https://cdn.example/movie")
            )
        )
        assertNull(sourceContainerFormat(source(url = "")))
    }

    @Test
    fun urlWinsOverContradictingType() {
        // Sampled sources carry a generic type that
        // contradicts the actual file.
        assertEquals(
            "MKV",
            sourceContainerFormat(
                source(
                    type = "mp4",
                    url = "https://cdn.example/episode.mkv"
                )
            )
        )
    }

    @Test
    fun typeIsTheFallbackWhenUrlNamesNoContainer() {
        assertEquals(
            "MKV",
            sourceContainerFormat(
                source(
                    type = "mkv",
                    url = "https://cdn.example/download?id=7"
                )
            )
        )
        assertEquals(
            "MKV",
            sourceContainerFormat(
                source(
                    type = "video/x-matroska",
                    url = "https://cdn.example/download?id=7"
                )
            )
        )
        assertNull(
            sourceContainerFormat(
                source(
                    type = "Unknown",
                    url = "https://cdn.example/download?id=7"
                )
            )
        )
        assertNull(
            sourceContainerFormat(
                source(
                    type = "movie",
                    url = "https://cdn.example/download?id=7"
                )
            )
        )
    }

    @Test
    fun formatAppendsBesideQualityWithPersianDigits() {
        val mp4 = source(url = "https://cdn.example/teaser.mp4")
        assertEquals(
            "\u2068تیزر · ۷۲۰\u2069 · \u2068MP۴\u2069",
            appendSourceFormat("تیزر · ۷۲۰", mp4, "fa")
        )
        assertEquals(
            "\u2068Teaser · 720\u2069 · \u2068MP4\u2069",
            appendSourceFormat("Teaser · 720", mp4, "en")
        )
        val mkv = source(url = "https://cdn.example/movie.mkv")
        assertEquals(
            "\u2068۱۰۸۰ زیرنویس\u2069 · \u2068MKV\u2069",
            appendSourceFormat("۱۰۸۰ زیرنویس", mkv, "fa")
        )
    }

    @Test
    fun unlabelledLinkNamesJustItsFormat() {
        val mkv = source(quality = "", url = "https://cdn.example/m.mkv")
        assertEquals("\u2068MKV\u2069", appendSourceFormat("", mkv, "fa"))
        assertEquals("\u2068MKV\u2069", appendSourceFormat("", mkv, "en"))
    }

    @Test
    fun formatIsNeverDuplicatedOrInvented() {
        val mkv = source(url = "https://cdn.example/movie.mkv")
        assertEquals(
            "\u2068720 MKV\u2069",
            appendSourceFormat("720 MKV", mkv, "en")
        )
        val unknown = source(url = "https://cdn.example/download?id=7")
        assertEquals(
            "720",
            appendSourceFormat("720", unknown, "en")
        )
        assertEquals("", appendSourceFormat("", unknown, "en"))
    }

    @Test
    fun sharedFormatNeedsEveryLinkToAgree() {
        val mkvA = source(url = "https://cdn.example/a.mkv")
        val mkvB = source(url = "https://cdn.example/b.mkv")
        val mp4 = source(url = "https://cdn.example/c.mp4")
        val unknown = source(url = "https://cdn.example/download?id=7")
        assertEquals("MKV", sharedSourceFormat(listOf(mkvA, mkvB)))
        assertNull(sharedSourceFormat(listOf(mkvA, mp4)))
        // A link whose format is unknown does not veto the
        // format every known link agrees on; only a real
        // disagreement (above) or no known format at all
        // yields nothing.
        assertEquals(
            "MKV", sharedSourceFormat(listOf(mkvA, unknown))
        )
        assertNull(sharedSourceFormat(listOf(unknown)))
        assertNull(sharedSourceFormat(emptyList()))
    }

    // ---- census: no redundant link wording on any row ----

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    private fun strings(localeDir: String): String {
        val candidates = listOf(
            File("src/main/res/$localeDir/strings.xml"),
            File("app/src/main/res/$localeDir/strings.xml")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun linkRowsCarryNoRedundantLinkNumberOrDirectLink() {
        val surfaces = listOf(
            "screens/MovieLinksSection.kt",
            "screens/SeriesEpisodeSection.kt",
            "screens/SingleMovieScreen.kt",
            "screens/SingleSeriesScreen.kt",
            "components/DownloadOptionsDialog.kt"
        )
        for (surface in surfaces) {
            val text = mainSource(surface)
            for (removed in listOf(
                "media_link_number",
                "media_source_option",
                "media_link_without_quality",
                "movie_direct_link_number",
                "episode_direct_link"
            )) {
                assertFalse("$surface still uses $removed",
                    text.contains(removed))
            }
        }
        for (locale in listOf("values", "values-fa")) {
            val text = strings(locale)
            for (removed in listOf(
                "media_link_number",
                "media_source_option",
                "media_link_without_quality",
                "movie_direct_link_number",
                "episode_direct_link"
            )) {
                assertFalse("$locale still defines $removed",
                    text.contains("name=\"$removed\""))
            }
        }
    }

    @Test
    fun episodeRowShowsPosterThumbnailWithActionOverlay() {
        val row = mainSource("screens/SeriesEpisodeSection.kt")
        assertTrue(row.contains("EpisodePosterThumbnail"))
        assertTrue(row.contains("ContentScale.Crop"))
        assertTrue(row.contains("posterUrl"))
        // The series poster is threaded through the sheet.
        val sheet = mainSource("screens/MediaLinksSheet.kt")
        assertTrue(sheet.contains("posterUrl = series.image"))
    }
}
