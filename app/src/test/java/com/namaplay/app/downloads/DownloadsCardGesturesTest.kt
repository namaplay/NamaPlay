package com.namaplay.app.downloads

import com.namaplay.app.screens.DownloadCardTapAction
import com.namaplay.app.screens.downloadCardLongPressAction
import com.namaplay.app.screens.downloadCardTapAction
import com.namaplay.app.screens.downloadInnerRowLongPressAction
import com.namaplay.app.screens.downloadInnerRowTapAction
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 107 (Worker C) — Downloads card gestures swapped:
 * tap opens «اطلاعات دانلود», long-press opens
 * «نمایش جزئیات», for the group header (single/multi)
 * and the inner episode/file rows. Selection mode,
 * poster fullscreen, play buttons, the ⋮ overflow and
 * the chevron expand/collapse are unchanged; with no
 * catalogue identity the long-press falls back
 * gracefully (info sheet single/inner, select-group
 * multi) instead of doing nothing.
 */
class DownloadsCardGesturesTest {

    private fun screenText(): String {
        val relative = "app/src/main/java/com/namaplay/app/" +
            "screens/DownloadsScreen.kt"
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

    // ---- Group header tap = «اطلاعات دانلود» ----

    @Test
    fun groupHeaderTapOpensInfoSingleExpandsMulti() {
        // Single: that download's info sheet.
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadCardTapAction(
                selectionMode = false, isSingle = true
            )
        )
        // Multi: the sheet is per-download, so the header
        // expands/collapses to its rows (like the chevron)
        // and each row tap opens its own sheet — never an
        // arbitrary first download's sheet, never details.
        assertEquals(
            DownloadCardTapAction.TOGGLE_EXPANDED,
            downloadCardTapAction(
                selectionMode = false, isSingle = false
            )
        )
    }

    // ---- Group header long-press = «نمایش جزئیات» ----

    @Test
    fun groupHeaderLongPressOpensDetailsSingleAndMulti() {
        for (isSingle in listOf(true, false)) {
            assertEquals(
                DownloadCardTapAction.VIEW_DETAILS,
                downloadCardLongPressAction(
                    selectionMode = false,
                    isSingle = isSingle,
                    hasDetailsRoute = true
                )
            )
        }
    }

