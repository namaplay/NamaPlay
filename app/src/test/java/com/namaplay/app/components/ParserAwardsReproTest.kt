package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 42 reproduction — 3 live titles + synthetic variants.
 * Live fetches 2026-12-10 ~01:50 +0330 (raw descriptions in
 * src/test/resources/parser-awards/, copied verbatim from
 * hidden_files/round42/census/raw/search_*.json):
 *
 * Item 2 — Nosferatu (2024, movie id 27139): the raw awards line is
 * "نامزد دریافت 5 BAFTA Film Award 31 بار برنده جایزه" (nominated for 5
 * BAFTA Film Awards; 31 wins). The جوایز card renders it garbled:
 * "نامزد دریافت ۵ و ۳۱ بار برنده BAFTA Film Award جایزه" — "جایزه"
 * dangles at the end and the award name sits with the wrong number.
 *
 * Item 3 — In the Shadow of the Cypress (movie id 27631): the raw plot
 * ends "… تا اینکه نهنگی به ساحل می آید و..." and the next line is the
 * awards line "یک بار دریافت اسکار ، 35 بار برنده جایزه". The plot card
 * ends with a stray orphaned "یک بار" and the awards extraction loses
 * the leading quantifier.
 *
 * Sibling (census) — Lawrence of Arabia (movie id 7162): the raw line
 * "جز ۲۵۰ فیلم برتر IMDB با رتبه ۸۵ و برنده ۷ جایزه اسکار" left a
 * dangling "و" on the جوایز card ("برنده ۷ جایزه اسکار و") — the
 * ranking extraction consumed the joiner and the bare conjunction
 * glued onto the field the awards extraction created.
 *
 * Pre-fix, the live assertions FAIL (that failure IS the reproduction).
 */
class ParserAwardsReproTest {

