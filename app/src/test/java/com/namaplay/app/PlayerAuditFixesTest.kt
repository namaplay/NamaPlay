package com.namaplay.app

import android.media.session.PlaybackState
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.utils.PlayerSessionCarryover
import com.namaplay.app.utils.SleepTimerOption
import com.namaplay.app.utils.SubtitleFileSupport
import com.namaplay.app.utils.holdDragSpeed
import com.namaplay.app.utils.longPressHoldBase
import com.namaplay.app.utils.mediaSessionActions
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 119: Claude audit batch — seek discs, panic size,
 * ended replay, subtitle delay, screenshot permission,
 * episode carryover, PiP controls, long-press floor, headset
 * previous, subtitle lock in app settings, live TV seek,
 * one seek amount + old-backup migration, VTT short stamps,
 * uploaded subtitle selection, per-tab panel scroll.
 */
class PlayerAuditFixesTest {

    private fun source(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        throw AssertionError("$relative not found")
    }

    private fun player(): String = source(
        "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
    )

    // ---- seek discs dim/opacity + brighter; play 84/46 (round 129) ----

    @Test
    fun seekDiscs_followControlsOpacityAndAreBrighter() {
        val player = player()
        val section = player.substring(
            player.indexOf("val seekSides"),
            player.indexOf("While locked, only a small lock icon")
        )
        assertTrue(
            section.contains(
                ".alpha(\n                                    " +
                    "videoPlayerSettings.controlsOpacity"
            )
        )
        assertTrue(section.contains("Color.Black.copy(alpha = 0.62f)"))
        assertTrue(section.contains("1.5.dp"))
        assertTrue(section.contains("Color.White.copy(alpha = 0.42f)"))
        assertFalse(section.contains("alpha = 0.45f"))
        assertFalse(section.contains("alpha = 0.16f"))
    }

    @Test
    fun playDisc_84dpIcon46dpAndClearsSeekDiscs() {
        val player = player()
        val play = player.substring(
            player.indexOf("focusRequester(playFocusRequester)"),
            player.indexOf("Footer — slides up")
        )
        assertTrue(play.contains(".size(84.dp)"))
        assertTrue(play.contains("Modifier.size(46.dp)"))
        // Narrowest portrait: seek centre at 22% of 320dp,
        // seek disc half 38dp, play disc half 42dp (round 129:
        // centre disc now larger than the 76dp seek discs).
        val seekInnerEdgeFromCentre = 0.28 * 320 - 38
        assertTrue(seekInnerEdgeFromCentre > 42)
    }

    // ---- panic 42 / X22, locked override removed ----

    @Test
    fun panic_disc42X22TopAndLocked() {
        val player = player()
        val button = player.substring(
            player.indexOf("private fun PanicCloseButton"),
            player.indexOf("fun VideoPlayerScreen")
        )
        assertTrue(button.contains("= 42.dp"))
        assertTrue(button.contains(".size(22.dp)"))
        assertTrue(button.contains(".size(48.dp)"))
        assertFalse(player.contains("discSize = 48.dp"))
        assertFalse(player.contains("discSize = "))
    }

    // ---- ended replay seeks to 0 ----

    @Test
    fun endedReplay_seeksToZeroOnEveryPlayPath() {
        val player = player()
        assertTrue(player.contains("fun playFromEndedIfNeeded()"))
        assertTrue(player.contains("exoPlayer?.seekTo(0L)"))
        assertTrue(player.contains("fun togglePlayPause()"))
        assertTrue(player.contains("onClick = { togglePlayPause() }"))
        assertTrue(
            player.contains(
                "onPlay = { playFromEndedIfNeeded(); isPlaying = true }"
            )
        )
        // Remote/media keys in the activity.
        assertTrue(
            player.split("player.seekTo(0L)").size - 1 >= 2
        )
    }

    // ---- internal subtitle delay does not drop lines ----

    @Test
    fun internalSubtitleDelay_schedulesInsteadOfCancelling() {
        val player = player()
        val section = player.substring(
            player.indexOf("var displayCues"),
            player.indexOf("var sleepOption")
        )
        // Each cue group is scheduled in the screen scope; a
        // newer group cannot cancel an older line's showing.
        assertTrue(section.contains("scope.launch"))
        assertTrue(section.contains("cueScheduleSequence"))
        assertTrue(section.contains("sequence > cueAppliedSequence"))
        assertFalse(
            section.contains(
                "LaunchedEffect(currentCues, subtitleSettings.delayMs"
            )
        )
    }

