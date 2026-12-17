package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 81, item 10 — liquid-glass lens bottom bar: pure lens math
 * (diameter, centre clamp, tab centres, magnification), release
 * selection in LTR/RTL (plain index, no hysteresis, edge clamping),
 * default OFF, and the backup field (round-trip + pre-round-81
 * backups decode it as null = restore OFF).
 */
class BottomBarLensRound81Test {

    // ---- default off: upgrade changes nothing ----

    @Test
    fun lensDefaultsOff() {
        assertEquals(false, BottomBarSettings.liquidGlassLens.value)
    }

    // ---- diameter ----

    @Test
    fun diameterOverflowsDefaultBar() {
        // Default 58dp bar, ~80dp tabs: 1.45x height wins, lens is
        // taller than the pill (reference look).
        val d = BottomBarLogic.lensDiameterDp(58, 80f)
        assertEquals(58 * 1.45f, d, 0.01f)
        assertTrue(d > 58f)
    }

    @Test
    fun diameterBoundedByTabWidthOnNarrowBar() {
        // 50%-width bar: ~38dp tabs bound the lens.
        assertEquals(
            38f * 1.08f,
            BottomBarLogic.lensDiameterDp(58, 38f),
            0.01f
        )
    }

    @Test
    fun diameterCappedOnTallBar() {
        assertEquals(
            BottomBarLogic.LENS_MAX_DIAMETER_DP,
            BottomBarLogic.lensDiameterDp(150, 200f),
            0.01f
        )
    }

    @Test
    fun diameterDegenerateInputsStayPositive() {
        assertTrue(BottomBarLogic.lensDiameterDp(58, 0f) > 0f)
        assertTrue(BottomBarLogic.lensDiameterDp(0, 80f) > 0f)
    }

    // ---- centre clamp: end tabs' centres are the limits ----

    @Test
    fun centerClampsToEndTabCenters() {
        // 400px row, 4 tabs of 100px: centres at 50/150/250/350.
        assertEquals(50f, BottomBarLogic.lensCenterClamped(-80f, 400f, 4), 0.01f)
        assertEquals(50f, BottomBarLogic.lensCenterClamped(0f, 400f, 4), 0.01f)
        assertEquals(200f, BottomBarLogic.lensCenterClamped(200f, 400f, 4), 0.01f)
        assertEquals(350f, BottomBarLogic.lensCenterClamped(400f, 400f, 4), 0.01f)
        assertEquals(350f, BottomBarLogic.lensCenterClamped(999f, 400f, 4), 0.01f)
    }

    @Test
    fun centerClampDegenerateRow() {
        assertEquals(0f, BottomBarLogic.lensCenterClamped(10f, 0f, 4), 0.01f)
        assertEquals(0f, BottomBarLogic.lensCenterClamped(10f, 400f, 0), 0.01f)
        // One tab: always its centre.
        assertEquals(200f, BottomBarLogic.lensCenterClamped(10f, 400f, 1), 0.01f)
    }

    // ---- tab centres (settle target), RTL mirrored ----

    @Test
    fun tabCentersLtr() {
        assertEquals(50f, BottomBarLogic.lensTabCenterPx(0, 400f, 4, false), 0.01f)
        assertEquals(150f, BottomBarLogic.lensTabCenterPx(1, 400f, 4, false), 0.01f)
        assertEquals(350f, BottomBarLogic.lensTabCenterPx(3, 400f, 4, false), 0.01f)
    }

    @Test
    fun tabCentersRtlMirror() {
        // Logical tab 0 sits at the physical right in RTL.
        assertEquals(350f, BottomBarLogic.lensTabCenterPx(0, 400f, 4, true), 0.01f)
        assertEquals(250f, BottomBarLogic.lensTabCenterPx(1, 400f, 4, true), 0.01f)
        assertEquals(50f, BottomBarLogic.lensTabCenterPx(3, 400f, 4, true), 0.01f)
    }

    @Test
    fun tabCenterIndexClamped() {
        assertEquals(50f, BottomBarLogic.lensTabCenterPx(-2, 400f, 4, false), 0.01f)
        assertEquals(350f, BottomBarLogic.lensTabCenterPx(9, 400f, 4, false), 0.01f)
    }

    // ---- magnification ----

