package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Round 128 player items 1, 3, 4, 12 + panel-overlap addition.
 * Pure visibility/watchdog rules are tested directly; the
 * Compose wiring (which has no unit-test harness here) is
 * pinned by source census like the other round tests.
 */
class PlayerAutoplayWatchdogPanelTest {

    // Item 1 — autoplay only for series episodes.
    @Test
    fun `autoplay shows only for series episodes`() {
        assertTrue(showAutoplayNextEpisode(isLiveTv = false, isSeriesEpisode = true))
        // Movie: no next episode, toggle hidden.
        assertFalse(showAutoplayNextEpisode(isLiveTv = false, isSeriesEpisode = false))
        // Live TV: already hidden, stays hidden.
        assertFalse(showAutoplayNextEpisode(isLiveTv = true, isSeriesEpisode = true))
        assertFalse(showAutoplayNextEpisode(isLiveTv = true, isSeriesEpisode = false))
    }

    // Item 12 — adaptive detection + cap visibility.
    @Test
    fun `adaptive stream detection from type and url`() {
        assertTrue(isAdaptiveStream("https://h/movie.mp4", "hls"))
        assertTrue(isAdaptiveStream("https://h/stream", "application/dash+xml"))
        assertTrue(isAdaptiveStream("https://h/master.m3u8?token=abc", null))
        assertTrue(isAdaptiveStream("https://h/manifest.MPD#x", ""))
        assertFalse(isAdaptiveStream("https://h/movie.mp4", null))
        assertFalse(isAdaptiveStream("https://h/movie.mkv?x=.m3u8", "mp4"))
        assertFalse(isAdaptiveStream(null, null))
        assertFalse(isAdaptiveStream("", null))
    }

    @Test
    fun `quality cap shows for live and adaptive vod only`() {
        // Live TV keeps the cap even single-rendition.
        assertTrue(showAdaptiveQualityCap(isLiveTv = true, isAdaptiveStream = false))
        // Adaptive VOD shows it.
        assertTrue(showAdaptiveQualityCap(isLiveTv = false, isAdaptiveStream = true))
        // Multi-rendition group is evidence on its own.
        assertTrue(
            showAdaptiveQualityCap(
                isLiveTv = false, isAdaptiveStream = false,
                hasMultiRenditionVideoGroup = true
            )
        )
        // Progressive movie/episode/download: hidden.
        assertFalse(showAdaptiveQualityCap(isLiveTv = false, isAdaptiveStream = false))
    }

    // Item 4 — progress-aware buffering watchdog.
    @Test
    fun `watchdog expires only without progress`() {
        assertTrue(bufferingProgressed(0L, 0L, 5_000L, 0L))
        assertTrue(bufferingProgressed(5_000L, 0L, 5_000L, 1_000L))
        assertFalse(bufferingProgressed(5_000L, 1_000L, 5_000L, 1_000L))
        assertFalse(bufferingProgressed(5_000L, 1_000L, 4_000L, 0L))

        val start = 100_000L
        assertFalse(
            bufferingWatchdogExpired(
                start, start + BUFFERING_WATCHDOG_TIMEOUT_MS - 1,
                BUFFERING_WATCHDOG_TIMEOUT_MS
            )
        )
        assertTrue(
            bufferingWatchdogExpired(
                start, start + BUFFERING_WATCHDOG_TIMEOUT_MS,
                BUFFERING_WATCHDOG_TIMEOUT_MS
            )
        )
        assertEquals(30_000L, BUFFERING_WATCHDOG_TIMEOUT_MS)
        assertEquals(45_000L, RETRY_WATCHDOG_TIMEOUT_MS)
    }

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

    private val playerSource: String
        get() = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )

    private val panelSource: String
        get() = sourceText(
            "app/src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )

    // Item 3 — seek discs compose AFTER the controls Box, so
    // the controls dim (Black 0.4) no longer darkens icon,
    // text and ring while pause stays full white.
    @Test
    fun `seek discs render above controls dim at full white`() {
        val player = playerSource
        val controlsBox = player.indexOf(
            ".alpha(videoPlayerSettings.controlsOpacity)\n        ) {\n            // Dim"
        )
        val seekDiscs = player.indexOf("val seekSides =")
        val lockedRow = player.indexOf("While locked, only a small lock icon")
        assertTrue(controlsBox >= 0)
        assertTrue(seekDiscs > controlsBox)
        assertTrue(seekDiscs < lockedRow)
        // Same white/alpha as pause, no disabled state, same
        // size/position/function as before.
        val seekBlock = player.substring(seekDiscs, lockedRow)
        assertTrue(seekBlock.contains("tint = Color.White"))
        assertTrue(seekBlock.contains("color = Color.White"))
        assertTrue(seekBlock.contains(".size(76.dp)"))
        assertTrue(seekBlock.contains("0.78f"))
        assertTrue(seekBlock.contains("quickSeekBy(forward)"))
        assertFalse(seekBlock.contains("enabled = false"))
    }

    // Items 1+12 wiring + panel overlap addition.
    @Test
    fun `panel gates autoplay and cap and is opaque`() {
        val panel = panelSource
        assertTrue(panel.contains("if (showAutoplay) {"))
        assertTrue(panel.contains("if (showQualityCap) {"))
        // Opaque base under the glass tint (glassFill is 0.45
        // alpha in glass styles and ghosted the controls).
        assertTrue(
            panel.contains(
                ".background(MaterialTheme.colorScheme.background)\n" +
                    "                .background(glassFill("
            )
        )
        val player = playerSource
        // Underlying controls hidden while the panel is open,
        // restored on close.
        assertTrue(player.contains("!showTrackSelectionDialog"))
        val dismiss = player.substringAfter("isAdaptiveStream = adaptiveStream,")
        assertTrue(dismiss.contains("showControls = true"))
        // Series/adaptive flags come from the real playback.
        assertTrue(player.contains("isSeriesEpisode = seriesId != null"))
        assertTrue(player.contains("isAdaptiveStream(effectiveVideoUrl, sourceType)"))
    }

    // Item 4 wiring: cap scope, resume start, shared bandwidth
    // meter, progress-aware watchdogs.
    @Test
    fun `playback fixes are wired`() {
        val player = playerSource
        // Cap constraint only on Live TV / adaptive streams.
        assertEquals(
            2, player.split(").takeIf { adaptiveStream }").size - 1
        )
        // Initial prepare starts at the resume point (VOD).
        assertTrue(player.contains("player.setMediaItem(item, startAtMs)"))
        assertTrue(player.contains("pendingResumeMs?.takeIf { it > 0L }"))
        // Bandwidth estimate survives channel zaps.
        assertTrue(player.contains(".setBandwidthMeter(bandwidthMeter)"))
        assertTrue(player.contains("DefaultBandwidthMeter.Builder(context)"))
        // Watchdogs are progress-aware, not flat delays.
        assertTrue(player.contains("BUFFERING_WATCHDOG_TIMEOUT_MS"))
        assertTrue(player.contains("RETRY_WATCHDOG_TIMEOUT_MS"))
        assertTrue(player.contains("bufferingProgressed("))
        assertFalse(player.contains("delay(30_000L)"))
        assertFalse(player.contains("delay(45_000L)"))
        // Subtitle styling not rebuilt every recomposition.
        assertTrue(player.contains("appliedSubtitleSettings"))
    }
}
