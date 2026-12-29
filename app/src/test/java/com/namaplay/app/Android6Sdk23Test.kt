package com.namaplay.app

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import com.namaplay.app.data.repository.truncateNameAtOtherScript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * Round 127 — Android 6 (API 23) support. Robolectric pinned to
 * sdk 23: the main API-23 paths that can run without a device.
 * This is substitute verification, not device verification.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [23], application = Application::class)
class Android6Sdk23Test {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun runsOnSdk23WithAppIdentity() {
        assertEquals(23, Build.VERSION.SDK_INT)
        assertEquals("com.namaplay.app", context.packageName)
    }

    @Test
    fun preQDownloadsDirIsWritableAppDownloads() {
        // API 23 publish path: getExternalFilesDir(DOWNLOADS)/
        // NamaPlay (DownloadManager.publishToAppDownloads).
        val external =
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        assertNotNull(external)
        val dir = File(external, "NamaPlay/Movies")
        assertTrue(dir.mkdirs() || dir.isDirectory)
        val file = File(dir, "probe.mp4")
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(3L, file.length())
        file.delete()
    }

    @Test
    fun notificationWithoutChannelBuildsWithPriority() {
        // No notification channels on API 23: NotificationCompat
        // priority is the honest fallback the app sets.
        val notification = NotificationCompat.Builder(context, "downloads")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("NamaPlay")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        assertNotNull(notification)
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager
        manager.notify(127, notification)
    }

    @Test
    fun scriptRangeChecksWorkWithoutUnicodeScript() {
        // Character.UnicodeScript is API 24+; the range-check
        // replacement must keep the round-96 behaviour.
        assertEquals(
            "برزرک",
            truncateNameAtOtherScript("برزرک ベルセルク")
        )
        assertEquals(
            "ماسک Mirrormask",
            truncateNameAtOtherScript("ماسک Mirrormask")
        )
    }

    @Test
    fun settingsAndPlayerSettingsRoundTrip() {
        val prefs = context.getSharedPreferences(
            "sdk23-probe", Context.MODE_PRIVATE
        )
        prefs.edit().putString("k", "v").commit()
        assertEquals("v", prefs.getString("k", null))
        val file = File(context.filesDir, "video_player_settings.json")
        file.writeText("{}")
        assertTrue(file.exists())
        file.delete()
    }
}
