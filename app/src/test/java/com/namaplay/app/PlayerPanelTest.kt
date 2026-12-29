package com.namaplay.app

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.SubtitleEncoding
import com.namaplay.app.data.model.SubtitlePreset
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.utils.SleepTimerOption
import com.namaplay.app.utils.SubtitleFileSupport
import com.namaplay.app.utils.audioTrackLabel
import com.namaplay.app.utils.bitrateLabel
import com.namaplay.app.utils.codecLabel
import com.namaplay.app.utils.episodeListEntries
import com.namaplay.app.utils.frameRateLabel
import com.namaplay.app.utils.nextPlayableEntry
import com.namaplay.app.utils.previousPlayableEntry
import com.namaplay.app.utils.qualityNameForHeight
import com.namaplay.app.utils.sleepMinutesRemaining
import com.namaplay.app.utils.videoTrackLabel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 112 player panel: subtitle decoding/delay/presets, sleep
 * timer, quality/audio labels, episode list, persisted-settings
 * sanitising, fa/en string parity and the stale User-Agent sweep.
 */
class PlayerPanelTest {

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

    // ---- Subtitle decoding (Windows-1256 Persian SRT) ----

    @Test
    fun decode_auto_fallsBackToWindows1256ForPersianBytes() {
        // "سلام" + "پخش" in Windows-1256 bytes.
        val bytes = byteArrayOf(
            0xD3.toByte(), 0xE1.toByte(), 0xC7.toByte(), 0xE3.toByte(),
            0x20, 0x81.toByte(), 0xCE.toByte(), 0xD4.toByte()
        )
        assertEquals(
            "سلام پخش",
            SubtitleFileSupport.decode(bytes, SubtitleEncoding.AUTO)
        )
        assertEquals(
            "سلام پخش",
            SubtitleFileSupport.decode(bytes, SubtitleEncoding.WINDOWS_1256)
        )
    }

    @Test
    fun decode_auto_keepsValidUtf8AndStripsBom() {
        val text = "زیرنویس نمونه"
        assertEquals(
            text,
            SubtitleFileSupport.decode(
                text.toByteArray(Charsets.UTF_8), SubtitleEncoding.AUTO
            )
        )
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            text.toByteArray(Charsets.UTF_8)
        assertEquals(
            text,
            SubtitleFileSupport.decode(bom, SubtitleEncoding.AUTO)
        )
    }

    @Test
    fun decode_explicitWindows1252() {
        val bytes = "caf\u00E9".toByteArray(Charsets.ISO_8859_1)
        assertEquals(
            "caf\u00E9",
            SubtitleFileSupport.decode(bytes, SubtitleEncoding.WINDOWS_1252)
        )
    }

    // ---- Subtitle delay (re-timing) ----

    @Test
    fun shiftTimestamps_srtBothSignsAndClamp() {
        val srt = "1\n00:00:01,000 --> 00:00:03,500\nHello\n"
        assertEquals(
            "1\n00:00:02,250 --> 00:00:04,750\nHello\n",
            SubtitleFileSupport.shiftTimestamps(srt, 1_250)
        )
        assertEquals(
            "1\n00:00:00,000 --> 00:00:01,500\nHello\n",
            SubtitleFileSupport.shiftTimestamps(srt, -2_000)
        )
        assertEquals(srt, SubtitleFileSupport.shiftTimestamps(srt, 0))
    }

    @Test
    fun shiftTimestamps_vttKeepsDotSeparator() {
        val vtt = "WEBVTT\n\n00:01:00.000 --> 00:01:02.000\nHi\n"
        assertEquals(
            "WEBVTT\n\n00:01:00.500 --> 00:01:02.500\nHi\n",
            SubtitleFileSupport.shiftTimestamps(vtt, 500)
        )
    }

