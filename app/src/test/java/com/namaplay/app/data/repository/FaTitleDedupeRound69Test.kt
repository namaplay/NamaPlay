package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 69 item 5 — Persian-name duplication. The Odyssey
 * (movie 35819) carries «نام فیلم: اديسه ادیسه» (Arabic ي + Persian
 * ی variants of one word) and a bare «اودیسه» line after it, which
 * the details parser merged into «ادیسه ادیسه اودیسه».
 *
 * Census over 7,838 نام values from 7,972 cached/live items: a
 * naive whole-value-repetition collapse destroys real
 * repeated-word titles (below), so only variant-spelling
 * repetitions collapse. On that corpus the rule changes exactly
 * 1 value — the Odyssey itself.
 */
class FaTitleDedupeRound69Test {

    @Test
    fun scriptVariantDuplicationCollapses() {
        // Raw provider value: first token Arabic ي, second Persian ی.
        assertEquals("ادیسه", dedupeRepeatedFaTitle("اديسه ادیسه"))
        assertEquals(
            "ادیسه",
            parseFaTitle("نام اصلی: The Odyssey\nنام فیلم:     اديسه ادیسه\nاودیسه\nژانر: درام")
        )
    }

    @Test
    fun threeNearVariantsCollapseToLongestForm() {
        assertEquals("اودیسه", dedupeRepeatedFaTitle("ادیسه ادیسه اودیسه"))
    }

    @Test
    fun multiTokenPhraseVariantRepetitionCollapses() {
        assertEquals(
            "گشت نیمه‌شب",
            dedupeRepeatedFaTitle("گشت نیمه‌شب گشت نیمه شب")
        )
    }

    @Test
    fun legitRepeatedWordTitlesSurvive() {
        // Every one of these is a real catalogue value from the
        // census corpus; none may change.
        val legit = listOf(
            "آهسته آهسته",          // Chori Chori Chupke Chupke
            "دوران دوران",          // Duran Duran
            "آینه آینه",            // Mirror Mirror
            "مادرت مادرت مادرت",    // Your Mother Your Mother Your Mother
            "دوازده دوازده دوازده",  // 12 12 12
            "کیک کیک کیک کیک",      // Kick Kick Kick Kick
            "عاشقم باش عاشقم باش",  // Love Me Love Me
            "خبر داغ! خبر داغ",     // A Deadly Loop
            "مامبو جامبو",          // Mumbo Jumbo (near tokens, legit)
            "تکامل کامل",           // Advanced Evolution
            "کارولینا کارولین",     // Carolina Caroline
            "اینی مینی",            // Eenie Meanie
            "درهم برهم",            // Bhagam Bhag (درهم‌برهم)
            "راه‌ راه",             // Stripes (راه‌راه, ZWNJ-split compound)
            "لا لا لند",            // La La Land shape
            "تن تن و دریاچه کوسه ها" // Tintin
        )
        for (title in legit) {
            assertEquals(title, dedupeRepeatedFaTitle(title))
        }
    }

    @Test
    fun nearDuplicateMergeGuard() {
        // Bare «اودیسه» after stored «ادیسه» is the same name again.
        assertTrue(isNearDuplicateFaTitle("ادیسه", "اودیسه"))
        assertTrue(isNearDuplicateFaTitle("ادیسه", "ادیسه"))
        // A distinct alternative title still merges.
        assertFalse(isNearDuplicateFaTitle("ادیسه", "سفر دریایی"))
        assertFalse(isNearDuplicateFaTitle("بازی تاج و تخت", "خاندان اژدها"))
        // A longer candidate is not a mere repeat.
        assertFalse(isNearDuplicateFaTitle("ادیسه", "ادیسه چینی"))
    }

    @Test
    fun parseFaTitleKeepsLegitRepeatsAndNormalisesLetters() {
        assertEquals(
            "آهسته آهسته",
            parseFaTitle("نام پارسی: آهسته آهسته\nژانر: درام")
        )
        // Arabic letter forms in a non-duplicated name still
        // normalise to Persian.
        assertEquals(
            "کیش",
            parseFaTitle("نام پارسی: كيش\nژانر: درام")
        )
    }
}
