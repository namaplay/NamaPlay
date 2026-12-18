package com.namaplay.app.components

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Round 42 — awards-class census over the FRESH round-41 live sample
 * (3,599 unique items, hidden_files/round41/census/raw/, fetched
 * 2026-12-09 ~23:44 +0330, pages 1–60 movies + series).
 *
 * Item 2 — Nosferatu (2024): the provider writes the awards line as
 * one mixed sentence, "نامزد دریافت 5 BAFTA Film Award 31 بار برنده
 * جایزه" (5 nominations for the BAFTA Film Award; 31 wins). The
 * parser stored it verbatim, and in RTL display the "۳۱" glues to
 * the preceding Latin run ("BAFTA Film Award ۳۱"), so the reader
 * sees 31 attached to the BAFTA name, "بار برنده" as a dangling
 * fragment and "جایزه" stranded on its own line. The fix rewrites
 * such mixed nomination+wins lines into the canonical Persian shape
 * "نامزد دریافت N جایزه <AwardName> و M بار برنده جایزه", so each
 * number sits next to its own noun in RTL flow.
 *
 * Item 3 — In the Shadow of the Cypress: the awards line "یک بار
 * دریافت اسکار ، 35 بار برنده جایزه" lost its leading quantifier
 * to the plot ("یک بار" orphaned at the plot end) because the
 * leading-quantifier regex in extractAwardsClause allowed up to 4
 * arbitrary Persian words before "بار" — it swallowed "دریافت
 * اسکار ،" as the quantifier. The fix restricts the quantifier to
 * a number (digits or Persian number words) before "بار".
 *
 * The census classifies every جوایز value in the sample and every
 * plot ending with a bare quantifier fragment, so sibling garbling
 * of either class is counted before and after the fix.
 */
class ParserRound42AwardsCensusTest {

    private val censusDir: File
        get() = File(
            System.getProperty(
                "censusDir",
                "census-data/round41/raw"
            )
        )

    private data class CensusItem(val type: String, val id: Int, val title: String, val description: String)

