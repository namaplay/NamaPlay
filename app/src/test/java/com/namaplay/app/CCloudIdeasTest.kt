package com.namaplay.app

import com.namaplay.app.data.model.FontType
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.ui.theme.mappedFontWeights
import com.namaplay.app.utils.ExternalDownloadManager
import com.namaplay.app.utils.ExternalDownloadManagers
import com.namaplay.app.utils.QUALITY_CAP_OPTIONS
import com.namaplay.app.utils.clampAudioDelayMs
import com.namaplay.app.utils.formatAudioDelaySeconds
import com.namaplay.app.utils.qualityCapMaxHeight
import com.namaplay.app.utils.repeatModeFor
import com.namaplay.app.utils.sortDecodersSoftwareFirst
import com.namaplay.app.utils.stepAudioDelayMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 127 — ideas adopted from the CCloud-Android review:
 * adaptive quality cap, Gopeed/AB Download Manager, release
 * checksum + certificate pin, audio delay, decoder preference,
 * repeat-one, Media3 1.5.1, and removal of the unused Light /
 * extreme Vazirmatn font weights. Item 4 (direct link/file play)
 * was deleted by Jason and must stay out.
 */
class CCloudIdeasTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    // ---- Item 1: adaptive quality cap ----

    @Test
    fun qualityCapOptionsAndMapping() {
        assertEquals(listOf(0, 480, 720, 1080, 2160), QUALITY_CAP_OPTIONS)
        assertNull(qualityCapMaxHeight(0))
        assertEquals(480, qualityCapMaxHeight(480))
        assertEquals(720, qualityCapMaxHeight(720))
        assertEquals(1080, qualityCapMaxHeight(1080))
        assertEquals(2160, qualityCapMaxHeight(2160))
        // Anything else is not a real cap.
        assertNull(qualityCapMaxHeight(999))
        assertNull(qualityCapMaxHeight(-720))
    }

    @Test
    fun qualityCapDefaultsToAutoAndSanitizes() {
        assertEquals(0, VideoPlayerSettings.DEFAULT.adaptiveQualityCapHeight)
        assertEquals(
            720,
            VideoPlayerSettings(adaptiveQualityCapHeight = 720)
                .sanitized().adaptiveQualityCapHeight
        )
        assertEquals(
            0,
            VideoPlayerSettings(adaptiveQualityCapHeight = 999)
                .sanitized().adaptiveQualityCapHeight
        )
    }

    // ---- Item 2: Gopeed / AB Download Manager ----

    @Test
    fun externalManagersAlwaysOfferedLikeAdm() {
        // Always shown beside ADM; absence is reported on tap
        // (app_not_installed), never by hiding the row.
        assertEquals(
            listOf(
                ExternalDownloadManager.GOPEED,
                ExternalDownloadManager.AB_DOWNLOAD_MANAGER
            ),
            ExternalDownloadManagers.offered()
        )
        assertNull(
            ExternalDownloadManagers.installedPackage(
                ExternalDownloadManager.GOPEED
            ) { false }
        )
        assertEquals(
            "com.gopeed.gopeed",
            ExternalDownloadManagers.installedPackage(
                ExternalDownloadManager.GOPEED
            ) { it == "com.gopeed.gopeed" }
        )
    }

    @Test
    fun externalManagerIntentSpecs() {
        val gopeed = ExternalDownloadManagers.intentSpec(
            ExternalDownloadManager.GOPEED,
            "com.gopeed.gopeed",
            "https://example.com/movie.mkv"
        )!!
        assertEquals(ExternalDownloadManagers.ACTION_VIEW, gopeed.action)
        assertEquals("com.gopeed.gopeed", gopeed.packageName)
        assertEquals("https://example.com/movie.mkv", gopeed.dataUri)
        assertNull(gopeed.extraText)

        val ab = ExternalDownloadManagers.intentSpec(
            ExternalDownloadManager.AB_DOWNLOAD_MANAGER,
            "com.abdownloadmanager",
            "https://example.com/movie.mkv"
        )!!
        assertEquals(ExternalDownloadManagers.ACTION_SEND, ab.action)
        assertEquals("text/plain", ab.mimeType)
        assertEquals("https://example.com/movie.mkv", ab.extraText)
        assertNull(ab.dataUri)
    }

    @Test
    fun externalManagerRejectsNonWebUrls() {
        for (url in listOf(
            "file:///sdcard/movie.mkv",
            "intent://movie",
            "ftp://example.com/movie.mkv",
            "movie.mkv",
            ""
        )) {
            assertNull(
                url,
                ExternalDownloadManagers.intentSpec(
                    ExternalDownloadManager.GOPEED, "com.gopeed.gopeed", url
                )
            )
        }
    }

    // ---- Item 5: audio delay ----

    @Test
    fun audioDelayRangeStepAndFormat() {
        assertEquals(0, VideoPlayerSettings.DEFAULT.audioDelayMs)
        assertEquals(-10_000, clampAudioDelayMs(-99_999))
        assertEquals(10_000, clampAudioDelayMs(99_999))
        assertEquals(250, stepAudioDelayMs(0, 1))
        assertEquals(-250, stepAudioDelayMs(0, -1))
        assertEquals(10_000, stepAudioDelayMs(9_900, 5))
        assertEquals(-10_000, stepAudioDelayMs(-9_900, -5))
        assertEquals("0", formatAudioDelaySeconds(0))
        assertEquals("+0.25", formatAudioDelaySeconds(250))
        assertEquals("-1.5", formatAudioDelaySeconds(-1_500))
        assertEquals(
            10_000,
            VideoPlayerSettings(audioDelayMs = 50_000)
                .sanitized().audioDelayMs
        )
    }

    @Test
    fun audioDelayShiftsVideoRendererForwardForLaterSound() {
        // Positive delay = sound heard later = video frames shown
        // earlier = positionUs PLUS the delay on the video renderer
        // only (audio/text untouched). Sign reviewed with
        // gemini-helium and verified against the renderer contract.
        val activity = source(
            "src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(
            activity.contains(
                "positionUs +\n                                        audioDelayMsHolder.get() * 1000L"
            )
        )
        assertTrue(activity.contains("C.TRACK_TYPE_VIDEO"))
    }

    // ---- Item 6: decoder preference ----

    @Test
    fun softwareDecodersSortFirstStably() {
        val decoders = listOf(
            "hw-a" to false, "sw-a" to true,
            "hw-b" to false, "sw-b" to true
        )
        assertEquals(
            listOf("sw-a", "sw-b", "hw-a", "hw-b"),
            sortDecodersSoftwareFirst(decoders) { it.second }
                .map { it.first }
        )
        assertFalse(VideoPlayerSettings.DEFAULT.preferSoftwareDecoder)
    }

    // ---- Item 7: repeat one ----

    @Test
    fun repeatModeMappingAndDefault() {
        assertEquals(1, repeatModeFor(true)) // Player.REPEAT_MODE_ONE
        assertEquals(0, repeatModeFor(false)) // Player.REPEAT_MODE_OFF
        assertFalse(VideoPlayerSettings.DEFAULT.repeatOneEnabled)
    }

    // ---- Item 9: fonts ----

    @Test
    fun weight300FallsBackToRegularAfterLightRemoval() {
        val vazir = mappedFontWeights(
            FontType.VAZIRMATN,
            setOf(
                "vazirmatn_regular", "vazirmatn_medium",
                "vazirmatn_semibold", "vazirmatn_bold"
            )
        )
        assertEquals("vazirmatn_regular", vazir[300])
        assertEquals("vazirmatn_regular", vazir[400])
        assertEquals("vazirmatn_bold", vazir[700])
        val shabnam = mappedFontWeights(
            FontType.SHABNAM,
            setOf("shabnam_regular", "shabnam_medium", "shabnam_bold")
        )
        assertEquals("shabnam_regular", shabnam[300])
        val sahel = mappedFontWeights(
            FontType.SAHEL,
            setOf("sahel_regular", "sahel_semibold", "sahel_bold")
        )
        assertEquals("sahel_regular", sahel[300])
    }

    @Test
    fun removedFontFilesAndReferencesAreGone() {
        val fontDir = listOf(
            File("src/main/res/font"), File("app/src/main/res/font")
        ).first { it.isDirectory }
        for (name in listOf(
            "vazirmatn_light.ttf", "shabnam_light.ttf",
            "sahel_light.ttf", "vazirmatn_thin.ttf",
            "vazirmatn_extralight.ttf", "vazirmatn_extrabold.ttf",
            "vazirmatn_black.ttf"
        )) {
            assertFalse(name, File(fontDir, name).exists())
        }
        val catalog = source(
            "src/main/java/com/namaplay/app/ui/theme/FontCatalog.kt"
        )
        val manager = source(
            "src/main/java/com/namaplay/app/ui/theme/FontManager.kt"
        )
        for (name in listOf(
            "vazirmatn_light", "shabnam_light", "sahel_light"
        )) {
            assertFalse(name, catalog.contains(name))
            assertFalse(name, manager.contains(name))
        }
    }

    // ---- Items 3 + 8: workflow and Media3 (source census) ----

    @Test
    fun releaseWorkflowVerifiesCertificateAndAttachesChecksum() {
        val workflow = source("../.github/workflows/build-release.yml")
        assertTrue(workflow.contains("apksigner"))
        assertTrue(
            workflow.contains(
                "150e22960da05324e08768fe38d268b73d612588bd" +
                    "367202be52eb20a1c15e83"
            )
        )
        assertTrue(workflow.contains("sha256sum"))
        assertTrue(
            workflow.contains(
                "release/NamaPlay-\${{ env.TAG_NAME }}" +
                    "-universal.apk.sha256"
            )
        )
    }

    @Test
    fun media3Is151AndVersionIs105() {
        val gradle = source("app/build.gradle.kts")
        assertEquals(
            4,
            Regex("androidx\\.media3:[a-z0-9-]+:1\\.5\\.1")
                .findAll(gradle).count()
        )
        assertFalse(gradle.contains(":1.4.1"))
        assertTrue(gradle.contains("fallbackVersionName = \"1.0.5\"") || gradle.contains("val fallbackVersionName = \"1.0.5\""))
    }

    // ---- Panel census: new controls in their own cards ----

    @Test
    fun newPanelControlsHaveOwnTitledCards() {
        val panel = source(
            "src/main/java/com/namaplay/app/components/PlayerPanel.kt"
        )
        for (label in listOf(
            "R.string.player_quality_cap",
            "R.string.player_audio_delay",
            "R.string.player_repeat_one"
        )) {
            assertTrue(label, panel.contains(label))
        }
        // Repeat sits after autoplay, inside the non-Live block.
        val playback = panel.substring(
            panel.indexOf("private fun PlaybackTab")
        )
        assertTrue(
            playback.indexOf("R.string.player_repeat_one") >
                playback.indexOf("autoplayNextEpisode")
        )
    }

    // ---- Mid-round additions: carousel, home titles, downloads ----

    @Test
    fun carouselEightPerTypeAndHomeTitles() {
        val slide = source(
            "src/main/java/com/namaplay/app/data/model/HomeSlide.kt"
        )
        assertTrue(slide.contains("perType: Int = 8"))
        val repo = source(
            "src/main/java/com/namaplay/app/data/repository/" +
                "HomeBannerRepository.kt"
        )
        assertTrue(repo.contains("minItems = 8"))
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        assertTrue(fa.contains(
            "<string name=\"popular_movies\">فیلم‌های تازه</string>"))
        assertTrue(fa.contains(
            "<string name=\"popular_series\">سریال‌های تازه</string>"))
        assertTrue(en.contains(
            "<string name=\"popular_movies\">Fresh Movies</string>"))
        assertTrue(en.contains(
            "<string name=\"popular_series\">Fresh Series</string>"))
        assertFalse(fa.contains("جدیدترین فیلم‌ها"))
    }

    @Test
    fun downloadsBulkLabelsExact() {
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        for (label in listOf(
            "مکث همه", "ادامهٔ همه", "وضعیت بارگیری", "همه",
            "در حال بارگیری", "متوقف‌شده", "در صف", "تکمیل‌شده",
            "شکست‌خورده"
        )) {
            assertTrue(label, fa.contains(">$label</string>"))
        }
        for (label in listOf(
            "Pause all", "Resume all", "Download status", "All",
            "Downloading", "Paused", "Queued", "Completed", "Failed"
        )) {
            assertTrue(label, en.contains(">$label</string>"))
        }
        val screen = source(
            "src/main/java/com/namaplay/app/screens/DownloadsScreen.kt"
        )
        // Controls sit under the search toolbar in the header.
        assertTrue(
            screen.indexOf("DownloadsBulkControls(") >
                screen.indexOf("DownloadsToolbar(")
        )
    }
}
