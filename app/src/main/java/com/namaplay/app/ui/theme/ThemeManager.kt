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
        val themeModeStr = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = try {
            ThemeMode.valueOf(themeModeStr)
        } catch (e: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }
        
        // getInt throws for older string-based selections. Read the raw values
        // so both an old ARGB and an old color name can be normalized in place.
        val stored = prefs.all
        val (primary, secondary) = normalizeStoredThemeColors(
            stored["primary_color"], stored["secondary_color"]
        ) { primaryArgb, secondaryArgb ->
            prefs.edit {
                putInt("primary_color", primaryArgb)
                putInt("secondary_color", secondaryArgb)
            }
        }
        return ThemeSettings(
            themeMode = themeMode,
            primaryColor = primary,
            secondaryColor = secondary,
            style = VisualStyle.fromStored(prefs.getString("visual_style", null)),
            customPrimaryColor = storedCustomColor("custom_primary_color"),
            customSecondaryColor = storedCustomColor("custom_secondary_color"),
            backgroundColor = storedCustomColor("background_color"),
            customBackgroundColor = storedCustomColor("custom_background_color"),
            surfaceColor = storedCustomColor("surface_color"),
            customSurfaceColor = storedCustomColor("custom_surface_color")
        )
    }

    /** A custom picker colour is stored as a raw ARGB int; absent means "no custom colour". */
    private fun storedCustomColor(key: String): Color? =
        if (prefs.contains(key)) supportedThemeColor(Color(prefs.getInt(key, 0))) else null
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