    private fun load(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("parser-awards/$name")!!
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

    /** A minimal live-shaped description: plot, subtitle line, then
     * the awards tail line, as the provider writes them. */
    private fun syntheticDescription(plot: String, tailLine: String): String =
        "نام اصلی: Test\n\nژانر : درام\n\nخلاصه داستان :\n\n$plot\n\n\nزیرنویس چسبیده پارسی\n\n\n$tailLine"

    private fun awardsOf(parsed: ParsedDescription): List<String> =
        parsed.fields.filter { it.label == "جوایز" }.map { it.value }

    @Test
    fun nosferatuAwardsReadCorrectly() {
        val raw = load("Nosferatu_2024.txt")
        println("----- raw Nosferatu_2024.txt (${raw.length} chars) -----")
        println(raw)
        val awardsLine = raw.lines().firstOrNull { "BAFTA" in it }
        println("AWARDS-LINE raw=[$awardsLine]")
        val parsed = parseDescriptionSections(raw)
        dump("Nosferatu_2024", parsed)
        val awards = parsed.fields.filter { it.label == "جوایز" }
        println("AWARDS-FIELDS: $awards")
        assertEquals("Nosferatu: exactly one جوایز field", 1, awards.size)
        assertEquals(
            "Nosferatu: awards must read as a correct Persian sentence — " +
                "5 nominations for the BAFTA Film Award, 31 wins",
            "نامزد دریافت 5 جایزه BAFTA Film Award و 31 بار برنده جایزه",
            awards[0].value
        )
    }

    @Test
    fun cypressPlotHasNoOrphanedOnce() {
        val raw = load("In_the_Shadow_of_the_Cypress.txt")
        println("----- raw Cypress (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump("In_the_Shadow_of_the_Cypress", parsed)
        val awards = parsed.fields.filter { it.label == "جوایز" }
        println("AWARDS-FIELDS: $awards")
        assertTrue(
            "Cypress: plot must not end with the orphaned fragment 'یک بار'",
            !parsed.plot.trimEnd().endsWith("یک بار")
        )
        assertTrue(
            "Cypress: plot must end with the whale sentence",
            parsed.plot.trimEnd().endsWith("تا اینکه نهنگی به ساحل می آید و...")
        )
        assertEquals("Cypress: exactly one جوایز field", 1, awards.size)
        assertEquals(
            "Cypress: awards must keep the leading quantifier — one Oscar " +
                "nomination and 35 wins",
            "یک بار دریافت اسکار ، 35 بار برنده جایزه",
            awards[0].value
        )
    }

    @Test
    fun lawrenceRankingAndAwardsNoDanglingConjunction() {
        val raw = load("Lawrence_of_Arabia.txt")
        println("----- raw Lawrence_of_Arabia.txt (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump("Lawrence_of_Arabia", parsed)
        val awards = awardsOf(parsed)
        assertEquals("Lawrence: exactly one جوایز field", 1, awards.size)
        assertEquals(
            "Lawrence: the bare joiner 'و' must not dangle on the awards card",
            "برنده ۷ جایزه اسکار",
            awards[0]
        )
        val ranking = parsed.fields.filter { it.label == "رتبه" }.map { it.value }
        assertEquals("Lawrence: exactly one رتبه field", 1, ranking.size)
        assertEquals(
            "Lawrence: ranking keeps rank-first shape",
            // Round 42: the middle phrase ("IMDB") is part of the
            // value now — the raw line says "جز ۲۵۰ فیلم برتر IMDB
            // با رتبه ۸۵", so the scope word is shown, not dropped.
            "رتبه 85 از 250 فیلم برتر IMDB",
            ranking[0]
        )
    }

    /** The round-42 quantifier and "دریافت <award>" start rules,
     * through full parses (extractAwardsClause is a local helper of
     * parseDescriptionSections, so the cases run end to end). */
    @Test
    fun awardsClauseQuantifierCases() {
        val plot = "یک داستان کوتاه درباره یک فیلم."
        // A دریافت-clause with nothing before it is the passage
        // start too.
        var parsed = parseDescriptionSections(
            syntheticDescription(plot, "دریافت اسکار ، 35 بار برنده جایزه")
        )
        dump("daryaft-bare", parsed)
        assertEquals(
            "bare دریافت-clause at passage start",
            listOf("دریافت اسکار ، 35 بار برنده جایزه"),
            awardsOf(parsed)
        )
        assertTrue(
            "bare دریافت-clause: plot is untouched",
            parsed.plot.trimEnd().endsWith(plot)
        )
        // Number-word compound quantifier (Seven/Casino shape) —
        // already covered in quantifierShapesSynthetic; digit
        // quantifier (Community shape) here.
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "19 بار برنده جایزه")
        )
        assertEquals(
            "digit quantifier",
            listOf("19 بار برنده جایزه"),
            awardsOf(parsed)
        )
        assertTrue(
            "digit quantifier: plot is untouched",
            parsed.plot.trimEnd().endsWith(plot)
        )
        // The old regex swallowed prose words before "N بار" as the
        // quantifier ("او در جشنواره 3 بار …") — only the number
        // belongs to the clause. The sentence sits at the end of
        // the plot, so the plot-tail extraction exercises it: the
        // clause leaves the plot and the prose stays behind.
        val prosePlot = "داستان فیلم درباره یک مرد است. او در جشنواره 3 بار برنده جایزه شد"
        parsed = parseDescriptionSections(
            "نام اصلی: Test\n\nژانر : درام\n\nخلاصه داستان :\n\n$prosePlot"
        )
        dump("prose-before-quantifier", parsed)
        assertEquals(
            "prose words before the quantifier must not be swallowed",
            listOf("3 بار برنده جایزه شد"),
            awardsOf(parsed)
        )
        assertTrue(
            "prose before the clause stays in the plot",
            "او در جشنواره" in parsed.plot
        )
        assertFalse(
            "the clause must leave the plot",
            "برنده جایزه شد" in parsed.plot
        )
    }

    /** The mixed nomination+wins rewrite, synthetic variants, via a
     * full parse (the rewrite runs in mergeDescriptionField). */
    @Test
    fun mixedAwardsRewriteSynthetic() {
        val plot = "یک داستان کوتاه درباره یک فیلم."
        // Basic Latin-name shape.
        var parsed = parseDescriptionSections(
            syntheticDescription(plot, "نامزد دریافت 2 BAFTA Film Award 4 بار برنده جایزه")
        )
        dump("mixed-basic", parsed)
        assertEquals(
            "mixed shape: name attaches to the nomination count, " +
                "wins count stands in RTL context",
            listOf("نامزد دریافت 2 جایزه BAFTA Film Award و 4 بار برنده جایزه"),
            awardsOf(parsed)
        )
        assertTrue(
            "mixed shape: plot is untouched",
            parsed.plot.trimEnd().endsWith(plot)
        )
        // The middle already carries جایزه — no doubled جایزه.
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "نامزد دریافت 2 جایزه BAFTA Film Award 4 بار برنده جایزه")
        )
        assertEquals(
            "middle already has جایزه: no duplication",
            listOf("نامزد دریافت 2 جایزه BAFTA Film Award و 4 بار برنده جایزه"),
            awardsOf(parsed)
        )
        // کاندیدای verb preserved.
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "کاندیدای دریافت 3 Golden Globe Awards 7 بار برنده جایزه")
        )
        assertEquals(
            "کاندیدای lead preserved",
            listOf("کاندیدای دریافت 3 جایزه Golden Globe Awards و 7 بار برنده جایزه"),
            awardsOf(parsed)
        )
        // Pure-Persian middle: no bidi glue, no rewrite.
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "نامزد دریافت 5 اسکار 31 بار برنده جایزه")
        )
        assertEquals(
            "Persian middle: value unchanged",
            listOf("نامزد دریافت 5 اسکار 31 بار برنده جایزه"),
            awardsOf(parsed)
        )
        // Word-number counts in both slots.
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "نامزد دریافت پنج BAFTA Film Award سی و یک بار برنده جایزه")
        )
        assertEquals(
            "word-number counts preserved",
            listOf("نامزد دریافت پنج جایزه BAFTA Film Award و سی و یک بار برنده جایزه"),
            awardsOf(parsed)
        )
    }

    /** Quantifier shapes through a full parse: compound number word
     * and the two-clause Central Station shape. */
    @Test
    fun quantifierShapesSynthetic() {
        val plot = "یک داستان کوتاه درباره یک فیلم."
        var parsed = parseDescriptionSections(
            syntheticDescription(plot, "بیست و شش بار برنده جایزه")
        )
        dump("quantifier-compound", parsed)
        assertEquals(
            "compound quantifier stays with the clause",
            listOf("بیست و شش بار برنده جایزه"),
            awardsOf(parsed)
        )
        assertTrue(
            "compound quantifier: plot is untouched",
            parsed.plot.trimEnd().endsWith(plot)
        )
        parsed = parseDescriptionSections(
            syntheticDescription(plot, "چهل و سه بار برنده جایزه و 26 بار نامزد دریافت جایزه")
        )
        dump("quantifier-two-clause", parsed)
        assertEquals(
            "two-clause awards line stays whole",
            listOf("چهل و سه بار برنده جایزه و 26 بار نامزد دریافت جایزه"),
            awardsOf(parsed)
        )
        assertTrue(
            "two-clause: plot is untouched",
            parsed.plot.trimEnd().endsWith(plot)
        )
    }

    /** Bicycle Thieves guard through a full parse: the typo'd
     * "امزد دریافت اسکار …" line must not gain an orphan — it stays
     * whole wherever the parser puts it today. */
    @Test
    fun bicycleThievesTypoLineStaysWhole() {
        val plot = "یک داستان کوتاه درباره یک فیلم."
        val parsed = parseDescriptionSections(
            syntheticDescription(
                plot,
                "هجده بار برنده جایزه\nامزد دریافت اسکار بهترین مستند بلند"
            )
        )
        dump("bicycle-thieves", parsed)
        val joined = parsed.fields.joinToString(" ") { it.value } + " " + parsed.plot
        assertTrue(
            "the typo'd line must stay whole, not split off 'امزد'",
            "امزد دریافت اسکار بهترین مستند بلند" in joined
        )
        assertFalse(
            "no lone 'امزد' fragment anywhere",
            Regex("""(?m)^امزد\s*$""").containsMatchIn(joined)
        )
    }

    @Test
    fun theStingAwardsNoDanglingConjunction() {
        val raw = load("The_Sting.txt")
        println("----- raw The_Sting.txt (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump("The_Sting", parsed)
        val awards = awardsOf(parsed)
        println("AWARDS-FIELDS: $awards")
        assertEquals("The Sting: exactly one جوایز field", 1, awards.size)
        assertFalse(
            "The Sting: جوایز must not end with a bare conjunction 'و'",
            Regex("""\sو$""").containsMatchIn(awards[0].trim())
        )
        assertFalse(
            "The Sting: جوایز must not start with a bare conjunction 'و'",
            Regex("""^و\s""").containsMatchIn(awards[0].trim())
        )
    }

    /** The Lawrence shape, synthetic: a bare "و" remainder after a
     * ranking+awards extraction must be dropped, not glued. */
    @Test
    fun bareConjunctionRemainderSynthetic() {
        val plot = "یک داستان کوتاه درباره یک فیلم."
        val parsed = parseDescriptionSections(
            syntheticDescription(plot, "جز ۲۵۰ فیلم برتر IMDB با رتبه ۸۵ و برنده ۷ جایزه اسکار")
        )
        dump("lawrence-synthetic", parsed)
        assertEquals(
            "synthetic Lawrence: awards without a trailing 'و'",
            listOf("برنده ۷ جایزه اسکار"),
            awardsOf(parsed)
        )
        val ranking = parsed.fields.filter { it.label == "رتبه" }.map { it.value }
        // Round 42: the ranking value keeps its middle phrase
        // ("IMDB" — the list the film ranks in), matching the
        // Lawrence expectation above.
        assertEquals(
            "synthetic Lawrence: ranking kept",
            listOf("رتبه 85 از 250 فیلم برتر IMDB"),
            ranking
        )
    }
}