    @Test
    fun groupHeaderLongPressFallsBackWithoutIdentity() {
        // No catalogue identity (or nowhere to navigate):
        // never a dead long-press and never a guessed
        // title — single keeps the pre-swap info sheet,
        // multi keeps select-group.
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadCardLongPressAction(
                selectionMode = false,
                isSingle = true,
                hasDetailsRoute = false
            )
        )
        assertEquals(
            DownloadCardTapAction.SELECT_GROUP,
            downloadCardLongPressAction(
                selectionMode = false,
                isSingle = false,
                hasDetailsRoute = false
            )
        )
    }

    // ---- Inner row tap / long-press ----

    @Test
    fun innerRowTapOpensInfoLongPressOpensDetails() {
        // Tap is the info sheet regardless of status or
        // identity (the decision takes neither — a
        // completed row no longer opens play options;
        // playing stays on its play button / ⋮).
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadInnerRowTapAction(selectionMode = false)
        )
        assertEquals(
            DownloadCardTapAction.VIEW_DETAILS,
            downloadInnerRowLongPressAction(
                selectionMode = false, hasDetailsRoute = true
            )
        )
        // No identity: long-press falls back to the sheet.
        assertEquals(
            DownloadCardTapAction.INFO_SHEET,
            downloadInnerRowLongPressAction(
                selectionMode = false, hasDetailsRoute = false
            )
        )
    }

    // ---- Selection mode unchanged ----

    @Test
    fun selectionModeGesturesAreUnchanged() {
        // Header tap: single toggles, multi expands.
        assertEquals(
            DownloadCardTapAction.TOGGLE_SELECTION,
            downloadCardTapAction(
                selectionMode = true, isSingle = true
            )
        )
        assertEquals(
            DownloadCardTapAction.TOGGLE_EXPANDED,
            downloadCardTapAction(
                selectionMode = true, isSingle = false
            )
        )
        // Header long-press: single toggles, multi picks
        // the whole group — with or without a route, and
        // it never navigates while selecting.
        for (hasRoute in listOf(true, false)) {
            assertEquals(
                DownloadCardTapAction.TOGGLE_SELECTION,
                downloadCardLongPressAction(
                    selectionMode = true,
                    isSingle = true,
                    hasDetailsRoute = hasRoute
                )
            )
            assertEquals(
                DownloadCardTapAction.SELECT_GROUP,
                downloadCardLongPressAction(
                    selectionMode = true,
                    isSingle = false,
                    hasDetailsRoute = hasRoute
                )
            )
            // Inner row: tap and long-press both toggle.
            assertEquals(
                DownloadCardTapAction.TOGGLE_SELECTION,
                downloadInnerRowLongPressAction(
                    selectionMode = true,
                    hasDetailsRoute = hasRoute
                )
            )
        }
        assertEquals(
            DownloadCardTapAction.TOGGLE_SELECTION,
            downloadInnerRowTapAction(selectionMode = true)
        )
    }

    // ---- Wiring: poster / chevron / play / overflow ----

    @Test
    fun wiringKeepsPosterChevronPlayAndOverflow() {
        val screen = screenText()
        // Header tap/long-press go through the decisions;
        // the poster long-press mirrors the header's while
        // its tap stays fullscreen (group + inner row).
        assertTrue(screen.contains("onClick = onCardTap"))
        assertTrue(screen.contains("onLongClick = onCardLongPress"))
        assertTrue(screen.contains("onPosterTap(url, displayTitle)"))
        assertTrue(screen.contains("onPosterTap(url, item.title.localizeTitleDigits(language))"))
        assertTrue(
            screen.contains(
                "onCardLongPress = {\n" +
                    "                                " +
                    "onGroupCardLongPress(group)"
            )
        )
        // Chevron still expands/collapses a multi card.
        assertTrue(screen.contains("onClick = onToggleExpanded"))
        assertTrue(screen.contains("Icons.Default.ExpandLess"))
        assertTrue(screen.contains("Icons.Default.ExpandMore"))
        // Play and ⋮ overflow keep their own actions,
        // including both menu entries.
        assertTrue(screen.contains("DownloadUiAction.PLAY"))
        assertTrue(screen.contains("DownloadUiAction.DETAILS"))
        assertTrue(screen.contains("DownloadUiAction.VIEW_DETAILS"))
        assertTrue(screen.contains("DownloadItemOverflow("))
        // The old assignment is gone: no play-options tap
        // fallback and no select-group-only header
        // long-press wiring remain.
        assertFalse(screen.contains("PLAY_OPTIONS"))
        assertFalse(screen.contains("onSelectGroup"))
    }

    @Test
    fun handlersNavigateOnlyOnLongPress() {
        val screen = screenText()
        // Tap handlers open the sheet / expand / toggle —
        // they never navigate.
        val itemTap = screen.substring(
            screen.indexOf("fun onItemTap"),
            screen.indexOf("fun onGroupCardTap")
        )
        assertTrue(itemTap.contains("detailsId = item.id"))
        assertFalse(itemTap.contains("navController?.navigate"))
        val groupTap = screen.substring(
            screen.indexOf("fun onGroupCardTap"),
            screen.indexOf("fun onItemLongPress")
        )
        assertTrue(groupTap.contains("detailsId = it.id"))
        assertFalse(groupTap.contains("navController?.navigate"))
        // Long-press handlers navigate to the details page
        // and keep their graceful fallbacks.
        val itemLongPress = screen.substring(
            screen.indexOf("fun onItemLongPress"),
            screen.lastIndexOf("fun onGroupCardLongPress")
        )
        assertTrue(itemLongPress.contains("navController?.navigate(it)"))
        assertTrue(itemLongPress.contains("detailsId = item.id"))
        val groupLongPress = screen.substring(
            screen.lastIndexOf("fun onGroupCardLongPress")
        ).take(1600)
        assertTrue(
            groupLongPress.contains("navController?.navigate(it)")
        )
        assertTrue(groupLongPress.contains("detailsId = it.id"))
        assertTrue(groupLongPress.contains("SELECT_GROUP"))
        assertTrue(groupLongPress.contains("selectionMode = true"))
    }
}
