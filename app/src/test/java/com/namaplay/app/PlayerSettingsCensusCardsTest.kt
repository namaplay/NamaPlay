package com.namaplay.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Player settings census: subtitle delay and file encoding are
 * separate titled cards, and the old "Player controls" mega-card
 * is split so every control has its own titled card (quick seek
 * and its icons toggle stay together as the one related pair).
 * Order, Live TV hiding and the underlying writes are unchanged.
 * The VideoPlayerActivity speed / brightness / volume / episodes
 * cards each hold only their own content.
 */
class PlayerSettingsCensusCardsTest {
    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun panel(): String = source(
        "src/main/java/com/namaplay/app/components/PlayerPanel.kt"
    )

    private fun cardsIn(text: String): Int =
        Regex("PanelCard \\{").findAll(text).count()

    @Test
    fun subtitleDelayAndEncodingAreSeparateTitledCards() {
        val panel = panel()
        val subtitle = panel.substring(
            panel.indexOf("private fun SubtitleTab"),
            panel.indexOf("private fun formatDelaySeconds")
        )
        val preset = subtitle.indexOf("R.string.player_subtitle_preset")
        val delayLabel = subtitle.indexOf(
            "PanelSectionLabel(\n        stringResource(R.string.player_subtitle_delay)"
        )
        val encodingLabel = subtitle.indexOf(
            "stringResource(R.string.player_subtitle_encoding),\n        Icons.Default.Subtitles"
        )
        val styling = subtitle.indexOf("R.string.subtitle_settings")
        assertTrue(preset >= 0)
        assertTrue(delayLabel > preset)
        assertTrue(encodingLabel > delayLabel)
        assertTrue(styling > encodingLabel)
        // Preset + delay + encoding: three cards, not two.
        assertEquals(3, cardsIn(subtitle.substring(preset, styling)))

        // The delay card holds the stepper, hint and sync reset —
        // and no encoding chips.
        val delayCard = subtitle.substring(delayLabel, encodingLabel)
        assertEquals(1, cardsIn(delayCard))
        assertTrue(delayCard.contains("R.string.player_subtitle_delay_value"))
        assertTrue(delayCard.contains("R.string.player_subtitle_delay_hint"))
        assertTrue(delayCard.contains("R.string.player_subtitle_sync_reset"))
        assertTrue(delayCard.contains("enabled = !subtitleLocked"))
        assertFalse(delayCard.contains("SubtitleEncoding.entries"))

        // The encoding card holds only the encoding chips; its old
        // in-card title text is replaced by the section label.
        val encodingCard = subtitle.substring(encodingLabel, styling)
        assertEquals(1, cardsIn(encodingCard))
        assertTrue(encodingCard.contains("SubtitleEncoding.entries"))
        assertTrue(encodingCard.contains("enabled = !subtitleLocked"))
        assertFalse(encodingCard.contains("delayMs"))
    }

    @Test
    fun playbackControlsSplitIntoOwnTitledCardsInOriginalOrder() {
        val panel = panel()
        val playback = panel.substring(
            panel.indexOf("private fun PlaybackTab"),
            panel.indexOf("private fun formatPanelTime")
        )
        // The mega-card's shared title is gone from the panel (the
        // string stays for the app Settings mirror).
        assertFalse(playback.contains("R.string.player_controls_section"))

        val quick = playback.indexOf("R.string.player_quick_seek),")
        val opacity = playback.indexOf("R.string.player_controls_opacity),")
        val longPress = playback.indexOf("R.string.player_long_press_speed),")
        val rise = playback.indexOf("R.string.player_subtitle_rise),")
        val pip = playback.indexOf("R.string.player_pip_lock),")
        val buffer = playback.indexOf("R.string.player_buffer_preset")
        assertTrue(quick >= 0)
        assertTrue(opacity > quick)
        assertTrue(longPress > opacity)
        assertTrue(rise > longPress)
        assertTrue(pip > rise)
        assertTrue(buffer > pip)
        // Five controls, five cards.
        assertEquals(5, cardsIn(playback.substring(quick, buffer)))

        // Quick seek and its icons toggle share the one card.
        val quickCard = playback.substring(quick, opacity)
        assertEquals(1, cardsIn(quickCard))
        assertTrue(quickCard.contains("label = stringResource(R.string.player_quick_seek)"))
        assertTrue(quickCard.contains("R.string.player_quick_seek_icons"))
        assertTrue(quickCard.contains("enabled = videoPlayerSettings.quickSeekEnabled"))

        // Each remaining card holds only its own control.
        val opacityCard = playback.substring(opacity, longPress)
        assertEquals(1, cardsIn(opacityCard))
        assertTrue(opacityCard.contains("controlsOpacity"))
        assertFalse(opacityCard.contains("longPressSpeed"))
        val longPressCard = playback.substring(longPress, rise)
        assertEquals(1, cardsIn(longPressCard))
        assertTrue(longPressCard.contains("longPressSpeed"))
        assertFalse(longPressCard.contains("subtitleRiseWithControls"))
        val riseCard = playback.substring(rise, pip)
        assertEquals(1, cardsIn(riseCard))
        assertTrue(riseCard.contains("subtitleRiseWithControls"))
        assertFalse(riseCard.contains("pipLockEnabled"))
        val pipCard = playback.substring(pip, buffer)
        assertEquals(1, cardsIn(pipCard))
        assertTrue(pipCard.contains("pipLockEnabled"))
    }

