package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Movie link card census (play sheet, download sheet, TV
 * inline list — one MovieLinksSection): the card carries
 * quality title, format second line, and exact size at the
 * end side, in FA with Persian digits and units and in EN
 * clean. A movie card shows no duration; only the teaser
 * card stacks its own real duration under its size. No duplicate quality/size heading
 * above a single card; a heading survives only for several
 * distinct sources under one quality or as the teaser
 * divider. A separator left dangling by label stripping
 * («دانلود · 1080» -> «· 1080») never renders.
 */
class MovieLinkCardFormatTest {

    private fun source(
        quality: String = "1080 زیرنویس",
        type: String = "Unknown",
        url: String = "https://x/movie.mkv"
    ) = Source(id = 1, quality = quality, type = type, url = url)

    // ---- heading: duplicate removed, grouping kept ----

    @Test
    fun singleMovieOrFastServerCardGetsNoHeading() {
        // One film link, one fast-server link: the card says
        // it all, a heading would repeat quality and size.
        assertEquals(
            MovieLinkGroupHeading.NONE,
            movieLinkGroupHeading(
                sourceCount = 1, isTeaserGroup = false,
                hasGroupQuality = true
            )
        )
    }

    @Test
    fun severalDistinctSourcesKeepGroupHeading() {
        assertEquals(
            MovieLinkGroupHeading.GROUP,
            movieLinkGroupHeading(
                sourceCount = 2, isTeaserGroup = false,
                hasGroupQuality = true
            )
        )
        assertEquals(
            MovieLinkGroupHeading.GROUP,
            movieLinkGroupHeading(
                sourceCount = 3, isTeaserGroup = false,
                hasGroupQuality = true
            )
        )
    }

    @Test
    fun teaserKeepsItsDividerHeading() {
        assertEquals(
            MovieLinkGroupHeading.TEASER,
            movieLinkGroupHeading(
                sourceCount = 1, isTeaserGroup = true,
                hasGroupQuality = true
            )
        )
        assertEquals(
            MovieLinkGroupHeading.TEASER,
            movieLinkGroupHeading(
                sourceCount = 2, isTeaserGroup = true,
                hasGroupQuality = true
            )
        )
        assertTrue(movieLinkTeaserIsTrailer(listOf("تریلر")))
        assertTrue(movieLinkTeaserIsTrailer(listOf("Trailer 720")))
        assertFalse(movieLinkTeaserIsTrailer(listOf("تیزر")))
        assertFalse(movieLinkTeaserIsTrailer(listOf("Teaser")))
    }

    @Test
    fun directLinksNeverGetAHeading() {
        assertEquals(
            MovieLinkGroupHeading.NONE,
            movieLinkGroupHeading(
                sourceCount = 4, isTeaserGroup = false,
                hasGroupQuality = false
            )
        )
    }

    // ---- title + format second line ----

    @Test
    fun formatIsItsOwnSecondLineFaAndEn() {
        assertEquals(
            "۱۰۸۰ زیرنویس" to "MKV",
            movieLinkCardLabels("۱۰۸۰ زیرنویس", source(), "fa")
        )
        assertEquals(
            "1080 زیرنویس" to "MKV",
            movieLinkCardLabels("1080 زیرنویس", source(), "en")
        )
        // Teaser: numeric quality in the title, MP۴ under it.
        val teaser = source(
            quality = "تیزر",
            url = "https://x/teaser-720p.mp4"
        )
        assertEquals(
            "تیزر · ۷۲۰" to "MP۴",
            movieLinkCardLabels(
                formatSourceQualityLabel(teaser, "fa"), teaser, "fa"
            )
        )
        assertEquals(
            "تیزر · 720" to "MP4",
            movieLinkCardLabels(
                formatSourceQualityLabel(teaser, "en"), teaser, "en"
            )
        )
        // Fast server: same split, quality from the URL.
        val fast = source(
            quality = "(سرور سریع)",
            url = "https://x/movie.720p.mkv"
        )
        assertEquals(
            "(سرور سریع) · ۷۲۰" to "MKV",
            movieLinkCardLabels(
                formatSourceQualityLabel(fast, "fa"), fast, "fa"
            )
        )
    }

    @Test
    fun formatNeverDuplicatedOrInvented() {
        // Already named in the label: no second line.
        assertEquals(
            "720 MKV" to null,
            movieLinkCardLabels("720 MKV", source(), "en")
        )
        // Unlabelled direct link titles itself with the format.
        assertEquals(
            "MKV" to null,
            movieLinkCardLabels("", source(quality = ""), "fa")
        )
        // Unknown format: title alone, nothing invented.
        val unknown = source(url = "https://x/download?id=7")
        assertEquals(
            "۱۰۸۰ زیرنویس" to null,
            movieLinkCardLabels("۱۰۸۰ زیرنویس", unknown, "fa")
        )
        assertEquals(
            "" to null,
            movieLinkCardLabels("", unknown, "en")
        )
    }

    // ---- dangling separator ----

