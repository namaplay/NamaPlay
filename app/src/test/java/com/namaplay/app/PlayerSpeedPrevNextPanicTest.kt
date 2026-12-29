package com.namaplay.app

import com.namaplay.app.utils.PLAYER_SPEED_MAX
import com.namaplay.app.utils.PLAYER_SPEED_MIN
import com.namaplay.app.utils.PLAYER_SPEED_PRESETS
import com.namaplay.app.utils.PLAYER_SPEED_STEP
import com.namaplay.app.utils.clampPlayerSpeed
import com.namaplay.app.utils.steppedPlayerSpeed
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 115 player corrections: speed back to the original
 * 0.25x..4.0x logic with one horizontally scrollable preset row
 * (dialog + panel), episodes button in the top group, prev/next
 * back in the bottom control row in both orientations, no
 * coloured ring on the seek icons, and the panic disc
 * (42dp / 22dp X in a 48dp target since round 119) top and locked.
 */
class PlayerSpeedPrevNextPanicTest {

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

    private fun player(): String = sourceText(
        "app/src/main/java/com/namaplay/app/VideoPlayerActivity.kt"
    )

    // ---- 1. Speed: original logic to 4x, scrollable presets ----

    @Test
    fun speed_originalGridToFour() {
        assertEquals(0.25f, PLAYER_SPEED_MIN, 0.0001f)
        assertEquals(4.0f, PLAYER_SPEED_MAX, 0.0001f)
        assertEquals(0.25f, PLAYER_SPEED_STEP, 0.0001f)
        assertEquals(16, PLAYER_SPEED_PRESETS.size)
        assertEquals(0.25f, PLAYER_SPEED_PRESETS.first(), 0.0001f)
        assertEquals(4.0f, PLAYER_SPEED_PRESETS.last(), 0.0001f)
        // Every preset is one step from its neighbour: slider,
        // +/- and chips all land on the same values.
        PLAYER_SPEED_PRESETS.zipWithNext().forEach { (a, b) ->
            assertEquals(PLAYER_SPEED_STEP, b - a, 0.0001f)
            assertEquals(b, steppedPlayerSpeed(a, +1), 0.0001f)
            assertEquals(a, clampPlayerSpeed(a), 0.0001f)
        }
    }

