package com.namaplay.app.data.repository

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.isTrailerQuality
import java.util.Locale

/**
 * File sizes from the description's "حجم:" line (round 13).
 *
 * Round 12 concluded sizes were NOT possible because source objects carry
 * only {id, quality, type, url} (885 sources sampled, 0 with a size field).
 * Jason's screenshot proved the data exists in the DESCRIPTION instead, in
 * two provider formats — verified live 2026-12-07 on 150 movies + 150 series
 * from /api/movie/by/filtres and /api/serie/by/filtres:
 *
 * MOVIES — one line, sizes in ascending-quality order, matched to the
 * "کیفیت:" list positionally AFTER sorting the qualities ascending:
 *   کیفیت: 480-----720-----1080
 *   حجم: 751 مگابایت + 1.3 گیگابایت + 2.4 گیگابایت
 * The کیفیت list is usually ascending, but 5/150 sampled movies list it
 * scrambled ("720-----1080-----480", "1080x265------720x265") while the
 * sizes stay ascending — so positional matching would invert those
 * (a 480 file larger than the 1080 file). Sorting the qualities and
 * assigning the sizes in listed order matches the physical order in all
 * cases. The screenshot's RTL display shows 1080 first, but the raw
 * string order is 480/720/1080, so 480 -> 751 MB, 720 -> 1.3 GB,
 * 1080 -> 2.4 GB — NOT 1080 -> 751 MB as the RTL reading suggests.
 *
 * SERIES — an explicit per-quality block, each size labelled with its
 * quality (no positional guessing needed):
 *   حجم:   کیفیت 480 (286 مگابایت )
 *   کیفیت 720 (627 مگابایت )
 *   کیفیت 1080 (2.1 گیگابایت )
 * Ranges also occur ("کیفیت 480 ( 187-----211 مگابایت )", sometimes with
 * a unit on each side: "(881 مگابایت-----1.2گیگابایت)") — per-episode
 * sizes vary, so the range is kept as [bytes, maxBytes].
 *
 * Safety rules — a size is shown ONLY when confidently matched, never
 * invented:
 * - Movies: quality count must equal size count; the sorted assignment
 *   must be monotonically non-decreasing in quality (a bigger quality
 *   with a smaller file fails the whole item); a quality number that
 *   appears twice in the کیفیت list (e.g. "720x265-----1080-----720")
 *   gets no size at all — the other qualities still get theirs.
 * - A bare number segment ("456 + 850 مگابایت + ...") reads as megabytes:
 *   in all 56 sampled occurrences it is the first (smallest) size, a
 *   3-digit integer below the following MB value.
 * - "265" in a کیفیت list is a codec marker (x265), not a quality, and
 *   is ignored; only 240/360/480/540/720/1080/1440/2160 count.
 * - Counts that cannot be reconciled (e.g. 4 sizes for 2 qualities when
 *   a movie has زیرنویس + دوبله tracks) show nothing.
 * - Series pairs are explicit, so they need no monotonic gate (one
 *   sampled series, Cadfael, genuinely lists 1080 smaller than 720).
 *
 * Live-sample coverage with this exact algorithm: movies 146/150 items
 * get at least one size, 139/150 get every quality sized, 365/392 (93%)
 * quality-bearing sources sized; the 4 with nothing are 1 in-app
 * announcement (no حجم/کیفیت at all) and 3 count-mismatched items.
 * Series 150/150 items, 332 quality->size pairs, 73 of them ranges.
 *
 * Round 17 — duplicate/variant qualities now get sizes too. The old
 * movie matcher sorted the quality numbers and assigned the sizes in
 * listed order, then dropped any quality number that appeared twice
 * (plain + x265) and failed the whole item when the assignment was not
 * monotonic — so Wildwood ("1080x265------720x265------1080 FULL HD
 * ------720------480" / "563 مگابایت + 1.5 گیگابایت + 1.1 گیگابایت +
 * 2.3 گیگابایت + 7.9 گیگابایت") got no size at all and حجم stayed a
 * separate card. The new matcher sorts BOTH sides and breaks ties
 * inside one quality number by variant (x265 first — the smaller
 * encode — then plain, then FULL HD / BluRay), so Wildwood maps
 * 480 -> 563 MB, 720 x265 -> 1.1 GB, 720 -> 1.5 GB, 1080 x265 ->
 * 2.3 GB, 1080 FULL HD -> 7.9 GB. Raw positional mapping was checked
 * and is impossible for Wildwood (it would give the 480 file 7.9 GB
 * and the 1080 FULL HD file 1.1 GB). Sizes are returned as
 * [QualitySizePair]s keyed by display token ("720 x265"), not by
 * number, so the two 720s keep different sizes; source attachment
 * matches by normalised token first and falls back to the number
 * only when it is unambiguous. Live sample (2026-12-07, 150 movies +
 * 150 series): movies with matching counts 146/146 now get every
 * quality sized (was 140/146 — the 6 duplicate-number items: 5
 * partial, Wildwood none); the 3 count-mismatched movies still get
 * nothing; series 150/150 explicit pairs, unchanged.
 */

/** One quality's file size from the description; [maxBytes] is the top of
 * a provider-stated per-episode size range, null for a single size. */
internal data class QualitySize(val bytes: Long, val maxBytes: Long? = null)

/**
 * One quality token ("720 x265", "1080 FULL HD", or a bare number for
 * series) with its confidently matched size (round 17). Tokens keep
 * their variant so two qualities with the same number hold different
 * sizes — a number-keyed map cannot represent that.
 */
internal data class QualitySizePair(val token: String, val size: QualitySize)

private val KNOWN_QUALITIES = setOf("144", "240", "360", "480", "540", "576", "720", "1080", "1440", "2160")

private val DIGIT_RUN = cachedRegex("""[0-9۰-۹٠-٩]+""")

private const val SIZE_NUMBER = """[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?"""
/** Round 20: tolerate the provider's unit typos — "گگابایت"
 * (Talaash: "1.03 گگابایت + …") and a missing final "ت"
 * ("مگابای" / "گیگابای"). */
private const val SIZE_UNIT = """(?:مگا\s?بای(?:ت)?|گیگا\s?بای(?:ت)?|گیگابیات|گبگابایت|گگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB)"""

/** "کیفیت 480 (286 مگابایت)" / "کیفیت 480 ( 187-----211 مگابایت )" /
 * "کیفیت 480 (881 مگابایت-----1.2گیگابایت)" / "کیفیت 720x265 (184---
 * 207 مگابایت)" (Severance: a codec variant before the paren) /
 * "کیفیت 720 دوبله پارسی ( 1.3 گیگابایت )" (descriptor words between
 * the number and the paren) / a bare "720x265 (340----373 مگابایت)"
 * line inside the حجم block with no کیفیت prefix at all (Pride and
 * Prejudice). Groups: 1 quality, 2 variant ("x265"/""), 3 first
 * number, 4 first unit (optional), 5 second number (optional), 6 second
 * unit (optional), 7 trailing unit (always present — a range may carry
 * its unit only at the end). */
private val EXPLICIT_SIZE = cachedRegex(
    """(?:کیفیت\s*)?([0-9۰-۹٠-٩]+)(\s*x\s*265)?(?:\s+[^\s()]+){0,4}?\s*\(\s*($SIZE_NUMBER)\s*($SIZE_UNIT)?\s*""" +
        """(?:[-–—]+\s*($SIZE_NUMBER)\s*($SIZE_UNIT)?)?\s*($SIZE_UNIT)\s*\)""",
    RegexOption.IGNORE_CASE
)

private val VOLUME_SEGMENT_SIZE = cachedRegex(
    """^($SIZE_NUMBER)\s*($SIZE_UNIT)$""", RegexOption.IGNORE_CASE
)

