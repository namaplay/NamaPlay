package com.namaplay.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import kotlin.math.abs
import com.namaplay.app.R
import com.namaplay.app.data.model.AppFont
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.utils.StorageUtils

/**
 * One resource/weight/fallback pipeline for app typography, previews and player subtitles.
 * Bundled Persian families (res/font): Vazirmatn, Samim, Shabnam, Sahel, Gandom.
 * Bundled English families (res/font): Inter, Poppins, Montserrat, Nunito, Lato.
 * English TTF names in res/font:
 * inter_regular.ttf, inter_medium.ttf, inter_semibold.ttf, inter_bold.ttf;
 * poppins_regular.ttf, poppins_medium.ttf, poppins_semibold.ttf, poppins_bold.ttf;
 * montserrat_regular.ttf, montserrat_medium.ttf, montserrat_semibold.ttf, montserrat_bold.ttf;
 * nunito_regular.ttf, nunito_medium.ttf, nunito_semibold.ttf, nunito_bold.ttf;
 * lato_regular.ttf, lato_bold.ttf (Lato ships no Medium/SemiBold upstream).
 * Inter, Montserrat and Nunito are static instances cut from their upstream
 * variable fonts (fontTools instancer, weights 400/500/600/700; Inter pinned
 * at opsz 14). Persian TTF names in res/font:
 * samim_regular.ttf, samim_medium.ttf, samim_bold.ttf;
 * shabnam_light.ttf, shabnam_regular.ttf, shabnam_medium.ttf, shabnam_bold.ttf;
 * sahel_light.ttf, sahel_regular.ttf, sahel_semibold.ttf, sahel_bold.ttf;
 * gandom_regular.ttf (Gandom ships Regular only upstream).
 * No fonts are downloaded or synthesized at runtime. Only present files may become compiled resources.
 * SIL Open Font License 1.1 attribution: Inter — Rasmus Andersson;
 * Poppins — Indian Type Foundry and Jonny Pinhorn; Montserrat — Julieta Ulanovsky
 * and collaborators; Nunito — Vernon Adams and collaborators; Lato — Łukasz Dziedzic.
 * Upstream OFL copyright holders: The Inter Project Authors, The Poppins Project
 * Authors, The Montserrat.Git Project Authors, The Nunito Project Authors, and
 * tyPoland Łukasz Dziedzic, respectively. Bundled Persian fonts are by
 * Saber Rastikerdar (SIL OFL 1.1): Vazirmatn, Samim, Shabnam, Sahel, Gandom.
 * Preserve each supplied font's actual original copyright notice and full OFL
 * text with redistributed builds.
 */
object FontManager {
    // Both enum types share the same lookup/cache; DEFAULT has no files.
    private val resourceIds = mutableMapOf<Any, Map<String, Int>>()
    private val families = mutableMapOf<Any, FontFamily?>()
    private val typefaces = mutableMapOf<Any, Typeface?>()
    // Round 55 — combined primary+fallback families/chains, keyed by the
    // (primary, secondary) font-type pair (and weight for chains).
    private val combinedFamilies = mutableMapOf<Pair<Any, Any>, FontFamily?>()
    private val chainTypefaces = mutableMapOf<Triple<Any, Any, Int>, Typeface?>()
    private var systemSansFonts: List<android.graphics.fonts.Font>? = null