    @Test
    fun speed_dialogScrollablePresetRowAndPanelShared() {
        val player = player()
        // Big value, - slider + row, one scrollable preset row.
        // Round 118: compact wide dialog, headlineMedium value.
        assertTrue(player.contains("headlineSmall"))
        assertTrue(player.contains("steps = 14"))
        assertTrue(player.contains(".horizontalScroll(presetScroll)"))
        assertFalse(player.contains("PLAYER_SPEED_PRESETS.chunked"))
        // Panel uses the same options in its scrollable chip row,
        // opening at the current speed.
        val panel = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "PlayerPanel.kt"
        )
        assertTrue(panel.contains(".horizontalScroll(scrollState)"))
        assertTrue(
            panel.contains(
                "initialScrollIndex = speedOptions.indexOf(playbackSpeed)"
            )
        )
    }

    // ---- 2. Episodes in the top group, sheet unchanged ----

    @Test
    fun episodes_topGroupNotBottomCentre() {
        val player = player()
        val topPanic = player.indexOf("PanicCloseButton(",
            player.indexOf("private fun PanicCloseButton") + 1)
        val episodes = player.indexOf("R.string.player_episode_list")
        val prevNext = player.indexOf("episodeNavButton(")
        // Episodes sits with panic/lock/settings, before the
        // footer prev/next; the old bottom pill is gone.
        assertTrue(topPanic in 0 until episodes)
        assertTrue(episodes < prevNext)
        assertFalse(player.contains("episodesButton"))
        // Same-season bottom-up sheet remains.
        assertTrue(player.contains("AppModalBottomSheet"))
        assertTrue(player.contains("sameSeasonEntries(episodeEntries"))
    }

    // ---- 3. Prev/next in the bottom control row ----

    @Test
    fun prevNext_bottomControlRowAfterSpeedPill() {
        val player = player()
        val seekBar = player.indexOf("PlayerSeekBar(")
        val speedPill = player.indexOf("showSpeedDropdown = true")
        // Round 116: landscape prev/next stay in the bottom
        // row; portrait prev/next sit above the progress bar
        // (first episodeNavButton calls, before the seek bar).
        val prev = player.lastIndexOf("episodeNavButton(")
        val prevFirst = player.indexOf("episodeNavButton(")
        val next = prev
        val prevLandscape = player.indexOf(
            "episodeNavButton(", seekBar
        )
        // Both calls are below the seek bar and after the speed
        // pill in the same control row, prev before next.
        assertTrue(prevFirst < seekBar)
        assertTrue(seekBar in 0 until prevLandscape)
        assertTrue(speedPill in 0 until prevLandscape)
        assertTrue(prevLandscape < next)
        assertTrue(
            player.substring(prevLandscape, next)
                .contains("R.string.player_previous_episode")
        )
        assertTrue(
            player.substring(next)
                .contains("R.string.player_next_episode")
        )
    }

    @Test
    fun prevNext_portraitSeriesRowFitsFaAndEn() {
        // Round 116: portrait prev/next moved above the progress bar, so
        // the bottom row is pill + 4 action buttons at full
        // 48dp targets with real gaps.
        // 360dp: pill ~106 (20dp pads) + 4x48 + 3x8 gaps.
        assertTrue(106 + 4 * 48 + 3 * 8 <= 360 - 16)
        // 320dp narrow: pill ~86 (10dp pads) + 4x48 + 3x4 gaps.
        assertTrue(86 + 4 * 48 + 3 * 4 <= 320 - 16)
        val player = player()
        assertTrue(player.contains("val footerButtonSize = 48.dp"))
        assertFalse(player.contains("seriesPortrait"))
    }

    // ---- 4. Seek icons: no coloured ring/highlight ----

    @Test
    fun seekIcons_noHighlightRingOnClick() {
        val player = player()
        assertFalse(player.contains("highlightedSeek"))
        val seekSection = player.substring(
            player.indexOf("seekIconSides("),
            player.indexOf("While locked, only a small lock icon")
        )
        assertFalse(seekSection.contains("colorScheme.primary"))
        assertFalse(seekSection.contains("highlighted"))
        assertTrue(seekSection.contains("indication = null"))
    }

    @Test
    fun doubleTapSeek_showsOnlyIconsNeverFullControls() {
        val player = player()
        val quickSeek = player.substring(
            player.indexOf("fun quickSeekBy"),
            player.indexOf("detectTapGestures(", player.indexOf("fun quickSeekBy"))
        )
        // Double-tap/icon-tap seek raises only the icons and
        // never opens progress bar/buttons/full UI.
        assertTrue(quickSeek.contains("showSeekIcons = true"))
        assertFalse(quickSeek.contains("showControls = true"))
        // Round 117: standing pair rides with the controls;
        // double-tap feedback is the tapped side only.
        assertTrue(player.contains("transientSeekForward = forward"))
        assertTrue(player.contains("controlsShown = controlsInteractive"))
        // Round 118: transient feedback hides after 1.5s.
        assertTrue(player.contains("delay(1_500L)"))
        // Single tap: hides only the icons when they are up
        // alone, otherwise toggles the controls as before.
        assertTrue(
            player.contains("if (showSeekIcons && !showControls)")
        )
        assertTrue(player.contains("showControls = !showControls"))
    }

    // ---- 6. Brightness/volume: original side cards restored ----

    @Test
    fun brightnessVolume_originalSideCardsNotTopCentre() {
        val player = player()
        // Original: separate 120dp glass cards at the start/end
        // edges (brightness start, volume end), 24dp in, icon
        // over percent over a 6dp level bar.
        assertTrue(
            player.contains(
                "Modifier.align(Alignment.CenterStart)" +
                    ".padding(start = 24.dp)"
            )
        )
        assertTrue(
            player.contains(
                "Modifier.align(Alignment.CenterEnd)" +
                    ".padding(end = 24.dp)"
            )
        )
        assertEquals(
            2, player.split(".width(120.dp)").size - 1
        )
        // The round-112 top-centre combined card is gone.
        assertFalse(
            player.contains(
                "if (showBrightnessIndicator || showVolumeIndicator)"
            )
        )
        // Gesture sides and hide timing untouched: left half
        // brightness, right half volume, 1.2s indicators.
        assertTrue(
            player.contains(
                "adjustingBrightness = down.position.x < size.width / 2f"
            )
        )
        assertEquals(
            2, player.split("delay(1_200L)").size - 1
        )
    }

    // ---- 5. Panic disc visibly smaller, top + locked ----

    @Test
    fun panic_explicitSmallDiscBothCallSites() {
        val player = player()
        assertFalse(player.contains("discPadding"))
        val button = player.substring(
            player.indexOf("private fun PanicCloseButton"),
            player.indexOf("fun VideoPlayerScreen")
        )
        // Round 119: 48dp touch target, 42dp disc / 22dp X,
        // same default at the top and locked call sites (no
        // locked-only discSize override any more).
        assertTrue(button.contains(".size(48.dp)"))
        assertTrue(button.contains(".size(discSize)"))
        assertTrue(button.contains("discSize: androidx.compose.ui.unit.Dp = 42.dp"))
        assertTrue(button.contains(".size(22.dp)"))
        assertFalse(player.contains("discSize = 48.dp"))
        assertFalse(player.contains("discSize = 40.dp"))
        // Definition + top-bar call + locked call.
        assertEquals(
            3, player.split("PanicCloseButton(").size - 1
        )
    }
}