    // ---- screenshot permission Android <= 9 ----

    @Test
    fun screenshot_writePermissionMaxSdk28AndRuntimeRequest() {
        val manifest = source("app/src/main/AndroidManifest.xml")
        assertTrue(
            manifest.contains(
                "android.permission.WRITE_EXTERNAL_STORAGE"
            )
        )
        assertTrue(manifest.contains("android:maxSdkVersion=\"28\""))
        val player = player()
        assertTrue(
            player.contains(
                "Build.VERSION.SDK_INT <= Build.VERSION_CODES.P"
            )
        )
        assertTrue(
            player.contains(
                "Manifest.permission.WRITE_EXTERNAL_STORAGE"
            )
        )
        assertTrue(player.contains("screenshotPermissionLauncher"))
        assertTrue(player.contains("captureScreenshotNow()"))
    }

    // ---- sleep / speed / aspect persist to next episode ----

    @Test
    fun carryover_sanitizesAndParsesIntentValues() {
        val carry = PlayerSessionCarryover.fromIntentValues(
            sleepOptionName = SleepTimerOption.MIN_30.name,
            sleepDeadlineMs = 123_456L,
            playbackSpeed = 2.5f,
            resizeMode = 2
        )
        assertEquals(SleepTimerOption.MIN_30, carry.sleepOption)
        assertEquals(123_456L, carry.sleepDeadlineMs)
        assertEquals(2.5f, carry.playbackSpeed, 0.0001f)
        assertEquals(2, carry.resizeMode)

        val endOfEpisode = PlayerSessionCarryover.fromIntentValues(
            SleepTimerOption.END_OF_EPISODE.name, 0L, 99f, 7
        )
        assertEquals(
            SleepTimerOption.END_OF_EPISODE, endOfEpisode.sleepOption
        )
        assertEquals(null, endOfEpisode.sleepDeadlineMs)
        assertEquals(4.0f, endOfEpisode.playbackSpeed, 0.0001f)
        assertEquals(0, endOfEpisode.resizeMode)

        val unknown = PlayerSessionCarryover.fromIntentValues(
            "NOPE", 999L, Float.NaN, 1
        )
        assertEquals(SleepTimerOption.OFF, unknown.sleepOption)
        assertEquals(null, unknown.sleepDeadlineMs)
        assertEquals(1.0f, unknown.playbackSpeed, 0.0001f)
    }

    @Test
    fun carryover_wiredThroughEpisodeChangesAndAutoplay() {
        val player = player()
        assertTrue(player.contains("fun currentCarryover()"))
        assertTrue(player.contains("carryover = currentCarryover()"))
        // Autoplay path carries too.
        assertTrue(
            player.split("currentCarryover()").size - 1 >= 3
        )
        assertTrue(
            player.contains(
                "mutableStateOf(carryover.sanitized().sleepOption)"
            )
        )
        assertTrue(
            player.contains(
                "else carryover.sanitized().playbackSpeed"
            )
        )
        assertTrue(
            player.contains(
                "mutableStateOf(carryover.sanitized().resizeMode)"
            )
        )
    }

    // ---- PiP pause/error: no full controls ----

    @Test
    fun pip_pauseAndErrorNeverRaiseFullControls() {
        val player = player()
        assertTrue(player.contains("isInPictureInPictureState"))
        assertTrue(
            player.contains(
                "val controlsInteractive = showControls && " +
                    "!isInPictureInPicture"
            )
        )
        assertTrue(
            player.contains("isLocked || isInPictureInPicture")
        )
        assertTrue(
            player.contains("isRetrying || isInPictureInPicture")
        )
        assertTrue(
            player.contains(
                "showTrackSelectionDialog && !isInPictureInPicture"
            )
        )
        // Entering PiP (onPause) does not raise the controls.
        assertTrue(
            player.contains(
                "Build.VERSION.SDK_INT < Build.VERSION_CODES.N ||\n" +
                    "            !isInPictureInPictureMode) {\n" +
                    "            showControlsState.value = true"
            )
        )
    }

