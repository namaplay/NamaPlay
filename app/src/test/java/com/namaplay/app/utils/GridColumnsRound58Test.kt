package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 58, item 9 — shared 2/3 grid column choice for Favourites and
 * Explore. Pins the semantics that keep an upgrade invisible: no pick
 * (null) means Favourites 2 / Explore 3 on phones exactly as before,
 * one pick governs both sections, TV/tablet keep their existing
 * counts, and old backups (no gridColumns field) decode as null so
 * import clears back to the section defaults. Item 10's wider row
 * widths are Compose layout constants with no unit-test harness in
 * this repo; they are verified by code (PosterRowCardWidthPhone/Tv).
 */
class GridColumnsRound58Test {

    private fun favorites(chosen: Int?, widthDp: Int = 360, isTv: Boolean = false) =
        resolveGridColumns(chosen, FAVORITES_DEFAULT_GRID_COLUMNS, widthDp, isTv, wideColumns = 3)

    private fun explore(chosen: Int?, widthDp: Int = 360, isTv: Boolean = false) =
        resolveGridColumns(chosen, EXPLORE_DEFAULT_GRID_COLUMNS, widthDp, isTv, wideColumns = 5)

    @Test
    fun `no pick keeps each section's previous phone look`() {
        assertEquals(2, favorites(null))
        assertEquals(3, explore(null))
    }

    @Test
    fun `one shared pick governs both sections`() {
        assertEquals(2, favorites(2))
        assertEquals(2, explore(2))
        assertEquals(3, favorites(3))
        assertEquals(3, explore(3))
    }

    @Test
    fun `invalid stored values are treated as no pick`() {
        for (bad in listOf(0, 1, 4, -2, 99)) {
            assertNull(gridColumnsFromStored(bad))
            assertEquals(2, favorites(bad))
            assertEquals(3, explore(bad))
        }
        assertEquals(2, gridColumnsFromStored(2))
        assertEquals(3, gridColumnsFromStored(3))
        assertNull(gridColumnsFromStored(null))
    }

    @Test
    fun `tv and wide screens keep their existing counts`() {
        // TV: 6 whatever was picked on a phone.
        assertEquals(6, favorites(2, widthDp = 960, isTv = true))
        assertEquals(6, explore(3, widthDp = 960, isTv = true))
        // Tablet/wide: the section's previous wide count, pick or not.
        assertEquals(3, favorites(2, widthDp = 800))
        assertEquals(5, explore(2, widthDp = 800))
        assertEquals(3, favorites(null, widthDp = 600))
        assertEquals(5, explore(null, widthDp = 600))
        // Just below the wide threshold the pick applies again.
        assertEquals(3, favorites(3, widthDp = 599))
        assertEquals(2, explore(2, widthDp = 599))
    }

    @Test
    fun `control only shows where it has an effect`() {
        assertTrue(gridColumnsControlVisible(360, isTv = false))
        assertTrue(gridColumnsControlVisible(599, isTv = false))
        assertFalse(gridColumnsControlVisible(600, isTv = false))
        assertFalse(gridColumnsControlVisible(960, isTv = true))
        assertFalse(gridColumnsControlVisible(360, isTv = true))
        assertFalse(gridColumnsControlVisible(0, isTv = false))
    }

    @Test
    fun `backup round-trip carries the choice and the never-picked state`() {
        for (choice in listOf(2, 3, null)) {
            val data = BackupUtils.BackupData(
                formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
                appVersion = "2.58.0",
                preferences = BackupUtils.BackupPreferences(gridColumns = choice)
            )
            val exported = BackupUtils.encodeBackupData(data)
            assertTrue(exported.contains("\"gridColumns\""))
            val parsed = BackupUtils.parseBackupData(exported)
            assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
            val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
            assertEquals(choice, prefs?.gridColumns)
        }
    }

    @Test
    fun `one button toggles 2 to 3 and back`() {
        // Round 76, item 10: a single button flips per tap; the
        // persisted pick is the flipped value, so two taps return
        // to the original count exactly.
        assertEquals(3, toggledGridColumns(2))
        assertEquals(2, toggledGridColumns(3))
        assertEquals(2, toggledGridColumns(toggledGridColumns(2)))
        assertEquals(3, toggledGridColumns(toggledGridColumns(3)))
        // Never a count outside the choices, whatever comes in.
        for (bad in listOf(0, 1, 4, 6, -2)) {
            assertTrue(toggledGridColumns(bad) in GRID_COLUMN_CHOICES)
        }
    }

    @Test
    fun `old backup without grid columns decodes null for section defaults`() {
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.57.0","favorites":[],
                "preferences":{"viewMode":"GRID"}}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertNull(prefs?.gridColumns)
        // Null is what import saves, clearing any pick to the defaults.
        assertNull(gridColumnsFromStored(prefs?.gridColumns))
        assertEquals(2, favorites(prefs?.gridColumns))
        assertEquals(3, explore(prefs?.gridColumns))
    }
}