    @Test
    fun prepareText_decodesAndShiftsTogether() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\n" +
            String(
                byteArrayOf(0xD3.toByte(), 0xE1.toByte(), 0xC7.toByte(), 0xE3.toByte()),
                Charsets.ISO_8859_1
            ) + "\n"
        val bytes = srt.toByteArray(Charsets.ISO_8859_1)
        assertEquals(
            "1\n00:00:01,500 --> 00:00:02,500\nسلام\n",
            SubtitleFileSupport.prepareText(bytes, SubtitleEncoding.AUTO, 500)
        )
    }

    @Test
    fun storageKey_stablePerTitleAndDistinctAcrossTitles() {
        val a = SubtitleFileSupport.storageKey(1, 2, 3, null, "https://x/a.mkv")
        val b = SubtitleFileSupport.storageKey(1, 2, 3, null, "https://y/other.mkv")
        val c = SubtitleFileSupport.storageKey(1, 2, 4, null, "https://x/a.mkv")
        assertEquals(a, b) // episode identity wins over the URL
        assertFalse(a == c)
        assertEquals(32, a.length)
    }

    // ---- Presets + settings sanitising ----

    @Test
    fun presets_applyAndMatchWithoutTouchingDelayOrEncoding() {
        val base = SubtitleSettings(
            delayMs = 750, encoding = SubtitleEncoding.WINDOWS_1256
        )
        for (preset in SubtitlePreset.entries) {
            val applied = preset.applyTo(base)
            assertTrue(preset.name, preset.matches(applied))
            assertEquals(750, applied.delayMs)
            assertEquals(SubtitleEncoding.WINDOWS_1256, applied.encoding)
        }
        assertEquals(
            SubtitlePreset.CLASSIC,
            SubtitlePreset.matching(SubtitleSettings.DEFAULT)
        )
        assertNull(
            SubtitlePreset.matching(SubtitleSettings.DEFAULT.copy(textSize = 18f))
        )
    }

    @Test
    fun subtitleSettings_sanitizedClampsDelay() {
        assertEquals(
            SubtitleSettings.DELAY_MAX_MS,
            SubtitleSettings(delayMs = 999_999).sanitized().delayMs
        )
        assertEquals(
            SubtitleSettings.DELAY_MIN_MS,
            SubtitleSettings(delayMs = -999_999).sanitized().delayMs
        )
    }

    @Test
    fun videoPlayerSettings_sanitizedClampsSeekAndBoost() {
        val clean = VideoPlayerSettings(
            seekTimeSeconds = 999, volumeBoostDb = 99
        ).sanitized()
        assertEquals(VideoPlayerSettings.SEEK_MAX_SECONDS, clean.seekTimeSeconds)
        assertEquals(VideoPlayerSettings.VOLUME_BOOST_MAX_DB, clean.volumeBoostDb)
        assertEquals(
            0, VideoPlayerSettings(volumeBoostDb = -3).sanitized().volumeBoostDb
        )
        // Player-controls concept clamps.
        val controls = VideoPlayerSettings(
            quickSeekSeconds = 999, controlsOpacity = 0.05f,
            longPressSpeed = 9f
        ).sanitized()
        assertEquals(
            VideoPlayerSettings.SEEK_MAX_SECONDS, controls.quickSeekSeconds
        )
        assertEquals(
            VideoPlayerSettings.CONTROLS_OPACITY_MIN,
            controls.controlsOpacity, 0.001f
        )
        assertEquals(
            VideoPlayerSettings.LONG_PRESS_SPEED_MAX,
            controls.longPressSpeed, 0.001f
        )
        assertEquals(
            1f,
            VideoPlayerSettings(controlsOpacity = Float.NaN)
                .sanitized().controlsOpacity, 0.001f
        )
    }

    // ---- Sleep timer ----

    @Test
    fun sleepTimer_deadlinesAndRemaining() {
        assertNull(SleepTimerOption.OFF.deadlineFrom(1_000L))
        assertNull(SleepTimerOption.END_OF_EPISODE.deadlineFrom(1_000L))
        assertTrue(SleepTimerOption.END_OF_EPISODE.isEndOfEpisode)
        assertEquals(
            1_000L + 30 * 60_000L,
            SleepTimerOption.MIN_30.deadlineFrom(1_000L)
        )
        assertEquals(30, sleepMinutesRemaining(1_800_000L, 0L))
        assertEquals(1, sleepMinutesRemaining(59_000L, 0L))
        assertEquals(0, sleepMinutesRemaining(1_000L, 2_000L))
        assertEquals(0, sleepMinutesRemaining(null, 0L))
    }

    // ---- Quality / audio labels ----

    @Test
    fun qualityLabels() {
        assertEquals("2160p", qualityNameForHeight(2160))
        assertEquals("1080p", qualityNameForHeight(1080))
        assertEquals("720p", qualityNameForHeight(720))
        assertNull(qualityNameForHeight(0))
        assertEquals("2.5 Mbps", bitrateLabel(2_500_000))
        assertEquals("800 kbps", bitrateLabel(800_000))
        assertNull(bitrateLabel(0))
        // FA: fully Persian bitrate / frame rate; the short
        // technical parts (1080p, resolution, codec) stay.
        assertEquals(
            "۲٫۵ مگابیت بر ثانیه", bitrateLabel(2_500_000, "fa")
        )
        assertEquals(
            "۸۰۰ کیلوبیت بر ثانیه", bitrateLabel(800_000, "fa")
        )
        assertEquals("۲۴ فریم بر ثانیه", frameRateLabel(24f, "fa"))
        assertEquals("24 fps", frameRateLabel(24f, "en"))
        assertNull(frameRateLabel(0f, "fa"))
        assertEquals(
            "1080p · 1920×1080 · ۲٫۵ مگابیت بر ثانیه · " +
                "۲۴ فریم بر ثانیه · H.264",
            videoTrackLabel(
                1920, 1080, 2_500_000, 24f, "video/avc", null, "fa"
            )
        )
        assertEquals("H.265", codecLabel("video/hevc"))
        assertEquals("AAC", codecLabel("audio/mp4a-latm"))
        assertEquals(
            "1080p · 1920×1080 · 2.5 Mbps · 25 fps · H.264",
            videoTrackLabel(1920, 1080, 2_500_000, 25f, "video/avc", null)
        )
        assertEquals(
            "Persian · AAC · Stereo · 48 kHz",
            audioTrackLabel("Persian", "audio/mp4a-latm", 2, 48_000)
        )
    }

    // ---- Episode list ----

    private fun episode(id: Int, vararg sources: Source) =
        Episode(id, "Episode $id", "", null, "", sources.toList())

    private fun source(id: Int, quality: String, type: String = "direct") =
        Source(id, quality, type, "https://example.com/$id.mkv")

    @Test
    fun episodeList_marksCurrentPicksPreferredAndSkipsSourcelessNext() {
        val seasons = listOf(
            Season(
                1, "Season 1", listOf(
                    episode(1, source(11, "720"), source(12, "1080")),
                    episode(2),
                    episode(3, source(13, "720"))
                )
            )
        )
        val entries = episodeListEntries(seasons, 1, 1, "1080", "direct")
        assertEquals(3, entries.size)
        assertTrue(entries[0].isCurrent)
        assertEquals("1080", entries[0].source?.quality)
        assertNull(entries[1].source) // listed honestly, not hidden
        assertEquals(3, nextPlayableEntry(entries)?.episode?.id)
        assertNull(
            nextPlayableEntry(
                episodeListEntries(seasons, 1, 3, "1080", "direct")
            )
        )
        // Previous skips the sourceless episode too.
        assertEquals(
            1,
            previousPlayableEntry(
                episodeListEntries(seasons, 1, 3, "1080", "direct")
            )?.episode?.id
        )
        assertNull(previousPlayableEntry(entries))
    }

    // ---- Wiring / census source checks ----

    @Test
    fun panel_hasFourTabsAndNoStaleUserAgent() {
        val panel = sourceText(
            "app/src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )
        for (tab in listOf("QUALITY", "AUDIO", "SUBTITLE", "PLAYBACK")) {
            assertTrue(tab, panel.contains("PlayerPanelTab.$tab"))
        }
        val activity = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(activity.contains("PlayerPanel("))
        assertFalse(activity.contains("fun TrackSelectionDialog("))
        assertTrue(activity.contains("PlayerMediaSession("))
        assertTrue(activity.contains("UploadedSubtitleStore"))

        val mainRoot = File(
            sourceText("app/src/main/java/com/namaplay/app/NamaPlayApp.kt")
                .let { "app/src/main/java" }
        )
        // Walk up to the repo root the same way sourceText does.
        var dir: File? = File("").absoluteFile
        var javaRoot: File? = null
        while (dir != null && javaRoot == null) {
            val candidate = File(dir, "app/src/main/java")
            if (candidate.isDirectory) javaRoot = candidate
            dir = dir.parentFile
        }
        assertTrue(javaRoot != null)
        val offenders = javaRoot!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter {
                it.readText().contains("NamaPlay/2.56.0") &&
                    it.name != "AppUserAgent.kt"
            }
            .map { it.name }
            .toList()
        assertEquals(emptyList<String>(), offenders)
        assertTrue(mainRoot.path.isNotEmpty())
    }

    @Test
    fun panelStrings_existInEnglishAndPersian() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        val keys = listOf(
            "player_panel_quality", "player_panel_audio",
            "player_panel_subtitle", "player_panel_playback",
            "player_quality_auto", "player_volume_boost",
            "player_night_mode", "player_subtitle_preset",
            "player_preset_classic", "player_preset_cinema",
            "player_preset_large", "player_preset_minimal",
            "player_preset_high_contrast", "player_subtitle_delay",
            "player_subtitle_encoding", "player_encoding_auto",
            "player_encoding_1256", "subtitle_upload_remove",
            "player_next_episode", "player_previous_episode",
            "player_now_playing", "player_episode_list",
            "player_sleep_timer", "player_sleep_end_episode",
            "player_seek_amount", "player_buffer_preset",
            "player_playback_info", "player_controls_section",
            "player_quick_seek",
            "player_controls_opacity", "player_long_press_speed",
            "player_subtitle_lock", "player_subtitle_rise",
            "player_pip_lock", "player_subtitle_drag_hint",
            "player_subtitle_sync_reset"
        )
        for (key in keys) {
            assertTrue("en $key", en.contains("name=\"$key\""))
            assertTrue("fa $key", fa.contains("name=\"$key\""))
        }
    }
}
