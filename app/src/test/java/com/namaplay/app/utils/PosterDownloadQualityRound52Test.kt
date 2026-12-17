package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 52, item 3 — poster download quality.
 *
 * Live-server investigation (2026-12-13): poster URLs are
 * thumbnail-cache URLs capped at 480x720, and the original file
 * genuinely exists beside them (present in 15/15 sampled posters,
 * larger in about half, identical when the source is small). No
 * other size filter exists. These tests pin the URL derivation that
 * turns a thumbnail URL into its original, and the download file
 * naming that keeps the two qualities from overwriting each other.
 */
class PosterDownloadQualityRound52Test {

    @Test
    fun posterThumbDerivesOriginal() {
        assertEquals(
            "https://server-hi-speed-iran.info/uploads/jpg/5596.jpg",
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/uploads/cache/poster_thumb/uploads/jpg/5596.jpg"
            )
        )
        assertEquals(
            "https://server-hi-speed-iran.info/uploads/jpg/3a2721475b1b7e7a1c4760696ba5ae65.jpg",
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/uploads/cache/poster_thumb/uploads/jpg/3a2721475b1b7e7a1c4760696ba5ae65.jpg"
            )
        )
    }

    @Test
    fun coverThumbDerivesOriginal() {
        assertEquals(
            "https://server-hi-speed-iran.info/uploads/jpeg/7d190cb8aace86598a96493880e23f3a.jpeg",
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/uploads/cache/cover_thumb/uploads/jpeg/7d190cb8aace86598a96493880e23f3a.jpeg"
            )
        )
    }

    @Test
    fun resolveShapeDerivesOriginal() {
        assertEquals(
            "https://server-hi-speed-iran.info/uploads/jpg/10224.jpg",
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/media/cache/resolve/cover_thumb/uploads/jpg/10224.jpg"
            )
        )
    }

    @Test
    fun nonCacheUrlsHaveNoOriginal() {
        // Already an original, an external host, and junk: no second
        // quality exists, so the viewer must not offer a choice.
        assertNull(
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/uploads/jpg/5596.jpg"
            )
        )
        assertNull(
            PosterDownloadQuality.originalUrlFor("https://example.com/poster.jpg")
        )
        assertNull(PosterDownloadQuality.originalUrlFor(""))
        assertNull(PosterDownloadQuality.originalUrlFor("not a url"))
        assertNull(
            PosterDownloadQuality.originalUrlFor(
                "https://server-hi-speed-iran.info/uploads/cache/poster_thumb/"
            )
        )
    }

    @Test
    fun fileNamesDoNotCollide() {
        val thumb =
            "https://server-hi-speed-iran.info/uploads/cache/poster_thumb/uploads/jpg/5596.jpg"
        val original = PosterDownloadQuality.originalUrlFor(thumb)!!
        assertEquals(
            "5596.jpg",
            PosterDownloadQuality.downloadFileName(thumb, original = false)
        )
        assertEquals(
            "5596-original.jpg",
            PosterDownloadQuality.downloadFileName(original, original = true)
        )
        assertEquals(
            "poster-original",
            PosterDownloadQuality.downloadFileName(
                "https://example.com/poster", original = true
            )
        )
        assertEquals(
            "image.jpg",
            PosterDownloadQuality.downloadFileName("", original = false)
        )
    }
}
