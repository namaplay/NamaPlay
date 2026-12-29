package com.namaplay.app.utils

import com.namaplay.app.data.model.PlaybackProgress
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.languageTokenMatches
import com.namaplay.app.data.repository.MediaSourceParser
import com.namaplay.app.formatTime
import com.namaplay.app.notifications.NewEpisodeDetector
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 85, item 2 (Worker B full debug): regression tests for the
 * defects found in the audit. Each test names the broken behaviour
 * it pins down.
 */
class PlaybackSubtitleAuditRegressionTest {

    // ---- PlaybackProgress: short videos / trailers ----

    @Test
    fun `a short trailer is not finished halfway through`() {
        // 90 s trailer at 30 s and 2-minute trailer at 60 s were
        // "finished" by the ungated last-60-seconds rule.
        assertFalse(PlaybackProgress.isFinished(30_000L, 90_000L))
        assertFalse(PlaybackProgress.isFinished(60_000L, 120_000L))
        assertFalse(PlaybackProgress.isFinished(240_000L, 300_000L))
    }

    @Test
    fun `short videos still finish at 95 percent and long ones in the last minute`() {
        assertTrue(PlaybackProgress.isFinished(86_000L, 90_000L)) // >95%
        // 45-minute episode stopped 40 s from the end (credits).
        assertTrue(PlaybackProgress.isFinished(2_660_000L, 2_700_000L))
        // Same remaining time on a 9-minute video is not finished
        // unless the 95% rule says so (500/540 = 92.6%).
        assertFalse(PlaybackProgress.isFinished(500_000L, 540_000L))
        assertTrue(PlaybackProgress.isFinished(0L, 90_000L, ended = true))
        assertFalse(PlaybackProgress.isFinished(0L, 90_000L))
    }

    @Test
    fun `unknown reported duration does not erase a known one`() {
        assertEquals(7_200_000L, PlaybackProgress.resolvedDurationMs(0L, 7_200_000L, 0L))
        assertEquals(7_200_000L, PlaybackProgress.resolvedDurationMs(-9_223_372_036_854_775_807L, 0L, 7_200_000L))
        assertEquals(5_000L, PlaybackProgress.resolvedDurationMs(5_000L, 7_200_000L, 7_200_000L))
        assertEquals(0L, PlaybackProgress.resolvedDurationMs(0L, 0L, 0L))
    }

    // ---- SubtitleSettings sanitisation ----

    @Test
    fun `subtitle settings are clamped to the UI ranges`() {
        val clean = SubtitleSettings(
            textSize = 9999f,
            textOpacity = 4f,
            backgroundOpacity = -1f,
            outlineOpacity = Float.NaN,
            verticalOffsetDp = 5000,
            outlineThicknessDp = 99f
        ).sanitized()
        assertEquals(60f, clean.textSize, 0f)
        assertEquals(1f, clean.textOpacity, 0f)
        assertEquals(0f, clean.backgroundOpacity, 0f)
        assertEquals(1f, clean.outlineOpacity, 0f)
        assertEquals(100, clean.verticalOffsetDp)
        assertEquals(8f, clean.outlineThicknessDp, 0f)
    }

    @Test
    fun `non-finite subtitle size falls back and in-range settings are untouched`() {
        assertEquals(
            SubtitleSettings.DEFAULT.textSize,
            SubtitleSettings(textSize = Float.POSITIVE_INFINITY).sanitized().textSize,
            0f
        )
        val inRange = SubtitleSettings()
        assertTrue(inRange.sanitized() === inRange)
        // NaN opacity is sanitised before it can reach the colour
        // path (withOpacity also guards it; Color.argb is an
        // android.jar stub in unit tests, so it is not called here).
        assertEquals(1f, SubtitleSettings(textOpacity = Float.NaN).sanitized().textOpacity, 0f)
    }

    // ---- NewEpisodeDetector episode numbers ----

    @Test
    fun `ep inside a word is not an episode number`() {
        assertEquals(null, NewEpisodeDetector.episodeNumberOf("Step 12"))
        assertEquals(null, NewEpisodeDetector.episodeNumberOf("Deep 2"))
        assertEquals(12, NewEpisodeDetector.episodeNumberOf("Ep 12"))
        assertEquals(3, NewEpisodeDetector.episodeNumberOf("Episode 3"))
        assertEquals(5, NewEpisodeDetector.episodeNumberOf("S01E05"))
        assertEquals(7, NewEpisodeDetector.episodeNumberOf("قسمت ۷"))
    }

    // ---- Language filter compound values ----

    @Test
    fun `compound language values match their languages`() {
        assertTrue(languageTokenMatches("زبان اصلی (هندی) همراه با دوبله پارسی", "هندی"))
        assertTrue(languageTokenMatches("Vietnamese دوبله فارسی", "فارسی"))
        assertTrue(languageTokenMatches("انگلیسی", "انگلیسی"))
        assertTrue(languageTokenMatches("کره‌ای", "کره ای"))
        assertFalse(languageTokenMatches("انگلیسی", "فارسی"))
        assertFalse(languageTokenMatches("", "فارسی"))
    }

    // ---- MediaSourceParser human sizes ----

    @Test
    fun `human source sizes parse thousands, decimal commas and Persian digits`() {
        fun size(raw: String): Long? =
            MediaSourceParser.parse(JSONObject().put("size", raw)).size
        assertEquals(1200L * 1024 * 1024, size("1,200 MB"))
        assertEquals((1.2 * 1024 * 1024 * 1024).toLong(), size("1,2 GB"))
        assertEquals(850L * 1024 * 1024, size("۸۵۰ MB"))
        assertEquals(700L * 1024, size("700 KB"))
        assertEquals(null, size("unknown"))
    }

    // ---- formatTime / formatSize guards ----

    @Test
    fun `formatTime clamps unknown and negative values`() {
        assertEquals("00:00", formatTime(-9_223_372_036_854_775_807L))
        assertEquals("00:00", formatTime(-5_000L))
        assertEquals("01:05", formatTime(65_000L))
        assertEquals("01:02:03", formatTime(3_723_000L))
    }

    @Test
    fun `formatSize never renders a negative size`() {
        assertEquals("0 B", CacheUtils.formatSize(-42L))
        assertEquals("850 B", CacheUtils.formatSize(850L))
    }
}
