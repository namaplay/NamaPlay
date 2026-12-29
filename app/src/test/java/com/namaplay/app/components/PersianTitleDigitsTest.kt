package com.namaplay.app.components

import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.localizeDurationDisplay
import com.namaplay.app.utils.localizeTitleDigits
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Persian-digit census for titles and durations.
 *
 * Jason's details screenshots showed Persian header titles with
 * Latin digits («شب خشونت آمیز 2», «حافظه 2000», «شکار 2012»)
 * while the نام پارسی row below already read «شکار ۲۰۱۲», and a
 * mixed duration («1h ۵۰m»). The fix is at the shared paths:
 * [TitleLanguage.displayTitle] (cards, list rows, details,
 * search, bookmarks, history, carousel, player, dialogs,
 * notifications) localises a Persian-script title's digits and
 * leaves a Latin original untouched; [formatDurationText] spells
 * «ساعت»/«دقیقه» in FA. Storage, clipboard, search matching,
 * URLs, filenames and IDs keep the raw text.
 */
class PersianTitleDigitsTest {

    // ---- displayTitle: the screenshot examples ----

    @Test
    fun persianTitlesRenderPersianDigits() {
        assertEquals(
            "شب خشونت آمیز ۲",
            TitleLanguage.displayTitle(true, "Violent Night 2", "شب خشونت آمیز 2")
        )
        assertEquals(
            "حافظه ۲۰۰۰",
            TitleLanguage.displayTitle(true, "Memory 2000", "حافظه 2000")
        )
        assertEquals(
            "شکار ۲۰۱۲",
            TitleLanguage.displayTitle(true, "The Hunt", "شکار 2012")
        )
        // Already-Persian digits pass through unchanged.
        assertEquals(
            "شکار ۲۰۱۲",
            TitleLanguage.displayTitle(true, "The Hunt", "شکار ۲۰۱۲")
        )
        // A Persian original title (no نام پارسی line) localises too,
        // whichever way the Persian-titles toggle sits.
        assertEquals(
            "گشت ارشاد ۲",
            TitleLanguage.displayTitle(true, "گشت ارشاد 2", null)
        )
        assertEquals(
            "گشت ارشاد ۲",
            TitleLanguage.displayTitle(false, "گشت ارشاد 2", "نام دیگر 3")
        )
    }

    @Test
    fun englishTitlesStayOriginal() {
        // Chosen original, no-Persian fallback, and toggle-off all
        // keep the provider's Latin digits exactly.
        assertEquals(
            "1917",
            TitleLanguage.displayTitle(false, "1917", "۱۹۱۷")
        )
        assertEquals(
            "1917",
            TitleLanguage.displayTitle(true, "1917", null)
        )
        assertEquals(
            "Se7en",
            TitleLanguage.displayTitle(true, "Se7en", "null")
        )
        assertEquals(
            "F1",
            TitleLanguage.displayTitle(true, "F1", null)
        )
    }

    @Test
    fun rawTitlePreservesProviderTextForStorageAndClipboard() {
        assertEquals(
            "شکار 2012",
            TitleLanguage.rawTitle(true, "The Hunt", "شکار 2012")
        )
        assertEquals(
            "1917",
            TitleLanguage.rawTitle(false, "1917", "۱۹۱۷")
        )
    }

    // ---- localizeTitleDigits: names, queries, protected runs ----

    @Test
    fun titleDigitsHelperRules() {
        // Persian-script name/query in FA localises; in EN it is
        // left as written.
        assertEquals("شکار ۲۰۱۲", "شکار 2012".localizeTitleDigits("fa"))
        assertEquals("شکار 2012", "شکار 2012".localizeTitleDigits("en"))
        // Latin names/queries stay original in FA.
        assertEquals("1917", "1917".localizeTitleDigits("fa"))
        assertEquals(
            "Agent 47", "Agent 47".localizeTitleDigits("fa")
        )
        // URLs, filenames and opaque IDs inside a Persian title
        // keep their Latin digits; prose digits around them do not.
        assertEquals(
            "فیلم ۲ example.com/movie2.mp4 tt1234567",
            "فیلم 2 example.com/movie2.mp4 tt1234567"
                .localizeTitleDigits("fa")
        )
    }

    // ---- duration: ساعت/دقیقه in FA, clean h/m in EN ----

    @Test
    fun durationUnitsArePersianInFa() {
        assertEquals("۱ ساعت و ۵۰ دقیقه", formatDurationText("1h 50m", "fa"))
        assertEquals("۱ ساعت", formatDurationText("1h", "fa"))
        assertEquals("۴۵ دقیقه", formatDurationText("45m", "fa"))
        // Raw catalogue shapes normalise to the same rendering.
        assertEquals("۱ ساعت و ۵۰ دقیقه", formatDurationText("110 min", "fa"))
        assertEquals("۱ ساعت و ۵۰ دقیقه", formatDurationText("110", "fa"))
        assertEquals(
            "۱ ساعت و ۵۰ دقیقه",
            formatDurationText("۱ ساعت و ۵۰ دقیقه", "fa")
        )
        // A half-localised stored value never stays mixed.
        assertEquals("۱ ساعت و ۵۰ دقیقه", formatDurationText("1h ۵۰m", "fa"))
        // Hours and minutes join with «و»; a lone hour or lone
        // minutes stand alone (90 / 45 / 60 / 125 minutes).
        assertEquals("۱ ساعت و ۳۰ دقیقه", formatDurationText("90", "fa"))
        assertEquals("۴۵ دقیقه", formatDurationText("45", "fa"))
        assertEquals("۱ ساعت", formatDurationText("60", "fa"))
        assertEquals("۲ ساعت و ۵ دقیقه", formatDurationText("125", "fa"))
        // Zero keeps its established rendering.
        assertEquals("۰ دقیقه", formatDurationText("0", "fa"))
        assertEquals("۰ دقیقه", formatDurationText("0m", "fa"))
        // Season counts are not runtimes: digits only.
        assertEquals("۱ فصل", formatDurationText("1 فصل", "fa"))
    }