    @Test
    fun magnificationPeaksUnderLensAndFadesByOneTab() {
        assertEquals(
            BottomBarLogic.LENS_MAX_MAGNIFICATION,
            BottomBarLogic.lensMagnification(0f, 100f),
            0.001f
        )
        // Half a tab away: quadratic ease, 1 + 0.30 * 0.25.
        assertEquals(1.075f, BottomBarLogic.lensMagnification(50f, 100f), 0.001f)
        assertEquals(1.075f, BottomBarLogic.lensMagnification(-50f, 100f), 0.001f)
        // One tab away and beyond: no magnification.
        assertEquals(1f, BottomBarLogic.lensMagnification(100f, 100f), 0.001f)
        assertEquals(1f, BottomBarLogic.lensMagnification(250f, 100f), 0.001f)
        // Degenerate tab width never magnifies.
        assertEquals(1f, BottomBarLogic.lensMagnification(0f, 0f), 0.001f)
    }

    @Test
    fun magnificationIsMonotonicTowardLens() {
        var previous = 1f
        for (distance in 100 downTo 0 step 10) {
            val m = BottomBarLogic.lensMagnification(distance.toFloat(), 100f)
            assertTrue(m >= previous)
            previous = m
        }
    }

    // ---- release selection ----

    @Test
    fun releaseIndexLtrSelectsTabUnderFinger() {
        assertEquals(0, BottomBarLogic.lensReleaseIndex(10f, 400f, 4, false))
        assertEquals(1, BottomBarLogic.lensReleaseIndex(150f, 400f, 4, false))
        assertEquals(3, BottomBarLogic.lensReleaseIndex(390f, 400f, 4, false))
    }

    @Test
    fun releaseIndexHasNoHysteresis() {
        // Just inside the next tab still selects it (release = final
        // intent), unlike the during-drag candidate highlight.
        assertEquals(1, BottomBarLogic.lensReleaseIndex(101f, 400f, 4, false))
        assertEquals(0, BottomBarLogic.lensReleaseIndex(99f, 400f, 4, false))
    }

    @Test
    fun releaseIndexRtlMirrors() {
        // Physical left edge is the last logical tab in RTL.
        assertEquals(3, BottomBarLogic.lensReleaseIndex(10f, 400f, 4, true))
        assertEquals(2, BottomBarLogic.lensReleaseIndex(150f, 400f, 4, true))
        assertEquals(0, BottomBarLogic.lensReleaseIndex(390f, 400f, 4, true))
    }

    @Test
    fun releaseIndexClampsPastEdges() {
        assertEquals(0, BottomBarLogic.lensReleaseIndex(-50f, 400f, 4, false))
        assertEquals(3, BottomBarLogic.lensReleaseIndex(450f, 400f, 4, false))
        assertEquals(3, BottomBarLogic.lensReleaseIndex(-50f, 400f, 4, true))
        assertEquals(0, BottomBarLogic.lensReleaseIndex(450f, 400f, 4, true))
    }

    @Test
    fun settleCenterMatchesReleaseTabInBothDirections() {
        // Wherever the finger lifts, the lens settles on the centre
        // of the tab the release selects.
        for (rtl in listOf(false, true)) {
            for (x in listOf(-20f, 0f, 99f, 100f, 200f, 333f, 400f, 420f)) {
                val index = BottomBarLogic.lensReleaseIndex(x, 400f, 4, rtl)
                val center = BottomBarLogic.lensTabCenterPx(index, 400f, 4, rtl)
                assertEquals(
                    index,
                    BottomBarLogic.lensReleaseIndex(center, 400f, 4, rtl)
                )
            }
        }
    }

    // ---- backup ----

    @Test
    fun backupRoundTripCarriesLens() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.81.0",
            preferences = BackupUtils.BackupPreferences(
                bottomBarLiquidGlassLens = true
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"bottomBarLiquidGlassLens\""))
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok)
            .data.preferences
        assertEquals(true, prefs?.bottomBarLiquidGlassLens)
    }

    @Test
    fun oldBackupWithoutLensFieldDecodesNull() {
        // Pre-round-81 backup: null = import restores OFF.
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.80.0","favorites":[],
                "preferences":{"bottomBarShape":"PILL"}}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok)
            .data.preferences
        assertNull(prefs?.bottomBarLiquidGlassLens)
    }
}