    // ---- long-press never lowers speed ----

    @Test
    fun longPress_neverLowersCurrentSpeed() {
        assertEquals(3.0f, longPressHoldBase(3.0f, 2.0f), 0.0001f)
        assertEquals(2.0f, longPressHoldBase(1.0f, 2.0f), 0.0001f)
        assertEquals(2.0f, longPressHoldBase(2.0f, 2.0f), 0.0001f)
        // Dragging left from the press point stays at the floor.
        assertEquals(
            3.0f, holdDragSpeed(3.0f, 100f, 500f, 1000f), 0.0001f
        )
        // Dragging to the right edge reaches 4x.
        assertEquals(
            4.0f, holdDragSpeed(3.0f, 1000f, 500f, 1000f), 0.0001f
        )
        assertEquals(
            2.0f, holdDragSpeed(2.0f, 500f, 500f, 1000f), 0.0001f
        )
        val player = player()
        assertTrue(player.contains("holdSpeedBase = longPressHoldBase("))
        assertTrue(player.contains("playbackSpeed = holdSpeedBase"))
    }

    // ---- headset previous enabled on the last episode ----

    @Test
    fun headset_previousIndependentOfNext() {
        val lastEpisode = mediaSessionActions(
            hasNext = false, hasPrevious = true
        )
        assertTrue(
            lastEpisode and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L
        )
        assertTrue(
            lastEpisode and PlaybackState.ACTION_SKIP_TO_NEXT == 0L
        )
        val firstEpisode = mediaSessionActions(
            hasNext = true, hasPrevious = false
        )
        assertTrue(
            firstEpisode and PlaybackState.ACTION_SKIP_TO_NEXT != 0L
        )
        assertTrue(
            firstEpisode and PlaybackState.ACTION_SKIP_TO_PREVIOUS == 0L
        )
        val player = player()
        assertTrue(player.contains("hasPrevious = if (isLiveTv) liveChannels.size > 1 else"))
        assertTrue(
            player.contains("previousPlayableEntry(entries)?.let")
        )
    }

    // ---- subtitle lock works in app settings ----

    @Test
    fun subtitleLock_disablesAppSettingsSubtitleControls() {
        val settings = source(
            "app/src/main/java/com/namaplay/app/screens/settings/" +
                "PlayerSettingsScreen.kt"
        )
        assertTrue(
            settings.contains(
                "val subtitleLocked = " +
                    "playerSettings.subtitleControlsLocked"
            )
        )
        assertTrue(settings.contains("if (subtitleLocked) return"))
        // Every subtitle control family is gated.
        assertTrue(
            settings.split("!subtitleLocked").size - 1 >= 12
        )
        assertTrue(settings.contains("enabled = !subtitleLocked"))
    }

    // ---- TV seek amount live ----

    @Test
    fun tvSeekAmount_readLiveOnEverySeekKey() {
        val player = player()
        assertTrue(player.contains("fun liveRemoteSeekTimeSeconds()"))
        assertTrue(
            player.split("liveRemoteSeekTimeSeconds() * 1000L")
                .size - 1 >= 2
        )
    }

    // ---- duplicate seek UI removed, migration kept ----

    @Test
    fun seekAmount_oneStepperInPanelAndAppSettings() {
        val panel = source(
            "app/src/main/java/com/namaplay/app/components/" +
                "PlayerPanel.kt"
        )
        val settings = source(
            "app/src/main/java/com/namaplay/app/screens/settings/" +
                "PlayerSettingsScreen.kt"
        )
        assertFalse(panel.contains("player_quick_seek_time"))
        assertFalse(settings.contains("player_quick_seek_time"))
        // The one remaining stepper writes both stored fields.
        assertTrue(panel.contains("player_seek_amount"))
        assertTrue(panel.contains("quickSeekSeconds ="))
        assertTrue(settings.contains("quickSeekSeconds ="))
        // Quick-seek toggle + icons stay.
        assertTrue(panel.contains("player_quick_seek_icons"))
        assertTrue(settings.contains("player_quick_seek"))
    }

