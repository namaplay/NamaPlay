package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 43 — duration parser fixes (Worker C). Applies on top of the
 * `parser-fix.patch` in hidden_files/round43/duration/ (Worker A owns
 * ExpandableTextComponent.kt; this test file lives with the patch until
 * the coordinator places it in app/src/test).
 *
 * Every case is a shape from the round-42 census corpus (item ids in
 * the comments). The header duration comes from the structured API
 * field; these tests pin the مدت card in the description section, so
 * the card and the header (see DurationFormatRound43Test) agree.
 */
class ParserDurationRound43Test {

    private fun durationOf(raw: String): List<String> {
        val parsed = parseDescriptionSections(raw)
        // The bare "مدت" label (57 movies) is the same field as
        // "مدت زمان" — both spellings are accepted here.
        return parsed.fields
            .filter { it.label == "مدت زمان" || it.label == "مدت" }
            .map { it.value }
    }

    @Test
    fun typoLabelMedtFilIsRecognised() {
        // A Streetcar Named Desire (9292): "مدت فیل: 122 دقیقه".
        val raw = """
            نام پارسی: اتوبوسی به نام هوس

            مدت فیل: 122 دقیقه
        """.trimIndent()
        assertEquals(listOf("122 دقیقه"), durationOf(raw))
    }

    @Test
    fun wordHourPlusDigitMinutes() {
        // Midnight (13063): "یک ساعت و 42 دقیقه".
        val raw = """
            نام پارسی: نیمه‌شب

            مدت: یک ساعت و 42 دقیقه
        """.trimIndent()
        assertEquals(listOf("102 دقیقه"), durationOf(raw))
        // Siccin 2 (9761): "یک ساعت و 31 دقیقه".
        assertEquals(
            listOf("91 دقیقه"),
            durationOf("مدت زمان: یک ساعت و 31 دقیقه")
        )
    }

    @Test
    fun bareDigitHours() {
        // Khakee (9492): "3 ساعت"; the kid who would be king (1785): "2 ساعت".
        assertEquals(listOf("180 دقیقه"), durationOf("مدت زمان: 3 ساعت"))
        assertEquals(listOf("120 دقیقه"), durationOf("مدت زمان: 2 ساعت"))
    }

    @Test
    fun arabicLetterForms() {
        // Rango (1211): "112 دقيقه" — Arabic Yeh in دقیقه.
        assertEquals(listOf("112 دقیقه"), durationOf("مدت زمان: 112 دقيقه"))
    }

    @Test
    fun trailingJunkAfterValidHead() {
        // V.I.P. (8612): "128 دقیقه 720x265"; Saw (3400): "103 دقیقه اره".
        assertEquals(listOf("128 دقیقه"), durationOf("مدت زمان: 128 دقیقه 720x265"))
        assertEquals(listOf("103 دقیقه"), durationOf("مدت زمان: 103 دقیقه اره"))
        assertEquals(
            listOf("146 دقیقه"),
            durationOf("مدت زمان: 146 دقیقه دقیقه")
        )
        assertEquals(
            listOf("59 دقیقه"),
            durationOf("مدت زمان: 59 دقیقه | محصول کشور آمریکا")
        )
    }

    @Test
    fun severalDurationsFirstFragmentWins() {
        // Princess Mononoke (3896): "134 دقیقه؛ ۱۳۳ دقیقه" (real: 134).
        assertEquals(
            listOf("134 دقیقه"),
            durationOf("مدت زمان: 134 دقیقه؛ ۱۳۳ دقیقه")
        )
        // Rurouni Kenshin collection (6124).
        assertEquals(
            listOf("134 دقیقه"),
            durationOf("مدت زمان: 134 دقیقه؛ 2:18:41؛ 2:14:30")
        )
        // Despicable Me 2 (1184): "98 دقيقه؛ 1 ساعت و 35 دقیقه" (real: 98).
        assertEquals(
            listOf("98 دقیقه"),
            durationOf("مدت زمان: 98 دقيقه؛ 1 ساعت و 35 دقیقه")
        )
    }

    @Test
    fun durationMidValueAndLeadingDash() {
        // The Trial of the Chicago 7 (9125): "می شوند؛ 129 دقیقه".
        assertEquals(
            listOf("129 دقیقه"),
            durationOf("مدت زمان: می شوند؛ 129 دقیقه")
        )
        // Braveheart (2574): "-178 دقیقه".
        assertEquals(listOf("178 دقیقه"), durationOf("مدت زمان: -178 دقیقه"))
        // White Snake (5371): clock + short junk.
        assertEquals(
            listOf("99 دقیقه"),
            durationOf("مدت زمان: 01:39:13 زیرنویس چسبیده فارسی: دارد")
        )
        // UFC 229 (6586): hours + minutes + trailing junk.
        assertEquals(
            listOf("195 دقیقه"),
            durationOf("مدت زمان: 3 ساعت و 15 دقیقه امتیاز بر اساسimdb : 8.6")
        )
    }

    @Test
    fun noSpaceMinutes() {
        // mutluluk zamani (5335): "99دقیقه"; Recep Ivedik 4 (5996): "117دقیقه".
        assertEquals(listOf("99 دقیقه"), durationOf("مدت زمان: 99دقیقه"))
        assertEquals(listOf("117 دقیقه"), durationOf("مدت زمان: 117دقیقه"))
    }

    @Test
    fun bareDaqiqeWithNoNumberStaysVerbatim() {
        // The Devils Advocate (3440), Melancholia (3024): bare "دقیقه" —
        // no number to extract, so the card keeps the raw value (residual).
        assertEquals(listOf("دقیقه"), durationOf("مدت زمان: دقیقه"))
    }

    @Test
    fun perEpisodeValueStaysVerbatim() {
        // Nevertheless (12188): "هر قسمت 1 ساعت 10 دقیقه" — per-episode,
        // not a film runtime; the qualifier must survive.
        assertEquals(
            listOf("هر قسمت 1 ساعت 10 دقیقه"),
            durationOf("مدت زمان: هر قسمت 1 ساعت 10 دقیقه")
        )
    }

    @Test
    fun plainDurationUnchanged() {
        assertEquals(listOf("87 دقیقه"), durationOf("مدت زمان: 87 دقیقه"))
        assertEquals(listOf("22 دقیقه"), durationOf("مدت زمان: 22 دقیقه"))
        // Raya (round-40 repro): Persian digits stay as the provider
        // wrote them — a clean "N دقیقه" is never rewritten.
        assertEquals(listOf("۱۰۷ دقیقه"), durationOf("مدت زمان: ۱۰۷ دقیقه"))
    }

    @Test
    fun seriesStatusValueUnchanged() {
        // Bambaska Biri (20969): the مدت line holds a status, not a runtime.
        // Round 43 (parser): a مدت value that is a status sentence is
        // redirected to وضعیت سریال — its proper card — instead of
        // staying in the مدت card as a fake runtime. The value itself
        // survives unchanged; only its home changed.
        val parsed = parseDescriptionSections("مدت زمان: به پایان رسیده است")
        assertEquals(
            listOf("به پایان رسیده است"),
            parsed.fields.filter { it.label == "وضعیت سریال" }.map { it.value }
        )
        assertEquals(
            emptyList<String>(),
            durationOf("مدت زمان: به پایان رسیده است")
        )
    }
}
