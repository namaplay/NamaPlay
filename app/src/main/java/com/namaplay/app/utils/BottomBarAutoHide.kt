package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Round 51, item 5 — hide the floating bottom pill while scrolling down
 * (Jason: «در تنظیمات در یک بخش مناسب یک قابلیت اضافه شود که با فعال
 * کردن آن در هنگام اسکرول رو به پایین bottom bar پنهان بشه»).
 *
 * Opt-in, default OFF: until the Settings toggle is turned on, nothing
 * here runs — MainActivity does not even attach the nested-scroll
 * connection, and the pill renders exactly as before.
 *
 * When ON, MainActivity attaches ONE [NestedScrollConnection] to the
 * content Box that hosts the NavHost (mobile branch only; TV uses the
 * sidebar and never reaches this code). Every vertically scrolling
 * descendant of the bar screens — Home, Discover (including its
 * embedded Movies / Series / Live TV / Search lists), Favourites,
 * Settings, and Genre Results (which the pill also overlays) —
 * dispatches its scroll deltas through that connection, so no
 * per-screen wiring is needed and no screen can be missed. Horizontal
 * rows dispatch y = 0 and never move the pill. The connection consumes
 * nothing (returns [Offset.Zero]); it only observes, so scrolling,
 * pull-to-refresh and flings behave exactly as before.
 *
 * The pill is an overlay and content clearance lives inside the
 * scrolling content (see BottomNavigation.kt), so hiding/showing it
 * shifts no layout and changes no padding.
 */

/**
 * The persisted setting as live state, following the AppFontSizeState
 * pattern: [update] persists through [StorageUtils] and publishes, so
 * MainActivity (which reads [enabled]) reacts the moment the Settings
 * toggle — or a backup import — flips it, with no restart.
 */
object BottomBarAutoHide {
    val enabled = mutableStateOf(false)

    @Volatile
    private var loaded = false

    /** Loads the saved value once; later calls are no-ops (the value lives in [enabled]). */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                enabled.value = StorageUtils.isHideBottomBarOnScrollEnabled(context)
                loaded = true
            }
        }
        return true
    }

    /** Persist and publish; MainActivity recomposes immediately. */
    fun update(context: Context, value: Boolean) {
        StorageUtils.setHideBottomBarOnScrollEnabled(context, value)
        enabled.value = value
        loaded = true
    }
}

/**
 * Pure scroll-direction logic with hysteresis, kept free of Compose /
 * Android types so it is unit-testable (BottomBarAutoHideTest).
 *
 * Input is the nested-scroll delta `available.y`: negative while the
 * user scrolls DOWN through content (finger moving up, or a downward
 * fling), positive while scrolling back UP — the same convention
 * Material3's collapsing top-app-bar behaviours use.
 *
 * Deltas accumulate in one direction; reversing direction restarts the
 * accumulation from that delta, so small back-and-forth jitter can
 * never reach [thresholdPx] and flicker the pill. The pill flips only
 * after [thresholdPx] of travel in one direction, and flipping resets
 * the accumulation, so showing it again takes a full threshold of
 * upward travel (not a 1px nudge) — and a long downward scroll does
 * not make the pill harder to bring back.
 */
class BottomBarScrollTracker(private val thresholdPx: Float) {
    var visible: Boolean = true
        private set

    /** Signed travel since the last flip / direction change: + = scrolling down, − = up. */
    private var accumulated = 0f

    /** Feeds one nested-scroll delta; returns the (possibly unchanged) visibility. */
    fun onScroll(deltaY: Float): Boolean {
        if (deltaY == 0f || thresholdPx <= 0f) return visible
        val travel = -deltaY // + = scrolling down through the content
        accumulated = if ((travel > 0f) == (accumulated > 0f)) {
            accumulated + travel
        } else {
            travel // direction changed: start over, jitter never accumulates
        }
        when {
            visible && accumulated >= thresholdPx -> {
                visible = false
                accumulated = 0f
            }
            !visible && accumulated <= -thresholdPx -> {
                visible = true
                accumulated = 0f
            }
        }
        // Keep travel bounded over a long same-direction scroll; the
        // exact value past the threshold never matters (reversing
        // direction restarts accumulation anyway).
        accumulated = accumulated.coerceIn(-thresholdPx, thresholdPx)
        return visible
    }

    /** Forces the pill back (tab / route change, setting turned off) and clears travel. */
    fun show() {
        visible = true
        accumulated = 0f
    }
}

/**
 * Bridges [BottomBarScrollTracker] to Compose: [visible] is snapshot
 * state for the pill's AnimatedVisibility, [connection] is the
 * observe-only nested-scroll connection MainActivity attaches to the
 * content host while the setting is on.
 */
class BottomBarAutoHideController(thresholdPx: Float) {
    private val tracker = BottomBarScrollTracker(thresholdPx)

    var visible: Boolean by mutableStateOf(true)
        private set

    /** Set by [rememberBottomBarAutoHideController]; while false the pill is pinned shown. */
    internal var enabled: Boolean = false

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (enabled) {
                // Observe only: consume nothing, so the child's scroll,
                // pull-to-refresh and fling are untouched. Fling deltas
                // also arrive here (source = SideEffect), so a downward
                // fling hides the pill and an upward fling brings it back.
                visible = tracker.onScroll(available.y)
            }
            return Offset.Zero
        }
    }

    /** Tab / route changed (or the setting was turned off): never leave the pill hidden. */
    fun show() {
        tracker.show()
        visible = true
    }
}

/** Travel needed in one direction to hide/show the pill. */
private val BottomBarAutoHideThreshold = 32.dp

@Composable
fun rememberBottomBarAutoHideController(enabled: Boolean): BottomBarAutoHideController {
    val thresholdPx = with(LocalDensity.current) { BottomBarAutoHideThreshold.toPx() }
    val controller = remember(thresholdPx) { BottomBarAutoHideController(thresholdPx) }
    val currentEnabled by rememberUpdatedState(enabled)
    controller.enabled = currentEnabled
    LaunchedEffect(currentEnabled) {
        // Turned off while hidden (Settings toggle / backup import):
        // bring the pill straight back instead of leaving it gone.
        if (!currentEnabled) controller.show()
    }
    return controller
}
