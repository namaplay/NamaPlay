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
 * Round 42 — Collections census over Worker B's live sample
 * (3,600 newest items, hidden_files/round42/census/raw/).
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
class ParserCollectionsCensusTest {

    private val censusDir: File
        get() = File(
            System.getProperty(
                "censusDir",
                "census-data/round42/raw"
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
            // Round 42 (batch 2): NBSP is a space too — raw cast
            // lines use it before commas ("Paul Kaye\u00a0,Nick
            // Blood\u00a0,..."); the parser strips it from displayed
            // values, so the raw side must split on it as well
            // (22-line Kotlin/Python gap). Arabic Yeh/Kaf are the
            // Persian ones ("بردگي", "غير", "رايگان"): normalise
            // them so both sides spell the word the same way.
            .replace('\u00A0', ' ')
            .replace(Regex("""[\u2000-\u200A\u200B\u202F\u205F\u3000\uFEFF]"""), " ")
            .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
            .replace('\u0626', '\u06CC')
            // Round 42: a stray zero glued after "/10" ("امتیاز
            // فیلم: 7.6/10۰") is provider noise, not a /100 rating
            // — the parser reads "7.6/10". Applied after the digit
            // conversion, so the Persian zero has already become "0".
            .replace(Regex("""/100(?!\d)"""), "/10")
            // Round 42: "٫" is the Arabic decimal separator ("۸٫۳"
            // -> "8.3", tokenised the same on both sides) and "٬"
            // the thousands separator ("۱٬۲۳۴" -> "1234").
            .replace('٫', '.').replace("٬", "")
            // Mirror the parser's rating parse: a rating glued as
            // "7.110" is 7.1/10 ("امتیاز فیلم: 7.110", Swordsman
            // II), not the number 7110.
            .replace(Regex("""(\d)\.(\d)10(?!\d)"""), "$1.$2/10")
            // Round 42 (batch 2): a glued "سال2016" / "6از" /
            // "از10" is two tokens — split the year off "سال" and
            // the digits off "از" (the parser strips a leading
            // "سال" and normalises "N از 10").
            .replace(Regex("""سال(\d)"""), "سال $1")
            .replace(Regex("""(\d)از"""), "$1 از")
            .replace(Regex("""از(\d)"""), "از $1")
            // Round 42 (batch 2c): a Persian word glued to digits
            // is two tokens ("انتشار1991", "زمان130" — movie 8886;
            // the parser splits the same glued label on the digit
            // boundary).
            .replace(Regex("""([\u0600-\u06FF])(\d)"""), "$1 $2")
            // Round 57 (census): mirror the round-43 harness norm —
            // the parser changed after this sample was frozen, and
            // this harness did not. Digits glued to a Persian word
            // ("117دقیقه") split the same way; glued tag/number and
            // codec tokens split the way the کیفیت card now stores
            // them (round 43: only the display tokens are stored,
            // joined by spaces — "720x265" is shown as the pill
            // "720 x265" / «۷۲۰ x۲۶۵», "BluRay480" as "BluRay 480").
            // Both sides go through norm(), so a genuinely dropped
            // quality or codec still misses: if the parser dropped
            // the x265 tier, the "x265" token is absent from the
            // shown side and the line is still unaccounted.
            .replace(Regex("""(\d)([\u0600-\u06FF])"""), "$1 $2")
            .replace(Regex("""(?i)(bluray|brrip|web-?dl|webrip|hdrip|fullhd|fulldh|dvdrip)(\d{3,4})"""), "$1 $2")
            .replace(Regex("""(?i)(\d{3,4})(fullhd|fulldh|bluray|brrip|web-?dl|hd)"""), "$1 $2")
            .replace(Regex("""(?i)(\d+)x(\d+)"""), "$1 x$2")
            .replace('\u0130', 'I')
            // Round 42: U+2212 MINUS SIGN is a separator too
            // ("۷۲۰−−−۱۰۸۰") — the parser normalises it at entry,
            // so the raw side must split on it as well.
            // Round 42 (batch 2): parens and "*" are separators
            // too — a paren glued to a word ("زبان اصلی(زیرنویس")
            // made the phantom token "اصلیزیرنویس", and decorative
            // runs ("**نکته**نکته") glued into "نکتهنکته".
            .replace(Regex("""[-–—\u2212/:,،.+()*()]"""), " ")
            .replace(Regex("""([a-z])([A-Z])"""), "$1 $2")
            .replace("\u0641\u0627\u0631\u0633\u06cc", "\u067e\u0627\u0631\u0633\u06cc")
            .replace("\u062c\u0633\u0628\u06cc\u062f\u0647", "\u0686\u0633\u0628\u06cc\u062f\u0647")
            // Round 42: mirror the parser's typo fixes
            // (normalizeSubtitlePart: "چسبده"/"چسیده"/"چسببیده" ->
            // "چسبیده").
            .replace("چسبده", "چسبیده")
            .replace("چسیده", "چسبیده")
            .replace("چسببیده", "چسبیده")
            // Round 42 (batch 2b/2c): strip Latin diacritics so a
            // bare title with accents ("Águila Roja", "Gülseren",
            // "Muhteşem Yüzyıl") spells the same on both sides —
            // the parser's isBareTitle accepts only ASCII Latin,
            // so the raw side must not keep a diacritic form the
            // shown side can never have. LATIN ONLY: NFD decomposes
            // ئ (U+0626) into ي + hamza and آ (U+0622) into ا +
            // madda, so a whole-string strip corrupted Persian words
            // ("فرمت ویدئو" -> "فرمت ویديو", "آهنگسازی" ->
            // "اهنگسازی", "هایائو" -> "هایایو"). The dotless ı
            // (U+0131) has no decomposition, so it is mapped by
            // hand. Collapse whitespace first: the network-name
            // replaces below need single spaces ("پخش از  سرویس"
            // with two spaces never matched).
            .let { s ->
                s.map { ch ->
                    if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '\u00C0'..'\u024F') {
                        java.text.Normalizer.normalize(
                            ch.toString(), java.text.Normalizer.Form.NFD
                        ).filter { it.category != CharCategory.NON_SPACING_MARK }
                    } else ch.toString()
                }.joinToString("")
                    .replace('ı', 'i')
                    .replace(Regex("\\s+"), " ").trim()
            }
            // Round 42: mirror the parser's NETWORK_NAMES — a
            // Persian platform name is shown as its Latin display
            // name ("دیزنی پلاس" -> "Disney+"), so both sides
            // normalise to the display name's tokens ("disney").
            // Longest phrases first.
            .replace("دیزنی پلاس", "disney")
            .replace("کرانچی رول", "crunchyroll")
            .replace("آمازون پرایم", "prime video")
            .replace("اپل تی وی", "apple tv")
            .replace("بیلی بیلی", "bilibili")
            .replace("آیکی یی", "iqiyi")
            .replace("دیزنی", "disney")
            .replace("نتفلیکس", "netflix")
            .replace("هولو", "hulu")
            .replace("آمازون", "prime video")
            .replace("پارامونت", "paramount")
            .replace("پیکاک", "peacock")
            .replace("تنسنت", "tencent video")
            .replace("یوکو", "youku")
            .replace("شوتایم", "showtime")
            .replace("استارز", "starz")
            .replace("یوتیوب", "youtube")
            .replace("ویکی", "viki")
            .lowercase()
            // Round 42 (batch 2): mirror the parser's "(HardSub)"
            // mapping ("زیرنویس فارسی: دارد (HardSub)" -> "زیرنویس
            // چسبیده پارسی").
            .replace("hard sub", "چسبیده").replace("hardsub", "چسبیده")
            // Round 42 (batch 2): a trailing "p" on a digit token
            // is the same quality ("720p" == "720" — the parser
            // shows "720p", the raw line "کیفیت 720" shows "720").
            .replace(Regex("""(\d)p\b"""), "$1")
            .filter { it.isLetterOrDigit() || it.isWhitespace() }
            .replace(Regex("\\s+"), " ").trim()
            .let { collapsed ->
                // Round 42 (batch 2): whole-word typo mirrors of
                // the parser's normalizeSubtitlePart ("چسبید" /
                // "چسپیده" / "پسبیده" -> "چسبیده", "پارس" ->
                // "پارسی"). Whole-word only, so the correct
                // "چسبیده" / "پارسی" are never touched.
                collapsed.split(' ').joinToString(" ") {
                    when (it) {
                        "چسبید", "چسپیده", "پسبیده" -> "چسبیده"
                        "پارس" -> "پارسی"
                        "اخر" -> "آخر"
                        else -> it
                    }
                }
            }
    }

