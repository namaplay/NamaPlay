package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * App-wide UI font size (Small / Default / Large / Extra large).
 *
 * This is the size of the app's own interface text — NOT the font family
 * (FontSettings / FontManager) and NOT the subtitle size (SubtitleSettings,
 * applied separately as a fixed px size to media3's SubtitleView in
 * PlayerView.applySubtitleSettings, so it is unaffected by this scale).
 *
 * Applied as a multiplier on the system font scale through the Density
 * provided by NamaPlayTheme, so every .sp value in the app scales:
 * Material typography and hardcoded sizes alike.
 */
enum class AppFontSize(val scale: Float) {
    SMALL(0.85f),
    DEFAULT(1.0f),
    LARGE(1.15f),
    EXTRA_LARGE(1.3f);

    companion object {
        /** Unknown saved values safely become DEFAULT instead of crashing. */
        fun fromStoredValue(value: String?): AppFontSize =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Process-wide holder for the current size.
 *
 * MainActivity is deliberately not involved: NamaPlayTheme reads this state,
 * so changing the size recomposes the whole themed tree in both activities
 * (MainActivity and VideoPlayerActivity) with no restart, and
 * FontSettingsScreen updates it right after persisting.
 */
object AppFontSizeState {
    val current = mutableStateOf(AppFontSize.DEFAULT)

    @Volatile
    private var loaded = false

    /** Loads the saved value once; later calls are no-ops (the value lives in [current]). */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                current.value = StorageUtils.getAppFontSize(context)
                loaded = true
            }
        }
        return true
    }

    /** Persist and publish; every NamaPlayTheme reader recomposes immediately. */
    fun update(context: Context, size: AppFontSize) {
        StorageUtils.setAppFontSize(context, size)
        current.value = size
        loaded = true
    }
}

/** Reactive read of the current app font size; loads the saved value once. */
@Composable
fun rememberAppFontSize(): State<AppFontSize> {
    val context = androidx.compose.ui.platform.LocalContext.current
    remember(context) { AppFontSizeState.ensureLoaded(context) }
    return AppFontSizeState.current
}
