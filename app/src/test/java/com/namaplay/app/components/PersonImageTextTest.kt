package com.namaplay.app.components

import com.namaplay.app.R
import com.namaplay.app.utils.DownloadImageKind
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.utils.PosterDownloadQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 132, items 3–4 — census of every person-image
 * download/save surface, fa and en:
 *
 * 3) Low volume like posters: cast card + person header stay
 *    on the shared small thumbnail with a display-box-sized
 *    Coil request (pinned in CastPersonPhotoTest);
 *    fullscreen (explicit header tap only) decodes at screen
 *    size with cache on, and the share-file decode is bounded
 *    — a large original never decodes full-size for display
 *    or sharing.
 * 4) Download/save text says تصویر دست‌اندرکار / cast &
 *    crew image, never پوستر / poster: short top-bar buttons
 *    (kind-neutral دانلود/کپی/اشتراک), enqueue toast,
 *    share-failure toast, quality-dialog titles, system
 *    download title, completion/failure toast, share-chooser
 *    title, copy label/toast. Poster callers keep the poster
 *    strings (default kind).
 */
class PersonImageTextTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private val viewer by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "FullscreenImageViewer.kt"
        )
    }
    private val downloadUtils by lazy {
        source(
            "src/main/java/com/namaplay/app/utils/DownloadUtils.kt"
        )
    }
    private val results by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "GenreResultsScreen.kt"
        )
    }
    private val en by lazy { source("src/main/res/values/strings.xml") }
    private val fa by lazy {
        source("src/main/res/values-fa/strings.xml")
    }

    /** Every person-image string: name to (en, fa) exact text. */
    private val personStrings = listOf(
        Triple(
            "person_image_download_title",
            "Cast &amp; crew image download",
            "دانلود تصویر دست‌اندرکار"
        ),
        Triple(
            "person_image_downloading",
            "Downloading cast &amp; crew image…",
            "در حال دانلود تصویر دست‌اندرکار…"
        ),
        Triple(
            "person_image_download_failed",
            "Could not download cast &amp; crew image",
            "دانلود تصویر دست‌اندرکار ممکن نشد"
        ),
        Triple(
            "person_image_downloaded",
            "Cast &amp; crew image downloaded",
            "تصویر دست‌اندرکار دانلود شد"
        ),
        Triple(
            "person_image_download_completion_failed",
            "Cast &amp; crew image download failed",
            "دانلود تصویر دست‌اندرکار ناموفق بود"
        ),
        Triple(
            "person_image_share",
            "Share cast &amp; crew image",
            "اشتراک‌گذاری تصویر دست‌اندرکار"
        ),
        Triple(
            "person_image_share_failed",
            "Could not share cast &amp; crew image",
            "اشتراک‌گذاری تصویر دست‌اندرکار ممکن نشد"
        ),
        Triple(
            "person_image_link_label",
            "Cast &amp; crew image link",
            "پیوند تصویر دست‌اندرکار"
        ),
        Triple(
            "person_image_link_copied",
            "Cast &amp; crew image link copied",
            "پیوند تصویر دست‌اندرکار کپی شد"
        ),
        Triple(
            "person_image_select_download_quality",
            "Select cast &amp; crew image quality to download",
            "انتخاب کیفیت دانلود تصویر دست‌اندرکار"
        ),
        Triple(
            "person_image_select_share_quality",
            "Select cast &amp; crew image quality to share",
            "انتخاب کیفیت اشتراک‌گذاری تصویر دست‌اندرکار"
        ),
        Triple(
            "person_image_select_copy_quality",
            "Select cast &amp; crew image quality to copy",
            "انتخاب کیفیت کپی پیوند تصویر دست‌اندرکار"
        )
    )

    @Test
    fun personImageStringsFaAndEnNeverSayPoster() {
        for ((name, enText, faText) in personStrings) {
            assertTrue(
                name,
                en.contains("<string name=\"$name\">$enText</string>")
            )
            assertTrue(
                name,
                fa.contains("<string name=\"$name\">$faText</string>")
            )
            // The census rule itself: fa names تصویر
            // دست‌اندرکاران and never پوستر; en names cast &
            // crew image and never poster.
            assertTrue(name, faText.contains("تصویر دست‌اندرکار"))
            assertFalse(name, faText.contains("پوستر"))
            assertTrue(
                name,
                enText.lowercase().contains("cast &amp; crew image")
            )
            assertFalse(name, enText.lowercase().contains("poster"))
        }
        // Poster strings are untouched for poster callers.
        assertTrue(fa.contains(
            "<string name=\"poster_downloaded\">پوستر دانلود شد</string>"
        ))
        assertTrue(en.contains(
            "<string name=\"poster_downloaded\">Poster downloaded</string>"
        ))
    }

    @Test
    fun downloadKindMappingNamesCastCrewNotPoster() {
        val cast = DownloadImageKind.CAST_CREW
        val poster = DownloadImageKind.POSTER
        assertEquals(
            R.string.person_image_download_title,
            DownloadUtils.downloadTitleRes(cast)
        )
        assertEquals(
            R.string.poster_download_title,
            DownloadUtils.downloadTitleRes(poster)
        )
        assertEquals(
            R.string.person_image_downloaded,
            DownloadUtils.downloadCompletionRes(cast, success = true)
        )
        assertEquals(
            R.string.person_image_download_completion_failed,
            DownloadUtils.downloadCompletionRes(cast, success = false)
        )
        assertEquals(
            R.string.poster_downloaded,
            DownloadUtils.downloadCompletionRes(poster, success = true)
        )
        assertEquals(
            R.string.poster_download_failed,
            DownloadUtils.downloadCompletionRes(poster, success = false)
        )
        assertEquals(
            R.string.person_image_share,
            DownloadUtils.shareTitleRes(cast)
        )
        assertEquals(
            R.string.image_share, DownloadUtils.shareTitleRes(poster)
        )
        assertEquals(
            R.string.person_image_link_label,
            DownloadUtils.copyLabelRes(cast)
        )
        assertEquals(
            R.string.link_label, DownloadUtils.copyLabelRes(poster)
        )
        assertEquals(
            R.string.person_image_link_copied,
            DownloadUtils.copyToastRes(cast)
        )
        assertEquals(
            R.string.link_copied, DownloadUtils.copyToastRes(poster)
        )
        // No cast/crew surface resolves to a poster string.
        val castRes = listOf(
            DownloadUtils.downloadTitleRes(cast),
            DownloadUtils.downloadCompletionRes(cast, true),
            DownloadUtils.downloadCompletionRes(cast, false),
            DownloadUtils.shareTitleRes(cast),
            DownloadUtils.copyLabelRes(cast),
            DownloadUtils.copyToastRes(cast)
        )
        val posterRes = listOf(
            R.string.poster_download_title,
            R.string.poster_downloaded,
            R.string.poster_download_failed,
            R.string.poster_select_share_quality,
            R.string.poster_select_copy_quality
        )
        assertTrue(castRes.none { it in posterRes })
        assertEquals(castRes.size, castRes.distinct().size)
    }

    @Test
    fun downloadUtilsUsesKindForTitleCompletionShareCopy() {
        assertTrue(downloadUtils.contains(
            ".setTitle(localizedContext.getString(downloadTitleRes(kind)))"
        ))
        assertTrue(downloadUtils.contains(
            "downloadCompletionRes(kind, success = true)"
        ))
        assertTrue(downloadUtils.contains(
            "downloadCompletionRes(kind, success = false)"
        ))
        assertTrue(downloadUtils.contains(
            "localizedString(context, shareTitleRes(kind))"
        ))
        assertTrue(downloadUtils.contains(
            "localizedString(context, copyLabelRes(kind))"
        ))
        assertTrue(downloadUtils.contains(
            "localizedString(context, copyToastRes(kind))"
        ))
        // Defaults keep every existing caller on poster text.
        assertTrue(downloadUtils.contains(
            "kind: DownloadImageKind = DownloadImageKind.POSTER"
        ))
        // Share-file decode is bounded, never full-size.
        assertTrue(downloadUtils.contains(".size(2048, 2048)"))
        assertTrue(downloadUtils.contains(".scale(Scale.FIT)"))
    }

    @Test
    fun viewerBranchesEveryPersonImageTextOnKind() {
        // Default is poster; only the person header opts in.
        assertTrue(viewer.contains(
            "kind: DownloadImageKind = DownloadImageKind.POSTER"
        ))
        assertTrue(viewer.contains(
            "val isCastCrewImage = kind == DownloadImageKind.CAST_CREW"
        ))
        // Enqueue toast + share-failure toast.
        assertTrue(viewer.contains("R.string.person_image_downloading"))
        assertTrue(viewer.contains(
            "R.string.person_image_download_failed"
        ))
        assertTrue(viewer.contains("R.string.person_image_share_failed"))
        // Quality-dialog titles for all three actions.
        assertTrue(viewer.contains(
            ".person_image_select_download_quality"
        ))
        assertTrue(viewer.contains(".person_image_select_share_quality"))
        assertTrue(viewer.contains(".person_image_select_copy_quality"))
        // Kind reaches download / share / copy themselves.
        assertTrue(viewer.contains("kind = kind"))
        assertTrue(viewer.contains(
            "DownloadUtils.copyToClipboard(context, url, kind)"
        ))
        // Top-bar buttons stay the short kind-neutral labels
        // (دانلود/کپی/اشتراک — Download/Copy link/Share):
        // no poster word on a button in either language.
        assertTrue(viewer.contains("R.string.image_download_short"))
        assertTrue(viewer.contains("R.string.copy_image_url_short"))
        assertTrue(viewer.contains("R.string.image_share_short"))
        assertTrue(fa.contains(
            "<string name=\"image_download_short\">دانلود</string>"
        ))
        assertTrue(fa.contains(
            "<string name=\"copy_image_url_short\">کپی</string>"
        ))
        assertTrue(fa.contains(
            "<string name=\"image_share_short\">اشتراک</string>"
        ))
        assertTrue(en.contains(
            "<string name=\"image_download_short\">Download</string>"
        ))
        assertTrue(en.contains(
            "<string name=\"copy_image_url_short\">Copy link</string>"
        ))
        assertTrue(en.contains(
            "<string name=\"image_share_short\">Share</string>"
        ))
        // Quality rows are kind-neutral too (کیفیت اصلی /
        // حجم کمتر — Original quality / Smaller size).
        assertTrue(fa.contains(
            "<string name=\"poster_quality_original\">کیفیت اصلی</string>"
        ))
        assertTrue(fa.contains(
            "<string name=\"poster_quality_smaller\">حجم کمتر</string>"
        ))
    }

    @Test
    fun personHeaderOptsInPosterCallersKeepDefault() {
        assertTrue(results.contains(
            "kind = DownloadImageKind.CAST_CREW"
        ))
        for (screen in listOf(
            "SingleMovieScreen.kt",
            "SingleSeriesScreen.kt",
            "DownloadsScreen.kt"
        )) {
            val text = source(
                "src/main/java/com/namaplay/app/screens/$screen"
            )
            val call = text.substringAfter("FullscreenImageViewer(")
                .substringBefore("\n                    )")
                .substringBefore("\n                        )")
                .substringBefore("\n        )")
            assertFalse(screen, call.contains("CAST_CREW"))
        }
    }

    @Test
    fun fullscreenDecodeIsScreenSizedAndCached() {
        // Reasonable fullscreen: decode/cache entry sized to
        // the screen (Fit), never the original's full size.
        assertTrue(viewer.contains(".size(viewerWidthPx, viewerHeightPx)"))
        assertTrue(viewer.contains(".scale(Scale.FIT)"))
        assertTrue(viewer.contains(
            ".memoryCachePolicy(CachePolicy.ENABLED)"
        ))
        assertTrue(viewer.contains(
            ".diskCachePolicy(CachePolicy.ENABLED)"
        ))
        assertTrue(viewer.contains("model = viewerRequest"))
        assertFalse(viewer.contains("model = imageUrl,"))
    }

    @Test
    fun personUrlsOfferNoFakeQualityChoice() {
        // Wikimedia/TVMaze person URLs carry no poster-cache
        // segment, so the viewer finds no second quality and
        // download/share/copy act directly on the shown image.
        assertNull(PosterDownloadQuality.originalUrlFor(
            "https://upload.wikimedia.org/wikipedia/commons/" +
                "a/ab/Bryan_Cranston.jpg"
        ))
        assertNull(PosterDownloadQuality.originalUrlFor(
            "https://static.tvmaze.com/uploads/images/" +
                "original_portrait/1/2345.jpg"
        ))
        // The saved file name is the person's own file name,
        // never a poster name.
        assertEquals(
            "Bryan_Cranston.jpg",
            PosterDownloadQuality.downloadFileName(
                "https://upload.wikimedia.org/wikipedia/commons/" +
                    "a/ab/Bryan_Cranston.jpg",
                original = false
            )
        )
        assertNotEquals(
            "poster.jpg",
            PosterDownloadQuality.downloadFileName(
                "https://static.tvmaze.com/uploads/images/" +
                    "original_portrait/1/2345.jpg",
                original = false
            )
        )
    }
}
