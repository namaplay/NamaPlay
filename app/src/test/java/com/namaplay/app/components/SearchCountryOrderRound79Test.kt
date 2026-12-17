package com.namaplay.app.components

import com.namaplay.app.data.model.Country
import com.namaplay.app.utils.BackupUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 79, item 4 — reorderable Search countries row (کشورها flag
 * row under the Search filters, phone + TV). Covers the order
 * logic (Iran-first default, stored order kept, feed countries
 * appearing / vanishing, Iran not pinned once moved), the reused
 * drag math + TV move on this row's geometry (70dp items, 12dp
 * spacing, RTL), the stored encoding, and the backup field
 * (round-trip + old backups without it decode as null =
 * default/untouched).
 */
class SearchCountryOrderRound79Test {

    // Catalogue order as the server sends it (Azerbaijan first,
    // Iran id 35 further down) — the default must still put Iran
    // first, the rest in catalogue order.
    private val catalogue = listOf(
        Country(1, "آذربایجان", ""),
        Country(2, "آرژانتین", ""),
        Country(35, "ایران", ""),
        Country(3, "آمریکا", ""),
        Country(4, "ترکیه", "")
    )
    private val defaultIds = listOf("35", "1", "2", "3", "4")

    private fun ids(countries: List<Country>) = countries.map { it.id.toString() }

    // ---- default: Iran first ----

    @Test
    fun emptyStoredGivesIranFirstThenCatalogueOrder() {
        assertEquals(
            defaultIds,
            ids(SearchCountryOrder.orderedCountries(emptyList(), catalogue))
        )
        assertEquals(
            defaultIds,
            ids(SearchCountryOrder.defaultCountries(catalogue))
        )
    }

    @Test
    fun iranByTitleIsFirstEvenWithAnotherId() {
        val byTitle = listOf(
            Country(1, "آذربایجان", ""),
            Country(99, "ایران", "")
        )
        assertEquals(
            listOf("99", "1"),
            ids(SearchCountryOrder.orderedCountries(emptyList(), byTitle))
        )
    }

    @Test
    fun duplicateCountryIdsAreDedupedFirstWins() {
        val dupes = catalogue + Country(35, "ایران (تکراری)", "")
        assertEquals(
            defaultIds,
            ids(SearchCountryOrder.orderedCountries(emptyList(), dupes))
        )
    }

    // ---- stored order ----

    @Test
    fun storedOrderIsKeptAndIranIsNotPinned() {
        // The user dragged Iran to third: it stays third.
        val stored = listOf("4", "1", "35", "3", "2")
        assertEquals(
            stored,
            ids(SearchCountryOrder.orderedCountries(stored, catalogue))
        )
    }

    @Test
    fun unknownAndDuplicatedStoredIdsAreIgnored() {
        val stored = listOf("3", "bogus", "35", "3", "999")
        assertEquals(
            listOf("3", "35", "1", "2", "4"),
            ids(SearchCountryOrder.orderedCountries(stored, catalogue))
        )
    }

    @Test
    fun newFeedCountryAppendsAndDroppedOneIsIgnored() {
        val stored = listOf("4", "35", "1", "2", "3")
        val feed = catalogue.filter { it.id != 2 } +
            Country(5, "کره جنوبی", "")
        assertEquals(
            listOf("4", "35", "1", "3", "5"),
            ids(SearchCountryOrder.orderedCountries(stored, feed))
        )
    }

    @Test
    fun iranJoiningTheFeedLaterGoesFirst() {
        // The user reordered while Iran was absent from the feed;
        // when Iran appears it takes the default first slot, the
        // user's relative order for the rest is untouched.
        val stored = listOf("4", "3", "1", "2")
        assertEquals(
            listOf("35", "4", "3", "1", "2"),
            ids(SearchCountryOrder.orderedCountries(stored, catalogue))
        )
    }

    @Test
    fun droppedCountryKeepsItsSlotIfTheFeedBringsItBack() {
        val stored = listOf("4", "35", "1", "2", "3")
        // Turkey (4) dropped from the feed; the user reorders the
        // visible row (America first).
        val folded = SearchCountryOrder.foldVisibleIntoStored(
            stored,
            visibleOrder = listOf("3", "35", "1", "2"),
            knownIds = listOf("35", "1", "2", "3")
        )
        assertEquals(listOf("4", "3", "35", "1", "2"), folded)
        // Feed brings Turkey back: it returns where it was left.
        assertEquals(
            folded,
            ids(SearchCountryOrder.orderedCountries(folded, catalogue))
        )
    }

