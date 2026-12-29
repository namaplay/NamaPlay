package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.namaplay.app.screens.DownloadsEmptyKind
import com.namaplay.app.screens.DownloadsFilterStorageGapDp
import com.namaplay.app.screens.downloadsEmptyKind
import com.namaplay.app.screens.downloadsEmptyShowsClearSearch
import java.io.File

/**
 * Round 128, item 5 — the six download-status filter labels
 * were truncated: the filter button shared one fixed row three
 * ways (`weight(1f)` + ellipsis), clipping «در حال بارگیری» /
 * "Download status" / "Downloading" in fa and en, worse at
 * large font sizes. Round 128 answered with a six-chip row;
 * round 129 reverted to ONE row (status-filter button showing
 * the selected full label beside pause/resume, tapping opens
 * the «وضعیت بارگیری» sheet with all six options) while
 * keeping round 128's no-truncation rule, empty-state,
 * terminology and storage-gap fixes. Filtering behaviour
 * itself is unchanged.
 */
class DownloadsFilterTest {

    private fun source(path: String): String {
        val candidates = listOf(
            File(path), File("app/$path"), File("../$path")
        )
        return candidates.first { it.exists() }.readText()
    }

    /** The bulk-controls + chip + label-mapping source segment. */
    private fun controlsSegment(): String {
        val screen = source(
            "src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        val start = screen.indexOf(
            "private fun DownloadsBulkControls"
        )
        val end = screen.indexOf("/** Sort disc", start)
        assertTrue(start >= 0 && end > start)
        return screen.substring(start, end)
    }

    private fun item(id: String, status: DownloadStatus) =
        DownloadItem(
            id = id,
            title = id,
            posterUrl = null,
            status = status,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = null,
            speedBytesPerSecond = null,
            etaSeconds = null,
            errorMessage = null,
            uri = null,
            sourceUrl = null,
            quality = null,
            createdAt = 0L,
            outputPath = null,
            sourceType = null,
            mediaType = null,
            fileName = "$id.mp4",
            catalogueRef = null,
            contentId = 0,
            watchedPositionMs = 0L,
            watchedDurationMs = 0L,
            watchedFinished = false
        )

    // ---- The six options, unchanged ----

    @Test
    fun sixOptionsInOrderWithStatusMapping() {
        assertEquals(
            listOf(
                DownloadStatusFilter.ALL,
                DownloadStatusFilter.DOWNLOADING,
                DownloadStatusFilter.PAUSED,
                DownloadStatusFilter.QUEUED,
                DownloadStatusFilter.COMPLETED,
                DownloadStatusFilter.FAILED
            ),
            DownloadStatusFilter.entries.toList()
        )
        assertNull(DownloadStatusFilter.ALL.status)
        assertEquals(
            DownloadStatus.DOWNLOADING,
            DownloadStatusFilter.DOWNLOADING.status
        )
        assertEquals(
            DownloadStatus.PAUSED,
            DownloadStatusFilter.PAUSED.status
        )
        assertEquals(
            DownloadStatus.QUEUED,
            DownloadStatusFilter.QUEUED.status
        )
        assertEquals(
            DownloadStatus.COMPLETED,
            DownloadStatusFilter.COMPLETED.status
        )
        assertEquals(
            DownloadStatus.FAILED,
            DownloadStatusFilter.FAILED.status
        )
    }

    @Test
    fun filteringUnchangedForEveryOption() {
        val statuses = listOf(
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PAUSED,
            DownloadStatus.QUEUED,
            DownloadStatus.COMPLETED,
            DownloadStatus.FAILED
        )
        val groups = listOf(
            DownloadGroup(
                key = "g", mediaType = null, title = "G",
                faTitle = null, posterUrl = null,
                items = statuses.mapIndexed { index, status ->
                    item("i$index", status)
                }
            )
        )
        // ALL is identity.
        assertEquals(
            groups,
            filterDownloadGroupsByStatus(
                groups, DownloadStatusFilter.ALL
            )
        )
        // Each other option keeps exactly its own status.
        for (filter in DownloadStatusFilter.entries.drop(1)) {
            val kept = filterDownloadGroupsByStatus(groups, filter)
            assertEquals(filter.name, 1, kept.size)
            assertEquals(
                filter.name,
                listOf(filter.status),
                kept.single().items.map { it.status }
            )
        }
    }

    // ---- Full labels, fa + en ----

    @Test
    fun faAndEnLabelsExact() {
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        for (label in listOf(
            "همه", "در حال بارگیری", "متوقف‌شده", "در صف",
            "تکمیل‌شده", "شکست‌خورده",
            "مکث همه", "ادامهٔ همه", "وضعیت بارگیری"
        )) {
            assertTrue(label, fa.contains(">$label</string>"))
        }
        for (label in listOf(
            "All", "Downloading", "Paused", "Queued",
            "Completed", "Failed",
            "Pause all", "Resume all", "Download status"
        )) {
            assertTrue(label, en.contains(">$label</string>"))
        }
        // Every option maps to its label resource.
        val segment = controlsSegment()
        for (res in listOf(
            "R.string.downloads_filter_all",
            "R.string.downloads_filter_downloading",
            "R.string.downloads_filter_paused",
            "R.string.downloads_filter_queued",
            "R.string.downloads_filter_completed",
            "R.string.downloads_filter_failed"
        )) {
            assertTrue(res, segment.contains(res))
        }
    }

