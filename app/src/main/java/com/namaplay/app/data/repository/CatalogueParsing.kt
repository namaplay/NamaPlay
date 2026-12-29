package com.namaplay.app.data.repository

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Series
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.data.model.formatDuration
import com.namaplay.app.data.model.formatDurationMinutes
import org.json.JSONObject

/**
 * Shared parsing helpers for the catalogue API
 * (https://server-hi-speed-iran.info, key in [ApiConfig]).
 */

/**
 * Duration labels the provider uses in description text, longest
 * first so "مدت زمان نمایش فیلم" wins over "مدت زمان" over "مدت".
 * Mirrors the parser's canonical duration labels
 * ([canonicalDescriptionLabel] in ExpandableTextComponent) plus the
 * "مدت فیل" typo (A Streetcar Named Desire) — a small duplication,
 * kept here so the repository fallback does not depend on the UI
 * parser. Only used for the fallback below, never for display cards.
 */
private val DESCRIPTION_DURATION_LABELS = listOf(
    "مدت زمان نمایش فیلم", "میانگین مدت زمان هر قسمت", "متوسط زمان هر قسمت",
    "مدت زمان تقریبی هر قسمت", "مدت زمان هر قسمت", "مدت زمان نمایش",
    "مدت زمان پخش", "مدت زمان سریال", "مدت زمان فیلم",
    // Round 96: approximate/qualified and synonym labels the
    // fallback used to miss entirely.
    "مدت زمان تقریبی", "مدت زمان حدودی", "مدت تقریبی",
    "مدت زمان", "طول فیلم", "مدت نمایش", "زمان نمایش",
    "مدت فیلم", "مدت فیل", "مدت هر قسمت", "مدت انیمیشن", "مدت پخش",
    "زمان هر قسمت", "زمان انیمیشن", "زمان سریال", "زمان فیلم",
    "زمان پخش", "زمان", "مدت", "Runtime", "Duration"
)
/** Specific (multi-word / synonym) labels may also split colon-less
 * ("مدت زمان 128 دقیقه", "مدت زمان »128 دقیقه"); the bare مدت/زمان
 * labels still need a colon, or plot prose would match. */
private val DESCRIPTION_DURATION_SPECIFIC_LABELS =
    DESCRIPTION_DURATION_LABELS - setOf("زمان", "مدت")
private val DESCRIPTION_DURATION_LABEL_PATTERN = cachedRegex(
    "(" + DESCRIPTION_DURATION_LABELS.joinToString("|") { Regex.escape(it) } +
        """)\s*[:：﹕∶]""",
    RegexOption.IGNORE_CASE
)
private val DESCRIPTION_DURATION_COLONLESS_PATTERN = cachedRegex(
    "(" + DESCRIPTION_DURATION_SPECIFIC_LABELS.joinToString("|") { Regex.escape(it) } +
        """)(?:\s*[:：﹕∶»\-–—=]\s*|\s+|(?=[0-9۰-۹]))""",
    RegexOption.IGNORE_CASE
)

/** A normalised runtime ("2h 8m" / "45m" / "2h"), never "0m" and
 * never a passthrough fragment ("نامشخص", "1 فصل"). */
private fun isRuntimeValue(value: String?): Boolean =
    value != null && value != "0m" &&
        cachedRegex("""^\d+h(?: \d+m)?$|^\d+m$""").matches(value)

/**
 * Parses the `duration` field and normalises it into a consistent display
 * string via [formatDuration]. Accepts a JSON number (minutes) or a string
 * ("87 min", bare "100", "2h 15m", series "1 فصل"); null / "N/A" -> null.
 *
 * Round 43: when the structured value is missing, "N/A" or unparseable
 * ("6.8", "31S min"), a movie falls back to its description's مدت /
 * مدت زمان line (18 of the 1,029 movies with no structured duration in
 * the round-42 corpus carry a usable one there). A real structured
 * value always wins over the description. Movies only: a series'
 * structured duration is its season count and a series description
 * مدت is per-episode, which must never stand in for the season count.
 *
 * Round 45: a bare structured "100" is the provider's placeholder for
 * "unknown", not a 100-minute runtime — La La Land (128 دقیقه in its
 * description) and The Big Short (130 دقیقه) both carry it, so the
 * header showed a fake "1h 40m" against the مدت زمان card. Census on
 * 13,014 cached items: bare "100" on 1,224 movies + 221 series; of
 * the 792 such movies with a description مدت only 14 actually run
 * 100 minutes (bare-numeric structured values agree with the
 * description 16 times and disagree 778, while the real "N min"
 * format agrees 36 / disagrees 11 — the round-43 "895/982 disagree"
 * was mostly this placeholder). "100 min" is the real format and
 * stays. So bare "100" counts as missing: movies fall back to the
 * description مدت (header and card agree), series show no duration
 * instead of a fake runtime in place of a season count.
 */
internal fun parseDuration(obj: JSONObject): String? {
    val isMovie = obj.optString("type") == "movie"
    val raw = obj.opt("duration")
    if (raw != null && raw != JSONObject.NULL) {
        if (raw is Number) {
            val minutes = raw.toInt()
            // Round 96: a numeric 100 is the same unknown-placeholder
            // as the bare string "100", and 0 is unknown, not "0m".
            if (minutes > 0 && minutes != 100) {
                return formatDurationMinutes(minutes)
            }
        } else if (raw.toString().trim() != "100") {
            // Round 45: bare "100" is the unknown-placeholder.
            val formatted = formatDuration(raw.toString())
            // Round 96: a movie value that is not a runtime at all
            // (passthrough noise like "نامشخص") counts as missing
            // and falls back to the description; a series season
            // count ("1 فصل") passes through as before.
            if (formatted != null && (!isMovie || isRuntimeValue(formatted))) {
                return formatted
            }
        }
    }
    if (!isMovie) return null
    return parseDurationFromDescription(obj.optString("description", ""))
}

/** Duration at the START of a مدت value (after qualifiers like
 * حدود/هر قسمت), normalised, or null — a duration buried later in
 * prose after the label is not this field's value. */
private fun durationFromValueText(after: String): String? {
    val value = after.trim()
        .trimStart('(', '[', '«', '»', '"', ' ')
        .replace(
            cachedRegex("""^(?:حدود|تقریباً|تقریبا|هر\s+قسمت|میانگین(?:\s+هر\s+قسمت)?)\s+"""),
            ""
        ).trim()
    if (value.isEmpty()) return null
    val startsWithDuration = value.first().isDigit() ||
        value.first() in '۰'..'۹' || value.first() in '٠'..'٩' ||
        cachedRegex("""^(?:یک|دو|سه|چهار|پنج|شش)\s+ساعت""").containsMatchIn(value) ||
        cachedRegex("""^PT\d""", RegexOption.IGNORE_CASE).containsMatchIn(value)
    if (!startsWithDuration) return null
    return formatDuration(value).takeIf { isRuntimeValue(it) }
}

/**
 * First usable مدت value in [description], normalised via
 * [formatDuration], or null when the description carries none —
 * the meta row then honestly omits duration instead of inventing
 * one (round 96: many movies' structured duration is the bare
 * "100" placeholder or missing, so this fallback is the only
 * source; every shape it missed showed as a missing duration).
 *
 * Shapes recognised, in line order:
 * - "مدت زمان: 128 دقیقه" anywhere in the line, not only at its
 *   start — bulleted ("✔ مدت زمان: …", "- مدت زمان: …") and
 *   mid-line after another field ("نام پارسی: شکار مدت زمان: 115
 *   دقیقه") included; the label may not start mid-word, and the
 *   value must start with the duration itself, so plot prose
 *   mentioning مدت/زمان never matches;
 * - colon-less specific labels ("مدت زمان 128 دقیقه", "مدت زمان
 *   »128 دقیقه", "مدت زمان128 دقیقه", "طول فیلم: 115 دقیقه");
 * - value before label ("115 دقیقه مدت زمان", "115 دقیقه : مدت
 *   زمان");
 * - the value on the next line when the label line is empty.
 * Unparseable values ("N/A", a bare "دقیقه" with no number,
 * "نامشخص") do not stop the search — a later مدت line may carry a
 * real value.
 */
internal fun parseDurationFromDescription(description: String?): String? {
    if (description.isNullOrBlank()) return null
    val lines = description.lines()
    for ((index, rawLine) in lines.withIndex()) {
        val line = rawLine.replace('\u200C', ' ').replace('\u0640', ' ')
            .replace(cachedRegex("\\s+"), " ").trim()
            .replace(cachedRegex("""^[✔✓•·\-–—*]+\s*"""), "")
        if (line.isEmpty()) continue
        // A bare whole-line duration ("115 دقیقه", "01:55:00").
        if (cachedRegex(
                """^(?:[0-9۰-۹٠-٩]+\s*(?:دقیقه|ساعت(?:\s*(?:و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه)?)""" +
                    """|[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?)$"""
            ).matches(line)
        ) {
            durationFromValueText(line)?.let { return it }
        }
        // Value before label, whole line ("115 دقیقه مدت زمان:").
        cachedRegex(
            """^(.{1,30}?)\s*[:：﹕∶]?\s*(?:""" +
                DESCRIPTION_DURATION_SPECIFIC_LABELS.joinToString("|") { Regex.escape(it) } +
                """)\s*[:：﹕∶]?\s*$""",
            RegexOption.IGNORE_CASE
        ).find(line)?.let { trailing ->
            durationFromValueText(trailing.groupValues[1])?.let { return it }
        }
        val matches = (
            DESCRIPTION_DURATION_LABEL_PATTERN.findAll(line) +
                DESCRIPTION_DURATION_COLONLESS_PATTERN.findAll(line)
            ).sortedBy { it.range.first }
        for (match in matches) {
            // A label glued inside a Persian word ("آخرالزمان:") is
            // not a label.
            if (match.range.first > 0 &&
                line[match.range.first - 1] in '\u0600'..'\u06FF'
            ) {
                continue
            }
            var after = line.substring(match.range.last + 1).trim()
            if (after.isEmpty()) {
                for (next in lines.subList(index + 1, lines.size)) {
                    val trimmed = next.trim()
                    if (trimmed.isEmpty()) continue
                    // Another label line (letters then a colon before any
                    // digit — "سال انتشار : 2018") is a field, not the
                    // value; a clock ("01:39:13") starts with a digit.
                    if (cachedRegex("""^[^:：﹕∶\d]{1,30}[:：﹕∶]""")
                        .containsMatchIn(trimmed)
                    ) {
                        break
                    }
                    after = trimmed
                    break
                }
            }
            if (after.isEmpty()) continue
            durationFromValueText(after)?.let { return it }
        }
    }
    return null
}

