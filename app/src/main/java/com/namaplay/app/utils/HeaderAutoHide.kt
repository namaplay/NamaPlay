package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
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

/** Round 95: opt-in hide header while scrolling down, default OFF. */
object HeaderAutoHide {
    val enabled = mutableStateOf(false)
    @Volatile private var loaded = false
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) { if (!loaded) {
            enabled.value = StorageUtils.isHideHeaderOnScrollEnabled(context); loaded = true } }
        return true
    }
    fun update(context: Context, value: Boolean) {
        StorageUtils.setHideHeaderOnScrollEnabled(context, value)
        enabled.value = value; loaded = true
    }
}

/** True when header should be visible (always true while setting off). */
val LocalHeaderVisible = compositionLocalOf { true }

class HeaderAutoHideController(thresholdPx: Float) {
    private val tracker = BottomBarScrollTracker(thresholdPx)
    var visible: Boolean by mutableStateOf(true); private set
    internal var enabled: Boolean = false
    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (enabled) visible = tracker.onScroll(available.y)
            return Offset.Zero
        }
    }
    fun show() { tracker.show(); visible = true }
}

@Composable
fun rememberHeaderAutoHideController(enabled: Boolean): HeaderAutoHideController {
    val thresholdPx = with(LocalDensity.current) { 32.dp.toPx() }
    val controller = remember(thresholdPx) { HeaderAutoHideController(thresholdPx) }
    val currentEnabled by rememberUpdatedState(enabled)
    controller.enabled = currentEnabled
    LaunchedEffect(currentEnabled) { if (!currentEnabled) controller.show() }
    return controller
}
