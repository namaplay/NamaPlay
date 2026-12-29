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
    // Fresh install / first launch: neon glass, not the
    // plain default style (Jason's request).
    val style: VisualStyle = VisualStyle.NEON_GLASS,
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
            entries.firstOrNull { it.name == value }
                ?: NEON_GLASS
    }
}

// Keep the ten positions stable. The first swatch is the fresh-install
// default primary accent: indigo (blue-violet, matching the logo, less
// purple than the former periwinkle #838FDA). The fresh secondary is
// the third swatch, slate #536878 — a neutral blue-grey companion, so
// a fresh install's secondary roles/backdrop tint stay calm instead of
// doubling the indigo. Saved choices are NOT rewritten —
// supportedThemeColor keeps any saved ARGB as-is (a saved indigo
// secondary, a saved #838FDA, any custom pick), so existing users keep
// their colours exactly; only an absent primary/secondary key (fresh
// install, or reset-to-defaults) lands on indigo/slate. Rendering
// derives a legible shade per mode/style via readableAccent
// (Theme.kt): raw indigo is 6.1:1 on the light background and 5.4:1 on
// light glass, and is lightened toward white in dark modes until it
// reaches 4.5:1 against background/surface/surfaceVariant; slate is
// lightened the same way in dark glass.
val colorOptions = listOf(
    Color(0xFF4F46E5), Color(0xFFFFD700), Color(0xFF536878), Color(0xFF26AF9C),
    Color(0xFF00D0FF), Color(0xFFFF0097), Color(0xFFFF0303), Color(0xFFB7FF03),
    Color(0xFF4B4F56), Color(0xFF1E3A8A)
)

/** Localized, spoken and visible names in the same order as [colorOptions]. */
val colorOptionNames = listOf(
    com.namaplay.app.R.string.color_indigo, com.namaplay.app.R.string.color_gold,
    com.namaplay.app.R.string.color_slate_gray, com.namaplay.app.R.string.color_teal,
    com.namaplay.app.R.string.color_cyan, com.namaplay.app.R.string.color_magenta,
    com.namaplay.app.R.string.color_red, com.namaplay.app.R.string.color_lime,
    com.namaplay.app.R.string.color_graphite, com.namaplay.app.R.string.color_navy
)

val defaultPrimaryColor = colorOptions.first()
// Fresh secondary only: slate #536878 (third swatch). A saved
// secondary ARGB is preserved unchanged by normalizeStoredThemeColors.
val defaultSecondaryColor = colorOptions[2]

// Only used for migration; never offered as a palette choice again.
private val previousSixthColor = Color(0xFFFF0084)

/** Preserve the replacement swatch when upgrading; any other ARGB colour is kept as-is
 * so a custom colour picked in the colour picker survives a save/load round-trip. */
fun supportedThemeColor(color: Color): Color = when {
    color == previousSixthColor -> colorOptions[5]
    else -> color
}

/**
 * Old versions may have saved the sixth swatch by name instead
 * of ARGB. The raw preference value is read untyped (see
 * ThemeManager): a value stored under another type by an
 * older/buggy writer must degrade to the fallback, never
 * throw ClassCastException out of the first composition.
 * A fully transparent colour is not a pick any picker can
 * make — it is the old "unset" 0 leaking through — so it
 * also resolves to the fallback instead of an invisible UI.
 */
private fun storedThemeColor(value: Any?, fallback: Color): Color = when (value) {
    is Int -> if (value ushr 24 == 0) fallback
        else supportedThemeColor(Color(value))
    is Long -> if (value in Int.MIN_VALUE..Int.MAX_VALUE) {
        storedThemeColor(value.toInt(), fallback)
    } else {
        fallback
    }
    is String -> if (value.trim().equals("pink", ignoreCase = true)) colorOptions[5] else fallback
    else -> fallback
}

/**
 * A nullable stored colour (custom/background/surface picks):
 * absent, wrong-typed or fully transparent means "no pick",
 * exactly like a missing key. Same raw-value rule as
 * [storedThemeColor] — the typed getInt these used to read
 * through threw on a legacy string value.
 */
internal fun storedOptionalThemeColor(value: Any?): Color? = when (value) {
    is Int -> if (value ushr 24 == 0) null
        else supportedThemeColor(Color(value))
    is Long -> if (value in Int.MIN_VALUE..Int.MAX_VALUE) {
        storedOptionalThemeColor(value.toInt())
    } else {
        null
    }
    else -> null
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