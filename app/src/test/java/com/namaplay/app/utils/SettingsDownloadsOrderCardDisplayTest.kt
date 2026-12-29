package com.namaplay.app.utils

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 104, worker C — Settings only:
 * (1) in Advanced → Downloads, the simultaneous-downloads
 * section sits above Wi-Fi-only (folder first, notifications
 * after, as before), and the Settings search index lists
 * them in the same order;
 * (2) «شخصی‌سازی کارت‌ها» / Card personalisation is renamed
 * «نمایش کارت‌ها» / Card display — the section only chooses
 * what movie/series/channel cards show, like its neighbour
 * «نمایش بخش‌ها» / Section display. Internal keys stay
 * stable (resource names, search-entry id, item/focus keys);
 * the old words remain only as invisible search synonyms.
 */
class SettingsDownloadsOrderCardDisplayTest {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    @Test
    fun simultaneousDownloadsSitAboveWifiOnlyInSettings() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/" +
                "SettingsScreen.kt"
        )
        val folder = screen.indexOf("settings_downloads_folder_title")
        val concurrent =
            screen.indexOf("settings_downloads_concurrent_title")
        val wifi = screen.indexOf("settings_downloads_wifi_title")
        val notifications =
            screen.indexOf("settings_downloads_notifications_title")
        assertTrue(folder in 0 until concurrent)
        assertTrue(concurrent in 0 until wifi)
        assertTrue(wifi in 0 until notifications)
        // Same controls, same focus keys — only the order moved.
        assertTrue(screen.contains("\"settings-downloads-wifi\""))
        assertTrue(
            screen.contains("\"settings-downloads-concurrent-\$count\"")
        )
        assertTrue(screen.contains("DownloadSettings.updateWifiOnly"))
        assertTrue(
            screen.contains("DownloadSettings.updateMaxConcurrent")
        )
    }

    @Test
    fun searchIndexListsDownloadsInTheSameOrder() {
        val ids = SettingsSearchIndex.ENTRIES.map { it.id }
        val folder = ids.indexOf("downloads-folder")
        val concurrent = ids.indexOf("downloads-concurrent")
        val wifi = ids.indexOf("downloads-wifi")
        val notifications = ids.indexOf("downloads-notifications")
        assertTrue(folder in 0 until concurrent)
        assertTrue(concurrent in 0 until wifi)
        assertTrue(wifi in 0 until notifications)
    }

    @Test
    fun cardSectionIsCardDisplayInFaAndEn() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        // Internal resource names unchanged; only the visible
        // titles moved, fa/en in parity, both shorter than the
        // old titles so nothing truncates that fitted before.
        assertTrue(
            en.contains(
                "<string name=\"card_personalisation_title\">" +
                    "Card display</string>"
            )
        )
        assertTrue(
            fa.contains(
                "<string name=\"card_personalisation_title\">" +
                    "نمایش کارت‌ها</string>"
            )
        )
        assertFalse(en.contains(">Card personalisation<"))
        assertFalse(fa.contains(">شخصی‌سازی کارت‌ها<"))
        // Hints already say what the section does; unchanged.
        assertTrue(
            en.contains(
                "What movie, series and channel cards show"
            )
        )
        assertTrue(
            fa.contains(
                "آنچه روی کارت‌های فیلم، سریال و شبکه دیده می‌شود"
            )
        )
        // Search entry: stable id/item key, new title resource,
        // findable by the new words in both languages.
        val entry = SettingsSearchIndex.ENTRIES
            .first { it.id == "card-personalisation" }
        assertTrue(entry.itemKey == "settings-card-display")
        assertTrue(entry.keywords.contains("نمایش"))
        assertTrue(entry.keywords.contains("display"))
    }
}
