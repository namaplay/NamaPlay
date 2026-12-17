package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 70 item 3 — broken نام پارسی in the details cards.
 * Blackadder Goes Forth (series 34056, raw lines verified live
 * 2026-12-15) carries «نام پارسی سریال : Blackadder می رود» — a
 * partial translation whose subject stayed Latin. The mixed-title
 * split assumed two complete titles side by side, so the
 * نام پارسی سریال card showed the fragment «می رود» alone.
 * A single mixed title (partial translation, embedded run) now
 * stays whole in the نام پارسی card; two complete titles still
 * split into نام اصلی + نام پارسی, and the round-69 dedupe
 * («ادیسه») and legit repeated titles are preserved.
 */
class FaNameMixedRound70Test {

    private fun nameFields(description: String): List<Pair<String, String>> =
        parseDescriptionSections(description).fields
            .filter { it.label.startsWith("نام") }
            .map { it.label to it.value }

    @Test
    fun blackadderNameStaysWholeNotFragment() {
        // Real raw description head, series 34056.
        val description = """
            نام اصلی سریال :  Blackadder Goes Forth

            امتیاز سریال : 8.8/10

            نام پارسی سریال :     Blackadder می رود

            ژانر :  اکشن , کمدی

            تاریخ انتشار: 1989

            محصول کشور:  انگلستان

            زبان:  انگلیسی
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(names.toString(), ("نام پارسی سریال" to "Blackadder می رود") in names)
        assertTrue(
            names.toString(),
            names.none { it.second == "می رود" }
        )
        // The Latin subject is not merged into نام اصلی either.
        assertTrue(
            names.toString(),
            ("نام اصلی سریال" to "Blackadder Goes Forth") in names
        )
    }

    @Test
    fun hunterSingleLetterTitleStaysWhole() {
        // Real raw lines, series 36018.
        val description = """
            نام اصلی سریال :    Hunter x Hunter

            نام پارسی سریال :    هانتر x هانتر

            ژانر: انیمه

            زبان: ژاپنی
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(names.toString(), ("نام پارسی سریال" to "هانتر x هانتر") in names)
        assertTrue(names.toString(), names.none { it.second == "x" })
    }

    @Test
    fun embeddedLatinRunWithoutOriginalCardStaysWhole() {
        // Real raw line (Lara Croft): splitting would mint a
        // نام اصلی card holding only the fragment "Tomb Raider".
        val description = """
            نام فیلم: لارا کرفت: Tomb Raider - گهواره زندگی

            ژانر: اکشن , ماجراجویی

            زبان: انگلیسی

            سال انتشار: 2003
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(
            names.toString(),
            names.any { it.second == "لارا کرفت: Tomb Raider - گهواره زندگی" }
        )
        assertTrue(names.toString(), names.none { it.second == "Tomb Raider" })
    }

    @Test
    fun twoCompleteTitlesStillSplit() {
        val description = """
            نام سریال: بازی تاج و تخت – Game of Thrones

            ژانر: درام , فانتزی

            زبان: انگلیسی
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(names.toString(), names.any { it.second == "بازی تاج و تخت" })
        assertTrue(names.toString(), names.any { it.second == "Game of Thrones" })
        assertTrue(names.toString(), names.none { "Game" in it.second && "بازی" in it.second })
    }

    @Test
    fun latinFirstCompleteTitlesStillSplit() {
        val description = """
            نام فیلم: Hardcore Henry هنری سرسخت

            ژانر: اکشن

            زبان: انگلیسی
        """.trimIndent()
        val names = nameFields(description)
        assertTrue(names.toString(), names.any { it.second == "هنری سرسخت" })
        assertTrue(names.toString(), names.any { it.second == "Hardcore Henry" })
    }

    @Test
    fun odysseyDedupeAndLegitRepeatPreserved() {
        val odyssey = """
            نام اصلی:       The Odyssey

            نام فیلم:     اديسه ادیسه
            اودیسه

            ژانر:  تاریخی , درام , ماجراجویی

            زبان:   انگلیسی
        """.trimIndent()
        val odysseyNames = nameFields(odyssey)
            .filter { it.first != "نام اصلی" }.map { it.second }
        assertEquals(listOf("ادیسه"), odysseyNames)

        val duran = """
            نام اصلی: Duran Duran
            نام پارسی: دوران دوران
            ژانر: موزیک
            زبان: انگلیسی
        """.trimIndent()
        val duranNames = nameFields(duran)
            .filter { it.first != "نام اصلی" }.map { it.second }
        assertEquals(listOf("دوران دوران"), duranNames)
    }
}