    @Test
    fun seekMigration_oldFiveNeverBecomesTen() {
        // Old file/backup: only the general field, user chose 5.
        val oldGeneral = VideoPlayerSettings(
            seekTimeSeconds = 5
        ).sanitized()
        assertEquals(5, oldGeneral.seekTimeSeconds)
        assertEquals(5, oldGeneral.quickSeekSeconds)
        // Only the quick field explicit: it wins as-is too.
        val oldQuick = VideoPlayerSettings(
            quickSeekSeconds = 5
        ).sanitized()
        assertEquals(5, oldQuick.seekTimeSeconds)
        assertEquals(5, oldQuick.quickSeekSeconds)
        // Neither explicit: the 10s default.
        val fresh = VideoPlayerSettings().sanitized()
        assertEquals(10, fresh.seekTimeSeconds)
        assertEquals(10, fresh.quickSeekSeconds)
        assertEquals(10, VideoPlayerSettings.DEFAULT.seekTimeSeconds)
        // Both explicit and different: larger wins (round 118).
        val both = VideoPlayerSettings(
            seekTimeSeconds = 15, quickSeekSeconds = 5
        ).sanitized()
        assertEquals(15, both.seekTimeSeconds)
        assertEquals(15, both.quickSeekSeconds)
        // Backup import is presence-aware.
        val backup = source(
            "app/src/main/java/com/namaplay/app/utils/BackupUtils.kt"
        )
        assertTrue(backup.contains("importedSeekSeconds"))
        assertTrue(
            backup.contains("\"seekTimeSeconds\" in keys")
        )
        assertTrue(
            backup.contains("\"quickSeekSeconds\" in keys")
        )
    }

    // ---- VTT mm:ss.mmm delay ----

    @Test
    fun vttShortTimestamps_shiftWithDelay() {
        val vtt = """
            WEBVTT

            00:01.500 --> 00:03.000
            Hello

            01:02.250 --> 01:04.000
            World
        """.trimIndent()
        val shifted = SubtitleFileSupport.shiftTimestamps(vtt, 2_000)
        assertTrue(shifted.contains("00:00:03.500 --> 00:00:05.000"))
        assertTrue(shifted.contains("00:01:04.250 --> 00:01:06.000"))
        // Negative delay clamps at zero, never below.
        val earlier = SubtitleFileSupport.shiftTimestamps(vtt, -5_000)
        assertTrue(earlier.contains("00:00:00.000 --> 00:00:00.000"))
        // Full-hour VTT and SRT shapes still shift; dialogue
        // text that merely looks like a time is untouched.
        val srt = "1\n00:00:01,000 --> 00:00:02,500\nAt 00:01.500 sharp"
        val srtShifted = SubtitleFileSupport.shiftTimestamps(srt, 500)
        assertTrue(srtShifted.contains("00:00:01,500 --> 00:00:03,000"))
        assertTrue(srtShifted.contains("At 00:01.500 sharp"))
        val longVtt = "01:00:00.000 --> 01:00:02.000\nLate"
        assertTrue(
            SubtitleFileSupport.shiftTimestamps(longVtt, 1_000)
                .contains("01:00:01.000 --> 01:00:03.000")
        )
    }

    // ---- uploaded subtitle clears internal selection ----

    @Test
    fun uploadedSubtitle_clearsInternalOverride() {
        val player = player()
        assertTrue(
            player.contains(
                ".clearOverridesOfType(C.TRACK_TYPE_TEXT)"
            )
        )
        assertTrue(
            player.contains(
                ".setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)"
            )
        )
    }

    // ---- panel tab scroll separate/reset ----

    @Test
    fun panelTabs_eachTabHasItsOwnScrollState() {
        val panel = source(
            "app/src/main/java/com/namaplay/app/components/" +
                "PlayerPanel.kt"
        )
        assertTrue(panel.contains("tabScrollStates"))
        assertTrue(
            panel.contains(
                "PlayerPanelTab.entries.associateWith"
            )
        )
        assertTrue(
            panel.contains(
                ".verticalScroll(tabScrollStates.getValue(tab))"
            )
        )
        assertFalse(
            panel.contains(
                ".weight(1f, fill = false)\n" +
                    "                    .verticalScroll(" +
                    "rememberScrollState())"
            )
        )
    }
}