/**
 * Persian title for a catalogue item, parsed from its description.
 *
 * Verified against live responses on 2026-12-07 (675 sampled items:
 * 210 movies, 210 series, 255 search results): the API has NO separate
 * Persian-title field, but the description carries one under several
 * labels, in priority order:
 *
 * 1. "نام پارسی" / "نام فارسی", with an optional "فیلم"/"سریال"/"انیمیشن"
 *    word and any colon form — "نام پارسی:", "نام پارسی سریال :",
 *    "نام فارسی :" (series use the "سریال" form almost exclusively:
 *    107/120 series in the first sample; the old parser only matched the
 *    bare "نام پارسی:" form and missed them all).
 * 2. "نام فیلم" / "نام سریال" / "نام انیمیشن" / "نام اثر" — the older
 *    catalogue format, used when no "نام پارسی" line exists (e.g. The
 *    Odyssey: "نام فیلم: ادیسه ادیسه"; Game Of Thrones: "نام سریال:
 *    بازی تاج و تخت – Game of Thrones"). "نام دیگر فیلم" and
 *    "نام اصلی (سریال)" are NOT titles and never match.
 * 3. A bare "نام:" label (oldest entries, e.g. "نام : عشق اجاره ای"),
 *    only when it is a real label and not Persian prose.
 *
 * A candidate only counts when it contains Persian/Arabic script: some
 * descriptions repeat the English title under the same label first
 * ("نام پارسی: Breeder" then "نام پارسی: پرورش‌دهنده"), and the first
 * Latin-only candidate is skipped so the real Persian name wins. The
 * name is taken from the same line after the marker, or from the next
 * non-empty line when the marker line is empty. Arabic letter forms are
 * normalised to Persian (ي -> ی, ك -> ک) and trailing alternative
 * titles ("-- …", " – …", " / …", " , …", " | …", dash runs), a
 * trailing Latin tail ("گودال Cukur"), a parenthesised year and
 * "قسمت N"/"فصل N" labels are stripped. A bare trailing year is kept —
 * it can be part of the title ("بلید رانر 2099").
 *
 * Round 70: a mixed Latin+Persian candidate is one partially
 * translated title or a Persian title with the original glued on,
 * never a title to show mixed. Census over 8,996 cached items
 * (8,780 with a parsed Persian title): 16 mixed values — a
 * hyphen-glued Latin tail ("سیرک-The Circus"), a Latin tail plus
 * year ("جانور Jaanwar 1999", "بالا up 2009"), an embedded Latin
 * run ("لارا کرفت: Tomb Raider - گهواره زندگی"), pipe-glued fields
 * ("The Glorious Seven | محصول: 2019 | …") and Blackadder Goes
 * Forth's "نام پارسی سریال: Blackadder می رود" (verified live
 * 2026-12-15, series 34056) — the provider translated only the
 * predicate and left the subject in Latin, so the Persian side
 * ("می رود") is a verb fragment with no subject: showing the mix
 * in the header and the fragment alone in the نام پارسی card are
 * both broken. Such a candidate is rejected here (callers fall
 * back to the complete original title; the details parser keeps
 * the provider's whole value in the نام پارسی card), while glued
 * Latin tails/embedded runs strip to the complete Persian title.
 * The one legit mixed survivor is a single-letter Latin token
 * inside a Persian title ("هانتر x هانتر", Hunter x Hunter).
 *
 * Returns null when no Persian name is actually present — callers must
 * fall back to the English title. This is the provider's own Persian
 * title, never a translation. Parse rate on the live sample: 406/672
 * unique items before, 669/672 after; the 3 remaining items (two
 * in-app announcements and "The 100") carry no Persian title at all.
 */
internal fun parseFaTitle(description: String?): String? {
    if (description.isNullOrBlank()) return null
    // Normalise Arabic letter forms to their Persian equivalents for
    // MARKER matching. Only ي/ك differ in Persian use; آ/أ/إ/ؤ are
    // genuine Persian letters and are kept. The replacement is one
    // char to one char, so match offsets apply to the RAW lines too —
    // candidates are extracted raw (round 69: the provider's
    // duplicated name «اديسه ادیسه» is only recognisable as a
    // duplication while the Arabic/Persian spelling variants are
    // still distinct; normalising first made it look like a legit
    // repeated-word title). [cleanFaTitleCandidate] dedupes on the
    // raw forms, then normalises the surviving name.
    val normalised = description
        .replace('\u064A', '\u06CC') // Arabic Yeh ي -> Persian Yeh ی
        .replace('\u0643', '\u06A9') // Arabic Kaf ك -> Persian Kaf ک
    val lines = normalised.lines()
    val rawLines = description.lines()
    parseFaTitleFromMarkers(lines, rawLines, FA_TITLE_PREFERRED_MARKER)?.let { return it }
    parseFaTitleFromMarkers(
        lines, rawLines, FA_TITLE_FALLBACK_MARKER, stripLeadingDescriptor = true
    )?.let { return it }
    parseFaTitleFromMarkers(
        lines, rawLines, FA_TITLE_BARE_MARKER, bareMarker = true,
        stripLeadingDescriptor = true
    )?.let { return it }
    // Round 96 (The Hunt shape): the Persian name is in the
    // description but under no colon label the markers above know
    // — colon-less ("نام پارسی شکار 2012"), value-before-label
    // ("شکار 2012 نام پارسی"), under نام دیگر, or as a bare
    // year-suffixed head line ("شکار ۲۰۱۲"). The header showed
    // English although the name was right there; these last-resort
    // shapes catch it, in that order, before giving up.
    parseFaTitleColonless(lines, rawLines)?.let { return it }
    parseFaTitleTrailingLabel(lines, rawLines)?.let { return it }
    parseFaTitleFromMarkers(lines, rawLines, FA_TITLE_OTHER_MARKER)?.let { return it }
    parseFaTitleFromFilmList(lines)?.let { return it }
    return parseFaTitleBareYearLine(rawLines)
}


/**
 * Trilogy shape: the Persian title sits inside a «فیلم:» list
 * of the parts («؛ پیش از غروب ۲۰۰۴ Before Midnight؛ پیش از
 * نیمه‌شب ۲۰۱۳؛ Before Sunrise 1995»). The entry whose year
 * matches this film's own year (نام اصلی / سال / تاریخ line)
 * is its Persian title; a sequel entry alone never is.
 */
private fun parseFaTitleFromFilmList(lines: List<String>): String? {
    fun ascii(text: String): String = text.map { ch ->
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("")
    fun yearOf(text: String): String? =
        cachedRegex("""(19|20)[0-9]{2}""").find(ascii(text))?.value
    val ownYear = lines.firstOrNull {
        it.trim().startsWith("نام اصلی")
    }?.let { yearOf(it) } ?: lines.firstOrNull {
        val t = it.trim()
        t.startsWith("تاریخ") || t.startsWith("سال")
    }?.let { yearOf(it) }
    val ownEnglish = lines.firstOrNull {
        it.trim().startsWith("نام اصلی")
    }?.substringAfter(':', "")?.let {
        it.replace(cachedRegex("""(19|20)[0-9]{2}"""), "")
            .trim().trim('،', ',', ':', ' ')
    }?.takeIf { it.isNotEmpty() }
    for (line in lines) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("فیلم")) continue
        val colon = trimmed.indexOfFirst { it == ':' || it == '：' }
        if (colon < 0 || colon > 8) continue
        val entries = trimmed.substring(colon + 1)
            .split('؛', ';').map { it.trim() }
            .filter { it.isNotEmpty() }
        // No year anywhere in the description (the real Before
        // trilogy shape): the list enumerates the parts, this
        // film's own part is the first Persian entry and its
        // English title is absent from the list.
        val candidates = when {
            ownYear != null -> entries.filter {
                yearOf(it) == ownYear
            }
            entries.size >= 2 && ownEnglish != null &&
                entries.none {
                    it.contains(ownEnglish, ignoreCase = true)
                } -> listOf(entries.first())
            else -> emptyList()
        }
        for (entry in candidates) {
            val entryYear = yearOf(entry) ?: continue
            val head = entry.substring(
                0, ascii(entry).indexOf(entryYear)
            ).trim().trim('،', ',', ':', ' ')
            if (head.isEmpty() || head.length > 60) continue
            cleanFaTitleCandidate(
                head, stripLeadingDescriptor = false
            )?.let { return it }
        }
    }
    return null
}

/** "نام دیگر" / "سایر عناوین" — alternative titles; last resort
 * only (a Persian alternative still beats an English header). */
private val FA_TITLE_OTHER_MARKER =
    cachedRegex("""(?:نام\s+دیگر(?:\s+(?:فیلم|سریال|انیمیشن|انیمه))?|سایر\s+عناوین)\s*[:：﹕∶]""")

/** Colon-less name label at a line start ("نام پارسی شکار 2012",
 * "✔ نام فیلم شکار 2012"): the whole rest of the short line is
 * the candidate. */
private fun parseFaTitleColonless(
    lines: List<String>,
    rawLines: List<String>
): String? {
    val pattern = cachedRegex(
        """^\s*[✔✓•·\-–—*]?\s*(?:نام|عنوان)\s+(?:پارسی|فارسی|فیلم|سریال|انیمیشن|انیمه|اثر)""" +
            """(?:\s+(?:فیلم|سریال|انیمیشن|انیمه|برنامه))?\s+(.+)$"""
    )
    for ((index, line) in lines.withIndex()) {
        if (':' in line || '：' in line) continue
        val match = pattern.find(line) ?: continue
        val rawLine = rawLines.getOrElse(index) { line }
        val candidate = rawLine.substring(
            match.groups[1]?.range?.first?.coerceAtMost(rawLine.length)
                ?: continue
        ).trim()
        if (candidate.length > 60 || NAME_SENTENCE_MARKERS.containsMatchIn(candidate) ||
            candidate.split(cachedRegex("""\s+""")).size > 8
        ) {
            continue
        }
        cleanFaTitleCandidate(candidate, stripLeadingDescriptor = true)
            ?.let { return it }
    }
    return null
}

