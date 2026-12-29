package com.namaplay.app.components

import com.namaplay.app.data.repository.parseDescriptionQualitySizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 41 reproduction — 3 titles, live search fetch 2026-12-09 ~23:50 +0330
 * (raw descriptions in src/test/resources/parser-size-hint-format/, copied verbatim from
 * hidden_files/round41/census/raw/search_*.json):
 *
 * Item 4 — Clear and Present Danger (movie id 36386): کیفیت lists 2
 * tokens (480, 720) but حجم lists 4 sizes (550 + 677 MB + 1.1 + 1.2 GB
 * — one sub + one dub track per quality). The count mismatch leaves
 * all 4 sizes unmatched, and the کیفیت card renders them as bare-size
 * pills ("۵۵۰ MB" …) standing as if they were qualities.
 *
 * Item 5 — The Batman (movie id 14853): the یادداشت search hint reads
 * "… سرچ کنید     Batman" (5 raw spaces, no colon) — it must read
 * "… سرچ کنید: Batman" (colon directly after کنید, single space).
 *
 * Item 6 — The Sea Beast (movie id 15592): the فرمت card reads
 * "mkv ," — reproduce the فرمت value from the live description and
 * find where the trailing comma comes from.
 *
 * Pre-fix, the item-4 and item-5 assertions FAIL (that failure IS the
 * reproduction); the item-6 test prints the parsed فرمت value and
 * asserts it is exactly "mkv".
 */
class ParserSizeHintFormatReproTest {

