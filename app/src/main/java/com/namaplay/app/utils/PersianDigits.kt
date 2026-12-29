package com.namaplay.app.utils

import com.namaplay.app.data.model.formatDuration
import java.util.Locale

/**
 * Persian-digit formatting (round 5, item 11; hardened round 9).
 * In FA locale, years (and other year/date numbers) must use Persian digits
 * (e.g. 2026 -> ۲۰۲۶); in EN locale digits stay Latin.
 */
private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

/**
 * ASCII digits -> Persian digits. Arabic-Indic digits (U+0660..U+0669,
 * which some provider strings use) map to the same Persian digits too:
 * left unconverted they would sit next to Persian digits as mixed
 * "1h ۲۷m"-style output (round 9). Already-Persian digits pass through.
 */
fun String.toPersianDigits(): String {
    val sb = StringBuilder(length)
    for (c in this) {
        sb.append(when {
            c in '0'..'9' -> PERSIAN_DIGITS[c - '0']
            c in '٠'..'٩' -> PERSIAN_DIGITS[c - '٠']
            else -> c
        })
    }
    return sb.toString()
}

/**
 * The reverse: Persian digits (U+06F0..U+06F9) and Arabic-Indic digits
 * (U+0660..U+0669) back to Latin 0-9. Used for durations in EN locale so
 * a value that was ever localised cannot leak Persian digits into EN.
 */