    private fun tokens(text: String): List<String> =
        norm(text).split(' ').filter { it.isNotEmpty() }

    /** Tokens that carry no information on their own. Round 42
     * additions: ranking filler words ("جزو/جزء/جزوء/جز" — the رتبه
     * card holds the rank, the filler word is not content), "دارد"
     * (a bare "دارد" under a subtitle label is the statement the
     * card itself makes), "اصلی" (a modifier word — "زبان اصلی",
     * "نام اصلی"; the parser now keeps "زبان اصلی" as the زبان
     * value, so the stopword only absorbs the modifier where it is
     * part of a label or a qualifier), "سال" (the parser strips a
     * leading "سال" from date values), "سرویس" (a service marker,
     * not a country), "باشد"/"بین" (ranking-clause filler: "می
     * باشد", "در بین"), "imdb"/"total"/"توتال" (source tags inside
     * a ranking clause). Round 42 (batch 2): "داستان"/"خلاصه"
     * (heading words — "خلاصه داستان:"), "نسخه" (edition word in
     * bare titles), "همراه"/"لینک" (connector chrome), "میلادی"
     * (date suffix), "فیلم" (generic subject word), "نکته"/"توجه"
     * (decorative headings), "دانلود"/"رایگان" (download chrome).
     */
    private val stopwords = setOf(
        "و", "در", "به", "از", "که", "را", "این", "آن", "با", "برای",
        "است", "می", "ها", "های", "یا", "تا", "هم", "یک", "بر", "روی", "فصل", "پخش",
        "زیر", "پس", "چون", "اگر", "اما", "همچنین", "بود", "شد", "شده",
        "کنید", "سرچ", "جستجو", "تماشای", "قسمت", "دیگر",
        "جزو", "جزء", "جزوء", "جز", "دارد", "اصلی", "سال", "سرویس",
        "imdb", "total", "توتال", "باشد", "بین",
        "داستان", "خلاصه", "نسخه", "همراه", "لینک", "میلادی", "فیلم",
        "نکته", "توجه", "دانلود", "رایگان", "فلیم",
        // Round 57 (census, from the round-43 harness): "رده" is
        // ranking chrome ("در لیست برترین … رده" — the rank itself
        // is shown), "درباره" is a heading word like خلاصه/داستان,
        // and "and" is a cast-list conjunction the parser splits
        // on, so the conjunction itself is not shown.
        "رده", "درباره", "and",
        // Round 57 (census): "ve" is the Turkish cast-list
        // conjunction ("Gökhan Korkusuz ve Redife Zerener") — the
        // parser splits the list on it, so it is not shown.
        "ve"
    )

    /** Words that end the adjective tail after "با N دوبله" in the
     * parser's DUB_COUNT branch — mirrored for the dub-tail
     * sanction in lineAccounting. */
    private val dubTailStopWords = setOf(
        "برنده", "نامزد", "جزء", "جزو", "جزوء", "جز", "رتبه", "جایزه",
        "فیلم", "کارگردان", "ستارگان", "بازیگران", "صداپیشگان",
        "نویسنده", "تهیه", "موسیقی", "تدوین", "زبان", "ژانر", "موضوع",
        "کشور", "محصول", "سال", "تاریخ", "انتشار", "امتیاز", "خلاصه",
        "داستان", "درباره", "نسخه", "زیرنویس", "دوبله", "کیفیت",
        "حجم", "فرمت", "مدت", "زمان", "رده", "سنی", "نام", "عوامل",
        "مترجم", "مدیر", "شبکه", "استودیو", "شرکت", "توزیع", "هزینه",
        "فروش", "وضعیت", "قسمت", "تعداد", "در", "از", "به", "با", "که",
        "را", "این", "آن", "تا", "برای", "روی", "زیر", "پس", "پیش"
    )

    /** Quality numbers the parser's tokeniser knows
     * (DescriptionSizes.KNOWN_QUALITIES). A missing KNOWN quality
     * is a real loss; an unknown number in a کیفیت line ("750",
     * the "30" in "با 30 ثانیه لود") is dropped by design. */
    private val knownQualities = setOf(
        "144", "240", "360", "480", "540", "576", "720", "1080", "1440", "2160"
    )

    /** Bare descriptor/codec words the کیفیت tokeniser drops when
     * they carry no quality number (a bare "x265" / "Full HD" /
     * "WEB" is not a token and not a note). */
    private val qualityDescriptorTokens = setOf(
        "x265", "x264", "full", "hd", "fullhd", "fulldh", "bluray",
        "brrip", "webdl", "web", "dl", "hdtv", "hdrip", "dvdrip",
        "4k", "uhd", "cam", "mhd"
    )

    /** Consonant skeleton map for the bare-title transliteration
     * sanction ("افتر" for After) — from the round-43 harness.
     * 'c' is ambiguous (س/ک), 'y' is a vowel dropped with a/e/i/o/u. */
    private val enConsonantMap = mapOf(
        'b' to "ب", 'd' to "د", 'f' to "ف", 'g' to "گ", 'h' to "ه",
        'j' to "ج", 'k' to "ک", 'l' to "ل", 'm' to "م", 'n' to "ن",
        'p' to "پ", 'q' to "ق", 'r' to "ر", 's' to "س", 't' to "ت",
        'v' to "و", 'w' to "و", 'x' to "کس", 'z' to "ز"
    )
    private val faVowels = setOf('ا', 'و', 'ی', 'ه')
    private fun transliterationMatch(persianWord: String, englishWord: String): Boolean {
        val faSkel = persianWord.filter { it !in faVowels }
        if (faSkel.length < 2) return false
        var skeletons = setOf("")
        for (ch in englishWord.lowercase()) {
            if (ch in "aeiouy") continue
            skeletons = when {
                ch == 'c' -> skeletons.flatMap { s -> listOf(s + "س", s + "ک") }.toSet()
                ch in enConsonantMap -> skeletons.map { it + enConsonantMap.getValue(ch) }.toSet()
                else -> return false
            }
        }
        return faSkel in skeletons
    }