/** A size range inside one حجم segment ("328----458 مگابایت"): exactly
 * two numbers, a run of 2+ dashes, one unit. Groups: 1 lo, 2 hi, 3 unit. */
private val VOLUME_RANGE = cachedRegex(
    """^($SIZE_NUMBER)\s*[-–—−]{2,}\s*($SIZE_NUMBER)\s*($SIZE_UNIT)$""",
    RegexOption.IGNORE_CASE
)

/** A "تا" range ("119 تا 285 مگابایت", House MD): groups 1 lo,
 * 2 hi, 3 unit. */
private val VOLUME_TA_RANGE = cachedRegex(
    """^($SIZE_NUMBER)\s*تا\s*($SIZE_NUMBER)\s*($SIZE_UNIT)$""",
    RegexOption.IGNORE_CASE
)

/** A bare unit word ("مگابایت") with no number of its own. */
private val SIZE_UNIT_ONLY = cachedRegex(
    """^(?:مگا\s?بای(?:ت)?|گیگا\s?بای(?:ت)?|گبگابایت|گگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB)$""",
    RegexOption.IGNORE_CASE
)

/** Persian/Arabic-Indic digits -> ASCII; non-digits are dropped. */
private fun String.toAsciiDigits(): String {
    val sb = StringBuilder(length)
    for (c in this) {
        val d = Character.digit(c, 10)
        if (d >= 0) sb.append(d)
    }
    return sb.toString()
}

/** "1.3" / "۱٫۳" / "1,3" + unit -> bytes (1024-based, matching
 * [com.namaplay.app.utils.CacheUtils.formatSize] so values round-trip). */
private fun parseSizeBytes(numberText: String, unitText: String): Long? {
    val sb = StringBuilder()
    for (c in numberText) {
        when {
            c == '.' || c == ',' || c == '/' || c == '٫' -> sb.append('.')
            Character.digit(c, 10) >= 0 -> sb.append(Character.digit(c, 10))
        }
    }
    val value = sb.toString().toDoubleOrNull() ?: return null
    val multiplier = when (unitText.replace(" ", "").lowercase(Locale.ROOT)) {
        "مگابایت", "مگابای", "mb" -> 1024L * 1024L
        "گیگابایت", "گیگابای", "گیگابیات", "گبگابایت", "گگابایت", "gb" -> 1024L * 1024L * 1024L
        "کیلوبایت", "kb" -> 1024L
        "ترابایت", "tb" -> 1024L * 1024L * 1024L * 1024L
        else -> return null
    }
    return (value * multiplier).toLong().takeIf { it > 0 }
}

/**
 * Quality number carried by a quality string ("720 زیرنویس" -> "720",
 * "720x265 زیرنویس" -> "720", "4K زیرنویس" -> "2160", "تیزر" -> null).
 * Scans digit runs in order and returns the first known quality; a bare
 * "4K"/"UHD" label with no digits maps to 2160.
 */
internal fun qualityNumberOf(quality: String?): String? {
    if (quality.isNullOrBlank()) return null
    for (run in DIGIT_RUN.findAll(quality)) {
        val number = run.value.toAsciiDigits()
        if (number in KNOWN_QUALITIES) return number
    }
    if (quality.contains("4k", ignoreCase = true) ||
        quality.contains("uhd", ignoreCase = true)
    ) return "2160"
    return null
}

/**
 * Display tokens from a کیفیت list value, for the description section
 * (round 15). The raw provider string is one unspaced run
 * ("108-----720-----480") which a plain Text wraps mid-number, splitting
 * "1080" into "108" + "0" on the next line; rendering each token as its
 * own chip/row avoids that entirely.
 *
 * Round 18 — the tokeniser is now a cleaner, not a splitter: a کیفیت
 * value regularly carries prose around the numbers ("480 دوبله پارسی
 * با وی ال سی نمایش می یابد", "480 و 720 فیلم دارای فرمت ام پی فور
 * هستند ... سی و نه بار برنده جایزه ... 480"), ranges ("BRrip 720p –
 * 1080p"), slash-joined lists ("1080p/720p/480p"), a stray trailing
 * "-720" ("720p BluRay -720") and a leading colon (": BluRay 720p").
 * [extractQualityTokensWithProse] pulls ONLY the quality token
 * (number + whitelisted descriptor words) out of each chunk and hands
 * the leftover prose back, so a pill never holds a sentence and the
 * prose survives as a note instead of being deleted.
 * Tokens with no known quality number are dropped; an empty result
 * means the caller should fall back to the raw value as plain text.
 */
internal fun parseQualityDisplayTokens(text: String?): List<String> {
    if (text.isNullOrBlank()) return emptyList()
    return extractQualityTokensWithProse(text).first.distinct()
}

/**
 * Quality tokens from a کیفیت list value, one per occurrence — unlike
 * [parseQualityDisplayTokens] this keeps duplicates ("720-----720"
 * stays two tokens), because the size matcher pairs each occurrence
 * with its own size (round 17). The returned prose is the non-quality
 * text found in the chunks (null when there is none, or when it is
 * only subtitle vocabulary — "720 زیرنویس" carries no note).
 */
internal fun extractQualityTokensWithProse(
    text: String?
): Pair<List<String>, String?> {
    if (text.isNullOrBlank()) return emptyList<String>() to null
    // Round 42 (P2): the provider's dash is sometimes U+2212 MINUS
    // SIGN ("۷۲۰−−−۱۰۸۰", Seance) — normalise it to ASCII "-" so
    // the dash split below sees the range.
    val normalizedText = text.replace("\u2212", "-")
    val tokens = mutableListOf<String>()
    val proseParts = mutableListOf<String>()
    // Split the list, then split each piece on a single en/em dash
    // (a range: "BRrip 720p – 1080p"); the right side of a range
    // inherits the left side's descriptor ("BRrip 1080p").
    // Round 42 (batch 2): a SINGLE dash between quality numbers
    // is a glue, not a range marker ("BluRay 1080p-720-480",
    // "480-720-1080") — split it too. The lookbehind needs a
    // 3–4-digit number (optionally with "p") so a decimal size
    // range ("1.3-1.6 گیگابایت") never splits, and a letter before
    // the dash ("WEB-DL") never matches; a size range ("450-680")
    // splits harmlessly — both endpoints are unknown qualities
    // and are dropped as numeric-only either way.
    val pieces = normalizedText.split(cachedRegex("""[-–—−]{2,}|,|/| و |(?<=\s)-(?=[0-9۰-۹٠-٩])|(?<=[0-9۰-۹٠-٩]{3,4}p?)-(?=[0-9۰-۹٠-٩])"""))
    var rangeDescriptor: String? = null
    var rangeNumber: String? = null
    for (piece in pieces) {
        val subPieces = piece.split(cachedRegex("""[–—]"""))
        for ((subIndex, raw) in subPieces.withIndex()) {
            var chunk = raw.trim().trim('‌').trimStart(':', '：', '﹕', '∶', ',', '،', ';').trim()
            if (chunk.isEmpty()) continue
            // Round 20: the descriptor is inherited across a dash
            // ONLY for a real range ("BRrip 720p – 1080p" -> the
            // 1080p is also BRrip). "BluRay 720 – 720x265" (Gran
            // Torino) is two qualities at the SAME number joined by
            // a dash, not a range — inheriting "BluRay" onto the
            // x265 token put the BluRay tag on the 426 MB x265
            // track, where it does not belong.
            if (subIndex > 0 && rangeDescriptor != null &&
                chunk.first().let { Character.digit(it, 10) >= 0 } &&
                qualityNumberOf(chunk) != rangeNumber
            ) {
                chunk = "$rangeDescriptor $chunk"
            }
            val (chunkTokens, prose) = qualityTokensFromChunk(chunk)
            if (chunkTokens.isNotEmpty()) {
                tokens += chunkTokens
                val lastToken = chunkTokens.last()
                rangeDescriptor = lastToken
                    .split(cachedRegex("\\s+"))
                    .filter { it.lowercase(Locale.ROOT) in QUALITY_DESCRIPTOR_WORDS }
                    .joinToString(" ")
                    .takeIf { it.isNotBlank() }
                rangeNumber = qualityNumberOf(lastToken)
            } else {
                rangeDescriptor = null
                rangeNumber = null
            }
            if (!prose.isNullOrBlank()) proseParts += prose
        }
    }
    val prose = proseParts.joinToString(" ").trim().takeIf { it.isNotBlank() }
    return tokens to qualityProseForNote(prose)
}

