package com.namaplay.app.components

import com.namaplay.app.data.repository.QualitySize
import com.namaplay.app.data.repository.QualitySizePair
import com.namaplay.app.data.repository.parseDescriptionQualitySizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 58 (item 7) — copy description clean text.
 *
 * The clipboard used to receive the raw provider block (source
 * order, "1080-----720" separator runs, Latin digits). These tests
 * pin the copied text to what the details screen displays: title,
 * structured fields with headings in display order, plot under its
 * «خلاصه فیلم» / «خلاصه سریال» heading, Persian digits, no raw junk
 * and no duplicate lines — for both movie and series shapes, built
 * from the parser's structured output the same way
 * DescriptionDetailsSection builds it.
 */
class DescriptionCopyTextTest {

    /** Mirrors the section's copy-button call for a raw description. */
    private fun copyOf(
        title: String?,
        raw: String,
        plotHeading: String,
        language: String = "fa"
    ): String {
        val parsed = parseDescriptionSections(raw)
        val sizes = parseDescriptionQualitySizes(raw)
        return buildDescriptionCopyText(
            title = title,
            fields = parsed.fields,
            plot = parsed.plot,
            about = parsed.about,
            plotHeading = plotHeading,
            language = language,
            qualityPairs = sizes.pairs,
            sharedRange = sizes.sharedRange
        )
    }

    @Test
    fun movieCopyIsOrderedCleanAndLocalised() {
        // Deliberately unordered raw block, plot first, quality as a
        // separator run — the shape Jason reported as messy.
        val raw = """
            خلاصه داستان: مردی در سال 2024 به شهر برمی گردد و راز 3 ساله را کشف می کند.
            کیفیت 1080-----720-----480
            حجم: کیفیت 480 ( 500 مگابایت )
            کیفیت 720 ( 900 مگابایت )
            کیفیت 1080 ( 2 گیگابایت )
            ژانر: درام
            نام پارسی: مثال بزرگ
            نام اصلی: The Big Example
            امتیاز فیلم: 8.1/10
            سال تولید: 2024
            محصول کشور: آمریکا
            کارگردان: John Smith
            ستارگان: Jane Doe، John Roe
        """.trimIndent()
        val copied = copyOf("مثال بزرگ", raw, "خلاصه فیلم")

        // Title heads the text.
        assertTrue(copied.startsWith("مثال بزرگ\n\n"))
        // Fields in display (importance) order, not source order.
        val order = listOf(
            "نام پارسی:", "امتیاز", "سال", "محصول کشور:", "ژانر:",
            "کیفیت:", "کارگردان:", "ستارگان:", "خلاصه فیلم\n"
        ).map { copied.indexOf(it) }
        assertTrue("all headings present: $copied", order.all { it >= 0 })
        assertEquals("headings in display order", order.sorted(), order)
        // Quality pills with sizes, ascending; حجم folded, no raw run.
        val qualityLine = copied.lineSequence().first { it.startsWith("کیفیت:") }
        assertTrue(qualityLine, "۴۸۰" in qualityLine && "۵۰۰ مگابایت" in qualityLine)
        assertTrue(qualityLine, qualityLine.indexOf("۴۸۰") < qualityLine.indexOf("۷۲۰"))
        assertTrue(qualityLine, qualityLine.indexOf("۷۲۰") < qualityLine.indexOf("۱۰۸۰"))
        assertFalse("حجم folded into کیفیت", copied.lineSequence().any {
            it.startsWith("حجم:")
        })
        // No raw junk, no Latin digits anywhere in FA copy.
        assertFalse("separator run gone", "-----" in copied)
        assertFalse("Latin digits gone: $copied", copied.any { it in '0'..'9' })
        // Persian digits as displayed, plot included in full.
        assertTrue("۸.۱/۱۰" in copied)
        assertTrue("۲۰۲۴" in copied)
        assertTrue("راز ۳ ساله" in copied)
        // No duplicate lines.
        val lines = copied.lineSequence().filter { it.isNotBlank() }.toList()
        assertEquals(lines.distinct(), lines)
    }

    @Test
    fun seriesCopyUsesSeriesHeadingAndFields() {
        val raw = """
            خلاصه سریال: داستان در 5 فصل روایت می شود و هر فصل 8 قسمت دارد.
            وضعیت سریال: در حال پخش
            تعداد قسمت ها: 24 قسمت
            امتیاز سریال: 9.0/10
            نام اصلی سریال: Example Series
            نام پارسی سریال: سریال مثال
            ژانر: جنایی
        """.trimIndent()
        val copied = copyOf("سریال مثال", raw, "خلاصه سریال")

        assertTrue(copied.startsWith("سریال مثال\n\n"))
        assertTrue("خلاصه سریال\n" in copied)
        assertFalse("خلاصه فیلم" in copied)
        val order = listOf(
            "نام پارسی سریال:", "امتیاز سریال:", "تعداد قسمت ها:",
            "ژانر:", "وضعیت سریال:", "خلاصه سریال\n"
        ).map { copied.indexOf(it) }
        assertTrue("all headings present: $copied", order.all { it >= 0 })
        assertEquals("headings in display order", order.sorted(), order)
        assertTrue("۹.۰/۱۰" in copied)
        assertTrue("۲۴ قسمت" in copied)
        assertTrue("۵ فصل" in copied && "۸ قسمت" in copied)
        assertFalse("Latin digits gone: $copied", copied.any { it in '0'..'9' })
    }