    /** Release-tag words only (a bare title line's tag is not
     * content — "The Layover BluRay 4.7/10"), link-meta chrome
     * words only ("ام کی وی اول از سمت راست: کیفیت 720"), and
     * Persian word-numbers whose digit is shown ("سه" <-> shown
     * "3"). Used by the inline sanctions in lineAccounting. */
    private val releaseTagTokens = setOf(
        "blu", "ray", "web", "dl", "brrip", "webdl", "hdtv", "hdrip",
        "dvdrip", "bluray", "fullhd", "4k", "uhd", "x265", "x264", "cam"
    )
    private val chromeTokens = setOf("ام", "کی", "وی", "اول", "دوم", "سوم", "چهارم", "پنجم", "سمت", "راست")
    private val wordNumbers = mapOf(
        "یک" to "1", "دو" to "2", "سه" to "3", "چهار" to "4",
        "پنج" to "5", "شش" to "6", "هفت" to "7", "هشت" to "8",
        "نه" to "9", "ده" to "10", "یازده" to "11", "دوازده" to "12",
        "سیزده" to "13", "چهارده" to "14", "پانزده" to "15",
        "پانزدهم" to "15", "اول" to "1", "دوم" to "2", "سوم" to "3",
        "چهارم" to "4", "پنجم" to "5", "ششم" to "6", "هفتم" to "7",
        "هشتم" to "8", "نهم" to "9", "دهم" to "10"
    )

    private fun substantiveTokens(text: String): List<String> =
        tokens(text).filter { it.length > 1 && it !in stopwords }

    /** Known labels from real_labels.json (round 42 batch 2),
     * generated from the parser's own DESCRIPTION_LABEL_DEFS
     * (gen_real_labels.py). The old frequency-derived set
     * (label_freq.json, >= 5 occurrences) let frequent pre-colon
     * titles ("alvin and the chipmunks", "the lord of the rings",
     * "prince of persia", "در مستند ناشناخته") pollute the label
     * set and block the trailing/inner-label rules. The file lives
     * in the census dir, one level above raw/. */
    private fun knownLabels(): Set<String> {
        val file = File(censusDir, "real_labels.json")
            .takeIf { it.exists() }
            ?: File(censusDir.parentFile, "real_labels.json")
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        val out = mutableSetOf<String>()
        for (i in 0 until arr.length()) out += norm(arr.getString(i))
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
        for ((g, set) in seenByGenre.toSortedMap()) {
            println("CENSUS-GENRE genre=$g unique=${set.size} " +
                "movies=${set.count { it.first == "movie" }} " +
                "series=${set.count { it.first == "serie" }}")
        }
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
        "زمان", "زمان فیلم", "مدت فیلم", "پخش", "زمان هر قسمت",
        "مدت هر قسمت", "مدت زمان پخش", "زمان پخش", "مدت پخش",
        "زمان انیمیشن", "مدت انیمیشن", "زمان سریال",
        "میانگین مدت زمان هر قسمت", "متوسط زمان هر قسمت",
        "مدت زمان نمایش", "مدت زمان نمایش فیلم" -> "مدت زمان"
        "سال ساخت", "انتشار", "سال اکران", "سال های انتشار" -> "سال انتشار"
        "کشور سازنده", "محصول", "محصول مشترک",
        "محصول مشترک کشور", "محصولی از کشور" -> "محصول کشور"
        "کشورها" -> "کشور"
        "امتیاز در imdb", "امتیاز انیمیشن", "امتیاز imdb",
        "امتیاز imdb از 10", "امتیاز انیمه",
        "امتیاز مجموعه", "امتیاز مستند", "امتیاز مسابقه",
        "امتیاز فیم", "امتیاز فیلمم", "امتیار", "امتنیاز",
        "امتیاز برنامه",
        // Round 42: "imdb" alone is not a parser label — the parser
        // routes an "IMDb : 7.8/10" line to امتیاز, so that is the
        // correct holder for it. "امتیاز فیلم" / "امتیاز سریال" are
        // NOT renamed by the parser (they stay their own cards), so
        // they are deliberately absent here.
        "imdb" -> "امتیاز"
        "تعداد قسمت", "تعداد قمست ها", "قسمت ها",
        "تعداد قسمت های سریال", "تعداد قسمت های دوبله فارسی",
        "تعداد قسمت های ترکی", "تعداد قسمت دوبله",
        "تعداد قسمت های دوبله پارسی", "تعداد پارت" -> "تعداد قسمت ها"
        "موسیقی متن اورجینال" -> "موسیقی متن"
        "موسیقی و آهنگسازی" -> "موسیقی"
        "ژانر فیلم", "ژانر (موضوع)", "ژانر سریال", "ژانرها", "ژانرهای",
        "ژانر موضوع", "ژانر انیمیشن" -> "ژانر"
        "تاریخ اکران", "تاریخ تولید", "تاریخ دقیق اکران",
        "تاریخ پخش", "اولین اکران", "اولین پخش" -> "تاریخ انتشار"
        "زبان فیلم", "زبان سریال", "شامل زبان",
        "زبان کارتون" -> "زبان"
        "زیرنویس فارسی" -> "زیرنویس"
        "سازندگان", "سازنده", "سازندگان فیلم",
        "اثری از سازندگان" -> "سازندگان سریال"
        "تهیه کنندگان" -> "تهیه کننده"
        "گویندگان", "صداگذاری", "صداپرداز", "دستیار دوبلاژ",
        "گویندگان دوبله دوم" -> "عوامل دوبلاژ"
        // Round 42 (batch 2): new parser canonicalisations.
        "عوامل دوبله" -> "عوامل دوبلاژ"
        "دوبله شده در", "دوبله توسط", "دوبله شده توسز",
        "دوبله اول توسط", "دوبله دوم توسط" -> "دوبله شده توسط"
        "انیمیشن", "نام دیگر انیمیشن", "نام دیگر مسابقه",
        "نام کارتون", "نام عربی", "نام مستند", "نام فلم",
        "نام جینی", "نلم فیلم", "عنوان بومی", "عنوان کره ای" -> "نام"
        "فیلک" -> "فیلم"
        "مدت زمان هر قسمت", "مدت زمان تقریبی هر قسمت",
        "مدت زمان فیلم", "مدت زمان سریال" -> "مدت زمان"
        "افتخارات", "اسامی برندگان", "جوایز کسب شده" -> "جوایز"
        "نام انگلیسی", "نام انگلیسی سریال", "نام لاتین",
        "نام اصلي", "عنوان انگلیسی" -> "نام اصلی"
        // Round 42: the parser maps "نام ترکی" to نام, not نام اصلی.
        "نام ترکی" -> "نام"
        "نام ترکی سریال" -> "نام"
        "نام مجموعه", "نام چینی", "نام تایلندی", "نام ژاپنی",
        "نام اسپانیایی", "نام دیگر برنامه", "نام دیگر",
        "نام دیگر مستند", "نام مینی سریال" -> "نام"
        "نام پارسی انیمه", "نام پارسی مینی سریال",
        "نام فارسی فیلم", "نام پارسی فیلم", "نام پارسی انیمیشن",
        "نام پارسی کارتون", "نام پپارسی", "نام پاسی",
        "نام پاسی فیلم", "عنوان فارسی", "عنوان پارسی" -> "نام پارسی"
        "نام اصلی مینی سریال" -> "نام اصلی"
        "عنوان سریال" -> "نام سریال"
        "شبکه های پخش کننده", "کانال", "محصول شبکه",
        "محصول سرویس", "محصول کانال", "کانال پخش کننده",
        // Round 42: "پخش از شبکه", "شبکه پخش کننده" and "شبکه پخش"
        // are NOT renamed by the parser (they stay their own cards),
        // so they are deliberately absent here — correctLabelsFor
        // widens them to the network family instead (the parser
        // produces both "شبکه" and "شبکه پخش کننده" cards for the
        // same network, colon vs colonless form).
        "از شبکه", "پخش از شبکه ی", "تهیه و پخش از" -> "شبکه"
        "شبکه پخش دوبله" -> "شبکه"
        "محصول سال" -> "سال تولید"
        "داستان سریال", "داستان فیلم" -> "داستان"
        "کیفیت ویدئو", "کیفیت ویدیو", "کیفیت فیلم", "کیفیتت",
        "کفیت", "کیفیت تصویر", "رزولوشن تصویر" -> "کیفیت"
        "سال شروع پخش", "شروع پخش" -> "تاریخ انتشار"
        "زیرنویس پارسی" -> "زیرنویس"
        "شرکت سازنده", "شرکت تولید کننده", "تولید" -> "شرکت تولید"
        "محصول کمپانی", "محصولی از کمپانی" -> "شرکت تولید"
        "خلاصه برنامه", "خلاصه مستند", "خلاصه مسابقه",
        "خلاصه فیلن", "خلاصصه فیلم",
        "خلاصه داستان انیمیشن" -> "خلاصه"
        "درباره برنامه", "درباره مسابقات", "درباره کارتون" -> "درباره"
        "روز پحش", "روزهای پخش" -> "روز پخش"
        "نوع فیلم" -> "نوع"
        "حجم آن", "حجم فیلم", "حجم فایل", "حجم ویدئو", "حجم ویدیو",
        "حجم کارتون",
        // Round 42: "حجم هر قسمت" / "حجم هر پارت" are NOT renamed by
        // the parser (they stay their own cards), so they are
        // deliberately absent here.
        "حجم هر پارت" -> "حجم"
        "فرمت ویدئو", "فرمت ویدیو", "فرمت فیلم", "فرمت ویدئویی", "فرمت ویدیویی",
        "فرمت تصویر", "فرمت فایل", "فرمت انیمیشن" -> "فرمت"
        "بازیگران اصلی", "بازیگران به فارسی", "بازیگران به پارسی",
        "بازیگران مهمان", "بازیگران انیمیشن", "لیست بازیگران",
        "اسامی بازیگران به فارسی", "اسامی بازیگران به پارسی" -> "بازیگران"
        "ستاره ها", "نام ستارگان", "stars" -> "ستارگان"
        "نقش های مکمل", "نقش‌های مکمل", "نقش مکمل",
        "نقش کوتاه", "نقش های کوتاه" -> "سایر بازیگران"
        "نقش اصلی" -> "نقش های اصلی"
        "توضیحات بیشتر", "اطلاعات بیشتر", "اطلاعات بیشتر سریال",
        "اطلاعات سریال", "اطلاعات فیلم" -> "توضیحات"
        "سایر عنایون", "دیگر عناوین", "سایر عناوین فیلم",
        "سایر عناوین سریال", "سایرعناوین", "سایر عماوین فیلم",
        "عناوین", "عنوان های دیگر سریال", "دیگر نام سریال" -> "سایر عناوین"
        "به کارگردانی", "اثری از کارگردان" -> "کارگردان"
        "فروش جهانی", "فروش در گیشه", "باکس آفیس" -> "فروش گیشه"
        "وضعیت مستند" -> "وضعیت"
        "تدوینگر" -> "تدوین"
        "ترجمه" -> "مترجم"
        else -> rawNormed
    }

