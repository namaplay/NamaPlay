package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 103 (Worker D) — download watched state is separate
 * from Continue Watching: position/duration/finished live on
 * the [DownloadRecord] itself, resume comes from there, a
 * finished download replays from the start, and the overflow's
 * «نمایش جزئیات» route needs a real catalogue identity.
 * (The player side — playbackEntry null for downloads, persist
 * onto the record only — is Android wiring in
 * VideoPlayerActivity / DownloadManager.play.)
 */
class DownloadsRound103WorkerDTest {

    private fun record(
        watchedPositionMs: Long = 0L,
        watchedDurationMs: Long = 0L,
        watchedFinished: Boolean = false
    ) = DownloadRecord(
        id = "dl-1", title = "Film",
        url = "https://cdn.example.com/f.mp4",
        mediaType = MEDIA_TYPE_MOVIE,
        fileName = "Film.mp4", mimeType = "video/mp4",
        status = DownloadStatus.COMPLETED,
        contentId = 7, catalogueTitle = "Film",
        watchedPositionMs = watchedPositionMs,
        watchedDurationMs = watchedDurationMs,
        watchedFinished = watchedFinished
    )

    @Test
    fun `saving progress touches only the watched fields`() {
        val before = record()
        val after = DownloadLogic.withWatchedProgress(
            before, positionMs = 300_000, durationMs = 600_000,
            ended = false
        )
        assertEquals(300_000L, after.watchedPositionMs)
        assertEquals(600_000L, after.watchedDurationMs)
        assertFalse(after.watchedFinished)
        // Everything else — identity included — is untouched, so
        // nothing about the catalogue title changed anywhere.
        assertEquals(
            before.copy(
                watchedPositionMs = 300_000,
                watchedDurationMs = 600_000
            ),
            after
        )
        assertEquals(300_000L, after.watchedResumePositionMs)
    }

    @Test
    fun `finished rules match continue watching`() {
        // 95% of a short video.
        assertTrue(
            DownloadLogic.withWatchedProgress(
                record(), 95_000, 100_000, ended = false
            ).watchedFinished
        )
        // Last 60 seconds of a long film.
        assertTrue(
            DownloadLogic.withWatchedProgress(
                record(), 3_570_000, 3_600_000, ended = false
            ).watchedFinished
        )
        // Halfway is not finished, however long.
        assertFalse(
            DownloadLogic.withWatchedProgress(
                record(), 1_800_000, 3_600_000, ended = false
            ).watchedFinished
        )
        // Ended with unknown duration is finished, position kept.
        val ended = DownloadLogic.withWatchedProgress(
            record(), 123_000, 0, ended = true
        )
        assertTrue(ended.watchedFinished)
        assertEquals(123_000L, ended.watchedPositionMs)
        assertEquals(0L, ended.watchedDurationMs)
    }

    @Test
    fun `ended lands on the duration and clamps overshoot`() {
        val ended = DownloadLogic.withWatchedProgress(
            record(), positionMs = 599_000, durationMs = 600_000,
            ended = true
        )
        assertEquals(600_000L, ended.watchedPositionMs)
        assertTrue(ended.watchedFinished)
        val overshoot = DownloadLogic.withWatchedProgress(
            record(), positionMs = 700_000, durationMs = 600_000,
            ended = false
        )
        assertEquals(600_000L, overshoot.watchedPositionMs)
        val negative = DownloadLogic.withWatchedProgress(
            record(), positionMs = -5, durationMs = 600_000,
            ended = false
        )
        assertEquals(0L, negative.watchedPositionMs)
        assertFalse(negative.watchedFinished)
    }

    @Test
    fun `unknown reported duration never erases a known one`() {
        val known = record(
            watchedPositionMs = 300_000, watchedDurationMs = 600_000
        )
        val after = DownloadLogic.withWatchedProgress(
            known, positionMs = 310_000, durationMs = 0,
            ended = false
        )
        assertEquals(600_000L, after.watchedDurationMs)
        assertEquals(310_000L, after.watchedPositionMs)
        assertFalse(after.watchedFinished)
    }

    @Test
    fun `finished replays from start, replay stop resumes again`() {
        val finished = record(
            watchedPositionMs = 600_000,
            watchedDurationMs = 600_000,
            watchedFinished = true
        )
        // No resume extra: the player starts at 0.
        assertNull(finished.watchedResumePositionMs)
        // Stopping the replay early makes it unfinished again.
        val replayStopped = DownloadLogic.withWatchedProgress(
            finished, positionMs = 60_000, durationMs = 600_000,
            ended = false
        )
        assertFalse(replayStopped.watchedFinished)
        assertEquals(60_000L, replayStopped.watchedResumePositionMs)
        // Never played / back at zero: also from the start.
        assertNull(record().watchedResumePositionMs)
    }

    @Test
    fun `watched state survives the store round trip`() {
        val played = record(
            watchedPositionMs = 300_000,
            watchedDurationMs = 600_000,
            watchedFinished = false
        )
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(played))
        ).single()
        assertEquals(played, restored)
        assertEquals(300_000L, restored.watchedResumePositionMs)
    }

    @Test
    fun `legacy records without watched fields decode unplayed`() {
        val json = """{"version":1,"items":[{
            "id":"old","title":"Old Film",
            "url":"https://cdn.example.com/old.mp4",
            "fileName":"Old Film.mp4","mimeType":"video/mp4",
            "status":"COMPLETED","mediaType":"movie",
            "contentId":7,"catalogueTitle":"Old Film"
        }]}"""
        val restored = DownloadStore.deserialize(json).single()
        assertEquals(0L, restored.watchedPositionMs)
        assertEquals(0L, restored.watchedDurationMs)
        assertFalse(restored.watchedFinished)
        assertNull(restored.watchedResumePositionMs)
    }
}
