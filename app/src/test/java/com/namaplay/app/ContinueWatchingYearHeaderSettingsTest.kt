package com.namaplay.app

import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.utils.HeaderOrderLogic
import com.namaplay.app.utils.SettingsSearchIndex
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Final v1.0.5 fixes: Continue Watching year beside country,
 * frameless header with the logo beside the app name, and the
 * quick-seek icons toggle mirrored into app Settings + search.
 */
class ContinueWatchingYearHeaderSettingsTest {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        throw AssertionError("$relative not found")
    }

    @Test
    fun playbackRecordYearDefaultsAndRoundTrips() {
        val json = Json { ignoreUnknownKeys = true }
        // Old stored record without a year decodes as 0.
        val old = json.decodeFromString<PlaybackRecord>(
            """{"type":"movie","contentId":1,"title":"M","image":"",
               "url":"https://example.invalid/m","quality":"720",
               "sourceType":null}""".replace("\n", "")
        )
        assertEquals(0, old.year)
        val withYear = old.copy(year = 2025)
        val restored = json.decodeFromString<PlaybackRecord>(
            json.encodeToString(PlaybackRecord.serializer(), withYear)
        )
        assertEquals(2025, restored.year)
    }

    @Test
    fun yearCapturedAtLaunchAndShownBesideCountry() {
        val player = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt")
        assertTrue(player.contains("EXTRA_YEAR"))
        assertTrue(player.contains("year = entry.year"))
        val movie = sourceText(
            "app/src/main/java/com/namaplay/app/screens/SingleMovieScreen.kt")
        assertTrue(movie.contains("year = loadedMovie.year"))
        val series = sourceText(
            "app/src/main/java/com/namaplay/app/screens/SingleSeriesScreen.kt")
        assertTrue(series.contains("year = series!!.year"))
        val card = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "ContinueWatchingCard.kt")
        assertTrue(card.contains("formatYear(entry.year, language)"))
        assertTrue(card.contains("CardCountryLabel("))
    }

    @Test
    fun headerFramelessLogoBesideTitle() {
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            HeaderOrderLogic.DEFAULT_ORDER
        )
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, 8f, 364f)
        assertEquals(0f, starts.getValue("logo"), 0.01f)
        assertEquals(56f, starts.getValue("title"), 0.01f)
        assertEquals(364f - 88f, starts.getValue("language"), 0.01f)
        assertEquals(364f - 40f, starts.getValue("theme"), 0.01f)
        val header = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "MainSectionHeader.kt")
        assertTrue(header.contains("Color.Transparent"))
        assertTrue(!header.contains(".glassChrome("))
        assertTrue(!header.contains(".neonGlow("))
        // Drag reorder, language and theme stay wired.
        assertTrue(header.contains("detectDragGesturesAfterLongPress"))
        assertTrue(header.contains("LanguageIconButton("))
        assertTrue(header.contains("ThemeModeIconButton("))
    }

    @Test
    fun glassSelectedChipsDistinctFromUnselected() {
        val glass = sourceText(
            "app/src/main/java/com/namaplay/app/ui/theme/GlassSurfaces.kt")
        // Selected fill is the near-solid accent, label flips
        // to onPrimary, border full primary — never the same
        // fill as unselected again.
        assertTrue(glass.contains(
            "selectedContainerColor = glassSelectedControlColor()"))
        assertTrue(glass.contains(
            "selectedLabelColor = MaterialTheme.colorScheme.onPrimary"))
        assertTrue(glass.contains("alpha = 0.92f"))
        val tab = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "LibraryTabButton.kt")
        assertTrue(tab.contains("glassSelectedControlColor()"))
        val live = sourceText(
            "app/src/main/java/com/namaplay/app/screens/LiveTvScreen.kt")
        assertTrue(live.contains("glassSelectedControlColor()"))
    }

    @Test
    fun resumeToggleDefaultOnSyncedAndGatesStart() {
        assertTrue(
            com.namaplay.app.data.model.VideoPlayerSettings.DEFAULT
                .resumeFromLastPosition
        )
        val player = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt")
        assertTrue(player.contains("if (!resumeEnabled) null"))
        val panel = sourceText(
            "app/src/main/java/com/namaplay/app/components/PlayerPanel.kt")
        assertTrue(panel.contains("resumeFromLastPosition = checked"))
        val settings = sourceText(
            "app/src/main/java/com/namaplay/app/screens/settings/" +
                "PlayerSettingsScreen.kt")
        assertTrue(settings.contains("player-resume-last-position"))
        val backup = sourceText(
            "app/src/main/java/com/namaplay/app/utils/BackupUtils.kt")
        assertTrue(backup.contains("\"resumeFromLastPosition\" in keys"))
        assertTrue(
            com.namaplay.app.utils.SettingsSearchIndex.ENTRIES
                .any { it.id == "resume-last-position" }
        )
    }

    @Test
    fun quickSeekIconsInAppSettingsAndSearch() {
        val settings = sourceText(
            "app/src/main/java/com/namaplay/app/screens/settings/" +
                "PlayerSettingsScreen.kt")
        assertTrue(settings.contains("R.string.player_quick_seek_icons"))
        assertTrue(settings.contains("quickSeekShowIcons = " +
            "!playerSettings.quickSeekShowIcons"))
        assertTrue(
            SettingsSearchIndex.ENTRIES.any { it.id == "quick-seek-icons" }
        )
    }
}