/** Descriptor words that stay in a quality token (everything else in
 * a chunk is prose): release tags, codecs and the Persian "cam"
 * marker. Subtitle/dub words are deliberately NOT here — they belong
 * in the subtitle card, and a chunk that is only those words
 * ("720 زیرنویس") produces no note. */
private val QUALITY_DESCRIPTOR_WORDS = setOf(
    "bluray", "brrip", "full", "hd", "fullhd", "fulldh", "web-dl", "webdl", "webrip", "web-hdtv", "hdrip",
    "x265", "x264", "4k", "uhd", "fhd", "cam", "پرده", "ای"
)

/** One chunk of a کیفیت list -> (quality tokens, leftover prose).
 * A chunk can hold several qualities ("480 720 1080", space-separated
 * with no dash at all): split it at each quality-number word, so it
 * yields three tokens instead of one "480 720 1080" pill; descriptors
 * attach to the number before them ("720 1080 BluRay" -> "720",
 * "1080 BluRay"). */
private fun qualityTokensFromChunk(chunk: String): Pair<List<String>, String?> {
    // "WEB-DL480" (Game of Thrones) is a tag glued to its number;
    // "x265-720" (Fight Club / Matrix) is a codec glued to its
    // number by a dash — split both before tokenising, or the chunk
    // yields no token and its prose becomes a یادداشت.
    // A number glued to its tag ("1080FULLHD", "1080BluRay"):
    // split it, or the whole word becomes prose.
    // Round 20: the tag can also come FIRST ("BluRay720",
    // Clockwork Orange): without the split the chunk yields no
    // token at all, so the 720 pill goes sizeless while the حجم
    // sizes (1.05 + 1.1 GB) have nowhere to attach.
    // Round 42 (P2): the provider writes quality numbers in
    // Persian digits too ("۷۲۰", "۱۰۸۰") — `\d` in a Kotlin regex
    // is ASCII-only, so every `\d` below is spelled out with the
    // Persian/Arabic-Indic ranges, and number words are normalised
    // to ASCII digits in the token (the size matcher keys on ASCII
    // numbers, and a "۷۲۰" pill would never match a "720" size).
    // Round 42 (batch 2): a parenthesised track kind ("(زیرنویس)720",
    // "480(دوبله)") is a kind marker, not prose — strip it before
    // tokenising, or the glued number yields no token at all.
    // Round 42 (batch 2): a dot between a quality number and a tag
    // word ("720p.WEB-DL") is a glue — split it, or "720p.WEB-DL"
    // is one word and matches neither the number nor the tag.
    var cleaned = chunk.replace(cachedRegex("""\((?:زیرنویس|دوبله|گزارش)\)"""), " ")
    cleaned = cleaned.replace(cachedRegex("""([0-9۰-۹٠-٩]{3,4}p?)\.([A-Za-z])"""), "$1 $2")
    cleaned = cleaned.replace(cachedRegex("""(?i)([0-9۰-۹٠-٩]{3,4})(fullhd|fulldh|bluray|brrip|web-?dl|hd)"""), "$1 $2")
    cleaned = cleaned.replace(cachedRegex("""(?i)(bluray|brrip|web-?dl|webrip|hdrip|fullhd|fulldh|dvdrip)([0-9۰-۹٠-٩]{3,4})"""), "$1 $2")
    cleaned = cleaned.replace(cachedRegex("""(?i)(web-?dl)([0-9۰-۹٠-٩]{3,4})"""), "$1 $2")
    cleaned = cleaned.replace(cachedRegex("""(?i)x(265|264)[-–—]([0-9۰-۹٠-٩]{3,4})"""), "x$1 $2")
    cleaned = cleaned.replace(cachedRegex("""(?i)([0-9۰-۹٠-٩]+)x([0-9۰-۹٠-٩]+)"""), "$1 x$2")
    val words = cleaned.split(cachedRegex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList<String>() to null
    val hasQuality = words.any { qualityNumberOf(it) != null } ||
        words.any { it.equals("4k", ignoreCase = true) || it.equals("uhd", ignoreCase = true) }
    // A chunk that is only a number ("750", "80") is an unknown
    // quality number, not prose — it must never become a یادداشت.
    if (!hasQuality) {
        val numericOnly = words.all { it.all { ch -> Character.digit(ch, 10) >= 0 } }
        return emptyList<String>() to if (numericOnly) null else cleaned.trim()
    }
    val groups = mutableListOf<MutableList<String>>()
    var current: MutableList<String>? = null
    for (word in words) {
        if (qualityNumberOf(word) != null && current != null &&
            current.any { qualityNumberOf(it) != null }
        ) {
            groups += current
            current = mutableListOf()
        }
        if (current == null) current = mutableListOf()
        current += word
    }
    if (current != null) groups += current
    val tokens = mutableListOf<String>()
    val proseWords = mutableListOf<String>()
    for (group in groups) {
        val tokenWords = mutableListOf<String>()
        for (word in group) {
            val lower = word.lowercase(Locale.ROOT)
            when {
                // A quality number, alone ("480"), with a "p" ("720p")
                // or with a codec suffix ("720 x265" after the
                // normalisation above); a bare codec marker ("x265"
                // on its own) is a descriptor of the number it follows.
                // Round 42 (P2): Persian digits ("۷۲۰") are quality
                // numbers too — the ASCII `\d` here never matched
                // them, so a Persian-digit کیفیت line yielded no
                // token at all and became a یادداشت.
                // Round 42 (batch 2): the "p" is case-insensitive
                // in this data ("WEB-DL 720P") — a capital P made
                // the word miss the token regex and the whole chunk
                // fell to a note.
                cachedRegex("""^[0-9۰-۹٠-٩]+[pP]?$""").matches(word) &&
                    qualityNumberOf(word) != null -> tokenWords +=
                    word.toAsciiDigits() +
                        if (word.endsWith("p", ignoreCase = true)) "p" else ""
                word == "x265" || word == "x264" -> tokenWords += word
                lower in QUALITY_DESCRIPTOR_WORDS -> tokenWords += word
                lower == "4k" || lower == "uhd" -> tokenWords += word
                else -> proseWords += word
            }
        }
        // The number must survive: a group whose only numbers are
        // years or sizes is prose, not a token.
        val numberWord = tokenWords.firstOrNull { qualityNumberOf(it) != null }
            ?: continue
        // A bare unknown number ("750", probably a 720 typo; "80",
        // probably a 480 typo) is not a quality and must never
        // become a یادداشت — drop numeric-only prose here; real
        // prose words are kept by the caller.
        proseWords.removeAll { word -> word.all { Character.digit(it, 10) >= 0 } }
        // Number first, then the codec marker, then the release tags
        // ("BRrip 720p" -> "720p BRrip", "x265 1080" from a range -> "1080 x265").
        val rest = tokenWords.filter { it != numberWord }
        val codecs = rest.filter { it == "x265" || it == "x264" }
        val tags = rest.filter { it != "x265" && it != "x264" }
        tokens += (listOf(numberWord) + codecs + tags).joinToString(" ").trim()
    }
    val prose = proseWords.joinToString(" ").trim().takeIf { it.isNotBlank() }
    return tokens to prose
}

/** Prose from a کیفیت chunk, for the note card: null when there is
 * nothing to say (the chunk was only subtitle vocabulary, e.g.
 * "720 زیرنویس"). Otherwise the original prose, subtitle words
 * included ("دوبله پارسی با وی ال سی نمایش می یابد" still reads as
 * a sentence about the dubbed track). */
private fun qualityProseForNote(prose: String?): String? {
    if (prose.isNullOrBlank()) return null
    // Bare numbers ("750", "80") and quality fragments ("x265",
    // "x265-720", "WEB-DL480", "FULLHD") are not notes: the first
    // are unknown quality numbers, the rest belong to a quality
    // token (or were already tokenised). Only real prose survives.
    // Round 42 (P4): a size fragment ("535 مگابایت", "1.3گیگابایت")
    // left in کیفیت prose is not a note either — the size belongs
    // to the حجم matcher, and a bare unit word ("مگابایت") alone
    // says nothing. A word ending in a colon is a label fragment
    // ("دوبله:", "کیفیت:"), not prose.
    val kept = prose.split(cachedRegex("\\s+")).filter { word ->
        val clean = word.trimEnd(':', '：', '﹕', '∶')
        clean !in SUBTITLE_VOCABULARY && clean != "کیفیت" &&
            !clean.all { Character.digit(it, 10) >= 0 } &&
            clean.lowercase(Locale.ROOT) !in QUALITY_DESCRIPTOR_WORDS &&
            // Round 42 (batch 2): a bare "web" ("/WEB/480P/720P")
            // is the first half of a release tag, not prose — the
            // tag itself ("WEB-DL", "WEB-HDTV") is a descriptor
            // word and never reaches here.
            clean.lowercase(Locale.ROOT) != "web" &&
            clean != "x265" && clean != "x264" &&
            clean.lowercase(Locale.ROOT) !in SIZE_UNIT_WORDS &&
            !SIZE_NUMBER_WITH_UNIT_REGEX.matches(clean)
    }
    return if (kept.isEmpty()) null else kept.joinToString(" ").trim()
}

/** Bare unit words, for the note filter above. */
private val SIZE_UNIT_WORDS = setOf(
    "مگابایت", "گیگابایت", "کیلوبایت", "ترابایت", "مگابای", "گیگابای",
    "گیگابیات", "گبگابایت", "گگابایت", "mb", "gb", "kb", "tb"
)
/** A size glued to its unit ("1.3گیگابایت", "535مگابایت"). */
private val SIZE_NUMBER_WITH_UNIT_REGEX = cachedRegex(
    """^[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:مگابایت|گیگابایت|کیلوبایت|ترابایت|مگابای|گیگابای|MB|GB|KB|TB)$""",
    RegexOption.IGNORE_CASE
)

/** Words that carry no information on their own in a note. */
private val SUBTITLE_VOCABULARY = setOf(
    "زیرنویس", "دوبله", "پارسی", "فارسی", "چسبیده"
)

/**
 * Display tokens from a کیفیت list value, one per occurrence — unlike
 * [parseQualityDisplayTokens] this keeps duplicates ("720-----720"
 * stays two tokens), because the size matcher pairs each occurrence
 * with its own size (round 17).
 */
private fun qualityTokensWithVariants(text: String): List<String> {
    return extractQualityTokensWithProse(text).first
}

/**
 * Variant order inside one quality number (round 17): an x265 encode
 * is smaller than the plain encode at the same resolution, and a
 * FULL HD / BluRay (remux-grade) encode is larger — so within equal
 * numbers the smaller size goes to the x265 token, the larger to the
 * plain / FULL HD one. A bare number (or "4K"/"UHD") is the plain
 * encode.
 */
internal fun qualityVariantRank(token: String): Int {
    val compact = token.replace(" ", "").lowercase(Locale.ROOT)
    return when {
        "x265" in compact -> 0
        compact == "4k" || compact == "uhd" -> 1
        cachedRegex("""^\d+p?$""").matches(compact) -> 1
        else -> 2
    }
}

/**
 * Canonical form of a quality token for matching a source's quality
 * string against a description token: "720x265 زیرنویس" and
 * "720 x265" both become "720X265"; "1080 FULLHD زیرنویس" and
 * "1080 FULL HD" both become "1080FULLHD".
 */
internal fun normalizeQualityToken(text: String): String {
    return text
        // A server-track suffix names the host, not the encode:
        // «720 (سرور سریع)» is the description's plain 720 size,
        // exactly as «720 زیرنویس» is. Without this the token
        // never matched and the fast-server link alone showed
        // no size (its exact size is probed regardless — see
        // shouldProbeExactSize — this keeps the description
        // size as the immediate fallback).
        .replace(cachedRegex("""\(\s*سرور[^)]*\)"""), "")
        .replace(cachedRegex("""(?i)\(\s*server[^)]*\)"""), "")
        .replace(cachedRegex("""سرور\s*(?:سریع|دوم|اول)?"""), "")
        .replace(cachedRegex("(?i)زیرنویس|دوبله"), "")
        .replace(" ", "")
        .uppercase(Locale.ROOT)
}

/**
 * Sizes from a single-line movie حجم value ("751 مگابایت + 1.3 گیگابایت"),
 * or null when nothing can be parsed. A bare integer segment reads as
 * megabytes (see the file doc); a bare decimal without a unit is
 * ambiguous and stops the parse. Lenient on purpose (round 18): a
 * prose tail after the sizes ("… هر دو کیفیت فیلم دارای فرمت ام پی فور
 * می باشند") stops the parse instead of discarding the sizes before
 * it; a bare unit word after bare numbers ("64 + 178 + 284 + مگابایت")
 * is the unit for those numbers and is skipped; a two-number dash
 * run with one unit ("328----458 مگابایت") is a size RANGE, not two
 * sizes. A zero-width non-joiner at a segment edge ("‌ 969 مگابایت")
 * is stripped — trim() does not remove it.
 */
private fun parseVolumeSegments(text: String): List<QualitySize>? {
    val sizes = mutableListOf<QualitySize>()
    fun stop(): List<QualitySize>? = sizes.ifEmpty { null }
    // Round 20: a size at the START of a segment, with prose after
    // it ("2.48 گیگابایت است", Road Runner; "24 مگابایت تا 900
    // مگابایت بستگی به حجم و زمان قسمت ها دارد", Mr Bean): the
    // leading size/range is real data — take it and stop that
    // segment instead of discarding the whole حجم line.
    val leadingTaRange = cachedRegex(
        """^($SIZE_NUMBER)\s*تا\s*($SIZE_NUMBER)\s*($SIZE_UNIT)""", RegexOption.IGNORE_CASE
    )
    val leadingRange = cachedRegex(
        """^($SIZE_NUMBER)\s*[-–—−]{2,}\s*($SIZE_NUMBER)\s*($SIZE_UNIT)""",
        RegexOption.IGNORE_CASE
    )
    val leadingSize = cachedRegex(
        """^($SIZE_NUMBER)\s*($SIZE_UNIT)""", RegexOption.IGNORE_CASE
    )
    for (rawPart in text.split(cachedRegex("""[+،/]"""))) {
        val part = rawPart.replace("‌", "").trim()
        if (part.isEmpty()) continue
        val taRange = VOLUME_TA_RANGE.matchEntire(part)
            ?: leadingTaRange.find(part)?.takeIf { it.range.first == 0 }
        if (taRange != null) {
            val lo = parseSizeBytes(taRange.groupValues[1], taRange.groupValues[3])
                ?: return stop()
            val hi = parseSizeBytes(taRange.groupValues[2], taRange.groupValues[3])
                ?: return stop()
            sizes += if (hi > lo) QualitySize(lo, hi) else QualitySize(lo)
            continue
        }
        val range = VOLUME_RANGE.matchEntire(part)
            ?: leadingRange.find(part)?.takeIf { it.range.first == 0 }
        if (range != null) {
            val lo = parseSizeBytes(range.groupValues[1], range.groupValues[3])
                ?: return stop()
            val hi = parseSizeBytes(range.groupValues[2], range.groupValues[3])
                ?: return stop()
            sizes += if (hi > lo) QualitySize(lo, hi) else QualitySize(lo)
            continue
        }
        for (raw in part.split(cachedRegex("""[-–—−]"""))) {
            val segment = raw.replace("‌", "").trim()
            if (segment.isEmpty()) continue
            val sized = VOLUME_SEGMENT_SIZE.matchEntire(segment)
                ?: leadingSize.find(segment)?.takeIf { it.range.first == 0 }
            if (sized != null) {
                val bytes = parseSizeBytes(sized.groupValues[1], sized.groupValues[2])
                    ?: return stop()
                sizes += QualitySize(bytes)
                continue
            }
            if (segment.all { Character.digit(it, 10) >= 0 }) {
                val megabytes = segment.toAsciiDigits().toLongOrNull()
                    ?.takeIf { it > 0 } ?: return stop()
                sizes += QualitySize(megabytes * 1024L * 1024L)
                continue
            }
            if (sizes.isNotEmpty() && SIZE_UNIT_ONLY.matches(segment)) continue
            return stop()
        }
    }
    return sizes.ifEmpty { null }
}

/** Pairs matched from a description, plus the sizes no token claimed
 * (round 18): round 41 routes those to the حجم card instead of
 * folding them into the quality card — a bare size must never stand
 * as a pill there as if it were a quality. */
internal data class QualitySizesResult(
    val pairs: List<QualitySizePair>,
    val unmatchedSizes: List<QualitySize>,
    /** A single size range with no per-quality split ("119 تا 285
     * مگابایت", House MD): shown on the quality card as a range,
     * never as a separate حجم card or a "سایر اندازه‌ها" line. */
    val sharedRange: QualitySize? = null,
    /** Count-mismatch leftovers (round 19): the tokens and sizes
     * that could not be zipped, so [withDescriptionSizes] can try
     * the source-restricted recovery (tokens the item's sources
     * actually carry) instead of leaving every pill sizeless. */
    val mismatchTokens: List<String> = emptyList(),
    val mismatchSizes: List<QualitySize> = emptyList()
)

/**
 * Quality -> size pairs parsed from an item description, or empty when
 * nothing can be matched confidently (round 17 — replaces the old
 * number-keyed map, which could not hold two sizes for one quality
 * number). Tries the explicit per-quality block first (series
 * format), then the single-line movie format.
 *
 * Round 18: counts need not match any more. Tokens come from ALL
 * کیفیت lines (a prose کیفیت line used to break the whole item),
 * cleaned by [extractQualityTokensWithProse] so prose never breaks a
 * token, and sorted by (quality number, variant rank, listed order)
 * against the sizes sorted ascending — the provider's حجم order is
 * not the کیفیت order (Wildwood's raw sizes are 563 MB, 1.5 GB,
 * 1.1 GB, 2.3 GB, 7.9 GB), so positional mapping on the raw lists
 * would invert the files. Leftover sizes are returned as
 * [QualitySizesResult.unmatchedSizes] instead of discarding the
 * whole match; round 41 routes them to the حجم card (a bare size
 * must never stand as a pill in the کیفیت card as if it were a
 * quality). The only honest caveat is that the sorted zip is a
 * physical prior — a 919 MB file really is the 720 dubbed track for
 * Citizen Kane, which the sorted zip would put on 480 — reported as
 * a limit, not a fix.
 */
/**
 * Round 65 (item 4) — memoised [parseDescriptionQualitySizes],
 * same reason as the description-section cache: the details
 * screen ran this parse inside its first composition on every
 * open. Pure function of the description text; bounded,
 * access-ordered. Prewarmed with the section parse on card tap
 * (see prewarmDescriptionParse).
 */
private val qualitySizesCache =
    object : LinkedHashMap<String, QualitySizesResult>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, QualitySizesResult>?
        ): Boolean = size > 24
    }

