package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round 112 (worker C) — backup privacy:
 *  - an import cannot switch App lock off without authentication
 *    (the current lock state is preserved), while enabling still
 *    requires a usable device lock (round 93);
 *  - automatic backups live in app-private storage
 *    (filesDir/auto-backups) with atomic writes + retention, and
 *    the newest private file is what in-app restore reads.
 */
class BackupPrivacyRound112Test {

    // ---- App lock on import ----

    @Test
    fun `import cannot disable app lock without authentication`() {
        // The attack / accident case: lock on here, backup says off.
        assertTrue(
            BackupUtils.appLockToApply(
                current = true, imported = false,
                canAuthenticate = true, authenticated = false
            )
        )
        // Even with no usable device lock any more, an
        // unauthenticated file does not decide — fail-open at
        // cold start owns that case, not the backup.
        assertTrue(
            BackupUtils.appLockToApply(
                current = true, imported = false,
                canAuthenticate = false, authenticated = false
            )
        )
    }

    @Test
    fun `authenticated import may disable app lock`() {
        assertFalse(
            BackupUtils.appLockToApply(
                current = true, imported = false,
                canAuthenticate = true, authenticated = true
            )
        )
    }

    @Test
    fun `same lock value imports without authentication`() {
        assertTrue(
            BackupUtils.appLockToApply(
                current = true, imported = true,
                canAuthenticate = true, authenticated = false
            )
        )
        assertFalse(
            BackupUtils.appLockToApply(
                current = false, imported = false,
                canAuthenticate = false, authenticated = false
            )
        )
    }

    @Test
    fun `enabling from backup still needs a usable device lock`() {
        assertTrue(
            BackupUtils.appLockToApply(
                current = false, imported = true,
                canAuthenticate = true, authenticated = false
            )
        )
        // No PIN/biometric: preserve the current (off) state,
        // never a fake lock — authentication cannot change that.
        assertFalse(
            BackupUtils.appLockToApply(
                current = false, imported = true,
                canAuthenticate = false, authenticated = true
            )
        )
    }

    @Test
    fun `only turning a live lock off needs authentication`() {
        assertTrue(BackupUtils.appLockDisableNeedsAuthentication(true, false))
        assertFalse(BackupUtils.appLockDisableNeedsAuthentication(true, true))
        // Field absent (old backup): lock untouched, no prompt.
        assertFalse(BackupUtils.appLockDisableNeedsAuthentication(true, null))
        assertFalse(BackupUtils.appLockDisableNeedsAuthentication(false, false))
        assertFalse(BackupUtils.appLockDisableNeedsAuthentication(false, null))
    }

    // ---- Private automatic-backup storage ----

    private fun tempDir(): File =
        Files.createTempDirectory("namaplay-auto-backup-test").toFile()

    @Test
    fun `private backup dir is inside filesDir`() {
        val filesDir = File("/data/data/com.namaplay.app/files")
        assertEquals(
            File(filesDir, "auto-backups"),
            AutoBackup.privateBackupDir(filesDir)
        )
    }

    @Test
    fun `write is atomic and leaves no tmp behind`() {
        val dir = tempDir()
        try {
            val name = "namaplay-auto-backup-2026-12-24-0300.json"
            assertTrue(AutoBackup.writeBackupFile(dir, name, "{\"a\":1}"))
            assertEquals("{\"a\":1}", File(dir, name).readText())
            assertFalse(File(dir, "$name.tmp").exists())
            // Same-minute rewrite replaces, never appends/torn.
            assertTrue(AutoBackup.writeBackupFile(dir, name, "{\"a\":2}"))
            assertEquals("{\"a\":2}", File(dir, name).readText())
            // Empty content is a failed backup, not a file.
            val empty = "namaplay-auto-backup-2026-12-24-0400.json"
            assertFalse(AutoBackup.writeBackupFile(dir, empty, ""))
            assertFalse(File(dir, empty).exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `retention keeps newest five private files only`() {
        val dir = tempDir()
        try {
            val names = (1..8).map {
                "namaplay-auto-backup-2026-12-0$it-0300.json"
            }
            names.forEachIndexed { index, name ->
                val file = File(dir, name)
                file.writeText("{}")
                file.setLastModified(1_000_000L + index * 1_000L)
            }
            // A manual export name in the same folder is never pruned.
            val manual = File(dir, "namaplay-backup-2026-12-17.json")
            manual.writeText("{}")
            manual.setLastModified(1L)

            AutoBackup.prunePrivateDir(dir)

            val remaining = dir.listFiles()!!.map { it.name }.toSet()
            assertEquals(names.takeLast(5).toSet() + manual.name, remaining)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `newest private backup is the restore source`() {
        val dir = tempDir()
        try {
            assertNull(AutoBackup.newestAutoBackupFile(emptyList()))
            val older = File(dir, "namaplay-auto-backup-2026-12-23-0300.json")
                .apply { writeText("{}"); setLastModified(1_000L) }
            val newer = File(dir, "namaplay-auto-backup-2026-12-24-0300.json")
                .apply { writeText("{}"); setLastModified(2_000L) }
            // Non-automatic and tmp files never win, however fresh.
            val manual = File(dir, "namaplay-backup-2026-12-24.json")
                .apply { writeText("{}"); setLastModified(9_000L) }
            val tmp = File(dir, "namaplay-auto-backup-2026-12-24-0400.json.tmp")
                .apply { writeText("{}"); setLastModified(9_500L) }
            assertEquals(
                newer,
                AutoBackup.newestAutoBackupFile(listOf(older, manual, tmp, newer))
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `private backup text round-trips through the import parser`() {
        // Restore feeds latestBackupText into importBackupJson;
        // the exact bytes written privately must parse as a backup.
        val dir = tempDir()
        try {
            val json = BackupUtils.encodeBackupData(
                BackupUtils.BackupData(
                    appVersion = "1.0.4",
                    preferences = BackupUtils.BackupPreferences(
                        appLockEnabled = false
                    )
                )
            )
            val name = "namaplay-auto-backup-2026-12-24-0300.json"
            assertTrue(AutoBackup.writeBackupFile(dir, name, json))
            val readBack = File(dir, name).inputStream()
                .use { BackupUtils.readBackupTextBounded(it) }
            val parsed = BackupUtils.parseBackupData(readBack!!)
            assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
            assertEquals(
                false,
                (parsed as BackupUtils.BackupParseResult.Ok)
                    .data.preferences?.appLockEnabled
            )
        } finally {
            dir.deleteRecursively()
        }
    }
}
