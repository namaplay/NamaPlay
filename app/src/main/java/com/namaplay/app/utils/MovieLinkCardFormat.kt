package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.formatDuration

/**
 * Display shaping for one movie link card (play sheet,
 * download sheet and the TV inline list all render through
 * MovieLinksSection, so they share this exactly).
 *
 * The card carries everything itself — quality/type title,
 * container format under it, and the exact size at the
 * card's end side (a teaser card stacks its own real
 * duration under that size; a movie card shows no duration
 * — the film's runtime already sits in the details header)
 * — so a heading above the card is
 * only kept when it adds grouping the card cannot say:
 * several distinct sources under one quality, or the teaser
 * divider. A single film/fast-server link gets no heading:
 * the old one repeated the card's quality and size verbatim
 * («۱۰۸۰ زیرنویس · ۱٫۹ GB» above «۱۰۸۰ زیرنویس · MKV»).
 */
enum class MovieLinkGroupHeading { NONE, TEASER, GROUP }

fun movieLinkGroupHeading(
    sourceCount: Int,
    isTeaserGroup: Boolean,
    hasGroupQuality: Boolean
): MovieLinkGroupHeading = when {
    // Direct links name no quality, so there is no group
    // label to head them with, however many there are.
    !hasGroupQuality -> MovieLinkGroupHeading.NONE
    isTeaserGroup -> MovieLinkGroupHeading.TEASER
    sourceCount > 1 -> MovieLinkGroupHeading.GROUP
    else -> MovieLinkGroupHeading.NONE
}

/** True when a teaser label says تریلر/trailer rather than تیزر/teaser. */
fun movieLinkTeaserIsTrailer(qualities: List<String>): Boolean =
    qualities.any { quality ->
        quality.lowercase().split(cachedRegex("""[^\p{L}]+"""))
            .any { it == "تریلر" || it == "trailer" }
    }

/**
 * Card title + format line: the quality/type label as the
 * title and the real container format («MKV», «MP۴») as its
 * own second line under it, instead of a «· MKV» suffix that
 * wrapped onto a line of its own whenever the title ran
 * long (and whose separator could dangle at the line start
 * under RTL). A format the label already names is not
 * repeated; an unlabelled link titles itself with just its
 * format; no known format adds nothing.
 */
fun movieLinkCardLabels(
    qualityLabel: String,
    source: Source,
    language: String
): Pair<String, String?> {
    val title = qualityLabel.trim().trim('·', '•', ' ').trim()
    val format = sourceContainerFormat(source)
        ?: return title to null
    val localised = format.localizeDigits(language)
    val alreadyNamed = title.contains(format, ignoreCase = true) ||
        title.contains(localised, ignoreCase = true)
    return when {
        title.isBlank() -> localised to null
        alreadyNamed -> title to null
        else -> title to localised
    }
}

/**
 * One metadata segment wrapped in a Unicode bidi isolate
 * (FSI…PDI), for DISPLAY text only — never clipboard or
 * stored text. Without it, joining mixed-direction segments
 * into one RTL line lets the bidi algorithm pull a segment's
 * number across the separator into its Latin neighbour:
 * logical «MKV · ۵۶۵ مگابایت · ۴۲ دقیقه» rendered as
 * «۵۶۵ MKV مگابایت …» on Jason's phone. An isolate keeps
 * each segment's internal order intact and the segments
 * themselves follow the paragraph direction (first segment
 * at the start side in both FA and EN). Nested isolates
 * (a quality label that already isolates its format) are
 * valid and kept.
 */
fun isolateBidiSegment(segment: String): String =
    segment.trim().takeIf { it.isNotEmpty() }
        ?.let { "\u2068$it\u2069" } ?: ""

/**
 * Metadata segments (format, size, duration, quality…)
 * joined with « · », each bidi-isolated — the one join for
 * every play/download metadata line (episode rows, season
 * picker, play/download/external dialogs, both languages),
 * so no surface re-scrambles the order. Blank/null segments
 * drop out with their separator.
 */
fun joinBidiMetadataSegments(
    segments: Iterable<String?>
): String = segments
    .mapNotNull { it?.trim()?.takeIf { text -> text.isNotEmpty() } }
    .joinToString(" · ") { isolateBidiSegment(it) }