internal fun parseDescriptionQualitySizesCached(
    description: String?
): QualitySizesResult {
    if (description.isNullOrBlank()) return QualitySizesResult(emptyList(), emptyList())
    synchronized(qualitySizesCache) {
        qualitySizesCache[description]?.let { return it }
    }
    val parsed = parseDescriptionQualitySizes(description)
    synchronized(qualitySizesCache) {
        qualitySizesCache[description] = parsed
    }
    return parsed
}

internal fun parseDescriptionQualitySizes(
    description: String?
): QualitySizesResult {
    if (description.isNullOrBlank()) return QualitySizesResult(emptyList(), emptyList())
    // Round 42 (P2): normalise U+2212 MINUS SIGN to ASCII "-" so
    // the dash splits and the range regexes below see the provider's
    // "۷۲۰−−−۱۰۸۰" shapes.
    val lines = description.replace("\u2212", "-").lines()
    val volumeIndex = lines.indexOfFirst { it.trimStart().startsWith("حجم") }
    if (volumeIndex < 0) return QualitySizesResult(emptyList(), emptyList())

    // Series format: explicit "کیفیت N (size)" pairs in the حجم block
    // (which runs to the خلاصه/وضعیت section, or the end).
    var block = lines.subList(volumeIndex, lines.size).joinToString("\n")
    cachedRegex("""\n\s*(خلاصه|وضعیت)""").find(block)?.let {
        block = block.substring(0, it.range.first)
    }
    val explicit = linkedMapOf<String, QualitySize>()
    for (match in EXPLICIT_SIZE.findAll(block)) {
        val quality = match.groupValues[1].toAsciiDigits()
            .takeIf { it in KNOWN_QUALITIES } ?: continue
        val token = if (match.groupValues[2].isNotBlank()) "$quality x265" else quality
        val unitLo = match.groupValues[4].ifEmpty { match.groupValues[7] }
        var lo = parseSizeBytes(match.groupValues[3], unitLo) ?: continue
        val hi = match.groupValues[5].takeIf { it.isNotEmpty() }?.let {
            parseSizeBytes(it, match.groupValues[6].ifEmpty { match.groupValues[7] })
        }
        // Mixed-unit range ("کیفیت 1080 (987 ---- 1.3 گیگابایت)",
        // When They See Us): the lower bound read with the trailing
        // unit (987 GB) exceeds the upper bound (1.3 GB) — re-read
        // the lower bound as MB; if it still exceeds, drop the pair
        // rather than ever showing a 987 GB file.
        // Round 20: a same-unit DECREASING range ("کیفیت 720
        // ( 364-----353 مگابایت )") is a provider ordering slip, not
        // a mixed-unit error — bracket it (353–364 MB) instead of
        // dropping the pair and leaving a separate حجم card.
        val size = when {
            hi == null -> QualitySize(lo)
            hi > lo -> QualitySize(lo, hi)
            else -> {
                val loAsMb = parseSizeBytes(match.groupValues[3], "مگابایت")
                if (loAsMb != null && loAsMb < hi) QualitySize(loAsMb, hi)
                else QualitySize(hi, lo)
            }
        } ?: continue
        if (!explicit.containsKey(token)) explicit[token] = size
    }
    // Round 20: a per-episode range with a second size after a comma
    // ("کیفیت 720 ( 71----107 مگابایت , قسمت پانزدهم 207 مگابایت )"):
    // EXPLICIT_SIZE stops at the comma, so the whole paren never
    // matches and the item falls through to a separate حجم card.
    // Take every size inside such a paren and bracket them as one
    // per-episode range for that quality. Parens EXPLICIT_SIZE
    // already claimed (same token) are skipped.
    run {
        val lenientParen = cachedRegex(
            """(?:کیفیت\s*)?([0-9۰-۹٠-٩]+)(\s*x\s*265)?(?:\s+[^\s()]+){0,4}?\s*\(\s*([^)]*)\)""",
            RegexOption.IGNORE_CASE
        )
        for (match in lenientParen.findAll(block)) {
            val quality = match.groupValues[1].toAsciiDigits()
                .takeIf { it in KNOWN_QUALITIES } ?: continue
            val token = if (match.groupValues[2].isNotBlank()) "$quality x265" else quality
            if (token in explicit) continue
            val inner = match.groupValues[3]
            if (',' !in inner) continue
            val innerSizes = cachedRegex(
                """($SIZE_NUMBER)\s*($SIZE_UNIT)?""", RegexOption.IGNORE_CASE
            ).findAll(inner).mapNotNull { sizeMatch ->
                val unit = sizeMatch.groupValues[2].ifEmpty {
                    cachedRegex("""($SIZE_UNIT)""", RegexOption.IGNORE_CASE)
                        .find(inner)?.groupValues?.get(1).orEmpty()
                }
                if (unit.isEmpty()) null
                else parseSizeBytes(sizeMatch.groupValues[1], unit)
            }.toList()
            if (innerSizes.size < 2) continue
            val lo = innerSizes.min()
            val hi = innerSizes.max()
            explicit[token] = if (hi > lo) QualitySize(lo, hi) else QualitySize(lo)
        }
    }
    // Round 42 (P4): a per-quality حجم line with a colon and a size
    // range ("حجم کیفیت 720 دوبله: 535 مگابایت--1.6 گیگابایت")
    // names its quality — the range belongs to that quality only,
    // never zipped onto the other qualities (the movie-format zip
    // below would put 535 MB on 720 and 1.6 GB on 1080, inventing
    // an attribution for 1080). Parens already claimed (same
    // token) are skipped, as above.
    run {
        val colonRange = cachedRegex(
            """(?:کیفیت\s*)?([0-9۰-۹٠-٩]+)(?:\s+[^\s:()]+){0,3}?\s*:\s*($SIZE_NUMBER)\s*($SIZE_UNIT)?\s*[-–—−]{2,}\s*($SIZE_NUMBER)\s*($SIZE_UNIT)""",
            RegexOption.IGNORE_CASE
        )
        for (match in colonRange.findAll(block)) {
            val quality = match.groupValues[1].toAsciiDigits()
                .takeIf { it in KNOWN_QUALITIES } ?: continue
            if (quality in explicit) continue
            val unitHi = match.groupValues[5]
            val unitLo = match.groupValues[3].ifEmpty { unitHi }
            val lo = parseSizeBytes(match.groupValues[2], unitLo) ?: continue
            val hi = parseSizeBytes(match.groupValues[4], unitHi) ?: continue
            explicit[quality] = if (hi > lo) QualitySize(lo, hi) else QualitySize(lo)
        }
    }
    if (explicit.isNotEmpty()) {
        val pairs = explicit.entries
            .sortedWith(
                compareBy(
                    { qualityNumberOf(it.key)?.toIntOrNull() ?: Int.MAX_VALUE },
                    { qualityVariantRank(it.key) }
                )
            )
            .map { (token, size) -> QualitySizePair(token, size) }
        return QualitySizesResult(pairs, emptyList())
    }

    // Movie format: every کیفیت line's tokens (cleaned, deduped by
    // normalised token) against the single-line حجم sizes.
    // Whitespace is trimmed BEFORE the colon is stripped: the provider
    // writes "حجم :  …" and "کیفیت :  …" (space before the colon), and
    // trimStart(':') on " : …" strips nothing.
    // Round 20: a کیفیت list can also hide inside another line
    // ("تاریخ انتشار: ۲۰۱۲ کیفیت ویدیو: WEB-DL ۴۸۰---۷۲۰", Attack
    // on Titan) — "کیفیت ویدئو" and "کیفیت ویدیو" are labels now,
    // so take the text after either of them too.
    val qualityText = lines.filter {
        it.trimStart().startsWith("کیفیت") &&
            "کیفیت ویدئو" !in it && "کیفیت ویدیو" !in it
    }
        .joinToString(" ----- ") {
            it.trimStart().removePrefix("کیفیت").trim().trimStart(':', '：', '﹕', '∶').trim()
        } + lines.filter { "کیفیت ویدئو" in it || "کیفیت ویدیو" in it }
        .joinToString(" ----- ") { line ->
            val after = line.substringAfter("کیفیت ویدئو", line.substringAfter("کیفیت ویدیو", ""))
            after.trim().trimStart(':', '：', '﹕', '∶').trim()
        }
    val tokens = extractQualityTokensWithProse(qualityText).first
        .distinctBy { normalizeQualityToken(it) }
    var volumeText = lines[volumeIndex].substringAfter("حجم")
        .trim().trimStart(':', '：', '﹕', '∶').trim()
    // Round 42 (P4): a per-quality حجم line ("حجم کیفیت 720 دوبله:
    // 535 مگابایت--1.6 گیگابایت", "حجم هر قسمت دوبله: 400--550
    // مگابایت", "حجم فایل: 898 + 480 + 980 مگابایت / 1.75 گیگابایت"):
    // the text before the colon is a quality/kind marker, not a
    // size — drop it when it holds no size of its own, so the sizes
    // after the colon parse. A head that already holds a size is
    // left alone.
    val colonIdx = volumeText.indexOf(':')
    if (colonIdx > 0) {
        val head = volumeText.substring(0, colonIdx)
        val headHasSize = cachedRegex(
            """($SIZE_NUMBER)\s*($SIZE_UNIT)""", RegexOption.IGNORE_CASE
        ).containsMatchIn(head)
        if (!headHasSize) volumeText = volumeText.substring(colonIdx + 1).trim()
    }
    val sizes = parseVolumeSegments(volumeText)
        ?: return QualitySizesResult(emptyList(), emptyList())
    if (sizes.isEmpty()) {
        return QualitySizesResult(emptyList(), emptyList())
    }
    if (tokens.isEmpty()) {
        // Round 20: sizes with no کیفیت list at all (a series حجم
        // line, or a کیفیت line the tokeniser could not read) are
        // still real sizes — round 41 routes them to the حجم card
        // (the provider never said which quality they are, so no
        // pill may claim them). They ride along as unmatchedSizes
        // for that routing decision.
        return QualitySizesResult(emptyList(), unmatchedSizes = sizes)
    }
    // A single range with several qualities ("119 تا 285
    // مگابایت", House MD) is one range for the whole item, not one
    // pill's size: it rides on the quality card as a range.
    if (sizes.size == 1 && sizes[0].maxBytes != null && tokens.size > 1) {
        return QualitySizesResult(emptyList(), emptyList(), sharedRange = sizes[0])
    }
    // Round 20: every size belongs to ONE quality number (Cinema
    // Paradiso: 3 sizes, all 720 — sub/dub/sub tracks). Zipping
    // them onto several numbers would invent an attribution; attach
    // all of them to that one pill as a range instead of dropping
    // them and leaving the pills sizeless.
    val tokenNumbers = tokens.mapNotNull { qualityNumberOf(it) }.toSet()
    if (tokenNumbers.size == 1 && sizes.size != tokens.size) {
        val lo = sizes.minOf { it.bytes }
        val hi = sizes.maxOf { it.maxBytes ?: it.bytes }
        val orderedToken = tokens.withIndex().sortedWith(
            compareBy(
                { qualityVariantRank(it.value) },
                { it.index }
            )
        ).first().value
        return QualitySizesResult(
            listOf(QualitySizePair(orderedToken, QualitySize(lo, if (hi > lo) hi else null))),
            emptyList()
        )
    }
    // Count mismatch (Rope: 4 sizes for 2 qualities — dub + sub
    // tracks; Dial M, Butch Cassidy): the sorted zip would put a
    // dubbed track's size on the wrong pill and leave the rest as
    // "سایر اندازه‌ها". Do NOT zip — the per-source embedded sizes
    // disambiguate dub vs sub in the card, and a pill with no
    // supported size shows no size. Round 41: the sizes ride along
    // as unmatchedSizes so the section routes them to the حجم card
    // (never as bare-size pills in the کیفیت card) — and the
    // tokens/sizes ride along for the source-restricted recovery
    // in [withDescriptionSizes].
    if (tokens.size != sizes.size) {
        return QualitySizesResult(
            emptyList(), unmatchedSizes = sizes,
            mismatchTokens = tokens, mismatchSizes = sizes
        )
    }
    val orderedTokens = tokens.withIndex().sortedWith(
        compareBy(
            { qualityNumberOf(it.value)?.toIntOrNull() ?: Int.MAX_VALUE },
            { qualityVariantRank(it.value) },
            { it.index }
        )
    )
    val sortedSizes = sizes.sortedBy { it.bytes }
    val pairs = orderedTokens.zip(sortedSizes).map { (indexed, size) ->
        QualitySizePair(indexed.value, size)
    }
    return QualitySizesResult(pairs, emptyList())
}

