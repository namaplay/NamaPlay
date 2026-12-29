package com.namaplay.app.downloads

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Selected season/quality batch download: plan choice,
 * honest exact/partial/unknown totals, duplicate skipping
 * and result counts. No local build — CI runs these.
 */
class SeasonBatchDownloadTest {

    private fun episode(
        id: Int,
        vararg sources: Source
    ) = Episode(
        id = id, title = "قسمت $id", description = "",
        duration = null, image = "",
        sources = sources.toList()
    )

    private fun source(
        url: String,
        quality: String = "720",
        size: Long? = null,
        approximate: Boolean = false,
        sizeMax: Long? = null
    ) = Source(
        type = "direct", quality = quality, url = url,
        size = size, sizeIsApproximate = approximate,
        sizeMax = sizeMax
    )

    @Test
    fun `plan picks first downloadable link and exact sizes`() {
        val plans = planSeasonBatch(
            listOf(
                episode(
                    1,
                    source("https://x/1.m3u8"),
                    source("https://x/1.mkv", size = 100),
                    source("https://x/1b.mkv", size = 200)
                ),
                episode(2, source("https://x/2.mkv")),
                episode(3, source("https://x/3.mpd"))
            )
        ) { url -> if (url.endsWith("2.mkv")) 50L else null }
        // Playlist-only episode gets no plan.
        assertEquals(2, plans.size)
        assertEquals("https://x/1.mkv", plans[0].source.url)
        assertEquals(100L, plans[0].exactBytes)
        // Probed exact size wins for the second.
        assertEquals(50L, plans[1].exactBytes)
        val summary = seasonBatchSizeSummary(plans)
        assertEquals(150L, summary.exactTotalBytes)
    }

    @Test
    fun `approximate or ranged sizes are not exact`() {
        val plans = planSeasonBatch(
            listOf(
                episode(
                    1,
                    source(
                        "https://x/1.mkv", size = 100,
                        approximate = true
                    )
                ),
                episode(
                    2,
                    source(
                        "https://x/2.mkv", size = 100,
                        sizeMax = 120
                    )
                ),
                episode(3, source("https://x/3.mkv", size = 30))
            )
        ) { null }
        val summary = seasonBatchSizeSummary(plans)
        assertEquals(3, summary.episodeCount)
        assertEquals(1, summary.exactKnownCount)
        assertEquals(30L, summary.exactKnownBytes)
        // Partial: no exact total is claimed.
        assertNull(summary.exactTotalBytes)
    }

    @Test
    fun `queued summary excludes skipped and unplannable`() {
        // 5 episodes: 2 queued exact, 1 skipped exact,
        // 1 skipped unknown-size, 1 unplannable (playlist).
        val plans = planSeasonBatch(
            listOf(
                episode(1, source("https://x/1.mkv", size = 100)),
                episode(2, source("https://x/2.mkv", size = 50)),
                episode(3, source("https://x/3.mkv", size = 999)),
                episode(4, source("https://x/4.mkv")),
                episode(5, source("https://x/5.m3u8"))
            )
        ) { null }
        assertEquals(4, plans.size)
        val queued = seasonBatchQueuedPlans(plans) {
            it.episode.id in setOf(3, 4)
        }
        val summary = seasonBatchSizeSummary(queued)
        // Count and exact total describe queued only: the
        // skipped exact size is out, the skipped unknown
        // size does not block the exact total, and the
        // unplannable episode is in neither.
        assertEquals(2, summary.episodeCount)
        assertEquals(2, summary.exactKnownCount)
        assertEquals(150L, summary.exactTotalBytes)
    }

    @Test
    fun `queued partial summary counts queued only`() {
        val plans = planSeasonBatch(
            listOf(
                episode(1, source("https://x/1.mkv", size = 100)),
                episode(2, source("https://x/2.mkv")),
                episode(3, source("https://x/3.mkv", size = 999))
            )
        ) { null }
        val summary = seasonBatchSizeSummary(
            seasonBatchQueuedPlans(plans) { it.episode.id == 3 }
        )
        assertEquals(2, summary.episodeCount)
        assertEquals(1, summary.exactKnownCount)
        assertEquals(100L, summary.exactKnownBytes)
        assertNull(summary.exactTotalBytes)
    }

