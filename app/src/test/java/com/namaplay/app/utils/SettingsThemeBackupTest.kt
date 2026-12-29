package com.namaplay.app.utils

import com.namaplay.app.ui.theme.ThemeMode
import com.namaplay.app.ui.theme.next
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 83, items 1+2 — theme button beside language in the
 * Settings header only, and a collapsible Backup card.
 *
 * Item 1 reuses the existing ThemeModeIconButton / cycle logic
 * (LocalThemeModeControl in the app, [ThemeMode.next] as the
 * fallback order), so the cycle order is pinned here. Jason's
 * constraints are pinned too: no heart element in any header and
 * the main-header drag order (Home / Explore / Favourites) is
 * untouched — the Settings header is not part of that order.
 *
 * Item 2 keeps every backup control inside the same card; the
 * Settings-search entry still targets that card on the front list
 * (phone only, as before), and tapping it expands the card.
 */
class SettingsThemeBackupTest {

    @Test
    fun themeCycleOrderIsLightDarkSystem() {
        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.next())
        assertEquals(ThemeMode.SYSTEM, ThemeMode.DARK.next())
        assertEquals(ThemeMode.LIGHT, ThemeMode.SYSTEM.next())
        // A full loop returns to the start, visiting every mode.
        val visited = generateSequence(ThemeMode.LIGHT) { it.next() }
            .take(4).toList()
        assertEquals(
            listOf(
                ThemeMode.LIGHT, ThemeMode.DARK,
                ThemeMode.SYSTEM, ThemeMode.LIGHT
            ),
            visited
        )
    }

    @Test
    fun mainHeaderDragOrderUnchangedAndHeartless() {
        // Item 1 adds nothing to the main-section header order:
        // title, logo, language, theme — no heart/favourites id.
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            HeaderOrderLogic.DEFAULT_ORDER
        )
        assertFalse("favorites" in HeaderOrderLogic.DEFAULT_ORDER)
        assertFalse("heart" in HeaderOrderLogic.DEFAULT_ORDER)
        // Stored orders from either era still resolve in place.
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.sanitize(
                listOf("title", "logo", "language", "favorites")
            )
        )
        assertEquals(
            listOf("theme", "title", "logo", "language"),
            HeaderOrderLogic.sanitize(
                listOf("theme", "title", "logo", "language")
            )
        )
    }

    @Test
    fun backupSearchEntryStillTargetsFrontCardPhoneOnly() {
        val backup = SettingsSearchIndex.ENTRIES
            .single { it.id == "backup" }
        assertEquals(SettingsDestination.FRONT, backup.destination)
        assertEquals("settings-backup", backup.itemKey)
        // The card is composed (and scrollable-to) on phone,
        // absent on TV — exactly as before it became collapsible.
        assertTrue(
            SettingsSearchIndex.itemIndex(
                "settings-backup", isTv = false, advancedExpanded = false
            ) >= 0
        )
        assertEquals(
            -1,
            SettingsSearchIndex.itemIndex(
                "settings-backup", isTv = true, advancedExpanded = false
            )
        )
    }
}
