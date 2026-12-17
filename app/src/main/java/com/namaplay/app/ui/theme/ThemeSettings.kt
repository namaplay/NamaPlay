package com.namaplay.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val primaryColor: Color = defaultPrimaryColor,
    val secondaryColor: Color = defaultSecondaryColor,
    val style: VisualStyle = VisualStyle.DEFAULT,
    /** Arbitrary ARGB colour picked via the colour picker; overrides [primaryColor] when set. */
    val customPrimaryColor: Color? = null,
    /** Arbitrary ARGB colour picked via the colour picker; overrides [secondaryColor] when set. */
    val customSecondaryColor: Color? = null,
    // Round 29 — background tint. Unlike primary/secondary there is no
    // single default swatch: the style's own background differs per style
    // and per light/dark, so a null preset means "the style default" and
    // the row shows the unset dash until the user picks a colour.
    /** Preset swatch pick for the app background tint; null = the style's own background. */
    val backgroundColor: Color? = null,
    /** Arbitrary ARGB colour picked via the colour picker; overrides [backgroundColor] when set. */
    val customBackgroundColor: Color? = null,
    // Round 48, item 3 — fourth theme colour: the card/button surface
    // colour (Jason: «رنگ چهارم … برای کارت ها دکمه ها و تمام موارد
    // مربوطه»). Same nullable pattern as the background tint: the
    // style's own surface differs per style and per light/dark, so a
    // null preset means "the style default" and existing users see no
    // change until they pick. Theme.kt tints surface/surfaceVariant
    // (and the surfaceContainer family + secondaryContainer) from it,
    // which is what cards, tonal/outlined buttons and chips draw with.
    /** Preset swatch pick for the card/button surface tint; null = the style's own surface. */
    val surfaceColor: Color? = null,
    /** Arbitrary ARGB colour picked via the colour picker; overrides [surfaceColor] when set. */
    val customSurfaceColor: Color? = null
)

/** The colour actually applied to the app: a custom pick wins over the preset swatch. */
val ThemeSettings.effectivePrimaryColor: Color get() = customPrimaryColor ?: primaryColor

/** The colour actually applied to the app: a custom pick wins over the preset swatch. */
val ThemeSettings.effectiveSecondaryColor: Color get() = customSecondaryColor ?: secondaryColor

/** The background tint actually applied, if the user picked one;
 * null keeps the style's own background (per style and light/dark). */
val ThemeSettings.effectiveBackgroundColor: Color? get() = customBackgroundColor ?: backgroundColor

/** The card/button surface tint actually applied, if the user picked one;
 * null keeps the style's own surface (per style and light/dark). */
val ThemeSettings.effectiveSurfaceColor: Color? get() = customSurfaceColor ?: surfaceColor

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

/** Round 57, item 9 — the header theme button's cycle order:
 * light → dark → system → light… */
fun ThemeMode.next(): ThemeMode = when (this) {
    ThemeMode.LIGHT -> ThemeMode.DARK
    ThemeMode.DARK -> ThemeMode.SYSTEM
    ThemeMode.SYSTEM -> ThemeMode.LIGHT
}

/**
 * Round 57, item 9 — live theme-mode control for the header theme
 * button, provided by MainApp (MainActivity.kt) from the same
 * themeSettings state that feeds NamaPlayTheme and that
 * ThemeSettingsScreen updates through onThemeSettingsChanged. One
 * source of truth, so the header icon, the applied theme and the
 * Theme settings page can never disagree; [cycle] persists through
 * ThemeManager exactly like a change made in Theme settings.
 * Null outside MainApp (previews) — the button then falls back to
 * ThemeManager + activity recreate, the LanguageIconButton pattern.
 */
class ThemeModeControl(
    val mode: ThemeMode,
    val cycle: () -> Unit
)

val LocalThemeModeControl = compositionLocalOf<ThemeModeControl?> { null }

enum class VisualStyle {
    DEFAULT, GLASS, NEON_GLASS;

    companion object {
        fun fromStored(value: String?): VisualStyle =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}

// Keep the ten positions stable; only the former sixth swatch changes hue.
val colorOptions = listOf(
    Color(0xFF838FDA), Color(0xFFFFD700), Color(0xFF536878), Color(0xFF26AF9C),
    Color(0xFF00D0FF), Color(0xFFFF0097), Color(0xFFFF0303), Color(0xFFB7FF03),
    Color(0xFF4B4F56), Color(0xFF1E3A8A)
)

/** Localized, spoken and visible names in the same order as [colorOptions]. */
val colorOptionNames = listOf(
    com.namaplay.app.R.string.color_periwinkle, com.namaplay.app.R.string.color_gold,
    com.namaplay.app.R.string.color_slate_gray, com.namaplay.app.R.string.color_teal,
    com.namaplay.app.R.string.color_cyan, com.namaplay.app.R.string.color_magenta,
    com.namaplay.app.R.string.color_red, com.namaplay.app.R.string.color_lime,
    com.namaplay.app.R.string.color_graphite, com.namaplay.app.R.string.color_navy
)

val defaultPrimaryColor = colorOptions.first()
val defaultSecondaryColor = colorOptions.first()

// Only used for migration; never offered as a palette choice again.
private val previousSixthColor = Color(0xFFFF0084)

/** Preserve the replacement swatch when upgrading; any other ARGB colour is kept as-is
 * so a custom colour picked in the colour picker survives a save/load round-trip. */
fun supportedThemeColor(color: Color): Color = when {
    color == previousSixthColor -> colorOptions[5]
    else -> color
}

/** Old versions may have saved the sixth swatch by name instead of ARGB. */
private fun storedThemeColor(value: Any?, fallback: Color): Color = when (value) {
    is Int -> supportedThemeColor(Color(value))
    is String -> if (value.trim().equals("pink", ignoreCase = true)) colorOptions[5] else fallback
    else -> fallback
}

/** Called by the preference loader; write normalized ARGBs whenever either saved value changes. */
internal fun normalizeStoredThemeColors(
    storedPrimary: Any?, storedSecondary: Any?, persist: (Int, Int) -> Unit
): Pair<Color, Color> {
    val primary = storedThemeColor(storedPrimary, defaultPrimaryColor)
    val secondary = storedThemeColor(storedSecondary, defaultSecondaryColor)
    if ((storedPrimary != null && storedPrimary != primary.toArgb()) ||
        (storedSecondary != null && storedSecondary != secondary.toArgb())) {
        persist(primary.toArgb(), secondary.toArgb())
    }
    return primary to secondary
}

@Composable
fun rememberThemeSettings(): ThemeSettings {
    return remember { ThemeSettings() }
}