package com.namaplay.app.ui.theme

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.utils.CustomBackgroundSettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils

// Set of Material typography styles to start with.
// Round 110: letterSpacing is 0 in EVERY style. Material's
// default tracking (0.5sp body/label, 0.1-0.4sp elsewhere)
// breaks Persian/Arabic letter joining, and any style here
// may render Persian text (fa UI, or Persian titles inside
// the en UI), so no style may carry tracking.
// Round 55: [familiesByWeight] holds combined primary+fallback families
// (other script's selected font chained behind the app-language font);
// each style uses the chain built at its own weight so real
// Medium/SemiBold files keep rendering. Null = single family as before.
fun appTypography(
    fontFamily: FontFamily?,
    familiesByWeight: Map<Int, FontFamily>? = null
): androidx.compose.material3.Typography {
    fun family(weight: Int): FontFamily =
        familiesByWeight?.get(weight) ?: fontFamily ?: FontFamily.Default
    return androidx.compose.material3.Typography(
        displayLarge = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = 0.sp
        ),
        displayMedium = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = 0.sp
        ),
        displaySmall = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        bodySmall = TextStyle(
            fontFamily = family(400),
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = family(600),
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = family(600),
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = family(600),
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = family(600),
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = family(600),
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = family(500),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        labelLarge = TextStyle(
            fontFamily = family(500),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        labelMedium = TextStyle(
            fontFamily = family(500),
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        labelSmall = TextStyle(
            fontFamily = family(500),
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        )
    )
}

/** Black/white contrast is equal at luminance ~0.179; choose the stronger side. */
fun contrastingOn(color: Color): Color =
    if (color.luminance() > 0.179f) Color.Black else Color.White

/** Contrast against what is actually visible after a translucent selection fill
 * and themed surface are composited (not against the accent in isolation). */
fun contrastingOver(fill: Color, surface: Color, background: Color): Color =
    contrastingOn(fill.compositeOver(surface.compositeOver(background)))

fun contrastRatio(foreground: Color, background: Color): Float {
    val light = maxOf(foreground.luminance(), background.luminance())
    val dark = minOf(foreground.luminance(), background.luminance())
    return (light + 0.05f) / (dark + 0.05f)
}

/** Blend a user-picked background hue into the style background.
 * The pick keeps its hue, but the result is always pulled back into the
 * current theme mode's luminance family (dark: luminance <= ~0.30, light:
 * >= ~0.55), because onBackground/onSurface are fixed white in dark mode
 * and near-black in light mode — a free pick that flipped the family would
 * make body text unreadable. The pick is forced opaque: the theme model
 * stores opaque ARGB, and a translucent scheme background would leak
 * whatever sits behind the window. */
fun backgroundTint(base: Color, picked: Color, dark: Boolean): Color {
    var result = lerp(base, picked.copy(alpha = 1f), 0.55f)
    var guard = 0
    while (dark && result.luminance() > 0.30f && guard++ < 12) result = lerp(result, Color.Black, 0.3f)
    while (!dark && result.luminance() < 0.55f && guard++ < 12) result = lerp(result, Color.White, 0.3f)
    return result
}

/** Round 48, item 3 — blend a user-picked card/button colour into a style
 * surface. Same idea as [backgroundTint] but a stronger blend (0.70): the
 * pick is meant to visibly colour cards, buttons and chips, not just hint
 * at a hue. The result is pulled back into the current mode's luminance
 * family — dark: luminance <= ~0.14, light: >= ~0.50 — because
 * onSurface/onSurfaceVariant are fixed per mode/style (white /
 * #C7D0DE in DEFAULT dark, #E0E5F2 in glass dark, #1C1B1F / slate
 * in light): at the dark ceiling white text is still
 * ~5.5:1 and variant text ~4.4:1, at the light floor dark text is ~8.7:1
 * and variant text ~4.8:1, for ANY pick including pure white/black/yellow
 * (verified for all ten presets + extremes in SurfaceColorTest).
 * The base surface's alpha is preserved exactly, so in the glass styles
 * the tinted surface stays just as translucent as the style surface it
 * replaces, and in DEFAULT it stays opaque. */
fun surfaceTint(base: Color, picked: Color, dark: Boolean): Color {
    var result = lerp(base.copy(alpha = 1f), picked.copy(alpha = 1f), 0.70f)
    var guard = 0
    while (dark && result.luminance() > 0.14f && guard++ < 12) result = lerp(result, Color.Black, 0.3f)
    while (!dark && result.luminance() < 0.50f && guard++ < 12) result = lerp(result, Color.White, 0.3f)
    return result.copy(alpha = base.alpha)
}

/** Keep the saved hue but make primary *text* legible on every app surface. */
fun readableAccent(selected: Color, dark: Boolean, surfaces: List<Color>): Color {
    val target = if (dark) Color.White else Color.Black
    for (step in 0..100) {
        val candidate = lerp(selected, target, step / 100f)
        if (surfaces.all { contrastRatio(candidate, it) >= 4.5f }) return candidate
    }
    return target
}

/**
 * The style's own palette before any user tint/pick: background,
 * surface, surfaceVariant and the variant text colour, plus the
 * neutral outline pair where the style defines one.
 *
 * DEFAULT is a neutral slate family (blue channel >= green >= red
 * throughout — no lavender cast): dark #0B0E13 / #1C2534 / #2A3548
 * with #C7D0DE variant text, light #F7F9FC / #FFFFFF / #E9EEF5 with
 * #475569 variant text, outlines #475569/#2E3A4D (dark) and
 * #94A3B8/#D9E1EC (light). It replaces the old flat greys
 * (#121212/#1E1E1E/#2D2D2D, #FFFBFE/#FFFBFE/#E7E0EC) and the
 * Material baseline outline pair, whose lavender leaked into every
 * outlined component. Glass and Neon Glass palettes are unchanged
 * (translucent surfaces, their own variant text, no outline override
 * — the Material outline they have always rendered with stays).
 * A user-picked background/surface colour still tints these bases
 * exactly as before (backgroundTint/surfaceTint), and saved
 * primary/secondary choices are untouched by this palette.
 */
internal data class StylePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color?,
    val outlineVariant: Color?
)

