package com.namaplay.app.components

import com.namaplay.app.data.repository.dedupeRepeatedFaTitle
import com.namaplay.app.data.repository.isNearDuplicateFaTitle
import com.namaplay.app.data.repository.isNearFaTitleToken
import org.json.JSONArray
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Round 40 — catalogue-wide census over Worker B's live sample
 * (3,600 newest items, hidden_files/round40/census/raw/).
 *
 * Two checks in one pass over every item (dedupe by (type, id)):
 *
 * 1. [plotCensus] (Worker B §6 spec): an item whose raw description
 *    has a خلاصه block with text must not end up with a blank parsed
 *    plot. Target: 0 failures.
 *
 * 2. [lineAccounting] (Jason's round-40 governing rule: no information
 *    lost or displayed wrong anywhere in the app): EVERY raw
 *    description line must end up shown as a field value, in the plot,
 *    in the about card, in a note, or be explained as genuinely
 *    redundant (exact duplicate, navigation chrome, the sanctioned
 *    bare "لینک IMDb" fragment, separator lines). A line whose
 *    substantive content appears nowhere is UNACCOUNTED; unaccounted
 *    lines are grouped into shape classes with affected-item counts.
 *    A line shown only under the WRONG label is flagged separately
 *    (wrong-field), as is a field value that reads as the wrong kind
 *    of content (wrong-display scan: a sentence in a نام card, a
 *    language glued into a date card, …).
 *
 * Normalisation for the shown-ness check mirrors what the parser
 * does: tatweel stripped, ZWNJ/ZWJ -> space, Persian/Arabic-Indic
 * digits -> ASCII, punctuation dropped, whitespace collapsed. A
 * value legitimately split across two cards (زبان + subtitle parts,
 * country + network) counts as shown: the check is token-based
 * (every substantive token of the line's content must appear
 * somewhere in the shown text), with a whole-content substring
 * fast path.
 */
class ParserCatalogueCensusTest {

    private val censusDir: File
        get() = File(
            System.getProperty(
                "censusDir",
                "census-data/round40/raw"
            )
        )

    /** Normalise for content comparison (see class KDoc). Separators
     * that join tokens in the raw text ("720------1080", "8.0/10",
     * "Jirou,Kanabun", "Parivarik ManuRanjan") become spaces FIRST,
     * so they tokenise the same way the parser splits them ("720
     * 1080", "8.0/10" -> "8 0 10" on both sides, "Jirou Kanabun",
     * "Manu Ranjan"); dropping them would glue two tokens into one
     * phantom token. The camelCase split mirrors
     * splitConcatenatedLatinNames. The word replaces mirror the
     * parser's own normalisations (normalizeSubtitlePart): "فارسی"
     * is shown as "پارسی", the provider typo "جسبیده" is shown as
     * "چسبیده" — written with escapes so the Yeh is U+06CC. */
    private fun norm(text: String): String {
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
            // Mirror the parser's rating parse: a rating glued as
            // "7.110" is 7.1/10 ("امتیاز فیلم: 7.110", Swordsman
            // II), not the number 7110.
            .replace(Regex("""(\d)\.(\d)10(?!\d)"""), "$1.$2/10")
            // Round 57 (census): mirror the parser's glued
            // tag/number and codec splits (round 43: the کیفیت
            // card stores only the display tokens, space-joined —
            // "720x265" is shown as the pill "720 x265" /
            // «۷۲۰ x۲۶۵», "BluRay480" as "BluRay 480"). This
            // harness predates that parser change, so every
            // 720x265/1080x265 line read as unaccounted although
            // the quality is shown. Both sides go through norm(),
            // so a genuinely dropped quality/codec still misses.
            .replace(Regex("""(?i)(bluray|brrip|web-?dl|webrip|hdrip|fullhd|fulldh|dvdrip)(\d{3,4})"""), "$1 $2")
            .replace(Regex("""(?i)(\d{3,4})(fullhd|fulldh|bluray|brrip|web-?dl|hd)"""), "$1 $2")
            .replace(Regex("""(?i)(\d+)x(\d+)"""), "$1 x$2")
            .replace(Regex("""[-–—/:,،.+]"""), " ")
            .replace(Regex("""([a-z])([A-Z])"""), "$1 $2")
            .replace("\u0641\u0627\u0631\u0633\u06cc", "\u067e\u0627\u0631\u0633\u06cc")
            .replace("\u062c\u0633\u0628\u06cc\u062f\u0647", "\u0686\u0633\u0628\u06cc\u062f\u0647")
            .lowercase()
            .filter { it.isLetterOrDigit() || it.isWhitespace() }
            .replace(Regex("\\s+"), " ").trim()
    }

