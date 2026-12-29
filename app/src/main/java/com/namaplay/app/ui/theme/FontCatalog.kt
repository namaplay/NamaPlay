package com.namaplay.app.ui.theme

import com.namaplay.app.data.model.AppFont
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontType
import java.util.Locale
import kotlin.math.abs

/** Resource names, not R.font IDs: optional TTFs are only compiled when present. */
internal fun fontResourceNames(type: FontType): Map<Int, String> = when (type) {
    FontType.DEFAULT -> emptyMap()
    // Round 127: Light (300) files removed — the UI only requests
    // 400..700, and closestFontWeights maps a 300 request to Regular.
    FontType.VAZIRMATN -> mapOf(
        400 to "vazirmatn_regular",
        500 to "vazirmatn_medium", 600 to "vazirmatn_semibold",
        700 to "vazirmatn_bold"
    )
    FontType.SAMIM -> mapOf(
        400 to "samim_regular", 500 to "samim_medium", 700 to "samim_bold"
    )
    FontType.SHABNAM -> mapOf(
        400 to "shabnam_regular",
        500 to "shabnam_medium", 700 to "shabnam_bold"
    )
    FontType.SAHEL -> mapOf(
        400 to "sahel_regular",
        600 to "sahel_semibold", 700 to "sahel_bold"
    )
    FontType.GANDOM -> mapOf(400 to "gandom_regular")
}

/**
 * Optional Latin families. These exact resource names correspond to
 * <name>.ttf in res/font. All five families are bundled since round 4:
 * Inter, Montserrat and Nunito are static instances (400/500/600/700) cut
 * from their upstream variable fonts; Poppins and Lato ship as upstream
 * static TTFs (Lato has no Medium/SemiBold, so 500 maps to Regular and
 * 600 to Bold via closestFontWeights).
 */
internal fun fontResourceNames(type: EnglishFontType): Map<Int, String> =
    if (type == EnglishFontType.DEFAULT) emptyMap()
    else {
        val prefix = type.name.lowercase(Locale.ROOT)
        mapOf(
            400 to "${prefix}_regular", 500 to "${prefix}_medium",
            600 to "${prefix}_semibold", 700 to "${prefix}_bold"
        )
    }

/** A partial set uses the nearest existing file (lower weight on a tie). */
private fun closestFontWeights(names: Map<Int, String>, available: Set<String>): Map<Int, String> {
    val present = names.filterValues { it in available }
    if (present.isEmpty()) return emptyMap()
    return listOf(300, 400, 500, 600, 700).associateWith { weight ->
        present.entries.minWith(compareBy<Map.Entry<Int, String>>(
            { abs(it.key - weight) }, { if (it.key > weight) 1 else 0 }, { it.key }
        )).value
    }
}

internal fun mappedFontWeights(type: FontType, available: Set<String>): Map<Int, String> =
    closestFontWeights(fontResourceNames(type), available)

internal fun mappedFontWeights(type: EnglishFontType, available: Set<String>): Map<Int, String> =
    closestFontWeights(fontResourceNames(type), available)

/**
 * Round 79, item 5 — glyph fallback policy for every bundled
 * family. Census of the actual TTFs (fontTools cmap, 2026-12-16)
 * over the common glyphs the UI emits (— – · • … × → ← « » “ ” ‘ ’
 * ٫ ٬ ۰-۹ ٠-٩ 0-9 % ٪ / - . , ، ؛ ؟ ! ( ) + : ★ ✓ ZWNJ ـ NBSP € $):
 *
 * - SHABNAM (all four weights) has NO em dash U+2014, and no en
 *   dash U+2013 except Medium — the tofu □ in Jason's font-sheet
 *   screenshot («نما‌پلی □ فیلم و سریال»). Every other Persian
 *   family has both dashes.
 * - All Persian families have ·, Persian/Arabic/Latin digits, ٪,
 *   «», quotes, …; Samim/Sahel/Shabnam/Gandom lack × (Vazirmatn
 *   has it); all five lack → ← ★ ✓.
 * - All English families have — – · digits %; they lack the
 *   Persian digits/punctuation (expected — Persian text is the
 *   other script's job), and Nunito/Poppins lack → ←, most lack
 *   ★ ✓.
 *
 * A missing glyph inside Persian text does NOT reliably fall
 * back to a Latin system font: the dash inherits the Arabic
 * script run, and the system Arabic fallback has no U+2014
 * either — hence tofu instead of a dash. So every bundled
 * primary gets an explicit fallback chain behind it
 * (Typeface.CustomFallbackBuilder, FontManager): a Persian
 * primary falls back to Vazirmatn (the one bundled family with
 * — – · × and both digit sets) and then the system sans (→ ← ★
 * ✓ and anything else, with the platform's own fallback after
 * that); an English primary falls back to the system sans only,
 * so Persian text in English UI keeps rendering in the system
 * Arabic font exactly as before when no Persian font is chosen
 * (chaining Vazirmatn there would silently change that). The
 * selected other-script font, when there is one, still sits
 * ahead of these glyph fallbacks (FontManager chain order).
 * DEFAULT (system) primary needs no chain. Pure and unit-tested.
 */
internal fun glyphFallbackChain(primary: AppFont): List<AppFont> = when (primary) {
    is AppFont.Persian -> when (primary.type) {
        FontType.DEFAULT -> emptyList()
        FontType.VAZIRMATN -> listOf(AppFont.English(EnglishFontType.DEFAULT))
        else -> listOf(
            AppFont.Persian(FontType.VAZIRMATN),
            AppFont.English(EnglishFontType.DEFAULT)
        )
    }
    is AppFont.English -> when (primary.type) {
        EnglishFontType.DEFAULT -> emptyList()
        else -> listOf(AppFont.English(EnglishFontType.DEFAULT))
    }
}