internal fun stylePalette(style: VisualStyle, dark: Boolean): StylePalette = when {
    dark && style == VisualStyle.DEFAULT -> StylePalette(
        background = Color(0xFF0B0E13),
        surface = Color(0xFF1C2534),
        surfaceVariant = Color(0xFF2A3548),
        onSurfaceVariant = Color(0xFFC7D0DE),
        outline = Color(0xFF475569),
        outlineVariant = Color(0xFF2E3A4D)
    )
    dark && style == VisualStyle.GLASS -> StylePalette(
        background = Color(0xFF101624),
        surface = Color(0x47273249),
        surfaceVariant = Color(0x52384560),
        onSurfaceVariant = Color(0xFFE0E5F2),
        outline = null,
        outlineVariant = null
    )
    dark -> StylePalette( // NEON_GLASS
        background = Color(0xFF060919),
        surface = Color(0x47142039),
        surfaceVariant = Color(0x521C2A49),
        onSurfaceVariant = Color(0xFFE0E5F2),
        outline = null,
        outlineVariant = null
    )
    style == VisualStyle.GLASS -> StylePalette(
        background = Color(0xFFE5EEFA),
        surface = Color(0x52F7FAFF),
        surfaceVariant = Color(0x5CDAE7F5),
        onSurfaceVariant = Color(0xFF3E475A),
        outline = null,
        outlineVariant = null
    )
    style == VisualStyle.NEON_GLASS -> StylePalette(
        // Pale periwinkle, not the old default white.
        background = Color(0xFFEAF0FF),
        surface = Color(0x52F2F5FF),
        surfaceVariant = Color(0x5CDCE3F9),
        onSurfaceVariant = Color(0xFF39415A),
        outline = null,
        outlineVariant = null
    )
    else -> StylePalette( // DEFAULT light
        background = Color(0xFFF7F9FC),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE9EEF5),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFF94A3B8),
        outlineVariant = Color(0xFFD9E1EC)
    )
}

/**
 * The surfaceContainer family (+ surfaceBright/Dim and the neutral
 * secondaryContainer) derived from the resolved background/surface/
 * surfaceVariant, so containers always belong to the same family as
 * the surfaces around them. Material's baseline defaults for these
 * roles are fixed lavender tones that ignore the scheme surface —
 * in DEFAULT they leaked a purple cast into sheets, menus,
 * search bars and tonal buttons sitting on the neutral slate
 * surfaces. Deriving them here fixes that in DEFAULT; in the glass
 * styles these are the exact derivations round 48 already applied
 * (glass alpha preserved), so Glass/Neon rendering is unchanged.
 * secondaryContainer is the surfaceVariant itself (neutral in
 * DEFAULT, the picked tint when a surface colour is picked); the
 * glass styles override it to transparent in NamaPlayTheme
 * (round 11: no selected-state fill in glass).
 */
internal data class DerivedContainerColors(
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val surfaceBright: Color,
    val surfaceDim: Color,
    val secondaryContainer: Color
)

