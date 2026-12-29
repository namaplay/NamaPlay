package com.namaplay.app

import androidx.compose.ui.unit.sp
import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.formatDuration
import com.namaplay.app.data.repository.EpisodeLinkGroups
import com.namaplay.app.data.repository.IptvRepository
import com.namaplay.app.data.repository.parseEpisodeNumber
import com.namaplay.app.data.repository.parseLogicalSeasonNumber
import com.namaplay.app.downloads.DownloadNotificationActionKind
import com.namaplay.app.downloads.DownloadNotificationLabels
import com.namaplay.app.downloads.DownloadRecord
import com.namaplay.app.downloads.DownloadStatus
import com.namaplay.app.downloads.downloadProgressNotificationContent
import com.namaplay.app.downloads.downloadProgressNotificationContents
import com.namaplay.app.downloads.isStaleDownloadLinkError
import com.namaplay.app.notifications.NewEpisodeNotifications
import com.namaplay.app.ui.theme.FontManager
import com.namaplay.app.ui.theme.appTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 110 batch 3: typography, waiting-download resume,
 * new-episode notification ids, stale-link retry, parsers.
 */
class TypographyWaitingDownloadsParserTest {

    // ---- A: typography ----

    @Test
    fun typography_letterSpacingZeroEverywhere() {
        val t = appTypography(null)
        val styles = listOf(
            t.displayLarge, t.displayMedium, t.displaySmall,
            t.headlineLarge, t.headlineMedium, t.headlineSmall,
            t.titleLarge, t.titleMedium, t.titleSmall,
            t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall
        )
        // Persian/Arabic joining breaks under any tracking.
        styles.forEach { assertEquals(0.sp, it.letterSpacing) }
    }

    @Test
    fun combinedFamily_carriesBoldWeight() {
        // The chain family must include 700 (real bold file),
        // not stop at 600 and synthesize fake bold.
        assertTrue(700 in FontManager.combinedWeights)
        assertTrue(400 in FontManager.combinedWeights)
    }

    // ---- B: waiting download notification ----

    private val labels = DownloadNotificationLabels(
        downloading = "Downloading",
        queued = "Queued",
        waitingForNetwork = "Waiting for network",
        paused = "Paused",
        completed = "Completed",
        failed = "Failed",
        eta = { "ETA $it" },
        multiple = { "$it downloads" },
        waitingForWifi = "Waiting for Wi-Fi",
        waitingToRetry = "Waiting to retry"
    )

    private fun record(
        id: String,
        status: DownloadStatus,
        createdAt: Long = 1L,
        waitingForNetwork: Boolean = false,
        nextRetryAtMs: Long = 0L
    ) = DownloadRecord(
        id = id,
        title = "Title $id",
        url = "https://example.com/$id.mkv",
        fileName = "$id.mkv",
        mimeType = "video/x-matroska",
        status = status,
        createdAt = createdAt,
        waitingForNetwork = waitingForNetwork,
        nextRetryAtMs = nextRetryAtMs
    )

    @Test
    fun waitingDownload_offersResume() {
        val queued = downloadProgressNotificationContent(
            record("a", DownloadStatus.QUEUED), "en", labels,
            nowMs = 1_000L
        )
        assertEquals(
            listOf(
                DownloadNotificationActionKind.RESUME,
                DownloadNotificationActionKind.PAUSE,
                DownloadNotificationActionKind.CANCEL
            ),
            queued.actions
        )
        val backoff = downloadProgressNotificationContent(
            record(
                "b", DownloadStatus.QUEUED, nextRetryAtMs = 9_000L
            ),
            "en", labels, nowMs = 1_000L
        )
        assertEquals("Waiting to retry", backoff.subText)
        assertTrue(
            DownloadNotificationActionKind.RESUME in backoff.actions
        )
        val wifi = downloadProgressNotificationContent(
            record("c", DownloadStatus.QUEUED), "en", labels,
            nowMs = 1_000L, waitingForWifi = true
        )
        assertEquals("Waiting for Wi-Fi", wifi.subText)
    }

    @Test
    fun waitingDownloads_eachGetAPostBesideRunning() {
        val contents = downloadProgressNotificationContents(
            listOf(
                record("run", DownloadStatus.DOWNLOADING, 1L),
                record("wait1", DownloadStatus.QUEUED, 2L),
                record(
                    "wait2", DownloadStatus.QUEUED, 3L,
                    waitingForNetwork = true
                )
            ),
            "en", labels, nowMs = 1_000L
        )
        assertEquals(
            listOf("run", "wait1", "wait2"),
            contents.map { it.recordId }
        )
        assertTrue(
            contents.drop(1).all {
                DownloadNotificationActionKind.RESUME in it.actions
            }
        )
    }

    // ---- C: new-episode notification id ----

    @Test
    fun newEpisodeNotificationId_disjointFromDownloads() {
        // Download ids: progress 41980..41999, alerts
        // 42000..107535. A series id in those ranges must
        // not collide.
        for (seriesId in listOf(1, 41999, 42000, 107535, 36290)) {
            val id = NewEpisodeNotifications
                .notificationIdFor(seriesId)
            assertTrue(id !in 41980..107535)
        }
        assertTrue(
            NewEpisodeNotifications.notificationIdFor(5) !=
                NewEpisodeNotifications.notificationIdFor(6)
        )
    }