internal fun parseDescriptionQualitySizePairs(
    description: String?
): List<QualitySizePair> = parseDescriptionQualitySizes(description).pairs

/**
 * Sizes the provider embeds in a source's own quality string — at
 * the head ("949 MB دوبله 720X265", "1.3 GB دوبله 720") or inside a
 * "حجم:" fragment ("00MB دانلود 480 زیرنویس عادی حجم: 586 مگابایت
 * 720p", Goodfellas/Dial M/Butch Cassidy). For items whose
 * description carries no حجم line at all (Logan), this is the only
 * place the sizes exist. A zero size ("00MB …") is the provider's
 * placeholder for "no file yet" and is stripped, never displayed
 * as "0 B". Returns (size, quality-without-the-size).
 */
internal fun parseEmbeddedSourceSize(quality: String?): Pair<QualitySize, String>? {
    val text = quality ?: return null
    EMBEDDED_SIZE_PREFIX.find(text)?.let { match ->
        val bytes = parseSizeBytes(match.groupValues[1], match.groupValues[2])
            ?.takeIf { it > 0 } ?: return null
        val rest = text.substring(match.range.last + 1).trim()
        if (rest.isEmpty()) return null
        return QualitySize(bytes) to rest
    }
    val hajm = cachedRegex(
        """حجم\s*[:：]\s*($SIZE_NUMBER)\s*($SIZE_UNIT)""", RegexOption.IGNORE_CASE
    ).find(text) ?: return null
    val bytes = parseSizeBytes(hajm.groupValues[1], hajm.groupValues[2])
        ?.takeIf { it > 0 } ?: return null
    val rest = (text.substring(0, hajm.range.first) + " " +
        text.substring(hajm.range.last + 1)).replace(cachedRegex("\\s+"), " ").trim()
    if (rest.isEmpty()) return null
    return QualitySize(bytes) to rest
}

