package com.namaplay.app.utils

import com.namaplay.app.data.model.Source

/**
 * Real container format of one link («MKV», «MP4», …), shown
 * beside its quality/type and size in the play/download
 * sheets. A format is only ever read from evidence, never
 * invented:
 *
 * 1. The URL path's file extension, when it is a known
 *    container («…/movie.720.mkv?token=…» -> MKV). Query and
 *    fragment are ignored — they can carry tokens that say
 *    nothing about the file — and an unknown extension
 *    («.php», «.html», a bare host) yields nothing.
 * 2. Only when the URL names no known container, the API's
 *    own `type` field, when it is exactly a known container
 *    or a known video MIME type. The URL wins over `type`:
 *    sampled sources carry a generic type that contradicts
 *    the actual file («mp4» type on a .mkv URL).
 *
 * Anything else returns null and the row shows exactly what
 * it showed before, minus the redundant link number.
 */
private val KNOWN_CONTAINER_FORMATS = setOf(
    "mkv", "mp4", "avi", "mov", "webm", "m4v", "ts", "m2ts",
    "mpg", "mpeg", "wmv", "flv", "3gp", "ogv", "ogg",
    "opus", "m3u8", "mpd"
)

private val MIME_CONTAINER_FORMATS = mapOf(
    "video/x-matroska" to "mkv",
    "video/mp4" to "mp4",
    "video/x-msvideo" to "avi",
    "video/quicktime" to "mov",
    "video/webm" to "webm",
    "video/3gpp" to "3gp",
    "video/mpeg" to "mpeg",
    "video/x-ms-wmv" to "wmv",
    "video/x-flv" to "flv",
    "application/x-mpegurl" to "m3u8",
    "application/vnd.apple.mpegurl" to "m3u8",
    "application/dash+xml" to "mpd",
    "video/mp2t" to "ts",
    "video/x-m4v" to "m4v",
    "video/ogg" to "ogv",
    "application/ogg" to "ogg",
    "audio/ogg" to "ogg",
    "audio/opus" to "opus"
)

/** Uppercase container format («MKV»), or null when unknown. */
fun sourceContainerFormat(source: Source): String? =
    containerFormatFromUrl(source.url)
        ?: containerFormatFromType(source.type)

/** Known container named by a URL path extension, uppercase. */
internal fun containerFormatFromUrl(url: String?): String? {
    val path = url?.trim()
        ?.substringBefore('?')?.substringBefore('#')
        ?.trimEnd('/')
        ?: return null
    val fileName = path.substringAfterLast('/')
        // A percent-encoded dot is still the extension dot.
        .replace("%2e", ".", ignoreCase = true)
    val extension = fileName.substringAfterLast('.', "")
        .lowercase()
    return extension.takeIf { it in KNOWN_CONTAINER_FORMATS }
        ?.uppercase()
}

/** Known container named by an API `type` value, uppercase. */
internal fun containerFormatFromType(type: String?): String? {
    val value = type?.trim()?.lowercase()?.substringBefore(';')
        ?.trim().orEmpty()
    if (value.isEmpty() || value == "unknown" || value == "null") {
        return null
    }
    val format = MIME_CONTAINER_FORMATS[value]
        ?: value.removePrefix(".").takeIf {
            it in KNOWN_CONTAINER_FORMATS
        }
    return format?.uppercase()
}

/**
 * [label] with the source's real format appended
 * («۱۰۸۰ زیرنویس · MKV», «تیزر · ۷۲۰ · MP۴»): the format's
 * digits follow the Persian-digit rule like every other
 * display digit («mp4» -> «MP۴» in FA, «MP4» in EN). A label
 * that already names the format is returned unchanged, and
 * a source with no known format adds nothing. A blank label
 * becomes just the format, so an unlabelled direct link
 * still names what it is.
 *
 * Display only: label and format are each bidi-isolated
 * ([isolateBidiSegment]) so «۷۲۰ · MKV» keeps that order
 * inside an RTL line instead of the format dragging the
 * neighbouring segment's number across the separator.
 */
fun appendSourceFormat(
    label: String,
    source: Source,
    language: String
): String {
    // A separator dangling at either end of the label («·
    // 1080», «1080 ·») must not survive into the joined text
    // or double up with the format's own separator.
    val label = label.trim().trim('·', '•', ' ').trim()
    val format = sourceContainerFormat(source) ?: return label
    val alreadyNamed = cachedRegex(
        """(?<![A-Za-z0-9])${Regex.escape(format)}(?![A-Za-z0-9])""",
        RegexOption.IGNORE_CASE
    ).containsMatchIn(label) ||
        // The FA-localised spelling («MP۴») counts as named too.
        label.contains(format.localizeDigits(language),
            ignoreCase = true)
    if (alreadyNamed) return isolateBidiSegment(label)
    val localised = format.localizeDigits(language)
    return if (label.isBlank()) isolateBidiSegment(localised)
    else joinBidiMetadataSegments(listOf(label, localised))
}

/**
 * The one format every known source agrees on, or null
 * when known formats disagree or none is known — an
 * episode row summarising several links must not name
 * one link's format as if it were every link's. A source
 * whose format is unknown does not veto the agreed one.
 */
fun sharedSourceFormat(sources: List<Source>): String? =
    sources.mapNotNull { sourceContainerFormat(it) }
        .distinct().singleOrNull()
