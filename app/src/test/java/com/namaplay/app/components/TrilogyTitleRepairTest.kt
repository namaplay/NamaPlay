package com.namaplay.app.components

import com.namaplay.app.data.repository.parseFaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Before trilogy: Persian title inside the «فیلم:» part
 * list, synopsis glued into نام پارسی, note punctuation. */
class TrilogyTitleRepairTest {

    private val sunset = """
        نام اصلی: Before Sunset
        تاریخ انتشار: ۲۰۰۴
        فیلم: ؛ پیش از غروب ۲۰۰۴ Before Midnight؛ پیش از نیمه‌شب ۲۰۱۳؛ Before Sunrise 1995
        رتبه: رتبه ۲۳۷ از ۲۵۰ فیلم برتر
        زیرنویس و دوبله: زیرنویس چسبیده پارسی
        نکته: برای تماشای قسمت های فیلم این کلمه رو سرچ کنید (Before Midnight)؛
    """.trimIndent()

    @Test
    fun filmListEntryBecomesPersianName() {
        val fields = parseDescriptionSections(sunset).fields
        assertEquals(
            "پیش از غروب",
            fields.first { it.label == "نام پارسی" }.value
        )
        assertTrue(fields.none { it.label == "فیلم" })
        assertTrue(
            fields.any {
                it.label == "سایر عناوین" &&
                    it.value.contains("پیش از نیمه‌شب")
            }
        )
        val note = fields.first { it.label == "یادداشت" }.value
        assertTrue(note.contains("قسمت‌های"))
        assertTrue(!note.endsWith("؛"))
    }

    @Test
    fun faTitleFromFilmListMatchesOwnYear() {
        assertEquals("پیش از غروب", parseFaTitle(sunset))
        // A sequel entry alone is not this film's title.
        val sunrise = """
            نام اصلی: Before Sunrise 1995
            تاریخ انتشار: ۱۹۹۵
            فیلم: پیش از غروب ۲۰۰۴
        """.trimIndent()
        assertEquals(null, parseFaTitle(sunrise))
    }

    @Test
    fun synopsisInPersianNameIsNotATitle() {
        val description = """
            نام اصلی: Before Sunrise 1995
            نام پارسی: یک مرد و زن جوان همدیگر را در ایستگاه قطار اروپا ملاقات می کنند و بعد عاشق همدیگر میشوند و به وین سفر میکنند...
            فیلم: پیش از غروب ۲۰۰۴
        """.trimIndent()
        val fields = parseDescriptionSections(description).fields
        assertTrue(
            fields.none {
                it.label == "نام پارسی" && it.value.length > 60
            }
        )
    }

    // Real provider shape from Jason's screenshots: no year in
    // نام اصلی and no تاریخ/سال card at all.
    private val sunsetReal = """
        نام اصلی: Before Sunset
        فیلم: ؛ پیش از غروب ۲۰۰۴ Before Midnight؛ پیش از نیمه‌شب ۲۰۱۳؛ Before Sunrise 1995
        رتبه: رتبه ۲۳۷ از ۲۵۰ فیلم برتر
        جوایز: نامزد دریافت ۱ جایزه اسکار؛ برنده ۹ جایزه و نامزد ۳۰ جایزه دیگر؛ نامزد دریافت ۱ جایزه اسکار (پیش از نیمه‌شب)؛ برنده ۲۱ جایزه و نامزد ۵۹ جایزه دیگر (پیش از نیمه‌شب)
        زیرنویس و دوبله: زیرنویس چسبیده پارسی
        نکته: برای تماشای قسمت های فیلم این کلمه رو سرچ کنید؛ (Before Midnight)
    """.trimIndent()

    private val midnightReal = """
        نام اصلی: Before Midnight
        فیلم: ؛ پیش از نیمه‌شب ۲۰۱۳ Before Sunset ۲۰۰۴؛ Before Sunrise 1995
        جوایز: نامزد دریافت ۱ جایزه اسکار؛ برنده ۲۱ جایزه و نامزد ۵۹ جایزه دیگر
        زیرنویس و دوبله: زیرنویس چسبیده پارسی
        نکته: برای تماشای قسمت های قبلی فیلم این کلمه رو سرچ کنید
    """.trimIndent()

