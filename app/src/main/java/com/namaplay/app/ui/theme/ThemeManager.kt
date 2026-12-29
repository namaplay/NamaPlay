package com.namaplay.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit

class ThemeManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)
    
    fun saveThemeSettings(settings: ThemeSettings) {
        prefs.edit {
            putString("theme_mode", settings.themeMode.name)
            putInt("primary_color", supportedThemeColor(settings.primaryColor).toArgb())
            putInt("secondary_color", supportedThemeColor(settings.secondaryColor).toArgb())
            putString("visual_style", settings.style.name)
            // Custom picker colours are arbitrary ARGB; a missing key means "no custom colour".
            settings.customPrimaryColor?.let { putInt("custom_primary_color", it.toArgb()) }
                ?: remove("custom_primary_color")
            settings.customSecondaryColor?.let { putInt("custom_secondary_color", it.toArgb()) }
                ?: remove("custom_secondary_color")
            // Round 29 — background tint: both the preset pick and the custom
            // pick are nullable; a missing key means "the style default".
            settings.backgroundColor?.let { putInt("background_color", supportedThemeColor(it).toArgb()) }
                ?: remove("background_color")
            settings.customBackgroundColor?.let { putInt("custom_background_color", it.toArgb()) }
                ?: remove("custom_background_color")
            // Round 48, item 3 — card/button surface colour: same nullable
            // pattern; a missing key means "the style default surface".
            settings.surfaceColor?.let { putInt("surface_color", supportedThemeColor(it).toArgb()) }
                ?: remove("surface_color")
            settings.customSurfaceColor?.let { putInt("custom_surface_color", it.toArgb()) }
                ?: remove("custom_surface_color")
        }
    }
    
    fun loadThemeSettings(): ThemeSettings {
        // Every value is read raw from the preference map,
        // never through a typed getter: getString/getInt
        // throw ClassCastException when an older/buggy writer
        // stored the key under another type (the primary/
        // secondary colours already had this guard for the
        // old string-based selections; theme mode, style and
        // the custom/background/surface colours did not, and
        // this load runs in the first composition — a throw
        // here is a crash loop no setting can fix). A
        // wrong-typed or unknown value degrades to that
        // field's default, per field, so one bad key never
        // discards the rest of the saved theme.
        val stored = try {
            prefs.all
        } catch (_: Exception) {
            emptyMap<String, Any?>()
        }
        val themeMode = ThemeMode.entries.firstOrNull {
            it.name == stored["theme_mode"]
        } ?: ThemeMode.SYSTEM
        val (primary, secondary) = normalizeStoredThemeColors(
            stored["primary_color"], stored["secondary_color"]
        ) { primaryArgb, secondaryArgb ->
            try {
                prefs.edit {
                    putInt("primary_color", primaryArgb)
                    putInt("secondary_color", secondaryArgb)
                }
            } catch (_: Exception) {
                // The normalized colours still apply this run.
            }
        }
        return ThemeSettings(
            themeMode = themeMode,
            primaryColor = primary,
            secondaryColor = secondary,
            style = VisualStyle.fromStored(stored["visual_style"] as? String),
            customPrimaryColor = storedOptionalThemeColor(stored["custom_primary_color"]),
            customSecondaryColor = storedOptionalThemeColor(stored["custom_secondary_color"]),
            backgroundColor = storedOptionalThemeColor(stored["background_color"]),
            customBackgroundColor = storedOptionalThemeColor(stored["custom_background_color"]),
            surfaceColor = storedOptionalThemeColor(stored["surface_color"]),
            customSurfaceColor = storedOptionalThemeColor(stored["custom_surface_color"])
        )
    }
}

@Composable
fun rememberThemeManager(): ThemeManager {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember { ThemeManager(context) }
}

@Composable
fun rememberAppThemeSettings(): MutableState<ThemeSettings> {
    val themeManager = rememberThemeManager()
    val settings = remember { mutableStateOf(themeManager.loadThemeSettings()) }
    return settings
}