    private fun tokens(text: String): List<String> =
        norm(text).split(' ').filter { it.isNotEmpty() }

    /** Tokens that carry no information on their own. */
    private val stopwords = setOf(
        "و", "در", "به", "از", "که", "را", "این", "آن", "با", "برای",
        "است", "می", "ها", "های", "یا", "تا", "هم", "یک", "بر", "روی",
        "زیر", "پس", "چون", "اگر", "اما", "همچنین", "بود", "شد", "شده",
        "کنید", "سرچ", "جستجو", "تماشای", "قسمت", "دیگر",
        // Round 57 (census): "ve" is the Turkish cast-list
        // conjunction ("Gökhan Korkusuz ve Redife Zerener") — the
        // parser splits the list on it, so it is not shown.
        "ve"
    )

    private fun substantiveTokens(text: String): List<String> =
        tokens(text).filter { it.length > 1 && it !in stopwords }

    /** Known labels from label_freq.json (Worker B census), normalised.
     * The file lives in the census dir, one level above raw/.
     * Only labels occurring >= 5 times count (Worker B's whitelist):
     * the raw per-line label frequency also contains one-off "labels"
     * that are really plot prose with an early colon ("تیلر پری:
     * یافتن شادی…"), and treating those as labels makes the خلاصه
     * detector stop at the plot's first line (30 items undercounted
     * before this filter). */
    private fun knownLabels(): Set<String> {
        val file = File(censusDir, "label_freq.json")
            .takeIf { it.exists() }
            ?: File(censusDir.parentFile, "label_freq.json")
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        val out = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val entry = arr.getJSONArray(i)
            if (entry.getInt(1) >= 5) out += norm(entry.getString(0))
        }
        return out
    }

    private data class CensusItem(
        val type: String,
        val id: Int,
        val title: String,
        val description: String
    )

    private fun loadItems(): List<CensusItem> {
        val items = mutableListOf<CensusItem>()
        val files = censusDir.listFiles()
            ?.filter { it.name.matches(Regex("""(movie|serie)_p\d+\.json""")) }
            ?.sortedBy { it.name } ?: emptyList()
        var rows = 0
        for (file in files) {
            val type = if (file.name.startsWith("movie")) "movie" else "serie"
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                rows++
                items += CensusItem(
                    type,
                    obj.optInt("id", -1),
                    obj.optString("title", ""),
                    obj.optString("description", "")
                )
            }
        }
        println("CENSUS files=${files.size} rows=$rows")
        val unique = items.distinctBy { it.type to it.id }
        println("CENSUS unique items=${unique.size} duplicates skipped=${items.size - unique.size}")
        return unique
    }

    /** A line is a label line iff its pre-colon text is a known label
     * (whitelist from label_freq.json). NEVER merely "contains a
     * colon": plot prose frequently contains an early colon
     * ("تیلر پری: یافتن شادی…") and a naive colon check misclassifies
     * it as a label (Worker B §4 first-pass bug). The خلاصه prefix
     * clause catches rare خلاصه variants below the >= 5 threshold
     * ("خلاصه ی داستان"); there is deliberately NO درباره prefix
     * clause — a plot line starting "درباره‌ی دختری…" with a colon
     * later in the sentence (Doctor Bahu, serie 33680) is prose,
     * not a label, and the prefix clause misread it (the one-item
     * gap vs Worker B's 3,591). */
    private fun isLabelLine(line: String, labels: Set<String>): Boolean {
        val colon = line.indexOfFirst { it == ':' || it == '：' }
        if (colon <= 0) return false
        val pre = norm(line.substring(0, colon))
        return pre in labels || pre.startsWith("خلاصه")
    }

    /** Raw خلاصه block with text (Worker B §6): some line's label
     * starts with خلاصه AND there is non-empty text after the colon
     * on that line OR on a following non-empty line before the next
     * label line. */
    private fun hasRawKholase(description: String, labels: Set<String>): Boolean {
        val lines = description.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for ((idx, line) in lines.withIndex()) {
            val colon = line.indexOfFirst { it == ':' || it == '：' }
            if (colon <= 0) continue
            val pre = norm(line.substring(0, colon))
            if (!pre.startsWith("خلاصه")) continue
            if (line.substring(colon + 1).trim().isNotEmpty()) return true
            for (j in idx + 1 until lines.size) {
                val next = lines[j]
                if (isLabelLine(next, labels)) break
                if (next.isNotEmpty()) return true
            }
            return false
        }
        return false
    }

    @Before
    fun requireCensusData() {
        // Census data is a local harness input, not in the repo;
        // skip (not fail) where it is absent, e.g. CI.
        Assume.assumeTrue("census data not present", censusDir.isDirectory)
    }

    @Test
    fun plotCensus() {
        val labels = knownLabels()
        val items = loadItems()
        var withKholase = 0
        var withoutKholase = 0
        var noKholaseButPlot = 0
        var noKholaseAndBlankPlot = 0
        val failures = mutableListOf<String>()
        val failureExamples = mutableListOf<String>()
        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            if (hasRawKholase(item.description, labels)) {
                withKholase++
                if (parsed.plot.isBlank()) {
                    failures += "${item.type}:${item.id} ${item.title}"
                    if (failureExamples.size < 10) {
                        val rawKholase = item.description.lines()
                            .firstOrNull { norm(it).startsWith("خلاصه") }
                            ?.take(80) ?: ""
                        failureExamples += "${item.type}:${item.id} ${item.title} " +
                            "raw=<$rawKholase…> plotLen=${parsed.plot.length} " +
                            "aboutLen=${parsed.about.length} " +
                            "fields=${parsed.fields.map { it.label }}"
                    }
                }
            } else {
                withoutKholase++
                if (parsed.plot.isNotBlank()) noKholaseButPlot++ else noKholaseAndBlankPlot++
            }
        }
        println("CENSUS items with raw خلاصه block + text=$withKholase")
        println("CENSUS items with no raw خلاصه=$withoutKholase")
        println("CENSUS items with raw خلاصه but blank parsed plot=${failures.size}")
        println("CENSUS (info) no raw خلاصه but parsed plot non-blank=$noKholaseButPlot")
        println("CENSUS (info) no raw خلاصه and blank parsed plot=$noKholaseAndBlankPlot")
        for (ex in failureExamples) println("CENSUS FAILURE $ex")
        assertTrue(
            "parsed plot must be non-blank for every item with a raw خلاصه block; " +
                "failures=${failures.size} e.g. $failureExamples",
            failures.isEmpty()
        )
    }

    /** Canonical label for a raw label, mirroring
     * canonicalDescriptionLabel (only the renames; anything else
     * keeps its own label). Input and keys are [norm]ed (ZWNJ ->
     * space, Latin lowercased, Persian digits -> ASCII), so the
     * lookup matches the parser's canonicalisation. */
    private fun canonicalLabel(rawNormed: String): String = when (rawNormed) {
        "زمان", "زمان فیلم", "مدت فیلم", "پخش" -> "مدت زمان"
        "سال ساخت", "انتشار" -> "سال انتشار"
        "کشور سازنده", "محصول" -> "محصول کشور"
        "امتیاز در imdb", "امتیاز انیمیشن", "امتیاز imdb",
        "امتیاز imdb از 10", "امتیاز انیمه",
        "امتیاز مجموعه" -> "امتیاز"
        "تعداد قسمت", "تعداد قمست ها" -> "تعداد قسمت ها"
        "موسیقی متن اورجینال" -> "موسیقی متن"
        "ژانر فیلم", "ژانر (موضوع)", "ژانر سریال", "ژانرها", "ژانرهای" -> "ژانر"
        "تاریخ اکران" -> "تاریخ انتشار"
        "زبان فیلم", "زبان سریال", "شامل زبان", "زیرنویس فارسی" -> "زبان"
        "سازندگان" -> "سازندگان سریال"
        "تهیه کنندگان" -> "تهیه کننده"
        "گویندگان" -> "عوامل دوبلاژ"
        "انیمیشن" -> "نام"
        "فیلک" -> "فیلم"
        "مدت زمان هر قسمت", "مدت زمان تقریبی هر قسمت",
        "مدت زمان فیلم", "مدت زمان سریال" -> "مدت زمان"
        "افتخارات", "اسامی برندگان", "جوایز کسب شده" -> "جوایز"
        "نام انگلیسی", "نام انگلیسی سریال", "نام ترکی" -> "نام اصلی"
        "نام مجموعه", "نام چینی", "نام تایلندی", "نام ژاپنی",
        "نام اسپانیایی", "نام دیگر برنامه", "نام دیگر",
        "نام دیگر مستند", "نام مینی سریال" -> "نام"
        "نام پارسی انیمه", "نام پارسی مینی سریال" -> "نام پارسی"
        "نام اصلی مینی سریال" -> "نام اصلی"
        "شبکه های پخش کننده", "کانال", "محصول شبکه" -> "شبکه"
        "داستان سریال" -> "داستان"
        "کیفیت ویدئو", "کیفیت ویدیو" -> "کیفیت"
        "سال شروع پخش", "شروع پخش" -> "تاریخ انتشار"
        "زیرنویس پارسی" -> "زیرنویس"
        "شرکت سازنده" -> "شرکت تولید"
        "خلاصه برنامه" -> "خلاصه"
        "درباره برنامه" -> "درباره"
        "روز پحش" -> "روز پخش"
        "نوع فیلم" -> "نوع"
        "حجم آن" -> "حجم"
        "بازیگران اصلی" -> "بازیگران"
        "نقش های مکمل", "نقش‌های مکمل" -> "سایر بازیگران"
        "توضیحات بیشتر" -> "توضیحات"
        "سایر عنایون", "دیگر عناوین" -> "سایر عناوین"
        else -> rawNormed
    }

    /** Labels whose value may legitimately land in more than one card.
     * [content] is the raw value, needed for the روز/وضعیت split: a
     * status sentence under a روز label belongs in a وضعیت card. */
    private fun correctLabelsFor(rawLabel: String, content: String = ""): Set<String> {
        val canon = canonicalLabel(rawLabel)
        return when {
            canon == "زبان" -> setOf("زبان", "زیرنویس و دوبله", "زیرنویس", "دوبله")
            canon == "محصول کشور" || canon == "کشور" ->
                setOf("محصول کشور", "کشور", "شبکه")
            canon == "زیرنویس" || canon == "دوبله" ->
                setOf("زیرنویس و دوبله", "زیرنویس", "دوبله")
            // A status sentence under a روز label ("روز پخش: به
            // پایان رسیده است") belongs in a وضعیت card — the parser
            // moves it there (round 40), so any وضعیت holder is
            // correct for it; a real airing day stays under روز.
            canon == "روز پخش" || canon == "روز های پخش" -> {
                val c = norm(content)
                if (STATUS_SENTENCE_WORDS.any { it in c }) {
                    setOf("وضعیت", "وضعیت سریال", "وضعیت مینی سریال", "وضعیت انیمیشن", "وضعیت پخش")
                } else setOf("روز پخش", "روز های پخش")
            }
            // All وضعیت labels are one family: the parser keeps the
            // first of several same-value وضعیت lines, so "وضعیت
            // سریال: به پایان رسیده است" held by [وضعیت پخش] is
            // correct, not a wrong field.
            canon.startsWith("وضعیت") ->
                setOf("وضعیت", "وضعیت سریال", "وضعیت مینی سریال", "وضعیت انیمیشن", "وضعیت پخش")
            // All نام cards are one family for this check: the
            // parser deliberately relocates a Latin-only نام پارسی
            // value to نام اصلی (round 21 E — the Persian name is
            // missing, the Latin title IS the original title), so
            // "نام پارسی: Breeder" held by [نام اصلی] is correct,
            // not a wrong field.
            canon.startsWith("نام") -> setOf("@@name@@")
            canon.startsWith("خلاصه") || canon == "داستان" || canon == "توضیحات" ->
                setOf("@@plot@@")
            canon.startsWith("درباره") -> setOf("@@about@@")
            else -> setOf(canon)
        }
    }

    /** Words that make a value a status sentence rather than an
     * airing day ("روز پخش: به پایان رسیده است"). */
    private val STATUS_SENTENCE_WORDS = setOf(
        "پایان", "اتمام", "تمدید", "در حال پخش", "درحال پخش",
        "کنسل", "ادامه دارد", "پخش شده"
    )

    /** Lines the parser is sanctioned to drop (explained, not loss):
     * the bare "720x264 زیرنویس" fragment that continues a
     * link-navigation chrome line, the bare "لینک IMDb" fragment, and
     * format-only prose (fully represented by the فرمت card the
     * parser builds from it). Link-navigation lines themselves
     * ("لینک اول از سمت راست: کیفیت 720 دوبله") are NOT sanctioned
     * here: their quality/subtitle tokens must be shown by the real
     * کیفیت line, and the accounting check verifies exactly that. */
    private fun isSanctionedDrop(line: String): Boolean {
        val t = line.trim()
        if (Regex("""^\d+x\d+\s+زیرنویس\s*$""").matches(t)) return true
        if (Regex("""^لینک\s+IMDb\s*$""", RegexOption.IGNORE_CASE).matches(t)) return true
        if (Regex("""^.*دارای\s+فرمت\s+(ام پی فور|ام کی وی|mp4|mkv)\b.*$""").containsMatchIn(t)) return true
        return false
    }

    private fun isSeparatorLine(line: String): Boolean =
        line.all { it.isWhitespace() || it in "~-_=—–*ـ.،," } && line.length >= 3

    @Test
    fun lineAccounting() {
        val labels = knownLabels()
        val items = loadItems()
        var totalLines = 0
        var accounted = 0
        var redundantDuplicate = 0
        var skippedSeparator = 0
        var skippedHeading = 0
        var skippedSanctioned = 0
        val unaccountedByClass = mutableMapOf<String, MutableList<String>>()
        val unaccountedCounts = mutableMapOf<String, Int>()
        val wrongField = mutableListOf<String>()
        val wrongFieldGroups = mutableMapOf<String, MutableList<String>>()
        val wrongFieldGroupCounts = mutableMapOf<String, Int>()
        val wrongDisplay = mutableListOf<String>()

        fun recordWrongField(item: CensusItem, line: String, pattern: String) {
            val entry = "${item.type}:${item.id} ${item.title} | <${line.take(80)}>"
            wrongField += "$entry held by $pattern"
            wrongFieldGroupCounts[pattern] =
                (wrongFieldGroupCounts[pattern] ?: 0) + 1
            val list = wrongFieldGroups.getOrPut(pattern) { mutableListOf() }
            if (list.size < 3) list += entry
        }

        fun recordUnaccounted(cls: String, item: CensusItem, line: String, detail: String) {
            unaccountedCounts[cls] = (unaccountedCounts[cls] ?: 0) + 1
            val list = unaccountedByClass.getOrPut(cls) { mutableListOf() }
            if (list.size < 25) {
                list += "${item.type}:${item.id} ${item.title} | <${line.take(110)}> $detail"
            }
        }

        for (item in items) {
            val parsed = parseDescriptionSections(item.description)
            val shownNorm = norm(
                (parsed.fields.map { it.value } + parsed.plot + parsed.about)
                    .joinToString(" ")
            )
            // Field LABELS count as shown too: a line's label words
            // ("نام اصلی" in the Sheep Detectives search-hint line)
            // are displayed as the card heading, not as a value —
            // only the value tokens can be lost.
            val shownTokens = (shownNorm.split(' ') +
                parsed.fields.map { norm(it.label) }.flatMap { it.split(' ') })
                .filter { it.isNotEmpty() }.toSet()
            val fieldTokensByLabel: Map<String, Set<String>> =
                parsed.fields.groupBy({ it.label }, { norm(it.value) })
                    .mapValues { (_, values) ->
                        values.joinToString(" ").split(' ')
                            .filter { it.isNotEmpty() }.toSet()
                    }
            val plotTokens = tokens(parsed.plot).toSet()
            val aboutTokens = tokens(parsed.about).toSet()

            // Wrong-display scan (content shown, but as the wrong kind).
            for (field in parsed.fields) {
                val v = field.value
                if (field.label.startsWith("نام") && v.length > 60 &&
                    Regex(""" است که | می‌شود| می‌شد| می‌کند| می‌کنند| می‌کرد| است\.|\.\s""")
                        .containsMatchIn(v)
                ) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | sentence in نام card [${field.label}]=<${v.take(80)}…>"
                }
                // Round 40: a نام value that is just a year ("2017"
                // for the film "11") lost the title to the
                // leading-digit strip.
                if (field.label.startsWith("نام") &&
                    Regex("""^(?:19|20)\d{2}$""").matches(norm(v))
                ) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | نام value is just a year [${field.label}]=<${v.take(80)}>"
                }
                if ((field.label.startsWith("تاریخ") || field.label.startsWith("سال")) &&
                    Regex("""انگلیسی|فارسی|دوبله|زیرنویس""").containsMatchIn(v)
                ) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | language/sub in date card [${field.label}]=<${v.take(80)}…>"
                }
                if (field.label == "زبان" && Regex("""\b(19|20)\d{2}\b""").containsMatchIn(v)) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | year in زبان card [${field.label}]=<${v.take(80)}…>"
                }
            }

            // Round 40: a نام value that lost its leading number
            // ("68 Whiskey" -> "Whiskey", "23 000 Lives" -> "000
            // Lives"): the number may survive elsewhere (plot,
            // year), so the token check below cannot see it — but
            // the NAME is still wrong.
            for (rawLine in item.description.lines()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                val colon = line.indexOfFirst { it == ':' || it == '：' }
                if (colon <= 0) continue
                if (!norm(line.substring(0, colon).trim()).startsWith("نام")) continue
                val first = tokens(line.substring(colon + 1).trim()).firstOrNull()
                    ?: continue
                if (!first.all { it.isDigit() }) continue
                val nameValues = parsed.fields.filter { it.label.startsWith("نام") }
                    .map { norm(it.value) }
                if (nameValues.none { first in it.split(' ') }) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | نام lost leading number [$first]: <${line.take(80)}>"
                }
            }

            val seenLines = mutableSetOf<String>()
            for (rawLine in item.description.lines()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                totalLines++
                if (isSeparatorLine(line)) {
                    skippedSeparator++
                    continue
                }
                val nline = norm(line)
                if (nline.isEmpty()) {
                    skippedSeparator++
                    continue
                }
                val isDup = !seenLines.add(nline)

                // Split a label-ish line: short pre-colon text.
                val colon = line.indexOfFirst { it == ':' || it == '：' }
                var rawLabel: String? = null
                var content: String = line
                var shape: String
                if (colon > 0) {
                    val pre = line.substring(0, colon).trim()
                    val preNorm = norm(pre)
                    val preWords = preNorm.split(' ').size
                    if (preNorm.length <= 40 && preWords <= 6) {
                        rawLabel = pre
                        content = line.substring(colon + 1).trim()
                        shape = if (preNorm in labels || preNorm.startsWith("خلاصه") ||
                            preNorm.startsWith("درباره")
                        ) "known-label" else "unknown-label"
                    } else {
                        shape = "bare-prose"
                    }
                } else if (nline in labels) {
                    // Bare heading line with no colon and no value
                    // ("خلاصه سریال" on its own line, Dark Machine):
                    // the prose that follows is the plot.
                    skippedHeading++
                    continue
                } else if (line.length <= 60) {
                    // Colon-less label prefix ("کیفیت 480------720",
                    // "زیرنویس اختصاصی"): the label word is the
                    // heading, the rest is the content. Longest
                    // match first ("نام اصلی" before "نام"). Only
                    // for short lines — a prose line that happens
                    // to start with a label word ("فیلم خوبی
                    // است…") keeps its full text.
                    val prefix = labels.filter { nline.startsWith("$it ") }
                        .maxByOrNull { it.length }
                    if (prefix != null) {
                        rawLabel = prefix
                        content = nline.substring(prefix.length).trim()
                        shape = "known-label"
                    } else {
                        shape = "bare-short"
                    }
                } else {
                    shape = "bare-prose"
                }

                val contentTokens = substantiveTokens(content)
                if (contentTokens.isEmpty()) {
                    // Label-only heading ("خلاصه داستان:", "درباره
                    // فیلم:") — its prose follows on the next line.
                    skippedHeading++
                    continue
                }
                if (isSanctionedDrop(line)) {
                    skippedSanctioned++
                    continue
                }
                val contentNorm = norm(content)
                val shownWhole = contentNorm.isNotEmpty() && contentNorm in shownNorm
                val missing = contentTokens.filter { it !in shownTokens }
                if (shownWhole || missing.isEmpty()) {
                    if (isDup) redundantDuplicate++ else accounted++
                    // Wrong-field: shown, but not under the right label.
                    if (rawLabel != null && shape == "known-label") {
                        val correct = correctLabelsFor(norm(rawLabel), content)
                        // Single-digit tokens ("0" from a "1.0
                        // گیگابایت" size) match by coincidence in
                        // unrelated cards (امتیاز "8.0/10" also has
                        // a "0") — they carry no attribution.
                        val holderTokens = contentTokens.filter {
                            !(it.length == 1 && it[0].isDigit())
                        }
                        val holders = mutableSetOf<String>()
                        for ((label, toks) in fieldTokensByLabel) {
                            if (holderTokens.any { it in toks }) holders += label
                        }
                        val inPlot = contentTokens.any { it in plotTokens }
                        val inAbout = contentTokens.any { it in aboutTokens }
                        if ("@@plot@@" in correct) {
                            if (!inPlot) {
                                recordWrongField(item, line, "خلاصه content not in plot")
                            }
                        } else if ("@@about@@" in correct) {
                            if (!inAbout) {
                                recordWrongField(item, line, "درباره content not in about")
                            }
                        } else if ("@@name@@" in correct) {
                            // The parser deliberately moves a
                            // sentence-like نام value out of the نام
                            // card and into the plot head (round 21
                            // E): "نام پارسی: آمازون موزیک تقدیم
                            // می‌کند…" is a sentence, not a title,
                            // so the plot is a correct holder for it.
                            val contentNorm = norm(content)
                            val sentenceLike = contentNorm.length > 40 &&
                                ("می کند" in contentNorm || "می شود" in contentNorm ||
                                    " است " in contentNorm || " را " in contentNorm)
                            if (holders.isNotEmpty() && holders.none { it.startsWith("نام") } &&
                                !(sentenceLike && (inPlot || inAbout))
                            ) {
                                recordWrongField(item, line, "$holders, expected a نام card")
                            }
                        } else if (holders.isNotEmpty() && holders.none { it in correct }) {
                            recordWrongField(item, line, "$holders, expected $correct")
                        }
                    }
                    continue
                }
                // Round 57 (census, from the round-43 harness): an
                // unknown quality number in a کیفیت line ("750")
                // is dropped by the parser's tokeniser by design
                // (KNOWN_QUALITIES only). Scoped to کیفیت lines
                // with no size unit; a missing KNOWN quality
                // ("720") is still a real loss and still flags.
                if (missing.isNotEmpty() && "کیفیت" in nline &&
                    listOf("مگابایت", "گیگابایت", "mb", "gb").none { it in nline } &&
                    missing.all {
                        it.all { ch -> ch.isDigit() } && it !in setOf(
                            "144", "240", "360", "480", "540", "576",
                            "720", "1080", "1440", "2160"
                        )
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 69: a نام line that only repeats the shown
                // Persian name in a variant spelling (Arabic ي/ك,
                // ZWNJ/spacing, near-spelling bare line) is dropped
                // by the parser's dedupe by design — the name is
                // shown once, the variant copy carries no new info.
                val shownNames = parsed.fields
                    .filter { it.label.startsWith("نام") }.map { it.value }
                val dedupedTokens = substantiveTokens(dedupeRepeatedFaTitle(content))
                if (shownNames.any {
                        isNearDuplicateFaTitle(it, content) ||
                            isNearDuplicateFaTitle(it, line)
                    } || (dedupedTokens.isNotEmpty() &&
                        dedupedTokens.all { it in shownTokens }) ||
                    // Every missing token is a near-spelling variant
                    // of a shown token («مقاومت» vs shown «مقاوت»,
                    // Colourful vs shown Colorful).
                    (missing.isNotEmpty() && missing.all { m ->
                        shownTokens.any { isNearFaTitleToken(it, m) }
                    })
                ) {
                    skippedSanctioned++
                    continue
                }
                val detail = "missing tokens=[${missing.take(8).joinToString(", ")}]"
                recordUnaccounted(shape, item, line, detail)
            }
        }

        println("CENSUS-ACCOUNT total raw non-empty lines=$totalLines")
        println("CENSUS-ACCOUNT accounted=$accounted redundantDuplicate=$redundantDuplicate skippedSeparator=$skippedSeparator skippedHeading=$skippedHeading skippedSanctioned=$skippedSanctioned")
        println("CENSUS-ACCOUNT unaccounted total=${unaccountedCounts.values.sum()} classes:")
        for ((cls, count) in unaccountedCounts) {
            println("CENSUS-ACCOUNT class=$cls count=$count")
            for (ex in unaccountedByClass[cls].orEmpty()) println("CENSUS-ACCOUNT   $ex")
        }
        println("CENSUS-ACCOUNT wrong-field count=${wrongField.size}")
        for ((pattern, list) in wrongFieldGroups) {
            println("CENSUS-ACCOUNT WRONG-FIELD-GROUP pattern=<$pattern> count=${wrongFieldGroupCounts[pattern]}")
            for (ex in list) println("CENSUS-ACCOUNT   $ex")
        }
        println("CENSUS-ACCOUNT wrong-display count=${wrongDisplay.size}")
        for (ex in wrongDisplay.take(10)) println("CENSUS-ACCOUNT WRONG-DISPLAY $ex")
        // unaccountedCounts holds the exact per-class totals (the
        // example lists are capped at 25 per class for readability).
        assertTrue(
            "every raw line must be accounted for; unaccounted classes=" +
                unaccountedByClass.keys + " wrong-field groups=" +
                wrongFieldGroupCounts.keys + " wrong-display=${wrongDisplay.size}",
            unaccountedByClass.isEmpty() && wrongField.isEmpty() && wrongDisplay.isEmpty()
        )
    }
}