    private fun ids(context: Context, type: Any): Map<String, Int> = synchronized(resourceIds) {
        resourceIds.getOrPut(type) {
            if (type is FontType && type != FontType.DEFAULT) {
                // Bundled Persian families: direct references keep these
                // existing files through shrinker passes (isShrinkResources
                // is on for release, so dynamic lookup alone would not
                // preserve them).
                when (type) {
                    FontType.VAZIRMATN -> mapOf(
                        "vazirmatn_light" to R.font.vazirmatn_light,
                        "vazirmatn_regular" to R.font.vazirmatn_regular,
                        "vazirmatn_medium" to R.font.vazirmatn_medium,
                        "vazirmatn_semibold" to R.font.vazirmatn_semibold,
                        "vazirmatn_bold" to R.font.vazirmatn_bold
                    )
                    FontType.SAMIM -> mapOf(
                        "samim_regular" to R.font.samim_regular,
                        "samim_medium" to R.font.samim_medium,
                        "samim_bold" to R.font.samim_bold
                    )
                    FontType.SHABNAM -> mapOf(
                        "shabnam_light" to R.font.shabnam_light,
                        "shabnam_regular" to R.font.shabnam_regular,
                        "shabnam_medium" to R.font.shabnam_medium,
                        "shabnam_bold" to R.font.shabnam_bold
                    )
                    FontType.SAHEL -> mapOf(
                        "sahel_light" to R.font.sahel_light,
                        "sahel_regular" to R.font.sahel_regular,
                        "sahel_semibold" to R.font.sahel_semibold,
                        "sahel_bold" to R.font.sahel_bold
                    )
                    FontType.GANDOM -> mapOf(
                        "gandom_regular" to R.font.gandom_regular
                    )
                    FontType.DEFAULT -> emptyMap()
                }
            } else {
                // Dynamic lookup is safe when optional files do not exist. The
                // resource keep rule preserves them in a release when supplied.
                val names = when (type) {
                    is FontType -> fontResourceNames(type)
                    is EnglishFontType -> fontResourceNames(type)
                    else -> emptyMap()
                }
                names.values.associateWith { name ->
                    context.resources.getIdentifier(name, "font", context.packageName)
                }.filterValues { it != 0 }
            }
        }
    }

    private fun mapped(type: Any, names: Set<String>): Map<Int, String> = when (type) {
        is FontType -> mappedFontWeights(type, names)
        is EnglishFontType -> mappedFontWeights(type, names)
        else -> emptyMap()
    }

    fun isAvailable(context: Context, type: EnglishFontType): Boolean =
        type == EnglishFontType.DEFAULT || ids(context, type).isNotEmpty()

    /**
     * Single-family preview (font/subtitle picker rows and panels).
     * Round 79, item 5: this used to be the bare bundled family,
     * so a glyph the family lacks — Shabnam has no em dash in any
     * weight — rendered as tofu □ in the preview sample. It now
     * goes through the same fallback chain as the app typography
     * ([glyphFallbackChain]: Vazirmatn, then system sans, behind
     * a Persian primary), falling back to the bare multi-weight
     * family only below API 29 or if the chain cannot build.
     * Preview text is normal weight, so the chain's single
     * (400) weight is not a visible change there.
     */
    fun loadFontFamily(context: Context, fontType: FontType): FontFamily? =
        if (fontType == FontType.DEFAULT) null
        else combinedFontFamily(
            context, AppFont.Persian(fontType), AppFont.English(EnglishFontType.DEFAULT)
        ) ?: loadFamily(context, fontType)

    fun loadFontFamily(context: Context, fontType: EnglishFontType): FontFamily? =
        if (fontType == EnglishFontType.DEFAULT) null
        else combinedFontFamily(
            context, AppFont.English(fontType), AppFont.Persian(FontType.DEFAULT)
        ) ?: loadFamily(context, fontType)

    fun loadFontFamily(context: Context, settings: FontSettings, language: String): FontFamily? {
        val (primary, secondary) = appPrimarySecondary(settings, language)
        return combinedFontFamily(context, primary, secondary)
            ?: loadFamily(context, primary.typeKey())
    }

    private fun loadFamily(context: Context, type: Any): FontFamily? {
        if (type == FontType.DEFAULT || type == EnglishFontType.DEFAULT) return null
        return synchronized(families) {
            if (!families.containsKey(type)) {
                val available = ids(context, type)
                val fonts = mapped(type, available.keys).map { (weight, name) ->
                    Font(available.getValue(name), FontWeight(weight))
                }
                families[type] = if (fonts.isEmpty()) null else FontFamily(*fonts.toTypedArray())
            }
            families[type]
        }
    }

    /** Media3 SubtitleView needs an Android Typeface, not a Compose FontFamily. */
    fun loadSubtitleTypeface(context: Context, fontType: FontType): Typeface? =
        // Round 79, item 5: same glyph fallback chain as previews,
        // so a Shabnam subtitle dash is a dash, not tofu.
        if (fontType == FontType.DEFAULT) null
        else chainTypeface(
            context, AppFont.Persian(fontType),
            AppFont.English(EnglishFontType.DEFAULT), 400
        ) ?: loadTypeface(context, fontType)

