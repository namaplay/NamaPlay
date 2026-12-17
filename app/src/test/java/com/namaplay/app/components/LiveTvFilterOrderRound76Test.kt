package com.namaplay.app.components

import com.namaplay.app.utils.BackupUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 76, item 4 — reorderable Live TV filter buttons
 * (علاقه‌مندی‌ها / فارسی / کشور / دسته‌بندی) and Persian category
 * chips («همه» + feed categories). Covers the merge rules (hidden
 * category button keeps its slot, feed categories appearing /
 * vanishing), the category encoding (comma-safe), the reused drag
 * math + TV move on these rows, and the backup fields (round-trip
 * + old backups without them decode as null = default/untouched).
 */
class LiveTvFilterOrderRound76Test {

    private val browse = LiveTvFilterOrder.DEFAULT_BROWSE_ORDER

    // ---- browse buttons: never drop, never duplicate ----

    @Test
    fun emptyStoredGivesDefaultBrowseOrder() {
        assertEquals(
            listOf("favorites", "persian", "country", "category"),
            LiveTvFilterOrder.mergeBrowse(emptyList(), browse)
        )
    }

    @Test
    fun storedBrowseOrderIsKeptAndUnknownIgnored() {
        assertEquals(
            listOf("country", "favorites", "persian", "category"),
            LiveTvFilterOrder.mergeBrowse(
                listOf("country", "bogus", "favorites", "country"), browse)
        )
    }

    @Test
    fun hiddenCategoryButtonDropsOutButKeepsItsSlot() {
        // Round-72 toggle off: only three buttons offered.
        val available = listOf("favorites", "persian", "country")
        val stored = listOf("category", "country", "favorites", "persian")
        assertEquals(
            listOf("country", "favorites", "persian"),
            LiveTvFilterOrder.mergeBrowse(stored, available)
        )
        // Reordering while hidden folds back without moving the
        // hidden button from its stored slot.
        val reordered = listOf("persian", "country", "favorites")
        val folded = LiveTvFilterOrder.foldVisibleIntoStored(stored, reordered, browse)
        assertEquals(listOf("category", "persian", "country", "favorites"), folded)
        // Toggle back on: the button returns where it was left.
        assertEquals(folded, LiveTvFilterOrder.mergeBrowse(folded, browse))
    }

    // ---- category chips: «همه» + dynamic feed names ----

    @Test
    fun categoriesDefaultToAllThenFeedOrder() {
        assertEquals(
            listOf("all", "News", "Movies", "Kids"),
            LiveTvFilterOrder.mergeCategories(
                emptyList(), listOf("News", "Movies", "Kids"))
        )
    }

    @Test
    fun allChipIsNotPinnedAndNewCategoriesAppend() {
        val stored = listOf("Movies", "all", "News")
        // «همه» sits where the user dragged it; a category the feed
        // added since appends; one it dropped is ignored.
        assertEquals(
            listOf("Movies", "all", "News", "Sports"),
            LiveTvFilterOrder.mergeCategories(
                stored, listOf("News", "Movies", "Sports"))
        )
    }

    @Test
    fun droppedCategoryKeepsItsSlotIfTheFeedBringsItBack() {
        val stored = listOf("Kids", "all", "News")
        val folded = LiveTvFilterOrder.foldVisibleIntoStored(
            stored,
            visibleOrder = listOf("News", "all"),
            knownIds = listOf("all", "News")
        )
        // Kids is not in the feed right now but its slot survives.
        assertEquals(listOf("Kids", "News", "all"), folded)
        assertEquals(
            listOf("Kids", "News", "all"),
            LiveTvFilterOrder.mergeCategories(folded, listOf("News", "Kids"))
        )
    }

    @Test
    fun categoryEncodingSurvivesCommasInNames() {
        val ids = listOf("all", "News, Weather", "Kids")
        assertEquals(
            ids,
            LiveTvFilterOrder.decodeCategories(
                LiveTvFilterOrder.encodeCategories(ids))
        )
        assertEquals(
            listOf("all", "Kids"),
            LiveTvFilterOrder.decodeCategories("all\n\nKids\nall\n")
        )
        assertEquals(emptyList<String>(), LiveTvFilterOrder.decodeCategories(null))
    }

    // ---- drag math + TV move on these rows (reused, round 48) ----

    @Test
    fun dragBrowseButtonAcrossNeighbourInRtl() {
        // RTL: later indices sit physically LEFT, so dragging the
        // first button physically left moves it later.
        val step = FilterPillOrder.chipStep(
            ids = browse,
            draggedId = LiveTvFilterOrder.FAVORITES,
            offsetX = -160f,
            widths = listOf(150f, 110f, 110f, 130f),
            spacing = 8f,
            isRtl = true
        )
        assertEquals(
            listOf("persian", "favorites", "country", "category"), step.ids)
    }

    @Test
    fun tvMoveStepsAndStopsAtEnds() {
        assertEquals(
            listOf("persian", "favorites", "country", "category"),
            FilterPillOrder.move(browse, LiveTvFilterOrder.FAVORITES, 1)
        )
        assertEquals(
            browse,
            FilterPillOrder.move(browse, LiveTvFilterOrder.FAVORITES, -1)
        )
        assertEquals(
            browse,
            FilterPillOrder.move(browse, LiveTvFilterOrder.CATEGORY, 1)
        )
    }

    // ---- backup fields ----

    @Test
    fun backupRoundTripCarriesLiveTvOrders() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.76.0",
            liveTvFilterOrder = listOf("country", "favorites", "persian", "category"),
            liveTvCategoryOrder = listOf("Movies", "all", "News")
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"liveTvFilterOrder\""))
        assertTrue(exported.contains("\"liveTvCategoryOrder\""))
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val restored = (parsed as BackupUtils.BackupParseResult.Ok).data
        assertEquals(data.liveTvFilterOrder, restored.liveTvFilterOrder)
        assertEquals(data.liveTvCategoryOrder, restored.liveTvCategoryOrder)
    }

    @Test
    fun oldBackupWithoutLiveTvOrdersDecodesNull() {
        // A pre-round-76 backup: neither key present. Null = import
        // leaves the current orders untouched (default on a fresh
        // install, where nothing was ever stored).
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.75.0","favorites":[]}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val data = (parsed as BackupUtils.BackupParseResult.Ok).data
        assertNull(data.liveTvFilterOrder)
        assertNull(data.liveTvCategoryOrder)
    }
}
