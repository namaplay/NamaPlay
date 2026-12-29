package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.QualitySize
import com.namaplay.app.data.repository.QualitySizePair
import com.namaplay.app.data.repository.extractQualityTokensWithProse
import com.namaplay.app.data.repository.normalizeQualityToken
import com.namaplay.app.data.repository.parseQualityDisplayTokens
import com.namaplay.app.data.repository.qualityNumberOf
import com.namaplay.app.data.repository.qualityVariantRank
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.formatMovieLinkSizeText
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import com.namaplay.app.utils.localizeDurationDisplay
import com.namaplay.app.utils.localizeTitleDigits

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
 * کیفیت: ۴۸۰ · ۵۰۰ مگابایت، ۷۲۰ · ۹۰۰ مگابایت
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
 * into the کیفیت line exactly as it folds into the quality card:
 * there is never a separate حجم aggregate line — a size no quality
 * claimed is simply not listed, and a quality with no known size
 * stands alone. A حجم line with no parseable size (prose, not a
 * size list) keeps the یادداشت label the card shows.
 */


/**
 * Title-carrying description labels (canonical forms plus the
 * سریال/فیلم variants that survive parsing). Their values are
 * titles, not prose: a Persian title's digits localise
 * («شکار 2012» -> «شکار ۲۰۱۲») and a Latin original title stays
 * exactly as written («نام اصلی: 1917» never becomes ۱۹۱۷).
 */
internal val DESCRIPTION_TITLE_LABELS = setOf(
    "نام پارسی", "نام فارسی", "نام پارسی سریال", "نام فارسی سریال",
    "نام پارسی فیلم", "نام فارسی فیلم", "نام اصلی", "نام اصلی سریال",
    "نام اصلی فیلم", "نام", "نام فیلم", "نام سریال", "نام انیمه",
    "نام انیمیشن", "نام اثر", "سایر عناوین"
)

/**
 * One description field's value as displayed (and as copied, so
 * the two never drift): title fields via [localizeTitleDigits],
 * the مدت زمان field via [localizeDurationDisplay] («۱ ساعت و
 * ۵۰ دقیقه», never «1h ۵۰m»), everything else with the generic
 * digit localisation that preserves URLs/filenames/IDs.
 */
internal fun localizeDescriptionFieldValue(
    label: String,
    value: String,
    language: String
): String {
    // A server playback note («با پلیر vlc km mx پخش می شود»)
    // is kept, normalised to clean Persian / sensible English
    // — see normalizePlayerPlaybackNote. Whole-value match
    // only, so titles and prose are never rewritten.
    normalizePlayerPlaybackNote(value, language)?.let { return it }
    return when {
        label in DESCRIPTION_TITLE_LABELS ->
            value.localizeTitleDigits(language)
        label == "مدت زمان" -> value.localizeDurationDisplay(language)
        else -> value.localizeDigitsPreservingCodeTokens(language)
    }
}

/** Mirrors the private NOTE_LABEL in ExpandableTextComponent. */
private const val COPY_NOTE_LABEL = "یادداشت"

/**
 * A حجم field value that is a size list (the aggregate row
 * the details screen no longer shows — sizes belong on the
 * quality chips, and a size no quality claimed is not
 * listed at all): it starts with a size or a کیفیت size
 * block, is a bare number list, or carries several size
 * expressions. A prose حجم value with at most one size
 * mentioned in passing («برخی فصل ها کیفیت 480 هست») is
 * not a size list and keeps its یادداشت row.
 */
internal fun isVolumeSizeList(value: String): Boolean {
    val text = value.trim()
    if (text.isEmpty()) return false
    val sizeExpr = cachedRegex(
        """[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*""" +
            """(?:مگابایت|گیگابایت|کیلوبایت|ترابایت|بایت|MB|GB|KB|TB)""",
        RegexOption.IGNORE_CASE
    )
    val sizes = sizeExpr.findAll(text).count()
    if (sizes >= 2) return true
    if (sizes == 1 &&
        (text.first().let { Character.digit(it, 10) >= 0 } ||
            text.startsWith("کیفیت"))
    ) return true
    // Bare number list with the unit implied («500 + 900»).
    return text.any { Character.digit(it, 10) >= 0 } &&
        cachedRegex("""^[0-9۰-۹٠-٩\s+.,/٫\-–—()]+$""").matches(text)
}

