package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

/**
 * Duration normalisation for the catalogue API, verified against live
 * responses on 2026-12-06 (base https://server-hi-speed-iran.info):
 *
 * - Movies: "87 min" (most common), a bare minute count as a string ("100",
 *   seen in /api/search results), JSON null, or "N/A".
 * - Series: NOT a runtime — the season count in Persian, e.g. "1 فصل"
 *   ("1 season"). No per-episode or series runtime exists in the data.
 * - Episodes (/api/season/by/serie): duration is always JSON null
 *   (64 episodes across 8 series sampled); episodes have no runtime.
 *
 * Repositories store the normalised display string in `duration`, so the UI
 * can show it as-is. Series durations pass through unchanged.
 *
 * Round 43 — the description text carries durations in Persian shapes the
 * old code returned verbatim (or dropped): "87 دقیقه", "3 ساعت",
 * "1 ساعت و 48 دقیقه", "یک ساعت و 42 دقیقه", "01:39:13", and messy
 * values with trailing junk ("128 دقیقه 720x265", "می شوند؛ 129 دقیقه",
 * "-178 دقیقه") or Arabic letter forms ("112 دقيقه"). [formatDuration]
 * now normalises all of those to the same "2h 15m" / "45m" display
 * strings, and refuses values that carry no duration at all (a bare
 * decimal such as "6.8" — a rating leaked into the duration slot,
 * 8-Bit Christmas — "دقیقه" with no number, "31S min"): those return
 * null so the UI shows nothing instead of a wrong fragment. When a
 * value holds several durations ("134 دقیقه؛ ۱۳۳ دقیقه",
 * "134 دقیقه؛ 2:18:41؛ 2:14:30") the FIRST fragment in reading order
 * wins — the same rule the description parser uses, so the header and
 * the مدت card never disagree.
 */

/** Formats a minute count as "2h 15m", "1h" for exact hours, or "45m". */
fun formatDurationMinutes(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "${rest}m"
        rest == 0 -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}

private val minutesPattern =
    cachedRegex("""^(\d+)\s*(?:mins?|minutes?)$""", RegexOption.IGNORE_CASE)
private val iso8601Pattern =
    cachedRegex("""^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$""", RegexOption.IGNORE_CASE)
private val bareMinutesPattern = cachedRegex("""^(\d+)$""")
private val alreadyFormattedPattern = cachedRegex("""^\d+\s*h(\s*\d+\s*m)?$""", RegexOption.IGNORE_CASE)
private val shortMinutesPattern = cachedRegex("""^\d+\s*m$""", RegexOption.IGNORE_CASE)