    @Test
    fun danglingDotBeforeQualityIsStripped() {
        assertEquals(
            "1080 زیرنویس",
            sanitizeSourceQuality("دانلود · 1080 زیرنویس")
        )
        assertEquals("720", sanitizeSourceQuality("· 720"))
        assertEquals("720", sanitizeSourceQuality("720 ·"))
        assertEquals(
            "۱۰۸۰ زیرنویس",
            formatQuality("دانلود · 1080 زیرنویس", "fa")
        )
        assertEquals(
            "\u20681080 زیرنویس\u2069 · \u2068MKV\u2069",
            appendSourceFormat("· 1080 زیرنویس", source(), "en")
        )
        assertEquals(
            "\u20681080 زیرنویس\u2069 · \u2068MKV\u2069",
            appendSourceFormat("1080 زیرنویس ·", source(), "en")
        )
    }

    // ---- size stack line ----

    @Test
    fun sizeIsPersianDigitsAndUnitsInFa() {
        assertEquals(
            "۱٫۹ گیگابایت", formatMovieLinkSizeText("1.9 GB", "fa")
        )
        // Already-localised digits from CacheUtils reshape too.
        assertEquals(
            "۱٫۹ گیگابایت", formatMovieLinkSizeText("۱.۹ GB", "fa")
        )
        assertEquals(
            "۶۲۷ مگابایت", formatMovieLinkSizeText("627 MB", "fa")
        )
        assertEquals(
            "۱۸۷–۲۱۱ مگابایت",
            formatMovieLinkSizeText("187–211 MB", "fa")
        )
        assertEquals(
            "۸۸۱ مگابایت–۱٫۲ گیگابایت",
            formatMovieLinkSizeText("881 MB–1.2 GB", "fa")
        )
        assertEquals(
            "≈۶۲۷ مگابایت", formatMovieLinkSizeText("≈627 MB", "fa")
        )
        assertEquals(
            "۵۱۲ کیلوبایت", formatMovieLinkSizeText("512 KB", "fa")
        )
        assertEquals(
            "۲ ترابایت", formatMovieLinkSizeText("2 TB", "fa")
        )
        assertEquals(
            "۸۵۰ بایت", formatMovieLinkSizeText("850 B", "fa")
        )
    }

    @Test
    fun sizeIsCleanLatinInEnAndAbsentWhenUnknown() {
        assertEquals(
            "1.9 GB", formatMovieLinkSizeText("1.9 GB", "en")
        )
        // A Persian-digit string never leaks into EN.
        assertEquals(
            "1.9 GB", formatMovieLinkSizeText("۱٫۹ GB", "en")
        )
        assertNull(formatMovieLinkSizeText(null, "fa"))
        assertNull(formatMovieLinkSizeText("  ", "en"))
    }

    @Test
    fun sizeDecimalAndGluedOrLowercaseUnitNormalise() {
        // Persian decimal separator however it arrived.
        assertEquals(
            "۳۸۲٫۷ مگابایت", formatMovieLinkSizeText("382,7 MB", "fa")
        )
        assertEquals(
            "۳۸۲٫۷ مگابایت", formatMovieLinkSizeText("382.7MB", "fa")
        )
        // A glued/lowercase Latin unit still localises in FA
        // and gains its space in EN.
        assertEquals(
            "۶۲۷ مگابایت", formatMovieLinkSizeText("627mb", "fa")
        )
        assertEquals(
            "627 MB", formatMovieLinkSizeText("627MB", "en")
        )
        assertEquals(
            "1.9 GB", formatMovieLinkSizeText("1,9 GB", "en")
        )
    }

    @Test
    fun metadataSegmentsAreBidiIsolatedInOrder() {
        // Jason's episode row: logical format · size ·
        // duration must not render «۵۶۵ MKV مگابایت …» —
        // each segment is isolated, separator outside.
        assertEquals(
            "\u2068MKV\u2069 · \u2068۵۶۵ مگابایت\u2069 · " +
                "\u2068۴۲ دقیقه\u2069",
            joinBidiMetadataSegments(
                listOf("MKV", "۵۶۵ مگابایت", "۴۲ دقیقه")
            )
        )
        assertEquals(
            "\u2068MKV\u2069 · \u2068565 MB\u2069 · " +
                "\u206842m\u2069",
            joinBidiMetadataSegments(
                listOf("MKV", "565 MB", "42m")
            )
        )
        // Blank/absent segments drop with their separator.
        assertEquals(
            "\u2068۵۶۵ مگابایت\u2069",
            joinBidiMetadataSegments(listOf(null, " ", "۵۶۵ مگابایت"))
        )
        assertEquals("", joinBidiMetadataSegments(emptyList()))
    }

    // ---- duration stack line ----

    @Test
    fun durationIsPersianDigitsAndUnitsInFa() {
        assertEquals(
            "۱ ساعت و ۳۳ دقیقه",
            formatMovieLinkDurationText("1h 33m", "fa")
        )
        assertEquals(
            "۱ ساعت", formatMovieLinkDurationText("1h", "fa")
        )
        assertEquals(
            "۴۵ دقیقه", formatMovieLinkDurationText("45m", "fa")
        )
        // A teaser's own short runtime.
        assertEquals(
            "۲ دقیقه", formatMovieLinkDurationText("2m", "fa")
        )
        // Catalogue shapes normalise to the same rendering.
        assertEquals(
            "۱ ساعت و ۳۳ دقیقه",
            formatMovieLinkDurationText("93 min", "fa")
        )
        assertEquals(
            "۱ ساعت و ۳۳ دقیقه",
            formatMovieLinkDurationText("۱ ساعت و ۳۳ دقیقه", "fa")
        )
    }