/** Value before label ("شکار 2012 نام پارسی", "شکار : نام فیلم"). */
private fun parseFaTitleTrailingLabel(
    lines: List<String>,
    rawLines: List<String>
): String? {
    val pattern = cachedRegex(
        """^(.{1,60}?)\s*[:：﹕∶]?\s*(?:نام|عنوان)\s+""" +
            """(?:پارسی|فارسی|فیلم|سریال|انیمیشن|انیمه)(?:\s+(?:فیلم|سریال|برنامه))?""" +
            """\s*[:：﹕∶]?\s*$"""
    )
    for ((index, line) in lines.withIndex()) {
        val match = pattern.find(line.trim()) ?: continue
        val candidate = match.groupValues[1].trim()
        if (candidate.isEmpty() || isNameLabelPhrase(candidate) ||
            NAME_SENTENCE_MARKERS.containsMatchIn(candidate)
        ) {
            continue
        }
        cleanFaTitleCandidate(candidate, stripLeadingDescriptor = true)
            ?.let { return it }
    }
    return null
}

/**
 * Bare year-suffixed Persian head line ("شکار ۲۰۱۲", "شکار (2012)",
 * "The Hunt شکار 2012") among the first content lines, before the
 * plot: a short Persian line ending in a year is the title with
 * its release-year disambiguator, not prose. Label lines, dub/sub
 * statements, genre lists and sentences never match.
 */
private fun parseFaTitleBareYearLine(rawLines: List<String>): String? {
    var seen = 0
    for (rawLine in rawLines) {
        val line = rawLine.trim()
            .replace(cachedRegex("""^[✔✓•·\-–—*]+\s*"""), "")
        if (line.isEmpty()) continue
        seen++
        if (seen > 8) break
        val firstWord = line.substringBefore(' ').substringBefore(':')
            .trim(':', '：', '﹕', '∶')
        // The plot has started; a year-suffixed line after it is
        // prose, not the title.
        if (firstWord in setOf("خلاصه", "داستان", "درباره", "توضیحات")) break
        // A labelled line («فیلم: پیش از غروب ۲۰۰۴», a sequel
        // entry) is a field, not a bare title line.
        if (cachedRegex("""^[^:：]{1,20}[:：]""").containsMatchIn(line)) continue
        if (line.length > 60 || !hasPersianScript(line) || '،' in line) continue
        if (firstWord in NEXT_LINE_LABEL_WORDS ||
            firstWord in setOf("دوبله", "زیرنویس", "عنوان")
        ) {
            continue
        }
        if (isNameLabelPhrase(line) || NAME_SENTENCE_MARKERS.containsMatchIn(line)) {
            continue
        }
        val yearSuffixed = cachedRegex(
            """(?:^|\s)[(\[]?(?:19|20)[0-9۰-۹٠-٩]{2}[)\]]?\s*$"""
        ).containsMatchIn(line) || cachedRegex(
            """(?:^|\s)[(\[]?[0-9۰-۹٠-٩]{4}[)\]]?\s*$"""
        ).containsMatchIn(line)
        if (!yearSuffixed) continue
        cleanFaTitleCandidate(line, stripLeadingDescriptor = true)
            ?.let { return it }
    }
    return null
}

/**
 * Round 94 (item 2) — the Persian title an item should display,
 * healed at every storage ingress. Fresh catalogue items already
 * carry [parseFaTitle]'s result, but stored copies can lose it:
 * favourites/history/followed records saved before the field
 * existed, a favourite converted to a details Movie without it, a
 * merge that overwrote it with null, or an old parser's Latin
 * duplicate. Every display surface resolves through
 * [TitleLanguage.displayTitle] correctly — the leak was always a
 * missing faTitle, never a surface ignoring it — so the fix is to
 * re-derive the name from the description the item already carries
 * whenever it is loaded or saved, instead of trusting the stored
 * field. The description parse wins (it is the provider's current
 * نام پارسی line under today's cleaning rules); a stored value with
 * Persian script is kept only when the description yields nothing
 * (e.g. a truncated stored description). A Latin-only stored value
 * is not a Persian title and resolves to null.
 */
internal fun resolvedFaTitle(faTitle: String?, description: String?): String? =
    parseFaTitle(description)
        ?: faTitle.takeIf { TitleLanguage.isPersianTitle(it) }

/**
 * Round 96 — the movie duration an item should display, healed at
 * the same storage ingress as [resolvedFaTitle]: a stored copy can
 * carry no duration (saved before the description fallback, or
 * converted from a poster/favourite that lost it) although its
 * description's مدت زمان line has the runtime, so the details
 * meta row omitted duration. A real stored runtime wins; the bare
 * "100" placeholder and a stored "1h 40m" that the description
 * contradicts (the placeholder normalised by an old parser —
 * round 45's census: only 14 of 792 such movies really run 100
 * minutes) resolve to the description value. No stored runtime
 * and no description مدت resolves to null: honestly absent, the
 * meta row omits it rather than inventing one. Movies only — a
 * series duration is its season count.
 */
internal fun resolvedMovieDuration(duration: String?, description: String?): String? {
    val fromDescription = parseDurationFromDescription(description)
    if (duration?.trim() == "100") return fromDescription
    val stored = formatDuration(duration).takeIf { isRuntimeValue(it) }
    return when {
        stored == "1h 40m" && fromDescription != null -> fromDescription
        stored != null -> stored
        else -> fromDescription
    }
}

internal fun Movie.withResolvedFaTitle(): Movie {
    val resolvedTitle = resolvedFaTitle(faTitle, description)
    val resolvedDuration =
        if (type == "movie") resolvedMovieDuration(duration, description) else duration
    return if (resolvedTitle == faTitle && resolvedDuration == duration) this
    else copy(faTitle = resolvedTitle, duration = resolvedDuration)
}

internal fun Series.withResolvedFaTitle(): Series =
    resolvedFaTitle(faTitle, description)
        .let { if (it == faTitle) this else copy(faTitle = it) }

internal fun Poster.withResolvedFaTitle(): Poster {
    val resolvedTitle = resolvedFaTitle(faTitle, description)
    val resolvedDuration =
        if (type == "movie") resolvedMovieDuration(duration, description) else duration
    return if (resolvedTitle == faTitle && resolvedDuration == duration) this
    else copy(faTitle = resolvedTitle, duration = resolvedDuration)
}

internal fun FavoriteItem.withResolvedFaTitle(): FavoriteItem {
    val resolvedTitle = resolvedFaTitle(faTitle, description)
    val resolvedDuration =
        if (type == "movie") resolvedMovieDuration(duration, description) else duration
    return if (resolvedTitle == faTitle && resolvedDuration == duration) this
    else copy(faTitle = resolvedTitle, duration = resolvedDuration)
}

/** "نام پارسی" / "نام فارسی" (also عنوان پارسی/فارسی), optional
 * فیلم/سریال/انیمیشن/برنامه/…, any colon form. */
private val FA_TITLE_PREFERRED_MARKER =
    cachedRegex(
        """(?:نام|عنوان)\s+(?:پارسی|فارسی)""" +
            """(?:\s+(?:فیلم|سریال|انیمیشن|انیمه|برنامه|کارتون|مستند|مسابقه))?\s*[:：﹕∶]"""
    )

/** Older catalogue format: "نام فیلم" / "نام سریال" / "نام انیمیشن" / "نام اثر". */
private val FA_TITLE_FALLBACK_MARKER =
    cachedRegex("""نام\s+(?:فیلم|سریال|انیمیشن|اثر)\s*[:：﹕∶]""")

/** Oldest format: a bare "نام:" label. */
private val FA_TITLE_BARE_MARKER = cachedRegex("""نام\s*[:：﹕∶]""")

/** Description label words: a next-line candidate starting with one of
 * these is another field, not the title (see [parseFaTitleFromMarkers]). */
private val NEXT_LINE_LABEL_WORDS = setOf(
    "نام", "ژانر", "محصول", "زبان", "سال", "تاریخ", "امتیاز", "رده",
    "ستارگان", "کارگردان", "کشور", "مدت", "تعداد", "سایر", "خلاصه",
    "داستان", "توضیحات", "نوع", "وضعیت", "شبکه", "کیفیت", "دوبله", "زیرنویس"
)

private fun hasPersianScript(text: String): Boolean =
    text.any {
        it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF'
    }

/**
 * First Persian-script name found under [marker] in [lines], or null.
 *
 * Markers may sit mid-line ("Jumong     نام سریال: افسانه جومونگ"), and a
 * description may carry the same label twice — first with the English
 * title, then with the Persian one — so every match is tried in order
 * and Latin-only candidates are skipped. When the marker line has no
 * name after the colon, the next non-empty line is tried, unless it
 * starts with another description label.
 */
private fun parseFaTitleFromMarkers(
    lines: List<String>,
    rawLines: List<String>,
    marker: Regex,
    bareMarker: Boolean = false,
    stripLeadingDescriptor: Boolean = false
): String? {
    for ((index, line) in lines.withIndex()) {
        val match = marker.find(line) ?: continue
        // A bare "نام:" is only a label when it is not buried in Persian
        // prose: "Kiralik Ask     نام : ..." is a label, "… به نام: …"
        // inside a synopsis sentence is not.
        if (bareMarker && hasPersianScript(line.substring(0, match.range.first))) continue
        // Candidate from the RAW line (same offsets — see
        // [parseFaTitle]): spelling variants must survive until the
        // duplication check in [cleanFaTitleCandidate].
        val rawLine = rawLines.getOrElse(index) { line }
        val after = rawLine.substring(
            (match.range.last + 1).coerceAtMost(rawLine.length)
        )
        cleanFaTitleCandidate(after, stripLeadingDescriptor)?.let { return it }
        // Round 96: a blank value OR a label phrase sitting where
        // the title should be ("نام پارسی: عنوان اصلی برنامه") is
        // not the title — the real one follows on a later line (or
        // under a repeated label, which the outer loop reaches).
        // Label-phrase lines are skipped, not treated as the value.
        if (after.isBlank() || isNameLabelPhrase(after)) {
            for (next in rawLines.subList(index + 1, rawLines.size)) {
                val trimmed = next.trim()
                if (trimmed.isEmpty()) continue
                if (isNameLabelPhrase(trimmed)) continue
                val firstWord = trimmed.substringBefore(' ').substringBefore(':')
                    .trim(':', '：', '﹕', '∶')
                if (firstWord in NEXT_LINE_LABEL_WORDS) break
                cleanFaTitleCandidate(trimmed, stripLeadingDescriptor)?.let { return it }
                break
            }
        }
    }
    return null
}