    fun loadSubtitleTypeface(context: Context, fontType: EnglishFontType): Typeface? =
        if (fontType == EnglishFontType.DEFAULT) null
        else chainTypeface(
            context, AppFont.English(fontType),
            AppFont.Persian(FontType.DEFAULT), 400
        ) ?: loadTypeface(context, fontType)

    fun loadSubtitleTypeface(context: Context, settings: FontSettings, language: String): Typeface? {
        val (primary, secondary) = appPrimarySecondary(settings, language)
        return chainTypeface(context, primary, secondary, 400)
            ?: loadTypeface(context, primary.typeKey())
    }

    /**
     * Round 14 — subtitle font resolution. A dedicated subtitle font
     * set in [SubtitleSettings] wins; DEFAULT there falls back to the
     * app font ([FontSettings]) for that language, which is the
     * pre-round-14 behaviour. Null = system default typeface.
     */
    fun loadSubtitleTypeface(
        context: Context,
        subtitleSettings: com.namaplay.app.data.model.SubtitleSettings,
        fontSettings: FontSettings,
        language: String
    ): Typeface? {
        val (primary, secondary) =
            subtitlePrimarySecondary(subtitleSettings, fontSettings, language)
        return chainTypeface(context, primary, secondary, 400)
            ?: loadTypeface(context, primary.typeKey())
    }

    /** Compose FontFamily for the same resolution (settings previews). */
    fun loadFontFamily(
        context: Context,
        subtitleSettings: com.namaplay.app.data.model.SubtitleSettings,
        fontSettings: FontSettings,
        language: String
    ): FontFamily? {
        val (primary, secondary) =
            subtitlePrimarySecondary(subtitleSettings, fontSettings, language)
        return combinedFontFamily(context, primary, secondary)
            ?: loadFamily(context, primary.typeKey())
    }

    // ---- Round 59, item 7: app font (text) colour ----
    // The pick lives in FontSettings.fontColorArgb (null = unset, the
    // theme's own text colours apply unchanged). Text colour in this
    // app flows through the Material colour scheme — explicit
    // onSurface / onBackground / onSurfaceVariant at the call sites
    // (300+ of them) plus LocalContentColor (provided from
    // onBackground in NamaPlayTheme) for Text without an explicit
    // colour; the typography TextStyles carry no colour. So the
    // colour is applied by overriding those scheme roles in
    // NamaPlayTheme (Theme.kt), NOT by editing call sites or
    // typography. These helpers are the whole derivation Theme.kt
    // needs; FontSettingsScreen's preview uses the same helpers so
    // the preview shows the colour exactly as it will render.

    /**
     * The raw picked font colour, forced opaque, or null when unset.
     * A fully transparent stored value (the custom picker's "None")
     * also reads as unset, so it can never render invisible text.
     */
    fun fontColor(settings: FontSettings): Color? =
        settings.fontColorArgb
            ?.takeIf { (it ushr 24) != 0 }
            ?.let { Color(it).copy(alpha = 1f) }

    /**
     * The picked colour pulled into a legible shade for the current
     * mode: hue kept, blended toward white (dark) / black (light)
     * until it reaches 4.5:1 against every surface text sits on
     * (background, surface and surfaceVariant composited over the
     * background — glass translucency included). Same treatment the
     * theme accent already gets ([readableAccent]), so a gold pick
     * stays gold on dark and darkens just enough on light instead of
     * washing out; DEFAULT (opaque) and both glass styles keep
     * readable body text for any pick, presets and custom alike.
     */
    fun readableFontColor(picked: Color, dark: Boolean, surfaces: List<Color>): Color =
        readableAccent(picked.copy(alpha = 1f), dark, surfaces)

    /**
     * Round 76, item 6 — the pick derived against ONE surface
     * instead of every surface at once. A black pick on the dark
     * theme must lighten to pale grey for the dark background
     * (black there would be invisible), but on a light container
     * (selected chip / primaryContainer in light mode, pale fills)
     * exact black is perfectly readable — reusing the global pale
     * shade there rendered «مشکی» grey where black was asked for
     * and readable. Same for a white pick on a dark container in
     * light mode. The direction follows the surface itself, not
     * the theme mode.
     */
    fun readableFontColorOn(picked: Color, surface: Color): Color =
        readableAccent(
            picked.copy(alpha = 1f),
            dark = surface.luminance() <= 0.5f,
            surfaces = listOf(surface.copy(alpha = 1f))
        )