private val EMBEDDED_SIZE_PREFIX =
    cachedRegex("""^\s*([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?)\s*(MB|GB|KB|TB)\b""", RegexOption.IGNORE_CASE)

private val ZERO_SIZE_PREFIX =
    cachedRegex("""^\s*0+\s*(?:MB|GB|KB|TB)\b""", RegexOption.IGNORE_CASE)

/** One source with any embedded size attached (and the "00MB"
 * placeholder stripped from its quality string, so the grouping keys
 * stay distinct per real quality). */
private fun Source.withEmbeddedSize(): Source {
    var qualityText = quality
    qualityText = ZERO_SIZE_PREFIX.replace(qualityText, "").trim()
    if (size != null) {
        return if (qualityText == quality) this else copy(quality = qualityText)
    }
    val parsed = parseEmbeddedSourceSize(qualityText)
        ?: return if (qualityText == quality) this else copy(quality = qualityText)
    return copy(
        size = parsed.first.bytes,
        sizeMax = parsed.first.maxBytes,
        quality = parsed.second
    )
}

internal fun List<Source>.withEmbeddedSourceSizes(): List<Source> =
    map { it.withEmbeddedSize() }

/**
 * Fallback (token, size) pairs from the sources themselves, for the
 * quality card when the description matched nothing for a token
 * (Logan: no حجم line, sizes only in the source quality strings).
 * An embedded "949 MB …" prefix is used first; otherwise the size
 * already attached to the source (by the description matcher or by
 * an earlier [withEmbeddedSourceSizes] pass) with the token read off
 * the cleaned quality. Deduped by normalised token. Teaser
 * sources never contribute: a teaser's embedded size («45 MB
 * تیزر 720») must not size the film's own 720 chip, nor create
 * a chip for a quality only the teaser has — the same rule
 * [exactProbedQualitySizePairs] already applied.
 */