/**
 * Round 70 — whether a Persian title side is only a verb phrase
 * with no subject ("می رود", "می‌رود", "برمی گردد"): the provider
 * translated the predicate of the original title and left the
 * subject in Latin ("نام پارسی سریال: Blackadder می رود"), so the
 * Persian side alone is a fragment, never a standalone title. A
 * complete Persian title that merely contains a verb later
 * ("مردی که می رود") is not this — only a leading verb prefix
 * (می/نمی/برمی/بازمی, spaced, ZWNJ-joined or glued) counts.
 */
internal fun isPersianTitleFragment(text: String): Boolean {
    val first = text.trim().split(cachedRegex("""\s+""")).firstOrNull()
        ?.trim('«', '»', '"', '(', ')', ':', '،', ',') ?: return false
    if (first in setOf("می", "نمی", "برمی", "بازمی")) return true
    if (cachedRegex("""^(?:ن?می|برمی|بازمی)\u200C""").containsMatchIn(first)) return true
    return first in setOf(
        "میرود", "نمی‌رود", "میشود", "می‌شود", "میکند", "می‌کند",
        "میاید", "می‌آید", "میگردد", "می‌گردد", "میخواهد", "می‌خواهد",
        "میتواند", "می‌تواند", "میباشد", "می‌باشد", "برمیگردد"
    )
}

/**
 * Round 96 — a description LABEL phrase ("عنوان اصلی برنامه",
 * "نام پارسی سریال", "نام دیگر", "سایر عناوین") is never a title,
 * wherever it turns up as a name value: the provider sometimes
 * writes the next field's label where this field's value belongs
 * ("نام پارسی: عنوان اصلی برنامه", with the real title following
 * on the next line or under a repeated label). A real title that
 * merely starts with نام ("نام من خان است") is not this — a
 * modifier (اصلی/پارسی/…) or a kind word (فیلم/سریال/برنامه/…)
 * must follow نام/عنوان, and nothing else may follow those.
 */
private val NAME_LABEL_PHRASE =
    """(?:نام|عنوان)\s+(?:اصلی|پارسی|فارسی|دیگر|انگلیسی|لاتین|ژاپنی|کره‌ای|کره\s+ای|چینی|ترکی|عربی|بومی)""" +
        """(?:\s+(?:فیلم|سریال|برنامه|انیمیشن|انیمه|مستند|کارتون|مسابقه|اثر|مجموعه))?""" +
        """|(?:نام|عنوان)\s+(?:فیلم|سریال|برنامه|انیمیشن|انیمه|مستند|کارتون|مسابقه|اثر|مجموعه)""" +
        """|سایر\s+عناوین|نام\s+های\s+(?:دیگر|فارسی|انگلیسی)|عنوان\s+های\s+دیگر(?:\s+سریال)?"""

private val NAME_LABEL_PHRASE_REGEX = cachedRegex("""^(?:$NAME_LABEL_PHRASE)$""")

internal fun isNameLabelPhrase(value: String): Boolean {
    val normalised = value.trim()
        .trim('«', '»', '"', '”', '“', '(', ')', ':', '：', '،', ',', '؛', ';', ' ')
        .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        .replace('\u200C', ' ')
        .replace(cachedRegex("""\s+"""), " ").trim()
    return normalised.isNotEmpty() && NAME_LABEL_PHRASE_REGEX.matches(normalised)
}

/**
 * Round 96 — strip a label phrase glued in front of the real title:
 * "عنوان اصلی برنامه: برزرک", "عنوان اصلی برنامه برزرک" (the label
 * line and the title line glued by a continuation merge), or the
 * comma-joined duplicate "عنوان اصلی برنامه، برزرک". Returns ""
 * when the whole value is only the label phrase, so callers reject
 * it and look for the real title elsewhere. The glued (colon-less)
 * form needs the full three-word label, so a title like "نام اصلی
 * من" is untouched.
 */
internal fun stripLeadingNameLabelPhrase(value: String): String {
    var name = value.trim()
    if (isNameLabelPhrase(name)) return ""
    while (true) {
        val stripped = name
            .replace(
                cachedRegex(
                    """^(?:$NAME_LABEL_PHRASE)\s*(?:[:：»]|[،,؛;])\s*""",
                    RegexOption.DOT_MATCHES_ALL
                ), ""
            )
            .replace(
                cachedRegex(
                    """^(?:نام|عنوان)\s+(?:اصلی|پارسی|فارسی|دیگر|انگلیسی)""" +
                        """\s+(?:فیلم|سریال|برنامه|انیمیشن|انیمه|مستند|کارتون|مسابقه)\s+"""
                ), ""
            )
            .trim()
        if (stripped == name || stripped.isEmpty()) return stripped
        name = stripped
        if (isNameLabelPhrase(name)) return ""
    }
}

/**
 * Round 96 — a Persian name value polluted with a non-Persian-script
 * tail ("برزرک ベルセルク", "برزرک (ベルセルク)"): the Japanese/
 * Korean/Cyrillic/… run is the native-script title glued on, not
 * part of the Persian name. Truncate at the first letter whose
 * script is neither Arabic (Persian) nor Latin; a leading such run
 * before the Persian title strips instead. A value with no
 * Persian/Latin letter at all is a native-script name in its own
 * right and stays whole.
 */
internal fun truncateNameAtOtherScript(value: String): String {
    fun isOtherScript(ch: Char): Boolean {
        if (!ch.isLetter()) return false
        // API 23 has no Character.UnicodeScript; range checks
        // cover Arabic (incl. presentation forms) and Latin
        // (ASCII + Latin-1/extended letters) honestly.
        val code = ch.code
        val arabic = code in 0x0600..0x06FF || code in 0x0750..0x077F ||
            code in 0x08A0..0x08FF || code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
        val latin = code in 0x0041..0x005A || code in 0x0061..0x007A ||
            code in 0x00C0..0x024F || code in 0x1E00..0x1EFF
        return !arabic && !latin
    }
    val at = value.indexOfFirst { isOtherScript(it) }
    if (at < 0) return value
    val head = value.substring(0, at)
        .trim(' ', '(', '[', '«', '»', '"', ':', '：', '،', ',', '؛', ';', '-', '–', '—')
        .trim()
    if (head.any { it.isLetter() }) return head
    val rest = value.dropWhile { isOtherScript(it) || !it.isLetter() }.trim()
    return if (rest.any { it.isLetter() && !isOtherScript(it) }) {
        truncateNameAtOtherScript(rest)
    } else {
        value
    }
}

/** Sentence markers: a verb ending or terminator that says "prose". */
private val NAME_SENTENCE_MARKERS = cachedRegex(
    """\.\s| است که | می‌شود| می‌شد| می‌کند| می‌کنند| می‌کرد| است\.| می‌گردد| میگردد| می‌رود| میرود| می‌آید| میاید| شده است| شده‌اند| کرده بود| کرده است| کرده‌اند| می‌خواهد| میخواهد| می‌تواند| میتواند| می‌باشد| میباشد| روایت می| دنبال می"""
)

/**
 * Round 96 — split a description sentence/label tail out of a
 * Persian name value ("برزرک داستان گاتس، جنگجوی تنها که …",
 * "برزرک. این انیمه …", "برزرک خلاصه داستان: …"): returns the
 * title head and the prose tail (null when there is none, or when
 * the tail is not prose worth keeping). Only clear boundaries cut:
 * an embedded label with a colon, a prose-start word (داستان/
 * روایت/ماجرای/…) after a short head with a long tail, a sentence
 * terminator, or a colon/dash/comma whose tail reads as a sentence.
 * A title that STARTS with داستان/ماجرای ("داستان اسباب‌بازی",
 * "ماجرای نیمروز") and short subtitles after a colon stay whole.
 */
