package com.namaplay.app.downloads

import androidx.compose.ui.text.style.TextAlign
import com.namaplay.app.screens.DownloadCardActionHeightDp
import com.namaplay.app.screens.FavoritesHeaderLogic
import com.namaplay.app.screens.downloadDetailValueAlign
import com.namaplay.app.screens.downloadsHeaderCollapsed
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 105 (Worker A) — Settings Downloads spacing,
 * Downloads tabs+search collapse, the literal «null»
 * quality on episode cards, one-row compact card buttons,
 * «اطلاعات دانلود» start-aligned values, and Favourites
 * tabs+chips collapsing together.
 */
class DownloadsHeaderCollapseTest {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    // ---- 1. Settings: concurrent selector / Wi-Fi-only ----

    @Test
    fun settingsDownloadsRowsHaveClearSpacing() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "SettingsScreen.kt"
        )
        val concurrent = screen.indexOf(
            "settings_downloads_concurrent_title"
        )
        val wifi = screen.indexOf("settings_downloads_wifi_title")
        assertTrue(concurrent in 0 until wifi)
        // A spacer sits between the 1|2|3 selector and the
        // Wi-Fi-only toggle row (was 3dp, read as touching),
        // and one above the concurrent block too.
        val between = screen.substring(concurrent, wifi)
        assertTrue(
            between.contains(
                "Spacer(modifier = Modifier.height(7.dp))"
            )
        )
        val before = screen.substring(
            0, screen.indexOf(
                "settings_downloads_concurrent_title"
            )
        )
        assertTrue(
            before.takeLast(2000).contains(
                "Spacer(modifier = Modifier.height(7.dp))"
            )
        )
    }

    // ---- 2. Downloads tabs+search collapse ----

    @Test
    fun downloadsHeaderCollapsesOnlyWhenScrollableOnPhone() {
        assertTrue(
            downloadsHeaderCollapsed(
                collapseStateCollapsed = true,
                isTv = false,
                hasDownloads = true,
                hasDisplayed = true
            )
        )
        // Not collapsed by scroll: stays.
        assertFalse(downloadsHeaderCollapsed(false, false, true, true))
        // TV focus may sit in tabs/search: never collapses.
        assertFalse(downloadsHeaderCollapsed(true, true, true, true))
        // Empty / search-empty: header (and its search) stays.
        assertFalse(downloadsHeaderCollapsed(true, false, false, true))
        assertFalse(downloadsHeaderCollapsed(true, false, true, false))
    }

    @Test
    fun scrollDownCollapsesAndScrollUpOrTopRestores() {
        // The shared Favourites hysteresis both screens use.
        val threshold = 100f
        var state = FavoritesHeaderLogic.CollapseState()
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 0f, atTop = true,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
        // Steady scroll down past the threshold collapses.
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 60f, atTop = false,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 130f, atTop = false,
            thresholdPx = threshold
        )
        assertTrue(state.collapsed)
        // A short scroll up does not flap it back…
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 90f, atTop = false,
            thresholdPx = threshold
        )
        assertTrue(state.collapsed)
        // …a full threshold up restores it.
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 10f, atTop = false,
            thresholdPx = threshold
        )
        // (90 -> 10 is 80px up after the earlier 40px: the
        // accumulation passed the threshold on the way.)
        assertFalse(state.collapsed)
        // Collapse again, then jumping to the top restores
        // at once, whatever the accumulation.
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 200f, atTop = false,
            thresholdPx = threshold
        )
        assertTrue(state.collapsed)
        state = FavoritesHeaderLogic.onScroll(
            state, positionPx = 0f, atTop = true,
            thresholdPx = threshold
        )
        assertFalse(state.collapsed)
    }

    @Test
    fun downloadsTabsAndSearchShareOneCollapse() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        // One AnimatedVisibility wraps BOTH rows.
        val animated = screen.indexOf("visible = !headerCollapsed")
        val tabs = screen.indexOf("DownloadsTabs(", animated)
        val toolbar = screen.indexOf("DownloadsToolbar(", animated)
        assertTrue(animated >= 0)
        assertTrue(tabs in (animated + 1) until toolbar)
    }

    // ---- 3. No literal «null» quality ----

    @Test
    fun unnamedQualityIsNoLabelAtAll() {
        for (unnamed in listOf(
            null, "", "  ", "null", "Null", "NULL", " null ",
            "Unknown", "unknown", " UNKNOWN "
        )) {
            assertNull(
                "quality=$unnamed",
                downloadQualityLabel(unnamed)
            )
        }
        // Real labels survive, trimmed only.
        assertEquals("1080p", downloadQualityLabel(" 1080p "))
        assertEquals(
            "1080 زیرنویس",
            downloadQualityLabel("1080 زیرنویس")
        )
        assertEquals("تیزر 720", downloadQualityLabel("تیزر 720"))
        // A preview whose rest is the unnamed word keeps
        // just its kind word; a bare «null» is no trailer.
        assertNull(downloadQualityWithoutTrailerWord("null"))
        assertEquals(
            "720", downloadQualityWithoutTrailerWord("تیزر 720")
        )
        assertNull(downloadTrailerKind("null"))
    }

    @Test
    fun unnamedQualityDuplicatesOnlyUnnamed() {
        val existing = DownloadRecord(
            id = "a",
            title = "Series S01E01",
            url = "https://example.com/e1.mkv",
            quality = "null",
            fileName = "e1.mkv",
            mimeType = "video/x-matroska",
            status = DownloadStatus.PAUSED
        )
        // Same episode, quality now honestly unnamed: still
        // the same download (blocked), not a second copy.
        assertNotNull(
            findDuplicateDownload(
                listOf(existing), "Series S01E01", null, null
            )
        )
        assertNotNull(
            findDuplicateDownload(
                listOf(existing), "Series S01E01", "Unknown", null
            )
        )
        // A named quality is a different download.
        assertNull(
            findDuplicateDownload(
                listOf(existing), "Series S01E01", "720p", null
            )
        )
        assertEquals("", normalizeDownloadQuality("null"))
        assertEquals("1080p", normalizeDownloadQuality(" 1080P "))
    }

    @Test
    fun qualityDisplaysGoThroughTheCleanLabel() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        // Row label, episode line, details fact and
        // play-options subtitle all read the display label
        // (fast-server labels gain their numeric quality
        // from the URL there); no raw quality print. The
        // display label itself gates on the cleaned label,
        // so an unnamed quality still shows nothing.
        assertEquals(
            4,
            screen.split("downloadQualityDisplayLabel(").size - 1
        )
        val logic = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadsListLogic.kt"
        )
        assertTrue(
            logic.contains(
                "val label = downloadQualityLabel(quality)" +
                    " ?: return null"
            )
        )
        assertFalse(screen.contains("item.quality.localizeDigits"))
        assertFalse(screen.contains("!item.quality.isNullOrBlank()"))
        // Enqueue and stored-record healing clean it too, so
        // new and old records alike never carry the word.
        val manager = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadManager.kt"
        )
        assertTrue(manager.contains("downloadQualityLabel(quality)"))
        val store = sourceText(
            "app/src/main/java/com/namaplay/app/downloads/" +
                "DownloadStore.kt"
        )
        assertTrue(store.contains("downloadQualityLabel("))
    }

    // ---- 4. One-row compact card buttons ----

    @Test
    fun cardActionsAreOneCompactRowWithShortCancel() {
        assertEquals(36, DownloadCardActionHeightDp)
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        // No wrapping FlowRow for card actions any more.
        assertFalse(screen.contains("FlowRow("))
        // Equal shares of one row, compact auto-fit buttons.
        assertTrue(screen.contains("compact = true"))
        assertTrue(screen.contains("AutoFitSingleLineText("))
        // The button reads the short cancel label; the full
        // «لغو دانلود» / "Cancel download" stays in the ⋮ menu.
        assertTrue(
            screen.contains("R.string.downloads_cancel_short")
        )
        assertTrue(screen.contains("R.string.downloads_cancel,"))
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText(
            "app/src/main/res/values-fa/strings.xml"
        )
        assertTrue(
            en.contains(
                "<string name=\"downloads_cancel_short\">" +
                    "Cancel</string>"
            )
        )
        assertTrue(
            fa.contains(
                "<string name=\"downloads_cancel_short\">" +
                    "لغو</string>"
            )
        )
        // Resume / Delete labels are unchanged in both.
        assertTrue(en.contains(">Resume</string>"))
        assertTrue(fa.contains(">ادامه</string>"))
    }

    // ---- 5. «اطلاعات دانلود» values at the start edge ----

    @Test
    fun detailValuesAlignToLayoutStartNotCentre() {
        // fa (RTL): start is the right edge; en: the left.
        // Absolute, so an LTR value in the fa sheet lands on
        // the same edge as the Persian values.
        assertEquals(
            TextAlign.Right, downloadDetailValueAlign(isRtl = true)
        )
        assertEquals(
            TextAlign.Left, downloadDetailValueAlign(isRtl = false)
        )
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
        val rowStart = screen.indexOf(
            "private fun DownloadDetailRow"
        )
        val row = screen.substring(
            rowStart,
            screen.indexOf(
                "private fun DownloadActionButton", rowStart
            )
        )
        assertTrue(row.contains("textAlign = startAlign"))
        assertFalse(row.contains("TextAlign.Center"))
        assertFalse(row.contains("TextAlign.Start"))
    }

    // ---- 6. Favourites tabs + chips collapse together ----

    @Test
    fun favouritesHeaderCollapsesAsOneDecision() {
        assertTrue(
            FavoritesHeaderLogic.headerCollapsed(
                collapseStateCollapsed = true,
                hasContent = true,
                hasDisplayed = true
            )
        )
        // Round 121: Last Watched collapses the same way;
        // only the empty states keep the whole header.
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                true, hasContent = false, hasDisplayed = true
            )
        )
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                true, hasContent = true, hasDisplayed = false
            )
        )
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                false, hasContent = true, hasDisplayed = true
            )
        )
    }

    @Test
    fun favouritesTabsAndChipsBothReadTheDecision() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "FavoritesScreen.kt"
        )
        // Tabs (commonHeader) and chips+search
        // (playlistHeader) each animate on the same
        // headerCollapsed decision — neither stays pinned.
        assertEquals(
            2,
            screen.split(".headerCollapsed(").size - 1
        )
        assertTrue(screen.contains("visible = !tabsCollapsed"))
        assertTrue(screen.contains("visible = !chipsCollapsed"))
        // The chips AnimatedVisibility wraps the chips row
        // and the open search field.
        val chipsAnim = screen.indexOf("visible = !chipsCollapsed")
        val chipsRow = screen.indexOf("ONE chips row", chipsAnim)
        val searchField = screen.indexOf(
            "if (favoritesSearchOpen)", chipsAnim
        )
        assertTrue(chipsRow > chipsAnim)
        assertTrue(searchField > chipsRow)
    }
}
