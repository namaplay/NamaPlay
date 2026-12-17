package com.namaplay.app.data.model

import com.namaplay.app.components.fractionToBias
import com.namaplay.app.utils.BackupUtils
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 76, item 11 — subtitle outline thickness 0–8: the stroke
 * mapping the player overlay and previews share, and persistence /
 * backup round-trips of the value.
 *
 * Settings are built with every field explicit: the defaults call
 * android.graphics.Color.argb, which throws under the stub android.jar
 * unit tests run against (see BackupRoundTripRound54Test).
 */
class SubtitleOutlineRound76Test {

    private fun settings(thickness: Float) = SubtitleSettings(
        textColor = -256, // yellow
        borderColor = 0x80000000.toInt(),
        textSize = 17f,
        outlineColor = -16777216, // black
        textOpacity = 1f,
        backgroundOpacity = 0.5f,
        outlineOpacity = 1f,
        verticalOffsetDp = 0,
        outlineThicknessDp = thickness,
        subtitleFontType = FontType.DEFAULT,
        subtitleEnglishFontType = EnglishFontType.DEFAULT
    )

    // ---- Mapping: thickness dp -> stroke px ----

    @Test
    fun strokeWidthIsExactThicknessTimesDensity() {
        assertEquals(0f, settings(0f).outlineStrokeWidthPx(2.625f), 0f)
        assertEquals(2f * 2.625f, settings(2f).outlineStrokeWidthPx(2.625f), 0f)
        assertEquals(8f * 2.625f, settings(8f).outlineStrokeWidthPx(2.625f), 0f)
        assertEquals(5f, settings(5f).outlineStrokeWidthPx(1f), 0f)
    }

    @Test
    fun everyStepFrom0To8IsVisiblyDifferent() {
        val widths = (0..8).map { settings(it.toFloat()).outlineStrokeWidthPx(2.625f) }
        assertEquals(widths.sorted(), widths)
        assertEquals(9, widths.toSet().size)
    }

    @Test
    fun defaultThicknessIsTheOldFixedLook() {
        assertEquals(2f, SubtitleSettings.OUTLINE_THICKNESS_DEFAULT_DP, 0f)
        assertEquals(0f, SubtitleSettings.OUTLINE_THICKNESS_MIN_DP, 0f)
        assertEquals(8f, SubtitleSettings.OUTLINE_THICKNESS_MAX_DP, 0f)
    }

    @Test
    fun outOfRangeThicknessIsClamped() {
        assertEquals(0f, settings(-3f).clampedOutlineThicknessDp, 0f)
        assertEquals(8f, settings(12f).clampedOutlineThicknessDp, 0f)
        assertEquals(0f, settings(-3f).outlineStrokeWidthPx(3f), 0f)
        assertEquals(24f, settings(12f).outlineStrokeWidthPx(3f), 0f)
        // Non-finite stored values fall back to the default look.
        assertEquals(2f, settings(Float.NaN).clampedOutlineThicknessDp, 0f)
        assertEquals(2f, settings(Float.POSITIVE_INFINITY).clampedOutlineThicknessDp, 0f)
        // withClampedOutlineThickness only copies when needed.
        assertEquals(8f, settings(12f).withClampedOutlineThickness().outlineThicknessDp, 0f)
        val inRange = settings(5f)
        assertTrue(inRange.withClampedOutlineThickness() === inRange)
    }

    // ---- Persistence: subtitle_settings.json shape ----

    @Test
    fun thicknessSurvivesJsonRoundTrip() {
        val json = Json { ignoreUnknownKeys = true }
        for (thickness in listOf(0f, 2f, 5f, 8f)) {
            val encoded = json.encodeToString(settings(thickness))
            // encodeDefaults is off (as in StorageUtils.savedJson), so
            // the default 2 is omitted and restored on decode.
            if (thickness != 2f) {
                assertTrue(encoded.contains("\"outlineThicknessDp\":$thickness"))
            }
            assertEquals(settings(thickness), json.decodeFromString<SubtitleSettings>(encoded))
        }
    }

    @Test
    fun oldSettingsFileWithoutThicknessDefaultsTo2() {
        // Every field except outlineThicknessDp, as a pre-thickness
        // subtitle_settings.json would look.
        val old = """
            {"textColor":-256,"borderColor":-2147483648,"textSize":17.0,
             "outlineColor":-16777216,"textOpacity":1.0,"backgroundOpacity":0.5,
             "outlineOpacity":1.0,"verticalOffsetDp":0,
             "subtitleFontType":"DEFAULT","subtitleEnglishFontType":"DEFAULT"}
        """.trimIndent()
        val decoded = Json { ignoreUnknownKeys = true }
            .decodeFromString<SubtitleSettings>(old)
        assertEquals(2f, decoded.outlineThicknessDp, 0f)
    }

    // ---- Backup: whole SubtitleSettings rides in BackupData ----

    @Test
    fun thicknessSurvivesBackupRoundTrip() {
        val data = BackupUtils.BackupData(subtitleSettings = settings(7f))
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"outlineThicknessDp\": 7.0"))
        val result = BackupUtils.parseBackupData(exported)
        assertTrue("expected Ok, was $result", result is BackupUtils.BackupParseResult.Ok)
        val restored = (result as BackupUtils.BackupParseResult.Ok).data
        assertEquals(7f, restored.subtitleSettings?.outlineThicknessDp)
    }

    // ---- Cue placement helper ----

    @Test
    fun fractionToBiasMapsEdgesAndCentre() {
        assertEquals(-1f, fractionToBias(0f), 0f)
        assertEquals(0f, fractionToBias(0.5f), 0f)
        assertEquals(1f, fractionToBias(1f), 0f)
        assertEquals(-1f, fractionToBias(-0.5f), 0f)
        assertEquals(1f, fractionToBias(1.5f), 0f)
    }
}
