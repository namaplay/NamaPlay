package com.namaplay.app

import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.utils.ExternalDownloadManager
import com.namaplay.app.utils.ExternalDownloadManagers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Slice D — external apps are always shown, like ADM / VLC:
 * Gopeed and AB Download Manager in the download options, and
 * VLC / MX / KM in the Downloads play options. Tapping an absent
 * app toasts app_not_installed naming it; KM Player has no
 * generic ACTION_VIEW fallback to some other player.
 */
class ExternalAppsAlwaysShownTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun downloadManagersAlwaysOffered() {
        assertEquals(
            listOf(
                ExternalDownloadManager.GOPEED,
                ExternalDownloadManager.AB_DOWNLOAD_MANAGER
            ),
            ExternalDownloadManagers.offered()
        )
        val dialog = source(
            "src/main/java/com/namaplay/app/components/" +
                "DownloadOptionsDialog.kt"
        )
        assertTrue(dialog.contains("ExternalDownloadManagers.offered()"))
        assertFalse(dialog.contains("installedDownloadManagers"))
        assertFalse(dialog.contains("only when actually installed"))
        // Absent tap: the same app_not_installed toast ADM uses.
        val utils = source(
            "src/main/java/com/namaplay/app/utils/DownloadUtils.kt"
        )
        val manager = utils.substring(
            utils.indexOf("fun openWithDownloadManager"),
            utils.indexOf("fun openWithVLC")
        )
        assertTrue(manager.contains("R.string.app_not_installed"))
        assertTrue(manager.contains("manager.displayName"))
    }

    @Test
    fun kmHasNoGenericFallbackMxAndVlcToastWhenAbsent() {
        val utils = source(
            "src/main/java/com/namaplay/app/utils/DownloadUtils.kt"
        )
        val km = utils.substring(
            utils.indexOf("fun openWithKMPlayer"),
            utils.indexOf("// ---- Round 13")
        )
        // Every KM intent is package-scoped; no bare ACTION_VIEW
        // that would open whatever player happens to be default.
        assertEquals(
            km.split("intent.setPackage(pkg)").size - 1,
            km.split("Intent(Intent.ACTION_VIEW)").size - 1
        )
        assertTrue(
            km.contains(
                "R.string.app_not_installed, \"KM Player\""
            )
        )
        val mx = utils.substring(
            utils.indexOf("fun openWithMXPlayer"),
            utils.indexOf("fun openWithKMPlayer")
        )
        assertTrue(mx.contains("com.mxtech.videoplayer.ad"))
        assertTrue(mx.contains("com.mxtech.videoplayer.pro"))
        assertTrue(
            mx.contains(
                "R.string.app_not_installed, \"MX Player\""
            )
        )
        val vlc = utils.substring(
            utils.indexOf("fun openWithVLC"),
            utils.indexOf("fun openWithMXPlayer")
        )
        assertTrue(
            vlc.contains(
                "R.string.app_not_installed, \"VLC Player\""
            )
        )
    }

    @Test
    fun downloadsPlayOptionsAlwaysShownWithNamedToast() {
        assertEquals(
            listOf("VLC Player", "MX Player", "KM Player"),
            DownloadManager.ExternalPlayer.entries.map { it.displayName }
        )
        val screen = source(
            "src/main/java/com/namaplay/app/screens/DownloadsScreen.kt"
        )
        assertTrue(
            screen.contains(
                "val externalPlayers = " +
                    "DownloadManager.ExternalPlayer.entries"
            )
        )
        assertFalse(screen.contains("installedExternalPlayers(context)"))
        assertTrue(screen.contains("R.string.app_not_installed"))
        assertTrue(screen.contains("player.displayName"))
    }

    @Test
    fun manifestQueriesCoverEveryExternalApp() {
        val manifest = source("src/main/AndroidManifest.xml")
        for (pkg in listOf(
            // ADM (all variants DownloadUtils tries)
            "com.dv.adm", "com.dv.adm.pay",
            "com.dv.get", "com.dv.adm.old",
            // Gopeed / AB Download Manager
            "com.gopeed.gopeed", "com.abdownloadmanager",
            // VLC / MX / KM
            "org.videolan.vlc",
            "com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro",
            "com.kmplayer", "com.kmplayerpro",
            "com.kmplayer.google", "com.kmplayer.d"
        )) {
            assertTrue(pkg, manifest.contains(
                "<package android:name=\"$pkg\" />"
            ))
        }
    }
}