    @Test
    fun firstReorderFromDefaultStoresTheFullOrder() {
        // Nothing stored yet; the user drags Iran one step later.
        val visible = FilterPillOrder.move(defaultIds, "35", 1)
        val folded = SearchCountryOrder.foldVisibleIntoStored(
            emptyList(), visible, defaultIds)
        assertEquals(listOf("1", "35", "2", "3", "4"), folded)
        assertEquals(
            folded,
            ids(SearchCountryOrder.orderedCountries(folded, catalogue))
        )
    }

    // ---- encoding ----

    @Test
    fun encodingRoundTripsAndToleratesJunk() {
        val order = listOf("4", "35", "1")
        assertEquals(order, SearchCountryOrder.decode(
            SearchCountryOrder.encode(order)))
        assertEquals(
            listOf("35", "1"),
            SearchCountryOrder.decode(" 35, ,bogus,1,35,")
        )
        assertEquals(emptyList<String>(), SearchCountryOrder.decode(null))
        assertEquals(emptyList<String>(), SearchCountryOrder.decode(""))
    }

    // ---- drag math + TV move on this row's geometry ----

    @Test
    fun dragCountryAcrossNeighbourInRtl() {
        // 70dp items, 12dp spacing. RTL: later indices sit
        // physically LEFT, so dragging Iran (first) physically
        // left moves it later, past Azerbaijan.
        val step = FilterPillOrder.chipStep(
            ids = defaultIds,
            draggedId = "35",
            offsetX = -82f,
            widths = List(defaultIds.size) { 70f },
            spacing = 12f,
            isRtl = true
        )
        assertEquals(listOf("1", "35", "2", "3", "4"), step.ids)
    }

    @Test
    fun dragCountryAcrossNeighbourInLtr() {
        val step = FilterPillOrder.chipStep(
            ids = defaultIds,
            draggedId = "35",
            offsetX = 82f,
            widths = List(defaultIds.size) { 70f },
            spacing = 12f,
            isRtl = false
        )
        assertEquals(listOf("1", "35", "2", "3", "4"), step.ids)
    }

    @Test
    fun smallDragDoesNotSwap() {
        val step = FilterPillOrder.chipStep(
            ids = defaultIds,
            draggedId = "35",
            offsetX = -20f,
            widths = List(defaultIds.size) { 70f },
            spacing = 12f,
            isRtl = true
        )
        assertEquals(defaultIds, step.ids)
    }

    @Test
    fun tvMoveStepsAndStopsAtEnds() {
        assertEquals(
            listOf("1", "35", "2", "3", "4"),
            FilterPillOrder.move(defaultIds, "35", 1)
        )
        assertEquals(
            defaultIds,
            FilterPillOrder.move(defaultIds, "35", -1)
        )
        assertEquals(
            defaultIds,
            FilterPillOrder.move(defaultIds, "4", 1)
        )
        assertEquals(
            defaultIds,
            FilterPillOrder.move(defaultIds, "999", 1)
        )
    }

    // ---- backup field ----

    @Test
    fun backupRoundTripCarriesSearchCountryOrder() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.79.0",
            searchCountryOrder = listOf("4", "35", "1", "2", "3")
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"searchCountryOrder\""))
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val restored = (parsed as BackupUtils.BackupParseResult.Ok).data
        assertEquals(data.searchCountryOrder, restored.searchCountryOrder)
        // The restored order drives the row exactly as stored.
        assertEquals(
            data.searchCountryOrder,
            ids(SearchCountryOrder.orderedCountries(
                restored.searchCountryOrder.orEmpty(), catalogue))
        )
    }

    @Test
    fun oldBackupWithoutSearchCountryOrderDecodesNull() {
        // A pre-round-79 backup: the key is absent. Null = import
        // leaves the current order untouched (Iran-first default
        // on a fresh install, where nothing was ever stored).
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.78.0","favorites":[]}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val data = (parsed as BackupUtils.BackupParseResult.Ok).data
        assertNull(data.searchCountryOrder)
        assertEquals(
            defaultIds,
            ids(SearchCountryOrder.orderedCountries(
                data.searchCountryOrder.orEmpty(), catalogue))
        )
    }
}