internal fun List<Source>.embeddedQualitySizePairs(): List<QualitySizePair> {
    // One entry per (token, size): two tracks at the same quality
    // with different sizes (Rocky IV: 738 MB dubbed vs 654 MB
    // subtitled, both 720) must NOT collapse to the first size —
    // the card sees two compatible fallbacks and shows no size on
    // the pill instead of one track's size for both.
    val seen = linkedMapOf<String, QualitySizePair>()
    for (source in this) {
        if (isTrailerQuality(source.quality)) continue
        // Round 20: strip the provider's zero-size placeholder
        // ("00MB …") BEFORE parsing — the old code passed the raw
        // string to parseEmbeddedSourceSize, whose leading-size
        // branch matched "00MB", read 0 bytes and returned null
        // without ever reaching the real "حجم: 845 مگابایت"
        // fragment (Dial M: the 720-dub source's 845 MB was lost,
        // so the 720 pill stayed sizeless).
        val cleanedQuality = ZERO_SIZE_PREFIX.replace(source.quality, "").trim()
        val parsed = parseEmbeddedSourceSize(cleanedQuality)
        val token = extractQualityTokensWithProse(parsed?.second ?: source.quality)
            .first.firstOrNull() ?: continue
        // Keep the range: a source sized by the description
        // matcher may carry a maxBytes ("450–500 MB", Pride and
        // Prejudice) — the old code kept only the lower bound.
        val size = parsed?.first
            ?: source.size?.let { QualitySize(it, source.sizeMax) }
            ?: continue
        val seenKey = "${normalizeQualityToken(token)}|${size.bytes}"
        if (!seen.containsKey(seenKey)) {
            seen[seenKey] = QualitySizePair(token, size)
        }
    }
    return seen.values.toList()
}

/**
 * Exact probed sizes already known for these sources (the
 * details screen passes SourceSizeProbe's cached peek — no
 * new probe is started for the quality chips), as
 * (token, size) pairs for the chips. A probed size is the
 * file's real byte count, so it outranks the description's
 * stated size for the same quality (see
 * descriptionQualityPills). Teaser sources never contribute:
 * a teaser token could otherwise size the film's own
 * quality chip. One entry per (token, size), like
 * [embeddedQualitySizePairs] — dubbed/subtitled tracks at
 * one quality with different exact sizes both survive and
 * the chip brackets them as a range, never one track's
 * size standing for both. Movie sources only by design:
 * a series chip states the per-episode size, and one
 * episode's exact bytes must not stand for every episode.
 */
