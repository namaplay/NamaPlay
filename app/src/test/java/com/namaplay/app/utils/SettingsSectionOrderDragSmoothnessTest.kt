package com.namaplay.app.utils

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 107 (Worker B) — Settings section drag smoothness.
 *
 * Root causes fixed: every swap persisted + published the
 * global order (whole-Settings recomposition + prefs write per
 * neighbour crossing), the drag offset was read in composition
 * (every finger move recomposed), the slot jump and its offset
 * reduction were separate writes, neighbours glided on the
 * default spring instead of NamaMotion.placementSpring, and
 * window-Y / bounds / heights were snapshot state written on
 * layout passes and finger moves.
 *
 * Now: swaps rewrite only a transient local session, the order
 * persists once on drop (never on cancel, never when
 * unchanged), the offset is a State<Float> read only inside
 * graphicsLayer, neighbours use placementSpring (dragged:
 * null, zIndex 10), and bounds/windowY/heights/finger are
 * plain holders. Pickup (header zone), taps, collapsibles,
 * search, backup, TV gating and RTL behaviour are untouched.
 */
class SettingsSectionOrderDragSmoothnessTest {

    private val main = SettingsSectionOrderLogic.Group.MAIN
    private val advanced = SettingsSectionOrderLogic.Group.ADVANCED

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

    private fun settingsScreen(): String = sourceText(
        "app/src/main/java/com/namaplay/app/screens/" +
            "SettingsScreen.kt"
    )

    @Test
    fun swapsRewriteOnlyTheTransientSession() {
        val start = listOf("theme", "player", "font")
        var session = SettingsSectionOrderLogic.beginDrag(main, start)
        val heights = listOf(100f, 100f, 100f)
        // Two neighbour crossings in one drag.
        val (afterFirst, firstStep) = SettingsSectionOrderLogic
            .dragSessionStep(session, "theme", 61f, heights)
        session = afterFirst
        assertEquals(listOf("player", "theme", "font"),
            session.transientOrder)
        // Offset absorbed the slot jump in the same step.
        assertEquals(-39f, firstStep.offsetY, 0.001f)
        val (afterSecond, _) = SettingsSectionOrderLogic
            .dragSessionStep(
                session, "theme", firstStep.offsetY + 100f, heights
            )
        session = afterSecond
        assertEquals(listOf("player", "font", "theme"),
            session.transientOrder)
        // The pickup order never moved during the drag, and the
        // single drop write carries the final order only.
        assertEquals(start, session.startOrder)
        assertEquals(
            listOf("player", "font", "theme"),
            SettingsSectionOrderLogic.dropOrder(session)
        )
    }

    @Test
    fun unchangedDropAndCancelPersistNothing() {
        val start = SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
        val untouched = SettingsSectionOrderLogic.beginDrag(main, start)
        assertNull(SettingsSectionOrderLogic.dropOrder(untouched))
        assertNull(SettingsSectionOrderLogic.cancelOrder(untouched))
        // Even after swaps, cancel yields no order to write:
        // clearing the session reverts exactly, because the
        // global order was never touched mid-drag.
        val (swapped, _) = SettingsSectionOrderLogic.dragSessionStep(
            untouched, "theme", 10_000f,
            List(start.size) { 100f }
        )
        assertTrue(swapped.transientOrder != start)
        assertNull(SettingsSectionOrderLogic.cancelOrder(swapped))
        // No session (stray end/cancel) persists nothing either.
        assertNull(SettingsSectionOrderLogic.dropOrder(null))
        assertNull(SettingsSectionOrderLogic.cancelOrder(null))
    }

    @Test
    fun transientOverridesOnlyItsOwnGroup() {
        val storedMain = SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
        val storedAdvanced =
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
        val session = SettingsSectionOrderLogic.beginDrag(
            main, storedMain
        ).copy(transientOrder = storedMain.reversed())
        assertEquals(
            storedMain.reversed(),
            SettingsSectionOrderLogic.visibleWithTransient(
                storedMain, main, session
            )
        )
        // The other group stays on the live stored order (a
        // backup import mid-drag still lands there).
        assertEquals(
            storedAdvanced,
            SettingsSectionOrderLogic.visibleWithTransient(
                storedAdvanced, advanced, session
            )
        )
        // No drag: both groups compose the stored order, so
        // search indices and backup import behave as before.
        assertEquals(
            storedMain,
            SettingsSectionOrderLogic.visibleWithTransient(
                storedMain, main, null
            )
        )
    }

    @Test
    fun tvDropStillPreservesHiddenPhoneOnlySlots() {
        // TV drags the visible subset transiently; the one drop
        // write folds back into the full stored order.
        val stored = SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
        val visible = SettingsSectionOrderLogic.visibleOrder(
            stored, main, isTv = true
        )
        var session = SettingsSectionOrderLogic.beginDrag(main, visible)
        val (next, _) = SettingsSectionOrderLogic.dragSessionStep(
            session, "theme", 10_000f, List(visible.size) { 100f }
        )
        session = next
        val drop = SettingsSectionOrderLogic.dropOrder(session)
        assertEquals(listOf("player", "font", "theme"), drop)
        assertEquals(
            listOf(
                "player", "font", "theme",
                "followed-series", "backup"
            ),
            SettingsSectionOrderLogic.mergeVisible(stored, drop!!, main)
        )
    }