    /**
     * Secondary-text companion to [readableFontColor] for
     * onSurfaceVariant: the readable colour softened toward the
     * background so captions/hints stay visibly secondary, but never
     * below 4.5:1 against [surfaces] — if the softened shade would
     * drop under that, it is blended back toward the primary text
     * colour until it clears the bar (worst case it equals it).
     */
    fun fontColorVariant(
        readable: Color,
        background: Color,
        surfaces: List<Color>
    ): Color {
        val softened = lerp(readable, background.copy(alpha = 1f), 0.30f)
        for (step in 0..20) {
            val candidate = lerp(softened, readable, step / 20f)
            if (surfaces.all { contrastRatio(candidate, it) >= 4.5f }) return candidate
        }
        return readable
    }

    // ---- Round 55: per-script font fallback ----
    // Before, only the app-language family was loaded, so in English UI
    // Persian titles/descriptions fell back to the system Arabic font
    // even when a Persian font was selected (and vice versa). Now the
    // app-language family stays primary and the other script's selected
    // family is chained behind it (Typeface.CustomFallbackBuilder,
    // API 29+): glyphs missing from the primary render in the selected
    // font for that script, everything else is unchanged.
    //
    // Round 79, item 5: the chain no longer requires a selected
    // other-script font. Shabnam has no em dash in any weight and
    // the system Arabic fallback has none either, so with the
    // English font on DEFAULT the preview (and the whole UI in
    // Shabnam) showed tofu □ for —. Behind the selected secondary
    // (when there is one) the chain now always carries the glyph
    // fallbacks from [glyphFallbackChain] (Vazirmatn + system sans
    // behind a Persian primary, system sans behind an English
    // one), in previews, app typography and subtitles alike.
    // Below API 29 there is no CustomFallbackBuilder and
    // resolution stays the old single-family behaviour.

    private fun AppFont.typeKey(): Any = when (this) {
        is AppFont.Persian -> type
        is AppFont.English -> type
    }

    private fun AppFont.isDefault(): Boolean = when (this) {
        is AppFont.Persian -> type == FontType.DEFAULT
        is AppFont.English -> type == EnglishFontType.DEFAULT
    }

    private fun isPersianLanguage(language: String): Boolean =
        language.trim().substringBefore('-').substringBefore('_')
            .equals("fa", ignoreCase = true)

    /** (app-language font, other-script font) for the app UI. */
    private fun appPrimarySecondary(
        settings: FontSettings,
        language: String
    ): Pair<AppFont, AppFont> =
        if (isPersianLanguage(language))
            AppFont.Persian(settings.fontType) to AppFont.English(settings.englishFontType)
        else
            AppFont.English(settings.englishFontType) to AppFont.Persian(settings.fontType)

    /**
     * Same pair for subtitles: a dedicated subtitle font wins for its
     * script (primary as before; the other script's dedicated choice,
     * else the app font for that script, is only glyph fallback).
     */
    private fun subtitlePrimarySecondary(
        subtitleSettings: com.namaplay.app.data.model.SubtitleSettings,
        fontSettings: FontSettings,
        language: String
    ): Pair<AppFont, AppFont> {
        val (appPrimary, appSecondary) = appPrimarySecondary(fontSettings, language)
        val dedicatedPrimary = subtitleSettings.subtitleFontForLanguage(language)
        val dedicatedSecondary = if (isPersianLanguage(language))
            AppFont.English(subtitleSettings.subtitleEnglishFontType)
        else
            AppFont.Persian(subtitleSettings.subtitleFontType)
        return (if (dedicatedPrimary.isDefault()) appPrimary else dedicatedPrimary) to
            (if (dedicatedSecondary.isDefault()) appSecondary else dedicatedSecondary)
    }

