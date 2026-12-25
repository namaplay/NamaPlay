package com.namaplay.app.downloads

import com.namaplay.app.screens.DownloadCardTapAction
import com.namaplay.app.screens.DownloadsToolbarDiscSpacingDp
import com.namaplay.app.screens.downloadCardTapAction
import com.namaplay.app.screens.downloadDetailLabelText
import com.namaplay.app.screens.downloadGroupDetailsRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 104 (Worker A) — Downloads: a colon on every
 * label:value row of the «اطلاعات دانلود» sheet, clear
 * spacing between the sort and multi-select discs, and
 * the card-tap decision (round 104: title details page;
 * swapped in round 107 — tap now opens «اطلاعات دانلود»,
 * long-press «نمایش جزئیات»; see
 * DownloadsRound107WorkerCTest for the full matrix).
 */
class DownloadsRound104WorkerATest {

    private fun item(
        id: String,
        mediaType: String? = null,
        contentId: Int = 0,
        catalogueRef: DownloadCatalogueRef? = null
    ) = DownloadItem(
        id = id,
        title = "Film",
        posterUrl = null,
        status = DownloadStatus.COMPLETED,
        progress = 1f,
        downloadedBytes = 0L,
        totalBytes = null,
        speedBytesPerSecond = null,
        etaSeconds = null,
        errorMessage = null,
        uri = null,
        mediaType = mediaType,
        catalogueRef = catalogueRef,
        contentId = contentId
    )

    private fun movieRef(id: Int) = DownloadCatalogueRef(
        mediaType = MEDIA_TYPE_MOVIE,
        contentId = id,
        title = "Film"
    )

    // ---- 1. Colon on every label:value row ----

    @Test
    fun `detail labels carry exactly one colon in fa and en`() {
        // The sheet's actual labels, both languages: the
        // colon rides the label's logical end, so bidi
        // renders «وضعیت:» with the colon at the word's
        // visual left and "Status:" at its visual right.
        for (label in listOf(
            "وضعیت", "تماشا شده", "نوع", "کیفیت", "حجم",
            "تاریخ افزودن", "تاریخ تکمیل", "منبع",
            "نام فایل", "مسیر", "ناموفق"
        )) {
            assertEquals("$label:", downloadDetailLabelText(label))
        }
        for (label in listOf(
            "Status", "Watched", "Type", "Quality", "Size",
            "Date added", "Date completed", "Source",
            "File name", "Path", "Failed"
        )) {
            assertEquals("$label:", downloadDetailLabelText(label))
        }
    }

    @Test
    fun `detail label colon is never doubled or lone`() {
        // A string that later gains its own colon (or stray
        // spaces) is normalised to exactly one.
        assertEquals("Status:", downloadDetailLabelText("Status:"))
        assertEquals("Status:", downloadDetailLabelText("Status::"))
        assertEquals("Status:", downloadDetailLabelText(" Status : "))
        assertEquals("وضعیت:", downloadDetailLabelText("وضعیت:"))
        // No label, no lone colon.
        assertEquals("", downloadDetailLabelText(""))
        assertEquals("", downloadDetailLabelText("  "))
    }

    // ---- 2. Sort / multi-select disc spacing ----

    @Test
    fun `toolbar discs have clear spacing in every style`() {
        // Round 103's 10dp still read as touching in the
        // glass / neon-glass styles; round 104 is a clear
        // 16dp. It is one layout constant with no visual-
        // style branch, so DEFAULT/glass/neon all get it.
        assertEquals(16, DownloadsToolbarDiscSpacingDp)
        assertTrue(DownloadsToolbarDiscSpacingDp > 10)
    }

    // ---- 3. Card tap opens «اطلاعات دانلود» (round 107) ----

    @Test
    fun `card tap opens info sheet single expands multi`() {
        // Round 107 swap: a single card's tap is its
        // «اطلاعات دانلود» sheet; the sheet is per-download,
        // so a multi header expands/collapses to its rows
        // (like its chevron) and each row tap opens its own.
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadCardTapAction(
                selectionMode = false,
                isSingle = true
            )
        )
        assertEquals(
            DownloadCardTapAction.TOGGLE_EXPANDED,
            downloadCardTapAction(
                selectionMode = false,
                isSingle = false
            )
        )
    }

    @Test
    fun `selection mode card taps never navigate`() {
        // Preserved exactly through the swap: single card
        // toggles its pick, multi card expands/collapses
        // to reach its rows.
        assertEquals(
            DownloadCardTapAction.TOGGLE_SELECTION,
            downloadCardTapAction(
                selectionMode = true,
                isSingle = true
            )
        )
        assertEquals(
            DownloadCardTapAction.TOGGLE_EXPANDED,
            downloadCardTapAction(
                selectionMode = true,
                isSingle = false
            )
        )
    }

    @Test
    fun `group details route uses first identified download`() {
        // A legacy title-grouped card mixing identified and
        // unidentified downloads still opens the title.
        assertEquals(
            "single_movie/7",
            downloadGroupDetailsRoute(
                listOf(
                    item("a"),
                    item(
                        "b",
                        mediaType = MEDIA_TYPE_MOVIE,
                        catalogueRef = movieRef(7)
                    )
                )
            )
        )
        // A series download without season/episode ids
        // still carries its series id.
        assertEquals(
            "single_series/9",
            downloadGroupDetailsRoute(
                listOf(
                    item(
                        "c",
                        mediaType = MEDIA_TYPE_SERIES,
                        contentId = 9
                    )
                )
            )
        )
        // Nothing identified: no route, the long-press
        // falls back (info sheet / select-group).
        assertNull(
            downloadGroupDetailsRoute(
                listOf(item("d"), item("e", contentId = 7))
            )
        )
        assertNull(downloadGroupDetailsRoute(emptyList()))
    }
}
