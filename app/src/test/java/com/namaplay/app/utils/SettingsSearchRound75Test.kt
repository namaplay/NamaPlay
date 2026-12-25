package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 75, item 2b — Settings search: fa/en matching over titles,
 * hints and keywords, normalisation (Arabic-script variants, ZWNJ,
 * Persian digits), scoring, and the Settings list order a result
 * scrolls by (front list, Advanced, TV gating).
 */
class SettingsSearchRound75Test {

    private fun entry(
        id: String,
        title: Int,
        hint: Int? = null,
        keywords: String = ""
    ) = SettingsSearchEntry(
        id, title, hint, SettingsDestination.FRONT, "settings-$id", keywords
    )

    private val texts = mapOf(
        1 to "Clear Cache",
        2 to "Automatic cache clearing",
        3 to "پاک کردن کش",
        4 to "App lock",
        5 to "قفل برنامه با اثر انگشت"
    )
    private val entries = listOf(
        entry("app-cache", 1, keywords = "کش حافظه storage"),
        entry("auto-cache", 2, keywords = "کش خودکار"),
        entry("app-lock", 4, hint = 5, keywords = "fingerprint pin")
    )

    @Test
    fun blankQueryMatchesNothing() {
        assertTrue(SettingsSearchIndex.search("", entries) { texts[it] ?: "" }.isEmpty())
        assertTrue(SettingsSearchIndex.search("  ", entries) { texts[it] ?: "" }.isEmpty())
    }

    @Test
    fun titlePrefixOutranksTitleContains() {
        val results = SettingsSearchIndex.search("cache", entries) { texts[it] ?: "" }
        // "Automatic cache clearing" contains it; neither title
        // starts with it, both match, order stays stable.
        assertEquals(listOf("app-cache", "auto-cache"), results.map { it.id })
        val clear = SettingsSearchIndex.search("clear", entries) { texts[it] ?: "" }
        assertEquals(listOf("app-cache", "auto-cache"), clear.map { it.id })
    }

    @Test
    fun persianKeywordFindsEnglishTitleAndViceVersa() {
        val fa = SettingsSearchIndex.search("کش", entries) { texts[it] ?: "" }
        assertEquals(setOf("app-cache", "auto-cache"), fa.map { it.id }.toSet())
        val en = SettingsSearchIndex.search("fingerprint", entries) { texts[it] ?: "" }
        assertEquals(listOf("app-lock"), en.map { it.id })
        // Hint text is searched too.
        val hint = SettingsSearchIndex.search("اثر انگشت", entries) { texts[it] ?: "" }
        assertEquals(listOf("app-lock"), hint.map { it.id })
    }

    @Test
    fun everyTokenMustMatch() {
        val both = SettingsSearchIndex.search("cache clearing", entries) {
            texts[it] ?: ""
        }
        assertEquals(listOf("auto-cache"), both.map { it.id })
        val none = SettingsSearchIndex.search("cache lock", entries) {
            texts[it] ?: ""
        }
        assertTrue(none.isEmpty())
    }

    @Test
    fun normalizeFoldsScriptVariantsAndDigits() {
        // Arabic yeh/kaf, ZWNJ, Persian digits, case, spacing.
        assertEquals("یک 123", SettingsSearchIndex.normalize("يك ۱۲۳"))
        assertEquals("پس زمینه", SettingsSearchIndex.normalize("پس‌زمینه"))
        assertEquals("cache", SettingsSearchIndex.normalize("  CACHE "))
        assertEquals("می شود", SettingsSearchIndex.normalize("مي‌شود"))
    }

    @Test
    fun realIndexFindsSettingsByKeywordInBothLanguages() {
        // Resolver returns nothing: matches come from keywords only,
        // which is what makes the other language findable.
        val fa = SettingsSearchIndex.search("کش") { "" }.map { it.id }
        assertTrue("app-cache" in fa)
        assertTrue("auto-cache" in fa)
        val en = SettingsSearchIndex.search("wallpaper") { "" }.map { it.id }
        assertEquals(listOf("custom-background"), en)
        val channel = SettingsSearchIndex.search("لوگو") { "" }.map { it.id }
        assertTrue("card-channel-logo" in channel)
    }