    /**
     * Round 110 — one [AndroidFont] per weight carrying that
     * weight's fallback-chain [Typeface], so a combined family
     * is a real multi-weight [FontFamily] (300..700) instead of
     * a single regular-weight typeface. Before, the chain was
     * built only at 400/500/600 and every explicit
     * FontWeight.Bold on top of it was SYNTHETIC (fake-bold
     * emboldening of the 400/600 chain) even though every
     * bundled family ships a real bold file. The loader is
     * blocking and returns the already-built chain typeface,
     * so resolution never does IO.
     */
    private class ChainFont(
        override val weight: FontWeight,
        val typeface: Typeface
    ) : AndroidFont(
        FontLoadingStrategy.Blocking, Loader,
        FontVariation.Settings()
    ) {
        override val style: FontStyle = FontStyle.Normal

        override fun equals(other: Any?): Boolean =
            other is ChainFont && other.weight == weight &&
                other.typeface == typeface

        override fun hashCode(): Int =
            31 * weight.hashCode() + typeface.hashCode()

        private object Loader : TypefaceLoader {
            override fun loadBlocking(
                context: Context,
                font: AndroidFont
            ): Typeface = (font as ChainFont).typeface

            override suspend fun awaitLoad(
                context: Context,
                font: AndroidFont
            ): Typeface = (font as ChainFont).typeface
        }
    }

    /** Weights every combined family carries (real files via
     *  [mappedFontWeights]' closest-file rule). */
    internal val combinedWeights = listOf(300, 400, 500, 600, 700)

    /**
     * Combined Compose family: the primary+fallback chain at
     * every weight in [combinedWeights] as one multi-weight
     * family, or null when no chain applies/works. An explicit
     * Bold/Medium/SemiBold on top of it now resolves to that
     * weight's real chain (bold file included), never to
     * synthetic emboldening of the regular chain.
     */
    private fun combinedFontFamily(
        context: Context,
        primary: AppFont,
        secondary: AppFont
    ): FontFamily? {
        if (Build.VERSION.SDK_INT < 29) return null
        if (primary.isDefault() && secondary.isDefault()) return null
        val key = primary.typeKey() to secondary.typeKey()
        return synchronized(combinedFamilies) {
            if (!combinedFamilies.containsKey(key)) {
                val fonts = combinedWeights.mapNotNull { weight ->
                    chainTypeface(context, primary, secondary, weight)
                        ?.let { ChainFont(FontWeight(weight), it) }
                }
                combinedFamilies[key] =
                    if (fonts.isEmpty()) null else FontFamily(fonts)
            }
            combinedFamilies[key]
        }
    }

    /**
     * The combined family keyed by weight for appTypography.
     * Every entry is the same multi-weight family (round 110):
     * typography styles and explicit weight overrides alike
     * resolve inside it, Bold included. Null when no chain
     * applies/works (both scripts system default, API < 29,
     * or a font failed to load).
     */
    fun loadCombinedFamiliesByWeight(
        context: Context,
        settings: FontSettings,
        language: String
    ): Map<Int, FontFamily>? {
        val (primary, secondary) = appPrimarySecondary(settings, language)
        val family = combinedFontFamily(context, primary, secondary)
            ?: return null
        return combinedWeights.associateWith { family }
    }

    /** Primary+secondary fallback-chain typeface at [weight], or null. */
    private fun chainTypeface(
        context: Context,
        primary: AppFont,
        secondary: AppFont,
        weight: Int
    ): Typeface? {
        if (Build.VERSION.SDK_INT < 29) return null
        if (primary.isDefault() && secondary.isDefault()) return null
        val key = Triple(primary.typeKey(), secondary.typeKey(), weight)
        return synchronized(chainTypefaces) {
            if (!chainTypefaces.containsKey(key)) {
                chainTypefaces[key] = buildChainTypeface(context, primary, secondary, weight)
            }
            chainTypefaces[key]
        }
    }

    /**
     * Fallback order behind [primary] (round 79): the selected
     * other-script font first (round 55 per-script behaviour),
     * then the glyph fallbacks for the primary
     * ([glyphFallbackChain] — a DEFAULT entry there means the
     * system sans). De-duplicated, and never the primary itself.
     */
    private fun chainFonts(primary: AppFont, secondary: AppFont): List<AppFont> {
        val chain = mutableListOf<AppFont>()
        if (!secondary.isDefault()) chain += secondary
        chain += glyphFallbackChain(primary)
        return chain.distinctBy { it.typeKey() }
            .filter { it.typeKey() != primary.typeKey() }
    }

