package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 105 (Worker B) — long-press drag reorder of the Settings
 * sections: the five front cards and the Advanced cards, each
 * group among itself, persisted + backed up, with click /
 * collapsible / Settings-search behaviour preserved.
 *
 * The swap math is the shared FilterPillOrder.chipStep read
 * vertically, so these tests pin the vertical reading (heights,
 * spacer inside the measured height, no RTL mirroring), the
 * TV phone-only gating, the search scroll indices following a
 * custom order, and the backup fields.
 */
class SettingsSectionOrderDragTest {

    private val main = SettingsSectionOrderLogic.Group.MAIN
    private val advanced = SettingsSectionOrderLogic.Group.ADVANCED

    @Test
    fun defaultsAreTheGroupedOrder() {
        // Round 112: Player first on the front list; Advanced
        // grouped display -> bottom-bar/hide/scroll/system/
        // haptics -> server/downloads -> lock/recents/panic ->
        // search history -> cache/watched -> About/reset/wipe.
        assertEquals(
            listOf("player", "theme", "font", "followed-series", "backup"),
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
        )
        // 21: decoder moved to Video player settings.
        assertEquals(21, SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.size)
        assertEquals(
            listOf(
                "title-language", "card-display",
                "section-visibility", "bottom-bar-custom",
                "hide-bottom-bar-on-scroll",
                "hide-header-on-scroll", "scroll-to-top",
                "hide-system-bars", "haptic-feedback", "server",
                "downloads", "app-lock", "hide-in-recents",
                "panic-button", "search-history",
                "auto-cache-clear", "app-cache", "episodes",
                "about", "reset", "wipe-all-data"
            ),
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        )
        // Ids are unique within each group and map to the item
        // keys Settings search already scrolls to.
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER.size,
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER.toSet().size
        )
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.size,
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.toSet().size
        )
        assertEquals(
            "settings-backup",
            SettingsSectionOrderLogic.itemKey("backup")
        )
    }

    @Test
    fun sanitizeNeverDropsOrDuplicatesASection() {
        // Unknown + duplicated ids ignored, missing appended in
        // default order.
        assertEquals(
            listOf("backup", "theme", "player", "font", "followed-series"),
            SettingsSectionOrderLogic.sanitize(
                listOf("backup", "nope", "backup", "theme"), main
            )
        )
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            SettingsSectionOrderLogic.sanitize(emptyList(), advanced)
        )
    }

    @Test
    fun visibleOrderGatesPhoneOnlyCardsOnTv() {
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
        assertFalse("hide-bottom-bar-on-scroll" in advancedTv)
        assertFalse("hide-header-on-scroll" in advancedTv)
        assertFalse("scroll-to-top" in advancedTv)
        assertFalse("hide-system-bars" in advancedTv)
        assertEquals(16, advancedTv.size)
        // Phone shows everything; round 115 regrouping makes
        // each heading group contiguous (group order = first
        // appearance in the stored order, within-group order
        // preserved), so a reversed stored order composes
        // regrouped, never interleaved under wrong headings.
        assertEquals(
            SettingsSectionOrderLogic.regroupAdvanced(
                SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.reversed()
            ),
            SettingsSectionOrderLogic.visibleOrder(
                SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.reversed(),
                advanced, isTv = false
            )
        )
    }

    @Test
    fun mergeVisiblePreservesHiddenCardsSlots() {
        // A TV drag of the visible front cards must not move the
        // hidden Followed series / Backup slots.
        assertEquals(
            listOf("font", "theme", "player", "followed-series", "backup"),
            SettingsSectionOrderLogic.mergeVisible(
                SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER,
                listOf("font", "theme", "player"),
                main
            )
        )
    }

    @Test
    fun dragStepSwapsDownAndKeepsCardUnderFinger() {
        val ids = listOf("a", "b", "c")
        val heights = listOf(100f, 100f, 100f)
        // Centre just entering the neighbour's slot swaps early
        // (the shared 0.10 fraction), and the offset drops by
        // the neighbour's height so the card stays put on screen.
        val step = SettingsSectionOrderLogic.dragStep(ids, "a", 61f, heights)
        assertEquals(listOf("b", "a", "c"), step.ids)
        assertEquals(-39f, step.offsetY, 0.001f)
        // Short of the threshold: no swap, offset untouched.
        val none = SettingsSectionOrderLogic.dragStep(ids, "a", 60f, heights)
        assertEquals(ids, none.ids)
        assertEquals(60f, none.offsetY, 0.001f)
    }

    @Test
    fun dragStepSwapsUpSymmetrically() {
        val step = SettingsSectionOrderLogic.dragStep(
            listOf("a", "b", "c"), "c", -61f, listOf(100f, 100f, 100f)
        )
        assertEquals(listOf("a", "c", "b"), step.ids)
        assertEquals(39f, step.offsetY, 0.001f)
    }

    @Test
    fun dragStepUsesNeighbourHeightForUnequalCards() {
        // A tall expanded card (200) dragged over a short one
        // (80): the slot jump is the neighbour's height.
        val step = SettingsSectionOrderLogic.dragStep(
            listOf("a", "b"), "a", 109f, listOf(200f, 80f)
        )
        assertEquals(listOf("b", "a"), step.ids)
        assertEquals(29f, step.offsetY, 0.001f)
    }

    @Test
    fun dragStepClampsAtGroupEnds() {
        // However far the finger travels, the card stops at the
        // group's last slot — it can never cross into the other
        // group (the Advanced header stays between them).
        val step = SettingsSectionOrderLogic.dragStep(
            listOf("a", "b", "c"), "a", 10_000f, listOf(100f, 100f, 100f)
        )
        assertEquals(listOf("b", "c", "a"), step.ids)
        assertEquals(50f, step.offsetY, 0.001f)
        val up = SettingsSectionOrderLogic.dragStep(
            listOf("a", "b", "c"), "c", -10_000f, listOf(100f, 100f, 100f)
        )
        assertEquals(listOf("c", "a", "b"), up.ids)
    }

    @Test
    fun dragPickupOnlyFromCardHeaderZone() {
        val zonePx = 252f // 84dp at 3x density
        assertTrue(SettingsSectionOrderLogic.isDragStart(0f, zonePx))
        assertTrue(SettingsSectionOrderLogic.isDragStart(zonePx, zonePx))
        // Deeper inside an expanded card the press belongs to
        // its controls, never to the section drag.
        assertFalse(
            SettingsSectionOrderLogic.isDragStart(zonePx + 1f, zonePx)
        )
        assertEquals(84f, SettingsSectionOrderLogic.HEADER_ZONE_DP, 0.001f)
    }

    @Test
    fun encodeDecodeRoundTrips() {
        val ids = listOf("backup", "theme", "player")
        assertEquals(
            ids,
            SettingsSectionOrderLogic.decode(
                SettingsSectionOrderLogic.encode(ids)
            )
        )
        assertEquals(
            emptyList<String>(), SettingsSectionOrderLogic.decode(null)
        )
        assertEquals(
            listOf("theme", "font"),
            SettingsSectionOrderLogic.decode(" theme, ,font,theme ")
        )
    }

    @Test
    fun searchScrollOrderFollowsCustomDragOrder() {
        val mainReversed =
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER.reversed()
        val advancedReversed =
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.reversed()
        val order = SettingsSearchIndex.itemOrder(
            isTv = false, advancedExpanded = true,
            mainOrder = mainReversed, advancedOrder = advancedReversed
        )
        assertEquals(
            listOf(
                "settings-header", "settings-search",
                "settings-backup", "settings-followed-series",
                "settings-font", "settings-theme", "settings-player",
                "settings-advanced-header", "settings-wipe-all-data"
            ),
            order.take(9)
        )
        assertEquals("settings-title-language", order[order.size - 2])
        assertEquals("settings-bottom-space", order.last())
        // A search result scrolls to its card's new slot.
        assertEquals(
            5,
            SettingsSearchIndex.itemIndex(
                "settings-theme", isTv = false, advancedExpanded = true,
                mainOrder = mainReversed,
                advancedOrder = advancedReversed
            )
        )
        assertEquals(
            10,
            SettingsSearchIndex.itemIndex(
                "settings-about", isTv = false, advancedExpanded = true,
                mainOrder = mainReversed,
                advancedOrder = advancedReversed
            )
        )
        // Every searchable main-list entry still points at a
        // composed key under a custom order, phone and TV.
        for (isTv in listOf(false, true)) {
            val keys = SettingsSearchIndex.itemOrder(
                isTv = isTv, advancedExpanded = true,
                mainOrder = mainReversed,
                advancedOrder = advancedReversed
            )
            for (entry in SettingsSearchIndex.ENTRIES) {
                if (entry.destination == SettingsDestination.FRONT ||
                    entry.destination == SettingsDestination.ADVANCED
                ) {
                    if (isTv && entry.itemKey in setOf(
                            "settings-backup",
                            "settings-followed-series",
                            "settings-hide-bottom-bar-on-scroll",
                            "settings-hide-header-on-scroll",
                            "settings-scroll-to-top",
                            "settings-hide-system-bars",
                            "settings-haptic-feedback"
                        )
                    ) {
                        continue
                    }
                    assertTrue(entry.id, entry.itemKey in keys)
                }
            }
        }
    }

    @Test
    fun defaultSearchOrderFollowsGroupedDefaults() {
        // No drag yet: exactly the round-112 default list.
        assertEquals(
            listOf(
                "settings-header", "settings-search",
                "settings-player", "settings-theme", "settings-font",
                "settings-followed-series", "settings-backup",
                "settings-advanced-header",
                "settings-bottom-space"
            ),
            SettingsSearchIndex.itemOrder(
                isTv = false, advancedExpanded = false
            )
        )
    }

    @Test
    fun backupFieldsRoundTripAndOldBackupsLeaveOrderAlone() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                settingsMainSectionOrder = listOf(
                    "backup", "theme", "player", "font",
                    "followed-series"
                ),
                settingsAdvancedSectionOrder =
                    SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
                        .reversed()
            )
        )
        val parsed = BackupUtils.parseBackupData(
            BackupUtils.encodeBackupData(data)
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok)
            .data.preferences
        assertEquals(
            listOf("backup", "theme", "player", "font", "followed-series"),
            prefs?.settingsMainSectionOrder
        )
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.reversed(),
            prefs?.settingsAdvancedSectionOrder
        )
        // A backup written before round 105 carries neither
        // field: both decode null, and import leaves the current
        // orders untouched (applyImported's null rule).
        val old = BackupUtils.parseBackupData(
            """{"formatVersion":1,"preferences":{}}"""
        )
        assertTrue(old is BackupUtils.BackupParseResult.Ok)
        val oldPrefs = (old as BackupUtils.BackupParseResult.Ok)
            .data.preferences
        assertNull(oldPrefs?.settingsMainSectionOrder)
        assertNull(oldPrefs?.settingsAdvancedSectionOrder)
        // A present-but-foreign order sanitizes, never dropping
        // a section. Round 115: it is also regrouped contiguous
        // by heading group — About's group first (about, then
        // its mates reset/wipe in default order), then Server's
        // (server, downloads), then the remaining groups in
        // default order.
        assertEquals(
            listOf(
                "about", "reset", "wipe-all-data",
                "server", "downloads",
                "title-language", "card-display",
                "section-visibility",
                "bottom-bar-custom", "hide-bottom-bar-on-scroll",
                "hide-header-on-scroll", "scroll-to-top",
                // haptic-feedback was absent from the imported
                // order: the migration anchors it after
                // hide-system-bars (its default spot, round 116).
                "hide-system-bars", "haptic-feedback",
                "app-lock", "hide-in-recents", "panic-button",
                "search-history", "auto-cache-clear",
                "app-cache", "episodes"
            ),
            SettingsSectionOrderLogic.resolveBackup(
                listOf("about", "unknown", "about", "server"), advanced
            )
        )
    }
}
