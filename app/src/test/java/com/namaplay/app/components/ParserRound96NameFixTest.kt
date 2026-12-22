package com.namaplay.app.components

import com.namaplay.app.data.repository.parseDuration
import com.namaplay.app.data.repository.parseDurationFromDescription
import com.namaplay.app.data.repository.parseFaTitle
import com.namaplay.app.data.repository.resolvedMovieDuration
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 96 — name-field pollution and duplicates:
 *  - a label phrase ("عنوان اصلی برنامه") sitting as the نام پارسی
 *    value is rejected and the real title is found instead;
 *  - a Persian name polluted with a description sentence and a
 *    Japanese tail (Berserk shape) truncates at the sentence/label/
 *    script boundary;
 *  - duplicate name fields (نام پارسی + نام پارسی سریال, نام اصلی
 *    vs نام دیگر differing only in year digits) collapse to one
 *    card, deduped normalised.
 */
class ParserRound96NameFixTest {

    private fun nameFields(description: String): List<Pair<String, String>> =
        parseDescriptionSections(description).fields
            .filter { it.label.startsWith("نام") }
            .map { it.label to it.value }

    private fun persianNameFields(description: String): List<Pair<String, String>> =
        nameFields(description).filter { it.first.startsWith("نام پارسی") }

    @Test
    fun labelPhraseValueRejectedRealTitleFound() {
        val description = """
            نام اصلی سریال: Berserk

            نام پارسی: عنوان اصلی برنامه

            نام پارسی سریال: برزرک

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(names.toString(), names.none { "عنوان اصلی برنامه" in it.second })
        assertEquals(listOf("نام پارسی سریال" to "برزرک"), persianNameFields(description))
        assertEquals("برزرک", parseFaTitle(description))
    }

    @Test
    fun labelPhraseGluedToRealTitleStrips() {
        val description = """
            نام پارسی: عنوان اصلی برنامه برزرک

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals(listOf("برزرک"), persianNameFields(description).map { it.second })
        assertEquals("برزرک", parseFaTitle(description))

        val colonForm = """
            نام پارسی:
            عنوان اصلی برنامه
            برزرک

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals("برزرک", parseFaTitle(colonForm))
        assertTrue(
            nameFields(colonForm).toString(),
            nameFields(colonForm).none { "عنوان اصلی برنامه" in it.second }
        )
    }

    @Test
    fun labelPhraseAloneIsNotATitle() {
        val description = """
            نام اصلی: Berserk

            نام پارسی: عنوان اصلی برنامه

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertTrue(persianNameFields(description).isEmpty())
        assertNull(parseFaTitle(description))
    }

    @Test
    fun berserkPollutedPersianNameTruncates() {
        val description = """
            نام اصلی سریال: Berserk

            نام پارسی: برزرک داستان گاتس، جنگجوی تنها که در دنیایی تاریک و خشن به دنبال انتقام می‌گردد. ベルセルク

            ژانر: انیمه

            زبان: ژاپنی

            خلاصه داستان: گاتس در سفری خونین به دنبال انتقام است.
        """.trimIndent()
        val parsed = parseDescriptionSections(description)
        assertEquals(listOf("برزرک"), persianNameFields(description).map { it.second })
        assertTrue(
            parsed.fields.toString(),
            parsed.fields.none { field -> field.value.any { it in '぀'..'ヿ' } }
        )
        assertTrue(parsed.plot, "داستان گاتس" in parsed.plot)
        assertEquals("برزرک", parseFaTitle(description))
    }

    @Test
    fun japaneseTailAndSentenceTerminatorTruncate() {
        val japaneseTail = """
            نام پارسی سریال: برزرک (ベルセルク)

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals(listOf("برزرک"), persianNameFields(japaneseTail).map { it.second })
        assertEquals("برزرک", parseFaTitle(japaneseTail))

        val sentence = """
            نام پارسی: برزرک. این انیمه داستان گاتس و گروه شاهین را در دنیایی تاریک روایت می‌کند.

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals(listOf("برزرک"), persianNameFields(sentence).map { it.second })
        assertEquals("برزرک", parseFaTitle(sentence))
    }

    @Test
    fun duplicatePersianNameFieldsCollapseToOne() {
        val same = """
            نام پارسی: برزرک

            نام پارسی سریال: برزرک

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals(1, persianNameFields(same).size)
        assertEquals("برزرک", persianNameFields(same).single().second)

        // Different values: still one card, both names kept.
        val different = """
            نام پارسی: برزرک

            نام پارسی سریال: جنگجوی سیاه‌پوش

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        val collapsed = persianNameFields(different)
        assertEquals(collapsed.toString(), 1, collapsed.size)
        assertTrue(collapsed.toString(), "برزرک" in collapsed.single().second)
        assertTrue(collapsed.toString(), "جنگجوی سیاه‌پوش" in collapsed.single().second)
    }

    @Test
    fun originalVsOtherNameYearOnlyDifferenceDedupes() {
        val description = """
            نام اصلی: Berserk 1997

            نام دیگر: Berserk ۲۰۱۶

            نام پارسی: برزرک

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        val names = nameFields(description)
        assertEquals(
            names.toString(),
            listOf("نام اصلی" to "Berserk 1997", "نام پارسی" to "برزرک"),
            names
        )
    }

    @Test
    fun realTitlesStartingWithLabelWordsSurvive() {
        for (title in listOf("داستان اسباب‌بازی", "ماجرای نیمروز", "نام من خان است")) {
            val description = """
                نام پارسی: $title

                ژانر: درام

                زبان: انگلیسی
            """.trimIndent()
            assertEquals(
                title,
                listOf(title),
                persianNameFields(description).map { it.second }
            )
            assertEquals(title, parseFaTitle(description))
        }
        val hunter = """
            نام اصلی سریال: Hunter x Hunter

            نام پارسی سریال: هانتر x هانتر

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        assertEquals(
            listOf("نام پارسی سریال" to "هانتر x هانتر"),
            persianNameFields(hunter)
        )
    }

