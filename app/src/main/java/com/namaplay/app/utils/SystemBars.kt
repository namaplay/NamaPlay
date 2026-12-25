package com.namaplay.app.utils

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Round 53, items 1+2 — system bars.
 *
 * Item 1 (colourless navigation bar) lives in NamaPlayTheme (Theme.kt),
 * the single owner of bar colours since round 39: the navigation bar is
 * transparent with contrast enforcement off, while the status bar keeps
 * the resolved background colour. MainActivity also passes a transparent
 * navigation style to enableEdgeToEdge() so no scrim flashes before
 * first compose. Round 54: content now actually draws behind the bar
 * (MainActivity Scaffold insets + bottomBarClearance() scroll
 * clearance) — round 53's transparency alone revealed only the flat
 * background, i.e. the same strip — and [apply] re-asserts the
 * transparent colour + contrast-off on every resume/focus/route, so
 * returning from the player, a dialog or the keyboard can never leave
 * a system scrim behind the buttons.
 *
 * Item 2 (this file): opt-in "hide status + navigation bar", default
 * OFF. When ON, MainActivity hides both bars app-wide (immersive);
 * an edge swipe reveals them transiently
 * (BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE) and they hide themselves
 * again. When OFF, [apply] shows both bars immediately with the
 * default swipe behaviour. Phone only: on TV the setting is not shown
 * in Settings and [apply] is a no-op, so a backup restored on a TV
 * cannot hide its bars. The player (VideoPlayerActivity) manages its
 * own window's bars and is untouched; returning from it re-applies
 * this setting via MainActivity.onResume / onWindowFocusChanged.
 *
 * Persistence follows the BottomBarAutoHide pattern: a small dedicated
 * SharedPreferences file, the live value published as snapshot state so
 * MainActivity and the Settings toggle react the moment it flips
 * (toggle or backup import), with no restart.
 */
object SystemBars {
    /** Live value of the hide-system-bars setting (default OFF). */
    val hidden = mutableStateOf(false)

    @Volatile
    private var loaded = false

    private const val PREFS = "system_bars"
    private const val HIDE_SYSTEM_BARS_KEY = "hide_system_bars_enabled"

    /** Loads the saved value once; later calls are no-ops (the value lives in [hidden]). */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                hidden.value = isEnabled(context)
                loaded = true
            }
        }
        return true
    }

    /** Persisted value, read directly (backup export; first load). */
    fun isEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(HIDE_SYSTEM_BARS_KEY, false)
    } catch (_: Exception) {
        false
    }

    /** Persist and publish; MainActivity recomposes and re-applies at once. */
    fun update(context: Context, value: Boolean) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(HIDE_SYSTEM_BARS_KEY, value).apply()
        } catch (_: Exception) {
            // The live value below still applies for this session.
        }
        hidden.value = value
        loaded = true
    }

    /**
     * Applies the current setting to [activity]'s window. No-op on TV.
     * Safe to call repeatedly (toggle flip, resume, window focus regain,
     * route change): hiding already-hidden / showing already-shown bars
     * is harmless, and re-applying is what restores immersive mode after
     * the player, a dialog, or the keyboard temporarily revealed the bars.
     */
    fun apply(activity: Activity) {
        if (DeviceUtils.isTv(activity)) return
        ensureLoaded(activity)
        val window = activity.window
        // Round 54, item 1: re-assert the colourless navigation bar.
        // SystemBarStyle.auto() turns contrast enforcement ON inside
        // enableEdgeToEdge (activity 1.10.1: auto() nightMode == 0 ->
        // setNavigationBarContrastEnforced(true)), which makes the
        // system paint a translucent scrim behind the 3-button bar;
        // MainActivity forces it off before the first frame and
        // NamaPlayTheme keeps it off, and this keeps it off after the
        // player / dialogs / keyboard have touched the bars. Colour
        // and icon contrast remain the theme's; this only ever writes
        // Transparent + enforcement off.
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hidden.value) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
