package com.namaplay.app.utils

import com.namaplay.app.utils.SettingsSectionOrderLogic.AdvancedGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 115 — Advanced («پیشرفته») headings audit.
 *
 * Jason's saved order predated the round-112 grouping, so its
 * cards interleaved the heading groups; the round-114 dedupe
 * then showed each heading once and left every later card of
 * an already-headed group under the wrong heading (Persian
 * titles under History & cache, section display under
 * Navigation, downloads under Display, hide-system-bars under
 * Server & downloads…). The mapping itself was already exact;
 * the fix regroups the Advanced order in sanitize — group
 * order by first appearance, within-group order preserved —
 * and heads each contiguous run, so every heading appears
 * exactly once over exactly its own cards, whatever the saved
 * order, a backup import, a TV subset, or a cross-group drag.
 */
class Round115AdvancedHeadingsTest {

    private val advanced = SettingsSectionOrderLogic.Group.ADVANCED

    /** Exact census: every Advanced card -> its heading. */
    private val census: Map<String, AdvancedGroup> = mapOf(
        // نمایش / Display
        "title-language" to AdvancedGroup.DISPLAY,
        "card-display" to AdvancedGroup.DISPLAY,
        "section-visibility" to AdvancedGroup.DISPLAY,
        // ناوبری و تعامل / Navigation & interaction
        "bottom-bar-custom" to AdvancedGroup.NAVIGATION,
        "hide-bottom-bar-on-scroll" to AdvancedGroup.NAVIGATION,
        "hide-header-on-scroll" to AdvancedGroup.NAVIGATION,
        "scroll-to-top" to AdvancedGroup.NAVIGATION,
        "hide-system-bars" to AdvancedGroup.NAVIGATION,
        "haptic-feedback" to AdvancedGroup.NAVIGATION,
        // سرور و بارگیری‌ها / Server & downloads
        "server" to AdvancedGroup.SERVER_DOWNLOADS,
        "downloads" to AdvancedGroup.SERVER_DOWNLOADS,
        // حریم خصوصی و ایمنی / Privacy & safety
        "app-lock" to AdvancedGroup.PRIVACY_SAFETY,
        "hide-in-recents" to AdvancedGroup.PRIVACY_SAFETY,
        "panic-button" to AdvancedGroup.PRIVACY_SAFETY,
        // سابقه و حافظهٔ پنهان / History & cache
        "search-history" to AdvancedGroup.HISTORY_CACHE,
        "auto-cache-clear" to AdvancedGroup.HISTORY_CACHE,
        "app-cache" to AdvancedGroup.HISTORY_CACHE,
        "episodes" to AdvancedGroup.HISTORY_CACHE,
        // درباره و بازنشانی / About & reset
        "about" to AdvancedGroup.ABOUT_RESET,
        "reset" to AdvancedGroup.ABOUT_RESET,
        "wipe-all-data" to AdvancedGroup.ABOUT_RESET
    )

