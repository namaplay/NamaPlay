package com.namaplay.app.components

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.repository.embeddedQualitySizePairs
import com.namaplay.app.data.repository.normalizeQualityToken
import com.namaplay.app.data.repository.parseDescriptionQualitySizes
import com.namaplay.app.data.repository.qualityNumberOf
import com.namaplay.app.data.repository.qualityVariantRank
import org.json.JSONArray
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Round 42 — Collections census (quality/separator part) over the FRESH live sample (3,599 unique items,
 * hidden_files/round42/census/raw/, fetched 2026-12-09 ~23:44 +0330,
 * pages 1–60 movies + series, 1 duplicate skipped).
 *
 * 1. [qualityPillCensus] (item 4): counts the bare-size pills the
 *    pre-fix کیفیت card would render, mirroring its decision with
 *    the real matcher + the real source-restricted recovery +
 *    the real source-embedded fallback pairs. A size that survives
 *    all of that unclaimed is a bare-size pill before the fix;
 *    after the fix the rendering block is deleted, so the after
 *    count is 0 by construction — and the test asserts the routing
 *    invariant that makes that safe: every item with an unclaimed
 *    size has a حجم field holding the sizes, so nothing is dropped.
 *
 * 2. [trailingSeparatorAudit] (item 6): every parsed field value
 *    must not start/end with a list separator, hold a doubled
 *    separator, or hold a zero-width-only token (the "‌, mkv" class:
 *    a ZWNJ after the فرمت colon survived as its own part and the
 *    ", " join put a comma in front of mkv — displayed "mkv ,").
 *
 * 3. [noKholaseDetail] (item 3): informational — the items with no
 *    raw خلاصه block and whether the parser recovers a plot for them.
 */
class ParserRound42QualityCensusTest {

    private val censusDir: File
        get() = File(
            System.getProperty(
                "censusDir",
                "census-data/round42/raw"
            )
        )

    private data class CensusItem(
        val type: String,
        val id: Int,
        val title: String,
        val description: String,
        val sources: List<Source>
    )

