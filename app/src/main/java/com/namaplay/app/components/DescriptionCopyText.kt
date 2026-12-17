package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.QualitySize
import com.namaplay.app.data.repository.QualitySizePair
import com.namaplay.app.data.repository.normalizeQualityToken
import com.namaplay.app.data.repository.parseQualityDisplayTokens
import com.namaplay.app.data.repository.qualityNumberOf
import com.namaplay.app.data.repository.qualityVariantRank
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens

/**
 * Round 58 (item 7) — copy-description clean text.
 *
 * The copy button used to put the provider's raw description block on
 * the clipboard: fields in source order, separator runs
 * ("1080-----720-----480"), duplicated lines and Latin digits, while
 * the screen shows the parser's tidy cards in importance order with
 * Persian digits. [buildDescriptionCopyText] renders that same
 * displayed content as plain text instead:
 *
 * ```
 * <title as shown in the header>
 *
 * نام پارسی: …
 * امتیاز فیلم: ۸.۱/۱۰
 * …
 * کیفیت: ۴۸۰ · ۵۰۰ MB، ۷۲۰ · ۹۰۰ MB
 *
 * خلاصه فیلم
 * <plot>
 * ```
 *
 * It consumes the parser's structured output ([DescriptionField]s in
 * display order, plot, about) plus the same quality/size inputs the
 * quality card renders from — the raw text is never re-parsed here,
 * and nothing about the display changes. The ژانر field is included
 * (it is shown as chips above the section, and the old raw copy
 * carried it — dropping it would lose content). The حجم line folds
 * into the کیفیت line exactly as it folds into the quality card;
 * sizes no quality claimed keep their own حجم line, and a حجم line
 * with no parseable size keeps the یادداشت label the card shows.
 */

/** Mirrors the private NOTE_LABEL in ExpandableTextComponent. */
private const val COPY_NOTE_LABEL = "یادداشت"

/**
 * The quality card's pills, in display order (round 58 extraction:
 * this computation lived inside DescriptionQualityCard; the copy
 * builder needs the identical list, so both call here and the card
 * renders exactly what it rendered before).
 */
internal fun descriptionQualityPills(
    qualityField: DescriptionField?,
    pairs: List<QualitySizePair>,
    fallbackPairs: List<QualitySizePair> = emptyList()
): List<Pair<String, QualitySize?>> {
    val tokens = parseQualityDisplayTokens(qualityField?.value)
    fun fallbackFor(token: String): QualitySize? {
        val number = qualityNumberOf(token) ?: return null
        // Round 20: the old code refused ANY fallback for a token
        // whose number appeared in a count mismatch
        // (ambiguousQualityNumbers) — so a mismatch item's pills
        // stayed sizeless even when the item's own sources carried
        // exactly one size for that token (Dial M: 845 MB in the
        // 720-dub source; Clockwork: 1.05 GB in the 720 source).
        // The exactly-one rule below is the real protection: when
        // two tracks at the same quality carry different sizes
        // (Rocky IV: 738 MB dubbed vs 654 MB subtitled, both 720)
        // there are two compatible fallbacks and the pill shows no
        // size rather than one track's size for both.
        val tokenIsX265 = token.contains("x265", ignoreCase = true)
        val compatible = fallbackPairs.filter {
            qualityNumberOf(it.token) == number &&
                it.token.contains("x265", ignoreCase = true) == tokenIsX265
        }
        return if (compatible.size == 1) compatible[0].size else null
    }
    val pairPills = pairs.map { it.token to it.size }
    val tokenPills = tokens
        .filter { token ->
            pairs.none { normalizeQualityToken(it.token) == normalizeQualityToken(token) }
        }
        .map { it to fallbackFor(it) }
    // A fallback pill for a quality the description already lists
    // under the same number ("720" from sources vs "720p BluRay"
    // from the description, Shawshank/WALL-E) is the same track
    // twice — suppress it, even when the sizes match (round 19).
    val knownNumbers = (pairPills + tokenPills)
        .mapNotNull { (token, _) -> qualityNumberOf(token) }.toSet()
    val extraPills = fallbackPairs
        .filter { fallback ->
            qualityNumberOf(fallback.token) !in knownNumbers &&
                tokens.none { normalizeQualityToken(it) == normalizeQualityToken(fallback.token) } &&
                pairs.none { normalizeQualityToken(it.token) == normalizeQualityToken(fallback.token) }
        }
        .map { it.token to it.size }
    // Near-duplicate tokens ("720", "720 BluRay", "720p BluRay",
    // Matrix) differ only by release tag, not by codec: one pill
    // per (number + codec). A pair pill (with a size) wins over a
    // bare token pill; codec variants (x265 vs plain) stay separate.
    // Round 20: when the merge brings several distinct sizes into
    // one pill (Gran Torino: "720" 800 MB + "720 BluRay" 907 MB),
    // the sizes merge into a RANGE (800–907 MB) — the old code kept
    // the first size and silently dropped the rest.
    fun pillKey(token: String): String {
        val number = qualityNumberOf(token) ?: token
        val codec = if (token.contains("x265", ignoreCase = true)) "x265"
        else if (token.contains("x264", ignoreCase = true)) "x264" else ""
        return "$number|$codec"
    }
    return (pairPills + tokenPills + extraPills)
        .groupBy { (token, _) -> pillKey(token) }
        .values.map { group ->
            val base = group.firstOrNull { (_, size) -> size != null } ?: group.first()
            val distinctSizes = group.mapNotNull { (_, size) -> size }.distinct()
            if (distinctSizes.size <= 1) base
            else {
                val lo = distinctSizes.minOf { it.bytes }
                val hi = distinctSizes.maxOf { it.maxBytes ?: it.bytes }
                base.copy(second = QualitySize(lo, if (hi > lo) hi else null))
            }
        }
        .sortedWith(
            compareBy(
                { (token, _) -> qualityNumberOf(token)?.toIntOrNull() ?: Int.MAX_VALUE },
                { (token, _) -> qualityVariantRank(token) }
            )
        )
}