    @RequiresApi(29)
    private fun buildChainTypeface(
        context: Context,
        primary: AppFont,
        secondary: AppFont,
        weight: Int
    ): Typeface? = try {
        // A fallback that cannot load (no Roboto file identified,
        // a missing optional TTF) is skipped, not fatal: the rest
        // of the chain still covers the glyphs it can.
        val fallbackFamilies = chainFonts(primary, secondary).mapNotNull { fallback ->
            if (fallback.isDefault()) systemSansFontFamily(weight)
            else bundledFontFamily(context, fallback, weight)
        }
        val primaryFamily = when {
            fallbackFamilies.isEmpty() -> null
            primary.isDefault() -> systemSansFontFamily(weight)
            else -> bundledFontFamily(context, primary, weight)
        }
        val style = android.graphics.fonts.FontStyle(
            weight, android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT
        )
        when {
            fallbackFamilies.isEmpty() -> null
            primaryFamily != null -> Typeface.CustomFallbackBuilder(primaryFamily)
                .apply { fallbackFamilies.forEach { addCustomFallback(it) } }
                .setStyle(style)
                .build()
            // Primary is the system font but no system sans family could
            // be identified. Bundled English fonts contain no Arabic
            // glyphs, so [English, system fallback] renders each script
            // the same as [system, English]. (Persian fonts do contain
            // Latin, so that direction must not be inverted.)
            primary.isDefault() && secondary is AppFont.English &&
                !secondary.isDefault() ->
                Typeface.CustomFallbackBuilder(fallbackFamilies.first())
                    .apply {
                        fallbackFamilies.drop(1).forEach { addCustomFallback(it) }
                    }
                    .setStyle(style)
                    .build()
            else -> null
        }
    } catch (_: Exception) {
        null // Any failure: caller keeps the old single-family behaviour.
    }

    /** Bundled family for [font] at [weight] as a platform FontFamily. */
    @RequiresApi(29)
    private fun bundledFontFamily(
        context: Context,
        font: AppFont,
        weight: Int
    ): android.graphics.fonts.FontFamily? {
        if (font.isDefault()) return null
        val type = font.typeKey()
        val available = ids(context, type)
        val name = mapped(type, available.keys)[weight] ?: return null
        val resId = available[name] ?: return null
        return try {
            val platformFont = android.graphics.fonts.Font.Builder(context.resources, resId)
                .setWeight(weight)
                .build()
            android.graphics.fonts.FontFamily.Builder(platformFont).build()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * The system sans-serif as a platform FontFamily, for when the
     * primary script is DEFAULT (system) but the other script has a
     * bundled font chained behind it. Android's sans-serif is Roboto;
     * if no Roboto file is present, returns null and the caller keeps
     * the old behaviour rather than guessing another family.
     */
    @RequiresApi(29)
    private fun systemSansFontFamily(
        weight: Int
    ): android.graphics.fonts.FontFamily? {
        val fonts = synchronized(chainTypefaces) {
            systemSansFonts ?: try {
                android.graphics.fonts.SystemFonts.getAvailableFonts().filter { font ->
                    val name = font.file?.name ?: return@filter false
                    name.startsWith("Roboto-") && !name.contains("Condensed") &&
                        font.style.slant ==
                        android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT
                }.also { systemSansFonts = it }
            } catch (_: Exception) {
                emptyList()
            }
        }
        val best = fonts.minByOrNull { abs(it.style.weight - weight) } ?: return null
        return try {
            android.graphics.fonts.FontFamily.Builder(best).build()
        } catch (_: Exception) {
            null
        }
    }

    private fun loadTypeface(context: Context, type: Any): Typeface? {
        if (type == FontType.DEFAULT || type == EnglishFontType.DEFAULT) return null
        return synchronized(typefaces) {
            if (!typefaces.containsKey(type)) {
                val available = ids(context, type)
                val regular = mapped(type, available.keys)[400]
                typefaces[type] = regular?.let { name ->
                    try {
                        ResourcesCompat.getFont(context, available.getValue(name))
                    } catch (_: Exception) {
                        null // Absent/invalid optional TTF: system glyph fallback.
                    }
                }
            }
            typefaces[type]
        }
    }
}

@Composable
fun rememberFontSettings(): FontSettings {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) { StorageUtils.loadFontSettings(context) }
}