internal fun List<Source>.exactProbedQualitySizePairs(
    exactSizeForUrl: (String) -> Long?
): List<QualitySizePair> {
    val seen = linkedMapOf<String, QualitySizePair>()
    for (source in this) {
        if (isTrailerQuality(source.quality)) continue
        val bytes = exactSizeForUrl(source.url)
            ?.takeIf { it > 0 } ?: continue
        val cleanedQuality = ZERO_SIZE_PREFIX
            .replace(source.quality, "").trim()
        val parsed = parseEmbeddedSourceSize(cleanedQuality)
        val token = extractQualityTokensWithProse(
            parsed?.second ?: source.quality
        ).first.firstOrNull() ?: continue
        val seenKey = "${normalizeQualityToken(token)}|$bytes"
        if (!seen.containsKey(seenKey)) {
            seen[seenKey] = QualitySizePair(token, QualitySize(bytes))
        }
    }
    return seen.values.toList()
}

/**
 * The size for one source quality string from matched pairs: exact
 * token match first ("720x265 زیرنویس" -> the "720 x265" pair), then
 * the quality number when it is unambiguous in the pairs. Returns
 * null when the quality has no confidently matched size.
 */
internal fun List<QualitySizePair>.findSizeForQuality(
    quality: String?
): QualitySize? {
    if (quality.isNullOrBlank()) return null
    val normalized = normalizeQualityToken(quality)
    firstOrNull { normalizeQualityToken(it.token) == normalized }
        ?.let { return it.size }
    val number = qualityNumberOf(quality) ?: return null
    val byNumber = filter { qualityNumberOf(it.token) == number }
    return if (byNumber.size == 1) byNumber[0].size else null
}

/**
 * Movie/search/country-poster sources with description-derived sizes
 * attached, matched by each source's own quality token (round 17: a
 * "720x265 زیرنویس" source gets the 720 x265 size, a plain "720
 * زیرنویس" source the plain 720 size). An API-provided size (round
 * 12, [Source.size]) is never overwritten; sources whose quality has
 * no confidently matched size keep whatever they had.
 */
internal fun List<Source>.withDescriptionSizes(description: String?): List<Source> {
    // Embedded sizes first: a source's own size ("674 MB دوبله
    // 720", Rope) must never be shadowed by a description-mapped
    // size (the old order mapped first, so the 397 MB of a 480
    // track landed on both 720 sources). Mapping only fills
    // sources that have no size of their own.
    val embedded = withEmbeddedSourceSizes()
    val result = parseDescriptionQualitySizes(description)
    var pairs = result.pairs
    if (pairs.isEmpty() && result.mismatchTokens.isNotEmpty() &&
        result.mismatchSizes.isNotEmpty()
    ) {
        // Source-restricted recovery: the کیفیت list may name a
        // quality the item has no source for ("Im Beginning To See
        // the Light": tokens 720/1080/480, sizes 990 MB + 2.03 GB,
        // sources only 720 + 1080) — restrict the tokens to the
        // qualities the sources actually carry, and zip only when
        // the counts then agree. The sizes are still sorted
        // ascending against the qualities sorted ascending, the
        // same physical prior as the equal-count path.
        val sourceNumbers = embedded.mapNotNull { qualityNumberOf(it.quality) }.toSet()
        val restricted = result.mismatchTokens
            .filter { qualityNumberOf(it) in sourceNumbers }
            .distinctBy { normalizeQualityToken(it) }
        if (restricted.size == result.mismatchSizes.size) {
            val ordered = restricted.withIndex().sortedWith(
                compareBy(
                    { qualityNumberOf(it.value)?.toIntOrNull() ?: Int.MAX_VALUE },
                    { qualityVariantRank(it.value) },
                    { it.index }
                )
            )
            val sortedSizes = result.mismatchSizes.sortedBy { it.bytes }
            pairs = ordered.zip(sortedSizes).map { (indexed, size) ->
                QualitySizePair(indexed.value, size)
            }
        }
    }
    if (pairs.isEmpty()) return embedded
    return embedded.map { source -> source.withMappedSize(pairs) }
}

/**
 * Series seasons with description-derived sizes attached to every
 * episode source. Episode sources usually carry bare quality numbers
 * ("480"/"720"/"1080"); when they do not (single-track seasons such as
 * "فصل اول 720 زیرنویس", whose sources have no quality), the quality
 * named in the season title is used instead.
 */
internal fun List<Season>.withSeriesDescriptionSizes(description: String?): List<Season> {
    val pairs = parseDescriptionQualitySizePairs(description)
    if (pairs.isEmpty()) return map { season ->
        season.copy(episodes = season.episodes.map { episode ->
            episode.copy(sources = episode.sources.withEmbeddedSourceSizes())
        })
    }
    return map { season ->
        val seasonQuality = qualityNumberOf(season.title)
        season.copy(episodes = season.episodes.map { episode ->
            episode.copy(sources = episode.sources.map { source ->
                // The source's own quality first; when it has none
                // (single-track seasons such as "فصل اول 720 زیرنویس"),
                // the quality named in the season title, when it is
                // unambiguous in the pairs.
                val mapped = pairs.findSizeForQuality(source.quality)
                    ?: seasonQuality?.let { number ->
                        pairs.filter { qualityNumberOf(it.token) == number }
                            .takeIf { it.size == 1 }?.firstOrNull()?.size
                    }
                // (Round 19: a fallback pair keeps its maxBytes —
                // the old embeddedQualitySizePairs collapsed a range
                // to its lower bound, so Pride and Prejudice's
                // 720x265 pill showed 450 MB instead of 450–500 MB.)
                when {
                    mapped == null -> source.withEmbeddedSize()
                    source.size != null -> source.withEmbeddedSize()
                    // Round 122: this is the description's one
                    // per-quality size/range, copied to every
                    // episode — approximate for THIS episode,
                    // however exact it looks. It stays visible
                    // as the fallback (never removed); the UI
                    // labels it approximate and replaces it
                    // with the probed exact size when that
                    // lands (SourceSizeProbe).
                    else -> source.copy(
                        size = mapped.bytes, sizeMax = mapped.maxBytes,
                        sizeIsApproximate = true
                    ).withEmbeddedSize()
                }
            })
        })
    }
}

private fun Source.withMappedSize(pairs: List<QualitySizePair>): Source {
    val mapped = pairs.findSizeForQuality(quality) ?: return this
    if (size != null) return this
    return copy(size = mapped.bytes, sizeMax = mapped.maxBytes)
}

/** Container extensions the provider actually serves. */
private val KNOWN_CONTAINER_FORMATS = setOf("mkv", "mp4", "avi", "mov", "webm", "m4v", "ts")

/**
 * Container format(s) from source URLs (round 16): the provider's
 * descriptions usually carry a "فرمت:" line, but ~7% of older items
 * (17/240 sampled 2026-12-07, e.g. "به روزرسانی(نصب کنار نسخه قبلی)",
 * "Aasha", "The Living Tree") have no فرمت line at all — their file
 * URLs still end in .mkv / .mp4 (269 .mkv, 123 .mp4 in the same
 * sample), so the format is derived from the distinct URL extensions
 * instead of leaving the card out. Returns null when no known
 * container extension is found; multiple formats join with ", ".
 */
internal fun formatFromSources(sources: List<Source>): String? {
    val formats = linkedSetOf<String>()
    for (source in sources) {
        val extension = cachedRegex("""\.([a-zA-Z0-9]{2,4})(?:[?#]|$)""")
            .find(source.url)?.groupValues?.getOrNull(1)?.lowercase() ?: continue
        if (extension in KNOWN_CONTAINER_FORMATS) formats += extension
    }
    return formats.takeIf { it.isNotEmpty() }?.joinToString(", ")
}