internal fun splitNameSentenceTail(value: String): Pair<String, String?> {
    val name = value.trim()
    fun tokens(text: String): Int =
        text.split(cachedRegex("""\s+""")).count { it.isNotEmpty() }
    fun cleanHead(text: String): String = text.trim()
        .trim('«', '»', '"', '”', '“', '(', ')', ':', '：', '،', ',', '؛', ';', '-', '–', '—', ' ')
        .trim()
    fun result(head: String, tail: String): Pair<String, String?>? {
        val clean = cleanHead(head)
        if (clean.isEmpty() || isNameLabelPhrase(clean)) return null
        val prose = tail.trim().takeIf {
            it.length >= 10 && hasPersianScript(it) && !isNameLabelPhrase(it)
        }
        return clean to prose
    }
    // Embedded label ("… خلاصه داستان: …", "… نام ژاپنی: …").
    cachedRegex(
        """\s+((?:نام|عنوان)\s+(?:اصلی|پارسی|فارسی|دیگر|ژاپنی|انگلیسی|کره‌ای|چینی|ترکی)""" +
            """(?:\s+(?:فیلم|سریال|برنامه|انیمیشن|انیمه|مستند))?""" +
            """|(?:خلاصه|داستان|درباره|توضیحات)(?:\s+(?:داستان|فیلم|سریال|برنامه|انیمه|انیمیشن))?)""" +
            """\s*[:：]\s*"""
    ).find(name)?.let { match ->
        val head = name.substring(0, match.range.first)
        val tail = name.substring(match.range.last + 1)
        val label = match.groupValues[1]
        val strongLabel = label.startsWith("خلاصه") || label.startsWith("درباره") ||
            label.startsWith("توضیحات") || label.startsWith("نام") ||
            label.startsWith("عنوان")
        if (tokens(head) in 1..8 &&
            (strongLabel || tail.length >= 25 || NAME_SENTENCE_MARKERS.containsMatchIn(tail))
        ) {
            result(head, tail)?.let { return it }
        }
    }
    // Sentence terminator ("برزرک. این انیمه …").
    cachedRegex("""[.!؟。]""").find(name)?.let { match ->
        val head = name.substring(0, match.range.first)
        val tail = name.substring(match.range.last + 1)
        if (tokens(head) in 1..8 && tail.trim().length >= 10) {
            result(head, tail)?.let { return it }
        }
    }
    // Prose-start word after a short head ("برزرک داستان گاتس …").
    for (match in cachedRegex("""\s+(داستان|روایت|ماجرای|ماجرا|درباره|خلاصه|شرح)\s+""")
        .findAll(name)) {
        val head = name.substring(0, match.range.first)
        val tail = name.substring(match.range.first).trim()
        if (tokens(head) in 1..4 &&
            (tokens(tail) >= 6 || tail.length >= 35 ||
                NAME_SENTENCE_MARKERS.containsMatchIn(tail))
        ) {
            result(head, tail)?.let { return it }
        }
    }
    // Colon/dash with a sentence tail ("برزرک: داستان …" — the
    // prose-start rule above usually catches this first; a long
    // subtitle that is plainly prose cuts here, a short one stays).
    cachedRegex("""[:：]|\s[–—-]\s""").find(name)?.let { match ->
        val head = name.substring(0, match.range.first)
        val tail = name.substring(match.range.last + 1)
        if (tokens(head) in 1..5 &&
            (tail.trim().length >= 40 ||
                (tail.trim().length >= 25 &&
                    NAME_SENTENCE_MARKERS.containsMatchIn(tail)))
        ) {
            result(head, tail)?.let { return it }
        }
    }
    // Comma with a sentence tail ("برزرک، گاتس جنگجوی تنها که … است").
    cachedRegex("""[،,]""").find(name)?.let { match ->
        val head = name.substring(0, match.range.first)
        val tail = name.substring(match.range.last + 1)
        if (tokens(head) in 1..4 && tail.trim().length >= 30 &&
            NAME_SENTENCE_MARKERS.containsMatchIn(tail)
        ) {
            result(head, tail)?.let { return it }
        }
    }
    return name to null
}

/**
 * Cleans one raw name candidate; null when it holds no Persian script
 * or only a partial translation (see [isPersianTitleFragment]).
 *
 * Keeps the first (primary) title when the provider lists alternatives
 * after "--", " – ", " — ", " / ", " , ", "|" or a run of dashes
 * ("دوستان --- فرندز", "خاندان اژدها −−−−−− خانه اژدها"); strips a
 * trailing Latin tail ("گودال Cukur"), a parenthesised year and a
 * trailing "قسمت N" / "فصل N" label. A single " - " is deliberately
 * left alone: it can join a real title, so "در برابر نوابغ - همسان"
 * stays whole. Internal ZWNJs are meaningful Persian half-spaces and
 * are kept; only stray ones at the edges are trimmed.
 *
 * Round 70 (census in [parseFaTitle]): the Latin original also glues
 * on with a script-boundary hyphen ("سیرک-The Circus"), with a year
 * ("جانور Jaanwar 1999", "شماره 9 2009 number 9"), as an embedded
 * run ("لارا کرفت: Tomb Raider - گهواره زندگی") or before a complete
 * Persian title — all strip to the Persian title. A leading Latin
 * subject before a Persian verb fragment ("Blackadder می رود") is a
 * partial translation with no complete Persian title, so the
 * candidate is rejected and the caller falls back to the original.
 */
private fun cleanFaTitleCandidate(raw: String, stripLeadingDescriptor: Boolean): String? {
    var name = raw.trim()
    if (name.isEmpty()) return null
    // Round 96: a label phrase where the title belongs
    // ("عنوان اصلی برنامه") is rejected so the caller keeps
    // looking for the real title; a label glued in front of it
    // strips. A description sentence / native-script tail glued
    // after the title ("برزرک داستان گاتس … ベルセルク") truncates
    // at the sentence/label/script boundary.
    name = stripLeadingNameLabelPhrase(name)
    if (name.isEmpty() || isNameLabelPhrase(name)) return null
    name = splitNameSentenceTail(truncateNameAtOtherScript(name)).first
    if (stripLeadingDescriptor) {
        // "نام اثر: سریال فرار از زندان" — the descriptor is not the title.
        name = name.replace(cachedRegex("""^(?:فیلم|سریال|انیمیشن)\s+"""), "")
    }
    for (separator in listOf("--", " – ", " — ", " / ", " , ", " | ", "|")) {
        val at = name.indexOf(separator)
        if (at >= 0) name = name.substring(0, at).trim()
    }
    cachedRegex("""[\-‐‑‒–—―−]{2,}""").find(name)?.let {
        name = name.substring(0, it.range.first).trim()
    }
    // Round 70: a hyphen joining the two scripts ("سیرک-The
    // Circus", "مدرسه هیولا-Cranston Academy: Monster Zone") is
    // the seam between the Persian title and the glued original,
    // not title punctuation — open it so the Latin tail strips
    // below (mirrors the details parser's round-20 rule).
    name = name
        .replace(cachedRegex("""([\u0600-\u06FF])-([\p{IsLatin}])"""), "$1 $2")
        .replace(cachedRegex("""([\p{IsLatin}])-([\u0600-\u06FF])"""), "$1 $2")
    // Trailing parenthesised year, e.g. "نام (2024)".
    name = name.replace(cachedRegex("""\(\s*\d{4}\s*\)\s*$"""), "").trim()
    // Trailing episode/season labels, e.g. "نام قسمت 3", "نام فصل 2".
    name = name.replace(cachedRegex("""\s+(?:قسمت|فصل|پارت)\s*[0-9۰-۹٠-٩]+\s*$"""), "").trim()
    // Round 70: a trailing parenthesised chunk after a mixed title
    // ("ماسک آینه ای Mirrormask (ماسک 3 )") blocks the Latin-tail
    // strip; it is a provider aside, not title text. A purely
    // Persian title's parenthesised tail is left alone.
    cachedRegex("""\s*\([^()]*\)\s*$""").find(name)?.let { paren ->
        val head = name.substring(0, paren.range.first).trim()
        if (hasPersianScript(head) && head.any {
                it.code in 0x0041..0x005A || it.code in 0x0061..0x007A ||
                    it.code in 0x00C0..0x024F || it.code in 0x1E00..0x1EFF
            }
        ) {
            name = head
        }
    }
    // Trailing Latin tail: the provider appends the original title after
    // the Persian one on some old entries ("گودال Cukur" -> "گودال").
    // Round 70: the tail may carry its year ("جانور Jaanwar 1999",
    // "بالا up 2009"), lead with it ("شماره 9 2009 number 9") or
    // contain title punctuation ("مدرسه هیولا Cranston Academy:
    // Monster Zone"). A bare trailing year after a Persian title
    // still stays ("بلید رانر 2099") — a year only strips with a
    // Latin run attached to it.
    while (true) {
        val tail = cachedRegex(
            """\s+[A-Za-zÀ-ÖØ-öø-ÿ]+(?:[\s:：\-–—]+[A-Za-zÀ-ÖØ-öø-ÿ]+)*(?:\s+\d{4})?\s*$"""
        ).find(name) ?: cachedRegex(
            """\s+\d{4}\s+[A-Za-zÀ-ÖØ-öø-ÿ]+(?:\s+\d+)?\s*$"""
        ).find(name) ?: break
        val rest = name.substring(0, tail.range.first).trim()
        if (rest.isEmpty() || !hasPersianScript(rest)) break
        name = rest
    }
    // Round 70: a leading Latin run before the Persian side. When
    // the Persian side is a verb fragment, the Latin run is the
    // untranslated subject of a partial translation
    // ("Blackadder می رود") — no complete Persian title exists, so
    // reject the candidate instead of showing the mix or the
    // fragment. Before a complete Persian title the Latin run is
    // the duplicated original and strips, mirroring the tail rule.
    cachedRegex(
        """^([A-Za-zÀ-ÖØ-öø-ÿ]+(?:\s+[A-Za-zÀ-ÖØ-öø-ÿ]+)*)\s+([\u0600-\u06FF].*)$"""
    ).find(name)?.let { leading ->
        val persianSide = leading.groupValues[2].trim()
        if (isPersianTitleFragment(persianSide)) return null
        name = persianSide
    }
    // Round 70: an embedded Latin run inside a Persian title
    // ("لارا کرفت: Tomb Raider - گهواره زندگی") is the original's
    // middle glued in; removing it rejoins the Persian title. A
    // single-letter token is part of the title itself
    // ("هانتر x هانتر") and stays.
    name = cachedRegex(
        """(?<=[\u0600-\u06FF])(\s*[:：])?\s+""" +
            """([A-Za-zÀ-ÖØ-öø-ÿ]+(?:\s+[A-Za-zÀ-ÖØ-öø-ÿ]+)*)""" +
            """\s*[-–—]?\s+(?=[\u0600-\u06FF])"""
    ).replace(name) { match ->
        val run = match.groupValues[2]
        if (run.split(' ').any { it.length >= 2 }) {
            if (match.groupValues[1].isNotEmpty()) ": " else " "
        } else {
            match.value
        }
    }
    // Round 96: the Latin-tail strips above can expose a
    // native-script tail or sentence tail that sat behind the
    // Latin run — clean once more before accepting the candidate.
    name = splitNameSentenceTail(truncateNameAtOtherScript(name)).first
    name = stripLeadingNameLabelPhrase(name)
    name = name.replace(cachedRegex("""\s+"""), " ")
        .trim(' ', '\t', '.', ',', '،', '!', '؟', '?', ';', ':')
        .trim('\u200B', '\u200C', '\u200D', '\uFEFF')
        .trim()
    if (name.isEmpty() || !hasPersianScript(name) || isNameLabelPhrase(name)) return null
    // Round 69: collapse a provider-duplicated name («اديسه ادیسه»)
    // while the raw spelling variants are still visible, then
    // normalise Arabic letter forms in the surviving name.
    return dedupeRepeatedFaTitle(name)
        .replace('\u064A', '\u06CC') // Arabic Yeh ي -> Persian Yeh ی
        .replace('\u0643', '\u06A9') // Arabic Kaf ك -> Persian Kaf ک
}