/**
 * A lerp result pinned to the 8-bit ARGB step it renders at.
 * Compose colours are floats, so a raw lerp of two 8-bit palette
 * colours lands between steps (e.g. 22.05/255); quantizing makes
 * the derived container exactly the slate step it displays as,
 * instead of a float neighbour of it. Alpha is restored by the
 * caller, so glass translucency stays exact.
 */
private fun Color.quantizedToArgbStep(): Color = Color(toArgb())

internal fun derivedContainerColors(
    background: Color,
    surface: Color,
    surfaceVariant: Color,
    dark: Boolean
): DerivedContainerColors = DerivedContainerColors(
    surfaceContainerLowest = lerp(surface, background, 0.35f)
        .quantizedToArgbStep().copy(alpha = surface.alpha),
    surfaceContainerLow = lerp(surface, background, 0.18f)
        .quantizedToArgbStep().copy(alpha = surface.alpha),
    surfaceContainer = surface,
    surfaceContainerHigh = surfaceVariant,
    surfaceContainerHighest = lerp(
        surfaceVariant, if (dark) Color.White else Color.Black, 0.08f)
        .quantizedToArgbStep().copy(alpha = surfaceVariant.alpha),
    surfaceBright = surfaceVariant,
    surfaceDim = lerp(surface, background, 0.5f)
        .quantizedToArgbStep().copy(alpha = surface.alpha),
    secondaryContainer = surfaceVariant
)

