package com.namaplay.app.utils

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 112 (Worker D) — Settings default section order +
 * About card spacer.
 *
 * Defaults only: the front list starts Player / Theme / Font /
 * Followed series / Backup and Advanced is grouped display ->
 * bottom bar / hide / scroll / system bars / haptics -> server
 * / downloads -> lock / recents / panic -> search history ->
 * cache / watched episodes -> About / reset / wipe. A saved
 * drag order (stored or imported from a backup) is preserved
 * exactly; no section is added or removed. The About card
 * gains the 12dp spacer every other section carries after its
 * card (it was missing while About closed Advanced).
 */
class SettingsOrderTest {

    private val main = SettingsSectionOrderLogic.Group.MAIN
    private val advanced = SettingsSectionOrderLogic.Group.ADVANCED

    private val expectedMain = listOf(
        "player", "theme", "font", "followed-series", "backup"
    )

    private val expectedAdvanced = listOf(
        "title-language", "card-display", "section-visibility",
        "bottom-bar-custom", "hide-bottom-bar-on-scroll",
        "hide-header-on-scroll", "scroll-to-top",
        "hide-system-bars", "haptic-feedback", "server",
        "downloads", "app-lock", "hide-in-recents",
        "panic-button", "search-history", "auto-cache-clear",
        "app-cache", "episodes", "about", "reset",
        "wipe-all-data"
    )

    @Test
    fun defaultsAreTheGroupedOrder() {
        assertEquals(
            expectedMain,
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
        )
        assertEquals(
            expectedAdvanced,
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        )
        // Same section set as before round 112: nothing removed,
        // nothing duplicated, in either group.
        assertEquals(
            setOf(
                "theme", "player", "font", "followed-series",
                "backup"
            ),
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER.toSet()
        )
        // 21: decoder moved to Video player settings.
        assertEquals(21, expectedAdvanced.size)
        assertEquals(
            expectedAdvanced.size, expectedAdvanced.toSet().size
        )
        // A fresh install (no stored order) composes exactly
        // the defaults, and Settings search scrolls by them.
        assertEquals(
            expectedMain,
            SettingsSectionOrderLogic.sanitize(emptyList(), main)
        )
        assertEquals(
            expectedAdvanced,
            SettingsSectionOrderLogic.sanitize(
                emptyList(), advanced
            )
        )
        assertEquals(
            listOf("settings-header", "settings-search") +
                expectedMain.map { "settings-$it" } +
                "settings-advanced-header" +
                expectedAdvanced.map { "settings-$it" } +
                "settings-bottom-space",
            SettingsSearchIndex.itemOrder(
                isTv = false, advancedExpanded = true
            )
        )
    }

    @Test
    fun savedUserOrderIsPreservedExactly() {
        // A complete saved drag order survives the new defaults
        // untouched, in both groups — stored and backup alike.
        val savedMain = expectedMain.reversed()
        val savedAdvanced = expectedAdvanced.reversed()
        assertEquals(
            savedMain,
            SettingsSectionOrderLogic.sanitize(savedMain, main)
        )
        // Round 115: Advanced regroups so heading groups are
        // contiguous; group/within-group order is preserved.
        assertEquals(
            SettingsSectionOrderLogic.regroupAdvanced(savedAdvanced),
            SettingsSectionOrderLogic.sanitize(
                savedAdvanced, advanced
            )
        )
        assertEquals(
            savedMain,
            SettingsSectionOrderLogic.resolveBackup(
                savedMain, main
            )
        )
        assertEquals(
            SettingsSectionOrderLogic.regroupAdvanced(savedAdvanced),
            SettingsSectionOrderLogic.resolveBackup(
                savedAdvanced, advanced
            )
        )
        // A partial saved order keeps its relative order; only
        // the missing sections append, in the new default order.
        assertEquals(
            listOf(
                "backup", "theme", "player", "font",
                "followed-series"
            ),
            SettingsSectionOrderLogic.sanitize(
                listOf("backup", "theme"), main
            )
        )
    }

    @Test
    fun tvDefaultsGatePhoneOnlyCardsInPlace() {
        assertEquals(
            listOf("player", "theme", "font"),
            SettingsSectionOrderLogic.visibleOrder(
                SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER,
                main, isTv = true
            )
        )
        val advancedTv = SettingsSectionOrderLogic.visibleOrder(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            advanced, isTv = true
        )
        assertEquals(16, advancedTv.size)
        assertEquals("title-language", advancedTv.first())
        assertEquals("wipe-all-data", advancedTv.last())
    }

    @Test
    fun aboutCardCarriesThe12dpSpacerAfterIt() {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        val relative = "app/src/main/java/com/namaplay/app/" +
            "screens/SettingsScreen.kt"
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        val screen = source!!.readText()
        // The About branch ends with the same 12dp spacer as
        // every other Advanced section, inside its item (so
        // the gap follows the card wherever it is dragged).
        val aboutBranch = screen.substring(
            screen.indexOf("\"about\" -> settingsSection("),
            screen.indexOf("end Advanced order dispatch")
        )
        assertTrue(
            aboutBranch.contains(
                "Spacer(modifier = Modifier.height(12.dp))"
            )
        )
        // And every Advanced branch now carries exactly one.
        val advancedDispatch = screen.substring(
            screen.indexOf("visibleAdvancedSections.forEach"),
            screen.indexOf("end Advanced order dispatch")
        )
        // 21 branches + 1 between the instant-search and
        // search-history cards sharing the "search-history"
        // branch. (The decoder card and its inner spacer moved
        // to Video player settings.)
        assertEquals(
            22,
            advancedDispatch.split(
                "Spacer(modifier = Modifier.height(12.dp))"
            ).size - 1
        )
    }
}