/** Arabic/Persian letter-form variants of the same word compare
 * equal; ZWNJ/ZWJ/tatweel and edge punctuation are not content. */
private fun faTitleTokenKey(token: String): String = token
    .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
    .replace('\u0629', '\u0647').replace('\u0624', '\u0648')
    .replace('\u0625', '\u0627').replace('\u0623', '\u0627')
    .replace(cachedRegex("""[\u200B\u200C\u200D\uFEFF\u0640]"""), "")
    .trim('.', ',', '،', '!', '؟', '?', ';', ':', '«', '»', '"', '\'', '(', ')', '[', ']')

private val FA_LETTER_FORM_CHARS = setOf('ي', 'ك', 'ة', 'ؤ', 'إ', 'أ', 'ٱ')

/** True when [a] and [b] are the same word written with different
 * Arabic/Persian letter forms («اديسه» / «ادیسه») — the provider's
 * duplication signature. Raw-identical tokens are NOT this: a title
 * that genuinely repeats a word repeats the identical spelling. */
private fun isLetterFormVariant(a: String, b: String): Boolean =
    a != b && faTitleTokenKey(a) == faTitleTokenKey(b) &&
        (a + b).any { it in FA_LETTER_FORM_CHARS }

/** Levenshtein distance <= 1 (one insertion, deletion or substitution). */
private fun editDistanceAtMostOne(a: String, b: String): Boolean {
    if (a == b) return true
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    if (a.length == b.length) {
        return a.indices.count { a[it] != b[it] } <= 1
    }
    val (short, long) = if (a.length < b.length) a to b else b to a
    var i = 0
    var j = 0
    var skipped = false
    while (i < short.length && j < long.length) {
        if (short[i] == long[j]) {
            i++; j++
        } else {
            if (skipped) return false
            skipped = true
            j++
        }
    }
    return true
}

/** Same word in a near spelling («ادیسه» / «اودیسه»): one edit, both
 * tokens reasonably long so short distinct words never merge. */
internal fun isNearFaTitleToken(a: String, b: String): Boolean {
    val ka = faTitleTokenKey(a)
    val kb = faTitleTokenKey(b)
    if (ka == kb) return true
    return minOf(ka.length, kb.length) >= 4 && editDistanceAtMostOne(ka, kb)
}

/**
 * Round 69 — collapse a provider-duplicated Persian name.
 *
 * The Odyssey (movie 35819) carries «نام فیلم: اديسه ادیسه» — the
 * same word twice, once with Arabic ي and once with Persian ی — and
 * a bare «اودیسه» line after it, which the details parser merged in
 * as a third copy («ادیسه ادیسه اودیسه»). Census over 7,838 نام
 * values from 7,972 cached/live items: a naive "whole value is a
 * repetition" collapse destroys real repeated-word titles
 * («آهسته آهسته», «دوران دوران» Duran Duran, «آینه آینه» Mirror
 * Mirror, «مادرت مادرت مادرت», «عاشقم باش عاشقم باش» Love Me Love
 * Me, «مامبو جامبو» Mumbo Jumbo, «تکامل کامل», «کارولینا کارولین»,
 * «راه‌ راه» = راه‌راه for Stripes). A genuine repetition repeats
 * the IDENTICAL spelling; provider duplication repeats the word in
 * a variant spelling. So only variant repetitions collapse:
 *
 * 1. The whole value is k >= 2 repetitions of one phrase (tokens
 *    equal after letter-form/ZWNJ normalisation) and at least one
 *    repetition differs from the first in Arabic/Persian letter
 *    forms — or, for a multi-token phrase, only in ZWNJ placement
 *    («گشت نیمه‌شب گشت نیمه شب»). A single-token ZWNJ-only variant
 *    is a split compound («راه‌ راه»), never collapsed. Returns one
 *    phrase.
 * 2. Three or more tokens, all near-spellings of each other
 *    ([isNearFaTitleToken]) with at least two distinct normalised
 *    forms («ادیسه ادیسه اودیسه») — returns the longest form (the
 *    most complete spelling). Two near tokens stay («مامبو جامبو»),
 *    and exact repeats stay («مادرت مادرت مادرت»).
 *
 * On the census corpus this changes exactly 1 of 7,838 values — the
 * Odyssey itself — and no legit title. Merge-level duplication (a
 * separate bare/alternative نام line near-duplicating the stored
 * value) is handled by [isNearDuplicateFaTitle] at the merge site.
 */
internal fun dedupeRepeatedFaTitle(value: String): String {
    val tokens = value.split(' ').filter { it.isNotEmpty() }
    val n = tokens.size
    if (n < 2) return value
    // 1a. Two halves that are the same phrase in variant spelling,
    //     including ZWNJ/spacing variants that change the token
    //     count («گشت نیمه‌شب گشت نیمه شب»): concatenated token keys
    //     equal, raw halves different beyond punctuation, and not a
    //     single-token compound split by ZWNJ («راه‌ راه» = راه‌راه).
    for (split in 1 until n) {
        val left = tokens.subList(0, split)
        val right = tokens.subList(split, n)
        if (left.joinToString("") { faTitleTokenKey(it) } !=
            right.joinToString("") { faTitleTokenKey(it) }
        ) {
            continue
        }
        val leftRaw = left.joinToString(" ")
        val rightRaw = right.joinToString(" ")
        val beyondPunctuation =
            leftRaw.trim('.', ',', '،', '!', '؟', '?') !=
                rightRaw.trim('.', ',', '،', '!', '؟', '?')
        val letterVariant = tokens.any { token ->
            token.any { it in FA_LETTER_FORM_CHARS }
        }
        if (beyondPunctuation && (letterVariant || left.size >= 2 || right.size >= 2)) {
            return leftRaw.replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        }
        // Identical (or punctuation-only) halves are a real
        // repeated title; no other split can be a variant repeat.
        return value
    }
    // 1b. Whole-value phrase repetition (k >= 2) with a variant
    //     spelling, token-aligned.
    for (phraseLen in 1..n / 2) {
        if (n % phraseLen != 0) continue
        val isRepetition = (phraseLen until n).all {
            faTitleTokenKey(tokens[it % phraseLen]) == faTitleTokenKey(tokens[it])
        }
        if (!isRepetition) continue
        val hasVariant = (phraseLen until n).any {
            val first = tokens[it % phraseLen]
            val again = tokens[it]
            isLetterFormVariant(first, again) ||
                // Multi-token phrase repeated with only ZWNJ
                // placement changed. Punctuation-only differences
                // («خبر داغ! خبر داغ») are stylistic, not variants.
                (phraseLen >= 2 &&
                    first.trim('.', ',', '،', '!', '؟', '?') !=
                    again.trim('.', ',', '،', '!', '؟', '?'))
        }
        // An exact repetition is a real repeated-word title; a
        // longer phrase length cannot also divide the value into a
        // variant repetition once the shortest period is exact.
        return if (hasVariant) {
            tokens.take(phraseLen).joinToString(" ")
                .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        } else {
            value
        }
    }
    // 2. Three or more near-spelling variants of one word.
    if (n >= 3 && tokens.drop(1).all { isNearFaTitleToken(tokens[0], it) }) {
        val forms = tokens.map { faTitleTokenKey(it) }.toSet()
        if (forms.size >= 2) return tokens.maxByOrNull { it.length } ?: value
    }
    return value
}

/**
 * Round 69 — whether [candidate] merely repeats the Persian name
 * already stored in [existing] in a near spelling, so merging it
 * would duplicate the name («ادیسه» stored, bare line «اودیسه»
 * arriving). True when every candidate token near-matches some
 * existing token ([isNearFaTitleToken]) and the candidate is no
 * longer than the stored value. Distinct alternative titles (any
 * token with no near match) still merge as before.
 */
internal fun isNearDuplicateFaTitle(existing: String, candidate: String): Boolean {
    val oldTokens = existing.split(' ', '،', ',').filter { it.isNotEmpty() }
    val newTokens = candidate.split(' ', '،', ',').filter { it.isNotEmpty() }
    if (oldTokens.isEmpty() || newTokens.isEmpty()) return false
    if (newTokens.size > oldTokens.size) return false
    return newTokens.all { new ->
        oldTokens.any { old -> isNearFaTitleToken(old, new) }
    }
}

/**
 * Whether an episode row is a teaser/trailer, not a real episode.
 *
 * Verified against live /api/season/by/serie responses on 2026-12-07
 * (40 series, ~200 season objects): the ONLY teaser spelling the API
 * sends is an episode titled exactly "تیزر" (8 occurrences; no "teaser",
 * "تریلر" or numbered variant). There is no type/flag field on episodes —
 * the title is the marker. A teaser is still a watchable trailer row, so
 * this only excludes it from *counts* (see [countLogicalSeasonsAndEpisodes]);
 * the episode list itself keeps the row.
 */
internal fun isTeaserEpisode(title: String?): Boolean {
    val t = title?.trim().orEmpty()
    if (t.isEmpty()) return false
    if (t.equals("تیزر", ignoreCase = true) || t.equals("teaser", ignoreCase = true) ||
        t.equals("تریلر", ignoreCase = true) || t.equals("trailer", ignoreCase = true)
    ) return true
    // "تیزر ..." / "Teaser: ..." — a teaser with a suffix is still a teaser.
    return t.startsWith("تیزر ") || t.startsWith("تیزر-") || t.startsWith("تیزر:") ||
        t.lowercase().startsWith("teaser ") || t.lowercase().startsWith("teaser:") ||
        t.startsWith("تریلر ") || t.startsWith("تریلر-")
}

