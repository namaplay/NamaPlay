package com.namaplay.app.utils

/**
 * Round 52, item 3 — poster download quality. Jason asked whether
 * tapping دانلود in the full-screen poster view could offer quality
 * selection, and the standing rule is: only if the source really
 * serves multiple sizes — never decorative options.
 *
 * Investigation (2026-12-13, live server): every poster `image` URL
 * the API returns is a thumbnail-cache URL of the form
 * `https://server-hi-speed-iran.info/uploads/cache/poster_thumb/uploads/jpg/<name>.jpg`
 * (43,872 sampled catalogue URLs, all this shape). The thumbnail is
 * capped at 480x720. The original file genuinely exists at
 * `https://server-hi-speed-iran.info/uploads/jpg/<name>.jpg`: in a
 * 15-poster live sample the original was present every time and
 * genuinely larger in about half the cases (e.g. 1280x1486 / 430 KB
 * vs the 480x720 / 49 KB thumbnail; 667x1000 / 133 KB vs 43 KB);
 * when the source artwork is itself at most 480px wide, thumbnail and
 * original are the identical file. No other cache filter exists
 * (poster_large/medium/small/full/original, large/medium/small/thumb/
 * full all 404) — so exactly two real qualities exist: thumbnail and
 * original, and the viewer probes both sizes before offering the
 * choice so identical files never present a fake option.
 *
 * Pure URL math, unit-testable on the JVM.
 */
object PosterDownloadQuality {

    /**
     * The original-file URL for a thumbnail-cache [imageUrl], or null
     * when the URL has no recognised cache segment (then there is no
     * second quality to offer and the viewer downloads as before).
     *
     * Recognised shapes (LiipImagine-style):
     * - `…/uploads/cache/poster_thumb/uploads/jpg/<name>.jpg`
     * - `…/uploads/cache/cover_thumb/uploads/jpeg/<name>.jpeg`
     * - `…/media/cache/resolve/cover_thumb/uploads/jpg/<name>.jpg`
     * In each, everything after the filter segment is the original
     * path on the same host.
     */
    fun originalUrlFor(imageUrl: String): String? {
        val url = imageUrl.trim()
        val schemeEnd = url.indexOf("://")
        if (schemeEnd < 0) return null
        val pathStart = url.indexOf('/', schemeEnd + 3)
        if (pathStart < 0) return null
        val origin = url.substring(0, pathStart)
        val segments = url.substring(pathStart + 1)
            .split('/')
            .filter { it.isNotEmpty() }
        val cacheIndex = segments.indexOf("cache")
        if (cacheIndex < 0) return null
        var filterIndex = cacheIndex + 1
        // /media/cache/resolve/<filter>/… carries an extra segment.
        if (segments.getOrNull(filterIndex) == "resolve") filterIndex++
        // Skip the filter name itself; the rest is the original path.
        val originalSegments = segments.drop(filterIndex + 1)
        if (originalSegments.isEmpty()) return null
        val original = origin + "/" + originalSegments.joinToString("/")
        return original.takeIf { it != url }
    }

    /**
     * Round 53, item 4: whether the «کیفیت اصلی» / «حجم کمتر» choice is
     * real and must be offered (download, share and copy all use this
     * same decision). Both sizes probed and the original no bigger
     * than the thumbnail means both URLs serve the identical file —
     * act directly, never present a fake choice. Any other outcome
     * offers the choice: a genuinely bigger original (sizes shown),
     * or a failed/partial probe (rows shown without the unknown
     * sizes, exactly as round 52's download picker behaved).
     */
    fun shouldOfferQualityChoice(originalBytes: Long?, thumbBytes: Long?): Boolean {
        if (originalBytes != null && thumbBytes != null &&
            originalBytes <= thumbBytes
        ) {
            return false
        }
        return true
    }

    /**
     * File name for a poster download. Thumbnail and original share a
     * basename on the server, so the original gets an `-original`
     * suffix — downloading both qualities must not overwrite one file
     * with the other in Pictures/NamaPlay.
     */
    fun downloadFileName(imageUrl: String, original: Boolean): String {
        val base = imageUrl.trim()
            .substringBefore('?')
            .substringAfterLast('/')
            .takeIf { it.isNotBlank() }
            ?: "image.jpg"
        if (!original) return base
        val dot = base.lastIndexOf('.')
        return if (dot > 0) {
            base.substring(0, dot) + "-original" + base.substring(dot)
        } else {
            "$base-original"
        }
    }
}
