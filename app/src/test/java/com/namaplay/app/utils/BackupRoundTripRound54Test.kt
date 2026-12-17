package com.namaplay.app.utils

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.FavoriteChannel
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.data.model.WatchedEpisode
import com.namaplay.app.notifications.FollowedSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 54, items 3+4 — backup import regression + password rules.
 *
 * Item 4 root cause: BackupData.formatVersion's default is the current
 * version (1) and the export Json left encodeDefaults at its default
 * (false), so every exported file silently omitted "formatVersion"
 * while import required it — plain and encrypted imports both failed
 * with "could not read backup file", including files the app itself
 * had just written. These tests feed the exact export encoder output
 * into the exact import parser, and also pin that pre-fix files
 * (missing formatVersion) restore instead of being stranded.
 *
 * Item 3: BackupPasswordRules gates creating a new encrypted backup
 * (10+ characters, a letter, a digit, a symbol; Persian letters and
 * digits count). Importing keeps accepting any existing password.
 */
class BackupRoundTripRound54Test {

    private val testIterations = 1_000
    private val strongPassword = "NamaPlay#54"

    /** Every section populated the way buildBackupJson fills them. */
    private fun sampleBackup(): BackupUtils.BackupData = BackupUtils.BackupData(
        formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
        appVersion = "2.54.0",
        exportedAt = 1_765_600_000_000L,
        favorites = listOf(
            FavoriteItem(
                id = 42, type = "movie", title = "Sample", description = "توضیح نمونه",
                year = 2024, imdb = 8.5, rating = 4.5, duration = "120",
                image = "https://example.invalid/poster.jpg",
                cover = "https://example.invalid/cover.jpg",
                genres = listOf(Genre(id = 1, title = "درام")),
                country = listOf(Country(id = 2, title = "ایران", image = "")),
                sources = listOf(
                    Source(id = 3, quality = "720", type = "mp4", url = "https://example.invalid/v.mp4")
                ),
                faTitle = "فیلم نمونه", addedAt = 1_765_000_000_000L
            )
        ),
        favoriteGroups = listOf(
            FavoriteGroup(
                id = "default", name = "Favorites", isDefault = true,
                movieIds = mutableListOf(42), seriesIds = mutableListOf()
            )
        ),
        playbackHistory = listOf(
            PlaybackRecord(
                type = "movie", contentId = 42, title = "Sample", faTitle = "فیلم نمونه",
                image = "", url = "https://example.invalid/v.mp4", quality = "720",
                sourceType = "mp4", positionMs = 60_000L, durationMs = 7_200_000L,
                updatedAt = 1_765_100_000_000L, ended = false
            )
        ),
        watchedEpisodes = listOf(
            WatchedEpisode(seriesId = 7, seasonId = 1, episodeId = 2, watchedAt = 1_765_200_000_000L)
        ),
        favoriteChannels = listOf(
            FavoriteChannel(id = "ch1", name = "کانال نمونه", url = "https://example.invalid/live.m3u8")
        ),
        searchHistory = listOf("جستجوی نمونه"),
        // Null here on purpose: SubtitleSettings' defaults call
        // android.graphics.Color.argb, which throws under the stub
        // android.jar unit tests run against. Its section is plain
        // ints/floats/enums like videoPlayerSettings below.
        subtitleSettings = null,
        videoPlayerSettings = VideoPlayerSettings(),
        fontSettings = FontSettings(),
        themeSettings = BackupUtils.BackupThemeSettings(
            themeMode = "DARK", style = "DEFAULT",
            primaryColorArgb = -16777216, secondaryColorArgb = -1
        ),
        serverSettings = BackupUtils.BackupServerSettings(
            automatic = true, currentServer = 1, timeoutPreset = "NORMAL"
        ),
        preferences = BackupUtils.BackupPreferences(hideSystemBarsEnabled = true),
        followedSeries = listOf(
            FollowedSeries(
                seriesId = 7, title = "Series", faTitle = "سریال نمونه",
                followedAt = 1_765_300_000_000L, lastSeenTotalEpisodes = 12
            )
        ),
        filterPillOrder = listOf("all", "movie", "series")
    )

    private fun parseOk(text: String): BackupUtils.BackupData {
        val result = BackupUtils.parseBackupData(text)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        return (result as BackupUtils.BackupParseResult.Ok).data
    }

    // ---- Item 4: plain export -> import ----

