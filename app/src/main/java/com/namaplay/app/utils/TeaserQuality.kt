package com.namaplay.app.utils

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.isTrailerQuality

/**
 * Round 122 — a teaser/trailer's numeric quality, shown only
 * when it is actually known.
 *
 * The source label is often just «تیزر» with no number. When
 * the label itself carries one («تیزر 720») it already renders
 * through [formatQuality] and nothing is added. When it does
 * not, the file URL is the only remaining reliable witness:
 * an explicit "720p" token, a WxH dimension ("1280x720"), or
 * a bare known-quality token in the file name
 * ("teaser.720.mkv"). Anything else — a year, an id, "HD"
 * with no number, two different quality tokens — yields null
 * and the label stays exactly as the provider wrote it. A
 * resolution is never invented.
 */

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
 * Display label for a source's quality: [formatQuality], plus
 * "· <N>" for a teaser/trailer whose label has no number but
 * whose URL reliably names one («تیزر · ۷۲۰»). Every other
 * source — and a teaser with no reliable resolution anywhere
 * — renders exactly as before.
 */
fun formatSourceQualityLabel(source: Source, language: String): String {
    val label = formatQuality(source.quality, language)
    if (!isTrailerQuality(source.quality)) return label
    if (labelResolution(source.quality) != null) return label
    val resolution = urlResolution(source.url) ?: return label
    val number = resolution.toString().localizeDigits(language)
    return if (label.isBlank()) number else "$label · $number"
}