    // ---- D: stale link ----

    @Test
    fun staleLinkError_404And410() {
        assertTrue(isStaleDownloadLinkError("HTTP 404"))
        assertTrue(isStaleDownloadLinkError("HTTP 410"))
        assertFalse(isStaleDownloadLinkError("HTTP 403"))
        assertFalse(isStaleDownloadLinkError("wrote 140410 bytes"))
        assertFalse(isStaleDownloadLinkError(null))
    }

    // ---- E: parsers ----

    @Test
    fun seasonNumber_gluedAndPast20() {
        assertEquals(2, parseLogicalSeasonNumber("فصل۲"))
        assertEquals(2, parseLogicalSeasonNumber("فصل ۲"))
        assertEquals(21, parseLogicalSeasonNumber("فصل ۲۱"))
        assertEquals(21, parseLogicalSeasonNumber("فصل بیست و یکم 720"))
        assertEquals(32, parseLogicalSeasonNumber("فصل سی و دوم"))
        assertEquals(30, parseLogicalSeasonNumber("فصل سی‌ام"))
        assertEquals(1, parseLogicalSeasonNumber("فصل اول 720 زیرنویس"))
        assertEquals(2, parseLogicalSeasonNumber("Season2"))
        assertEquals(21, parseLogicalSeasonNumber("Season 21"))
        assertEquals(
            21, parseLogicalSeasonNumber("Season twenty-one")
        )
        assertEquals(
            21, parseLogicalSeasonNumber("Season Twenty First")
        )
        assertEquals(3, parseLogicalSeasonNumber("Season Three"))
        assertNull(parseLogicalSeasonNumber("720 زیرنویس"))
        assertNull(parseLogicalSeasonNumber(null))
    }

    @Test
    fun episodeNumber_wordBoundaryAndGlued() {
        assertEquals(12, parseEpisodeNumber("قسمت 12"))
        assertEquals(12, parseEpisodeNumber("قسمت۱۲"))
        assertEquals(12, parseEpisodeNumber("S01E12"))
        assertEquals(12, parseEpisodeNumber("Episode12"))
        assertEquals(3, parseEpisodeNumber("(ep3)"))
        assertEquals(3, parseEpisodeNumber("Ep. 3"))
        // No invented numbers from inside other words.
        assertNull(parseEpisodeNumber("Deep 2"))
        assertNull(parseEpisodeNumber("Step 12"))
        assertNull(parseEpisodeNumber("Class01E12"))
        assertNull(parseEpisodeNumber("تیزر"))
    }

    @Test
    fun orderedEpisodes_unnumberedAfterNumbered() {
        fun ep(id: Int, title: String) = Episode(
            id = id, title = title, description = "",
            duration = null, image = "", sources = emptyList()
        )
        val ordered = EpisodeLinkGroups.orderedEpisodes(
            listOf(
                ep(3, "قسمت 3"), ep(9, "تیزر"),
                ep(2, "قسمت 2"), ep(1, "قسمت 1")
            )
        )
        assertEquals(listOf(1, 2, 3, 9), ordered.map { it.id })
        // No numbered episodes: API order preserved.
        val unnumbered = EpisodeLinkGroups.orderedEpisodes(
            listOf(ep(2, "ویژه"), ep(1, "تیزر"))
        )
        assertEquals(listOf(2, 1), unnumbered.map { it.id })
    }

    @Test
    fun duration_100minForms() {
        assertEquals("1h 40m", formatDuration("100min"))
        assertEquals("1h 40m", formatDuration("100 min"))
        assertEquals("1h 40m", formatDuration("100m"))
        assertEquals("2h 15m", formatDuration("2h15m"))
        assertEquals("2h 15m", formatDuration("2H15M"))
    }

    @Test
    fun m3u_rtmpRtspAndExtGrp() {
        // Round 112 supersedes the round-110 listing of
        // rtmp/rtsp/udp channels: the RTSP/RTMP Media3
        // modules are not bundled, so unsupported schemes
        // are filtered instead of failing in the player.
        // #EXTGRP / case-insensitive attributes still apply
        // to the playable entries.
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="a" group-title="News",Channel A
            rtmp://example.com/a
            #EXTINF:-1,Channel B
            #EXTGRP:Sports
            https://example.com/b.m3u8
            #EXTGRP:Kids
            #EXTINF:-1,Channel C
            https://example.com/c.m3u8
            #extinf:-1 TVG-ID="d" GROUP-TITLE="Music",Channel D
            #extvlcopt:http-user-agent=AgentX
            https://example.com/d.m3u8
            #EXTINF:-1,Channel E
            rtsp://example.com/e
        """.trimIndent()
        val channels = IptvRepository().parseM3u(playlist)
        assertEquals(3, channels.size)
        assertEquals("Sports", channels[0].group)
        assertEquals("Kids", channels[1].group)
        assertEquals("Music", channels[2].group)
        assertEquals("d", channels[2].id)
        assertEquals("AgentX", channels[2].userAgent)
    }

    @Test
    fun iptvCache_expires() {
        assertTrue(IptvRepository.cacheFresh(1_000L, 2_000L))
        assertFalse(
            IptvRepository.cacheFresh(
                1_000L, 1_000L + IptvRepository.CACHE_TTL_MS
            )
        )
        assertFalse(IptvRepository.cacheFresh(2_000L, 1_000L))
    }
}