    private fun loadItems(): List<CensusItem> {
        val items = mutableListOf<CensusItem>()
        val files = censusDir.listFiles()
            ?.filter {
                it.name.matches(Regex("""(movie|serie)_p\d+\.json""")) ||
                    it.name.matches(Regex("""(movie|serie)_g\d+_p\d+\.json"""))
            }
            ?.sortedBy { it.name } ?: emptyList()
        var rows = 0
        for (file in files) {
            val type = if (file.name.startsWith("movie")) "movie" else "serie"
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                rows++
                items += CensusItem(
                    type, obj.optInt("id", -1), obj.optString("title", ""),
                    obj.optString("description", "")
                )
            }
        }
        println("CENSUS42-AWARDS files=${files.size} rows=$rows")
        val unique = items.distinctBy { it.type to it.id }
        println("CENSUS42-AWARDS unique items=${unique.size} duplicates skipped=${items.size - unique.size}")
        return unique
    }

    private val DIGITS = """[0-9۰-۹٠-٩]+"""
    private val NUM_WORD = """(?:یک|دو|سه|چهار|پنج|شش|هفت|هشت|نه|ده|یازده|دوازده|سیزده|چهارده|پانزده|شانزده|هفده|هجده|نوزده|بیست|سی|چهل|پنجاه|شصت|هفتاد|هشتاد|نود|صد|دویست)"""
    private val NUMBER = """(?:$DIGITS|$NUM_WORD(?:\s+و\s+$NUM_WORD){0,2})"""
    /** "نامزد دریافت N <AwardName> M بار برنده جایزه" — the nomination
     * count has no جایزه before the award name, so the wins number
     * glues to the name in RTL display (Nosferatu shape). The
     * negative lookahead is the point: the FIXED value ("نامزد
     * دریافت 5 جایزه BAFTA Film Award و 31 بار برنده جایزه") must
     * NOT match — its nomination count is followed by جایزه. */
    private val MIXED_NOM_WINS = Regex(
        """^نامزد\s+دریافت\s+($NUMBER)\s+(?!جایزه\b)(.+?)\s+($NUMBER)\s+بار\s+برنده\s+جایزه\s*$"""
    )
    /** Nomination only, award name with no جایزه at all ("نامزد دریافت
     * 5 BAFTA Film Award") — same glueing risk, no wins clause. */
    private val NOM_ONLY_NO_JAYZE = Regex(
        """^(?:نامزد|کاندیدای|کاندید)\s+(?:دریافت\s+)?($NUMBER)\s+(\S.*)$"""
    )
    /** A plot ending with a bare quantifier ("… و ...\nیک بار") — the
     * orphaned-fragment class of item 3. */
    private val PLOT_ORPHAN_QUANTIFIER = Regex(
        """(?:$NUMBER|چند)\s+بار\s*$"""
    )

    @Before
    fun requireCensusData() {
        // Census data is a local harness input, not in the repo;
        // skip (not fail) where it is absent, e.g. CI.
        Assume.assumeTrue("census data not present", censusDir.isDirectory)
    }

    @Test
    fun awardsClassCensus() {
        val items = loadItems()
        var itemsWithAwards = 0
        var mixedNomWinsBefore = 0
        var nomOnlyNoJayze = 0
        var edgeConjunction = 0
        var awardsValues = 0
        val mixedExamples = mutableListOf<String>()
        val nomOnlyExamples = mutableListOf<String>()
        val edgeExamples = mutableListOf<String>()
        val otherShapes = mutableMapOf<String, Int>()
        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            val awards = parsed.fields.filter { it.label == "جوایز" }
            if (awards.isEmpty()) continue
            itemsWithAwards++
            for (field in awards) {
                awardsValues++
                val v = field.value.trim()
                // Round 42 sibling (Lawrence of Arabia): a جوایز value
                // starting or ending with a bare conjunction "و" is a
                // leftover joiner, never content.
                if (Regex("""^و\s|\sو$""").containsMatchIn(v)) {
                    edgeConjunction++
                    if (edgeExamples.size < 10) {
                        edgeExamples += "${item.type}:${item.id} ${item.title} | [$v]"
                    }
                }
                when {
                    MIXED_NOM_WINS.containsMatchIn(v) -> {
                        mixedNomWinsBefore++
                        if (mixedExamples.size < 10) {
                            mixedExamples += "${item.type}:${item.id} ${item.title} | [$v]"
                        }
                    }
                    NOM_ONLY_NO_JAYZE.containsMatchIn(v) && "جایزه" !in v &&
                        "برنده" !in v -> {
                        nomOnlyNoJayze++
                        if (nomOnlyExamples.size < 10) {
                            nomOnlyExamples += "${item.type}:${item.id} ${item.title} | [$v]"
                        }
                    }
                    else -> {
                        // Bucket the remaining shapes by their head
                        // words so a new garbled class shows up.
                        val head = v.split(Regex("\\s+")).take(3).joinToString(" ")
                        otherShapes[head] = (otherShapes[head] ?: 0) + 1
                    }
                }
            }
        }
        println("CENSUS42-AWARDS items=${items.size} itemsWithAwards=$itemsWithAwards awardsValues=$awardsValues")
        println("CENSUS42-AWARDS mixed nomination+wins without جایزه (Nosferatu shape)=$mixedNomWinsBefore")
        for (ex in mixedExamples) println("CENSUS42-AWARDS MIXED $ex")
        println("CENSUS42-AWARDS nomination-only with no جایزه and no wins=$nomOnlyNoJayze (informational only)")
        for (ex in nomOnlyExamples) println("CENSUS42-AWARDS NOM-ONLY $ex")
        println("CENSUS42-AWARDS جوایز values with a bare edge conjunction 'و' (Lawrence shape)=$edgeConjunction")
        for (ex in edgeExamples) println("CENSUS42-AWARDS EDGE-CONJ $ex")
        println("CENSUS42-AWARDS other shapes (top 15 heads):")
        for ((head, count) in otherShapes.entries.sortedByDescending { it.value }.take(15)) {
            println("CENSUS42-AWARDS   OTHER [$head] x$count")
        }
        assertEquals(
            "no جوایز value may keep the mixed nomination+wins shape " +
                "(the wins number glues to the award name in RTL); " +
                "examples=${mixedExamples.take(3)}",
            0, mixedNomWinsBefore
        )
        // The nom-only count is informational, not asserted: a bare
        // nomination with a Persian award name ("نامزد 1 “اسکار”",
        // Avengers: Infinity War) reads correctly, and round 20
        // deliberately preserves bare nominations — only a Latin
        // name in that shape would glue, and none is attested.
        assertEquals(
            "no جوایز value may start or end with a bare conjunction 'و'; " +
                "examples=${edgeExamples.take(3)}",
            0, edgeConjunction
        )
    }

    @Test
    fun plotOrphanQuantifierCensus() {
        val items = loadItems()
        var orphanPlots = 0
        val examples = mutableListOf<String>()
        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            if (parsed.plot.isBlank()) continue
            val tail = parsed.plot.trimEnd().takeLast(40)
            if (PLOT_ORPHAN_QUANTIFIER.containsMatchIn(parsed.plot.trimEnd())) {
                orphanPlots++
                if (examples.size < 10) {
                    examples += "${item.type}:${item.id} ${item.title} | plot tail=[...$tail]"
                }
            }
        }
        println("CENSUS42-AWARDS items=${items.size} plots ending with a bare quantifier=$orphanPlots")
        for (ex in examples) println("CENSUS42-AWARDS ORPHAN-PLOT $ex")
        assertEquals(
            "no plot may end with an orphaned quantifier fragment; " +
                "examples=${examples.take(3)}",
            0, orphanPlots
        )
    }

    /**
     * Informational: every raw line that reads as an awards listing
     * (a برنده/نامزد word plus جایزه), and where it landed — in a
     * جوایز field (extracted), intact inside the plot/about (left
     * as prose), or split (part in جوایز, part orphaned in the
     * plot). The vague-awards-prose rule (round 21) deliberately
     * leaves some lines as prose, so this test prints instead of
     * asserting; the asserted invariants are the two tests above.
     */
    @Test
    fun rawAwardsLinesDisposition() {
        val items = loadItems()
        val rawAwardsLine = Regex("""(برنده|نامزد|کاندیدای|کاندید)\b.*جایزه|جایزه.*(برنده|نامزد|کاندیدای|کاندید)""")
        var rawLines = 0
        var extracted = 0
        var inPlot = 0
        var split = 0
        var elsewhere = 0
        val splitExamples = mutableListOf<String>()
        val elsewhereExamples = mutableListOf<String>()
        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            val awardsJoined = parsed.fields.filter { it.label == "جوایز" }
                .joinToString(" ") { it.value }
            for (line in item.description.lines().map { it.trim() }.filter { it.isNotEmpty() }) {
                if (!rawAwardsLine.containsMatchIn(line)) continue
                rawLines++
                val digits = Regex("""[0-9۰-۹٠-٩]+""").findAll(line).map { it.value }.toList()
                val digitsInAwards = digits.all { d -> d in awardsJoined }
                val lineInPlot = line.take(40) in parsed.plot || parsed.plot.contains(line.take(25))
                val lineInAbout = parsed.about.contains(line.take(25))
                when {
                    digitsInAwards && digits.isNotEmpty() -> extracted++
                    lineInPlot || lineInAbout -> inPlot++
                    digits.isNotEmpty() && awardsJoined.isNotEmpty() -> {
                        split++
                        if (splitExamples.size < 10) {
                            splitExamples += "${item.type}:${item.id} ${item.title} | raw=[$line] | awards=[$awardsJoined] | plotTail=[...${parsed.plot.trimEnd().takeLast(60)}]"
                        }
                    }
                    else -> {
                        elsewhere++
                        if (elsewhereExamples.size < 10) {
                            elsewhereExamples += "${item.type}:${item.id} ${item.title} | raw=[$line] | awards=[$awardsJoined]"
                        }
                    }
                }
            }
        }
        println("CENSUS42-AWARDS-RAW items=${items.size} rawAwardsLines=$rawLines extracted=$extracted inPlotOrAbout=$inPlot split=$split elsewhere=$elsewhere")
        for (ex in splitExamples) println("CENSUS42-AWARDS-RAW SPLIT $ex")
        for (ex in elsewhereExamples) println("CENSUS42-AWARDS-RAW ELSEWHERE $ex")
    }
}
