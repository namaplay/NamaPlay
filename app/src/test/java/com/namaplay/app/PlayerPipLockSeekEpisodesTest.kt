package com.namaplay.app

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.utils.PLAYER_SPEED_DEFAULT
import com.namaplay.app.utils.PLAYER_SPEED_MAX
import com.namaplay.app.utils.PLAYER_SPEED_MIN
import com.namaplay.app.utils.PLAYER_SPEED_PRESETS
import com.namaplay.app.utils.clampPlayerSpeed
import com.namaplay.app.utils.episodeListEntries
import com.namaplay.app.utils.pipButtonEnabled
import com.namaplay.app.utils.sameSeasonEntries
import com.namaplay.app.utils.seekIconSides
import com.namaplay.app.utils.steppedPlayerSpeed
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 113 slice B (player): PiP lock disables the PiP button,
 * quick-seek icons setting + one-tap hide, episodes sheet limited
 * to the same season, speed dialog range/presets/reset, and the
 * panel/episodes removal from the settings tabs (source checks,
 * same style as the round-112 string parity checks).
 */
class PlayerPipLockSeekEpisodesTest {

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    // ---- Speed dialog: original 0.25..4.0 logic (round 115) ----

    @Test
    fun speed_clampsToDialogRangeAndSnapsToStepGrid() {
        assertEquals(PLAYER_SPEED_MIN, clampPlayerSpeed(0.05f), 0.0001f)
        assertEquals(PLAYER_SPEED_MAX, clampPlayerSpeed(9.0f), 0.0001f)
        assertEquals(1.25f, clampPlayerSpeed(1.26f), 0.0001f)
        assertEquals(1.0f, clampPlayerSpeed(1.1f), 0.0001f)
        // Round 115: the original range runs to 4.0x.
        assertEquals(4.0f, PLAYER_SPEED_MAX, 0.0001f)
        assertEquals(3.0f, clampPlayerSpeed(3.0f), 0.0001f)
        assertEquals(
            PLAYER_SPEED_DEFAULT, clampPlayerSpeed(Float.NaN), 0.0001f
        )
    }

    @Test
    fun speed_plusMinusStepsAndStopsAtBounds() {
        assertEquals(1.25f, steppedPlayerSpeed(1.0f, +1), 0.0001f)
        assertEquals(0.75f, steppedPlayerSpeed(1.0f, -1), 0.0001f)
        assertEquals(
            PLAYER_SPEED_MAX, steppedPlayerSpeed(4.0f, +1), 0.0001f
        )
        assertEquals(
            PLAYER_SPEED_MIN, steppedPlayerSpeed(0.25f, -1), 0.0001f
        )
        assertEquals(3.75f, steppedPlayerSpeed(4.0f, -1), 0.0001f)
        assertEquals(2.25f, steppedPlayerSpeed(2.0f, +1), 0.0001f)
    }

    @Test
    fun speed_presetsInsideRangeAndIncludeReset() {
        assertTrue(PLAYER_SPEED_PRESETS.all {
            it in PLAYER_SPEED_MIN..PLAYER_SPEED_MAX
        })
        assertTrue(PLAYER_SPEED_DEFAULT in PLAYER_SPEED_PRESETS)
        assertEquals(
            PLAYER_SPEED_PRESETS.sorted(), PLAYER_SPEED_PRESETS
        )
    }

    // ---- PiP lock: dimmed + disabled, not lock-after-entry ----

    @Test
    fun pipLock_disablesButtonEvenWhenControlsInteractive() {
        assertFalse(pipButtonEnabled(pipLockEnabled = true, true))
        assertTrue(pipButtonEnabled(pipLockEnabled = false, true))
        assertFalse(pipButtonEnabled(pipLockEnabled = false, false))
        assertFalse(pipButtonEnabled(pipLockEnabled = true, false))
    }

    // ---- Quick-seek icons: with the controls (116) ----

    @Test
    fun seekIcons_sidesStayTogether() {
        // Option on + controls up: standing pair.
        assertTrue(
            seekIconSides(null, true, true, true) ==
                setOf(false, true)
        )
        // Round 120: controls up + option on, tapping one
        // never hides the other.
        assertTrue(
            seekIconSides(true, true, true, true) ==
                setOf(false, true)
        )
        // Controls hidden: only the tapped side.
        assertTrue(
            seekIconSides(true, false, true, true) == setOf(true)
        )
        assertTrue(
            seekIconSides(false, false, true, false) ==
                setOf(false)
        )
        // Option off + no double tap: no standing icons.
        assertTrue(seekIconSides(null, true, true, false).isEmpty())
        // Quick seek off: never.
        assertTrue(seekIconSides(true, true, false, true).isEmpty())
    }