/**
 * A link's size for the card's end-side stack. In FA the
 * digits and the unit are both Persian («۱٫۹ گیگابایت»,
 * «۶۲۷ مگابایت», ranges «۱۸۷–۲۱۱ مگابایت», approximate
 * «≈۶۲۷ مگابایت»); the input is CacheUtils' already-shaped
 * text («1.9 GB», «≈627 MB», either digit script), so only
 * the unit words, the decimal separator and the digit
 * script change — the value itself is never recomputed.
 * EN stays the clean established «1.9 GB» with Latin digits
 * even if a Persian-digit string reaches it.
 */
fun formatMovieLinkSizeText(sizeText: String?, language: String): String? =
    formatLocalizedSizeText(sizeText, language)

/**
 * The same localised size text for every other size
 * surface (episode rows, season picker, quality/download
 * dialogs, quality chips): CacheUtils alone localises the
 * digits and leaves the Latin unit («۳۸۲٫۷ MB» in the FA
 * UI), so no display site may show its output raw.
 */
fun formatLocalizedSizeText(sizeText: String?, language: String): String? {
    val text = sizeText?.trim()?.takeIf { it.isNotBlank() } ?: return null
    // A unit glued to its number («627MB», «1.9GB») gets its
    // separating space back in both languages, and a Latin
    // unit in any case («627 mb») still localises below —
    // \b never matched between a digit and the unit letter,
    // so the glued form used to keep its Latin unit in FA.
    val spaced = cachedRegex(
        """(?<=[0-9۰-۹٠-٩])(?=(?:TB|GB|MB|KB|B)(?![A-Za-z]))""",
        RegexOption.IGNORE_CASE
    ).replace(text, " ")
    if (language != "fa") {
        // Decimal separator back to Latin «.» however it
        // arrived («۱٫۹», «1,9» -> "1.9").
        return cachedRegex(
            """(?<=[0-9۰-۹٠-٩])[٫,](?=[0-9۰-۹٠-٩])"""
        ).replace(spaced, ".").toLatinDigits()
    }
    val units = mapOf(
        "TB" to "ترابایت",
        "GB" to "گیگابایت",
        "MB" to "مگابایت",
        "KB" to "کیلوبایت",
        "B" to "بایت"
    )
    val withUnits = cachedRegex(
        """(?<![A-Za-z])(TB|GB|MB|KB|B)(?![A-Za-z])""",
        RegexOption.IGNORE_CASE
    ).replace(spaced) { match ->
        units.getValue(match.groupValues[1].uppercase())
    }
    // Persian decimal separator «٫» however the value
    // arrived («382.7», «382,7», «۳۸۲.۷» -> «۳۸۲٫۷»): a
    // Latin dot between Persian digits reads as a sentence
    // stop and reorders under bidi.
    val withDecimal = cachedRegex(
        """(?<=[0-9۰-۹٠-٩])[.,](?=[0-9۰-۹٠-٩])"""
    ).replace(withUnits, "٫")
    return withDecimal.localizeDigits(language)
}

/**
 * The duration line of one movie link card: ONLY a teaser
 * card carries one — its own real duration (measured
 * history, else its container probe), stacked under its
 * exact size. A movie play/download card shows no duration
 * at all, however well the film's runtime is known: every
 * quality card repeated the same runtime, which the details
 * header already states once. Episode rows are a different
 * surface and keep their per-episode duration untouched.
 */
fun movieLinkCardDurationText(
    isTeaser: Boolean,
    teaserDurationText: String?,
    language: String
): String? =
    if (isTeaser) formatMovieLinkDurationText(teaserDurationText, language)
    else null

/**
 * A link's duration for the card's end-side stack, under
 * the size. FA spells the units out («۱ ساعت و ۳۳ دقیقه»,
 * «۴۵ دقیقه», «۱ ساعت») with Persian digits instead of the
 * cramped Latin «1h» beside the size; EN keeps the clean
 * established «1h 33m». The value is normalised through
 * [formatDuration] first, so catalogue shapes («93 min»,
 * «۱ ساعت و ۳۳ دقیقه») and probed «1h 33m» alike land on
 * the same rendering. Rendering itself is the central
 * [formatDurationText] — this used to re-implement its
 * hours/minutes wording, and the two could drift.
 */
fun formatMovieLinkDurationText(
    durationText: String?,
    language: String
): String? {
    val raw = durationText?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val normalised = formatDuration(raw)
        ?: return formatDurationText(raw, language)
    return formatDurationText(normalised, language)
}