    @Test
    fun `unknown sizes give no total`() {
        val plans = planSeasonBatch(
            listOf(episode(1, source("https://x/1.mkv")))
        ) { null }
        val summary = seasonBatchSizeSummary(plans)
        assertEquals(0, summary.exactKnownCount)
        assertNull(summary.exactTotalBytes)
    }

    private fun item(
        status: DownloadStatus,
        quality: String? = "720",
        episodeId: Int = 1,
        title: String = "Series · فصل اول · قسمت ۱"
    ) = DownloadItem(
        id = "id-$episodeId-$status", title = title,
        posterUrl = null, status = status, progress = 0f,
        downloadedBytes = 0, totalBytes = null,
        speedBytesPerSecond = null, etaSeconds = null,
        errorMessage = null, uri = null, quality = quality,
        catalogueRef = DownloadCatalogueRef(
            mediaType = MEDIA_TYPE_SERIES, contentId = 9,
            seasonId = 2, episodeId = episodeId,
            title = "Series", faTitle = null,
            seasonTitle = "فصل اول", episodeTitle = "قسمت ۱"
        )
    )

    private val ref = DownloadCatalogueRef(
        mediaType = MEDIA_TYPE_SERIES, contentId = 9,
        seasonId = 2, episodeId = 1, title = "Series",
        faTitle = null, seasonTitle = "فصل اول",
        episodeTitle = "قسمت ۱"
    )

    @Test
    fun `already downloaded or downloading same quality skips`() {
        for (status in listOf(
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PAUSED,
            DownloadStatus.COMPLETED
        )) {
            assertTrue(
                seasonBatchAlreadyDownloaded(
                    listOf(item(status)), "any", "720", ref
                )
            )
        }
        // Failed/cancelled never block; other quality or
        // other episode never blocks.
        assertFalse(
            seasonBatchAlreadyDownloaded(
                listOf(item(DownloadStatus.FAILED)),
                "any", "720", ref
            )
        )
        assertFalse(
            seasonBatchAlreadyDownloaded(
                listOf(item(DownloadStatus.CANCELLED)),
                "any", "720", ref
            )
        )
        assertFalse(
            seasonBatchAlreadyDownloaded(
                listOf(
                    item(DownloadStatus.COMPLETED, "1080")
                ),
                "any", "720", ref
            )
        )
        assertFalse(
            seasonBatchAlreadyDownloaded(
                listOf(
                    item(DownloadStatus.COMPLETED, episodeId = 2)
                ),
                "any", "720", ref
            )
        )
    }

    @Test
    fun `run counts queued skipped failed and unplannable`() {
        val plans = planSeasonBatch(
            listOf(
                episode(1, source("https://x/1.mkv")),
                episode(2, source("https://x/2.mkv")),
                episode(3, source("https://x/3.mkv")),
                episode(4, source("https://x/4.mkv"))
            )
        ) { null }
        val outcomes = listOf(
            SeasonBatchOutcome.QUEUED,
            SeasonBatchOutcome.SKIPPED,
            SeasonBatchOutcome.FAILED,
            SeasonBatchOutcome.QUEUED
        ).iterator()
        val result = runSeasonBatch(plans, unplannable = 1) {
            outcomes.next()
        }
        assertEquals(SeasonBatchResult(2, 1, 2), result)
    }

    @Test
    fun `episode title skips blank and null parts`() {
        assertEquals(
            "Series · فصل اول · قسمت ۱",
            episodeDownloadTitle("Series", "فصل اول", "قسمت ۱")
        )
        assertEquals(
            "Series · قسمت ۱",
            episodeDownloadTitle("Series", "null", "قسمت ۱")
        )
    }
}
