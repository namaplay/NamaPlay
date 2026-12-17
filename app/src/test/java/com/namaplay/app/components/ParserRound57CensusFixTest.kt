package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 57 — census pass regression tests. The three pre-existing
 * census failures (ParserRound40/42 lineAccounting, Quality
 * trailingSeparatorAudit) traced to harness normalisation drift
 * plus three real parser bugs, each reproduced here in miniature:
 *
 * 1. Imperative transliterated-player playback chrome ("با وی ال
 *    سی تماشا کنید") was not recognised as chrome, so it merged
 *    into the نام پارسی card as a sentence — and the card kept the
 *    provider's leading ZWNJ ("نام پارسی:‌ گشت نیمه شب، …"), the
 *    zero-width-only-part census class.
 * 2. The awards-clause comma cut shortened the clause but not the
 *    extraction end, deleting the filmography tail after the
 *    comma from the about text.
 * 3. (Harness side, no test here: the کیفیت card stores display
 *    tokens space-joined since round 43 — "720x265" shows as
 *    "720 x265" — and the round-40/42 census norm now splits the
 *    glued raw token the same way.)
 */
class ParserRound57CensusFixTest {

    private fun fieldsOf(parsed: ParsedDescription, label: String): List<String> =
        parsed.fields.filter { it.label == label }.map { it.value }

    @Test
    fun vlcImperativeChromeIsNoteNotPersianName() {
        val raw = """
            برای اینکه این فیلم نمایش یابد حتما با وی ال سی تماشا کنید

            نام اصلی:     The Midnight Patrol

            نام پارسی:‌    گشت نیمه شب

            کیفیت ویدئو: 720

            خلاصه داستان:
            لورل و هاردی در اداره پلیس مشغول بکار هستند.

            برای اینکه این فیلم نمایش یابد حتما با وی ال سی تماشا کنید
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        // The Persian name is just the title: no chrome sentence,
        // no leading ZWNJ.
        assertEquals(listOf("گشت نیمه شب"), fieldsOf(parsed, "نام پارسی"))
        // The chrome is kept once, as a note — never deleted.
        assertEquals(
            listOf("برای اینکه این فیلم نمایش یابد حتما با وی ال سی تماشا کنید"),
            fieldsOf(parsed, "یادداشت")
        )
        assertTrue(
            "no field value starts with a zero-width char",
            parsed.fields.none {
                it.value.firstOrNull() in listOf('\u200B', '\u200C', '\u200D', '\uFEFF')
            }
        )
    }

    @Test
    fun qualityLineWithPlayerNameKeepsQualityToken() {
        // A کیفیت line naming the player is a quality line, not
        // chrome: the token belongs in the کیفیت card.
        val raw = """
            نام پارسی: تست
            کیفیت 720x265 با وی ال سی نمایش می یابد
            خلاصه: داستان تست است.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "720 x265 token in کیفیت card, fields=${parsed.fields}",
            fieldsOf(parsed, "کیفیت").any { "720 x265" in it }
        )
    }

    @Test
    fun awardsCommaCutKeepsFilmographyTail() {
        val raw = """
            نام پارسی: جانی دپ سلطان فرقه
            خلاصه داستان:
            مستندی درباره جانی دپ است.
            درباره مستند:
            او برای فیلم سوئینی تاد نامزد دریافت جایزه اسکار شد، و آلیس در سرزمین عجایب (2010) ادامه داد که با موفقیت تجاری نیز همراه بود؛ سپس فیلم دیگری ساخت.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "award extracted to جوایز, fields=${parsed.fields}",
            fieldsOf(parsed, "جوایز").any { "جایزه اسکار" in it }
        )
        assertTrue(
            "filmography tail stays in about: <${parsed.about}>",
            "سرزمین عجایب" in parsed.about && "ادامه داد" in parsed.about &&
                "موفقیت تجاری" in parsed.about
        )
    }
}
