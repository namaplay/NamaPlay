package com.namaplay.app.utils

import com.namaplay.app.notifications.NewEpisodeDetector
import com.namaplay.app.notifications.NewEpisodeDetector.EpisodeSnapshot
import com.namaplay.app.notifications.NewEpisodeDetector.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 93 settings audit: followed-series detector holes,
 * backup import app-lock rule, auto-backup due/retention
 * triggers, and plain+encrypted backup round-trip with a
 * wrong password (fixture data, no device needed).
 */
class SettingsAuditRound93Test {

    // ---- followed series detector ----

    @Test
    fun `empty first snapshot is not a baseline`() {
        // Following before seasons loaded / transient empty answer:
        // baseline still owed, never "all episodes are new" next time.
        assertEquals(
            Result.Unavailable,
            NewEpisodeDetector.evaluate(null, EpisodeSnapshot(0, null, null))
        )
        assertEquals(
            Result.Unavailable,
            NewEpisodeDetector.evaluate(0, EpisodeSnapshot(0, null, null))
        )
        // A stored zero baseline meeting real episodes baselines
        // silently instead of notifying about all of them.
        val result = NewEpisodeDetector.evaluate(
            0, EpisodeSnapshot(22, 1, 22)
        )
        assertTrue(result is Result.Baseline)
    }

    @Test
    fun `same total but later latest episode is new`() {
        val result = NewEpisodeDetector.evaluate(
            previousTotal = 22, previousSeason = 1, previousEpisode = 22,
            current = EpisodeSnapshot(22, 2, 1)
        )
        assertTrue(result is Result.NewEpisodes)
        assertEquals(1, (result as Result.NewEpisodes).newCount)
        // Same latest: no change. Unknown latest: no claim.
        assertTrue(
            NewEpisodeDetector.evaluate(
                22, 1, 22, EpisodeSnapshot(22, 1, 22)
            ) is Result.NoChange
        )
        assertTrue(
            NewEpisodeDetector.evaluate(
                22, null, null, EpisodeSnapshot(22, 2, 1)
            ) is Result.NoChange
        )
    }

    @Test
    fun `growth decrease and disappearance keep their rules`() {
        assertTrue(
            NewEpisodeDetector.evaluate(
                22, 1, 22, EpisodeSnapshot(24, 2, 2)
            ) is Result.NewEpisodes
        )
        assertTrue(
            NewEpisodeDetector.evaluate(
                22, 1, 22, EpisodeSnapshot(20, 1, 20)
            ) is Result.Decreased
        )
        assertEquals(
            Result.Unavailable,
            NewEpisodeDetector.evaluate(
                22, 1, 22, EpisodeSnapshot(0, null, null)
            )
        )
    }

    // ---- backup import app-lock rule ----

    @Test
    fun `imported app lock only enables when this device can authenticate`() {
        // Round 112 signature: (current, imported, canAuthenticate,
        // authenticated). Enabling from off still needs a usable
        // device lock; disabling now needs authentication (the
        // full matrix is in BackupPrivacyRound112Test).
        assertTrue(
            BackupUtils.appLockToApply(
                current = false, imported = true,
                canAuthenticate = true, authenticated = false
            )
        )
        // No PIN/biometric on this phone: never a fake lock.
        assertFalse(
            BackupUtils.appLockToApply(
                current = false, imported = true,
                canAuthenticate = false, authenticated = false
            )
        )
        assertFalse(
            BackupUtils.appLockToApply(
                current = false, imported = false,
                canAuthenticate = true, authenticated = false
            )
        )
    }

    // ---- backup round-trip (plain + encrypted + wrong password) ----

    private fun fixtureBackup(): BackupUtils.BackupData =
        BackupUtils.BackupData(
            appVersion = "1.0.3",
            exportedAt = 1_700_000_000_000L,
            preferences = BackupUtils.BackupPreferences(
                appLockEnabled = true,
                appLanguage = "fa"
            ),
            autoBackupSettings = BackupUtils.BackupAutoBackupSettings(
                enabled = true, intervalHours = 72, timeMinutes = 180
            )
        )

    @Test
    fun `plain backup encodes format version and parses back`() {
        val json = BackupUtils.encodeBackupData(fixtureBackup())
        assertTrue(json.contains("\"formatVersion\""))
        val parsed = BackupUtils.parseBackupData(json)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val data = (parsed as BackupUtils.BackupParseResult.Ok).data
        assertEquals(true, data.preferences?.appLockEnabled)
        assertEquals("fa", data.preferences?.appLanguage)
        assertEquals(72, data.autoBackupSettings?.intervalHours)
    }