/** One quality pill's text ("۱۰۸۰ · ۲ GB"), exactly as the card shows it. */
internal fun qualityPillText(token: String, size: QualitySize?, language: String): String =
    buildString {
        append(token.localizeDigitsPreservingCodeTokens(language))
        if (size != null) {
            append(" · ")
            append(
                if (size.maxBytes != null && size.maxBytes > size.bytes) {
                    CacheUtils.formatSizeRange(size.bytes, size.maxBytes, language)
                } else {
                    CacheUtils.formatSize(size.bytes, language)
                }
            )
        }
    }

private val COPY_MARKUP = cachedRegex("""<[^>]+>""")
private val COPY_BREAK = cachedRegex("""(?i)<br\s*/?>""")

/** Strip markup leftovers and collapse whitespace; content is kept. */
private fun cleanCopyValue(raw: String): String =
    stripStrayZeroWidth(
        COPY_MARKUP.replace(
            COPY_BREAK.replace(raw, " ").replace("&nbsp;", " "),
            ""
        )
    ).replace(cachedRegex("""\s+"""), " ").trim()
        .trim(':', '：', '،', ',', ';', '؛').trim()

/**
 * Prose (plot / about) as displayed: paragraph breaks kept, blank
 * runs collapsed to one, consecutive duplicate lines dropped,
 * digits localised the same way the card localises them.
 */
private fun cleanCopyProse(raw: String, language: String): String {
    val lines = raw.lines().map { line ->
        COPY_MARKUP.replace(COPY_BREAK.replace(line, " ").replace("&nbsp;", " "), "")
            .trimEnd()
    }
    val out = mutableListOf<String>()
    for (line in lines) {
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> if (out.isNotEmpty() && out.last().isNotEmpty()) out += ""
            out.lastOrNull() == trimmed -> Unit // consecutive duplicate
            else -> out += trimmed
        }
    }
    while (out.lastOrNull()?.isEmpty() == true) out.removeAt(out.lastIndex)
    return out.joinToString("\n").localizeDigitsPreservingCodeTokens(language)
}

/**
 * The clipboard text for a parsed description: title, then the
 * structured fields with their headings in display order, then the
 * plot under [plotHeading], then the about block under its
 * displayed heading. [fields] is the full display-ordered list
 * (genre included — see the file header); [qualityPairs],
 * [fallbackPairs], [sharedRange] and [hasUnmatchedSizes] are the
 * same values the section computed for the quality card, so the
 * copied کیفیت/حجم lines match the pills on screen.
 */
