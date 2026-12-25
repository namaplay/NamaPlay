package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Round 111 (Worker A) — haptic feedback toggle
 * (Settings → Advanced, phone only, default ON: the app's
 * existing behaviour).
 *
 * Every haptic in the app is triggered through
 * [LocalHapticFeedback] (long-press reorder pickups in the
 * bottom bar / header / Explore tabs / filter pills /
 * Favourites / Settings sections, and the bottom-bar lens
 * candidate tick — there is no Vibrator use anywhere).
 * [ProvideHapticFeedback] therefore wraps that one
 * composition local at the activity root: when the toggle
 * is off, every performHapticFeedback call in the tree is
 * a no-op, including dialogs and sheets composed under the
 * root; when on, calls pass through unchanged. The gate
 * reads the live state at call time, so flipping the toggle
 * (or importing a backup) takes effect immediately, even
 * for a delegate captured before the change.
 */
object HapticFeedbackSettings {
    const val PREFS_NAME = "haptic_feedback"
    private const val KEY_ENABLED = "enabled"
    const val DEFAULT_ENABLED = true

    val enabled = mutableStateOf(DEFAULT_ENABLED)

    @Volatile
    private var loaded = false

    /** Loads the saved value once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    enabled.value = prefs.getBoolean(
                        KEY_ENABLED, DEFAULT_ENABLED
                    )
                } catch (e: Exception) {
                    // Default stands; haptics are a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted value.
        }
        loaded = true
    }

    fun update(context: Context, value: Boolean) {
        enabled.value = value
        persist(context)
    }

    /**
     * Backup import. Null (a backup written before round 111)
     * restores the default (on) — the scroll-to-top pattern:
     * those backups were taken while haptics were always on.
     */
    fun applyImported(context: Context, importedEnabled: Boolean?) {
        enabled.value = importedEnabled ?: DEFAULT_ENABLED
        persist(context)
    }

    /** Pure gate, unit tested: delegate only while enabled. */
    fun shouldPerform(enabled: Boolean): Boolean = enabled
}

/** [HapticFeedback] that delegates only while the toggle is on. */
class GatedHapticFeedback(
    private val delegate: HapticFeedback
) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (HapticFeedbackSettings.shouldPerform(
                HapticFeedbackSettings.enabled.value
            )
        ) {
            delegate.performHapticFeedback(hapticFeedbackType)
        }
    }
}

/**
 * Install the gate at an activity root (MainActivity and the
 * player activity, so no surface can bypass it). Loads the
 * persisted value first, so a cold start already honours it.
 */
@Composable
fun ProvideHapticFeedback(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember(context) { HapticFeedbackSettings.ensureLoaded(context) }
    val delegate = LocalHapticFeedback.current
    val gated = remember(delegate) { GatedHapticFeedback(delegate) }
    CompositionLocalProvider(LocalHapticFeedback provides gated) {
        content()
    }
}