    @Test
    fun indexCoversFrontAdvancedAndSubPages() {
        val destinations = SettingsSearchIndex.ENTRIES.map { it.destination }.toSet()
        assertEquals(SettingsDestination.entries.toSet(), destinations)
        // Every main-list entry points at a real composed item key.
        val order = SettingsSearchIndex.itemOrder(isTv = false, advancedExpanded = true)
        for (entry in SettingsSearchIndex.ENTRIES) {
            if (entry.destination == SettingsDestination.FRONT ||
                entry.destination == SettingsDestination.ADVANCED
            ) {
                assertTrue(entry.id, entry.itemKey in order)
            }
        }
        // Ids are unique (result focus keys derive from them).
        val ids = SettingsSearchIndex.ENTRIES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun itemOrderMatchesRound112Layout() {
        // Round 76, item 3: font + followed series back on the
        // front list; card personalisation («شخصی‌سازی کارت‌ها»)
        // in Advanced. Round 112 grouped default order: Player
        // first on the front list, display cards first in
        // Advanced, About before reset/wipe.
        val collapsed = SettingsSearchIndex.itemOrder(isTv = false, advancedExpanded = false)
        assertEquals(
            listOf(
                "settings-header", "settings-search", "settings-player",
                "settings-theme", "settings-font",
                "settings-followed-series", "settings-backup",
                "settings-advanced-header", "settings-bottom-space"
            ),
            collapsed
        )
        val expanded = SettingsSearchIndex.itemOrder(isTv = false, advancedExpanded = true)
        val advanced = expanded.subList(
            expanded.indexOf("settings-advanced-header") + 1,
            expanded.indexOf("settings-bottom-space")
        )
        assertEquals(
            listOf(
                "settings-title-language", "settings-card-display",
                "settings-section-visibility",
                "settings-bottom-bar-custom",
                "settings-hide-bottom-bar-on-scroll",
                "settings-hide-header-on-scroll",
                "settings-scroll-to-top"
            ),
            advanced.take(7)
        )
        // Round 85, item 4: the About card (version + update,
        // replacing the round-82 read-only version card);
        // round 112 puts it before reset/wipe at the end of
        // Advanced, and about/version/update search entries
        // all land on it.
        assertEquals(
            listOf(
                "settings-about", "settings-reset",
                "settings-wipe-all-data"
            ),
            advanced.takeLast(3)
        )
        val aboutById = SettingsSearchIndex.ENTRIES.associateBy { it.id }
        for (id in listOf("about", "version", "update")) {
            assertEquals(id, SettingsDestination.ADVANCED,
                aboutById.getValue(id).destination)
            assertEquals(id, "settings-about",
                aboutById.getValue(id).itemKey)
        }
        // Font/followed are front, not in Advanced any more; the
        // card entries point into Advanced so search expands it.
        assertFalse("settings-font" in advanced)
        assertFalse("settings-followed-series" in advanced)
        val byId = SettingsSearchIndex.ENTRIES.associateBy { it.id }
        assertEquals(
            SettingsDestination.FRONT, byId.getValue("font").destination)
        assertEquals(
            SettingsDestination.FRONT, byId.getValue("followed").destination)
        for (id in listOf(
            "card-personalisation", "card-country", "card-year",
            "card-rating", "card-type", "card-details-flag",
            "card-channel-logo", "card-channel-name",
            "card-channel-category"
        )) {
            assertEquals(id, SettingsDestination.ADVANCED,
                byId.getValue(id).destination)
            assertEquals(id, "settings-card-display",
                byId.getValue(id).itemKey)
        }
    }

    @Test
    fun itemOrderOnTvDropsPhoneOnlyCards() {
        val tv = SettingsSearchIndex.itemOrder(isTv = true, advancedExpanded = true)
        assertFalse("settings-backup" in tv)
        assertFalse("settings-followed-series" in tv)
        assertFalse("settings-hide-bottom-bar-on-scroll" in tv)
        assertFalse("settings-hide-system-bars" in tv)
        assertTrue("settings-card-display" in tv)
        assertTrue("settings-font" in tv)
        assertEquals(
            tv.indexOf("settings-server"),
            SettingsSearchIndex.itemIndex("settings-server", isTv = true, advancedExpanded = true)
        )
        assertEquals(
            -1,
            SettingsSearchIndex.itemIndex("settings-server", isTv = false, advancedExpanded = false)
        )
    }
}
