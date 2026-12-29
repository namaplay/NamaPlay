package com.namaplay.app.downloads

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 103 (Worker C) — download notifications were invisible
 * during and after a download despite the in-app toggle being
 * on: the progress notification sat on the round-100 channel
 * at IMPORTANCE_LOW (Samsung's collapsed silent section, no
 * status-bar icon; a channel's importance cannot be raised
 * after creation), and the finished alert was only
 * IMPORTANCE_DEFAULT (no heads-up). These tests pin the
 * toggle → channel mapping and the importances that make both
 * visible, while toggle-off keeps only Android's forced
 * minimal ongoing notification.
 */
class DownloadsNotificationVisibilityTest {

    @Test
    fun `toggle on means visible progress, off means minimal`() {
        assertEquals(
            DownloadNotificationChannelKind.PROGRESS_VISIBLE,
            downloadProgressChannelKind(notificationsEnabledInApp = true)
        )
        assertEquals(
            DownloadNotificationChannelKind.PROGRESS_MINIMAL,
            downloadProgressChannelKind(notificationsEnabledInApp = false)
        )
    }

    @Test
    fun `visible progress is default importance, never low`() {
        // LOW was the root cause: silent-section filing on
        // Samsung. DEFAULT on a soundless channel is
        // visible-but-silent.
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            downloadChannelImportance(
                DownloadNotificationChannelKind.PROGRESS_VISIBLE
            )
        )
        assertTrue(
            downloadChannelImportance(
                DownloadNotificationChannelKind.PROGRESS_VISIBLE
            ) > NotificationManager.IMPORTANCE_LOW
        )
    }

    @Test
    fun `finished alert is high importance so it heads up`() {
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            downloadChannelImportance(
                DownloadNotificationChannelKind.FINISHED_ALERT
            )
        )
    }

    @Test
    fun `minimal toggle-off notification stays low`() {
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            downloadChannelImportance(
                DownloadNotificationChannelKind.PROGRESS_MINIMAL
            )
        )
    }

    @Test
    fun `fresh channel ids escape the stuck low channel`() {
        // The round-100 "downloads" channel already exists on
        // phones at LOW and can never be raised; visible
        // progress and the finished alert must not reuse the
        // legacy ids. "downloads" remains only as the minimal
        // toggle-off channel.
        assertNotEquals("downloads", DownloadNotifications.PROGRESS_CHANNEL_ID)
        assertNotEquals(
            "downloads_finished",
            DownloadNotifications.FINISHED_CHANNEL_ID
        )
        assertEquals("downloads", DownloadNotifications.MINIMAL_CHANNEL_ID)
        assertNotEquals(
            DownloadNotifications.PROGRESS_CHANNEL_ID,
            DownloadNotifications.FINISHED_CHANNEL_ID
        )
    }

    @Test
    fun `finished id is stable per download and never progress`() {
        val id = "550e8400-e29b-41d4-a716-446655440000"
        assertEquals(
            downloadFinishedNotificationId(id),
            downloadFinishedNotificationId(id)
        )
        assertNotEquals(
            DownloadNotifications.PROGRESS_NOTIFICATION_ID,
            downloadFinishedNotificationId(id)
        )
        assertTrue(
            downloadFinishedNotificationId(id) >=
                DownloadNotifications.FINISHED_ID_BASE
        )
        assertTrue(
            downloadFinishedNotificationId(id) <
                DownloadNotifications.FINISHED_ID_BASE + 0x10000
        )
    }
}
