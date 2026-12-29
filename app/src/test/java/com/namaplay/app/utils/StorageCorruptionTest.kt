package com.namaplay.app.utils

import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.ServerSettings
import com.namaplay.app.data.model.WatchedEpisode
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round 110 — watch-history / watched-episodes corruption
 * protection (the favourites guard, applied), catalogue-server
 * HTTPS, and Android backup exclusions for download payloads.
 */
class StorageCorruptionTest {

    // ---- JsonSalvage ----

    @Test
    fun `salvage returns complete objects from truncated array`() {
        val text = """[{"a":1},{"b":2},{"c":3"""
        assertEquals(
            listOf("""{"a":1}""", """{"b":2}"""),
            JsonSalvage.salvageJsonObjects(text)
        )
    }

    @Test
    fun `salvage honours braces and escapes inside strings`() {
        val text =
            """[{"title":"a } { \" b"},{"title":"plain"}]"""
        val objects = JsonSalvage.salvageJsonObjects(text)
        assertEquals(2, objects.size)
        assertTrue(objects[0].contains("a } {"))
    }

    @Test
    fun `salvage unwraps truncated wrapper but not nested objects`() {
        // Downloads-store shape cut mid-write: the wrapper never
        // closes, its complete items still salvage; a nested
        // object inside a complete record is not split out.
        val text = """{"version":1,"items":[{"id":"a","x":{"y":1}},""" +
            """{"id":"b"}"""
        assertEquals(
            listOf("""{"id":"a","x":{"y":1}}""", """{"id":"b"}"""),
            JsonSalvage.salvageJsonObjects(text)
        )
        assertTrue(JsonSalvage.salvageJsonObjects("not json").isEmpty())
        assertTrue(JsonSalvage.salvageJsonObjects("").isEmpty())
    }