/** A bare decimal ("6.8") is never a minute count. */
private val decimalPattern = cachedRegex("""^\d+[.,٫]\d+$""")
private val clockPattern = cachedRegex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""")
private val persianHoursMinutesPattern = cachedRegex("""^(\d+)\s*ساعت\s*(?:و\s*)?(\d+)\s*دقیقه$""")
private val persianHoursPattern = cachedRegex("""^(\d+)\s*ساعت$""")
private val persianMinutesPattern = cachedRegex("""^(\d+)\s*دقیقه$""")
private val secondsPattern = cachedRegex("""^(\d+)\s*(?:ثانیه|seconds?)$""", RegexOption.IGNORE_CASE)

private val persianWordHours = mapOf(
    "یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5, "شش" to 6
)
private val wordHoursMinutesPattern =
    cachedRegex("""^(یک|دو|سه|چهار|پنج|شش)\s*ساعت\s*(?:و\s*)?(\d+)\s*دقیقه$""")
private val wordHoursPattern =
    cachedRegex("""^(یک|دو|سه|چهار|پنج|شش)\s*ساعت(?:\s*و\s*نیم)?$""")

// Find-first (messy description values): the same shapes, unanchored.
// One combined alternation, so Regex.find returns the leftmost fragment
// and, at one position, the earliest alternative — i.e. the first
// duration in reading order. Groups: 1-3 clock, 4-5 digit hours+minutes,
// 6-7 word hours+minutes, 8 minutes, 9 hours, 10 word hours,
// 11-12 Latin hours+minutes, 13 Latin minutes, 14 seconds.
private val durationFragmentPattern = cachedRegex(
    """(\d{1,2}):(\d{2})(?::(\d{2}))?""" +
        """|(\d+)\s*ساعت\s*(?:و\s*)?(\d+)\s*دقیقه""" +
        """|(یک|دو|سه|چهار|پنج|شش)\s*ساعت\s*(?:و\s*)?(\d+)\s*دقیقه""" +
        """|(\d+)\s*دقیقه|(\d+)\s*ساعت""" +
        """|(یک|دو|سه|چهار|پنج|شش)\s*ساعت(?:\s*و\s*نیم)?""" +
        """|(\d+)\s*h\s*(\d+)\s*(?:mins?|minutes?)|(\d+)\s*(?:mins?|minutes?)\b|(\d+)\s*(?:ثانیه|seconds?)""" +
        // Round 96: English word forms ("2 hours 15 minutes",
        // "1 hour") — groups 15-16.
        """|(\d+)\s*(?:hours?|hrs?)(?:\s+(?:and\s+)?(\d+)\s*(?:mins?|minutes?))?""",
    RegexOption.IGNORE_CASE
)

/** Persian/Arabic-Indic digits and Arabic letter forms -> Latin/Persian. */
private fun normaliseDurationText(raw: String): String {
    val digits = raw.map { ch ->
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("")
    return digits.replace('ي', 'ی').replace('ك', 'ک')
}

private fun clockToMinutes(hoursText: String, minutesText: String, secondsText: String): Int? {
    val hours = hoursText.toIntOrNull() ?: return null
    val minutes = minutesText.toIntOrNull() ?: return null
    if (minutes >= 60) return null
    val seconds = secondsText.toIntOrNull() ?: 0
    return hours * 60 + minutes + if (seconds >= 30) 1 else 0
}

private fun secondsToMinutes(secondsText: String): Int? {
    val seconds = secondsText.toLongOrNull() ?: return null
    val minutes = (seconds + 30) / 60
    if (minutes > Int.MAX_VALUE) return null
    return minutes.toInt().coerceAtLeast(1)
}

/** Hours+minutes -> minutes, null on overflow instead of wrapping. */
private fun hoursMinutesToMinutes(hoursText: String, minutesText: String): Int? {
    val hours = hoursText.toLongOrNull() ?: return null
    val minutes = minutesText.toLongOrNull() ?: return null
    val total = hours * 60 + minutes
    return if (total in 0..Int.MAX_VALUE.toLong()) total.toInt() else null
}

/**
 * Normalises a raw API duration value into a consistent display string.
 * - null, "null", "N/A", blank -> null
 * - "87 min" / "87 mins" / bare "100" (minutes) -> "1h 27m" / "1h 40m"
 * - already-formatted "2h 15m", "45m", "1h" -> unchanged
 * - Persian shapes: "87 دقیقه", "3 ساعت", "1 ساعت و 48 دقیقه",
 *   "یک ساعت و 42 دقیقه", "یک ساعت و نیم", "01:39:13", "5400 ثانیه"
 *   -> "1h 27m" / "3h" / "1h 48m" / "1h 42m" / "1h 30m" / "1h 39m" / "1h 30m"
 * - messy values: the first duration fragment in reading order wins
 *   ("128 دقیقه 720x265" -> "2h 8m", "می شوند؛ 129 دقیقه" -> "2h 9m")
 * - a bare decimal ("6.8"), a duration word with no number ("دقیقه"),
 *   or an unparseable "min" fragment ("31S min") -> null
 * - anything else (e.g. series "1 فصل") -> unchanged
 */
fun formatDuration(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty() || value.equals("null", ignoreCase = true) ||
        value.equals("N/A", ignoreCase = true)
    ) return null
    val text = normaliseDurationText(value)
    if (decimalPattern.matches(text)) return null
    // Round 96: ISO-8601 duration ("PT1H45M", "PT105M").
    iso8601Pattern.matchEntire(text)?.let {
        val hours = it.groupValues[1].toIntOrNull() ?: 0
        val minutes = it.groupValues[2].toIntOrNull() ?: 0
        val seconds = it.groupValues[3].toIntOrNull() ?: 0
        if (hours == 0 && minutes == 0 && seconds == 0) return null
        return formatDurationMinutes(hours * 60 + minutes + if (seconds >= 30) 1 else 0)
    }
    minutesPattern.matchEntire(text)?.let {
        // toIntOrNull: an absurd digit run from the catalogue must not
        // throw NumberFormatException (overflow) out of formatting.
        it.groupValues[1].toIntOrNull()?.let { m -> return formatDurationMinutes(m) }
        return null
    }
    bareMinutesPattern.matchEntire(text)?.let {
        it.groupValues[1].toIntOrNull()?.let { m -> return formatDurationMinutes(m) }
        return null
    }
    // Round 110: "100m" / "100min"-style short forms and glued
    // "2h15m" normalise to the canonical "1h 40m" / "2h 15m"
    // instead of passing through raw (the header then showed
    // a different shape from every other duration).
    alreadyFormattedPattern.matchEntire(text)?.let { match ->
        val hours = text.lowercase().substringBefore('h').trim().toIntOrNull()
            ?: return@let
        val minutes = match.groupValues[1]
            .filter { it.isDigit() }.toIntOrNull() ?: 0
        return formatDurationMinutes(hours * 60 + minutes)
    }
    if (shortMinutesPattern.matches(text)) {
        text.filter { it.isDigit() }.toIntOrNull()
            ?.let { return formatDurationMinutes(it) }
        return null
    }
    clockPattern.matchEntire(text)?.let {
        clockToMinutes(it.groupValues[1], it.groupValues[2], it.groupValues[3])
            ?.let { minutes -> return formatDurationMinutes(minutes) }
    }
    persianHoursMinutesPattern.matchEntire(text)?.let {
        val hours = it.groupValues[1].toIntOrNull() ?: return@let
        val minutes = it.groupValues[2].toIntOrNull() ?: return@let
        if (hours > (Int.MAX_VALUE - minutes) / 60) return null
        return formatDurationMinutes(hours * 60 + minutes)
    }
    persianHoursPattern.matchEntire(text)?.let {
        val hours = it.groupValues[1].toIntOrNull() ?: return null
        if (hours > Int.MAX_VALUE / 60) return null
        return formatDurationMinutes(hours * 60)
    }
    persianMinutesPattern.matchEntire(text)?.let {
        it.groupValues[1].toIntOrNull()?.let { m -> return formatDurationMinutes(m) }
        return null
    }
    wordHoursMinutesPattern.matchEntire(text)?.let {
        val hours = persianWordHours[it.groupValues[1]] ?: return@let
        val minutes = it.groupValues[2].toIntOrNull() ?: return@let
        return formatDurationMinutes(hours * 60 + minutes)
    }
    wordHoursPattern.matchEntire(text)?.let {
        val hours = persianWordHours[it.groupValues[1]] ?: return@let
        return formatDurationMinutes(hours * 60 + if ("نیم" in text) 30 else 0)
    }
    secondsPattern.matchEntire(text)?.let {
        secondsToMinutes(it.groupValues[1])?.let { minutes ->
            return formatDurationMinutes(minutes)
        }
    }
    // Messy description values: first duration fragment in reading order.
    durationFragmentPattern.find(text)?.let { match ->
        val groups = match.groupValues
        val minutes = when {
            groups[1].isNotEmpty() -> clockToMinutes(groups[1], groups[2], groups[3])
            groups[4].isNotEmpty() -> hoursMinutesToMinutes(groups[4], groups[5])
            groups[6].isNotEmpty() ->
                (persianWordHours[groups[6]] ?: return@let) * 60 +
                    (groups[7].toIntOrNull() ?: return@let)
            groups[8].isNotEmpty() -> groups[8].toIntOrNull()
            groups[9].isNotEmpty() -> hoursMinutesToMinutes(groups[9], "0")
            groups[10].isNotEmpty() ->
                (persianWordHours[groups[10]] ?: return@let) * 60 +
                    if ("نیم" in match.value) 30 else 0
            groups[11].isNotEmpty() -> hoursMinutesToMinutes(groups[11], groups[12])
            groups[13].isNotEmpty() -> groups[13].toIntOrNull()
            groups[14].isNotEmpty() -> secondsToMinutes(groups[14])
            groups[15].isNotEmpty() ->
                hoursMinutesToMinutes(groups[15], groups[16].ifEmpty { "0" })
            else -> null
        }
        // Round 96: a zero fragment ("0 دقیقه") is unknown, not "0m".
        minutes?.takeIf { it > 0 }?.let { return formatDurationMinutes(it) }
    }
    // A duration word with no parseable number ("دقیقه" alone,
    // "31S min") is provider noise, not a duration — hide it rather
    // than showing the raw fragment.
    if (text.contains("دقیقه") || text.contains("ساعت") || text.contains("ثانیه") ||
        cachedRegex("min", RegexOption.IGNORE_CASE).containsMatchIn(text)
    ) return null
    return text
}