    @Test
    fun `encrypted backup round-trips and wrong password is rejected`() {
        val plain = BackupUtils.encodeBackupData(fixtureBackup())
        // Low iteration count keeps the test fast; the envelope
        // carries it, exactly like a real file.
        val envelope = BackupCrypto.encryptBackupJson(
            plain, "رمز-درست-123!", iterations = 1_000
        )
        assertTrue(BackupUtils.isEncryptedBackup(envelope))
        val ok = BackupCrypto.decryptBackupJson(envelope, "رمز-درست-123!")
        assertTrue(ok is BackupCrypto.DecryptResult.Success)
        assertEquals(
            plain,
            (ok as BackupCrypto.DecryptResult.Success).plainJson
        )
        // Wrong password: clean rejection, nothing imported.
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(envelope, "رمز-اشتباه-456!")
        )
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(envelope, "")
        )
        // Tampered ciphertext is indistinguishable from wrong
        // password by design and rejected the same way.
        val tampered = envelope.replaceFirst(
            Regex("\"ciphertext\":\\s*\"[A-Za-z0-9+/=]"),
            "\"ciphertext\": \"A"
        )
        if (tampered != envelope) {
            assertEquals(
                BackupCrypto.DecryptResult.WrongPassword,
                BackupCrypto.decryptBackupJson(tampered, "رمز-درست-123!")
            )
        }
    }

    @Test
    fun `garbage and wrong-version backups are rejected before any write`() {
        assertTrue(
            BackupUtils.parseBackupData("not json") is
                BackupUtils.BackupParseResult.Invalid
        )
        assertTrue(
            BackupUtils.parseBackupData("{}") is
                BackupUtils.BackupParseResult.Invalid
        )
        assertTrue(
            BackupUtils.parseBackupData(
                """{"formatVersion": 99, "favorites": []}"""
            ) is BackupUtils.BackupParseResult.WrongVersion
        )
        // Bounded read: oversized input fails cleanly.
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
        assertEquals(null, BackupUtils.readBackupTextBounded(huge))
    }

    // ---- auto-backup triggers / retention ----

    @Test
    fun `auto backup due rules cover never overdue and clock-back`() {
        val hour = 3_600_000L
        val now = 100 * hour
        assertTrue(AutoBackup.isDue(0L, 24, now)) // never ran
        assertTrue(AutoBackup.isDue(now - 24 * hour, 24, now)) // exactly due
        assertTrue(AutoBackup.isDue(now - 72 * hour, 24, now)) // overdue
        assertFalse(AutoBackup.isDue(now - 23 * hour, 24, now))
        assertFalse(AutoBackup.isDue(now + hour, 24, now)) // clock moved back
        // Shortening the interval past the last success makes it due.
        assertTrue(AutoBackup.isDue(now - 30 * hour, 24, now))
        assertFalse(AutoBackup.isDue(now - 30 * hour, 72, now))
    }

    @Test
    fun `retention keeps newest five automatic files only`() {
        val names = (1..8).map {
            "namaplay-auto-backup-1405-10-0$it-0300.json"
        }.reversed() + listOf(
            "namaplay-backup-1405-10-01.json", // manual export: never pruned
            "notes.txt"
        )
        val prune = AutoBackup.filesToPrune(names)
        assertEquals(3, prune.size)
        assertTrue(prune.all { AutoBackup.isAutoBackupFileName(it) })
        assertFalse(prune.any { it.startsWith("namaplay-backup-") })
        // Fewer than the retention count: nothing to prune.
        assertTrue(AutoBackup.filesToPrune(names.take(5)).isEmpty())
    }

    @Test
    fun `auto backup settings sanitize and custom interval parses Persian digits`() {
        assertEquals(1, AutoBackup.sanitizeIntervalHours(0))
        assertEquals(8760, AutoBackup.sanitizeIntervalHours(99_999))
        assertEquals(0, AutoBackup.sanitizeTimeMinutes(-5))
        assertEquals(1439, AutoBackup.sanitizeTimeMinutes(99_999))
        assertEquals(48, AutoBackup.parseCustomIntervalHours("۴۸"))
        assertEquals(null, AutoBackup.parseCustomIntervalHours("0"))
        assertEquals(null, AutoBackup.parseCustomIntervalHours("abc"))
        assertTrue(AutoBackup.Settings(intervalHours = 168).isPreset)
        assertFalse(AutoBackup.Settings(intervalHours = 48).isPreset)
    }
}
