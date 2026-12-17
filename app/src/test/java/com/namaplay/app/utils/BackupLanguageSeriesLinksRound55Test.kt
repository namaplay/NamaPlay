package com.namaplay.app.utils

import com.namaplay.app.data.model.SeriesLinkSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 55 (Worker F) — backup now carries the app language and the
 * per-series link selections, the two pieces of user state the
 * package-rename migration would otherwise lose.
 *
 * The load-bearing rule: a backup written BEFORE these fields existed
 * (the installed v2.54.0 migration export) must import without
 * resetting either one — missing decodes as null, and null means
 * "leave the current value unchanged", never "restore the default".
 */
class BackupLanguageSeriesLinksRound55Test {

    private val selections = mapOf(
        7 to SeriesLinkSelection(
            seasonId = 2, quality = "720",
            qualityBySeason = mapOf(1 to "480", 2 to "720")
        ),
        9 to SeriesLinkSelection(seasonId = 1, quality = null)
    )

    private fun backupWithBoth(): BackupUtils.BackupData = BackupUtils.BackupData(
        formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
        appVersion = "2.55.0",
        exportedAt = 1_765_600_000_000L,
        preferences = BackupUtils.BackupPreferences(
            appLanguage = LanguageUtils.LANGUAGE_FARSI
        ),
        seriesLinkSelections = selections
    )

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }

    // ---- Export contains both fields; import restores them ----

    @Test
    fun exportContainsLanguageAndSeriesLinkSelections() {
        val exported = BackupUtils.encodeBackupData(backupWithBoth())
        assertTrue(exported.contains("\"appLanguage\": \"fa\""))
        assertTrue(exported.contains("\"seriesLinkSelections\""))
        // Series ids are the map keys, selections verbatim.
        assertTrue(exported.contains("\"7\""))
        assertTrue(exported.contains("\"qualityBySeason\""))
    }

    @Test
    fun roundTripRestoresLanguageAndSelectionsVerbatim() {
        val data = backupWithBoth()
        val parsed = parseOk(BackupUtils.encodeBackupData(data))
        assertEquals(data, parsed)
        assertEquals("fa", parsed.preferences!!.appLanguage)
        assertEquals(selections, parsed.seriesLinkSelections)
        // And the import decisions apply them: language switches,
        // every selection is fresh on an empty install.
        assertEquals(
            "fa",
            BackupUtils.languageToApply(
                current = LanguageUtils.LANGUAGE_ENGLISH,
                imported = parsed.preferences!!.appLanguage
            )
        )
        assertEquals(
            selections,
            BackupUtils.freshSeriesLinkSelections(emptySet(), parsed.seriesLinkSelections!!)
        )
    }

    // ---- Missing fields: leave current values unchanged ----

    @Test
    fun backupMissingBothFieldsLeavesCurrentValuesUnchanged() {
        // The v2.54.0 shape: preferences present but no appLanguage
        // (and no auto-cache fields), no seriesLinkSelections section.
        val v254Shape = """
            {
                "formatVersion": 1,
                "appVersion": "2.54.0",
                "exportedAt": 1765600000000,
                "favorites": [],
                "preferences": {
                    "favoritesSort": "CUSTOM",
                    "viewMode": "grid",
                    "searchHistoryEnabled": true,
                    "hideSystemBarsEnabled": true
                },
                "filterPillOrder": ["all", "movie"]
            }
        """.trimIndent()
        val parsed = parseOk(v254Shape)
        assertNull(parsed.preferences!!.appLanguage)
        assertNull(parsed.seriesLinkSelections)
        // Whatever language the new install already uses survives:
        // languageToApply says "no change" for both, so import never
        // calls saveLanguage and never recreates.
        assertNull(
            BackupUtils.languageToApply(LanguageUtils.LANGUAGE_FARSI, parsed.preferences!!.appLanguage)
        )
        assertNull(
            BackupUtils.languageToApply(LanguageUtils.LANGUAGE_ENGLISH, parsed.preferences!!.appLanguage)
        )
    }

    @Test
    fun oldFormatBackupWithoutFormatVersionOrNewFieldsStillImports() {
        // Pre-round-54 exporter shape (no formatVersion) AND no new
        // fields: the rescue path still recognises and restores it.
        val oldShape = """
            {
                "appVersion": "2.53.0",
                "exportedAt": 1765000000000,
                "searchHistory": ["قدیمی"],
                "preferences": { "viewMode": "grid" }
            }
        """.trimIndent()
        val parsed = parseOk(oldShape)
        assertEquals(listOf("قدیمی"), parsed.searchHistory)
        assertNull(parsed.preferences!!.appLanguage)
        assertNull(parsed.seriesLinkSelections)
    }

    // ---- Language validation / no-op cases ----

    @Test
    fun languageToApplyOnlyForValidDifferentLanguage() {
        assertEquals("fa", BackupUtils.languageToApply("en", "fa"))
        assertEquals("en", BackupUtils.languageToApply("fa", "en"))
        // Same language: already in effect, no recreate.
        assertNull(BackupUtils.languageToApply("fa", "fa"))
        assertNull(BackupUtils.languageToApply("en", "en"))
        // Missing or unknown values never touch the current language.
        assertNull(BackupUtils.languageToApply("fa", null))
        assertNull(BackupUtils.languageToApply("fa", "de"))
        assertNull(BackupUtils.languageToApply("fa", ""))
        assertNull(BackupUtils.languageToApply("en", "FA"))
    }

    // ---- Series link selections merge like other collections ----

    @Test
    fun seriesLinkSelectionsMergeKeepingLocalChoice() {
        // Series 7 already has a local selection: it wins, untouched.
        // Series 9 is missing locally: it is added.
        val fresh = BackupUtils.freshSeriesLinkSelections(
            existingIds = setOf(7),
            imported = selections
        )
        assertEquals(mapOf(9 to selections.getValue(9)), fresh)
        // Nothing imported / everything already present: no writes.
        assertTrue(
            BackupUtils.freshSeriesLinkSelections(setOf(7, 9), selections).isEmpty()
        )
        assertTrue(
            BackupUtils.freshSeriesLinkSelections(setOf(7), emptyMap()).isEmpty()
        )
    }

    @Test
    fun emptySelectionsExportAsNullSectionAndImportAsNoOp() {
        // buildBackupJson writes null when nothing is stored (same as
        // filterPillOrder); the section still appears in the file and
        // decodes back to null = leave current selections alone.
        val exported = BackupUtils.encodeBackupData(
            BackupUtils.BackupData(
                preferences = BackupUtils.BackupPreferences(
                    appLanguage = LanguageUtils.LANGUAGE_ENGLISH
                ),
                seriesLinkSelections = null
            )
        )
        assertTrue(exported.contains("\"appLanguage\": \"en\""))
        assertTrue(exported.contains("\"seriesLinkSelections\": null"))
        assertFalse(exported.contains("\"appLanguage\": null"))
        assertNull(parseOk(exported).seriesLinkSelections)
    }
}
