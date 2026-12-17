package com.namaplay.app.components

import com.namaplay.app.utils.BackupUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 56, item 6 — reorderable Explore (Discover) Movies/Series/
 * Live TV tabs. Covers the order logic (sanitize), the reused
 * filter-pill drag math on a 3-tab row in LTR and RTL, the TV
 * one-step move, and the backup field (round-trip + old backups
 * without the field decode as null = leave current order alone).
 */
class ExploreTabOrderRound56Test {

    // ---- sanitize: never drop, never duplicate a tab ----

    @Test
    fun sanitizeEmptyStoredGivesDefaultOrder() {
        assertEquals(
            listOf("movies", "series", "live-tv"),
            ExploreTabOrder.sanitize(emptyList())
        )
    }

    @Test
    fun sanitizeKeepsStoredOrder() {
        assertEquals(
            listOf("live-tv", "movies", "series"),
            ExploreTabOrder.sanitize(listOf("live-tv", "movies", "series"))
        )
    }

    @Test
    fun sanitizeAppendsMissingAndIgnoresUnknownAndDuplicates() {
        assertEquals(
            listOf("series", "movies", "live-tv"),
            ExploreTabOrder.sanitize(listOf("series", "series", "bogus"))
        )
    }

    // ---- drag math on the 3-tab row (FilterPillOrder.chipStep) ----

    private val widths = listOf(100f, 100f, 100f)
    private val spacing = 8f

    @Test
    fun dragFirstTabRightInLtrSwapsWithNext() {
        // Centre enters the neighbour's slot by >10% of its width:
        // travel > 8 (spacing) + 50 (half) - ... centre starts at 50,
        // swap threshold at 108 + 10 = 118, so +80 crosses it.
        val step = FilterPillOrder.chipStep(
            ids = ExploreTabOrder.DEFAULT_ORDER,
            draggedId = ExploreTabOrder.MOVIES,
            offsetX = 80f,
            widths = widths,
            spacing = spacing,
            isRtl = false
        )
        assertEquals(listOf("series", "movies", "live-tv"), step.ids)
    }

    @Test
    fun dragFirstTabLeftInRtlSwapsWithNext() {
        // RTL: later indices sit physically LEFT, so dragging the
        // first tab physically left (-80) moves it later.
        val step = FilterPillOrder.chipStep(
            ids = ExploreTabOrder.DEFAULT_ORDER,
            draggedId = ExploreTabOrder.MOVIES,
            offsetX = -80f,
            widths = widths,
            spacing = spacing,
            isRtl = true
        )
        assertEquals(listOf("series", "movies", "live-tv"), step.ids)
    }

    @Test
    fun dragFirstTabRightInRtlDoesNotSwap() {
        // RTL: dragging the first tab physically right is toward
        // before-the-first-slot; clamped, no swap.
        val step = FilterPillOrder.chipStep(
            ids = ExploreTabOrder.DEFAULT_ORDER,
            draggedId = ExploreTabOrder.MOVIES,
            offsetX = 80f,
            widths = widths,
            spacing = spacing,
            isRtl = true
        )
        assertEquals(ExploreTabOrder.DEFAULT_ORDER, step.ids)
    }

    @Test
    fun smallDragDoesNotSwap() {
        val step = FilterPillOrder.chipStep(
            ids = ExploreTabOrder.DEFAULT_ORDER,
            draggedId = ExploreTabOrder.SERIES,
            offsetX = 20f,
            widths = widths,
            spacing = spacing,
            isRtl = false
        )
        assertEquals(ExploreTabOrder.DEFAULT_ORDER, step.ids)
    }

    @Test
    fun dragAcrossBothNeighboursReachesLastSlot() {
        val step = FilterPillOrder.chipStep(
            ids = ExploreTabOrder.DEFAULT_ORDER,
            draggedId = ExploreTabOrder.MOVIES,
            offsetX = 300f,
            widths = widths,
            spacing = spacing,
            isRtl = false
        )
        assertEquals(listOf("series", "live-tv", "movies"), step.ids)
    }

    // ---- TV one-step move ----

    @Test
    fun moveStepsAndStopsAtEnds() {
        val order = ExploreTabOrder.DEFAULT_ORDER
        assertEquals(
            listOf("series", "movies", "live-tv"),
            FilterPillOrder.move(order, ExploreTabOrder.MOVIES, 1)
        )
        assertEquals(
            order,
            FilterPillOrder.move(order, ExploreTabOrder.MOVIES, -1)
        )
        assertEquals(
            order,
            FilterPillOrder.move(order, ExploreTabOrder.LIVE_TV, 1)
        )
    }

    // ---- backup field ----

    @Test
    fun backupRoundTripCarriesExploreTabOrder() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.56.0",
            exploreTabOrder = listOf("live-tv", "series", "movies")
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"exploreTabOrder\""))
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        assertEquals(
            listOf("live-tv", "series", "movies"),
            (parsed as BackupUtils.BackupParseResult.Ok).data.exploreTabOrder
        )
    }

    @Test
    fun oldBackupWithoutExploreTabOrderDecodesNull() {
        // A pre-round-56 backup: no exploreTabOrder key at all.
        // Null = import leaves the current order untouched.
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.55.0","favorites":[]}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        assertNull(
            (parsed as BackupUtils.BackupParseResult.Ok).data.exploreTabOrder
        )
    }
}