/** One named external player in a server playback note. */
private val PLAYER_TOKEN_REGEX = cachedRegex(
    """(?i)vlc|وی\s*ال\s*سی|وی‌ال‌سی|km\s*player|km|کی\s*ام|""" +
        """mx\s*player|mx|ام\s*ایکس|mpc(?:-hc)?|pot\s*player|potplayer"""
)

private fun canonicalPlayerName(token: String): String =
    when (token.lowercase().replace(" ", "").replace("‌", "")) {
        "vlc", "ویالسی" -> "VLC"
        "km", "kmplayer", "کیام" -> "KM"
        "mx", "mxplayer", "امایکس" -> "MX"
        "mpc", "mpc-hc" -> "MPC"
        else -> "PotPlayer"
    }

/**
 * The player names in a note's list segment, in the
 * provider's order, deduped — or null when the segment
 * holds anything besides player names, list separators
 * and an ellipsis (prose, a quality, «لود», a negation):
 * such a note is not rewritten at all, so no meaning is
 * ever dropped or invented. A trailing «....»/«…» rides
 * along as a final «…» item, exactly as stated.
 */
private fun playerNamesIn(segment: String): List<String>? {
    val names = PLAYER_TOKEN_REGEX.findAll(segment)
        .map { canonicalPlayerName(it.value) }
        .distinct().toMutableList()
    if (names.isEmpty()) return null
    val rest = PLAYER_TOKEN_REGEX.replace(segment, " ")
    if (!cachedRegex("""^[\s،,+/و.…]*$""").matches(rest)) return null
    if ("…" in segment || ".." in segment) names += "…"
    return names
}

private fun joinPlayerNames(names: List<String>, language: String): String =
    when {
        names.size == 1 -> names[0]
        language == "fa" -> names.dropLast(1).joinToString("، ") +
            " و " + names.last()
        names.size == 2 -> names.joinToString(" and ")
        else -> names.dropLast(1).joinToString(", ") +
            " and " + names.last()
    }

/**
 * A server playback note, kept and normalised: «با پلیر
 * vlc km mx پخش می شود» and its census variants (any
 * order/case, bare or «player»-suffixed KM/MX, Persian
 * «وی ال سی», comma/space/و separators, «فیلم با …» head,
 * فقط, the imperative «حتما با وی ال سی تماشا کنید»)
 * render as clean Persian — «با پخش‌کننده‌های VLC، KM و
 * MX پخش می‌شود» — or sensible English in the EN UI.
 * Whole-value match only: a note carrying anything else
 * (لود timing, a quality, a negation, extra prose) is
 * returned as null and displays exactly as provided.
 * The note names external players only; nothing here
 * claims the internal player supports the file.
 */
internal fun normalizePlayerPlaybackNote(
    value: String,
    language: String
): String? {
    val text = value.trim().replace(cachedRegex("""\s+"""), " ")
    val declarative = cachedRegex(
        """^(?:(?:این\s+)?(?:فیلم|سریال|انیمه|انیمیشن)\s+)?""" +
            """(فقط\s+)?با\s+(?:پلیر\s+|پخش[‌\s]?کننده(?:های|ها)?\s+)?""" +
            """(.+?)\s*(?:پخش\s+می[‌\s]?شود|پخش\s+خواهد\s+شد|""" +
            """نمایش\s+می[‌\s]?یابد)\s*[.!؟]?$"""
    ).matchEntire(text)
    if (declarative != null) {
        val names = playerNamesIn(declarative.groupValues[2])
            ?: return null
        val only = declarative.groupValues[1].isNotBlank()
        val list = joinPlayerNames(names, language)
        return if (language == "fa") {
            val noun = if (names.size == 1) "پخش‌کنندهٔ"
                else "پخش‌کننده‌های"
            (if (only) "فقط " else "") +
                "با $noun $list پخش می‌شود"
        } else {
            val noun = when {
                "…" in names -> ""
                names.size == 1 -> " player"
                else -> " players"
            }
            "Plays " + (if (only) "only " else "") +
                "with the $list$noun."
        }
    }
    val imperative = cachedRegex(
        """^(?:برای\s+(?:اینکه\s+)?(?:این\s+)?""" +
            """(?:فیلم|سریال|انیمه|انیمیشن)\s+""" +
            """(?:نمایش\s+یابد|پخش\s+شود)\s+)?""" +
            """(حتماً|حتما)?\s*""" +
            """(?:برای\s+(?:تماشای|دیدن)\s+(?:این\s+)?""" +
            """(?:فیلم|سریال|انیمه|انیمیشن)\s+)?""" +
            """با\s+(?:پلیر\s+|پخش[‌\s]?کننده(?:های|ها)?\s+)?""" +
            """(.+?)\s*(?:تماشا|پخش)\s+کنید\s*[.!؟]?$"""
    ).matchEntire(text)
    if (imperative != null) {
        val names = playerNamesIn(imperative.groupValues[2])
            ?: return null
        val must = imperative.groupValues[1].isNotBlank()
        val list = joinPlayerNames(names, language)
        return if (language == "fa") {
            val noun = if (names.size == 1) "پخش‌کنندهٔ"
                else "پخش‌کننده‌های"
            (if (must) "حتماً " else "") +
                "با $noun $list تماشا کنید"
        } else {
            val noun = when {
                "…" in names -> ""
                names.size == 1 -> " player"
                else -> " players"
            }
            (if (must) "Make sure to watch" else "Watch") +
                " with the $list$noun."
        }
    }
    return null
}

