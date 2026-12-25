@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.namaplay.app.data.model

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.media3.ui.CaptionStyleCompat
import com.namaplay.app.utils.DeviceUtils
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class SubtitleSettings(
    val textColor: Int = Color.YELLOW,
    // Glass background (50% transparent black). Literal, not
    // Color.argb(128, 0, 0, 0): same value, but constructing the
    // defaults then needs no Android runtime (unit-testable).
    val borderColor: Int = 0x80000000.toInt(),
    val textSize: Float = 17f,
    /** Outline colour, drawn around the glyphs with or without a background. */
    val outlineColor: Int = Color.BLACK,
    /** Final alpha of the text colour (0f..1f); replaces the colour's own alpha. */
    val textOpacity: Float = 1f,
    /** Final alpha of the background colour (0f..1f); replaces the colour's own alpha. */
    val backgroundOpacity: Float = 0.5f,
    /** Final alpha of the outline colour (0f..1f); replaces the colour's own alpha. */
    val outlineOpacity: Float = 1f,
    /** Vertical shift in dp; positive moves the subtitles up. */
    val verticalOffsetDp: Int = 0,
    /**
     * Outline (stroke) thickness in dp, 0f..8f. Default 2f matches the
     * outline media3 has always drawn, so existing users see no change.
     *
     * Round 76: this is a REAL thickness in the player, not on/off.
     * media3 1.4.1's SubtitlePainter hard-codes its outline width to
     * 2dp and [CaptionStyleCompat] exposes no width control (see
     * androidx/media issue #1834), so the player hides the built-in
     * SubtitleView and renders cues itself (components/SubtitleOverlay)
     * with a stroked underlay of exactly [outlineStrokeWidthPx] — the
     * same formula the settings previews use, so preview and player
     * cannot drift. 0f draws no underlay at all.
     */
    val outlineThicknessDp: Float = 2f, // = OUTLINE_THICKNESS_DEFAULT_DP
    /**
     * Dedicated subtitle font, per script — independent of the app UI
     * font ([FontSettings]). DEFAULT in either field means "follow the
     * app font for that language" (the pre-round-14 behaviour: the
     * player used FontSettings via FontManager). A non-DEFAULT choice
     * wins over the app font for subtitles only; the UI font is
     * untouched. Stored in subtitle_settings.json like the other
     * subtitle settings; missing keys in older files decode as
     * DEFAULT, so existing settings migrate intact.
     */
    val subtitleFontType: FontType = FontType.DEFAULT,
    val subtitleEnglishFontType: EnglishFontType = EnglishFontType.DEFAULT,
    /**
     * Round 112 — subtitle timing shift in ms; positive shows
     * subtitles later. Applied in full (both signs) to an uploaded
     * subtitle by re-timing its cues; for an embedded track only a
     * positive delay can be honoured (cues are held back), because
     * the player cannot show a cue before the stream delivers it.
     */
    val delayMs: Int = 0,
    /** Round 112 — decoding for uploaded subtitle files. */
    val encoding: SubtitleEncoding = SubtitleEncoding.AUTO
) {
    /**
     * Colours after their opacity is applied. Opacity *replaces* the alpha
     * channel instead of multiplying it, so the historic defaults render
     * exactly as before (opaque yellow text, 50% black background).
     *
     * ROUND 14 — "empty" background: [borderColor] `Color.TRANSPARENT`
     * (alpha 0, the "Empty" swatch) means NO background. [withOpacity]
     * replaces the alpha, so without the guard below a 50% opacity
     * turned transparent black (0,0,0,0) into argb(128,0,0,0) — a
     * visible black box in the preview AND in the real player (both
     * read this getter: PlayerSettingsScreen preview and
     * VideoPlayerActivity.applySubtitleSettings -> CaptionStyleCompat).
     * The guard is here, at the one shared point, so preview and
     * player cannot drift apart again: a fully transparent background
     * colour stays fully transparent whatever [backgroundOpacity] is.
     * A translucent-but-visible colour (e.g. the "Glass" swatch,
     * black at 50% alpha) is NOT transparent and still gets its alpha
     * replaced by the opacity, exactly as before.
     */
    val effectiveTextColor: Int get() = withOpacity(textColor, textOpacity)
    val effectiveBackgroundColor: Int get() =
        if (Color.alpha(borderColor) == 0) Color.TRANSPARENT
        else withOpacity(borderColor, backgroundOpacity)
    val effectiveOutlineColor: Int get() = withOpacity(outlineColor, outlineOpacity)

    /** The subtitle font for the given app language ("fa" -> Persian, else English). */
    fun subtitleFontForLanguage(language: String): AppFont =
        if (language.trim().substringBefore('-').substringBefore('_')
                .equals("fa", ignoreCase = true))
            AppFont.Persian(subtitleFontType)
        else AppFont.English(subtitleEnglishFontType)

    /** True when this language's subtitle font is set (not following the app font). */
    fun hasSubtitleFontForLanguage(language: String): Boolean =
        when (val font = subtitleFontForLanguage(language)) {
            is AppFont.Persian -> font.type != FontType.DEFAULT
            is AppFont.English -> font.type != EnglishFontType.DEFAULT
        }

    /**
     * Thickness clamped to the supported 0..8 dp range. A non-finite
     * stored value (hand-edited file/backup) falls back to the default
     * look instead of breaking rendering.
     */
    val clampedOutlineThicknessDp: Float
        get() = if (outlineThicknessDp.isFinite())
            outlineThicknessDp.coerceIn(OUTLINE_THICKNESS_MIN_DP, OUTLINE_THICKNESS_MAX_DP)
        else OUTLINE_THICKNESS_DEFAULT_DP

    /**
     * Stroke width in px for a display [density] (px per dp): the one
     * mapping shared by the player overlay and both settings previews.
     * Strictly increasing over 0..8, so every stepper step is visible.
     */
    fun outlineStrokeWidthPx(density: Float): Float =
        clampedOutlineThicknessDp * density.coerceAtLeast(0f)

    /** Copy with the thickness clamped, for persisting imported values. */
    fun withClampedOutlineThickness(): SubtitleSettings = sanitized()

    /**
     * Round 85 debug: every numeric field clamped to the range the
     * settings UI offers, non-finite values replaced by defaults.
     * Only the outline thickness was clamped before, so a
     * hand-edited backup/stored file could persist e.g. textSize
     * 9999 (subtitle preview/player layout broken), an opacity
     * above 1, a vertical offset that pushed subtitles off-screen,
     * or a NaN opacity — which crashed [withOpacity]'s roundToInt
     * on the player/preview path. Applied on load and on save, so
     * import, stored-file and UI writes all converge.
     */
    fun sanitized(): SubtitleSettings {
        fun opacity(value: Float, fallback: Float): Float =
            if (value.isFinite()) value.coerceIn(0f, 1f) else fallback
        val clean = copy(
            textSize = if (textSize.isFinite())
                textSize.coerceIn(TEXT_SIZE_MIN_SP, TEXT_SIZE_MAX_SP)
            else DEFAULT.textSize,
            textOpacity = opacity(textOpacity, DEFAULT.textOpacity),
            backgroundOpacity = opacity(backgroundOpacity, DEFAULT.backgroundOpacity),
            outlineOpacity = opacity(outlineOpacity, DEFAULT.outlineOpacity),
            verticalOffsetDp = verticalOffsetDp.coerceIn(
                VERTICAL_OFFSET_MIN_DP, VERTICAL_OFFSET_MAX_DP
            ),
            outlineThicknessDp = clampedOutlineThicknessDp,
            delayMs = delayMs.coerceIn(DELAY_MIN_MS, DELAY_MAX_MS)
        )
        return if (clean == this) this else clean
    }

    /**
     * The [CaptionStyleCompat] edge type for the (hidden) built-in
     * SubtitleView, kept styled as a fallback. The visible outline is
     * drawn by the custom overlay at the exact thickness; the built-in
     * view can only do on/off at its fixed 2dp.
     */
    fun outlineEdgeType(): Int =
        if (clampedOutlineThicknessDp > 0f)
            CaptionStyleCompat.EDGE_TYPE_OUTLINE
        else
            CaptionStyleCompat.EDGE_TYPE_NONE

    /**
     * Kept for call sites written against the old signature; the
     * background transparency no longer affects the edge type.
     */
    @Deprecated("Background transparency no longer gates the outline", ReplaceWith("outlineEdgeType()"))
    fun outlineEdgeType(@Suppress("UNUSED_PARAMETER") backgroundTransparent: Boolean): Int =
        outlineEdgeType()
    companion object {
        /** Outline thickness bounds in dp; 0 = no outline. */
        const val OUTLINE_THICKNESS_MIN_DP = 0f
        const val OUTLINE_THICKNESS_MAX_DP = 8f
        const val OUTLINE_THICKNESS_DEFAULT_DP = 2f

        /** Text-size / vertical-offset bounds the settings UI offers. */
        const val TEXT_SIZE_MIN_SP = 10f
        const val TEXT_SIZE_MAX_SP = 60f
        const val VERTICAL_OFFSET_MIN_DP = -100
        const val VERTICAL_OFFSET_MAX_DP = 100

        /** Round 112 subtitle delay bounds/step (ms). */
        const val DELAY_MIN_MS = -10_000
        const val DELAY_MAX_MS = 10_000
        const val DELAY_STEP_MS = 250

        // Default subtitle settings with transparent background
        val DEFAULT = SubtitleSettings()
        
        // Get default settings based on device type
        fun getDefaultSettings(context: Context): SubtitleSettings {
            val textSize = if (DeviceUtils.isTv(context)) 25f else 17f
            return SubtitleSettings(textSize = textSize)
        }
        
        // Convert Android Color int to Compose Color
        fun Int.toComposeColor(): ComposeColor = ComposeColor(this)
        
        // Convert Compose Color to Android Color int
        fun ComposeColor.toInt(): Int = this.toArgb()
    }
}

/** Returns [color] with its alpha channel replaced by [opacity] (0f..1f). */
fun withOpacity(color: Int, opacity: Float): Int {
    // NaN survives coerceIn and roundToInt(NaN) throws — treat a
    // non-finite opacity as fully opaque instead of crashing.
    val safe = if (opacity.isFinite()) opacity else 1f
    val alpha = (safe.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}