@Composable
fun NamaPlayTheme(
    themeSettings: ThemeSettings = ThemeSettings(),
    fontSettings: FontSettings = FontSettings(),
    // Keep the player video unoccluded; it only needs the scheme and visual-style local.
    showStyleBackdrop: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    // Round 8: Neon Glass no longer forces dark. It respects themeMode
    // (LIGHT / DARK / SYSTEM) like every other style; the light Neon
    // palette is defined below (background / surface / surfaceVariant).
    val darkTheme = when (themeSettings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    
    // Recreate on locale toggle; no sizes/line heights/letter spacing change.
    val fontFamily = FontManager.loadFontFamily(context, fontSettings,
        LanguageUtils.getSavedLanguage(context))
    // Round 55: when the other script also has a selected font, these
    // are combined primary+fallback families per weight (Persian text
    // in English UI uses the selected Persian font, and vice versa);
    // null keeps the single-family typography exactly as before.
    val familiesByWeight = FontManager.loadCombinedFamiliesByWeight(
        context, fontSettings, LanguageUtils.getSavedLanguage(context))

    // App-wide UI font size (Settings -> Font settings): a multiplier on the
    // *system* font scale, applied through Density so every .sp value in the
    // app scales — Material typography and hardcoded sizes alike. Read from
    // configuration.fontScale, not LocalDensity, so a nested NamaPlayTheme
    // can never multiply the scale twice. Read reactively: changing the size
    // recomposes the whole tree with no restart. Subtitles are unaffected:
    // media3 SubtitleView uses a fixed px size from SubtitleSettings
    // (PlayerView.applySubtitleSettings), not Compose density.
    // Round 110: shared with the window-surface wrappers
    // (ScaledWindowSurfaces), which re-apply this density
    // inside dialog/menu/sheet windows.
    val scaledDensity = rememberAppScaledDensity()
    
    // The colour scheme is always derived from the user's selected primary
    // colour (including the first, default swatch).
    //
    // NOTE: previously, picking the default colour fell through to Android 12+
    // dynamic (wallpaper-based) colours, which made the "Default theme" option
    // look random / broken. The dynamic branch has been removed so the default
    // theme is now deterministic and matches the app's brand colour.
    val style = themeSettings.style
    // Round 8 — glass is translucent now, not solid: the StyleBackdrop
    // gradient/glow shows through the surface, which is what makes a card
    // read as frosted glass instead of a solid navy/white slab. Alphas are
    // absolute (0x59 = 35%, 0x66 = 40%, 0x73 = 45%); the RGB hues are the
    // same as before so readableAccent() behaviour is unchanged.
    // DEFAULT is byte-for-byte untouched (opaque, as before).
    // Composites over the background (worst case, no glow underneath):
    //  dark Glass surface  #182031, variant #20293C — white text ~15:1, variant text ~11:1
    //  dark Neon  surface  #0B1124, variant #0F162C — white text ~16:1
    //  light Glass surface #ECF2FC, variant #E0EBF8 — #1C1B1F text ~14:1, variant text ~7.7:1
    //  light Neon  surface #EEF3FF, variant #E3EBFC — #1C1B1F text ~15:1, variant text ~8.4:1
    // (Ratios hand-computed from the composites; see glassBorder note on glow.)
    // Round 29 — the style's own background, before any user tint.
    // A user-picked background colour tints this base (see backgroundTint):
    // the pick's hue shows through, but the result always keeps the current
    // theme mode's luminance family (dark stays dark, light stays light), so
    // the fixed onBackground/onSurface text colours stay legible. In the
    // glass styles the translucent surfaces sit over this background, so the
    // tint flows through the whole frosted look via the StyleBackdrop
    // gradient (built from colors.background) instead of breaking it.
    // The style palettes live in stylePalette() above: DEFAULT is
    // the neutral slate family, Glass/Neon are unchanged.
    val palette = stylePalette(style, darkTheme)
    val styleBackground = palette.background
    // Round 75, item 6: a custom background image, while on,
    // replaces the custom background colour (the saved colour is
    // kept untouched and returns when the image is removed), so
    // the scheme background — scrims, bars, fallback — is the
    // style's own while the image shows. Default off: unchanged.
    remember(context) { CustomBackgroundSettings.ensureLoaded(context) }
    val customBackgroundActive = CustomBackgroundSettings.isActive
    val background = if (customBackgroundActive) styleBackground
        else themeSettings.effectiveBackgroundColor?.let {
            backgroundTint(styleBackground, it, darkTheme)
        } ?: styleBackground
    // Round 48, item 4 — more glass app-wide (Jason: «میزان شیشه ای بودن
    // رابط کاربری در تمام برنامه بیشتر و بهتر شود»): the bare glass
    // surface alphas drop again — dark surface 0x59 (35%) -> 0x47 (28%),
    // light surface 0x66 (40%) -> 0x52 (32%), dark variant 0x66 -> 0x52,
    // light variant 0x73 (45%) -> 0x5C (36%). Surfaces that draw with the
    // bare scheme colour (rows, fields, panels that bypass glassFill)
    // get glassier in one place; the floored surfaces move with their
    // floors in GlassSurfaces.kt (cards 0.45 -> 0.36, chrome pills/chips
    // 0.60 -> 0.55, dialogs/menus/sheets 0.78 -> 0.68). The RGB hues are
    // unchanged, and the StyleBackdrop below gets stronger variation so
    // there is more for the extra transparency to reveal. DEFAULT is
    // byte-for-byte untouched (opaque, as before).
    val styleSurface = palette.surface
    val styleSurfaceVariant = palette.surfaceVariant
    // Round 48, item 3 — the fourth theme colour tints the surfaces
    // themselves, so it reaches everything that draws with them: cards
    // (GlassCard/glassFill), outlined/tonal buttons, chips/pills
    // (chromePillColor/glassFilterChipColors), dialogs, menus and sheets
    // (glassDialogColor) — in DEFAULT as an opaque tint, in the glass
    // styles as a tint of the translucent glass fill (surfaceTint keeps
    // the style alpha). No pick = the style surfaces exactly as before.
    val pickedSurfaceColor = themeSettings.effectiveSurfaceColor
    val surface = pickedSurfaceColor?.let { surfaceTint(styleSurface, it, darkTheme) }
        ?: styleSurface
    val surfaceVariant = pickedSurfaceColor?.let {
        surfaceTint(styleSurfaceVariant, it, darkTheme)
    } ?: styleSurfaceVariant
    // Persist the actual swatch; derive a legible shade only for rendering text and controls.
    // A custom picker colour overrides the preset swatch when one is set.
    val primary = readableAccent(themeSettings.effectivePrimaryColor, darkTheme,
        listOf(background, surface, surfaceVariant))
    val secondary = if (style == VisualStyle.DEFAULT) primary else readableAccent(
        themeSettings.effectiveSecondaryColor, darkTheme, listOf(background, surface, surfaceVariant))
    val baseColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = contrastingOn(primary),
            primaryContainer = primary.copy(alpha = 0.30f),
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = contrastingOn(secondary),
            tertiary = Pink80,
            background = background,
            surface = surface,
            surfaceVariant = surfaceVariant,
            onTertiary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White,
            // DEFAULT: neutral #C7D0DE; glass styles keep #E0E5F2.
            onSurfaceVariant = palette.onSurfaceVariant
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = contrastingOn(primary),
            primaryContainer = primary.copy(alpha = 0.20f),
            onPrimaryContainer = Color(0xFF1C1B1F),
            secondary = secondary,
            onSecondary = contrastingOn(secondary),
            tertiary = Pink40,
            background = background,
            surface = surface,
            surfaceVariant = surfaceVariant,
            onTertiary = Color.White,
            onBackground = Color(0xFF1C1B1F),
            onSurface = Color(0xFF1C1B1F),
            // Per style (stylePalette): DEFAULT neutral slate
            // #475569, Glass #3E475A, Neon #39415A (round 8: its own
            // dark slate-blue, ~8.4:1 on the composited #E3EBFC
            // variant surface). No light-grey text on white anywhere.
            onSurfaceVariant = palette.onSurfaceVariant
        )
    }
    // Round 11 — no highlight/selected-state fill in glass styles (Jason:
    // highlights removed completely, not softened). primaryContainer
    // (dark 0.30 / light 0.20 alpha) and secondaryContainer are the solid
    // selected fills on playlist/episode/detail cards and option buttons;
    // in glass they become transparent, so those cards are just the
    // uniform translucent glass fill with the faint border — selection is
    // shown by text/icon colour, not a fill. DEFAULT keeps its
    // primaryContainer exactly as set above.
    // Round 48, items 3+4 — the surfaceContainer family. Material's
    // defaults for these are fixed opaque tones that ignore the scheme
    // surface, so any component drawing with them (sheet/menu/search-bar
    // defaults, tonal surfaces) stayed an opaque slab in the glass styles
    // and ignored a picked card colour in every style. They are derived
    // from the (possibly tinted) surface/variant — glass alpha included
    // (derivedContainerColors). DEFAULT now derives them too: the
    // Material baseline containers are lavender tones, which leaked a
    // purple cast onto DEFAULT's neutral slate surfaces, and the same
    // leak applied to secondaryContainer (tonal buttons, selected
    // chips) and the outline pair. So in DEFAULT the containers and
    // secondaryContainer are neutral derivations of the slate palette
    // (or of the picked surface tint, as before) and outline/
    // outlineVariant take the palette's neutral pair. Glass/Neon are
    // unchanged: same container derivations as round 48, transparent
    // secondaryContainer (round 11) unless a surface colour is picked,
    // and no outline override. primaryContainer is deliberately NOT
    // retinted: it is selection/highlight state, not card surface.
    val containers = derivedContainerColors(
        background, surface, surfaceVariant, darkTheme)
    val colorScheme = baseColorScheme.copy(
        primaryContainer = if (style == VisualStyle.DEFAULT)
            baseColorScheme.primaryContainer else Color.Transparent,
        secondaryContainer = when {
            style == VisualStyle.DEFAULT || pickedSurfaceColor != null ->
                containers.secondaryContainer
            else -> Color.Transparent
        },
        onSecondaryContainer =
            if (style == VisualStyle.DEFAULT || pickedSurfaceColor != null)
                baseColorScheme.onSurface
            else baseColorScheme.onSecondaryContainer,
        outline = palette.outline ?: baseColorScheme.outline,
        outlineVariant = palette.outlineVariant
            ?: baseColorScheme.outlineVariant,
        surfaceContainerLowest = containers.surfaceContainerLowest,
        surfaceContainerLow = containers.surfaceContainerLow,
        surfaceContainer = containers.surfaceContainer,
        surfaceContainerHigh = containers.surfaceContainerHigh,
        surfaceContainerHighest = containers.surfaceContainerHighest,
        surfaceBright = containers.surfaceBright,
        surfaceDim = containers.surfaceDim
    )

    // Round 59, item 7 — user-picked font (text) colour. Unset (null)
    // keeps the scheme above exactly. When picked, the text roles
    // (onBackground / onSurface, the softened onSurfaceVariant, and
    // the container text roles that sit on surface-like fills) take
    // the pick's legible shade for the current mode/surfaces
    // (FontManager.readableFontColor: hue kept, >= 4.5:1 against
    // background, surface, surfaceVariant and the primaryContainer
    // composite — glass translucency composited over the background),
    // so DEFAULT and both glass styles stay readable for any pick.
    // onSecondaryContainer follows in every style: its container is
    // now always the surfaceVariant derivation (neutral in DEFAULT,
    // picked tint, or transparent glass), never a Material baseline
    // tone. Accent/error roles and the background itself are
    // untouched, so system bars and the StyleBackdrop are unaffected.
    val themedColorScheme = FontManager.fontColor(fontSettings)?.let { picked ->
        val textSurfaces = listOf(
            background,
            surface.compositeOver(background),
            surfaceVariant.compositeOver(background),
            colorScheme.primaryContainer
                .compositeOver(surface.compositeOver(background))
        )
        val readable = FontManager.readableFontColor(picked, darkTheme, textSurfaces)
        // Round 76, item 6: container text derives against its
        // own container (composited over the surface it sits on),
        // not the global shade — a black pick stays exact black
        // on a light container instead of the pale grey the dark
        // background forces, and a white pick stays exact white
        // on a dark container in light mode.
        val surfaceComposite = surface.compositeOver(background)
        colorScheme.copy(
            onBackground = readable,
            onSurface = readable,
            onSurfaceVariant = FontManager.fontColorVariant(
                readable, background, textSurfaces
            ),
            onPrimaryContainer = FontManager.readableFontColorOn(
                picked,
                colorScheme.primaryContainer.compositeOver(surfaceComposite)
            ),
            onSecondaryContainer = FontManager.readableFontColorOn(
                picked,
                colorScheme.secondaryContainer
                    .compositeOver(surfaceComposite)
            )
        )
    } ?: colorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Round 39, Bug 1 — NamaPlayTheme is the single owner of both
            // system bars, driven by the RESOLVED dark/light state
            // (darkTheme above: SYSTEM resolves via isSystemInDarkTheme(),
            // explicit LIGHT/DARK win). Both bars take colorScheme.background
            // — the colour actually rendered behind the content, including
            // the style's own background and the user's background tint —
            // so the bars match the app in every mode and style. The old
            // code only set the status bar, and in DEFAULT it used the
            // primary (a periwinkle status bar over the app background);
            // the navigation bar was never set here at all, and
            // MainActivity's Accompanist writer (now removed) forced both
            // bars transparent with dark icons whenever the mode was not
            // DARK — i.e. also in SYSTEM on a dark phone — leaving the nav
            // bar showing the Light parent theme's white window background.
            // Icon contrast follows the same resolved background:
            // backgroundTint() keeps dark backgrounds at luminance <= ~0.30
            // and light ones at >= ~0.55, so the 0.5 threshold below sits
            // safely between the two families in every style. On Android 15+
            // (this app targets SDK 36) setStatusBarColor has no effect and
            // the bars are transparent — the colour then comes from the
            // full-screen Scaffold container / StyleBackdrop drawn behind
            // them, which is this same background — but the appearance
            // flags below are still what decide icon contrast there, and
            // setNavigationBarColor still affects 3-button navigation.
            //
            // Round 53, item 1 — the navigation bar is colourless
            // (Jason: «Navigation bar بدون رنگ بشود»): transparent, with
            // contrast enforcement off so the system adds no scrim behind
            // gesture / 3-button navigation either. The status bar keeps
            // the resolved background colour exactly as round 39 left it.
            // Icon contrast for both bars still follows the resolved
            // background luminance below.
            //
            // Round 54, item 1 — round 53 was not enough on Jason's A26
            // («نوار ناوبری هنوز بدون رنگ نمیشه»): the Scaffold still
            // reserved the navigation-bar inset, so no content ever drew
            // behind the transparent bar and the flat background behind
            // it looked exactly like the old painted strip; and
            // SystemBarStyle.auto() had quietly turned contrast
            // enforcement ON inside enableEdgeToEdge (see MainActivity).
            // Content now extends behind the bar (MainActivity Scaffold
            // insets + bottomBarClearance() scroll clearance), contrast
            // enforcement is forced off before the first frame and
            // re-asserted here and in SystemBars.apply, and the window
            // background itself is painted with the resolved background
            // below — the parent theme is a Light theme, so any pixel
            // the content does not cover (first frame, navigation
            // transition, behind the bar on a screen whose content is
            // shorter than the viewport) would otherwise show its white
            // window background as a strip. What shows through the bar
            // is now, in order: the scrolling content itself, the glass
            // StyleBackdrop gradient / DEFAULT Scaffold container, and
            // this window background — all theme colours, never a
            // system scrim and never white.
            val barColor = colorScheme.background
            val lightBars = barColor.luminance() > 0.5f
            window.setBackgroundDrawable(ColorDrawable(barColor.toArgb()))
            window.statusBarColor = barColor.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    // Round 47, item 3: AppShapes puts the Material components that read
    // their shape from the theme (menus, chips, text fields, sheets) on
    // the same corner scale as the hand-built cards/dialogs/pills — see
    // AppShapes.kt. Without it they fell back to the Material defaults
    // (4/8/28dp) and their corners disagreed with every surface around
    // them, most visibly the 4dp menu under its 12dp glass border.
    MaterialTheme(colorScheme = themedColorScheme,
        typography = appTypography(fontFamily, familiesByWeight),
        shapes = AppShapes) {
        // Both setContent activities use this theme. Supply the background's content
        // color without drawing a new layer over the glass backdrop or player video.
        CompositionLocalProvider(
            LocalVisualStyle provides style,
            LocalContentColor provides themedColorScheme.onBackground,
            LocalIndication provides remember(themedColorScheme.onSurface) {
                SoftPressIndication(themedColorScheme.onSurface)
            },
            LocalDensity provides scaledDensity
        ) {
            when {
                // Round 75, item 6: the custom image is the
                // backdrop in every style (dim/blur layer over it
                // for readability). Glass surfaces stay translucent
                // over it; DEFAULT cards stay opaque. The player
                // (showStyleBackdrop = false) never gets it.
                customBackgroundActive && showStyleBackdrop ->
                    Box(
                        Modifier.fillMaxSize()
                            .background(themedColorScheme.background)
                    ) {
                        CustomBackgroundLayer(
                            scrimColor = themedColorScheme.background
                        )
                        content()
                    }
                style == VisualStyle.DEFAULT || !showStyleBackdrop -> content()
                else -> StyleBackdrop(style, content)
            }
        }
    }
}