    // ---- No truncation: one scrolling row + sheet ----

    @Test
    fun singleRowScrollsAndNothingEllipsises() {
        val segment = controlsSegment()
        // Round 129: ONE row — filter button, pause, resume —
        // no six-chip row.
        assertFalse(segment.contains("DownloadsStatusFilterChip("))
        assertEquals(
            4,
            Regex("DownloadsBulkButton\\(")
                .findAll(segment).count()
        )
        assertEquals(
            1,
            Regex("horizontalScroll\\(")
                .findAll(segment).count()
        )
        // The filter button shows the selected full label and
        // opens the sheet; all six options live in the sheet.
        assertTrue(
            segment.contains(
                "downloadsStatusFilterLabel(statusFilter)"
            )
        )
        assertTrue(segment.contains("showFilterSheet = true"))
        assertTrue(segment.contains("DownloadsStatusFilterSheet("))
        assertTrue(segment.contains("AppModalBottomSheet("))
        assertTrue(
            segment.contains(
                "DownloadStatusFilter.entries.forEach"
            )
        )
        // The truncation mechanism stays gone: no ellipsis and
        // no fixed weight split in these controls (the sheet
        // label's weight only fills its own row).
        assertFalse(segment.contains("TextOverflow.Ellipsis"))
        assertFalse(segment.contains("buttonMinWidth"))
        // Bulk-button labels are single-line, non-wrapping,
        // fully visible; height grows with font.
        assertEquals(
            1,
            Regex("softWrap = false").findAll(segment).count()
        )
        assertEquals(
            2,
            Regex("overflow = TextOverflow.Visible")
                .findAll(segment).count()
        )
        assertTrue(segment.contains("heightIn(min = 40.dp)"))
        // Picking a sheet option applies it and closes.
        assertTrue(
            segment.contains("onStatusFilterChange(option)")
        )
        assertTrue(segment.contains("showFilterSheet = false"))
    }

    // ---- Selected state clear, glass in light/dark ----

    @Test
    fun selectedOptionClearAndGlassKept() {
        val segment = controlsSegment()
        assertTrue(
            segment.contains("val selected = option == statusFilter")
        )
        // Primary fill + stronger border + semibold label.
        assertTrue(segment.contains("copy(alpha = 0.18f)"))
        assertTrue(segment.contains("copy(alpha = 0.8f)"))
        assertTrue(segment.contains("FontWeight.SemiBold"))
        // Unselected options keep the glass fill (light/dark
        // and every visual style, via the shared glassFill);
        // the sheet itself is the glass dialog surface.
        assertTrue(segment.contains("glassFill("))
        assertTrue(segment.contains("glassDialogColor()"))
        // Announced as a selected radio option, marked by
        // the ONE filled check-circle beside the label —
        // slice A removed the duplicate plain check at the
        // row's end (Jason's shot circled the extra check).
        assertTrue(segment.contains("role = Role.RadioButton"))
        assertTrue(segment.contains("Icons.Default.CheckCircle"))
        assertTrue(segment.contains("Icons.Default.RadioButtonUnchecked"))
        assertFalse(segment.contains("Icons.Default.Check,"))
        assertTrue(segment.contains("tvFocusBorder(PillShape)"))
        // A non-ALL filter marks the row button selected.
        assertTrue(
            segment.contains(
                "selected = statusFilter != DownloadStatusFilter.ALL"
            )
        )
    }

    // ---- Pause/resume functions unchanged ----

    @Test
    fun pauseResumeWiringUnchanged() {
        val segment = controlsSegment()
        assertTrue(
            segment.contains("R.string.downloads_pause_all")
        )
        assertTrue(
            segment.contains("R.string.downloads_resume_all")
        )
        assertTrue(segment.contains("enabled = canPauseAll"))
        assertTrue(segment.contains("enabled = canResumeAll"))
        assertTrue(segment.contains("onClick = onPauseAll"))
        assertTrue(segment.contains("onClick = onResumeAll"))
    }

    // ---- Round 128 screenshot fixes: empty state ----