    @Test
    fun plainExportCarriesFormatVersionAndRoundTrips() {
        val data = sampleBackup()
        val exported = BackupUtils.encodeBackupData(data)
        // The regression: this line used to be missing from the file.
        assertTrue(exported.contains("\"formatVersion\": 1"))
        assertFalse(BackupUtils.isEncryptedBackup(exported))
        assertEquals(data, parseOk(exported))
    }

    @Test
    fun preRound54ExportWithoutFormatVersionStillImports() {
        // Files written by the broken exporter (plain, and the plain
        // JSON inside an encrypted envelope) have no formatVersion;
        // they must restore, not be stranded.
        val data = sampleBackup()
        val brokenExport = BackupUtils.encodeBackupData(data)
            .replace(Regex("""\s*"formatVersion": 1,"""), "")
        assertFalse(brokenExport.contains("formatVersion"))
        assertEquals(data, parseOk(brokenExport))
    }

    @Test
    fun preRound53PlainBackupShapeImports() {
        // Round-37-era shape: only some sections, preferences without
        // the later hide-bottom-bar / hide-system-bars fields, theme
        // without the surface colours. Missing fields decode as their
        // defaults; present data survives verbatim.
        val oldShape = """
            {
                "formatVersion": 1,
                "appVersion": "2.38.0",
                "exportedAt": 1765000000000,
                "favorites": [],
                "searchHistory": ["قدیمی"],
                "themeSettings": {
                    "themeMode": "SYSTEM",
                    "style": "DEFAULT",
                    "primaryColorArgb": -16777216,
                    "secondaryColorArgb": -1
                },
                "preferences": {
                    "favoritesSort": "CUSTOM",
                    "viewMode": "grid",
                    "searchHistoryEnabled": true
                }
            }
        """.trimIndent()
        val parsed = parseOk(oldShape)
        assertEquals(listOf("قدیمی"), parsed.searchHistory)
        // Round 81 (item 9): absent fields decode as null = "leave
        // the current value unchanged" on import, instead of the
        // old default that silently overwrote current choices.
        assertEquals(null, parsed.preferences!!.hideSystemBarsEnabled)
        assertEquals(null, parsed.preferences!!.hideBottomBarOnScrollEnabled)
        assertEquals(null, parsed.themeSettings!!.surfaceColorArgb)
        assertEquals(null, parsed.followedSeries)
    }

    @Test
    fun bomPrefixedPlainBackupImports() {
        val exported = BackupUtils.encodeBackupData(sampleBackup())
        assertEquals(sampleBackup(), parseOk("\uFEFF$exported"))
    }

    @Test
    fun garbageAndWrongVersionRejectedWithoutParsing() {
        assertEquals(
            BackupUtils.BackupParseResult.Invalid, BackupUtils.parseBackupData("")
        )
        assertEquals(
            BackupUtils.BackupParseResult.Invalid, BackupUtils.parseBackupData("not json")
        )
        assertEquals(
            BackupUtils.BackupParseResult.Invalid, BackupUtils.parseBackupData("{}")
        )
        assertEquals(
            BackupUtils.BackupParseResult.Invalid,
            BackupUtils.parseBackupData("""{"unrelated": true}""")
        )
        // A section of the wrong type is a decode failure, not a restore.
        assertEquals(
            BackupUtils.BackupParseResult.Invalid,
            BackupUtils.parseBackupData("""{"formatVersion": 1, "favorites": "nope"}""")
        )
        assertEquals(
            BackupUtils.BackupParseResult.WrongVersion,
            BackupUtils.parseBackupData("""{"formatVersion": 2, "favorites": []}""")
        )
        assertEquals(
            BackupUtils.BackupParseResult.WrongVersion,
            BackupUtils.parseBackupData("""{"formatVersion": 0, "favorites": []}""")
        )
    }

    // ---- Item 4: encrypted export -> decrypt -> import ----

    @Test
    fun encryptedExportDecryptsAndRoundTrips() {
        val data = sampleBackup()
        val envelope = BackupCrypto.encryptBackupJson(
            BackupUtils.encodeBackupData(data), strongPassword, testIterations
        )
        assertTrue(BackupUtils.isEncryptedBackup(envelope))
        val decrypted = BackupUtils.decryptBackupJson(envelope, strongPassword)
        assertTrue(decrypted is BackupCrypto.DecryptResult.Success)
        val plainJson = (decrypted as BackupCrypto.DecryptResult.Success).plainJson
        assertEquals(data, parseOk(plainJson))
    }