/** Persian ordinal words the API uses in season titles ("فصل اول ..."). */
private val PERSIAN_ORDINALS = mapOf(
    "اول" to 1, "یکم" to 1, "دوم" to 2, "سوم" to 3, "چهارم" to 4, "پنجم" to 5,
    "ششم" to 6, "هفتم" to 7, "هشتم" to 8, "نهم" to 9, "دهم" to 10,
    "یازدهم" to 11, "دوازدهم" to 12, "سیزدهم" to 13, "چهاردهم" to 14,
    "پانزدهم" to 15, "شانزدهم" to 16, "هفدهم" to 17, "هجدهم" to 18,
    "نوزدهم" to 19, "بیستم" to 20,
    // Round 110: round tens past 20 (long-running series pass
    // season 20; compounds like "بیست و یکم" are composed in
    // parsePersianOrdinal below).
    "سی‌ام" to 30, "سی ام" to 30, "چهلم" to 40, "پنجاهم" to 50,
    "شصتم" to 60, "هفتادم" to 70, "هشتادم" to 80, "نودم" to 90,
    "صدم" to 100
)

/** Persian tens words that head a compound ordinal ("بیست و یکم" = 21). */
private val PERSIAN_TENS = mapOf(
    "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50,
    "شصت" to 60, "هفتاد" to 70, "هشتاد" to 80, "نود" to 90
)

/**
 * Persian ordinal at the START of [text]: a single word
 * ("اول".."بیستم", "سی‌ام") or a compound past 20
 * ("بیست و یکم" 21, "سی و دوم" 32, ZWNJ or space joined).
 * Null when [text] does not start with one.
 */
private fun parsePersianOrdinal(text: String): Int? {
    val normalized = text.replace('\u200C', ' ').trim()
    // Compounds first: "بیست و یکم" must not match the bare
    // tens word "بیست" (20) as a prefix and stop there.
    for ((tensWord, tens) in PERSIAN_TENS) {
        if (!normalized.startsWith("$tensWord و ")) continue
        val rest = normalized.removePrefix("$tensWord و ").trim()
        val unit = PERSIAN_ORDINALS.entries
            .filter { it.value in 1..9 }
            .firstOrNull { (word, _) ->
                rest == word || rest.startsWith("$word ") ||
                    rest.startsWith("$word،") ||
                    rest.startsWith("$word,") ||
                    rest.startsWith("$word(") ||
                    rest.startsWith("$word:") ||
                    rest.startsWith("$word-")
            }?.value
        if (unit != null) return tens + unit
    }
    // Longest keys first so "سی ام" wins over a shorter prefix.
    for ((word, value) in PERSIAN_ORDINALS.entries
        .sortedByDescending { it.key.length }) {
        val key = word.replace('\u200C', ' ')
        if (normalized == key || normalized.startsWith("$key ") ||
            normalized.startsWith("$key،") ||
            normalized.startsWith("$key,") ||
            normalized.startsWith("$key(") ||
            normalized.startsWith("$key:") ||
            normalized.startsWith("$key-")
        ) {
            return value
        }
    }
    return null
}

/** English ordinal/cardinal words for season titles past 20. */
private val ENGLISH_SEASON_WORDS = mapOf(
    "one" to 1, "first" to 1, "two" to 2, "second" to 2,
    "three" to 3, "third" to 3, "four" to 4, "fourth" to 4,
    "five" to 5, "fifth" to 5, "six" to 6, "sixth" to 6,
    "seven" to 7, "seventh" to 7, "eight" to 8, "eighth" to 8,
    "nine" to 9, "ninth" to 9, "ten" to 10, "tenth" to 10,
    "eleven" to 11, "eleventh" to 11, "twelve" to 12, "twelfth" to 12,
    "thirteen" to 13, "thirteenth" to 13, "fourteen" to 14,
    "fourteenth" to 14, "fifteen" to 15, "fifteenth" to 15,
    "sixteen" to 16, "sixteenth" to 16, "seventeen" to 17,
    "seventeenth" to 17, "eighteen" to 18, "eighteenth" to 18,
    "nineteen" to 19, "nineteenth" to 19, "twenty" to 20,
    "twentieth" to 20, "thirty" to 30, "thirtieth" to 30,
    "forty" to 40, "fortieth" to 40, "fifty" to 50, "fiftieth" to 50,
    "sixty" to 60, "sixtieth" to 60, "seventy" to 70,
    "seventieth" to 70, "eighty" to 80, "eightieth" to 80,
    "ninety" to 90, "ninetieth" to 90, "hundred" to 100,
    "hundredth" to 100
)

private val ENGLISH_TENS = mapOf(
    "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
    "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
)

/**
 * English season word at the START of [text]: single
 * ("twenty", "twentieth") or compound past 20
 * ("twenty-one", "twenty first" = 21). Null otherwise.
 */
private fun parseEnglishSeasonWord(text: String): Int? {
    val normalized = text.lowercase().replace('-', ' ').trim()
    val words = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    val tens = ENGLISH_TENS[words[0]]
    if (tens != null && words.size > 1) {
        val unit = ENGLISH_SEASON_WORDS[words[1]]
            ?.takeIf { it in 1..9 }
        if (unit != null) return tens + unit
    }
    return ENGLISH_SEASON_WORDS[words[0]]
}

private fun digitsToInt(digits: String): Int? =
    digits.map { Character.digit(it, 10) }.joinToString("")
        .toIntOrNull()

/**
 * Logical season number parsed from an API season title.
 *
 * Season titles are usually "فصل <ordinal> [quality]
 * [زیرنویس|دوبله پارسی]", e.g. "فصل اول 720 زیرنویس"
 * (verified live 2026-12-07). Round 110 widened the shapes
 * that used to return null (and so fell back to the raw
 * season id, splitting one logical season in two):
 * glued digits ("فصل۲", "Season2"), digit seasons past 20
 * ("فصل ۲۱", "Season 21"), Persian compound ordinals
 * ("فصل بیست و یکم") and English words ("Season twenty-one",
 * "Season Twenty First"). Returns null when the title
 * carries no recognisable season number, so callers can
 * fall back to the raw season id.
 */
internal fun parseLogicalSeasonNumber(seasonTitle: String?): Int? {
    if (seasonTitle.isNullOrBlank()) return null
    val title = seasonTitle.trim()
    // Persian: فصل glued to digits, or فصل + ordinal words.
    cachedRegex("""فصل\s*[:#-]?[ ]*([0-9۰-۹٠-٩]+)""")
        .find(title)?.let { return digitsToInt(it.groupValues[1]) }
    cachedRegex("""فصل[\s\u200C]+(.+)""").find(title)?.let { match ->
        parsePersianOrdinal(match.groupValues[1])?.let { return it }
    }
    // English: Season2 / Season 21 / Season twenty-one.
    cachedRegex("""(?i)(?:^|[\s._\-(\[])season\s*[:#-]?[ ]*([0-9]+)""")
        .find(title)?.let { return it.groupValues[1].toIntOrNull() }
    cachedRegex("""(?i)(?:^|[\s._\-(\[])season[\s\-]+(.+)""")
        .find(title)?.let { match ->
            parseEnglishSeasonWord(match.groupValues[1])
                ?.let { return it }
        }
    return null
}

/**
 * THE episode-number parser (round 110: three copies —
 * count, link groups, new-episode detector — had drifted;
 * the count copy still matched the "ep" inside "Deep 2").
 * "قسمت 12" / "قسمت۱۲", "S01E12", "Episode 12" / "Episode12",
 * "Ep. 12" / "(ep12)"; null when unnumbered. Latin forms
 * require a word boundary before them, so "Deep 2" /
 * "Step 12" / "Class01E12" invent no episode number.
 */
internal fun parseEpisodeNumber(title: String): Int? {
    val digits = cachedRegex(
        """(?i)(?:^|[\s._\-(\[])s[0-9۰-۹٠-٩]+e([0-9۰-۹٠-٩]+)"""
    ).find(title)?.groupValues?.get(1)
        ?: cachedRegex("""قسمت\s*[:#-]?[ ]*([0-9۰-۹٠-٩]+)""")
            .find(title)?.groupValues?.get(1)
        ?: cachedRegex(
            """(?i)(?:^|[\s._\-(\[])(?:episode|ep)\.?\s*[:#-]?[ ]*([0-9۰-۹٠-٩]+)"""
        ).find(title)?.groupValues?.get(1)
    if (digits != null) return digitsToInt(digits)
    // "1x12" season×episode form. The season part is small, so a
    // picture dimension ("1280x720") can never pose as one.
    cachedRegex("""(?<![0-9])([0-9]{1,2})x([0-9]{1,3})(?![0-9])""",
        RegexOption.IGNORE_CASE).find(title)?.let { match ->
        val season = match.groupValues[1].toIntOrNull()
        val episode = match.groupValues[2].toIntOrNull()
        if (season != null && season in 1..50 &&
            episode != null && episode in 1..200
        ) return episode
    }
    // Ordinal-word episode titles: «قسمت اول», «قسمت بیست و یکم»,
    // "Episode One", "Episode Twenty First". A variant track
    // that numbers its episodes with words while its twin uses
    // digits (or another word form) is the same episode list —
    // without this, the count fell back to raw titles and every
    // variant suffix («زیرنویس» vs «دوبله») double-counted it
    // (Breaking Bad showed 124 episodes for 62).
    cachedRegex("""قسمت[\s\u200C]*[:#-]?[\s\u200C]+(.+)""")
        .find(title)?.let { match ->
            parsePersianOrdinal(match.groupValues[1])?.let { return it }
            parsePersianCardinal(match.groupValues[1])?.let { return it }
        }
    cachedRegex(
        """(?i)(?:^|[\s._\-(\[])(?:episode|ep)\.?\s*[:#-]?[\s\-]+(.+)"""
    ).find(title)?.let { match ->
        parseEnglishSeasonWord(match.groupValues[1])?.let { return it }
    }
    return null
}

/** Persian cardinal at the START of [text] («قسمت یک/دو/…»),
 * single word or compound («بیست و یک» = 21). */