    @Test
    fun censusCoversEveryAdvancedCardExactlyOnce() {
        assertEquals(21, census.size)
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.toSet(),
            census.keys
        )
        census.forEach { (id, group) ->
            assertEquals(id, group, SettingsSectionOrderLogic.advancedGroupOf(id))
        }
        // Every heading has at least one card; no orphan heading.
        assertEquals(
            AdvancedGroup.entries.toSet(),
            census.values.toSet()
        )
    }

    /**
     * The heading in force above each card, walking the list
     * the way the screen renders it.
     */
    private fun headingsInForce(ids: List<String>): List<AdvancedGroup?> {
        var current: AdvancedGroup? = null
        return ids.indices.map { index ->
            SettingsSectionOrderLogic.advancedHeadingAt(ids, index)
                ?.let { current = it }
            current
        }
    }

    private fun assertEachCardUnderItsOwnHeading(ids: List<String>) {
        val inForce = headingsInForce(ids)
        ids.forEachIndexed { index, id ->
            assertEquals(
                "$id under wrong heading in $ids",
                census[id], inForce[index]
            )
        }
        // Each heading rendered exactly once.
        val rendered = ids.indices.mapNotNull { index ->
            SettingsSectionOrderLogic.advancedHeadingAt(ids, index)
        }
        assertEquals(rendered.size, rendered.toSet().size)
        assertEquals(
            ids.mapNotNull { census[it] }.toSet(), rendered.toSet()
        )
    }

    @Test
    fun screenshotInterleavedOrderRegroupsUnderOwnHeadings() {
        // Jason's screenshot order (round 115): server, card
        // display, watched/cache/auto-clean/search history,
        // Persian titles, navigation toggles, section display,
        // downloads, system bars, privacy, about/reset.
        val saved = listOf(
            "server", "card-display", "episodes", "app-cache",
            "auto-cache-clear", "search-history", "title-language",
            "hide-bottom-bar-on-scroll", "hide-header-on-scroll",
            "scroll-to-top", "haptic-feedback", "bottom-bar-custom",
            "section-visibility", "downloads", "hide-system-bars",
            "app-lock", "hide-in-recents", "panic-button",
            "about", "reset", "wipe-all-data"
        )
        val order = SettingsSectionOrderLogic.sanitize(saved, advanced)
        // Group order = first appearance in the saved order;
        // within-group relative order = the saved order.
        assertEquals(
            listOf(
                "server", "downloads",
                "card-display", "title-language",
                "section-visibility",
                "episodes", "app-cache", "auto-cache-clear",
                "search-history",
                "hide-bottom-bar-on-scroll",
                "hide-header-on-scroll", "scroll-to-top",
                "haptic-feedback", "bottom-bar-custom",
                "hide-system-bars",
                "app-lock", "hide-in-recents", "panic-button",
                "about", "reset", "wipe-all-data"
            ),
            order
        )
        assertEachCardUnderItsOwnHeading(order)
        // Idempotent: the regrouped order is a fixed point, so
        // persisting and reloading never shuffles again.
        assertEquals(
            order, SettingsSectionOrderLogic.sanitize(order, advanced)
        )
    }

    @Test
    fun defaultAndReversedOrdersAreAlreadyContiguous() {
        val default = SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        assertEquals(
            default,
            SettingsSectionOrderLogic.sanitize(default, advanced)
        )
        assertEachCardUnderItsOwnHeading(default)
        // A fully reversed saved order keeps its group order
        // (About first) and within-group order exactly.
        val reversed = default.reversed()
        assertEquals(
            reversed,
            SettingsSectionOrderLogic.sanitize(reversed, advanced)
        )
        assertEachCardUnderItsOwnHeading(reversed)
    }

    @Test
    fun partialAndBackupOrdersRegroupToo() {
        // Only Server dragged to the top of an old backup: its
        // group leads, downloads joins it, the rest follow in
        // default group order.
        val order = SettingsSectionOrderLogic.resolveBackup(
            listOf("server"), advanced
        )
        assertEquals(listOf("server", "downloads"), order.take(2))
        assertEquals(21, order.size)
        assertEachCardUnderItsOwnHeading(order)
    }

    @Test
    fun crossGroupDragLandsAtOwnGroupEnd() {
        // Drag Persian titles (Display) down into the Navigation
        // block: on drop it lands last in Display, headings stay
        // once each, nothing else moves.
        val dragged = SettingsSectionOrderLogic.finalOrder(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            origin = 0, target = 5
        )
        val order = SettingsSectionOrderLogic.mergeVisible(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            dragged, advanced
        )
        assertEquals(
            listOf(
                "card-display", "section-visibility",
                "title-language"
            ),
            order.take(3)
        )
        assertEquals(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER.drop(3),
            order.drop(3)
        )
        assertEachCardUnderItsOwnHeading(order)
        // A within-group drag is preserved exactly.
        val within = SettingsSectionOrderLogic.finalOrder(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
            origin = 2, target = 0
        )
        assertEquals(
            within,
            SettingsSectionOrderLogic.mergeVisible(
                SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER,
                within, advanced
            )
        )
    }

    @Test
    fun tvSubsetHeadingsStayOnceAndCorrect() {
        val tv = SettingsSectionOrderLogic.visibleOrder(
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
                .reversed(),
            advanced, isTv = true
        )
        assertTrue("haptic-feedback" !in tv)
        assertEachCardUnderItsOwnHeading(tv)
    }

    @Test
    fun mainOrderIsNotRegrouped() {
        val main = SettingsSectionOrderLogic.Group.MAIN
        val saved = SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
            .reversed()
        assertEquals(
            saved, SettingsSectionOrderLogic.sanitize(saved, main)
        )
    }
}
