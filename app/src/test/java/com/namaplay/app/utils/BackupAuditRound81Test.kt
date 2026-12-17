package com.namaplay.app.utils

import com.namaplay.app.data.model.BufferPreset
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.WatchedEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.TimeZone

/**
 * Round 81, items 8+9 — automatic backup + full backup audit.
 *
 * Item 9 defects pinned here (all found by auditing export/import
 * against every persisted store):
 * - a field absent from an old backup decoded as its default and
 *   import overwrote the current choice (app lock turned OFF by
 *   restoring a pre-app-lock backup); absent now means unchanged;
 * - playback merge kept the local record and dropped a NEWER
 *   imported position for the same title;
 * - watched/search merges stored and counted in-file duplicates,
 *   and search counted queries the 20-cap then truncated away;
 * - formatVersion "1"/1.5 slipped through the missing-version path;
 * - an unknown BufferPreset name failed the whole import;
 * - import read the picked file unbounded (OOM on a wrong file).
 *
 * Item 8: schedule math, custom-interval parsing (Persian digits),
 * file naming (Jalali in fa), retention pruning, and the
 * automatic-backup settings round-tripping inside a backup file.
 */
class BackupAuditRound81Test {

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }

    private fun record(id: Int, positionMs: Long, updatedAt: Long) = PlaybackRecord(
        type = "movie", contentId = id, title = "T$id", image = "",
        url = "https://example.invalid/$id.mp4", quality = "720",
        sourceType = "mp4", positionMs = positionMs,
        durationMs = 7_200_000L, updatedAt = updatedAt
    )

    // ---- Previous-version (v2.80.0) fixture ----

    @Test
    fun previousVersionBackupShapeImportsWithEverySection() {
        // Shape written by v2.80.0: every section incl. round-79
        // searchCountryOrder and round-77 scrollToTopEnabled, but
        // no autoBackupSettings / welcomeCompleted (round 81).
        val v280 = """
            {
                "formatVersion": 1,
                "appVersion": "2.80.0",
                "exportedAt": 1765900000000,
                "favorites": [],
                "favoriteGroups": [],
                "playbackHistory": [],
                "watchedEpisodes": [],
                "favoriteChannels": [],
                "searchHistory": ["فیلم"],
                "subtitleSettings": {"textSize": 19.0},
                "videoPlayerSettings": {"seekTimeSeconds": 15, "bufferPreset": "WEAK"},
                "fontSettings": {"fontType": "VAZIRMATN"},
                "themeSettings": {"themeMode": "DARK", "style": "DEFAULT",
                    "primaryColorArgb": -16777216, "secondaryColorArgb": -1},
                "serverSettings": {"automatic": false, "currentServer": 2,
                    "server2Url": "", "server3Url": "", "timeoutPreset": "NORMAL"},
                "preferences": {"favoritesSort": "NEWEST", "viewMode": "LIST",
                    "appLockEnabled": true, "scrollToTopEnabled": false,
                    "appLanguage": "fa"},
                "followedSeries": [],
                "filterPillOrder": ["all"],
                "exploreTabOrder": ["movies"],
                "liveTvFilterOrder": ["favorites"],
                "liveTvCategoryOrder": ["all"],
                "searchCountryOrder": ["35"],
                "seriesLinkSelections": {}
            }
        """.trimIndent()
        val parsed = parseOk(v280)
        assertEquals("2.80.0", parsed.appVersion)
        assertEquals(true, parsed.preferences!!.appLockEnabled)
        assertEquals(false, parsed.preferences!!.scrollToTopEnabled)
        assertEquals(listOf("35"), parsed.searchCountryOrder)
        assertEquals(BufferPreset.WEAK, parsed.videoPlayerSettings!!.bufferPreset)
        // Round-81 sections absent: null = leave current untouched.
        assertNull(parsed.autoBackupSettings)
        assertNull(parsed.preferences!!.welcomeCompleted)
        // Fields the old file does not carry stay null, never a
        // default that would overwrite the current choice.
        assertNull(parsed.preferences!!.hideInRecentsEnabled)
        assertNull(parsed.preferences!!.persianTitlesEnabled)
        assertNull(parsed.preferences!!.autoCacheClearEnabled)
        assertNull(parsed.themeSettings!!.surfaceColorArgb)
    }

    @Test
    fun encryptedPreviousVersionBackupRoundTripsAndWrongPasswordFails() {
        val plain = BackupUtils.encodeBackupData(
            BackupUtils.BackupData(
                appVersion = "2.80.0",
                searchHistory = listOf("سریال"),
                preferences = BackupUtils.BackupPreferences(appLockEnabled = true)
            )
        )
        val envelope = BackupCrypto.encryptBackupJson(plain, "NamaPlay#81", iterations = 1_000)
        assertTrue(BackupUtils.isEncryptedBackup(envelope))
        val wrong = BackupUtils.decryptBackupJson(envelope, "WrongPass#81")
        assertEquals(BackupCrypto.DecryptResult.WrongPassword, wrong)
        val right = BackupUtils.decryptBackupJson(envelope, "NamaPlay#81")
        assertTrue(right is BackupCrypto.DecryptResult.Success)
        val restored = parseOk((right as BackupCrypto.DecryptResult.Success).plainJson)
        assertEquals(listOf("سریال"), restored.searchHistory)
        assertEquals(true, restored.preferences!!.appLockEnabled)
    }

    // ---- Audit fixes ----

    @Test
    fun nonIntegerFormatVersionIsRejectedNotTreatedAsMissing() {
        assertEquals(
            BackupUtils.BackupParseResult.Invalid,
            BackupUtils.parseBackupData("""{"formatVersion": "1", "favorites": []}""")
        )
        assertEquals(
            BackupUtils.BackupParseResult.Invalid,
            BackupUtils.parseBackupData("""{"formatVersion": 1.5, "favorites": []}""")
        )
        assertEquals(
            BackupUtils.BackupParseResult.WrongVersion,
            BackupUtils.parseBackupData("""{"formatVersion": 2, "favorites": []}""")
        )
    }

    @Test
    fun unknownBufferPresetDecodesAsDefaultInsteadOfFailingImport() {
        val parsed = parseOk(
            """{"formatVersion": 1, "videoPlayerSettings":
                {"seekTimeSeconds": 20, "bufferPreset": "FUTURE_PRESET"}}"""
        )
        assertEquals(BufferPreset.DEFAULT, parsed.videoPlayerSettings!!.bufferPreset)
        assertEquals(20, parsed.videoPlayerSettings!!.seekTimeSeconds)
    }

    @Test
    fun playbackMergeKeepsNewerRecordPerKey() {
        val existing = listOf(record(1, positionMs = 60_000, updatedAt = 100))
        val imported = listOf(
            record(1, positionMs = 3_600_000, updatedAt = 200), // newer: wins
            record(2, positionMs = 10_000, updatedAt = 150),    // new key
            record(2, positionMs = 20_000, updatedAt = 160)     // in-file dup
        )
        val (merged, added) = BackupUtils.mergePlaybackForBackup(existing, imported)
        assertEquals(1, added)
        assertEquals(2, merged.size)
        assertEquals(3_600_000L, merged.first { it.contentId == 1 }.positionMs)
        assertEquals(20_000L, merged.first { it.contentId == 2 }.positionMs)
        // Older imported record never rolls progress back.
        val (merged2, added2) = BackupUtils.mergePlaybackForBackup(
            merged, listOf(record(1, positionMs = 1_000, updatedAt = 50))
        )
        assertEquals(0, added2)
        assertEquals(3_600_000L, merged2.first { it.contentId == 1 }.positionMs)
    }

    @Test
    fun watchedMergeDedupesAndKeepsLaterStamp() {
        val existing = listOf(WatchedEpisode(7, 1, 2, watchedAt = 100))
        val imported = listOf(
            WatchedEpisode(7, 1, 2, watchedAt = 300),
            WatchedEpisode(7, 1, 3, watchedAt = 200),
            WatchedEpisode(7, 1, 3, watchedAt = 250)
        )
        val (merged, added) = BackupUtils.mergeWatchedForBackup(existing, imported)
        assertEquals(1, added)
        assertEquals(2, merged.size)
        assertEquals(300L, merged.first { it.episodeId == 2 }.watchedAt)
        assertEquals(250L, merged.first { it.episodeId == 3 }.watchedAt)
    }

    @Test
    fun searchHistoryMergeDedupesAndCountsOnlyWhatSurvivesCap() {
        val existing = (1..18).map { "q$it" }
        val imported = listOf("Q1", "new1", "NEW1", "new2", "new3", "  ")
        val (merged, added) =
            BackupUtils.mergeSearchHistoryForBackup(existing, imported, cap = 20)
        assertEquals(20, merged.size)
        assertEquals(2, added) // new1 + new2 survive; new3 truncated by cap
        assertEquals(listOf("new1", "new2"), merged.takeLast(2))
    }

    @Test
    fun boundedReadRejectsOversizedFile() {
        val small = BackupUtils.readBackupTextBounded(
            ByteArrayInputStream("{\"formatVersion\":1}".toByteArray())
        )
        assertEquals("{\"formatVersion\":1}", small)
        // One byte over the cap, streamed without allocating it all
        // as a single array in the test either.
        val huge = object : java.io.InputStream() {
            private var remaining = BackupUtils.MAX_BACKUP_FILE_BYTES + 1
            override fun read(): Int =
                if (remaining-- > 0) 'a'.code else -1

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0) return -1
                val n = minOf(len.toLong(), remaining).toInt()
                b.fill('a'.code.toByte(), off, off + n)
                remaining -= n
                return n
            }
        }
        assertNull(BackupUtils.readBackupTextBounded(huge))
    }

    // ---- Item 8: automatic backup ----

    @Test
    fun autoBackupSettingsRoundTripInsideBackup() {
        val data = BackupUtils.BackupData(
            autoBackupSettings = BackupUtils.BackupAutoBackupSettings(
                enabled = true, intervalHours = 48, timeMinutes = 90
            ),
            preferences = BackupUtils.BackupPreferences(welcomeCompleted = true)
        )
        val parsed = parseOk(BackupUtils.encodeBackupData(data))
        assertEquals(data.autoBackupSettings, parsed.autoBackupSettings)
        assertEquals(true, parsed.preferences!!.welcomeCompleted)
    }

    @Test
    fun autoBackupDueLogic() {
        val hour = 3_600_000L
        assertTrue(AutoBackup.isDue(0L, 24, nowMs = 1_000_000L)) // never ran
        assertTrue(AutoBackup.isDue(1_000L, 24, nowMs = 1_000L + 24 * hour))
        assertTrue(!AutoBackup.isDue(1_000L, 24, nowMs = 1_000L + 23 * hour))
        // Clock moved backwards: not due.
        assertTrue(!AutoBackup.isDue(10_000_000L, 24, nowMs = 1_000L))
    }

    @Test
    fun autoBackupInitialDelayAlignsToTimeOfDay() {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 1, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // 03:00 is two hours ahead today.
        assertEquals(
            2 * 3_600_000L,
            AutoBackup.initialDelayMs(cal.timeInMillis, 3 * 60, tz)
        )
        // 00:30 already passed: tomorrow, 23.5 hours.
        assertEquals(
            23 * 3_600_000L + 30 * 60_000L,
            AutoBackup.initialDelayMs(cal.timeInMillis, 30, tz)
        )
    }

    @Test
    fun autoBackupCustomIntervalParsingAcceptsPersianDigits() {
        assertEquals(48, AutoBackup.parseCustomIntervalHours("48"))
        assertEquals(48, AutoBackup.parseCustomIntervalHours("۴۸"))
        assertNull(AutoBackup.parseCustomIntervalHours("0"))
        assertNull(AutoBackup.parseCustomIntervalHours("8761"))
        assertNull(AutoBackup.parseCustomIntervalHours("abc"))
        assertNull(AutoBackup.parseCustomIntervalHours(""))
    }

    @Test
    fun autoBackupFileNameUsesJalaliStampInPersian() {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 3, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fa = AutoBackup.autoBackupFileName("fa", cal.timeInMillis, tz)
        assertTrue(fa, fa.startsWith("namaplay-auto-backup-1405-"))
        assertTrue(fa, fa.endsWith("-0305.json"))
        val en = AutoBackup.autoBackupFileName("en", cal.timeInMillis, tz)
        assertEquals("namaplay-auto-backup-2026-12-17-0305.json", en)
    }

    @Test
    fun autoBackupRetentionKeepsNewestFiveAndNeverManualFiles() {
        val names = (9 downTo 1).map { "namaplay-auto-backup-2026-12-0$it-0300.json" } +
            listOf("namaplay-backup-2026-12-17.json")
        val prune = AutoBackup.filesToPrune(names)
        assertEquals(4, prune.size)
        assertTrue(prune.none { it == "namaplay-backup-2026-12-17.json" })
        assertEquals(
            "namaplay-auto-backup-2026-12-04-0300.json", prune.first()
        )
    }
}