    @Test
    fun settings_quickSeekIconsDefaultOnAndSurviveSanitize() {
        assertTrue(VideoPlayerSettings.DEFAULT.quickSeekShowIcons)
        assertFalse(
            VideoPlayerSettings(quickSeekShowIcons = false)
                .sanitized().quickSeekShowIcons
        )
    }

    // ---- Episodes sheet: same season only ----

    private fun seasons(): List<Season> {
        fun episode(id: Int) = Episode(
            id = id, title = "E$id", description = "",
            duration = null, image = "",
            sources = listOf(
                Source(id = id, quality = "720p", type = "mp4",
                    url = "https://example.invalid/$id.mp4")
            )
        )
        return listOf(
            Season(1, "Season 1", listOf(episode(11), episode(12))),
            Season(2, "Season 2", listOf(episode(21), episode(22),
                episode(23))),
            Season(3, "Season 3", listOf(episode(31)))
        )
    }

    @Test
    fun episodesSheet_onlyCurrentSeasonBySeasonId() {
        val entries = episodeListEntries(seasons(), 2, 22, null, null)
        val sheet = sameSeasonEntries(entries, seasonId = 2)
        assertEquals(listOf(21, 22, 23), sheet.map { it.episode.id })
        assertTrue(sheet.all { it.season.id == 2 })
        assertEquals(1, sheet.count { it.isCurrent })
    }

    @Test
    fun episodesSheet_fallsBackToPlayingEntrySeason() {
        val entries = episodeListEntries(seasons(), 3, 31, null, null)
        assertEquals(
            listOf(31),
            sameSeasonEntries(entries, seasonId = null)
                .map { it.episode.id }
        )
    }

    @Test
    fun episodesSheet_noSeasonKnownIsHonestlyEmpty() {
        val entries = episodeListEntries(seasons(), null, null, null, null)
        assertTrue(sameSeasonEntries(entries, seasonId = null).isEmpty())
        assertTrue(sameSeasonEntries(emptyList(), seasonId = 1).isEmpty())
    }

    // ---- Source-level placement checks ----

    @Test
    fun panel_episodesRemovedFromSettingsTabsAndFlushToEdge() {
        val panel = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "PlayerPanel.kt"
        )
        assertFalse(panel.contains("player_episode_list"))
        assertFalse(panel.contains("onEpisodeClick"))
        // Flush: no 12dp outer padding around the panel/sheet.
        assertFalse(panel.contains(".padding(12.dp)\n                .fillMaxHeight()"))
        assertFalse(panel.contains(".padding(12.dp)\n                .fillMaxWidth()"))
        // Quick-seek icons toggle lives in the panel, under quick seek.
        assertTrue(panel.contains("player_quick_seek_icons"))
        // Round 119: the duplicate quick-seek-time stepper is
        // gone; the one seek amount sits above the controls card.
        assertFalse(panel.contains("player_quick_seek_time"))
        assertTrue(
            panel.indexOf("player_seek_amount") <
                panel.indexOf("player_quick_seek_icons")
        )
    }

    @Test
    fun player_episodesSheetIsBottomUpAndSpeedDialogRedesigned() {
        val player = sourceText(
            "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        assertTrue(player.contains("AppModalBottomSheet"))
        assertTrue(player.contains("sameSeasonEntries(episodeEntries"))
        assertTrue(player.contains("PlayerSpeedDialog"))
        assertTrue(player.contains("steps = 14"))
        // Centre episode info row is gone from the bottom bar.
        assertFalse(player.contains("Current episode centred between"))
    }

    @Test
    fun strings_newPlayerStringsExistInFaAndEn() {
        val en = sourceText("app/src/main/res/values/strings.xml")
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        listOf(
            "player_quick_seek_icons",
            "player_quick_seek_icons_desc",
            "player_speed_decrease",
            "player_speed_increase",
            "player_pip_lock_desc"
        ).forEach { name ->
            assertTrue("en missing $name", en.contains("name=\"$name\""))
            assertTrue("fa missing $name", fa.contains("name=\"$name\""))
        }
    }
}