/** A single blurred accent layer, never a per-card backdrop blur. No blur on TV/low-RAM/API <31.
 * Round 8: the gradient/glow are built only from [MaterialTheme.colorScheme]
 * values, so in light Neon they are tints of the pale light background —
 * no dark gradient can leak into light mode. The Neon pulse is capped at
 * 0.20 (was 0.26): surfaces are far more translucent now, so a brighter
 * glow behind a card would wash out primary text sitting on the brightest
 * spot (worst case, a mid-tone accent like teal: ~4.7:1 at 0.20, ~4.25 at 0.26).
 * Round 9: that cap was too low — the backdrop is what a translucent card
 * *shows*, and with the round-8 glow the fill read as flat solid navy
 * because there was almost no colour variation behind the card to reveal
 * (screenshots 54730/54732/54734: card interiors darker and flatter than
 * the gaps between them). The gradient stops and the glow are stronger now
 * (Glass glow 0.12 -> 0.18, Neon pulse 0.10-0.20 -> 0.14-0.26), so the tint
 * visibly varies through a 35% fill as you scroll. Worst case for white
 * text on the brightest glow spot stays around 5:1 (hand estimate: lime
 * glow 0.26 over the dark background, seen through the 35% card fill) —
 * verify on device with a bright accent.
 *
 * Round 41 — the same flatness is back, one level up: Jason's v2.40.0
 * Home screenshots (56519 / 56521, both glass modes) show a near-uniform
 * olive wash, not a gradient. Cause: the four gradient stops are
 * background / faintly-tinted / faintly-tinted / background along one
 * diagonal, and the single radial glow (radius 900) is big enough to
 * cover the whole screen — with a yellow accent both tints are the same
 * olive hue, so the entire screen is one tone and a translucent card has
 * nothing to reveal, however low its alpha goes. Fix, glass modes only:
 * the gradient lerps rise (Glass primary 0.16 -> 0.24, Neon 0.24 -> 0.30,
 * secondary 0.18 -> 0.24) so the middle band is distinctly tinted
 * against the plain-background corners, the Glass glow rises 0.18 ->
 * 0.22 (Neon's 0.14-0.26 pulse is unchanged), and the glow radius
 * shrinks 900 -> 750 so it is a localised pool that fades to plain
 * background instead of a full-screen wash. Cards scrolling between the
 * navy corners and the olive-gold pool now show different tints through
 * the fill. Cost, hand-computed with a representative bright-yellow
 * accent (#FFD54F): a large bold yellow section title sitting directly
 * on the brightest spot drops from 5.54:1 to 4.16:1 in Glass and 3.69:1
 * in Neon at the pulse peak — still above the 3:1 bar for large text,
 * and body text never sits on the bare backdrop (it sits on cards:
 * white text 8.40:1 Glass / 9.01:1 Neon over the brightest spot at the
 * new 0.45 card floor). No new layer, no border, no sheen — the
 * backdrop is still just the gradient plus the one glow.
 *
 * Round 48, item 4 — Jason asked for more glass everywhere, so the
 * backdrop variation rises again to match the lower surface alphas
 * (bare surface 28–32%, card floor 0.36): gradient lerps Glass primary
 * 0.24 -> 0.30, Neon 0.30 -> 0.36, secondary 0.24 -> 0.30; Glass glow
 * 0.22 -> 0.26, Neon pulse 0.14–0.26 -> 0.16–0.30, second pool
 * 0.10 -> 0.14, glow blur 28dp -> 36dp (softer, more frosted pools).
 * Hand-computed worst case (bright yellow accent, brightest spot):
 * white card text at the 0.36 floor is still ~6.9:1 in dark Glass and
 * dark text ~8.9:1 in light Glass; a large accent title on the bare
 * brightest spot drops to ~3.6:1 Glass / ~3.2:1 Neon at pulse peak —
 * still above the 3:1 large-text bar, body text never sits there. */