    @Test
    fun filterOnlyEmptyNamesStatusNeverEmptyQuery() {
        // The screenshot: «تکمیل‌شده» filter, empty query,
        // nothing completed — was «دانلودی با «» پیدا نشد»
        // + «پاک کردن جستجو».
        for (filter in DownloadStatusFilter.entries.drop(1)) {
            assertEquals(
                filter.name,
                DownloadsEmptyKind.FILTER_EMPTY,
                downloadsEmptyKind(
                    downloadsEmpty = false,
                    query = "",
                    statusFilter = filter
                )
            )
            // Whitespace-only is not a search either.
            assertEquals(
                filter.name,
                DownloadsEmptyKind.FILTER_EMPTY,
                downloadsEmptyKind(
                    downloadsEmpty = false,
                    query = "   ",
                    statusFilter = filter
                )
            )
        }
        // A real query is the search state, filter or not.
        assertEquals(
            DownloadsEmptyKind.SEARCH_EMPTY,
            downloadsEmptyKind(
                false, "فیلم", DownloadStatusFilter.COMPLETED
            )
        )
        assertEquals(
            DownloadsEmptyKind.SEARCH_EMPTY,
            downloadsEmptyKind(
                false, "فیلم", DownloadStatusFilter.ALL
            )
        )
        // No query + no filter: library vs tab empty.
        assertEquals(
            DownloadsEmptyKind.NO_DOWNLOADS,
            downloadsEmptyKind(
                true, "", DownloadStatusFilter.ALL
            )
        )
        assertEquals(
            DownloadsEmptyKind.TAB_EMPTY,
            downloadsEmptyKind(
                false, "", DownloadStatusFilter.ALL
            )
        )
        // «پاک کردن جستجو» only for a real search.
        assertTrue(
            downloadsEmptyShowsClearSearch(
                DownloadsEmptyKind.SEARCH_EMPTY
            )
        )
        for (kind in listOf(
            DownloadsEmptyKind.FILTER_EMPTY,
            DownloadsEmptyKind.NO_DOWNLOADS,
            DownloadsEmptyKind.TAB_EMPTY
        )) {
            assertFalse(kind.name, downloadsEmptyShowsClearSearch(kind))
        }
        // The filter hint names the status; the search hint
        // (the only one quoting a query) is search-only.
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        assertTrue(
            fa.contains(
                "بارگیری‌ای با وضعیت «%1${'$'}s» نیست."
            )
        )
        assertTrue(
            en.contains(
                "No downloads with status \\\"%1${'$'}s\\\"."
            )
        )
        val screen = source(
            "src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        assertTrue(
            screen.contains("R.string.downloads_filter_empty_hint")
        )
        assertTrue(
            screen.contains(
                "downloadsStatusFilterLabel(statusFilter)"
            )
        )
        assertFalse(screen.contains("searching = query.isNotBlank()"))
    }

    // ---- Round 128 screenshot fixes: terminology ----

    @Test
    fun faSectionTerminologyIsBargiriVerbKept() {
        val fa = source("src/main/res/values-fa/strings.xml")
        // Section / header / search / empty / storage /
        // settings / notifications: «بارگیری‌ها» terminology.
        for (label in listOf(
            "بارگیری‌ها",
            "هنوز بارگیری‌ای نیست",
            "بارگیری‌هایی که در نما‌پلی شروع کنید " +
                "اینجا نمایش داده می‌شوند.",
            "بارگیری‌شده: %1${'$'}s",
            "%1${'$'}d بارگیری",
            "جستجو در بارگیری‌ها",
            "بارگیری‌ای با «%1${'$'}s» پیدا نشد.",
            "بارگیری‌های این بخش اینجا نمایش داده می‌شوند.",
            "اطلاعات بارگیری",
            "در حال بارگیری",
            "وضعیت بارگیری",
            "پوشه بارگیری",
            "اعلان‌های بارگیری",
            "بارگیری کامل شد"
        )) {
            assertTrue(label, fa.contains(">$label</string>"))
        }
        // The old section wording is gone.
        for (old in listOf(
            "دانلودها", "هنوز دانلودی نیست", "دانلودشده",
            "جستجو در دانلود", "اطلاعات دانلود"
        )) {
            assertFalse(old, fa.contains(old))
        }
        // Established «دانلود» verb/buttons stay exactly.
        for (label in listOf(
            "دانلود", "دانلود در نما‌پلی", "دانلود در ADM",
            "دانلود در مرورگر", "گزینه‌های دانلود",
            "دانلود قسمت"
        )) {
            assertTrue(label, fa.contains(">$label</string>"))
        }
        // English Downloads terminology unchanged.
        val en = source("src/main/res/values/strings.xml")
        for (label in listOf(
            "Downloads", "Search downloads",
            "No downloads yet", "Download info"
        )) {
            assertTrue(label, en.contains(">$label</string>"))
        }
    }

    // ---- Round 128 screenshot fixes: controls/storage gap ----

    @Test
    fun filterRowClearsStorageCardAtAnyFont() {
        // 10dp bulk-controls bottom + 4dp list top padding.
        assertEquals(14, DownloadsFilterStorageGapDp)
        val screen = source(
            "src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        val segment = controlsSegment()
        assertTrue(
            segment.contains(
                ".padding(top = 8.dp, bottom = 10.dp)"
            )
        )
        assertFalse(
            segment.contains(
                ".padding(top = 8.dp, bottom = 2.dp)"
            )
        )
        // Storage card is the list's first item under that
        // top padding; the controls row height stays intrinsic
        // (min 40dp, grows with font — no fixed height that
        // could paint over the card at large fonts).
        assertTrue(screen.contains("top = 4.dp"))
        assertTrue(
            screen.contains("item(key = \"downloads-storage\")")
        )
        assertTrue(segment.contains("heightIn(min = 40.dp)"))
        assertFalse(segment.contains(".height(40.dp)"))
    }
}