    // ---- Round 96 add: The Hunt (شکار ۲۰۱۲) fa title ----

    @Test
    fun huntYearSuffixedFaNameCaughtInAllShapes() {
        val shapes = listOf(
            // Bare year-suffixed head line, Persian digits.
            "شکار ۲۰۱۲\n\nنام اصلی: The Hunt\n\nژانر: درام\n\nزبان: دانمارکی",
            // Bare year-suffixed head line, Latin digits / parens.
            "The Hunt\nشکار (2012)\n\nژانر: درام\n\nزبان: دانمارکی",
            // Colon-less label.
            "نام پارسی شکار 2012\n\nنام اصلی: The Hunt\n\nژانر: درام",
            // Value before label.
            "شکار 2012 نام پارسی\n\nنام اصلی: The Hunt\n\nژانر: درام",
            // Only under نام دیگر.
            "نام اصلی: The Hunt\n\nنام دیگر: شکار 2012\n\nژانر: درام",
            // Labelled, year-suffixed (already worked, kept honest).
            "نام پارسی: شکار ۲۰۱۲\n\nنام اصلی: The Hunt\n\nژانر: درام"
        )
        for (description in shapes) {
            val faTitle = parseFaTitle(description)
            assertTrue(description, faTitle != null && "شکار" in faTitle)
        }
        // No Persian name anywhere: honestly null, header falls back.
        assertNull(
            parseFaTitle("نام اصلی: The Hunt\n\nژانر: درام\n\nخلاصه: مردی در شهری کوچک زندگی می‌کند و همه او را متهم می‌کنند.")
        )
    }

    // ---- Round 96 add: missing duration in meta ----

    private fun movieObj(duration: Any?, description: String) = JSONObject(
        mapOf(
            "id" to 1,
            "type" to "movie",
            "title" to "The Hunt",
            "duration" to (duration ?: JSONObject.NULL),
            "description" to description
        )
    )

    @Test
    fun durationFallbackCatchesMissedDescriptionShapes() {
        val shapes = mapOf(
            "✔ مدت زمان: 115 دقیقه" to "1h 55m",
            "- مدت زمان: 115 دقیقه" to "1h 55m",
            "نام پارسی: شکار مدت زمان: 115 دقیقه" to "1h 55m",
            "مدت زمان 115 دقیقه" to "1h 55m",
            "مدت زمان »115 دقیقه" to "1h 55m",
            "مدت زمان115 دقیقه" to "1h 55m",
            "طول فیلم: 115 دقیقه" to "1h 55m",
            "مدت زمان تقریبی: 115 دقیقه" to "1h 55m",
            "115 دقیقه مدت زمان" to "1h 55m",
            "Runtime: 115 minutes" to "1h 55m",
            "مدت زمان: 1 ساعت و 55 دقیقه" to "1h 55m"
        )
        for ((line, expected) in shapes) {
            assertEquals(line, expected, parseDurationFromDescription(line))
            // Structured placeholder/missing falls back to it.
            assertEquals(line, expected, parseDuration(movieObj("100", line)))
            assertEquals(line, expected, parseDuration(movieObj(null, line)))
        }
    }

    @Test
    fun durationHonestlyAbsentAndPlaceholderRules() {
        // No structured value, no description مدت: null, not invented.
        assertNull(parseDuration(movieObj("100", "ژانر: درام\n\nزبان: دانمارکی")))
        assertNull(parseDuration(movieObj(null, "ژانر: درام")))
        assertNull(parseDurationFromDescription("مدت زمان: نامشخص\n\nژانر: درام"))
        // Plot prose mentioning مدت زمان is not a duration field.
        assertNull(
            parseDurationFromDescription(
                "خلاصه: مدت زمان زیادی طول کشید تا او به خانه برگردد و همه چیز عوض شود."
            )
        )
        // Numeric placeholder / zero behave like the string forms.
        assertEquals(
            "1h 55m",
            parseDuration(movieObj(100, "مدت زمان: 115 دقیقه"))
        )
        assertNull(parseDuration(movieObj(0, "ژانر: درام")))
        // English word / ISO structured shapes.
        assertEquals("1h 55m", parseDuration(movieObj("115 minutes", "")))
        assertEquals("1h 55m", parseDuration(movieObj("1 hour 55 minutes", "")))
        assertEquals("1h 55m", parseDuration(movieObj("PT1H55M", "")))
        // Stored-copy healing (favourite/poster ingress).
        assertEquals(
            "1h 55m",
            resolvedMovieDuration(null, "مدت زمان: 115 دقیقه")
        )
        assertEquals(
            "1h 55m",
            resolvedMovieDuration("1h 40m", "مدت زمان: 115 دقیقه")
        )
        assertEquals("1h 55m", resolvedMovieDuration("1h 55m", "ژانر: درام"))
        assertNull(resolvedMovieDuration(null, "ژانر: درام"))
    }
}