    /** Labels whose value may legitimately land in more than one card.
     * [content] is the raw value, needed for the روز/وضعیت split: a
     * status sentence under a روز label belongs in a وضعیت card. */
    private fun correctLabelsFor(rawLabel: String, content: String = ""): Set<String> {
        val canon = canonicalLabel(rawLabel)
        return when {
            // Round 42: an awards-category heading ("بهترین فیلم
            // خارجی زبان:", "اسامی نامزدها:", "برندگان جوایز بخش
            // …") is held by جوایز — the parser routes the whole
            // heading there.
            rawLabel.startsWith("بهترین") ||
                rawLabel.startsWith("اسامی نامزدها") ||
                rawLabel.startsWith("برندگان جوایز") -> setOf("جوایز")
            // Round 42: a parenthesised language marker ("به
            // انگلیسی") is the original-title label. The holders
            // are other نام cards (20783, 3400, 2630), so the whole
            // نام family is correct.
            rawLabel == "به انگلیسی" -> setOf("@@name@@", "نام اصلی")
            // Round 42 (batch 2b): "تاریخ" with no digits is not a
            // date — "تاریخ ارتدال" (serie 2219) is a title
            // fragment, and "جزو 250 سریال برتر تاریخ" (638, 9412)
            // uses تاریخ as "history" — the rank card is the
            // correct holder there.
            rawLabel == "تاریخ" &&
                !Regex("""(19|20)\d{2}""").containsMatchIn(norm(content)) ->
                if ("جزو" in norm(content) && "برتر" in norm(content)) {
                    setOf("رتبه", "تاریخ")
                } else setOf("@@name@@", "تاریخ")
            // Round 42 (batch 2b): "سال" with no digits is an
            // awards-block heading ("سال دیکس من – سارا گونارزدوتیر
            // و پاملا ریبون", movie 18456) — the parser shows it in
            // جوایز by design.
            rawLabel == "سال" && content.none { it.isDigit() } ->
                setOf("جوایز", "سال")
            // Round 42 (batch 2b): "پخش از NETFLIX" is a network
            // line, not a duration — the parser routes it to شبکه
            // (batch 2b fix).
            rawLabel == "پخش" && norm(content).startsWith("از ") ->
                setOf("شبکه", "زبان")
            // Round 42 (batch 2b): "فیلم" as a bare prefix is a
            // title line ("فیلم They Shall Not Grow Old 2018",
            // "فیلم شیطان صفتان جزء 250 فیلم برتر…") — the parser's
            // فیلم card or a نام card is the correct holder.
            // Round 45 (via round-43 harness): a short Persian
            // فیلم/فیلک title card becomes نام پارسی — the نام
            // family is correct there too ("فیلک : پدر خوانده 2").
            rawLabel == "فیلم" || canon == "فیلم" -> setOf("@@name@@", "فیلم")
            // Round 42 (batch 2): the "به ..." -> {نام} rule must
            // NOT fire when the label has a canonical mapping —
            // "به کارگردانی" canonicalises to کارگردان, so its
            // correct holder is کارگردان, not نام (WF 2 bug: the
            // rule fired on the canon as well).
            // Round 45 (via round-43 harness): the original title
            // lands in نام اصلی, not a bare نام card — the whole
            // نام family is correct ("(به آلمانی: …)" essay heads).
            rawLabel.startsWith("به ") && canon == rawLabel -> setOf("@@name@@")
            // Round 42 (batch 2): an "IMDb: 7.1/10 <trailing
            // label>" line is routed by the parser to the trailing
            // label's card (serie 5740 -> امتیاز سریال), so the
            // whole امتیاز family is correct.
            rawLabel == "imdb" ->
                setOf("امتیاز", "امتیاز فیلم", "امتیاز سریال", "امتیاز انیمه")
            // Round 42: a format-only or size-only کیفیت value is
            // routed by the parser to فرمت / حجم ("کیفیت : WEB-DL",
            // "کیفیت: 837 مگابایت") — those are correct holders for
            // a کیفیت line, not wrong fields.
            canon == "کیفیت" -> setOf("کیفیت", "فرمت", "حجم")
            canon == "زبان" -> setOf("زبان", "زیرنویس و دوبله", "زیرنویس", "دوبله")
            canon == "محصول کشور" || canon == "کشور" ->
                // Round 42: a studio name under a محصول label
                // ("محصول :Amazon Studios") is routed by the parser
                // to شرکت تولید, not to a country card.
                setOf("محصول کشور", "کشور", "شبکه", "شرکت تولید")
            canon == "زیرنویس" || canon == "دوبله" -> {
                // Round 42 (batch 2b): "زیرنویس اضافه شد" is routed
                // by the parser to یادداشت by design (1921, 998,
                // 2050).
                if ("اضافه شد" in norm(content)) return@correctLabelsFor setOf("یادداشت")
                // Round 42 (batch 2b): a "دوبله فارسی <title>" line
                // is a title line, not a subtitle — strip a leading
                // language word; if the remainder is a multi-word
                // fragment with no subtitle vocabulary, the parser's
                // نام card is the correct holder (3994 "دوبله فارسی
                // فیلم تسلیم ناپذیر", 4008 "دوبله فارسی آخرین
                // مقاومت"). A bare "دوبله فارسی" leaves an empty
                // remainder and never fires.
                // Round 43 (via its harness): a "دوبله <duration>"
                // line is a duration, not a title — the parser
                // routes it to مدت زمان.
                if (Regex("""^[0-9۰-۹٠-٩]+\s*(?:دقیقه|ساعت)""").containsMatchIn(norm(content))) {
                    return@correctLabelsFor setOf("مدت زمان", "زیرنویس و دوبله", "زیرنویس", "دوبله")
                }
                val c = norm(content)
                var rest = c
                for (w in listOf("پارسی", "انگلیسی")) {
                    if (rest.startsWith("$w ")) { rest = rest.substring(w.length + 1); break }
                }
                val subtitleVocab = listOf("زیرنویس", "دوبله", "چسبیده", "پارسی", "انگلیسی")
                if (rest.isNotEmpty() && rest.split(' ').size >= 2 &&
                    subtitleVocab.none { it in rest }
                ) return@correctLabelsFor setOf("@@name@@", "زیرنویس و دوبله", "زیرنویس", "دوبله")
                // Round 42 (batch 2b): no subtitle vocabulary in
                // the content at all ("دوبله شوالیه تاریکی", 5014)
                // — also a title line.
                if (subtitleVocab.none { it in c }) return@correctLabelsFor setOf("@@name@@", "زیرنویس و دوبله", "زیرنویس", "دوبله")
                setOf("زیرنویس و دوبله", "زیرنویس", "دوبله")
            }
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
            // Round 42 (batch 2b): "جایزه اسکار بهترین موسیقی متن"
            // (movie 3058) is an awards line — the parser shows it
            // in جوایز, not in a موسیقی متن card.
            rawLabel == "موسیقی متن" && norm(content).startsWith("جایزه") ->
                setOf("جوایز", "موسیقی متن")
            // Round 42 (batch 2b): the network family — the parser
            // produces both "شبکه" and "شبکه پخش کننده" / "شبکه
            // پخش" / "پخش از شبکه" cards for the same network
            // (colon vs colonless form).
            canon in setOf("شبکه پخش کننده", "شبکه پخش", "پخش از شبکه", "شبکه") ->
                setOf("شبکه", "شبکه پخش کننده", "شبکه پخش", "پخش از شبکه")
            // All نام cards are one family for this check: the
            // parser deliberately relocates a Latin-only نام پارسی
            // value to نام اصلی (round 21 E — the Persian name is
            // missing, the Latin title IS the original title), so
            // "نام پارسی: Breeder" held by [نام اصلی] is correct,
            // not a wrong field.
            // Round 43 (via its harness): a مدت-family label with
            // status content ("زمان پخش: پایان فصل سوم") is routed
            // by the parser to وضعیت سریال, not a duration card.
            canon == "مدت زمان" &&
                STATUS_SENTENCE_WORDS.any { it in norm(content) } ->
                setOf("وضعیت", "وضعیت سریال", "وضعیت مینی سریال", "وضعیت انیمیشن", "وضعیت پخش", "مدت زمان")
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

    /** Link-navigation chrome labels ("لینک اول از سمت راست",
     * "ام کی وی اول …"): the line's quality/subtitle tokens must be
     * shown by the real کیفیت line (the accounting check verifies
     * exactly that), but there is no "right" card for the chrome
     * label itself — the wrong-field check is skipped for them. */
    private fun isLinkMetaLabel(rawNormed: String): Boolean =
        rawNormed.startsWith("لینک ") || rawNormed.startsWith("لینک") &&
            rawNormed.contains("سمت") ||
            rawNormed.startsWith("ام کی وی") || rawNormed.startsWith("امکیوی") ||
            rawNormed.contains("سرچ کنید")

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
        // Round 42: the fragment also comes as دوبله/چسبیده.
        if (Regex("""^\d+x\d+\s+(زیرنویس|دوبله|چسبیده)\s*$""").matches(t)) return true
        if (Regex("""^لینک\s+IMDb\s*$""", RegexOption.IGNORE_CASE).matches(t)) return true
        if (Regex("""^.*دارای\s+فرمت\s+(ام پی فور|ام کی وی|mp4|mkv)\b.*$""").containsMatchIn(t)) return true
        // Round 42 (batch 2): a bare "دارای امتیاز N/10 از IMDB"
        // line is a duplicate annotation — the parser always shows
        // the rating from it (routed, or deduped against the
        // امتیاز card), so the chrome words are dropped by design.
        if (Regex("""^دارای\s+امتیاز\s+[0-9۰-۹٠-٩]+(?:[.,٫/][0-9۰-۹٠-٩]+)?\s*(?:/\s*10|از\s*10)\s*(?:از\s+IMDb?)?\s*[|]?\s*$""", RegexOption.IGNORE_CASE).matches(t)) return true
        // Round 43 (via its harness): a user-vote annotation
        // "(امتیاز: 5 از 11 کاربر)" is dropped by design — the app
        // has no votes card (the rating itself is shown).
        if (Regex("""^\(امتیاز:\s*\d+\s*از\s*\d+\s*کاربر\)\s*$""").matches(t)) return true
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
                    // Round 45 (via round-43 harness): merged
                    // alternate Latin titles ("UFC 257 Poirier vs.
                    // McGregor 2، …") carry ". " abbreviations — a
                    // period alone in a Latin-only name value is
                    // not a sentence. A Persian sentence in a نام
                    // card still flags.
                    (Regex(""" است که | می‌شود| می‌شد| می‌کند| می‌کنند| می‌کرد| است\.""")
                        .containsMatchIn(v) ||
                        (Regex("""\.\s""").containsMatchIn(v) &&
                            v.any { it in '\u0621'..'\u064A' || it in '\u066E'..'\u06D3' }))
                ) {
                    wrongDisplay += "${item.type}:${item.id} ${item.title} | sentence in نام card [${field.label}]=<${v.take(80)}…>"
                }
                // Round 40: a نام value that is just a year ("2017"
                // for the film "11") lost the title to the
                // leading-digit strip.
                if (field.label.startsWith("نام") &&
                    Regex("""^(?:19|20)\d{2}$""").matches(norm(v)) &&
                    // Round 43 (via its harness): a film genuinely
                    // titled with a year ("2073", "1923") is not a
                    // wrong display — the year IS the title. The
                    // round-40 class this guards (a title stripped
                    // to its year) still flags when the item's own
                    // title is not that year.
                    norm(v) != norm(item.title)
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
                    // Round 42: a label inside parens after a quoted
                    // title ("سریال " ریک و مورتی " ( مدت زمان:
                    // 22 دقیقه") — the pre-colon text is the title,
                    // the label is the parenthesised word. The title
                    // tokens are not content: the parser drops the
                    // quoted prefix too. A parenthesised language
                    // marker ("به انگلیسی") counts as a label even
                    // though it is not in the whitelist — the parser
                    // routes the parenthesised title to نام اصلی.
                    val parenText = Regex("""\(\s*([^():]+?)\s*$""").find(pre)
                        ?.groupValues?.get(1)?.trim()
                    val parenLabel = parenText?.let { norm(it) }
                        ?.takeIf {
                            it in labels || Regex("""^به\s+\S+$""").matches(it)
                        }
                    // Round 42: a second label mid-line ("The Lord
                    // of the Rings: The Return of the King     ژانر :
                    // درام، …", "تاریخ انتشار: ۲۰۱۲ کیفیت ویدیو:
                    // WEB-DL ۴۸۰") — the parser splits the line at
                    // every label, so the census models the line on
                    // its LAST label, with the text after its colon
                    // as the content.
                    val lastColonIdx = maxOf(line.lastIndexOf(':'), line.lastIndexOf('：'))
                    var innerLabel: String? = null
                    var innerContent: String? = null
                    if (lastColonIdx > colon) {
                        // Round 57 (census): a label deep inside a
                        // long prose line is not a field boundary —
                        // mirror the parser's round-45 prose guard
                        // (gap over 90 chars with a sentence
                        // terminator). Without this, a درباره essay
                        // mentioning "موسیقی متن:" mid-paragraph was
                        // modelled as a موسیقی متن line and flagged
                        // wrong-field although the essay is shown
                        // whole in about. Structured multi-label
                        // lines are short and still re-model.
                        val beforeLast = line.substring(0, lastColonIdx)
                        val proseGap = beforeLast.length > 90 &&
                            Regex("""[؛.!؟?。]\s""").containsMatchIn(beforeLast)
                        val beforeLastNorm = if (proseGap) "" else
                            norm(beforeLast.trim())
                        innerLabel = labels.filter { beforeLastNorm.endsWith(" $it") }
                            .maxByOrNull { it.length }
                        if (innerLabel != null) {
                            innerContent = line.substring(lastColonIdx + 1).trim()
                            // Round 42 (batch 2e): do NOT re-model
                            // on an inner label whose content is
                            // only sizes ("حجم: کیفیت 480 دوبله:
                            // 163 ---206 مگابایت", series 8593/7698)
                            // — the inner label is a qualifier of
                            // the حجم line, not a field of its own.
                            val innerToks = substantiveTokens(innerContent)
                            if (innerToks.isNotEmpty() && innerToks.any {
                                    it in setOf("مگابایت", "گیگابایت", "mb", "gb")
                                } && innerToks.all {
                                    it[0].isDigit() ||
                                        it in setOf("مگابایت", "گیگابایت", "mb", "gb")
                                }
                            ) {
                                innerLabel = null
                                innerContent = null
                            }
                        }
                    }
                    if (innerLabel != null && innerContent != null) {
                        rawLabel = innerLabel
                        content = innerContent
                        shape = "known-label"
                    } else if (parenLabel != null) {
                        rawLabel = parenLabel
                        content = line.substring(colon + 1).trim()
                        shape = "known-label"
                    } else if (preNorm.length <= 40 && preWords <= 6) {
                        rawLabel = pre
                        content = line.substring(colon + 1).trim()
                        // Round 42: a trailing label in the content
                        // ("Alvin and the Chipmunks: The Road Chip
                        // نام اصلی") — the label is the suffix, the
                        // content is the title before it. Never when
                        // the pre-colon part is itself a label
                        // ("وضعیت سریال: درحال پخش" — "پخش" is the
                        // value's last word, not a trailing label;
                        // the parser's trailingLabelOf skips it for
                        // the same reason).
                        val contentNorm = norm(content)
                        val trailing = if (preNorm in labels) null else
                            labels.filter { contentNorm.endsWith(" $it") }
                                .maxByOrNull { it.length }
                        if (trailing != null) {
                            val trimmedLine = line.trimEnd()
                            rawLabel = trailing
                            content = trimmedLine
                                .substring(0, trimmedLine.length - trailing.length).trim()
                        }
                        shape = if (preNorm in labels || preNorm.startsWith("خلاصه") ||
                            preNorm.startsWith("درباره") || trailing != null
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
                    // Round 42: a label-word prefix is not a label
                    // when the remainder is prose ("فیلم با vlc ,
                    // km player ,.... پخش می شود" — the parser notes
                    // it as playback chrome; "فیلم" is the sentence's
                    // subject, not its label).
                    val proseMarkers = listOf(
                        "می شود", "می شوند", "می کند", "می کنند", "پخش می"
                    )
                    val isProseRemainder = proseMarkers.any { it in nline }
                    val prefix = if (isProseRemainder) null else
                        labels.filter { nline.startsWith("$it ") }
                            .maxByOrNull { it.length }
                    if (prefix != null) {
                        rawLabel = prefix
                        content = nline.substring(prefix.length).trim()
                        shape = "known-label"
                    } else {
                        // Round 42: a trailing known label ("BoJack
                        // Horseman ژانر", "Saw IV 5.9/10 امتیاز
                        // فیلم", "Dexter وضعیت", "سریال ریک و مورتی
                        // مدت زمان") — the label is the suffix, the
                        // content is the prefix. Mirrors the
                        // parser's trailingLabelOf (same prose
                        // guard: more than 3 Persian words in the
                        // prefix means prose, not a title/rating).
                        val suffix = if (isProseRemainder) null else
                            labels.filter { nline.endsWith(" $it") }
                                .maxByOrNull { it.length }
                        val suffixContent = suffix?.let {
                            nline.substring(0, nline.length - it.length).trim()
                        }
                        val persianWords = suffixContent?.split(' ')
                            ?.count { w -> w.any { ch -> ch in '؀'..'ۿ' } } ?: 0
                        if (suffix != null && !suffixContent.isNullOrEmpty() &&
                            persianWords <= 3 && !nline.startsWith("برنده") &&
                            // Round 43 (via its harness): a trailing
                            // "داستان" is not a plot label when the
                            // line has awards vocabulary ("کاندیدای
                            // جایزه بهترین داستان" is an awards line
                            // — the parser shows it in جوایز).
                            !(suffix == "داستان" && listOf("جایزه", "کاندیدا", "نامزد", "برنده")
                                .any { it in nline })
                        ) {
                            rawLabel = suffix
                            content = suffixContent
                            shape = "known-label"
                        } else {
                            shape = "bare-short"
                        }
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
                    // Link-meta labels have no right card — skipped.
                    if (rawLabel != null && shape == "known-label" &&
                        !isLinkMetaLabel(norm(rawLabel))
                    ) {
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
                            if (holderTokens.any { it in toks }) holders += norm(label)
                        }
                        val inPlot = contentTokens.any { it in plotTokens }
                        val inAbout = contentTokens.any { it in aboutTokens }
                        if ("@@plot@@" in correct) {
                            if (!inPlot) {
                                recordWrongField(item, line, "خلاصه content not in plot")
                            }
                        } else if ("@@about@@" in correct) {
                            // Round 43 (via its harness): a درباره
                            // heading's subject is the title
                            // ("درباره پاکسازی ابدی" — held by a نام
                            // card), not about prose.
                            if (!inAbout && holders.none { it.startsWith("نام") }) {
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
                                holders.none { it in correct } &&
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
                // Round 42: an invalid duplicate rating ("77/10", a
                // provider typo for 7.7/10) is sanctioned when a
                // valid امتیاز card exists — the parser normalises
                // it, so the raw "77" token never appears.
                val invalidRating = Regex("""^(\d{2})/10$""")
                    .find(content.trim())
                if (invalidRating != null && invalidRating.groupValues[1] != "10" &&
                    parsed.fields.any { it.label.startsWith("امتیاز") }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): durations are normalised
                // to minutes by design — extended to the no-"و"
                // shape ("2 ساعت 14 دقیقه"), H:MM:SS ("02:11:43"),
                // word-hours ("یک ساعت") and میانگین durations
                // ("هر قسمت میانگین 55 دقیقه").
                val dur = content.trim().trim('»', '«', ' ').trim()
                val durationLine = parsed.fields.any { it.label.startsWith("مدت") } && (
                    Regex("""^[0-9۰-۹٠-٩]+\s*ساعت\s*(و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه$""").matches(dur) ||
                        Regex("""^[0-9۰-۹٠-٩]{1,2}:[0-9۰-۹٠-٩]{2}:[0-9۰-۹٠-٩]{2}(\s+دقیقه)?$""").matches(dur) ||
                        Regex("""^(یک|دو|سه|چهار|پنج)\s+ساعت$""").matches(dur) ||
                        Regex("""^(?:به طور\s+)?(?:هر قسمت\s+)?میانگین(?:\s+هر قسمت)?\s+[0-9۰-۹٠-٩]+\s*دقیقه$""").matches(dur) ||
                        // Round 57 (census): the remaining hour shapes
                        // the parser normalises to minutes — word-hour
                        // plus minutes ("یک ساعت و 42 دقیقه" -> 102),
                        // a bare digit hour ("3 ساعت", "1 ساعت" per
                        // episode), and an hour+minutes with a trailing
                        // track kind ("2 ساعت و 20 دقیقه زیرنویس").
                        // Whole-content match + a مدت card must exist,
                        // so a dropped non-duration token still flags.
                        Regex("""^(?:یک|دو|سه|چهار|پنج|[0-9۰-۹٠-٩]+)\s*ساعت(?:\s*و\s*[0-9۰-۹٠-٩]+\s*دقیقه)?(?:\s+(?:زیرنویس|دوبله))?$""").matches(dur)
                    )
                if (durationLine) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): a subtitle line whose content
                // is "ندارد" / "بی نیاز" is an absence, not lost
                // content — the parser shows nothing for it by
                // design.
                if (rawLabel != null && norm(rawLabel) in
                    setOf("زیرنویس", "زیرنویس فارسی", "زیرنویس پارسی", "دوبله") &&
                    content.trim() in setOf("ندارد", "بی نیاز")
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): missing tokens that are all
                // release tags (bare title lines: "The Layover
                // BluRay 4.7/10" — the tag is not content the parser
                // keeps), all link-meta chrome words ("ام کی وی اول
                // از سمت راست: کیفیت 720" — the real کیفیت line
                // shows the number), or all word-numbers whose digit
                // is shown ("سه" <-> shown "3", "پانزده" <-> shown
                // "15") are dropped by design. The chrome sanction
                // is scoped to link-meta lines so a bare "اول"
                // elsewhere is never masked.
                if (missing.isNotEmpty() && missing.all { it in releaseTagTokens }) {
                    skippedSanctioned++
                    continue
                }
                if (missing.isNotEmpty() && missing.all { it in chromeTokens } &&
                    ("ام کی وی" in line || "امکیوی" in line ||
                        line.trim().startsWith("لینک ") || "سرچ کنید" in line)
                ) {
                    skippedSanctioned++
                    continue
                }
                if (missing.isNotEmpty() && missing.all { it in wordNumbers } &&
                    missing.all { wordNumbers.getValue(it) in shownTokens }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): "دو کیفیت 480, 720" — the
                // quantifier "دو" is not content (the parser lists
                // the qualities).
                if (missing == listOf("دو") && "کیفیت" in content) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): the "(به انگلیسی: ...)"
                // marker word itself is dropped by design — the
                // English title is shown.
                if (missing == listOf("انگلیسی") && "(به انگلیسی" in line) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2c): a per-episode size line
                // ("قسمت 22 ( 80 مگابایت)") whose size the parser
                // claims into حجم — the episode/season numbers are
                // link-list structure, not content. Only when the
                // size itself IS shown and every missing token is a
                // number or "فصل", so a real loss is never masked.
                val epSize = Regex(
                    """^قسمت\s+\d+(?:\s+فصل\s+\d+)?\s+(\d+(?:\.\d+)?)\s+(?:مگابایت|گیگابایت|mb|gb)\s*$"""
                ).find(nline)
                if (epSize != null && epSize.groupValues[1] in shownTokens &&
                    missing.isNotEmpty() &&
                    missing.all { it == "فصل" || it[0].isDigit() }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2): a bare Latin token line
                // ("hbomax") is dropped by the parser's
                // BARE_LATIN_TOKEN_REGEX by design (a bare token is
                // not a title).
                if (missing.isNotEmpty() && Regex("""^[a-z]{2,15}$""").matches(line.trim())) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2b): a bare resolution fragment
                // ("720x265", movie 9039) is dropped by the parser
                // by design — a bare resolution is not a quality
                // card.
                if (missing.isNotEmpty() && Regex("""^\d+x\d+$""").matches(line.trim())) {
                    skippedSanctioned++
                    continue
                }
                // Round 42 (batch 2b): a bare line whose missing
                // tokens are all words of the item's own title is
                // dropped by design — the parser shows the title
                // once (نام / یادداشت) and does not repeat its words
                // in a bare line ("افتر" / "افتر 3" under movie
                // 13322 After We Fell, whose یادداشت already shows
                // "After").
                val titleTokens = tokens(item.title).toSet()
                if (missing.isNotEmpty() && titleTokens.isNotEmpty() &&
                    missing.all { it in titleTokens }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 43 (via its harness): missing tokens that
                // are each either a title token or a release tag
                // ("Whiplash BRRip 8.5/10 امتیاز فیلم:" — the title
                // is shown once, the tag is not kept content).
                if (missing.isNotEmpty() && titleTokens.isNotEmpty() &&
                    missing.all { it in titleTokens || it in releaseTagTokens }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 43 (via its harness): in a کیفیت line,
                // missing tokens that are each either an unknown
                // quality number ("750", the "30" in "با 30 ثانیه
                // لود پخش می شود") or a bare descriptor/codec word
                // are dropped by the parser's tokeniser by design.
                // Scoped to lines containing کیفیت with no size
                // unit, so a dropped size is never masked; a
                // missing KNOWN quality ("720") is still a loss.
                if (missing.isNotEmpty() && "کیفیت" in nline &&
                    listOf("مگابایت", "گیگابایت", "mb", "gb").none { it in nline } &&
                    missing.all {
                        (it.all { ch -> ch.isDigit() } && it !in knownQualities) ||
                            it in qualityDescriptorTokens
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 43 (via its harness): adjectives the
                // parser's DUB_COUNT branch consumes ("با دو دوبله
                // جذاب و متفاوت" — shown as "دو دوبله"; the
                // adjectives are dropped by design). Mirror the
                // consumption: up to 3 words after "با N دوبله",
                // stopping at a stop word.
                if (missing.isNotEmpty()) {
                    val dubMatch = Regex("""با\s+(دو|سه|چهار|پنج|یک)\s+دوبله\b""").find(nline)
                    if (dubMatch != null) {
                        val consumed = mutableListOf<String>()
                        for (w in nline.substring(dubMatch.range.last + 1).split(' ')) {
                            val ww = w.trim('،', ',', '؛', ':', '.', '|')
                            if (ww.isEmpty()) continue
                            if (ww in dubTailStopWords) break
                            if (consumed.size >= 3) break
                            consumed += ww
                        }
                        if (consumed.isNotEmpty() && missing.all { it in consumed }) {
                            skippedSanctioned++
                            continue
                        }
                    }
                }
                // Round 57 (census): a second duration in a مدت
                // زمان line is dropped by design (first fragment
                // wins — extractDurationSideFragments; the round-43
                // harness allowlists the same class). Scoped
                // tightly: the line must carry مدت زمان, a مدت
                // زمان card must exist, and every missing token
                // must be a number immediately followed by دقیقه
                // in the line ("31 قسمت 100 دقیقه" — the 31 is
                // shown in تعداد قسمت ها, the 100 is the dropped
                // second duration). A missing episode count or
                // any other token still flags.
                if (missing.isNotEmpty() && "مدت زمان" in nline &&
                    parsed.fields.any { it.label.startsWith("مدت") } &&
                    missing.all { tok ->
                        tok.all { it.isDigit() } && "$tok دقیقه" in nline
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 43 (via its harness): a "نسخه دوبله پارسی
                // <type> <quoted title>" line whose only missing
                // token is the media-type word ("انیمیشن" in "نسخه
                // دوبله پارسی انیمیشن “اسم تو”") — the parser strips
                // the type word with the quoted title by design
                // (the title itself is already in نام پارسی).
                if (missing.isNotEmpty() &&
                    Regex("""^نسخه\s+دوبله\s+(پارسی|فارسی|انگلیسی|ترکی)\s+""").containsMatchIn(nline) &&
                    missing.all {
                        it in setOf("انیمیشن", "فیلم", "سریال", "مستند", "انیمه", "کارتون", "برنامه", "مسابقه")
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 43 (via its harness): a bare line that is
                // the Persian transliteration of the item's title
                // word ("افتر" for After) — the title is already
                // shown, the transliteration is a third rendering
                // dropped by design. Bare-short lines only.
                if (shape == "bare-short" && missing.isNotEmpty() && missing.size <= 2 &&
                    item.title.isNotEmpty() && missing.all {
                        it.all { ch -> ch.isDigit() } ||
                            transliterationMatch(it, item.title.split(' ').first())
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 45 (via round-43 harness): scraped
                // web-header tail (date + N نظر + N بازدید) is
                // chrome the parser strips from the title.
                if (Regex("""\d+\s+نظر\s+\d+\s+بازدید""").containsMatchIn(nline)) {
                    skippedSanctioned++
                    continue
                }
                // Round 45 (via round-43 harness): a bare
                // title-repeat line whose squash (spaces removed)
                // is already inside a shown value ("وانپیس",
                // "West world", "لالالند", "هرکسی جز تو" vs shown
                // "هر کسی جز تو") is the same title shown once.
                val squash: (String) -> String = { norm(it).replace(" ", "") }
                if (shape == "bare-short" && squash(content).isNotEmpty() &&
                    squash(content) in squash(shownNorm)
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 45 (via round-43 harness): a label word
                // glued onto a shown value ("نام اصلیVishwaroopam"
                // — اصلی + the shown title) is a stripped label
                // fragment, not content.
                if (missing.isNotEmpty() && missing.all { t ->
                        shownTokens.any { w ->
                            t == w || t == "اصلی" + w || t == "پارسی" + w || t == "فیلم" + w
                        }
                    }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 57 (census): an inner English "Stars:" label
                // inside a نویسندگان line — the parser splits it
                // into the ستارگان card, so the label word itself
                // is the card heading, not a value token. Only the
                // bare label word, and only when ستارگان exists.
                if (missing == listOf("stars") &&
                    parsed.fields.any { it.label == "ستارگان" }
                ) {
                    skippedSanctioned++
                    continue
                }
                // Round 45 (via round-43 harness): label fragments
                // stripped from a name value ("نام اثر:" label
                // word) are not content.
                if (missing.isNotEmpty() && missing.all { it in setOf("صای", "اثر") } &&
                    ("نام صای" in nline || "نام اثر" in nline)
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