    @Test
    fun `quarantine preserves corrupt bytes once`() {
        val dir = Files.createTempDirectory("salvage110").toFile()
        try {
            val file = File(dir, "playback_history.json")
            file.writeText("[{\"broken\"")
            val quarantine = JsonSalvage.quarantineCorrupt(
                file, file.readText()
            )
            assertEquals(
                "playback_history.json.corrupt", quarantine?.name
            )
            assertEquals("[{\"broken\"", quarantine?.readText())
            // Original untouched.
            assertEquals("[{\"broken\"", file.readText())
            // Identical bytes again: same file, no churn.
            val again = JsonSalvage.quarantineCorrupt(
                file, file.readText()
            )
            assertEquals(quarantine, again)
            // New corruption replaces the quarantine.
            JsonSalvage.quarantineCorrupt(file, "[{\"other\"")
            assertEquals("[{\"other\"", quarantine?.readText())
            // Blank carries nothing to preserve.
            assertNull(JsonSalvage.quarantineCorrupt(file, "  "))
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- Store decode with salvage ----

    @Test
    fun `corrupt watched episodes salvage and quarantine`() {
        val dir = Files.createTempDirectory("watched110").toFile()
        try {
            val episodes = listOf(
                WatchedEpisode(1, 1, 1, 100L),
                WatchedEpisode(1, 1, 2, 200L),
                WatchedEpisode(2, 1, 1, 300L)
            )
            val file = File(dir, "watched_episodes.json")
            // Truncate inside the third record.
            file.writeText(
                StorageUtils.savedJson.encodeToString(episodes)
                    .dropLast(15)
            )
            val loaded = StorageUtils
                .decodeStoreFileSalvaging<WatchedEpisode>(file)
            assertEquals(episodes.take(2), loaded)
            assertTrue(File(dir, "watched_episodes.json.corrupt").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `corrupt playback history salvages complete records`() {
        val dir = Files.createTempDirectory("history110").toFile()
        try {
            fun record(id: Int) = PlaybackRecord(
                type = "movie",
                contentId = id,
                title = "Title } $id",
                image = "https://example.com/$id.jpg",
                url = "https://example.com/$id.mp4",
                quality = "720p",
                sourceType = null,
                positionMs = 5000L,
                durationMs = 60000L,
                updatedAt = id * 1000L
            )
            val records = listOf(record(1), record(2), record(3))
            val file = File(dir, "playback_history.json")
            file.writeText(
                StorageUtils.savedJson.encodeToString(records)
                    .dropLast(30)
            )
            val loaded = StorageUtils
                .decodeStoreFileSalvaging<PlaybackRecord>(file)
            assertEquals(listOf(1, 2), loaded.map { it.contentId })
            assertTrue(
                File(dir, "playback_history.json.corrupt").exists()
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `healthy and missing store files decode plainly`() {
        val dir = Files.createTempDirectory("healthy110").toFile()
        try {
            val missing = File(dir, "nope.json")
            assertTrue(
                StorageUtils.decodeStoreFileSalvaging<WatchedEpisode>(
                    missing
                ).isEmpty()
            )
            assertFalse(File(dir, "nope.json.corrupt").exists())
            val file = File(dir, "watched_episodes.json")
            val episodes = listOf(WatchedEpisode(1, 2, 3, 4L))
            file.writeText(
                StorageUtils.savedJson.encodeToString(episodes)
            )
            assertEquals(
                episodes,
                StorageUtils.decodeStoreFileSalvaging<WatchedEpisode>(
                    file
                )
            )
            assertFalse(
                File(dir, "watched_episodes.json.corrupt").exists()
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- Catalogue HTTPS ----

    @Test
    fun `catalogue defaults are https and stored http upgrades`() {
        assertTrue(ServerSettings.DEFAULT_SERVER_1.startsWith("https://"))
        assertTrue(ServerSettings.DEFAULT_SERVER_2.startsWith("https://"))
        assertTrue(ServerSettings.DEFAULT_SERVER_3.startsWith("https://"))
        // Every pre-round-110 install persisted these HTTP values.
        assertEquals(
            ServerSettings.DEFAULT_SERVER_2,
            ServerSettings.normalizeEditableUrl(
                "http://server-majazi-iran.info"
            )
        )
        assertEquals(
            ServerSettings.DEFAULT_SERVER_3,
            ServerSettings.normalizeEditableUrl(
                "http://server-win-iran.info/"
            )
        )
        // Custom hosts: HTTPS only, as before.
        assertEquals(
            "https://example.com",
            ServerSettings.normalizeEditableUrl("https://example.com")
        )
        assertNull(
            ServerSettings.normalizeEditableUrl("http://example.com")
        )
    }

    // ---- Backup exclusions + string parity ----

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        fail("$relative not found")
        error("unreachable")
    }

    @Test
    fun `backup rules exclude download payloads`() {
        val legacy = sourceText("app/src/main/res/xml/backup_rules.xml")
        val modern = sourceText(
            "app/src/main/res/xml/data_extraction_rules.xml"
        )
        for (xml in listOf(legacy, modern)) {
            assertTrue(xml.contains("download-partials/"))
            assertTrue(xml.contains("download-posters/"))
            assertTrue(xml.contains("path=\"Downloads/\""))
            assertTrue(xml.contains("Download/NamaPlay/"))
            // Records themselves still back up.
            assertFalse(xml.contains("in_app_downloads"))
        }
        // Both cloud backup and device transfer are covered.
        assertTrue(modern.contains("<cloud-backup>"))
        assertTrue(modern.contains("<device-transfer>"))
    }

    @Test
    fun `storage corruption strings exist in english and persian`() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        for (name in listOf(
            "downloads_status_downloading_mobile",
            "downloads_status_queued_mobile",
            "downloads_status_waiting_retry"
        )) {
            assertTrue(name, en.contains("name=\"$name\""))
            assertTrue(name, fa.contains("name=\"$name\""))
        }
    }
}