    private fun load(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("parser-size-hint-format/$name")!!
            .bufferedReader(Charsets.UTF_8).readText()

    private fun dump(title: String, parsed: ParsedDescription): String {
        val sb = StringBuilder()
        sb.appendLine("===== $title =====")
        sb.appendLine("--- fields (${parsed.fields.size}) ---")
        for (f in parsed.fields) sb.appendLine("[${f.label}] = ${f.value}")
        sb.appendLine("--- plot (${parsed.plot.length} chars) ---")
        sb.appendLine(parsed.plot.ifBlank { "<BLANK>" })
        sb.appendLine("--- about (${parsed.about.length} chars) ---")
        sb.appendLine(parsed.about.ifBlank { "<BLANK>" })
        sb.appendLine("===== end $title =====")
        val out = sb.toString()
        println(out)
        return out
    }

    @Test
    fun clearAndPresentDangerNoBareSizePills() {
        val raw = load("Clear_and_Present_Danger.txt")
        println("----- raw Clear_and_Present_Danger.txt (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump("Clear_and_Present_Danger", parsed)
        val sizes = parseDescriptionQualitySizes(raw)
        println("QUALITY-SIZES pairs=${sizes.pairs} unmatched=${sizes.unmatchedSizes} " +
            "sharedRange=${sizes.sharedRange} mismatchTokens=${sizes.mismatchTokens} " +
            "mismatchSizes=${sizes.mismatchSizes}")
        val qualityField = parsed.fields.firstOrNull { it.label.startsWith("کیفیت") }
        println("QUALITY-FIELD value=${qualityField?.value}")
        // The 4 sizes cannot be attributed to the 2 qualities (one
        // sub + one dub track per quality), so the matcher honestly
        // leaves them unmatched — the fix is NOT in the matcher but
        // in the card: they must NOT surface as bare-size pills in
        // the کیفیت card. They route to the حجم card instead, so
        // the routing home must exist and hold all four sizes, and
        // the کیفیت field must hold only quality tokens.
        assertTrue(
            "Clear and Present Danger: matcher leaves the 4 sizes unmatched " +
                "(unmatched=${sizes.unmatchedSizes}, pairs=${sizes.pairs})",
            sizes.unmatchedSizes.size == 4 && sizes.pairs.isEmpty()
        )
        assertEquals(
            "Clear and Present Danger: کیفیت field must hold only quality tokens",
            "480 720", qualityField?.value
        )
        val volumeField = parsed.fields.firstOrNull { it.isVolume }
        assertEquals(
            "Clear and Present Danger: حجم field must hold all four sizes (the route-to-حجم home)",
            "550 + 677 مگابایت + 1.1 گیگابایت + 1.2 گیگابایت", volumeField?.value
        )
    }

    @Test
    fun theBatmanSearchHintHasColon() {
        val raw = load("The_Batman.txt")
        println("----- raw The_Batman.txt (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump("The_Batman", parsed)
        val notes = parsed.fields.filter { it.label == "یادداشت" }
        println("NOTES: $notes")
        val hint = notes.firstOrNull { "Batman" in it.value }
        assertTrue("The Batman: a یادداشت holding the Batman search hint must exist", hint != null)
        assertEquals(
            "The Batman: search hint must read '… سرچ کنید: Batman' (colon directly after " +
                "کنید, single space before the keyword)",
            "برای تماشای تمام قسمت‌های بتمن این کلمه را سرچ کنید: Batman",
            hint!!.value
        )
    }

    @Test
    fun seaBeastFormatHasNoTrailingComma() {
        val raw = load("The_Sea_Beast.txt")
        println("----- raw The_Sea_Beast.txt (${raw.length} chars) -----")
        println(raw)
        // The raw فرمت line, verbatim, so the trace is visible:
        val formatLine = raw.lines().firstOrNull { it.trimStart().startsWith("فرمت") }
        println("FORMAT-LINE raw=${formatLine?.toList()?.joinToString(",") { "U+%04X".format(it.code) }}")
        println("FORMAT-LINE text=[$formatLine]")
        val parsed = parseDescriptionSections(raw)
        dump("The_Sea_Beast", parsed)
        val format = parsed.fields.filter { it.label.startsWith("فرمت") }
        println("FORMAT-FIELDS: $format")
        assertEquals("The Sea Beast: exactly one فرمت field", 1, format.size)
        assertEquals(
            "The Sea Beast: فرمت value must be exactly 'mkv' (no trailing comma/separator)",
            "mkv", format[0].value
        )
    }

    /**
     * Item 5, general shapes (synthetic — the live Batman case covers
     * the سرچ standalone shape): the جستجو spelling, the hint
     * appended to a plot sentence (clause shape), and a hint with no
     * term (no dangling colon).
     */
    @Test
    fun searchHintColonGeneralShapes() {
        val jostoju = "نام اصلی: Test\nخلاصه داستان:\nداستان یک فیلم است.\n\n" +
            "برای تماشای قسمت های دیگر این کلمه را جستجو کنید     Batman"
        val parsedJ = parseDescriptionSections(jostoju)
        val noteJ = parsedJ.fields.firstOrNull { it.label == "یادداشت" && "Batman" in it.value }
        assertEquals(
            "جستجو spelling: hint must read '… جستجو کنید: Batman'",
            "برای تماشای قسمت‌های دیگر این کلمه را جستجو کنید: Batman",
            noteJ?.value
        )

        val clause = "نام اصلی: Test\nخلاصه داستان:\n" +
            "داستان یک فیلم است که در مورد بتمن است. " +
            "برای تماشای تمام قسمت های بتمن این کلمه را سرچ کنید Batman"
        val parsedC = parseDescriptionSections(clause)
        val noteC = parsedC.fields.firstOrNull { it.label == "یادداشت" && "Batman" in it.value }
        assertEquals(
            "clause shape: hint must read '… سرچ کنید: Batman'",
            "برای تماشای تمام قسمت‌های بتمن این کلمه را سرچ کنید: Batman",
            noteC?.value
        )
        assertTrue(
            "clause shape: the plot keeps the sentence without the hint",
            parsedC.plot == "داستان یک فیلم است که در مورد بتمن است."
        )

        val noTerm = "نام اصلی: Test\nخلاصه داستان:\nداستان یک فیلم است.\n\n" +
            "برای تماشای قسمت دیگر سرچ کنید"
        val parsedN = parseDescriptionSections(noTerm)
        val noteN = parsedN.fields.firstOrNull { it.label == "یادداشت" && "سرچ کنید" in it.value }
        assertEquals(
            "no-term hint: no dangling colon may be added",
            "برای تماشای قسمت دیگر سرچ کنید",
            noteN?.value
        )
    }

    /**
     * Item 6, general shapes (synthetic — the live Sea Beast case
     * covers the single-format ZWNJ shape): a ZWNJ-after-colon فرمت
     * line with two formats, and a حجم value with a dangling
     * trailing "+" (Avengers Endgame shape).
     */
    @Test
    fun trailingSeparatorGeneralShapes() {
        val twoFormats = "نام اصلی: Test\nفرمت:‌ mkv, mp4\n" +
            "خلاصه داستان:\nداستان یک فیلم است که در آن اتفاقات زیادی می‌افتد و ماجراهای زیادی رخ می‌دهد."
        val parsedF = parseDescriptionSections(twoFormats)
        val format = parsedF.fields.firstOrNull { it.label.startsWith("فرمت") }
        assertEquals(
            "ZWNJ فرمت with two formats must normalise to 'mkv, mp4'",
            "mkv, mp4", format?.value
        )

        val danglingPlus = "نام اصلی: Test\nکیفیت: 480\n" +
            "حجم: 386 + 550 مگابایت +\n" +
            "خلاصه داستان:\nداستان یک فیلم است که در آن اتفاقات زیادی می‌افتد و ماجراهای زیادی رخ می‌دهد."
        val parsedV = parseDescriptionSections(danglingPlus)
        val volume = parsedV.fields.firstOrNull { it.isVolume }
        assertEquals(
            "حجم with a dangling trailing '+' must drop it",
            "386 + 550 مگابایت", volume?.value
        )

        // A brand "+" is not a joiner: "Disney+" must survive.
        val brand = "نام اصلی: Test\nپخش از شبکه: Disney+\n" +
            "خلاصه داستان:\nداستان یک فیلم است که در آن اتفاقات زیادی می‌افتد و ماجراهای زیادی رخ می‌دهد."
        val parsedB = parseDescriptionSections(brand)
        val network = parsedB.fields.firstOrNull { it.label == "پخش از شبکه" }
        assertEquals(
            "brand '+' (Disney+) must NOT be stripped",
            "Disney+", network?.value
        )
    }
}