    @Test
    fun playbackControlsLiveTvHidingUnchanged() {
        val panel = panel()
        val playback = panel.substring(
            panel.indexOf("private fun PlaybackTab"),
            panel.indexOf("private fun formatPanelTime")
        )
        val controls = playback.substring(
            playback.indexOf("// Player controls (round 112"),
            playback.indexOf("R.string.player_buffer_preset")
        )
        // Exactly two Live TV gates in the split region: one around
        // quick seek + icons, one around long-press + rise.
        // Opacity sits between them and PiP lock after both, so
        // both stay visible on Live TV as before.
        assertEquals(
            2,
            Regex("if \\(!isLiveTv\\) \\{").findAll(controls).count()
        )
        val firstGate = controls.indexOf("if (!isLiveTv) {")
        val quick = controls.indexOf("R.string.player_quick_seek),")
        val opacity = controls.indexOf("R.string.player_controls_opacity),")
        val secondGate = controls.indexOf("if (!isLiveTv) {", firstGate + 1)
        val longPress = controls.indexOf("R.string.player_long_press_speed),")
        val rise = controls.indexOf("R.string.player_subtitle_rise),")
        val pip = controls.indexOf("R.string.player_pip_lock),")
        assertTrue(quick > firstGate)
        assertTrue(opacity > quick)
        assertTrue(secondGate > opacity)
        assertTrue(longPress > secondGate)
        assertTrue(rise > longPress)
        assertTrue(pip > rise)
    }

    @Test
    fun activityCardsHoldOnlyTheirOwnContent() {
        val player = source(
            "src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
        )
        val speed = player.substring(
            player.indexOf("private fun PlayerSpeedDialog"),
            player.indexOf("private fun EpisodesBottomSheet")
        )
        assertTrue(speed.contains("R.string.playback_speed"))
        assertFalse(speed.contains("brightnessLevel"))
        assertFalse(speed.contains("volumeLevel"))
        assertFalse(speed.contains("EpisodeListEntry"))

        val brightness = player.substring(
            player.indexOf("\n        if (showBrightnessIndicator) {"),
            player.indexOf("\n        if (showVolumeIndicator) {")
        )
        assertTrue(brightness.contains("brightnessLevel"))
        assertFalse(brightness.contains("volumeLevel"))
        assertFalse(brightness.contains("playbackSpeed"))

        val volume = player.substring(
            player.indexOf("\n        if (showVolumeIndicator) {"),
            player.indexOf("\n        if (isHoldingForSpeed) {")
        )
        assertTrue(volume.contains("volumeLevel"))
        assertFalse(volume.contains("brightnessLevel"))
        assertFalse(volume.contains("playbackSpeed"))

        val episodes = player.substring(
            player.indexOf("private fun EpisodesBottomSheet")
        )
        assertTrue(episodes.contains("R.string.player_episode_list"))
        assertFalse(episodes.contains("brightnessLevel"))
        assertFalse(episodes.contains("volumeLevel"))
        assertFalse(episodes.contains("clampPlayerSpeed"))
    }

    @Test
    fun cardTitlesExistInEnglishAndPersian() {
        val en = source("src/main/res/values/strings.xml")
        val fa = source("src/main/res/values-fa/strings.xml")
        val keys = listOf(
            "player_subtitle_delay", "player_subtitle_encoding",
            "player_quick_seek", "player_quick_seek_icons",
            "player_controls_opacity", "player_long_press_speed",
            "player_subtitle_rise", "player_pip_lock"
        )
        for (key in keys) {
            assertTrue("en $key", en.contains("name=\"$key\""))
            assertTrue("fa $key", fa.contains("name=\"$key\""))
        }
    }
}
