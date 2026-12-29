package com.namaplay.app.utils

import com.namaplay.app.navigation.AppScreens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 57, items 1–4 — bottom-bar customisation logic: label-mode
 * resolution (Auto = all labels on a wide bar, selected-only on a
 * narrow phone bar), height bounds/step snapping, shape corner
 * radii, tab-order sanitize, scrub index math in LTR and RTL, and
 * the backup fields (round-trip + pre-round-57 backups decode the
 * new fields as null = restore defaults).
 */
class BottomBarSettingsTest {

    // ---- defaults reproduce the pre-round-57 bar ----

    @Test
    fun defaultsAreLegacyBar() {
        assertEquals(BottomBarLabelMode.LABELED, BottomBarSettings.DEFAULT_LABEL_MODE)
        assertEquals(BottomBarShape.PILL, BottomBarSettings.DEFAULT_SHAPE)
        assertEquals(58, BottomBarLogic.DEFAULT_HEIGHT_DP)
        // Round 100: Downloads sits directly before Settings.
        assertEquals(
            listOf("home", "discover", "favorites", "downloads", "settings"),
            BottomBarLogic.DEFAULT_ORDER
        )
    }

    @Test
    fun freshDefaultGeometryIsComfortableAndKept() {
        // Assessed against Jason's screenshots (bar reads
        // comfortable) and kept exactly: 58dp tall, 100% width
        // inside the 16dp edge margins, all labels shown, pill
        // shape, lens off by default (BottomBarSettings state).
        // On a 360dp phone the pill is 328dp, the inner row
        // 316dp (6dp side padding), and each of the five tabs
        // is 61.6dp wide — a 58 x 61.6dp touch target, well
        // past the 48dp minimum, with a 24dp icon and the
        // 11sp/13sp label inside a 50dp-tall selected disc.
        assertEquals(58, BottomBarLogic.DEFAULT_HEIGHT_DP)
        assertEquals(100, BottomBarLogic.DEFAULT_WIDTH_PERCENT)
        assertEquals(
            BottomBarLabelMode.LABELED, BottomBarSettings.DEFAULT_LABEL_MODE)
        assertEquals(BottomBarShape.PILL, BottomBarSettings.DEFAULT_SHAPE)
        val innerWidthDp = 360f - 32f - 12f
        assertEquals(61.6f, BottomBarLogic.tabWidthDp(innerWidthDp, 5), 0.001f)
        assertTrue(BottomBarLogic.tabWidthDp(innerWidthDp, 5) >= 48f)
        assertTrue(BottomBarLogic.DEFAULT_HEIGHT_DP >= 48)
        assertEquals(
            24, BottomBarLogic.iconSizeDp(BottomBarLogic.DEFAULT_HEIGHT_DP))
        // All five labels show at this width (no truncation
        // fallback to selected-only).
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(
                BottomBarSettings.DEFAULT_LABEL_MODE, innerWidthDp, 5)
        )
        // Selected disc: pill radius 29dp, disc radius 25dp.
        assertEquals(
            29f, BottomBarLogic.cornerRadiusDp(
                BottomBarShape.PILL, BottomBarLogic.DEFAULT_HEIGHT_DP))
        assertEquals(
            25f, BottomBarLogic.discCornerRadiusDp(
                BottomBarShape.PILL, BottomBarLogic.DEFAULT_HEIGHT_DP))
    }

    @Test
    fun defaultOrderMatchesAppScreensRoutes() {
        assertEquals(
            AppScreens.screens.map { it.route },
            BottomBarLogic.DEFAULT_ORDER
        )
    }

    // ---- label mode resolution ----

    @Test
    fun explicitModesIgnoreWidth() {
        // Narrow phone pill (~328dp) and wide bar alike.
        for (width in listOf(328f, 760f)) {
            assertEquals(
                BottomBarEffectiveLabels.ALL,
                BottomBarLogic.resolveLabels(BottomBarLabelMode.LABELED, width, 4)
            )
            assertEquals(
                BottomBarEffectiveLabels.SELECTED_ONLY,
                BottomBarLogic.resolveLabels(BottomBarLabelMode.SELECTED, width, 4)
            )
            assertEquals(
                BottomBarEffectiveLabels.NONE,
                BottomBarLogic.resolveLabels(BottomBarLabelMode.UNLABELED, width, 4)
            )
        }
    }

    @Test
    fun autoIsSelectedOnlyOnNarrowPhoneBar() {
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 328f, 4)
        )
    }

    @Test
    fun autoIsAllLabelsOnWideBar() {
        // Tablet / landscape: 760dp pill, 190dp per tab.
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 760f, 4)
        )
        // Boundary: exactly 100dp per tab shows all labels.
        assertEquals(
            BottomBarEffectiveLabels.ALL,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 400f, 4)
        )
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 399f, 4)
        )
    }

    @Test
    fun labelVisibilityPerEffectiveMode() {
        assertTrue(BottomBarLogic.labelVisible(BottomBarEffectiveLabels.ALL, false))
        assertTrue(BottomBarLogic.labelVisible(BottomBarEffectiveLabels.ALL, true))
        assertFalse(
            BottomBarLogic.labelVisible(BottomBarEffectiveLabels.SELECTED_ONLY, false)
        )
        assertTrue(
            BottomBarLogic.labelVisible(BottomBarEffectiveLabels.SELECTED_ONLY, true)
        )
        assertFalse(BottomBarLogic.labelVisible(BottomBarEffectiveLabels.NONE, true))
        assertFalse(BottomBarLogic.labelVisible(BottomBarEffectiveLabels.NONE, false))
    }

    @Test
    fun storedLabelModeAndShapeFallBackToDefaults() {
        assertEquals(
            BottomBarLabelMode.AUTO, BottomBarLabelMode.fromStored("AUTO")
        )
        assertEquals(
            BottomBarLabelMode.LABELED, BottomBarLabelMode.fromStored(null)
        )
        assertEquals(
            BottomBarLabelMode.LABELED, BottomBarLabelMode.fromStored("bogus")
        )
        assertEquals(BottomBarShape.SQUARER, BottomBarShape.fromStored("SQUARER"))
        assertEquals(BottomBarShape.PILL, BottomBarShape.fromStored(null))
        assertEquals(BottomBarShape.PILL, BottomBarShape.fromStored("bogus"))
    }

    // ---- height bounds ----

    @Test
    fun heightClampsToBounds() {
        assertEquals(48, BottomBarLogic.clampHeightDp(20))
        // Round 76, item 2: max raised 100 -> 150 (88 -> 100 in
        // round 60, 72 -> 88 in round 58). Default unchanged;
        // persisted/backup values from older builds (<=100) stay
        // valid, and anything above the new max clamps to it.
        assertEquals(150, BottomBarLogic.MAX_HEIGHT_DP)
        assertEquals(58, BottomBarLogic.DEFAULT_HEIGHT_DP)
        assertEquals(150, BottomBarLogic.clampHeightDp(200))
        assertEquals(150, BottomBarLogic.clampHeightDp(150))
        assertEquals(100, BottomBarLogic.clampHeightDp(100))
        assertEquals(88, BottomBarLogic.clampHeightDp(88))
        assertEquals(72, BottomBarLogic.clampHeightDp(72))
        assertEquals(58, BottomBarLogic.clampHeightDp(58))
    }

    @Test
    fun heightSnapsToStepGrid() {
        assertEquals(48, BottomBarLogic.snapHeightDp(48f))
        assertEquals(50, BottomBarLogic.snapHeightDp(49.4f))
        assertEquals(58, BottomBarLogic.snapHeightDp(57.6f))
        assertEquals(72, BottomBarLogic.snapHeightDp(71.9f))
        assertEquals(88, BottomBarLogic.snapHeightDp(87.9f))
        assertEquals(100, BottomBarLogic.snapHeightDp(99.9f))
        assertEquals(98, BottomBarLogic.snapHeightDp(97.9f))
        // Round 76, item 2: the step grid reaches the new max.
        assertEquals(150, BottomBarLogic.snapHeightDp(149.9f))
        assertEquals(48, BottomBarLogic.snapHeightDp(0f))
        assertEquals(150, BottomBarLogic.snapHeightDp(500f))
    }

    @Test
    fun iconSizeFollowsHeight() {
        assertEquals(22, BottomBarLogic.iconSizeDp(48))
        assertEquals(24, BottomBarLogic.iconSizeDp(58))
        assertEquals(26, BottomBarLogic.iconSizeDp(72))
        assertEquals(28, BottomBarLogic.iconSizeDp(88))
        assertEquals(28, BottomBarLogic.iconSizeDp(100))
        assertEquals(28, BottomBarLogic.iconSizeDp(150))
    }

    // ---- shape corner radii ----

    @Test
    fun pillRadiusIsHalfHeightAtAnyHeight() {
        assertEquals(24f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 48))
        assertEquals(29f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 58))
        assertEquals(36f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 72))
        assertEquals(44f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 88))
        assertEquals(50f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 100))
        assertEquals(75f, BottomBarLogic.cornerRadiusDp(BottomBarShape.PILL, 150))
    }

    @Test
    fun roundedAndSquarerRadiiCapAndNeverExceedHalfHeight() {
        assertEquals(24f, BottomBarLogic.cornerRadiusDp(BottomBarShape.ROUNDED, 72))
        assertEquals(24f, BottomBarLogic.cornerRadiusDp(BottomBarShape.ROUNDED, 48))
        assertEquals(12f, BottomBarLogic.cornerRadiusDp(BottomBarShape.SQUARER, 58))
        assertEquals(12f, BottomBarLogic.cornerRadiusDp(BottomBarShape.SQUARER, 48))
    }

    // ---- tab order sanitize ----

    @Test
    fun sanitizeOrderNeverDropsOrDuplicates() {
        assertEquals(
            BottomBarLogic.DEFAULT_ORDER,
            BottomBarLogic.sanitizeOrder(emptyList())
        )
        // A full stored order including downloads is kept exactly,
        // even with downloads after settings (user reorder wins).
        assertEquals(
            listOf("settings", "downloads", "favorites", "discover", "home"),
            BottomBarLogic.sanitizeOrder(
                listOf("settings", "downloads", "favorites", "discover", "home")
            )
        )
        assertEquals(
            listOf("favorites", "home", "discover", "downloads", "settings"),
            BottomBarLogic.sanitizeOrder(listOf("favorites", "favorites", "bogus"))
        )
    }

    // ---- startup section = first in the order ----

    @Test
    fun startupRouteIsFirstSectionForEverySection() {
        // Whichever of the five sections the user reorders to
        // the front is the one the app opens on.
        for (first in BottomBarLogic.DEFAULT_ORDER) {
            val order = listOf(first) +
                BottomBarLogic.DEFAULT_ORDER.filter { it != first }
            assertEquals(first, BottomBarLogic.startupRoute(order))
            // The order itself is preserved exactly (persisted
            // and backup forms alike), not rotated or reset.
            assertEquals(order, BottomBarLogic.sanitizeOrder(order))
        }
        // Default order opens on Home, as before.
        assertEquals(
            "home",
            BottomBarLogic.startupRoute(BottomBarLogic.DEFAULT_ORDER)
        )
    }

    @Test
    fun startupRouteSurvivesStoredOrderForms() {
        // No stored order / unknown or duplicated ids: the
        // sanitize fallback decides, never a crash or a
        // non-section route.
        assertEquals("home", BottomBarLogic.startupRoute(emptyList()))
        assertEquals(
            "favorites",
            BottomBarLogic.startupRoute(
                listOf("favorites", "favorites", "bogus")
            )
        )
        assertEquals(
            "home",
            BottomBarLogic.startupRoute(listOf("bogus"))
        )
        // A pre-Downloads order opens on the first tab of the
        // migrated bar the user actually sees: Downloads was
        // inserted directly before a front-placed Settings.
        assertEquals(
            "downloads",
            BottomBarLogic.startupRoute(
                listOf("settings", "favorites", "discover", "home")
            )
        )
        assertEquals(
            "favorites",
            BottomBarLogic.startupRoute(
                listOf("favorites", "home", "settings", "discover")
            )
        )
        // A backup order with Downloads placed first (or last)
        // is respected exactly.
        assertEquals(
            "downloads",
            BottomBarLogic.startupRoute(
                listOf(
                    "downloads", "home", "discover",
                    "favorites", "settings"
                )
            )
        )
        assertEquals(
            "settings",
            BottomBarLogic.startupRoute(
                listOf(
                    "settings", "downloads", "favorites",
                    "discover", "home"
                )
            )
        )
    }

    // ---- round 100: Downloads tab migration ----

    @Test
    fun legacyOrderGainsDownloadsBeforeSettings() {
        // The old default order: downloads inserted before settings,
        // everything else exactly as stored.
        assertEquals(
            listOf("home", "discover", "favorites", "downloads", "settings"),
            BottomBarLogic.sanitizeOrder(
                listOf("home", "discover", "favorites", "settings")
            )
        )
        // A customised old order (Settings moved first): downloads
        // still lands directly before Settings, the rest untouched.
        assertEquals(
            listOf("downloads", "settings", "favorites", "discover", "home"),
            BottomBarLogic.sanitizeOrder(
                listOf("settings", "favorites", "discover", "home")
            )
        )
        // An old backup's tab order goes through the same sanitize
        // on import (BottomBarSettings.applyImported).
        assertEquals(
            listOf("favorites", "home", "downloads", "settings", "discover"),
            BottomBarLogic.sanitizeOrder(
                listOf("favorites", "home", "settings", "discover")
            )
        )
    }

    // ---- scrub index math ----

    @Test
    fun scrubIndexLtrFollowsFinger() {
        // 400px row, 4 tabs of 100px.
        assertEquals(0, BottomBarLogic.scrubIndex(0f, 400f, 4, isRtl = false))
        assertEquals(0, BottomBarLogic.scrubIndex(99f, 400f, 4, isRtl = false))
        assertEquals(1, BottomBarLogic.scrubIndex(100f, 400f, 4, isRtl = false))
        assertEquals(3, BottomBarLogic.scrubIndex(399f, 400f, 4, isRtl = false))
    }

    @Test
    fun scrubIndexRtlMirrorsSlots() {
        // First logical tab sits at the physical right in RTL.
        assertEquals(3, BottomBarLogic.scrubIndex(0f, 400f, 4, isRtl = true))
        assertEquals(2, BottomBarLogic.scrubIndex(150f, 400f, 4, isRtl = true))
        assertEquals(0, BottomBarLogic.scrubIndex(399f, 400f, 4, isRtl = true))
    }

    @Test
    fun scrubIndexClampsPastEdges() {
        assertEquals(0, BottomBarLogic.scrubIndex(-80f, 400f, 4, isRtl = false))
        assertEquals(3, BottomBarLogic.scrubIndex(900f, 400f, 4, isRtl = false))
        assertEquals(3, BottomBarLogic.scrubIndex(-80f, 400f, 4, isRtl = true))
        assertEquals(0, BottomBarLogic.scrubIndex(900f, 400f, 4, isRtl = true))
    }

    // ---- backup fields ----

    @Test
    fun backupRoundTripCarriesBottomBarCustomisation() {
        val data = BackupUtils.BackupData(
            formatVersion = BackupUtils.BACKUP_FORMAT_VERSION,
            appVersion = "2.57.0",
            preferences = BackupUtils.BackupPreferences(
                bottomBarLabelMode = "AUTO",
                bottomBarShape = "HEXAGON",
                bottomBarHeightDp = 66,
                bottomBarWidthPercent = 84,
                bottomBarTabOrder = listOf(
                    "settings", "favorites", "discover", "home"
                )
            )
        )
        val exported = BackupUtils.encodeBackupData(data)
        assertTrue(exported.contains("\"bottomBarLabelMode\""))
        assertTrue(exported.contains("\"bottomBarTabOrder\""))
        val parsed = BackupUtils.parseBackupData(exported)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertEquals("AUTO", prefs?.bottomBarLabelMode)
        assertEquals("HEXAGON", prefs?.bottomBarShape)
        assertEquals(84, prefs?.bottomBarWidthPercent)
        assertEquals(66, prefs?.bottomBarHeightDp)
        assertEquals(
            listOf("settings", "favorites", "discover", "home"),
            prefs?.bottomBarTabOrder
        )
    }

    @Test
    fun oldBackupWithoutBottomBarFieldsDecodesNull() {
        // A pre-round-57 backup: preferences exist, the bottom-bar
        // fields do not. Null = import restores the defaults.
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"appVersion":"2.56.0","favorites":[],
                "preferences":{"hideBottomBarOnScrollEnabled":true}}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val prefs = (parsed as BackupUtils.BackupParseResult.Ok).data.preferences
        assertNull(prefs?.bottomBarLabelMode)
        assertNull(prefs?.bottomBarShape)
        assertNull(prefs?.bottomBarHeightDp)
        assertNull(prefs?.bottomBarTabOrder)
        assertNull(prefs?.bottomBarWidthPercent)
    }

    // ---- round 58: width percent ----

    @Test
    fun widthDefaultsToFullWidthAndClamps() {
        assertEquals(100, BottomBarLogic.DEFAULT_WIDTH_PERCENT)
        // Round 76, item 2: min lowered 70 -> 50; default and max
        // unchanged, older persisted/backup values (>=70) stay valid.
        assertEquals(50, BottomBarLogic.MIN_WIDTH_PERCENT)
        assertEquals(100, BottomBarLogic.MAX_WIDTH_PERCENT)
        assertEquals(50, BottomBarLogic.clampWidthPercent(10))
        assertEquals(50, BottomBarLogic.clampWidthPercent(50))
        assertEquals(70, BottomBarLogic.clampWidthPercent(70))
        assertEquals(100, BottomBarLogic.clampWidthPercent(140))
        assertEquals(84, BottomBarLogic.clampWidthPercent(84))
    }

    @Test
    fun widthSnapsToStepGrid() {
        // Round 76, item 2: the step grid reaches the new min.
        assertEquals(50, BottomBarLogic.snapWidthPercent(50f))
        assertEquals(52, BottomBarLogic.snapWidthPercent(51.4f))
        assertEquals(70, BottomBarLogic.snapWidthPercent(70f))
        assertEquals(84, BottomBarLogic.snapWidthPercent(83.4f))
        assertEquals(100, BottomBarLogic.snapWidthPercent(99.6f))
        assertEquals(50, BottomBarLogic.snapWidthPercent(0f))
        assertEquals(100, BottomBarLogic.snapWidthPercent(500f))
    }

    @Test
    fun autoLabelsAtNarrowWidthAreSelectedOnly() {
        // 50% of a 360dp phone pill (~328dp) is ~164dp (70% was
        // ~230dp): AUTO must drop to selected-only rather than
        // crush every label.
        assertEquals(
            BottomBarEffectiveLabels.SELECTED_ONLY,
            BottomBarLogic.resolveLabels(BottomBarLabelMode.AUTO, 230f, 4)
        )
    }

    // ---- round 58: new shapes ----

    @Test
    fun newShapesStoredAndOldValuesStillValid() {
        for (shape in listOf(
            BottomBarShape.PILL, BottomBarShape.ROUNDED,
            BottomBarShape.SQUARER, BottomBarShape.SQUARE,
            BottomBarShape.CUT, BottomBarShape.LEAF,
            BottomBarShape.HEXAGON, BottomBarShape.SLANTED
        )) {
            assertEquals(shape, BottomBarShape.fromStored(shape.name))
        }
        assertEquals(8, BottomBarShape.entries.size)
    }

    @Test
    fun discRadiusUnchangedForOldShapesPillForNew() {
        // Round-57 discs: concentric, inset 4dp.
        assertEquals(25f, BottomBarLogic.discCornerRadiusDp(BottomBarShape.PILL, 58))
        assertEquals(20f, BottomBarLogic.discCornerRadiusDp(BottomBarShape.ROUNDED, 58))
        assertEquals(8f, BottomBarLogic.discCornerRadiusDp(BottomBarShape.SQUARER, 58))
        // New polygon shapes keep the matte pill disc.
        for (shape in listOf(
            BottomBarShape.SQUARE, BottomBarShape.CUT, BottomBarShape.LEAF,
            BottomBarShape.HEXAGON, BottomBarShape.SLANTED
        )) {
            assertEquals(25f, BottomBarLogic.discCornerRadiusDp(shape, 58))
        }
    }
}