    @Test
    fun encryptedPreRound54BackupStillImports() {
        // An encrypted file created before the fix wraps plain JSON
        // without formatVersion; after decryption it must restore.
        val data = sampleBackup()
        val brokenPlain = BackupUtils.encodeBackupData(data)
            .replace(Regex("""\s*"formatVersion": 1,"""), "")
        val envelope = BackupCrypto.encryptBackupJson(
            brokenPlain, "old6pw", testIterations
        )
        val decrypted = BackupUtils.decryptBackupJson(envelope, "old6pw")
        assertTrue(decrypted is BackupCrypto.DecryptResult.Success)
        val plainJson = (decrypted as BackupCrypto.DecryptResult.Success).plainJson
        assertEquals(data, parseOk(plainJson))
    }

    @Test
    fun wrongPasswordFailsCleanlyAndYieldsNothingToImport() {
        val envelope = BackupCrypto.encryptBackupJson(
            BackupUtils.encodeBackupData(sampleBackup()), strongPassword, testIterations
        )
        // Clean typed failure: the caller never reaches the importer,
        // so no local data is read into or written.
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupUtils.decryptBackupJson(envelope, "WrongPass#54")
        )
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupUtils.decryptBackupJson(envelope, "")
        )
    }

    @Test
    fun bomPrefixedEncryptedBackupDecrypts() {
        val envelope = BackupCrypto.encryptBackupJson(
            BackupUtils.encodeBackupData(sampleBackup()), strongPassword, testIterations
        )
        assertTrue(BackupUtils.isEncryptedBackup("\uFEFF$envelope"))
        val decrypted = BackupUtils.decryptBackupJson("\uFEFF$envelope", strongPassword)
        assertTrue(decrypted is BackupCrypto.DecryptResult.Success)
    }

    // ---- Item 3: password strength rules (export only) ----

    @Test
    fun passwordRulesRequireLengthLetterDigitAndSymbol() {
        assertEquals(10, BackupCrypto.MIN_PASSWORD_LENGTH)
        assertTrue(BackupPasswordRules.isStrong(strongPassword))
        assertTrue(BackupPasswordRules.isStrong("abcdefghij1!")) // exactly 12, all rules
        assertFalse(BackupPasswordRules.isStrong("")) // nothing
        assertFalse(BackupPasswordRules.isStrong("Ab1!")) // too short only
        assertFalse(BackupPasswordRules.isStrong("abcdefghij")) // letter only
        assertFalse(BackupPasswordRules.isStrong("1234567890")) // digit only
        assertFalse(BackupPasswordRules.isStrong("!@#$%^&*()")) // symbol only
        assertFalse(BackupPasswordRules.isStrong("abcdefghij1")) // no symbol
        assertFalse(BackupPasswordRules.isStrong("abcdefghij!")) // no digit
        assertFalse(BackupPasswordRules.isStrong("12345678901!")) // no letter
        // A space is not a symbol.
        assertFalse(BackupPasswordRules.isStrong("abcdefghij1 "))
    }

    @Test
    fun passwordRulesReportEachRuleIndividually() {
        assertEquals(emptySet<BackupPasswordRules.Rule>(), BackupPasswordRules.metRules(""))
        assertEquals(
            setOf(BackupPasswordRules.Rule.LETTER),
            BackupPasswordRules.metRules("abc")
        )
        assertEquals(
            setOf(
                BackupPasswordRules.Rule.LENGTH,
                BackupPasswordRules.Rule.LETTER,
                BackupPasswordRules.Rule.DIGIT
            ),
            BackupPasswordRules.metRules("abcdefghij1")
        )
        assertEquals(
            BackupPasswordRules.ALL.toSet(),
            BackupPasswordRules.metRules(strongPassword)
        )
    }

    @Test
    fun persianPasswordCanSatisfyEveryRule() {
        // Persian letters are letters, Persian digits are digits; no
        // Latin upper/lower-case requirement blocks a Persian password.
        assertTrue(BackupPasswordRules.isStrong("رمزعبورمن۱۲۳!"))
        assertEquals(
            setOf(
                BackupPasswordRules.Rule.LETTER,
                BackupPasswordRules.Rule.DIGIT,
                BackupPasswordRules.Rule.SYMBOL
            ),
            BackupPasswordRules.metRules("رمز۱۲۳!")
        )
    }
}