    @Test
    fun realShapeWithoutYearFieldExtractsPersianName() {
        val fields = parseDescriptionSections(sunsetReal).fields
        assertEquals(
            "پیش از غروب",
            fields.first { it.label == "نام پارسی" }.value
        )
        assertEquals("پیش از غروب", parseFaTitle(sunsetReal))
        val other = fields.first { it.label == "سایر عناوین" }.value
        assertTrue(other.contains("پیش از نیمه‌شب"))
        assertTrue(other.contains("Before Sunrise 1995"))
        assertTrue(!other.contains("پیش از غروب"))
        // Another part's tagged awards are dropped.
        val awards = fields.first { it.label == "جوایز" }.value
        assertTrue(awards.contains("برنده ۹ جایزه"))
        assertTrue(!awards.contains("۲۱ جایزه"))
        // Search-hint note harmonised to the colon shape.
        val note = fields.first { it.label == "یادداشت" }.value
        assertTrue(note.endsWith("سرچ کنید: Before Midnight"))
        assertTrue(note.contains("قسمت‌های"))
    }

    @Test
    fun midnightRealShapeExtractsPersianName() {
        val fields = parseDescriptionSections(midnightReal).fields
        assertEquals(
            "پیش از نیمه‌شب",
            fields.first { it.label == "نام پارسی" }.value
        )
        assertEquals("پیش از نیمه‌شب", parseFaTitle(midnightReal))
        val other = fields.first { it.label == "سایر عناوین" }.value
        assertTrue(other.contains("Before Sunset"))
        assertTrue(!other.contains("پیش از نیمه‌شب"))
    }

    @Test
    fun duplicatedNameAndLabelWordShowOnce() {
        // The Mentalist shape.
        val description = """
            نام اصلی: The Mentalist، The Mentalist
            نام پارسی: روانکاو
            شبکه: شبکه CBS
            زبان: انگلیسی
        """.trimIndent()
        val fields = parseDescriptionSections(description).fields
        assertEquals(
            "The Mentalist",
            fields.first { it.label == "نام اصلی" }.value
        )
        assertEquals(
            "CBS",
            fields.first { it.label == "شبکه" }.value
        )
    }

    @Test
    fun bareLatinPlotHeadBecomesOriginalName() {
        // Sherlock Gnomes shape: no نام اصلی card, the
        // English title heads the plot text.
        val description = """
            نام پارسی: شرلوک نومز
            زیرنویس و دوبله: زیرنویس چسبیده پارسی
            Sherlock Gnomes
            نومئو و ژولیت، کارآگاه افسانه‌ای یعنی شرلوک گنومز را استخدام می‌کنند تا در مورد ناپدید شدن تعدادی از باغ‌چه‌ها تحقیق کند.
        """.trimIndent()
        val parsed = parseDescriptionSections(description)
        assertEquals(
            "Sherlock Gnomes",
            parsed.fields.first { it.label == "نام اصلی" }.value
        )
        assertTrue(!parsed.plot.startsWith("Sherlock Gnomes"))
    }

    @Test
    fun summaryFieldMovesOutOfDescriptionIntoPlot() {
        val description = """
            نام اصلی: Before Sunrise 1995
            نام پارسی: یک مرد و زن جوان همدیگر را در ایستگاه قطار اروپا ملاقات می کنند و بعد عاشق همدیگر میشوند و به وین سفر میکنند...
            فیلم: پیش از غروب ۲۰۰۴
            زیرنویس و دوبله: زیرنویس چسبیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(description)
        assertTrue(
            parsed.fields.none {
                it.label.startsWith("خلاصه") ||
                    it.label.startsWith("داستان")
            }
        )
        assertTrue(parsed.plot.contains("ایستگاه قطار اروپا"))
    }

    @Test
    fun labelledSummaryFieldMovesIntoPlot() {
        val description = """
            نام اصلی: Film
            نام پارسی: فیلم
            خلاصه داستان: مردی تنها در شهری غریب به دنبال گذشته خود می گردد و رازی قدیمی را کشف می کند.
            زبان: انگلیسی
        """.trimIndent()
        val parsed = parseDescriptionSections(description)
        assertTrue(
            parsed.fields.none { it.label.startsWith("خلاصه") }
        )
        assertTrue(parsed.plot.contains("رازی قدیمی"))
    }
}
