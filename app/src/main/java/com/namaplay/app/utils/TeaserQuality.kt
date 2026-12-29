package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.isTrailerQuality

/**
 * A numberless source label's numeric quality, shown only
 * when it is actually known.
 *
 * The source label is often just «تیزر» — or a server track,
 * «(سرور سریع)» — with no number. When
 * the label itself carries one («تیزر 720») it already renders
 * through [formatQuality] and nothing is added. When it does
 * not, the file URL is the only remaining reliable witness:
 * an explicit "720p" token, a WxH dimension ("1280x720"), or
 * a bare known-quality token in the file name
 * ("teaser.720.mkv"). Anything else — a year, an id, "HD"
 * with no number, two different quality tokens — yields null
 * and the label stays exactly as the provider wrote it. A
 * resolution is never invented.
 *
 * When neither witness names one, a teaser's real quality
 * is read from the file's own header instead
 * ([TeaserQualityProbe]: MP4 `tkhd` / MKV PixelWidth x
 * PixelHeight, bounded and cached by the full link). A
 * standard height renders as that quality («تیزر · ۷۲۰»);
 * a non-standard frame (a cropped 1280x536) renders as its
 * actual dimensions rather than a standard quality it is
 * not. A failed probe shows nothing extra.
 */

/** A video frame's real pixel dimensions, as its header states. */
data class VideoDimensions(val width: Int, val height: Int)

/**
 * [VideoDimensions] when both sides are sane for a real
 * video frame, else null — parse noise, an audio track's
 * 0x0 `tkhd`, or a corrupt cache entry never counts.
 */
internal fun saneVideoDimensions(
    width: Int,
    height: Int
): VideoDimensions? {
    if (width !in 16..16_384 || height !in 16..16_384) {
        return null
    }
    // Portrait and ultrawide are real; a 100:1 sliver is not.
    val ratio = width.toDouble() / height.toDouble()
    if (ratio < 0.1 || ratio > 10.0) return null
    return VideoDimensions(width, height)
}

private val KNOWN_RESOLUTIONS =
    setOf(144, 240, 360, 480, 540, 576, 720, 1080, 1440, 2160)

private val LABEL_NUMBER = cachedRegex("""[0-9۰-۹٠-٩]+""")

/** Numeric quality named by a label («تیزر ۷۲۰» -> 720), or null. */
internal fun labelResolution(label: String?): Int? {
    if (label.isNullOrBlank()) return null
    for (run in LABEL_NUMBER.findAll(label)) {
        val number = run.value.map { Character.digit(it, 10) }
            .joinToString("").toIntOrNull() ?: continue
        if (number in KNOWN_RESOLUTIONS) return number
    }
    val lower = label.lowercase()
    return when {
        "4k" in lower || "uhd" in lower -> 2160
        else -> null
    }
}

/**
 * Resolution reliably named by a file URL, or null. Only the
 * path is read (query/fragment can carry ids and tokens that
 * say nothing about the file), and conflicting tokens are
 * ambiguous, hence null.
 */
internal fun urlResolution(url: String?): Int? {
    if (url.isNullOrBlank()) return null
    val withoutQuery = url.substringBefore('?').substringBefore('#')
    // Host names say nothing about the file either.
    val path = if ("://" in withoutQuery) {
        withoutQuery.substringAfter("://").substringAfter('/', "")
    } else {
        withoutQuery
    }
    val found = linkedSetOf<Int>()

    // WxH dimensions ("1280x720", "1920X1080"): the height is
    // the quality number, when it is a known one.
    for (match in cachedRegex("""(?<![0-9])([0-9]{3,4})[xX]([0-9]{3,4})(?![0-9])""")
        .findAll(path)) {
        val height = match.groupValues[2].toIntOrNull() ?: continue
        if (height in KNOWN_RESOLUTIONS) found += height
    }
    // Explicit "<N>p" tokens anywhere in the path ("720p/",
    // "teaser720p.mkv"): the p suffix makes it a resolution,
    // not an id or a year.
    for (match in cachedRegex(
        """(?<![0-9])(144|240|360|480|540|576|720|1080|1440|2160)[pP](?![0-9])"""
    ).findAll(path)) {
        match.groupValues[1].toIntOrNull()?.let { found += it }
    }
    // A bare known-quality token in the file name only
    // ("teaser.720.mkv", "trailer-1080.mp4"): a bare number in
    // a folder is as likely an id, so folders never count.
    val fileName = path.substringAfterLast('/')
    for (token in fileName.split(cachedRegex("""[^A-Za-z0-9]+"""))) {
        val number = token.toIntOrNull() ?: continue
        if (number in KNOWN_RESOLUTIONS) found += number
    }
    return found.singleOrNull()
}

