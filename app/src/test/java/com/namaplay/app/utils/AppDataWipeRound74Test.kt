package com.namaplay.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

/**
 * Round 74, item 2 — erase-all-app-data fallback wipe.
 *
 * The primary path is the system's clearApplicationUserData (not
 * unit-testable); these pin the manual fallback's directory logic:
 * everything inside the app data dir goes (files, shared_prefs,
 * databases, cache, nested dirs, .tmp siblings), the data dir
 * itself stays, nothing outside it is touched (an exported backup
 * next to it survives), and a symlink pointing outside is deleted
 * as a link without dragging its target into the wipe.
 */
class AppDataWipeRound74Test {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun seedAppDataDir(): File {
        val dataDir = tmp.newFolder("data")
        // filesDir stores
        val files = File(dataDir, "files").apply { mkdirs() }
        listOf(
            "favorites.json", "favorite_groups.json",
            "favorite_channels.json", "playback_history.json",
            "watched_episodes.json", "subtitle_settings.json",
            "video_player_settings.json", "font_settings.json",
            "welcome_completed.flag", "movie_42.json",
            "series_7.json", "favorites.json.tmp"
        ).forEach { File(files, it).writeText("{}") }
        // shared_prefs stores
        val prefs = File(dataDir, "shared_prefs").apply { mkdirs() }
        listOf(
            "theme_prefs.xml", "app_language_prefs.xml",
            "search_history.xml", "followed_series.xml",
            "bottom_bar.xml"
        ).forEach { File(prefs, it).writeText("<map/>") }
        // WorkManager database + caches, nested
        File(dataDir, "databases").apply { mkdirs() }
            .resolve("androidx.work.workdb").writeText("db")
        File(dataDir, "cache/image_cache").apply { mkdirs() }
            .resolve("journal").writeText("x")
        File(dataDir, "no_backup").apply { mkdirs() }
            .resolve("x").writeText("x")
        File(dataDir, "code_cache").apply { mkdirs() }
            .resolve("y").writeText("y")
        return dataDir
    }

    @Test
    fun wipeEmptiesDataDirButKeepsIt() {
        val dataDir = seedAppDataDir()
        assertTrue(AppDataWipe.wipeDirectoryContents(dataDir))
        assertTrue(dataDir.isDirectory)
        assertTrue(dataDir.listFiles()!!.isEmpty())
    }

    @Test
    fun exportedBackupOutsideDataDirSurvives() {
        val dataDir = seedAppDataDir()
        val backup = tmp.newFile("namaplay-backup.json")
            .apply { writeText("{\"favorites\":[]}") }
        val pictures = tmp.newFolder("Pictures", "NamaPlay")
        val poster = File(pictures, "poster.jpg").apply { writeText("jpg") }

        assertTrue(AppDataWipe.wipeDirectoryContents(dataDir))

        assertTrue(backup.isFile)
        assertTrue(backup.readText().contains("favorites"))
        assertTrue(poster.isFile)
    }

    @Test
    fun symlinkToOutsideIsNotFollowed() {
        val dataDir = seedAppDataDir()
        val outside = tmp.newFolder("outside")
        val precious = File(outside, "backup.json").apply { writeText("{}") }
        val link = File(dataDir, "files/linked-backups")
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (e: Exception) {
            // Filesystem without symlink support: nothing to pin.
            return
        }

        assertTrue(AppDataWipe.wipeDirectoryContents(dataDir))

        assertFalse(Files.isSymbolicLink(link.toPath()))
        assertTrue(precious.isFile)
    }

    @Test
    fun missingOrEmptyDirIsAlreadyWiped() {
        assertTrue(AppDataWipe.wipeDirectoryContents(File(tmp.root, "nope")))
        val empty = tmp.newFolder("empty")
        assertTrue(AppDataWipe.wipeDirectoryContents(empty))
        assertTrue(empty.isDirectory)
    }

    @Test
    fun deleteRecursivelyRemovesNestedTree() {
        val root = tmp.newFolder("tree")
        File(root, "a/b/c").apply { mkdirs() }.resolve("leaf").writeText("x")
        File(root, "top").writeText("x")
        assertTrue(AppDataWipe.deleteRecursively(root))
        assertFalse(root.exists())
    }
}