    @Test
    fun screenPersistsOnceOnDropAndNeverOnCancel() {
        val screen = settingsScreen()
        // Exactly one global-order write in the whole screen:
        // the drop. No per-swap publish/persist remains.
        assertEquals(
            1,
            screen.split("updateVisibleOrder(").size - 1
        )
        val dropBlock = screen.substring(
            screen.indexOf("onDragEnd = {"),
            screen.indexOf("onDragCancel = {")
        )
        // Round 108 fixed-order visual drag: the drop commits
        // finalOrder once, after settling onto the slot.
        assertTrue(dropBlock.contains("finalOrder("))
        assertTrue(dropBlock.contains("updateVisibleOrder("))
        val cancelBlock = screen.substring(
            screen.indexOf("onDragCancel = {"),
            screen.indexOf("content = {")
        )
        assertFalse(cancelBlock.contains("updateVisibleOrder"))
        assertTrue(cancelBlock.contains("sectionDragVisualState"))
        // Session + offset, and publish + clear, are single
        // snapshots: no frame renders a new slot with the old
        // offset, or the cleared session over the old order.
        assertTrue(
            screen.split("Snapshot.withMutableSnapshot").size - 1 >= 3
        )
    }

    @Test
    fun offsetIsStateReadOnlyInGraphicsLayer() {
        val screen = settingsScreen()
        assertTrue(screen.contains("dragOffsetYState: State<Float>"))
        assertTrue(
            screen.contains(
                "dragOffsetYState = sectionDragOffsetYState"
            )
        )
        // The only read of the offset state for rendering is
        // inside graphicsLayer; composition never reads it.
        val graphicsLayer = screen.substring(
            screen.indexOf(".graphicsLayer {"),
            screen.indexOf(".pointerInput(key)")
        )
        assertTrue(graphicsLayer.contains("dragOffsetYState.value"))
        assertFalse(screen.contains("dragOffsetY ="))
        assertFalse(screen.contains("var sectionDragOffsetY by"))
    }

    @Test
    fun neighboursUsePlacementSpringDraggedStaysPinnedOnTop() {
        val screen = settingsScreen()
        // Round 108: fixed-order visual drag — placementSpec
        // is null (the list never reorders mid-gesture) and
        // neighbours glide manually in graphicsLayer.
        assertTrue(screen.contains("placementSpec = null"))
        assertFalse(
            screen.contains("androidx.compose.animation.core.spring()")
        )
        assertTrue(screen.contains(".zIndex(if (isDragging) 10f else 0f)"))
    }

    @Test
    fun boundsWindowYHeightsAndFingerArePlainHolders() {
        val screen = settingsScreen()
        assertTrue(
            screen.contains(
                "val settingsListBoundsWindowY = remember " +
                    "{ floatArrayOf(0f, 0f) }"
            )
        )
        assertTrue(
            screen.contains(
                "val sectionDragFinger = remember " +
                    "{ floatArrayOf(0f, Float.NaN) }"
            )
        )
        assertTrue(
            screen.contains(
                "val sectionHeightsPx = remember " +
                    "{ mutableMapOf<String, Int>() }"
            )
        )
        assertTrue(
            screen.contains("val windowY = remember { floatArrayOf(0f) }")
        )
        // None of the old per-layout / per-move state writes.
        assertFalse(screen.contains("mutableStateMapOf"))
        assertFalse(screen.contains("var windowY by"))
        assertFalse(screen.contains("settingsListTopWindowY"))
        assertFalse(screen.contains("sectionDragFingerWindowY"))
        assertFalse(screen.contains("sectionDragNetY"))
    }

    @Test
    fun pickupTapsAndSearchKeysArePreserved() {
        val screen = settingsScreen()
        // Header-zone long-press pickup, unconsumed down, and
        // the release consumed only after pickup — taps and
        // collapsible headers behave exactly as before, fa/en.
        assertTrue(screen.contains("awaitFirstDown(requireUnconsumed = false)"))
        assertTrue(screen.contains("awaitLongPressOrCancellation(down.id)"))
        assertTrue(
            screen.contains("SettingsSectionOrderLogic.isDragStart(")
        )
        assertTrue(
            screen.contains("SettingsSectionOrderLogic.HEADER_ZONE_DP")
        )
        // Item keys unchanged: Settings search still scrolls to
        // the same key wherever the card now sits.
        assertTrue(
            screen.contains(
                "key = SettingsSectionOrderLogic.itemKey(id)"
            )
        )
        assertEquals(
            "settings-backup",
            SettingsSectionOrderLogic.itemKey("backup")
        )
    }
}