/**
 * True when a quality label names a server track rather than a
 * resolution («(سرور سریع)», «سرور دوم», "fast server"). Such a
 * label often carries no numeric quality at all, so neither the
 * description's per-quality sizes nor the label itself can say
 * what quality/size the link is — the two facts Jason found
 * missing on fast-server movie links.
 */
fun isServerQualityLabel(quality: String?): Boolean {
    val label = quality?.trim().orEmpty()
    if (label.isEmpty()) return false
    return "سرور" in label ||
        cachedRegex("""(?i)(?<![a-z])server(?![a-z])""")
            .containsMatchIn(label)
}

/**
 * True when a teaser's quality is still unknown after the
 * label and the URL, so the file header is worth probing
 * ([TeaserQualityProbe]). A label/URL quality always wins
 * and is never re-probed or overridden.
 */
internal fun needsTeaserQualityProbe(source: Source): Boolean =
    source.url.isNotBlank() &&
        isTrailerQuality(source.quality) &&
        labelResolution(source.quality) == null &&
        urlResolution(source.url) == null

/**
 * A probed frame's quality text: a standard height is the
 * quality («۷۲۰»); any other frame states its actual
 * dimensions («۱۲۸۰×۵۳۶») instead of inventing the nearest
 * standard quality. Digits localise like every other
 * quality number.
 */
internal fun teaserDimensionsText(
    dimensions: VideoDimensions,
    language: String
): String = if (dimensions.height in KNOWN_RESOLUTIONS) {
    dimensions.height.toString().localizeDigits(language)
} else {
    "${dimensions.width}×${dimensions.height}"
        .localizeDigits(language)
}

/**
 * Display label for a source's quality: [formatQuality], plus
 * "· <N>" when the label has no number but the URL reliably
 * names one — for a teaser/trailer («تیزر · ۷۲۰») and for a
 * server track («(سرور سریع) · ۷۲۰»), the two label shapes that
 * arrive numberless. A teaser with no number in either gains
 * its probed header quality instead ([probedDimensions], or
 * the [TeaserQualityProbe] cache when the caller did not
 * resolve one, so every surface that renders this label —
 * card, dialogs, Downloads — shows it once known). Every
 * other source — and any source with no reliable resolution
 * anywhere — renders exactly as before; a resolution is
 * never invented.
 */
fun formatSourceQualityLabel(
    source: Source,
    language: String,
    probedDimensions: VideoDimensions? = null
): String {
    val label = formatQuality(source.quality, language)
    if (!isTrailerQuality(source.quality) &&
        !isServerQualityLabel(source.quality)
    ) return label
    if (labelResolution(source.quality) != null) return label
    val resolution = urlResolution(source.url)
    if (resolution != null) {
        val number = resolution.toString()
            .localizeDigits(language)
        return if (label.isBlank()) number else "$label · $number"
    }
    if (!isTrailerQuality(source.quality)) return label
    val dimensions = probedDimensions
        ?: TeaserQualityProbe.peek(source.url)
        ?: return label
    val text = teaserDimensionsText(dimensions, language)
    return if (label.isBlank()) text else "$label · $text"
}
