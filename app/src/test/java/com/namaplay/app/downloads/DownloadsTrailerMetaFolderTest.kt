package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 102 (Worker A) — Downloads fixes: teaser/trailer is
 * not counted or labelled as a quality, bidi-isolated meta
 * segments (the count stays with «دانلود»), and open-folder
 * targets (Download/NamaPlay itself, Movies/Series subfolder
 * for one download, never the phone Downloads root).
 */
class DownloadsTrailerMetaFolderTest {

    private fun item(
        id: String,
        quality: String? = null,
        mediaType: String? = MEDIA_TYPE_MOVIE,
        title: String = "Film"
    ) = DownloadItem(
        id = id,
        title = title,
        posterUrl = null,
        status = DownloadStatus.COMPLETED,
        progress = 1f,
        downloadedBytes = 0L,
        totalBytes = null,
        speedBytesPerSecond = null,
        etaSeconds = null,
        errorMessage = null,
        uri = null,
        sourceUrl = null,
        quality = quality,
        createdAt = 0L,
        outputPath = null,
        sourceType = null,
        mediaType = mediaType,
        fileName = "$id.mp4",
        catalogueRef = null
    )

    // ---- Teaser/trailer is not a quality ----

    @Test
    fun `trailer kind from quality label in both languages`() {
        assertEquals(
            DownloadTrailerKind.TEASER, downloadTrailerKind("تیزر")
        )
        assertEquals(
            DownloadTrailerKind.TEASER, downloadTrailerKind("تیزر 720")
        )
        assertEquals(
            DownloadTrailerKind.TRAILER, downloadTrailerKind("تریلر")
        )
        assertEquals(
            DownloadTrailerKind.TRAILER,
            downloadTrailerKind("Trailer 1080p")
        )
        assertEquals(
            DownloadTrailerKind.TEASER, downloadTrailerKind("TEASER")
        )
        assertNull(downloadTrailerKind("1080p"))
        assertNull(downloadTrailerKind("720p دوبله"))
        assertNull(downloadTrailerKind(null))
        assertNull(downloadTrailerKind(""))
        // A word merely containing the letters is not a preview.
        assertNull(downloadTrailerKind("teasers-cut"))
    }

    @Test
    fun `group counts qualities and previews separately`() {
        val group = groupDownloads(
            listOf(
                item("a", quality = "1080p"),
                item("b", quality = "720p"),
                item("c", quality = "تیزر"),
                item("d", quality = "Trailer")
            )
        ).single()
        assertEquals(2, group.qualityCount)
        assertEquals(1, group.teaserCount)
        assertEquals(1, group.trailerCount)
        assertEquals(4, group.items.size)
    }

    @Test
    fun `preview-only group has no qualities`() {
        val group = groupDownloads(
            listOf(item("a", quality = "تیزر 720"))
        ).single()
        assertEquals(0, group.qualityCount)
        assertEquals(1, group.teaserCount)
        assertTrue(isDownloadTrailer(group.items.single()))
        assertFalse(isDownloadTrailer(item("b", quality = "720p")))
    }

    @Test
    fun `quality text without the preview word keeps resolution`() {
        assertEquals("720", downloadQualityWithoutTrailerWord("تیزر 720"))
        assertEquals(
            "1080p", downloadQualityWithoutTrailerWord("Trailer 1080p")
        )
        assertNull(downloadQualityWithoutTrailerWord("تیزر"))
        assertNull(downloadQualityWithoutTrailerWord("Trailer"))
        // Real qualities pass through untouched.
        assertEquals("1080p", downloadQualityWithoutTrailerWord("1080p"))
        assertNull(downloadQualityWithoutTrailerWord(null))
        assertNull(downloadQualityWithoutTrailerWord("  "))
    }

    @Test
    fun `preview is findable by either word in either language`() {
        val teaser = item("a", quality = "تیزر")
        assertTrue(downloadMatchesSearch(teaser, "trailer"))
        assertTrue(downloadMatchesSearch(teaser, "تریلر"))
        assertTrue(downloadMatchesSearch(teaser, "teaser"))
        val quality = item("b", quality = "1080p")
        assertFalse(downloadMatchesSearch(quality, "trailer"))
    }