internal fun buildDescriptionCopyText(
    title: String?,
    fields: List<DescriptionField>,
    plot: String,
    about: String = "",
    plotHeading: String,
    language: String,
    qualityPairs: List<QualitySizePair> = emptyList(),
    fallbackPairs: List<QualitySizePair> = emptyList(),
    sharedRange: QualitySize? = null,
    hasUnmatchedSizes: Boolean = false
): String {
    val fieldLines = mutableListOf<String>()
    val seenLines = mutableSetOf<String>()
    fun emitLine(line: String) {
        if (line.isNotBlank() && seenLines.add(line)) fieldLines += line
    }
    fun emitField(field: DescriptionField, label: String = field.label) {
        // Same display transform as DescriptionFieldCard: country
        // values translate in EN locale, digits localise as shown.
        val raw = if (language != "fa" &&
            (field.label == "محصول کشور" || field.label == "کشور")
        ) CountryNames.displayCountryList(field.value, language)
        else field.value
        val value = cleanCopyValue(raw)
            .localizeDigitsPreservingCodeTokens(language)
        if (value.isBlank()) return
        val cleanLabel = cleanCopyValue(label)
        emitLine(if (cleanLabel.isBlank()) value else "$cleanLabel: $value")
    }

    val qualityField = fields.firstOrNull { it.isQuality }
    // Sizes matched to qualities fold the حجم line into the کیفیت
    // line, exactly as they fold into the quality card.
    val hasFoldedSizes = qualityPairs.isNotEmpty() || sharedRange != null
    var qualityEmitted = false
    fun emitQuality() {
        if (qualityEmitted) return
        qualityEmitted = true
        val pills = descriptionQualityPills(qualityField, qualityPairs, fallbackPairs)
        val parts = pills
            .map { (token, size) -> qualityPillText(token, size, language) }
            .distinct()
            .toMutableList()
        if (sharedRange != null) {
            parts += CacheUtils.formatSizeRange(
                sharedRange.bytes,
                sharedRange.maxBytes ?: sharedRange.bytes,
                language
            )
        }
        if (parts.isEmpty()) {
            // Nothing parseable: the card falls back to the plain
            // field value rather than dropping it — copy the same.
            if (qualityField != null) emitField(qualityField)
            return
        }
        val label = qualityField?.label?.takeIf { it.isNotBlank() } ?: "کیفیت"
        emitLine("$label: ${parts.joinToString("، ")}")
    }

    for (field in fields) {
        when {
            field.isQuality -> emitQuality()
            field.isVolume && hasFoldedSizes -> emitQuality()
            field.isVolume -> {
                // Mirror the section: the quality card shows before
                // the حجم/یادداشت card even when the حجم field
                // precedes the کیفیت field in the list.
                if (qualityField != null) emitQuality()
                emitField(
                    field,
                    label = if (hasUnmatchedSizes) field.label else COPY_NOTE_LABEL
                )
            }
            else -> emitField(field)
        }
    }

    val blocks = mutableListOf<String>()
    val cleanTitle = title?.let { cleanCopyValue(it) }.orEmpty()
    if (cleanTitle.isNotBlank()) blocks += cleanTitle
    if (fieldLines.isNotEmpty()) blocks += fieldLines.joinToString("\n")
    val cleanPlot = cleanCopyProse(plot, language)
    if (cleanPlot.isNotBlank()) {
        blocks += "${cleanCopyValue(plotHeading)}\n$cleanPlot"
    }
    val cleanAbout = cleanCopyProse(about, language)
    if (cleanAbout.isNotBlank()) {
        // The about card's displayed heading is the literal «درباره».
        blocks += "درباره\n$cleanAbout"
    }
    return blocks.joinToString("\n\n")
}

/**
 * Clipboard text for the unparsed fallback (nothing structured to
 * render): the displayed text cleaned the same way — separator-only
 * lines and markup dropped, blank runs collapsed, consecutive
 * duplicate lines dropped, digits localised as shown — under the
 * title. No content line is removed.
 */
internal fun cleanUnparsedDescriptionCopyText(
    title: String?,
    text: String,
    language: String
): String {
    val separatorOnly = cachedRegex("""^[-=_*~.·•\s]{3,}$""")
    val kept = text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !separatorOnly.matches(it) }
        .joinToString("\n")
    val body = cleanCopyProse(kept, language)
    val cleanTitle = title?.let { cleanCopyValue(it) }.orEmpty()
    return when {
        cleanTitle.isBlank() -> body
        body.isBlank() -> cleanTitle
        body.lineSequence().firstOrNull() == cleanTitle -> body
        else -> "$cleanTitle\n\n$body"
    }
}