    @Test
    fun builderDedupsStripsMarkupAndSkipsBlanks() {
        val copied = buildDescriptionCopyText(
            title = "  Title  ",
            fields = listOf(
                DescriptionField("نام اصلی", "Title"),
                DescriptionField("نام اصلی", "Title"),
                DescriptionField("زبان", "   "),
                DescriptionField("فرمت", "mkv<br>"),
                DescriptionField("", "یادداشت بدون برچسب 2")
            ),
            plot = "Line 1\nLine 1\n\n\n\nLine 2",
            plotHeading = "Movie summary",
            language = "en"
        )
        assertEquals(
            """
            Title

            نام اصلی: Title
            فرمت: mkv
            یادداشت بدون برچسب 2

            Movie summary
            Line 1

            Line 2
            """.trimIndent(),
            copied
        )
    }

    @Test
    fun unmatchedSizesDropVolumeLineAndProseVolumeIsNote() {
        val fields = listOf(
            DescriptionField("کیفیت", "720 1080"),
            DescriptionField("حجم", "500 + 900 مگابایت")
        )
        val withUnmatched = buildDescriptionCopyText(
            title = null, fields = fields, plot = "",
            plotHeading = "خلاصه فیلم", language = "fa"
        )
        // No حجم aggregate line: quality pills alone, sizeless
        // when no size could be attributed to them.
        assertTrue(withUnmatched, "کیفیت: ۷۲۰، ۱۰۸۰" in withUnmatched)
        assertFalse(withUnmatched, "حجم" in withUnmatched)
        assertFalse(withUnmatched, "۵۰۰" in withUnmatched)

        val proseVolume = buildDescriptionCopyText(
            title = null,
            fields = listOf(DescriptionField("حجم", "برخی فصل ها کیفیت 480 هست")),
            plot = "", plotHeading = "خلاصه سریال", language = "fa"
        )
        // No parseable size: the card shows یادداشت, copy matches.
        assertEquals("یادداشت: برخی فصل ها کیفیت ۴۸۰ هست", proseVolume)
    }

    @Test
    fun sharedRangeAndFallbackPairsRenderLikePills() {
        val copied = buildDescriptionCopyText(
            title = null,
            fields = listOf(DescriptionField("کیفیت", "720")),
            plot = "", plotHeading = "خلاصه سریال", language = "fa",
            fallbackPairs = listOf(
                QualitySizePair("720", QualitySize(900L * 1024 * 1024))
            ),
            sharedRange = QualitySize(119L * 1024 * 1024, 285L * 1024 * 1024)
        )
        assertTrue(copied, copied.startsWith("کیفیت: ۷۲۰ · ۹۰۰ مگابایت"))
        assertTrue(copied, "۱۱۹–۲۸۵ مگابایت" in copied)
    }

    @Test
    fun englishCopyKeepsLatinDigitsAndTranslatesCountry() {
        val copied = buildDescriptionCopyText(
            title = "Example",
            fields = listOf(
                DescriptionField("محصول کشور", "آمریکا"),
                DescriptionField("سال تولید", "2024")
            ),
            plot = "Set in 2024.",
            plotHeading = "Movie summary",
            language = "en"
        )
        assertTrue(copied, "2024" in copied)
        assertFalse(copied, "آمریکا" in copied)
        assertTrue(copied, "Movie summary\nSet in 2024." in copied)
    }

    @Test
    fun unparsedFallbackCopyIsCleanedNotRaw() {
        val copied = cleanUnparsedDescriptionCopyText(
            title = "مثال",
            text = """
                ----------------
                خط اول 2024
                خط اول 2024


                خط دوم<br>ادامه
                ================
            """.trimIndent(),
            language = "fa"
        )
        assertEquals("مثال\n\nخط اول ۲۰۲۴\nخط دوم ادامه", copied)
    }

    @Test
    fun copyTextCarriesNoBidiControlCharacters() {
        // Display isolates/embeddings in provider text must
        // never reach the clipboard: pasted elsewhere they
        // scramble the clean logical order.
        val copied = buildDescriptionCopyText(
            title = "\u2068مثال\u2069",
            fields = listOf(
                DescriptionField("نام اصلی", "\u202AExample\u202C")
            ),
            plot = "\u2066خلاصه\u2069 فیلم",
            plotHeading = "خلاصه فیلم",
            language = "fa"
        )
        assertFalse(copied, copied.any {
            it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069'
        })
        assertTrue(copied, copied.startsWith("مثال"))
        assertTrue(copied, "نام اصلی: Example" in copied)
        assertTrue(copied, "خلاصه فیلم\nخلاصه فیلم" in copied)
    }

    @Test
    fun emptyDescriptionCopiesTitleOnly() {
        assertEquals(
            "فقط عنوان",
            buildDescriptionCopyText(
                title = "فقط عنوان", fields = emptyList(), plot = " ",
                plotHeading = "خلاصه فیلم", language = "fa"
            )
        )
        assertEquals("", cleanUnparsedDescriptionCopyText(null, "  ", "fa"))
    }
}