    @Test
    fun durationStaysLatinInEn() {
        assertEquals("1h 50m", formatDurationText("1h 50m", "en"))
        assertEquals("45m", formatDurationText("45m", "en"))
        // Same minute counts as the FA «و» cases, EN unchanged.
        assertEquals("1h 30m", formatDurationText("90", "en"))
        assertEquals("45m", formatDurationText("45", "en"))
        assertEquals("1h", formatDurationText("60", "en"))
        assertEquals("2h 5m", formatDurationText("125", "en"))
        assertEquals("0m", formatDurationText("0", "en"))
        // Persian digits never leak into EN.
        assertEquals("1h 50m", formatDurationText("۱h ۵۰m", "en"))
    }

    @Test
    fun descriptionDurationFieldValue() {
        assertEquals(
            "۱ ساعت و ۵۰ دقیقه", "1h 50m".localizeDurationDisplay("fa")
        )
        assertEquals(
            "۱ ساعت و ۵۰ دقیقه", "110 دقیقه".localizeDurationDisplay("fa")
        )
        assertEquals("1h 27m", "87 min".localizeDurationDisplay("en"))
        // Extra prose is kept whole, digits localised.
        assertEquals(
            "۱۱۰ دقیقه (نسخهٔ ۲)",
            "110 دقیقه (نسخهٔ 2)".localizeDurationDisplay("fa")
        )
    }

    // ---- description fields: نام پارسی vs نام اصلی, مدت زمان ----

    @Test
    fun descriptionTitleAndDurationFields() {
        assertEquals(
            "شکار ۲۰۱۲",
            localizeDescriptionFieldValue("نام پارسی", "شکار 2012", "fa")
        )
        assertEquals(
            "1917",
            localizeDescriptionFieldValue("نام اصلی", "1917", "fa")
        )
        assertEquals(
            "۱ ساعت و ۵۰ دقیقه",
            localizeDescriptionFieldValue("مدت زمان", "1h 50m", "fa")
        )
        // Non-title prose still localises every digit.
        assertEquals(
            "رتبهٔ ۸۵ از ۲۵۰",
            localizeDescriptionFieldValue("رتبه", "رتبهٔ 85 از 250", "fa")
        )
    }

    @Test
    fun descriptionCopyKeepsRawHeadingAndOriginalTitle() {
        val copied = buildDescriptionCopyText(
            title = TitleLanguage.rawTitle(true, "The Hunt", "شکار 2012"),
            fields = listOf(
                DescriptionField("نام پارسی", "شکار 2012"),
                DescriptionField("نام اصلی", "The Hunt 2012"),
                DescriptionField("مدت زمان", "1h 50m")
            ),
            plot = "",
            plotHeading = "خلاصه فیلم",
            language = "fa"
        )
        // Clipboard heading is the raw provider title; the
        // نام پارسی line matches the displayed row, نام اصلی
        // stays original, and the duration spells its units.
        assertTrue(copied.startsWith("شکار 2012"))
        assertTrue(copied.contains("نام پارسی: شکار ۲۰۱۲"))
        assertTrue(copied.contains("نام اصلی: The Hunt 2012"))
        assertTrue(copied.contains("مدت زمان: ۱ ساعت و ۵۰ دقیقه"))
    }

    // ---- census wiring: raw where it must stay raw ----

    private fun mainSource(path: String): String =
        listOf(
            File("src/main/java/com/namaplay/app/$path"),
            File("app/src/main/java/com/namaplay/app/$path")
        ).firstOrNull { it.exists() }?.readText().orEmpty()

    @Test
    fun storageAndClipboardPathsUseRawTitle() {
        val movie = mainSource("screens/SingleMovieScreen.kt")
        val series = mainSource("screens/SingleSeriesScreen.kt")
        if (movie.isEmpty() || series.isEmpty()) return
        // Download stored titles + description-copy heading +
        // header clipboard all take the raw form; the header
        // itself renders displayTitle.
        assertTrue(movie.contains("downloadTitle = TitleLanguage.rawTitle("))
        assertTrue(movie.contains("copyTitle = TitleLanguage.rawTitle("))
        assertTrue(movie.contains("rawCopyTitle"))
        assertTrue(series.contains("seriesTitle = TitleLanguage.rawTitle("))
        assertTrue(series.contains("copyTitle = TitleLanguage.rawTitle("))
        assertTrue(series.contains("rawCopyTitle"))
        assertFalse(movie.contains("downloadTitle = TitleLanguage.displayTitle("))
        assertFalse(series.contains("seriesTitle = TitleLanguage.displayTitle("))
    }

    @Test
    fun downloadsFilenameAndPathStayRaw() {
        val downloads = mainSource("screens/DownloadsScreen.kt")
        if (downloads.isEmpty()) return
        // Filename/path facts render the stored values untouched.
        assertTrue(downloads.contains("value = item.fileName,"))
        assertFalse(downloads.contains("item.fileName.localize"))
        // Group/item titles go through the title-digit helper,
        // never the blanket localisation that would rewrite a
        // Latin original.
        assertTrue(downloads.contains("localizeTitleDigits(language)"))
        assertFalse(downloads.contains("item.title.localizeDigits(language)"))
        assertFalse(downloads.contains("displayTitle.localizeDigits(language)"))
    }
}