/**
 * The quality card's pills, in display order (round 58 extraction:
 * this computation lived inside DescriptionQualityCard; the copy
 * builder needs the identical list, so both call here and the card
 * renders exactly what it rendered before). One chip per quality:
 * exact probed size when known, else the description's exact
 * size, else a single compatible source size, else the quality
 * alone — never an aggregate/unmatched size list.
 */
internal fun descriptionQualityPills(
    qualityField: DescriptionField?,
    pairs: List<QualitySizePair>,
    fallbackPairs: List<QualitySizePair> = emptyList(),
    exactPairs: List<QualitySizePair> = emptyList(),
    sourceQualities: List<String> = emptyList()
): List<Pair<String, QualitySize?>> {
    val tokens = parseQualityDisplayTokens(qualityField?.value)
    // Near-duplicate tokens ("720", "720 BluRay", "720p BluRay",
    // Matrix) differ only by release tag, not by codec: one pill
    // per (number + codec). Codec variants (x265 vs plain) stay
    // separate; dubbed/subtitled tracks at one quality share
    // the pill and bracket their sizes as a range below.
    fun pillKey(token: String): String {
        val number = qualityNumberOf(token) ?: token
        val codec = if (token.contains("x265", ignoreCase = true)) "x265"
        else if (token.contains("x264", ignoreCase = true)) "x264" else ""
        return "$number|$codec"
    }
    // An exact probed size is the file's real byte count: it
    // replaces the description's stated size for the same
    // pill outright, never ranges against it.
    val exactKeys = exactPairs.map { pillKey(it.token) }.toSet()
    val effectivePairs = exactPairs +
        pairs.filter { pillKey(it.token) !in exactKeys }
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
    val pairPills = effectivePairs.map { it.token to it.size }
    // Qualities the sources actually carry join the
    // description's tokens, so a quality with no known size
    // still gets its chip (quality only) even when the
    // description lists no کیفیت line at all. Teaser
    // sources never contribute a chip.
    val sourceTokens = sourceQualities
        .filter { !isTrailerQuality(it) }
        .mapNotNull {
            extractQualityTokensWithProse(it).first.firstOrNull()
        }
    val tokenPills = (tokens + sourceTokens)
        .distinctBy { normalizeQualityToken(it) }
        .filter { token ->
            effectivePairs.none {
                normalizeQualityToken(it.token) ==
                    normalizeQualityToken(token)
            }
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
                effectivePairs.none { normalizeQualityToken(it.token) == normalizeQualityToken(fallback.token) }
        }
        .map { it.token to it.size }
    // When the merge brings several distinct sizes into one
    // pill (Gran Torino: "720" 800 MB + "720 BluRay" 907 MB;
    // dubbed + subtitled exact sizes), the sizes merge into
    // a RANGE (800–907 MB) — never one track's size alone.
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

/**
 * One quality pill's text, exactly as the card shows it:
 * «۱۰۸۰ · ۱٫۹ گیگابایت» in FA (Persian digits AND unit —
 * CacheUtils alone localised only the digits, leaving the
 * Latin «GB» Jason flagged), «1080 · 1.9 GB» in EN, and
 * the quality alone when no size is known.
 */
internal fun qualityPillText(token: String, size: QualitySize?, language: String): String =
    buildString {
        append(token.localizeDigitsPreservingCodeTokens(language))
        if (size != null) {
            append(" · ")
            append(qualitySizeText(size, language))
        }
    }

/** A chip/range size with localised digits and unit. */
internal fun qualitySizeText(size: QualitySize, language: String): String =
    formatMovieLinkSizeText(
        if (size.maxBytes != null && size.maxBytes > size.bytes) {
            CacheUtils.formatSizeRange(size.bytes, size.maxBytes, language)
        } else {
            CacheUtils.formatSize(size.bytes, language)
        },
        language
    ) ?: CacheUtils.formatSize(size.bytes, language)

private val COPY_MARKUP = cachedRegex("""<[^>]+>""")
private val COPY_BREAK = cachedRegex("""(?i)<br\s*/?>""")
/** Bidi embeddings/overrides/isolates (U+202A–U+202E,
 * U+2066–U+2069) and the directional marks: display-only
 * controls that must never reach the clipboard — pasted
 * elsewhere they scramble the clean logical order the copy
 * text is built in. Content characters are untouched. */
private val COPY_BIDI_CONTROLS =
    cachedRegex("[\\u202A-\\u202E\\u2066-\\u2069\\u200E\\u200F]")

private fun stripCopyBidiControls(raw: String): String =
    COPY_BIDI_CONTROLS.replace(raw, "")

/** Strip markup leftovers and collapse whitespace; content is kept. */
private fun cleanCopyValue(raw: String): String =
    stripStrayZeroWidth(
        COPY_MARKUP.replace(
            COPY_BREAK.replace(raw, " ").replace("&nbsp;", " "),
            ""
        )
    ).let { stripCopyBidiControls(it) }
        .replace(cachedRegex("""\s+"""), " ").trim()
        .trim(':', '：', '،', ',', ';', '؛').trim()

/**
 * Prose (plot / about) as displayed: paragraph breaks kept, blank
 * runs collapsed to one, consecutive duplicate lines dropped,
 * digits localised the same way the card localises them.
 */
private fun cleanCopyProse(raw: String, language: String): String {
    val lines = raw.lines().map { line ->
        stripCopyBidiControls(
            COPY_MARKUP.replace(
                COPY_BREAK.replace(line, " ").replace("&nbsp;", " "), ""
            )
        ).trimEnd()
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
 * [fallbackPairs], [exactPairs], [sourceQualities] and
 * [sharedRange] are the same values the section computed
 * for the quality card, so the copied کیفیت line matches
 * the pills on screen — and no حجم aggregate line is
 * ever copied.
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
    exactPairs: List<QualitySizePair> = emptyList(),
    sourceQualities: List<String> = emptyList(),
    sharedRange: QualitySize? = null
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
        val value = localizeDescriptionFieldValue(
            field.label, cleanCopyValue(raw), language
        )
        if (value.isBlank()) return
        val cleanLabel = cleanCopyValue(label)
        emitLine(if (cleanLabel.isBlank()) value else "$cleanLabel: $value")
    }

    val qualityField = fields.firstOrNull { it.isQuality }
    var qualityEmitted = false
    fun emitQuality() {
        if (qualityEmitted) return
        qualityEmitted = true
        val pills = descriptionQualityPills(
            qualityField, qualityPairs, fallbackPairs,
            exactPairs, sourceQualities
        )
        val parts = pills
            .map { (token, size) -> qualityPillText(token, size, language) }
            .distinct()
            .toMutableList()
        if (sharedRange != null) {
            parts += qualitySizeText(sharedRange, language)
        }
        if (parts.isEmpty()) {
            // Nothing parseable: the card falls back to the plain
            // field value rather than dropping it — copy the same.
            if (qualityField != null) emitField(qualityField)
            return
        }
        val label = qualityField?.label?.takeIf { it.isNotBlank() } ?: "کیفیت"
        // Separator follows the UI language: Persian comma
        // in FA, Latin comma in EN («480 · 500 MB, 720 …»).
        val separator = if (language == "fa") "، " else ", "
        emitLine("$label: ${parts.joinToString(separator)}")
    }

    for (field in fields) {
        when {
            field.isQuality -> emitQuality()
            field.isVolume && isVolumeSizeList(field.value) -> {
                // No حجم aggregate line, matched or unmatched:
                // the sizes live on the quality chips (or, when
                // no quality claimed them, nowhere).
                emitQuality()
            }
            field.isVolume -> {
                // Prose حجم value: the یادداشت row the card
                // shows, after the quality chips.
                emitQuality()
                emitField(field, label = COPY_NOTE_LABEL)
            }
            else -> emitField(field)
        }
    }
    // Chips built from the sources alone (no کیفیت/حجم field
    // in the description) still copy, at the end of the
    // field list where the card shows them.
    emitQuality()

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