    // ---- Bidi-safe meta segments ----

    @Test
    fun `meta parts are bidi isolated so counts stay with words`() {
        val joined = joinDownloadMetaParts(
            listOf("دانلودشده: ۱٫۳ GB", "۳ دانلود")
        )
        assertEquals(
            "\u2068دانلودشده: ۱٫۳ GB\u2069 · \u2068۳ دانلود\u2069", joined
        )
        // Round 103: FSI (U+2068), not LRI — a Persian
        // segment keeps its RTL base (percent sign side).
        assertEquals("\u2068x\u2069", bidiIsolate("x"))
        // Blank parts never leave a dangling separator.
        assertEquals("\u2068a\u2069", joinDownloadMetaParts(listOf("a", "", " ")))
        assertEquals("", joinDownloadMetaParts(emptyList()))
    }

    // ---- Notification permission (contextual request) ----

    @Test
    fun `notification permission asked only in context`() {
        // Enabled in app + active download + Android 13+ +
        // grant missing: ask (the round-102 diagnosis — this
        // was never asked for downloads at all).
        assertTrue(
            shouldRequestDownloadNotificationPermission(
                sdkInt = 33,
                notificationsEnabledInApp = true,
                permissionGranted = false,
                hasActiveDownload = true
            )
        )
        // Already granted, turned off in-app, nothing active,
        // or pre-13 (no runtime permission): never ask.
        assertFalse(
            shouldRequestDownloadNotificationPermission(
                35, true, permissionGranted = true, true
            )
        )
        assertFalse(
            shouldRequestDownloadNotificationPermission(
                35, notificationsEnabledInApp = false, false, true
            )
        )
        assertFalse(
            shouldRequestDownloadNotificationPermission(
                35, true, false, hasActiveDownload = false
            )
        )
        assertFalse(
            shouldRequestDownloadNotificationPermission(
                32, true, false, true
            )
        )
    }

    // ---- Open-folder targets ----

    @Test
    fun `storage card opens NamaPlay, item opens its subfolder`() {
        assertEquals(
            "Download/NamaPlay",
            downloadFolderRelativePath(MEDIA_TYPE_MOVIE, false)
        )
        assertEquals(
            "Download/NamaPlay",
            downloadFolderRelativePath(null, false)
        )
        assertEquals(
            "Download/NamaPlay/Movies",
            downloadFolderRelativePath(MEDIA_TYPE_MOVIE, true)
        )
        assertEquals(
            "Download/NamaPlay/Series",
            downloadFolderRelativePath(MEDIA_TYPE_SERIES, true)
        )
        // Unknown type: the NamaPlay root, where its file is —
        // never the phone's Downloads root.
        assertEquals(
            "Download/NamaPlay",
            downloadFolderRelativePath(null, true)
        )
    }

    @Test
    fun `folder document id is the external storage path`() {
        assertEquals(
            "primary:Download/NamaPlay",
            downloadFolderDocumentId("Download/NamaPlay")
        )
        assertEquals(
            "primary:Download/NamaPlay/Movies",
            downloadFolderDocumentId("Download/NamaPlay/Movies")
        )
    }

    @Test
    fun `recorded parent path wins, foreign paths do not`() {
        assertEquals(
            "Download/NamaPlay/Movies",
            downloadParentRelativePath(
                "Download/NamaPlay/Movies/Film.mp4"
            )
        )
        assertEquals(
            "Download/NamaPlay/Series",
            downloadParentRelativePath(
                "Download/NamaPlay/Series/Episode.mp4"
            )
        )
        assertEquals(
            "Download/NamaPlay",
            downloadParentRelativePath("Download/NamaPlay/Old.mp4")
        )
        // SAF labels, absolute app paths and other folders are
        // not guessed into a NamaPlay subfolder.
        assertNull(downloadParentRelativePath("MyFolder/Movies/F.mp4"))
        assertNull(
            downloadParentRelativePath(
                "/storage/emulated/0/Android/data/x/Download/" +
                    "NamaPlay/Movies/F.mp4"
            )
        )
        assertNull(downloadParentRelativePath("Download/Other/F.mp4"))
        assertNull(downloadParentRelativePath(null))
        assertNull(downloadParentRelativePath(""))
    }
}