private fun parsePersianCardinal(text: String): Int? {
    val normalized = text.replace('\u200C', ' ').trim()
    for ((tensWord, tens) in PERSIAN_TENS) {
        if (!normalized.startsWith("$tensWord و ")) continue
        val rest = normalized.removePrefix("$tensWord و ").trim()
        val unit = PERSIAN_CARDINALS.entries
            .filter { it.value in 1..9 }
            .firstOrNull { (word, _) ->
                rest == word || rest.startsWith("$word ") ||
                    rest.startsWith("$word،") ||
                    rest.startsWith("$word,") ||
                    rest.startsWith("$word(") ||
                    rest.startsWith("$word:") ||
                    rest.startsWith("$word-")
            }?.value
        if (unit != null) return tens + unit
    }
    for ((word, value) in PERSIAN_CARDINALS.entries
        .sortedByDescending { it.key.length }) {
        if (normalized == word || normalized.startsWith("$word ") ||
            normalized.startsWith("$word،") ||
            normalized.startsWith("$word,")
        ) return value
    }
    return null
}

private val PERSIAN_CARDINALS = mapOf(
    "یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
    "شش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
    "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14,
    "پانزده" to 15, "شانزده" to 16, "هفده" to 17, "هجده" to 18,
    "نوزده" to 19, "بیست" to 20, "سی" to 30, "چهل" to 40,
    "پنجاه" to 50, "شصت" to 60, "هفتاد" to 70, "هشتاد" to 80,
    "نود" to 90, "صد" to 100
)

/**
 * Episode number named by a source URL's path ("…S01E12…",
 * "…1x12…", "…episode-12…", "…ep12…"), or null. The reliable
 * witness when episode titles carry no number at all (bare
 * names, one track Persian and its twin English). Query and
 * host are never read; a picture dimension is not an episode.
 */
internal fun episodeNumberFromUrl(url: String?): Int? {
    if (url.isNullOrBlank()) return null
    val withoutQuery = url.substringBefore('?').substringBefore('#')
    val path = if ("://" in withoutQuery) {
        withoutQuery.substringAfter("://").substringAfter('/', "")
    } else withoutQuery
    cachedRegex("""(?i)(?:^|[^a-z0-9])s[0-9]{1,2}e([0-9]{1,3})(?![0-9])""")
        .find(path)?.let { return it.groupValues[1].toIntOrNull() }
    cachedRegex("""(?i)(?:^|[^a-z0-9])(?:episode|ep)[._\-]?([0-9]{1,3})(?![0-9])""")
        .find(path)?.let { return it.groupValues[1].toIntOrNull() }
    cachedRegex("""(?<![0-9])([0-9]{1,2})x([0-9]{1,3})(?![0-9])""",
        RegexOption.IGNORE_CASE).find(path)?.let { match ->
        val season = match.groupValues[1].toIntOrNull()
        val episode = match.groupValues[2].toIntOrNull()
        if (season != null && season in 1..50 &&
            episode != null && episode in 1..200
        ) return episode
    }
    return null
}

/** Words that name the TRACK, not the episode: two variant
 * titles differing only by these are one episode. */
private val EPISODE_TRACK_WORDS = setOf(
    "زیرنویس", "دوبله", "پارسی", "فارسی", "سرور", "سریع", "دوم",
    "عادی", "نیم", "بها", "کیفیت", "x264", "x265", "hevc",
    "fullhd", "full", "hd", "sd", "bluray", "web", "dl", "webdl",
    "hdtv", "480p", "540p", "576p", "720p", "1080p", "1440p",
    "2160p", "480", "540", "576", "720", "1080", "1440", "2160"
)

/**
 * An episode title reduced to its identity: letter forms and
 * digit scripts folded, punctuation/ZWNJ flattened, and track
 * words (quality, زیرنویس/دوبله, «سرور سریع»…) removed, so
 * «قسمت اول زیرنویس 720» and «قسمت اول دوبله (سرور سریع)»
 * are the same episode even before ordinal parsing.
 */
internal fun normalizedEpisodeTitle(title: String): String =
    title.lowercase()
        .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        .replace('\u0629', '\u0647').replace('\u200C', ' ')
        .map { c ->
            val digit = Character.digit(c, 10)
            if (digit in 0..9) '0' + digit else c
        }.joinToString("")
        .replace(cachedRegex("""[^\p{L}\p{N}]+"""), " ")
        .split(' ')
        .filter { it.isNotEmpty() && it !in EPISODE_TRACK_WORDS }
        .joinToString(" ")

/**
 * Logical season + episode counts for a series, from the raw seasons list.
 *
 * Root cause of the wrong counts (verified live 2026-12-07): the API returns
 * ONE season object per quality variant of the same logical season, so the
 * raw list double- (or triple-)counts everything. E.g. Gordon (id 36290):
 * description says 1 season / 7 episodes, but /api/season/by/serie returns
 * "فصل اول 720 زیرنویس" (7 eps) AND "فصل اول 1080 زیرنویس" (7 eps) — the
 * naive `seasons.size` / `sumOf { episodes.size }` showed "2 seasons ·
 * 14 episodes". Frank Riva (36245, 2 فصل / 6 قسمت) returned 4 season objects
 * (فصل اول/دوم × 720/1080) for the same reason. Cross-checked against the
 * description's own numbers ("N فصل" in `duration`, "تعداد قسمت ها: N قسمت"
 * in the description) on 24 sampled series: naive counting mismatched 21/24;
 * this logical counting matches 17/24, and the other 7 are still-airing
 * series where the API simply has fewer episodes released than the
 * description's planned total (e.g. The Sacred Jewel: 14 planned, 2 released
 * + 1 teaser) — the count then correctly shows what is actually available.
 *
 * Rules: group raw seasons by logical season number (unparseable titles fall
 * back to their raw season id, so nothing is ever under-counted); within a
 * logical season, de-duplicate episodes across its variant tracks by
 * episode identity — the number in the title (digits or ordinal words,
 * [parseEpisodeNumber]), else the number a source URL names
 * ([episodeNumberFromUrl]), else the track-word-stripped title
 * ([normalizedEpisodeTitle]); exclude teasers ([isTeaserEpisode]); a
 * logical season with no real episodes (e.g. a teaser-only season) does
 * not count as a season. The raw seasons list is left untouched — it
 * doubles as the season/track picker (720 vs 1080 are separate
 * selectable tracks), so only the *count* is de-duplicated.
 *
 * Two variant shapes identity alone cannot merge, both seen as a
 * doubled total (Breaking Bad: 5 seasons, 124 episodes for 62):
 * tracks whose titles share nothing at all (one Persian names, one
 * English, no numbers anywhere) and tracks numbered absolutely
 * (season 5 as 47–62 beside its twin's 1–16). Variant season
 * objects are the same season's tracks, each listing that season
 * from its first episode, so when every variant is unnumbered the
 * season holds the largest variant's count, and when fully
 * numbered variants are equal-length consecutive ranges that are
 * neither identical nor adjacent (adjacent ranges are genuinely
 * complementary tracks and stay unioned) the season holds one
 * range's count. A partial variant (a lagging 1080 track) still
 * unions by identity and never shrinks the total.
 *
 * This is the ONE counting path: details header, followed-series
 * baseline and new-episode detection all read it, and cards /
 * search / bookmarks show only the catalogue's season string, so
 * no surface can double-count on its own.
 *
 * Returns (logicalSeasonCount, distinctRealEpisodeCount).
 */
internal fun countLogicalSeasonsAndEpisodes(seasons: List<Season>): Pair<Int, Int> {
    val variantsBySeason = linkedMapOf<String, MutableList<List<Episode>>>()
    for (season in seasons) {
        val key = parseLogicalSeasonNumber(season.title)?.let { "season-$it" }
            ?: "raw-${season.id}"
        val real = season.episodes.filterNot { isTeaserEpisode(it.title) }
        if (real.isNotEmpty()) {
            variantsBySeason.getOrPut(key) { mutableListOf() }.add(real)
        }
    }
    return variantsBySeason.size to
        variantsBySeason.values.sumOf { countSeasonVariants(it) }
}

/** Distinct real episodes in one logical season's variant tracks. */
private fun countSeasonVariants(variants: List<List<Episode>>): Int {
    fun numberOf(episode: Episode): Int? =
        parseEpisodeNumber(episode.title)
            ?: episode.sources.firstNotNullOfOrNull {
                episodeNumberFromUrl(it.url)
            }
    val identitySets = variants.map { variant ->
        variant.map { episode ->
            numberOf(episode)?.let { "n:$it" }
                ?: "t:${normalizedEpisodeTitle(episode.title)}"
        }.toSet()
    }
    val union = identitySets.fold(emptySet<String>()) { acc, set -> acc + set }
    if (variants.size < 2) return union.size
    val numberedSets = variants.map { variant ->
        variant.mapNotNull { numberOf(it) }.toSet()
    }
    val allUnnumbered = numberedSets.all { it.isEmpty() }
    if (allUnnumbered) {
        // Same season, tracks in different words/languages: the
        // largest track is the season (see the counting doc).
        return identitySets.maxOf { it.size }
    }
    val unnumberedVariants = variants.indices
        .filter { numberedSets[it].isEmpty() }
    if (unnumberedVariants.isNotEmpty()) {
        // A wholly unnumbered track beside numbered ones is the
        // same season in other words: it only adds episodes
        // beyond what the numbered tracks already account for.
        val base = variants.indices
            .filter { it !in unnumberedVariants }
            .fold(emptySet<String>()) { acc, index ->
                acc + identitySets[index]
            }
        val excess = unnumberedVariants.maxOf {
            (identitySets[it].size - base.size).coerceAtLeast(0)
        }
        return base.size + excess
    }
    val fullyNumbered = variants.indices.all { index ->
        numberedSets[index].size == identitySets[index].size &&
            variants[index].all { numberOf(it) != null }
    }
    if (fullyNumbered) {
        val sizes = numberedSets.map { it.size }.toSet()
        val ranges = numberedSets.map { set ->
            val sorted = set.sorted()
            sorted.first() to sorted.last()
        }
        val consecutive = numberedSets.all { set ->
            set.size == (set.max() - set.min() + 1)
        }
        val adjacent = ranges.indices.any { i ->
            ranges.indices.any { j ->
                i != j && ranges[i].second + 1 == ranges[j].first
            }
        }
        if (sizes.size == 1 && consecutive && !adjacent &&
            union.size > sizes.single()
        ) return sizes.single()
    }
    return union.size
}