    @Test
    fun durationIsCleanLatinInEnAndAbsentWhenUnknown() {
        assertEquals(
            "1h 33m", formatMovieLinkDurationText("1h 33m", "en")
        )
        assertEquals(
            "45m", formatMovieLinkDurationText("45m", "en")
        )
        assertNull(formatMovieLinkDurationText(null, "fa"))
        assertNull(formatMovieLinkDurationText("", "en"))
        // A non-runtime fragment passes through as before.
        assertEquals(
            "۱ فصل", formatMovieLinkDurationText("1 فصل", "fa")
        )
    }

    @Test
    fun movieCardShowsNoDurationTeaserKeepsItsOwn() {
        // Movie play/download card: no duration line, in
        // either language, however the runtime is known.
        assertNull(movieLinkCardDurationText(false, "1h 33m", "fa"))
        assertNull(movieLinkCardDurationText(false, "1h 33m", "en"))
        // Teaser card: its own real duration under its size.
        assertEquals(
            "۲ دقیقه", movieLinkCardDurationText(true, "2m", "fa")
        )
        assertEquals(
            "2m", movieLinkCardDurationText(true, "2m", "en")
        )
        // Unknown teaser duration shows nothing, never invented.
        assertNull(movieLinkCardDurationText(true, null, "fa"))
        assertNull(movieLinkCardDurationText(true, "  ", "en"))
    }

    // ---- section wiring census ----

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun sectionStacksTeaserDurationUnderSizeWithTeaserProbing() {
        val section = mainSource("screens/MovieLinksSection.kt")
        // Size line renders above the duration line in the
        // end-side stack, both through the card formatters.
        assertTrue(
            section.indexOf("Text(sizeText") in
                0 until section.indexOf("Text(durationText")
        )
        assertTrue(section.contains("formatMovieLinkSizeText("))
        assertTrue(section.contains("movieLinkCardDurationText("))
        // The film's runtime never reaches the cards (play
        // sheet, download sheet and TV inline list alike);
        // the sheet plumbing carries no duration either.
        assertFalse(section.contains("movieDurationText"))
        assertFalse(
            mainSource("screens/MediaLinksSheet.kt")
                .contains("movieDurationText")
        )
        assertTrue(section.contains("horizontalAlignment = Alignment.End"))
        // No duplicate quality/size heading machinery remains.
        assertFalse(section.contains("headerSize"))
        assertFalse(section.contains("appendSourceFormat"))
        // The teaser divider and multi-source heading remain.
        assertTrue(section.contains("MovieLinkGroupHeading.TEASER"))
        assertTrue(section.contains("R.string.downloads_teaser"))
        assertTrue(section.contains("MovieLinkGroupHeading.GROUP"))
        // Teaser exact size + duration: its own duration
        // probe (unknown-format links sniffed) and the exact
        // size re-read when that probe records the total.
        assertTrue(section.contains("allowUnknownFormat = isTeaser"))
        assertTrue(section.contains("refreshKey = teaserDurationMs"))
        assertTrue(section.contains("shouldProbeExactSize(source"))
    }

    @Test
    fun selectorsEqualHeightSingleLineAndDialogsCompact() {
        // Season/quality selectors + copy button share one
        // fixed height; the label is single-line auto-fit,
        // never a two-line wrap standing taller than its twin.
        val controls = mainSource("components/MediaLinkControls.kt")
        assertTrue(controls.contains("mediaLinkControlHeight()"))
        assertTrue(controls.contains(".height(selectorHeight)"))
        assertTrue(
            controls.contains("maxLines = 1, softWrap = false")
        )
        assertTrue(controls.contains("result.hasVisualOverflow"))
        assertFalse(controls.contains("heightIn(min = 56.dp)"))
        // Play/download/external dialogs: compact title,
        // duration/size as an isolated subtitle — never one
        // headline cramming quality+format+duration+size.
        val movie = mainSource("screens/SingleMovieScreen.kt")
        val dialog = movie.substringAfter("fun SourceOptionsDialog(")
        assertTrue(dialog.contains("typography.titleLarge"))
        assertTrue(dialog.contains("joinBidiMetadataSegments("))
        assertFalse(dialog.contains("durationSuffix + sizeSuffix"))
        val series = mainSource("screens/SingleSeriesScreen.kt")
        assertTrue(series.contains("joinBidiMetadataSegments(listOf("))
        val download = mainSource(
            "components/DownloadOptionsDialog.kt"
        )
        assertTrue(download.contains("joinBidiMetadataSegments("))
        val episodes = mainSource("screens/SeriesEpisodeSection.kt")
        assertTrue(episodes.contains("joinBidiMetadataSegments("))
    }
}
