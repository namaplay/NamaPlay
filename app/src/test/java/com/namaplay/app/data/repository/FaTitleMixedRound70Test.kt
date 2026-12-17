package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 70 item 3 — broken نام پارسی. Blackadder Goes Forth
 * (series 34056, raw lines verified live 2026-12-15) carries
 * «نام پارسی سریال : Blackadder می رود»: the provider translated
 * only the predicate, so the header showed the mix
 * «Blackadder می رود» and the نام پارسی card the fragment
 * «می رود» alone. Census over 8,996 cached items: 16 of 8,780
 * parsed Persian titles were mixed Latin+Persian — hyphen-glued
 * Latin tails, Latin tail + year, an embedded Latin run,
 * pipe-glued fields and this partial translation. The header
 * title must never mix a broken fragment: glued Latin strips to
 * the complete Persian title, a partial translation is rejected
 * (original title shows), and a single-letter Latin token that
 * is part of the title («هانتر x هانتر») stays.
 */
class FaTitleMixedRound70Test {

    @Test
    fun blackadderPartialTranslationIsRejected() {
        // Real raw lines, series 34056.
        val description = """
            نام اصلی سریال :  Blackadder Goes Forth

            امتیاز سریال : 8.8/10

            نام پارسی سریال :     Blackadder می رود

            ژانر :  اکشن , کمدی

            تاریخ انتشار: 1989
        """.trimIndent()
        // No complete Persian title exists; the caller falls back
        // to "Blackadder Goes Forth" instead of the mix/fragment.
        assertNull(parseFaTitle(description))
    }

    @Test
    fun verbFragmentVariantsAreRejected() {
        assertTrue(isPersianTitleFragment("می رود"))
        assertTrue(isPersianTitleFragment("می‌رود"))
        assertTrue(isPersianTitleFragment("برمی گردد"))
        assertNull(parseFaTitle("نام پارسی: Blackadder می‌رود\nژانر: کمدی"))
        assertNull(parseFaTitle("نام پارسی: Rocky برمی گردد\nژانر: درام"))
        // A complete title containing a verb later is no fragment.
        assertEquals(
            "مردی که می رود",
            parseFaTitle("نام پارسی: مردی که می رود\nژانر: درام")
        )
    }

    @Test
    fun hyphenGluedLatinTailStrips() {
        // Real raw lines from the census corpus.
        assertEquals(
            "سیرک",
            parseFaTitle("The Circus     نام : سیرک-The Circus\nژانر: کمدی")
        )
        assertEquals(
            "مدرسه هیولا",
            parseFaTitle("نام : مدرسه هیولا-Cranston Academy: Monster Zone\nژانر: انیمیشن")
        )
        assertEquals(
            "تام و جری، ملاقات با شرلوک هلمز",
            parseFaTitle(
                "Tom and Jerry Meet Sherlock Holmes     " +
                    "نام : تام و جری، ملاقات با شرلوک هلمز-Tom and Jerry Meet Sherlock Holmes"
            )
        )
        assertEquals(
            "ماسک آینه ای",
            parseFaTitle("نام :  ماسک آینه ای-Mirrormask (ماسک 3 )\nژانر: فانتزی")
        )
    }

    @Test
    fun latinTailWithYearStripsButBareYearStays() {
        assertEquals(
            "جانور",
            parseFaTitle("نام فیلم : جانور Jaanwar 1999\nژانر: درام")
        )
        assertEquals(
            "بالا",
            parseFaTitle("نام اثر: انیمیشن بالا up 2009\nژانر: انیمیشن")
        )
        assertEquals(
            "شماره 9",
            parseFaTitle("نام اثر: شماره 9 2009 number 9\nژانر: انیمیشن")
        )
        // A bare trailing year can be part of the title.
        assertEquals(
            "بلید رانر 2099",
            parseFaTitle("نام پارسی: بلید رانر 2099\nژانر: علمی تخیلی")
        )
    }

    @Test
    fun embeddedLatinRunStripsSingleLetterStays() {
        assertEquals(
            "لارا کرفت: گهواره زندگی",
            parseFaTitle(
                "نام فیلم: لارا کرفت: Tomb Raider - گهواره زندگی\nژانر: اکشن"
            )
        )
        // Real raw line, series 36018: the x is part of the title.
        assertEquals(
            "هانتر x هانتر",
            parseFaTitle(
                "نام اصلی سریال :    Hunter x Hunter\n" +
                    "نام پارسی سریال :    هانتر x هانتر\nژانر: انیمه"
            )
        )
    }

    @Test
    fun pipeGluedFieldsAndAlternativesCutToPrimary() {
        // No Persian title at all here — only glued fields.
        assertNull(
            parseFaTitle(
                "the glorious seven 2019        " +
                    "نام فیلم: The Glorious Seven | محصول: 2019 | امتیاز: 3.0 از 10"
            )
        )
        assertEquals(
            "افسانه نه دم",
            parseFaTitle("نام پارسی: افسانه نه دم | افسانه روباه نه دم\nژانر: فانتزی")
        )
    }

    @Test
    fun leadingLatinBeforeCompletePersianTitleStrips() {
        assertEquals(
            "لوگان",
            parseFaTitle("نام پارسی: Logan لوگان\nژانر: اکشن")
        )
    }

    @Test
    fun legitRepeatedTitlesSurvive() {
        // Round-69 dedupe standard: identical-spelling repeats are
        // real titles, in the mixed-title cleanup too.
        assertEquals(
            "دوران دوران",
            parseFaTitle("نام پارسی: دوران دوران\nژانر: موزیک")
        )
        assertEquals(
            "ادیسه",
            parseFaTitle("نام فیلم:     اديسه ادیسه\nاودیسه\nژانر: درام")
        )
    }
}