fun String.toLatinDigits(): String {
    val sb = StringBuilder(length)
    for (c in this) {
        sb.append(when {
            c in '۰'..'۹' -> '0' + (c - '۰')
            c in '٠'..'٩' -> '0' + (c - '٠')
            else -> c
        })
    }
    return sb.toString()
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()

/** Format a year for display in the given locale ("fa" -> Persian digits). */
fun formatYear(year: Int, language: String): String =
    if (language == "fa") year.toPersianDigits() else year.toString()

/**
 * Localize any display string that embeds ASCII digits for the given locale:
 * quality labels ("720p", "1080"), durations ("2h 5m"), link/season/episode
 * numbers. In FA locale every ASCII digit (and any Arabic-Indic digit)
 * becomes a Persian digit and all other characters (letters, "p", "h",
 * "m", punctuation) pass through unchanged; in EN locale the string is
 * returned as-is. Idempotent: text that already uses Persian digits is
 * unaffected.
 */
fun String.localizeDigits(language: String): String =
    if (language == "fa") toPersianDigits() else this

/**
 * Percent in the UI language: FA «۴۵٪» (Persian digits and sign),
 * EN "45%". The one formatter for every percent surface
 * (brightness/volume indicators, controls/subtitle opacity,
 * buffered percent), so no surface keeps a Latin "%" in the
 * Persian UI. Callers clamp/round as their surface requires.
 */
fun formatPercentText(percent: Int, language: String): String =
    if (language == "fa") {
        percent.toString().toPersianDigits() + "٪"
    } else {
        "$percent%"
    }

/** True when the text carries Persian/Arabic script letters. */
fun String.hasPersianScript(): Boolean = any {
    it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' ||
        it in '\uFE70'..'\uFEFF'
}

/**
 * Digits inside a TITLE (or a person/playlist name) for display.
 *
 * A Persian-script title localises every digit — «شب خشونت آمیز 2»
 * -> «شب خشونت آمیز ۲», «شکار 2012» -> «شکار ۲۰۱۲», matching the
 * نام پارسی description row, which already localised — while a
 * Latin original title stays exactly as the provider wrote it
 * ("1917", "Se7en", "F1" never become «۱۹۱۷»/«Se۷en»/«F۱»), in
 * either UI language. Code-shaped runs inside a Persian title
 * (a URL, a filename, an opaque ID) keep their Latin digits via
 * [localizeDigitsPreservingCodeTokens]. Display only: the stored
 * title, search matching and clipboard content keep the raw
 * string (see TitleLanguage.rawTitle).
 */
fun String.localizeTitleDigits(language: String = "fa"): String =
    if (language == "fa" && hasPersianScript()) {
        localizeDigitsPreservingCodeTokens(language)
    } else {
        this
    }

/**
 * Round 21 (A) — a rating / playback-speed decimal must never be
 * formatted with the default locale. [LanguageUtils.wrapContext]
 * sets the JVM default locale to fa, so `String.format("%.1f", x)`
 * emits U+066B "٫" as the decimal separator ("7.2" -> "۷٫۲", which
 * the app font renders like "۷/۲"). Format with [Locale.US] so the
 * separator is always ASCII ".", then localise the digits only —
 * [toPersianDigits] maps digit characters, never ".", so FA renders
 * "۷.۲" / "۷.۲/۱۰" and EN renders "7.2" / "7.2/10".
 */
fun formatRating(value: Double, language: String): String =
    String.format(Locale.US, "%.1f", value).localizeDigits(language)

fun formatRatingOutOf10(value: Double, language: String): String =
    String.format(Locale.US, "%.1f/10", value).localizeDigits(language)

/** Same Locale.US rule for playback speeds ("1.25x" -> FA "۱.۲۵x"). */
fun formatPlaybackSpeed(speed: Double, language: String): String =
    String.format(Locale.US, "%.2fx", speed).localizeDigits(language)

/** Float overload — playbackSpeed is a Float in VideoPlayerActivity. */
fun formatPlaybackSpeed(speed: Float, language: String): String =
    String.format(Locale.US, "%.2fx", speed).localizeDigits(language)

/**
 * Round 25 — NEW RULE, superseding rounds 21/22 ("mp4/x265/4K stay
 * Latin"): in FA display text EVERY digit becomes Persian, INCLUDING
 * inside technical tokens — "mp4" -> "mp۴", "x265" -> "x۲۶۵",
 * "4K" -> "۴K", "720p" -> "۷۲۰p", "1080x265" -> "۱۰۸۰x۲۶۵".
 * A token that arrived half-localised ("1080x۲۶۵", "x۲۶۵")
 * normalises to all-Persian, and an already-Persian token
 * ("۱۰۸۰x۲۶۵") passes through unchanged. Latin digits stay ONLY
 * where changing them breaks function: URLs, filenames, hex codes
 * and opaque IDs (clipboard content and logs never pass through
 * here — call sites copy the raw string).
 *
 * The string is split into maximal runs of code characters (Latin
 * letters, digits in any script, `. _ / # : @ ? & = + % -`); a run
 * is left exactly as-is only if [isProtectedCodeRun] says it is a
 * URL/path/query, a filename/domain, a hex code, an IPv4 address or
 * an opaque ID. Every other run — and every gap between runs, which
 * holds the prose — has its digits localised, so standalone numbers
 * ("720", "1.5", years, ratings "8.1/10", times "12:30") and prose
 * digits all localise. In EN locale the string is returned as-is.
 */
private val PROTECTED_FILENAME_SHAPE =
    cachedRegex("""^[A-Za-z0-9_-]+(\.[A-Za-z0-9_-]+)+$""")
private val PROTECTED_HEX = cachedRegex("""^#?[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$""")
private val PROTECTED_HEX_PREFIX = cachedRegex("""^0[xX][0-9A-Fa-f]{1,8}$""")
private val PROTECTED_IPV4 = cachedRegex("""^\d{1,3}(\.\d{1,3}){3}$""")
private val PROTECTED_ID = cachedRegex("""^[A-Za-z]{1,4}[0-9]{5,}$""")
private val PROTECTED_ID_HYPHEN = cachedRegex("""^[A-Za-z]{1,4}-[0-9]{5,}$""")

/** True only for a run whose Latin digits must stay Latin (round 25). */
private fun isProtectedCodeRun(run: String): Boolean {
    val hasLetter = run.any { it in 'A'..'Z' || it in 'a'..'z' }
    val hasDigit = run.any { it in '0'..'9' || it in '۰'..'۹' || it in '٠'..'٩' }
    if (!hasLetter && !hasDigit) return false
    // URL / path / e-mail / query string: a Latin letter next to a
    // URL character. A bare "8.1/10" or "12:30" has no letter and
    // still localises; "https://…", "user123@example.com" stay Latin.
    // A ':' alone is NOT a URL character: titles end in one
    // ("F1:", "578i:", "Movie:") and are display text. It only
    // counts next to a '.' or '@' (a host:port, "example.com:8080").
    if (hasLetter && run.any {
            it == '/' || it == '#' || it == '@' || it == '?' ||
                it == '&' || it == '=' || it == '+'
        }) return true
    if (hasLetter && run.contains(':') &&
        (run.contains('.') || run.contains('@'))
    ) return true
    // IPv4 address (no letters, but an address, never a display number).
    if (PROTECTED_IPV4.matches(run)) return true
    // Hex colour: "#RRGGBB" (any hex digits — "#123456" is a colour,
    // not a number), or a bare 6/8-digit hex run holding at least one
    // A-F letter (so a plain "123456" still localises), or "0x…".
    if (run.startsWith("#") && PROTECTED_HEX.matches(run)) return true
    if (hasLetter && hasDigit && PROTECTED_HEX.matches(run)) return true
    if (PROTECTED_HEX_PREFIX.matches(run)) return true
    if (!hasLetter || !hasDigit) return false
    // Filename / domain shape: dotted alnum segments ending in a
    // segment that holds a letter ("file.2024.720p.mp4",
    // "dlserver1010.info", "720p.WEBRip"). A version ("v2.10.0",
    // last segment all digits) is display text and localises.
    if (run.contains('.') && PROTECTED_FILENAME_SHAPE.matches(run) &&
        run.substringAfterLast('.').any { it in 'A'..'Z' || it in 'a'..'z' }
    ) return true
    // Opaque IDs: a short letter prefix + a long digit run
    // ("tt1234567") or hyphenated ("ABC-12345"). Codec/format tokens
    // ("x265", "mp4", "4K") and names ("S-363", "AK-47") have too few
    // digits to match and localise.
    if (PROTECTED_ID.matches(run) || PROTECTED_ID_HYPHEN.matches(run)) return true
    return false
}

fun String.localizeDigitsPreservingCodeTokens(language: String): String {
    if (language != "fa") return this
    // Persian/Arabic-Indic digits are part of a run too, so a token
    // that arrived half-localised ("1080x۲۶۵") is one run and gets
    // normalised to all-Persian instead of frozen half-mixed.
    val codeRun = cachedRegex("""[A-Za-z0-9۰-۹٠-٩._/#:@?&=+%-]+""")
    val out = StringBuilder(length)
    var lastEnd = 0
    for (match in codeRun.findAll(this)) {
        out.append(this.substring(lastEnd, match.range.first).toPersianDigits())
        val run = match.value
        out.append(if (isProtectedCodeRun(run)) run else run.toPersianDigits())
        lastEnd = match.range.last + 1
    }
    out.append(this.substring(lastEnd).toPersianDigits())
    return out.toString()
}

/** Quality label (e.g. "720p", "1080") in Persian digits in FA locale. */
/**
 * A source quality string, cleaned for display (round 18, re-audited
 * round 19 — the round-18 fix was incomplete). The provider prefixes
 * some source quality strings with a size it never meant to display
 * ("00MB دانلود 720 دوبله عادی حجم: 919 مگابایت 720p"): "00MB" is
 * its zero-size placeholder, and the trailing "720p" duplicates a
 * "720" that already appears earlier in the string. Round 19 also
 * strips, from the DISPLAY label only: a leading NON-zero size
 * ("4.45 GB زیرنویس 1080", "738 MB دوبله 720" — the size is
 * already parsed separately and shown next to the link), a leading
 * "دانلود", and any "حجم: <size>" fragment ("دانلود 720 دوبله عادی
 * حجم: 1.25 گیگابایت"). Stripping here loses nothing: the size is
 * attached to the source by the description-size machinery (which
 * reads the RAW string) before this display function ever runs.
 */
fun sanitizeSourceQuality(quality: String): String {
    var text = quality.trim()
    // Round 113, item 2: a JSON null embedded in a longer quality
    // label («720 (سرور سریع) null», "1080 null زیرنویس") survived
    // every whole-string "null" check (isNullLiteral /
    // hasNamedQuality / formatQuality) and was displayed verbatim.
    // A standalone null/undefined token is never a quality word —
    // strip it wherever it sits, plus any parentheses it empties.
    text = cachedRegex(
        """(?<![\p{L}\p{N}])(?:null|undefined)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE
    ).replace(text, " ")
    text = cachedRegex("""\(\s*\)""").replace(text, " ")
        .replace(cachedRegex("""\s+"""), " ").trim()
        .trim('·', '•', '-', ' ').trim()
    text = cachedRegex("""^\s*0+\s*(?:MB|GB|KB|TB)\b""", RegexOption.IGNORE_CASE)
        .replace(text, "").trim()
    // A leading size ("4.45 GB …", "738 MB …", "919 مگابایت …"):
    // the size is shown separately next to the link.
    text = cachedRegex(
        """^\s*[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:MB|GB|KB|TB|مگابایت|گیگابایت|گیگابیات)\b""",
        RegexOption.IGNORE_CASE
    ).replace(text, "").trim()
    // A leading "لینک (دانلود)" prefix ("00MB لینک دانلود 720
    // زیرنویس 720p", Matrix) and "دانلود … حجم: <size>" fragments,
    // wherever they sit.
    text = cachedRegex(
        """^\s*لینک\s+(?:دانلود\s+)?""", RegexOption.IGNORE_CASE
    ).replace(text, "").trim()
    text = cachedRegex(
        """دانلود\s+""", RegexOption.IGNORE_CASE
    ).replace(text, "").trim()
    text = cachedRegex(
        """حجم\s*[:：]\s*[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:MB|GB|KB|TB|مگابایت|گیگابایت|گیگابیات)""",
        RegexOption.IGNORE_CASE
    ).replace(text, "").trim()
    // A trailing "<N>p" that duplicates a "<N>" already present
    // earlier in the string ("دانلود با کیفیت 720 720p",
    // "00MB دانلود 720 دوبله عادی حجم: 919 مگابایت 720p") — or
    // contradicts the head quality ("480 دوبله عادی 720p": a 480
    // source with a trailing 720p is a provider copy error; the
    // head number is the quality, the trailing token is dropped).
    val trailingDup = cachedRegex("""\b(\d+)p\s*$""").find(text)
    if (trailingDup != null) {
        val number = trailingDup.groupValues[1]
        val head = text.substring(0, trailingDup.range.first)
        val headNumbers = cachedRegex("""\b(\d{3,4})\b""").findAll(head)
            .map { it.groupValues[1] }.toSet()
        if (number in headNumbers || headNumbers.isNotEmpty()) {
            text = head.trim()
        }
    }
    // Round 21 (M) — "نیم بها" (half-rate traffic) is a label on the
    // LINK, not a dub kind: the provider offers the same file twice
    // ("720 دوبله نیم بها" vs "720 دوبله عادی", same URL, same size).
    // Stripping it here (display label and group key alike) keeps the
    // dub kind as "دوبله عادی" and lets the duplicate collapse to one
    // link (see MovieSourceGroups.forMovie). Spellings: with a space,
    // with ZWNJ, or joined. (No \b after بها: Java \b is ASCII-only
    // and never matches after a Persian letter — use a Unicode
    // letter lookahead instead.)
    text = cachedRegex("نیم[\\s\u200C]*بها(?![\\p{L}])").replace(text, "")
        .replace(cachedRegex("\\s+"), " ").trim()
    // A separator left dangling by any strip above («دانلود ·
    // 1080 زیرنویس» -> «· 1080 زیرنویس», Pure Scum) is not
    // part of the quality: trim separators from BOTH ends,
    // not just the trailing one, and collapse the spaces the
    // strips may have doubled.
    return text.replace(cachedRegex("\\s+"), " ").trim()
        .trim('·', '•', '-', '|', ' ').trim()
}

/**
 * Round 36 — the literal word "null" is not a display value.
 *
 * Android's JSONObject.optString(key, fallback) returns the literal string
 * "null" — not the fallback — when the JSON value is null: opt() hands back
 * the JSONObject.NULL sentinel (a real object, not Java null), so the
 * fallback branch is never reached and NULL.toString() is "null". Every
 * catalogue parser here reads titles and qualities with optString
 * (SeasonsRepository, MediaSourceParser, MovieRepository, SeriesRepository),
 * so a JSON null for a season title, episode title, source quality or item
 * title arrives as the four-character string "null", passes
 * isNullOrBlank()/isNotBlank(), and is displayed verbatim. The same
 * "null"-means-absent rule already exists for durations (formatDuration)
 * and for quality gating (MediaSourceSelection.hasNamedQuality); these
 * helpers are the display-text form of it. Only the literal word counts:
 * blank handling is exactly as before, and any other value is untouched.
 */
fun String?.isNullLiteral(): Boolean =
    this != null && trim().equals("null", ignoreCase = true)

/** True when the string carries display text: non-blank and not the literal "null". */
fun String?.isMeaningful(): Boolean = !isNullOrBlank() && !isNullLiteral()

/** The string itself when it carries display text, else null. */
fun String?.takeIfMeaningful(): String? = takeIf { it.isMeaningful() }

fun formatQuality(quality: String, language: String): String =
    // Round 36: a "null" quality (a JSON null through optString, see
    // isMeaningful) has no label — an empty string, never the word "null".
    // Blank input already sanitised to "" here, so this only changes the
    // literal-"null" case.
    quality.takeIfMeaningful()?.let {
        // Round 113, item 2: after stripping embedded "null"
        // tokens the label can be empty, and a bare "Unknown"
        // (the parser fallback) is no label either — both render
        // as nothing, never as the word itself.
        sanitizeSourceQuality(it)
            .takeIf { clean ->
                clean.isMeaningful() &&
                    !clean.equals("Unknown", ignoreCase = true)
            }
            ?.localizeDigitsPreservingCodeTokens(language)
    } ?: ""

/**
 * Formatted duration text in the given locale (round 9 hardening).
 *
 * The value is normalised through [formatDuration] FIRST, so a raw stored
 * value ("87 min", bare "100") always becomes the canonical "1h 27m"
 * shape before any digit is touched — no call site can show a raw
 * "87 min" or a half-localised value. FA then spells the units out
 * with Persian digits — "1h 50m" -> «۱ ساعت و ۵۰ دقیقه», "45m" ->
 * «۴۵ دقیقه», "1h" -> «۱ ساعت» — the same rendering the link cards
 * already used (formatMovieLinkDurationText); the details header
 * used to show the mixed «1h ۵۰m». EN keeps the clean "1h 50m"
 * with Latin digits (a previously-localised value comes back
 * Latin). A non-runtime value (series season count "1 فصل" ->
 * «۱ فصل») passes through with only its digits localised.
 */
fun formatDurationText(duration: String, language: String): String {
    val normalised = formatDuration(duration) ?: duration
    if (language != "fa") return normalised.toLatinDigits()
    val hoursMinutes = cachedRegex("""^(\d+)h(?:\s*(\d+)m)?$""")
        .matchEntire(normalised)
    val minutesOnly = cachedRegex("""^(\d+)m$""").matchEntire(normalised)
    if (hoursMinutes == null && minutesOnly == null) {
        return normalised.toPersianDigits()
    }
    val hours = hoursMinutes?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val minutes = when {
        hoursMinutes != null ->
            hoursMinutes.groupValues[2].toIntOrNull() ?: 0
        else -> minutesOnly!!.groupValues[1].toIntOrNull() ?: 0
    }
    val parts = mutableListOf<String>()
    if (hours > 0) parts += "$hours ساعت"
    if (minutes > 0 || parts.isEmpty()) parts += "$minutes دقیقه"
    // Hours and minutes join with «و» («۱ ساعت و ۳۰ دقیقه»);
    // a single part («۴۵ دقیقه» / «۱ ساعت») stands alone.
    return parts.joinToString(" و ").toPersianDigits()
}

/**
 * A description مدت زمان field value for display: a value that is
 * only a duration ("1h 50m", "110 دقیقه", "۱ ساعت و ۵۰ دقیقه")
 * renders exactly like [formatDurationText] («۱ ساعت و ۵۰ دقیقه»
 * in FA), never the mixed «1h ۵۰m» the generic digit localisation
 * produced. A value carrying extra prose keeps the whole text,
 * digits localised as before — nothing is dropped.
 */
fun String.localizeDurationDisplay(language: String): String {
    val trimmed = trim()
    val durationOnly = cachedRegex(
        """^(?:[0-9۰-۹٠-٩\s:：.,/٫hHmMpPtT]""" +
            """|mins?|minutes?|hours?|hrs?)+$""" +
            """|^[0-9۰-۹٠-٩\s:：.,/٫]*(?:ساعت|دقیقه|ثانیه|و|نیم""" +
            """|[0-9۰-۹٠-٩\s:：.,/٫])*$""",
        RegexOption.IGNORE_CASE
    ).matches(trimmed)
    return if (durationOnly && formatDuration(trimmed) != null) {
        formatDurationText(trimmed, language)
    } else {
        localizeDigitsPreservingCodeTokens(language)
    }
}