@Composable
private fun StyleBackdrop(style: VisualStyle, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val lowRam = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !lowRam && !DeviceUtils.isTv(context)
    val neon = style == VisualStyle.NEON_GLASS
    Box(modifier = Modifier.fillMaxSize().background(
        // Round 59, item 6: Neon gets explicit gradient stops so the
        // primary band peaks off-centre and eases into the secondary
        // band instead of two equal steps (richer, smoother colour
        // travel behind the translucent cards). Same peak lerps as
        // round 48 — the contrast maths in the header still holds.
        // Glass keeps the round-48 gradient exactly.
        if (neon) Brush.linearGradient(
            0f to colors.background,
            0.38f to lerp(colors.background, colors.primary, 0.36f),
            0.68f to lerp(colors.background, colors.secondary, 0.30f),
            1f to colors.background
        ) else Brush.linearGradient(listOf(colors.background,
            lerp(colors.background, colors.primary, 0.30f),
            lerp(colors.background, colors.secondary, 0.30f), colors.background))
    )) {
        if (canBlur) {
            // Round 59, item 6: the Neon pulse is smoother and the two
            // pools breathe in counter-phase. The old tween used the
            // default easing, whose velocity kinks at each reversal
            // read as a faint pulse "tick"; a sine-like bezier
            // (0.37, 0, 0.63, 1) reverses with zero velocity, like
            // real breathing. Peak alpha is unchanged (0.30, round-48
            // contrast ceiling) — richness comes from the falloff and
            // the counter-phase, not from brightness. The second pool
            // pulses 0.10 ↔ 0.18 opposite the first, so colour drifts
            // diagonally across the screen instead of the whole
            // backdrop brightening at once. Glass: static, as before.
            var secondGlow = 0.14f
            val glow = if (neon) {
                val transition = rememberInfiniteTransition(label = "neonBackdrop")
                val breathe = androidx.compose.animation.core.CubicBezierEasing(
                    0.37f, 0f, 0.63f, 1f)
                val alpha by transition.animateFloat(0.16f, 0.30f,
                    animationSpec = infiniteRepeatable(
                        tween(3600, easing = breathe), RepeatMode.Reverse),
                    label = "neonGlow")
                val counter by transition.animateFloat(0.18f, 0.10f,
                    animationSpec = infiniteRepeatable(
                        tween(3600, easing = breathe), RepeatMode.Reverse),
                    label = "neonGlowCounter")
                secondGlow = counter
                alpha
            } else 0.26f
            Box(Modifier.matchParentSize().blur(if (neon) 40.dp else 36.dp).background(
                // Neon: an extra mid stop (secondary at glow/2, then
                // primary at glow/4) so the pool falls off in two
                // colour steps instead of one — a layered halo, not a
                // single disc. Glass keeps its two-stop pool.
                if (neon) Brush.radialGradient(
                    0f to colors.primary.copy(alpha = glow),
                    0.55f to colors.secondary.copy(alpha = glow / 2),
                    0.82f to colors.primary.copy(alpha = glow / 4),
                    1f to Color.Transparent,
                    center = Offset(250f, 400f), radius = 820f
                ) else Brush.radialGradient(listOf(colors.primary.copy(alpha = glow),
                    colors.secondary.copy(alpha = glow / 2), Color.Transparent),
                    center = Offset(250f, 400f), radius = 750f)
            ))
            // Round 43 (E) — a second, smaller glow pool in the opposite corner
            // (secondary colour, static 0.10 alpha in both glass modes), so the
            // backdrop has two distinct tint pools instead of one: cards and the
            // header pill scrolling between the top-left primary pool and this
            // bottom-right secondary pool show different tints through their
            // fills, which is what makes them read as glass rather than flat
            // translucent slabs. It does not overlap the primary pool on a phone
            // screen, and at 0.10 it barely moves text contrast — body text sits
            // on cards at the 0.45 floor, still ~8:1 or better for white text over
            // the brightest spot. No new layer conceptually: still gradient + glow.
            Box(Modifier.matchParentSize().blur(if (neon) 40.dp else 36.dp).background(
                Brush.radialGradient(listOf(colors.secondary.copy(alpha = secondGlow),
                    Color.Transparent),
                    center = Offset(850f, 1450f), radius = 700f)
            ))
        }
        content()
    }
}
