package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 69 item 5 — the details نام card for The Odyssey showed
 * «ادیسه ادیسه اودیسه»: the provider value «نام فیلم: اديسه ادیسه»
 * (Arabic/Persian spelling variants of one word) plus the bare
 * «اودیسه» line after it glued on as a continuation. The name must
 * appear once; legit repeated-word titles stay whole.
 */
class FaNameDedupeRound69Test {

    private fun nameValues(description: String): List<String> =
        parseDescriptionSections(description).fields
            .filter { it.label.startsWith("نام") && it.label != "نام اصلی" }
            .map { it.value }

    @Test
    fun odysseyNameAppearsOnce() {
        val description = """
            نام اصلی:       The Odyssey

            امتیاز فیلم : 8.4 از 10

            نام فیلم:     اديسه ادیسه
            اودیسه

            ژانر:  تاریخی , درام , ماجراجویی

            محصول کشور:    آمریکا , انگلستان

            زبان:   انگلیسی

            سال انتشار: 2026
        """.trimIndent()
        val names = nameValues(description)
        assertTrue(names.isNotEmpty())
        assertEquals(listOf("ادیسه"), names)
    }

    @Test
    fun legitRepeatedWordTitleStaysWhole() {
        val description = """
            نام اصلی: Duran Duran
            نام پارسی: دوران دوران
            ژانر: موزیک
            زبان: انگلیسی
            سال انتشار: 2021
        """.trimIndent()
        assertEquals(listOf("دوران دوران"), nameValues(description))
    }
}
