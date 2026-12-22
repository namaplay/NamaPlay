package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 77, item 2 — scroll-to-top button: visibility logic
 * (setting gate, TV gate, scroll threshold, past-first-item),
 * backup resolution (nullable old backups restore the default
 * ON), and the Settings search entry / list order for the
 * phone-only Advanced toggle.
 */
class ScrollToTopRound77Test {

    private val threshold = 1000 // px, arbitrary

    @Test
    fun hiddenAtTopShownPastThreshold() {
        // Lazy list/grid, first item still partly visible.
        assertFalse(ScrollToTopLogic.isVisible(true, false, 0, 0, threshold))
        assertFalse(
            ScrollToTopLogic.isVisible(true, false, 0, threshold, threshold)
        )
        assertTrue(
            ScrollToTopLogic.isVisible(true, false, 0, threshold + 1, threshold)
        )
        // Plain scroll column (Home), same boundary.
        assertFalse(ScrollToTopLogic.isVisible(true, false, 0, threshold))
        assertFalse(ScrollToTopLogic.isVisible(true, false, threshold, threshold))
        assertTrue(
            ScrollToTopLogic.isVisible(true, false, threshold + 1, threshold)
        )
    }

    @Test
    fun shownOncePastFirstItemEvenWithSmallOffset() {
        // Header-first Explore grids: index 1 means the banner +
        // filters are gone. Favourites: one full poster row gone.
        // The offset resets per item, so it must not gate this.
        assertTrue(ScrollToTopLogic.isVisible(true, false, 1, 0, threshold))
        assertTrue(ScrollToTopLogic.isVisible(true, false, 40, 12, threshold))
    }

    @Test
    fun settingOffHidesEverywhere() {
        assertFalse(ScrollToTopLogic.isVisible(false, false, 40, 5000, threshold))
        assertFalse(ScrollToTopLogic.isVisible(false, false, 5000, threshold))
    }

    @Test
    fun neverShownOnTv() {
        // TV: no floating disc (stray D-pad focus stop); D-pad up
        // already returns to the top.
        assertFalse(ScrollToTopLogic.isVisible(true, true, 40, 5000, threshold))
        assertFalse(ScrollToTopLogic.isVisible(true, true, 5000, threshold))
    }

    @Test
    fun defaultIsOnAndOldBackupRestoresOn() {
        assertTrue(ScrollToTopLogic.DEFAULT_ENABLED)
        // Pre-round-77 backup: field absent -> null -> default ON.
        assertTrue(ScrollToTopLogic.enabledFromBackup(null))
        // Explicit choices round-trip exactly.
        assertTrue(ScrollToTopLogic.enabledFromBackup(true))
        assertFalse(ScrollToTopLogic.enabledFromBackup(false))
    }

    @Test
    fun settingsSearchFindsToggleAndOrderIsPhoneOnly() {
        val byId = SettingsSearchIndex.ENTRIES.associateBy { it.id }
        val entry = byId.getValue("scroll-to-top")
        assertEquals(SettingsDestination.ADVANCED, entry.destination)
        assertEquals("settings-scroll-to-top", entry.itemKey)
        // Findable by keyword in both languages (resolver empty:
        // keyword matches only, the SettingsSearchRound75Test way).
        val fa = SettingsSearchIndex.search("بازگشت بالا") { "" }.map { it.id }
        assertTrue("scroll-to-top" in fa)
        val en = SettingsSearchIndex.search("scroll top") { "" }.map { it.id }
        assertTrue("scroll-to-top" in en)
        // Composed after hide-bottom-bar and hide-header
        // (round 95) on phones, absent on TV (phone-only card,
        // like hide-bottom-bar itself).
        val phone = SettingsSearchIndex.itemOrder(
            isTv = false, advancedExpanded = true
        )
        assertEquals(
            phone.indexOf("settings-hide-bottom-bar-on-scroll") + 1,
            phone.indexOf("settings-hide-header-on-scroll")
        )
        assertEquals(
            phone.indexOf("settings-hide-header-on-scroll") + 1,
            phone.indexOf("settings-scroll-to-top")
        )
        val tv = SettingsSearchIndex.itemOrder(
            isTv = true, advancedExpanded = true
        )
        assertFalse("settings-scroll-to-top" in tv)
    }
}