    private fun loadItems(): List<CensusItem> {
        val items = mutableListOf<CensusItem>()
        val files = censusDir.listFiles()
            ?.filter { it.name.matches(Regex("""(movie|serie)_g\d+_p\d+\.json""")) }
            ?.sortedBy { it.name } ?: emptyList()
        var rows = 0
        val seenByGenre = mutableMapOf<Int, MutableSet<Pair<String, Int>>>()
        for (file in files) {
            val type = if (file.name.startsWith("movie")) "movie" else "serie"
            val genre = Regex("""_g(\d+)_""").find(file.name)
                ?.groupValues?.get(1)?.toIntOrNull() ?: -1
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                rows++
                seenByGenre.getOrPut(genre) { mutableSetOf() } +=
                    type to obj.optInt("id", -1)
                val srcArr = obj.optJSONArray("sources")
                val sources = mutableListOf<Source>()
                if (srcArr != null) {
                    for (j in 0 until srcArr.length()) {
                        val s = srcArr.getJSONObject(j)
                        sources += Source(
                            id = s.optInt("id", -1),
                            quality = s.optString("quality", ""),
                            type = s.optString("type", ""),
                            url = s.optString("url", "")
                        )
                    }
                }
                items += CensusItem(
                    type,
                    obj.optInt("id", -1),
                    obj.optString("title", ""),
                    obj.optString("description", ""),
                    sources
                )
            }
        }
        println("CENSUS42 files=${files.size} rows=$rows")
        val unique = items.distinctBy { it.type to it.id }
        println("CENSUS42 unique items=${unique.size} duplicates skipped=${items.size - unique.size}")
        for ((g, set) in seenByGenre.toSortedMap()) {
            println("CENSUS42-GENRE genre=$g unique=${set.size} " +
                "movies=${set.count { it.first == "movie" }} " +
                "series=${set.count { it.first == "serie" }}")
        }
        return unique
    }

    /**
     * Mirror of the pre-fix کیفیت-card decision (ExpandableTextSection
     * + DescriptionQualityCard, before the round-41 deletion of the
     * bare-size pill block): returns how many bare-size pills the
     * card would render for this item.
     */
    private fun bareSizePillsBefore(item: CensusItem): Int {
        val parsed = parseDescriptionSections(item.description)
        val sizes = parseDescriptionQualitySizes(item.description)
        // Source-restricted recovery, same rule as the section
        // composable (and withDescriptionSizes): restrict the
        // mismatch tokens to qualities the sources actually carry,
        // zip only when the counts then agree.
        var pairs = sizes.pairs
        if (pairs.isEmpty() && sizes.mismatchTokens.isNotEmpty() &&
            sizes.mismatchSizes.isNotEmpty()
        ) {
            val sourceNumbers = item.sources
                .mapNotNull { qualityNumberOf(it.quality) }.toSet()
            val restricted = sizes.mismatchTokens
                .filter { qualityNumberOf(it) in sourceNumbers }
                .distinctBy { normalizeQualityToken(it) }
            if (restricted.size == sizes.mismatchSizes.size) {
                val ordered = restricted.withIndex().sortedWith(
                    compareBy(
                        { qualityNumberOf(it.value)?.toIntOrNull() ?: Int.MAX_VALUE },
                        { qualityVariantRank(it.value) },
                        { it.index }
                    )
                )
                val sortedSizes = sizes.mismatchSizes.sortedBy { it.bytes }
                pairs = ordered.zip(sortedSizes).map { (indexed, size) ->
                    com.namaplay.app.data.repository.QualitySizePair(indexed.value, size)
                }
            }
        }
        // Sizes already shown on a quality-led pill (description
        // pairs, recovery pairs, source-embedded fallback pairs)
        // are not rendered again as bare pills.
        val sizedPills = pairs + item.sources.embeddedQualitySizePairs()
        val shownUnmatched = sizes.unmatchedSizes.filter { unmatched ->
            sizedPills.none { (_, pillSize) ->
                pillSize.bytes == unmatched.bytes &&
                    pillSize.maxBytes == unmatched.maxBytes
            }
        }
        if (shownUnmatched.isEmpty()) return 0
        // The card shows only when its کیفیت/حجم field is present.
        val hasQualityField = parsed.fields.any { it.isQuality }
        val hasVolumeField = parsed.fields.any { it.isVolume }
        val hasFoldedSizesPreFix = pairs.isNotEmpty() ||
            sizes.unmatchedSizes.isNotEmpty() || sizes.sharedRange != null
        val showCard = hasQualityField || (hasFoldedSizesPreFix && hasVolumeField)
        return if (showCard) shownUnmatched.size else 0
    }

    @Before
    fun requireCensusData() {
        // Census data is a local harness input, not in the repo;
        // skip (not fail) where it is absent, e.g. CI.
        Assume.assumeTrue("census data not present", censusDir.isDirectory)
    }

    @Test
    fun qualityPillCensus() {
        val items = loadItems()
        var itemsWithPairs = 0
        var itemsWithSharedRange = 0
        var itemsWithUnmatched = 0
        var itemsTokensEmpty = 0
        var itemsCountMismatch = 0
        var barePillsBefore = 0
        var itemsWithBarePillsBefore = 0
        val noVolumeHome = mutableListOf<String>()
        val mismatchExamples = mutableListOf<String>()
        for (item in items) {
            val sizes = parseDescriptionQualitySizes(item.description)
            if (sizes.pairs.isNotEmpty()) itemsWithPairs++
            if (sizes.sharedRange != null) itemsWithSharedRange++
            if (sizes.unmatchedSizes.isEmpty()) continue
            itemsWithUnmatched++
            if (sizes.mismatchTokens.isEmpty()) itemsTokensEmpty++
            else {
                itemsCountMismatch++
                if (mismatchExamples.size < 8) {
                    mismatchExamples += "${item.type}:${item.id} ${item.title} " +
                        "tokens=${sizes.mismatchTokens} sizes=${sizes.mismatchSizes.size}"
                }
            }
            val bare = bareSizePillsBefore(item)
            if (bare > 0) {
                barePillsBefore += bare
                itemsWithBarePillsBefore++
                // Post-fix routing invariant: the sizes must have a
                // حجم field to land in, or the fix would drop them.
                val parsed = parseDescriptionSections(item.description)
                if (parsed.fields.none { it.isVolume }) {
                    noVolumeHome += "${item.type}:${item.id} ${item.title} " +
                        "unmatched=${sizes.unmatchedSizes}"
                }
            }
        }
        println("CENSUS42-QUALITY items=${items.size}")
        println("CENSUS42-QUALITY items with matched pairs=$itemsWithPairs")
        println("CENSUS42-QUALITY items with sharedRange=$itemsWithSharedRange")
        println("CENSUS42-QUALITY items with unmatchedSizes=$itemsWithUnmatched " +
            "(tokens-empty=$itemsTokensEmpty count-mismatch=$itemsCountMismatch)")
        println("CENSUS42-QUALITY bare-size pills BEFORE=$barePillsBefore " +
            "on $itemsWithBarePillsBefore items")
        println("CENSUS42-QUALITY bare-size pills AFTER=0 (bare-pill block deleted; " +
            "sizes route to the حجم card)")
        println("CENSUS42-QUALITY items with bare pills but NO حجم field (routing hole)=${noVolumeHome.size}")
        for (ex in mismatchExamples) println("CENSUS42-QUALITY MISMATCH $ex")
        for (ex in noVolumeHome.take(10)) println("CENSUS42-QUALITY NO-VOLUME-HOME $ex")
        assertTrue(
            "every item with bare-size pills must have a حجم field to route the sizes to; " +
                "holes=${noVolumeHome.size} e.g. ${noVolumeHome.take(3)}",
            noVolumeHome.isEmpty()
        )
    }

    @Test
    fun trailingSeparatorAudit() {
        val items = loadItems()
        // A list separator at the value edge, a doubled separator,
        // or a part that is only zero-width chars (the "‌, mkv"
        // class: ZWNJ survived the split and the join put a comma
        // in front of the value). "+" is NOT in the edge set: it is
        // part of brand names ("Disney+", "Apple TV+") — only a
        // DETACHED "+" (whitespace beside it: "… 3.5 گیگابایت +")
        // is a dangling list joiner.
        val edgeSep = Regex("""^[،,؛;|/]|[،,؛;|/]$""")
        val detachedPlus = Regex("""^\+(?=\s)|(?<=\s)\+$""")
        val doubledSep = Regex("""[،,؛;]\s*[،,؛;]""")
        val zeroWidthOnlyPart = Regex("""(^|[\s،,؛;/])[\u200B\u200C\u200D\uFEFF]+($|[\s،,؛;/])""")
        val findings = mutableMapOf<String, MutableList<String>>()
        val counts = mutableMapOf<String, Int>()
        val countsByLabel = mutableMapOf<String, MutableMap<String, Int>>()
        fun record(cls: String, item: CensusItem, label: String, value: String, matched: String? = null) {
            counts[cls] = (counts[cls] ?: 0) + 1
            val byLabel = countsByLabel.getOrPut(cls) { mutableMapOf() }
            byLabel[label] = (byLabel[label] ?: 0) + 1
            val list = findings.getOrPut(cls) { mutableListOf() }
            if (list.size < 10) {
                list += "${item.type}:${item.id} ${item.title} | [$label]=<${value.take(90)}> " +
                    (if (matched != null) "matched=<$matched> " else "") +
                    "codes=${value.map { "U+%04X".format(it.code) }.take(24)}"
            }
        }
        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            for (field in parsed.fields) {
                val v = field.value
                if (v.isBlank()) continue
                edgeSep.find(v.trim())?.let { record("edge-separator", item, field.label, v, it.value) }
                detachedPlus.find(v.trim())?.let { record("detached-plus", item, field.label, v, it.value) }
                doubledSep.find(v)?.let { record("doubled-separator", item, field.label, v, it.value) }
                zeroWidthOnlyPart.find(v)?.let { record("zero-width-only-part", item, field.label, v, it.value) }
            }
            if (parsed.plot.isNotBlank()) {
                // Plot prose is sentences, not a joined list — only
                // the zero-width-only-token class applies (a stray
                // "‌," inside prose would display as a lone comma).
                zeroWidthOnlyPart.find(parsed.plot)?.let {
                    val start = maxOf(0, it.range.first - 20)
                    val end = minOf(parsed.plot.length, it.range.last + 21)
                    record(
                        "zero-width-only-part-plot", item, "@@plot@@",
                        parsed.plot.substring(start, end), it.value
                    )
                }
            }
        }
        var total = 0
        for ((cls, count) in counts) {
            println("CENSUS42-SEP class=$cls count=$count byLabel=${countsByLabel[cls]}")
            for (ex in findings[cls].orEmpty()) println("CENSUS42-SEP   $ex")
            total += count
        }
        println("CENSUS42-SEP total findings=$total")
        assertTrue(
            "no field value may start/end with a list separator, hold a doubled separator, " +
                "or hold a zero-width-only part; classes=${findings.keys}",
            findings.isEmpty()
        )
    }

    @Test
    fun noKholaseDetail() {
        // Informational only (no assert): which of the items with no
        // raw خلاصه block get a plot from unlabeled prose, and which
        // stay blank (junk rows / genuinely plot-less items).
        val items = loadItems()
        val labels = knownLabelsForDetail()
        var without = 0
        for (item in items) {
            if (hasRawKholase(item.description, labels)) continue
            without++
            val parsed = parseDescriptionSections(item.description)
            println(
                "CENSUS42-NOKHOLASE ${item.type}:${item.id} ${item.title} " +
                    "plotBlank=${parsed.plot.isBlank()} plotLen=${parsed.plot.length} " +
                    "aboutLen=${parsed.about.length} fields=${parsed.fields.map { it.label }}"
            )
        }
        println("CENSUS42-NOKHOLASE total without raw خلاصه=$without / ${items.size}")
    }

    // Minimal copies of the round-40 census helpers, for the detail
    // test only (whitelist + خلاصه detection, same rules).
    private fun knownLabelsForDetail(): Set<String> {
        val file = File(censusDir, "label_freq.json")
            .takeIf { it.exists() } ?: File(censusDir.parentFile, "label_freq.json")
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        val out = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val entry = arr.getJSONArray(i)
            if (entry.getInt(1) >= 5) out += normDetail(entry.getString(0))
        }
        return out
    }

    private fun normDetail(text: String): String {
        val digits = text.map { ch ->
            when (ch) {
                in '۰'..'۹' -> '0' + (ch - '۰')
                in '٠'..'٩' -> '0' + (ch - '٠')
                else -> ch
            }
        }.joinToString("")
        return digits.replace("\u0640", "")
            .replace('‌', ' ').replace('ٔ', ' ')
            .replace('\u200D', ' ')
            .replace(Regex("""[-–—/:,،.+]"""), " ")
            .lowercase()
            .filter { it.isLetterOrDigit() || it.isWhitespace() }
            .replace(Regex("\\s+"), " ").trim()
    }

    private fun isLabelLineDetail(line: String, labels: Set<String>): Boolean {
        val colon = line.indexOfFirst { it == ':' || it == '：' }
        if (colon <= 0) return false
        val pre = normDetail(line.substring(0, colon))
        return pre in labels || pre.startsWith("خلاصه")
    }

    private fun hasRawKholase(description: String, labels: Set<String>): Boolean {
        val lines = description.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for ((idx, line) in lines.withIndex()) {
            val colon = line.indexOfFirst { it == ':' || it == '：' }
            if (colon <= 0) continue
            val pre = normDetail(line.substring(0, colon))
            if (!pre.startsWith("خلاصه")) continue
            if (line.substring(colon + 1).trim().isNotEmpty()) return true
            for (j in idx + 1 until lines.size) {
                val next = lines[j]
                if (isLabelLineDetail(next, labels)) break
                if (next.isNotEmpty()) return true
            }
            return false
        }
        return false
    }
}
