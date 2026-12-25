package com.namaplay.app.data.model

import android.graphics.Color
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Round 112 — text encoding for an uploaded subtitle file.
 *
 * Persian .srt files in the wild are very often Windows-1256, not
 * UTF-8; media3's SubRip parser assumes UTF-8, so those files used
 * to render as mojibake. The player now decodes the uploaded bytes
 * with the chosen encoding (AUTO detects BOM / valid UTF-8 and
 * falls back to Windows-1256) and hands media3 a UTF-8 copy.
 * Persisted in [SubtitleSettings]; unknown names decode as AUTO so
 * a hand-edited file or a newer backup never breaks loading.
 */
@Serializable(with = SubtitleEncodingSerializer::class)
enum class SubtitleEncoding(val charsetName: String?) {
    AUTO(null),
    UTF_8("UTF-8"),
    WINDOWS_1256("windows-1256"),
    WINDOWS_1252("windows-1252")
}

object SubtitleEncodingSerializer : KSerializer<SubtitleEncoding> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("SubtitleEncoding", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: SubtitleEncoding) =
        encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): SubtitleEncoding {
        val name = decoder.decodeString().trim()
        return SubtitleEncoding.entries.firstOrNull {
            it.name.equals(name, ignoreCase = true)
        } ?: SubtitleEncoding.AUTO
    }
}

/**
 * Round 112 — one-tap subtitle looks. A preset only writes the
 * ordinary [SubtitleSettings] style fields (size, colours,
 * opacities, outline), so the fine-grained rows keep working after
 * a preset is applied and the choice persists like any other
 * subtitle setting. Delay, encoding and font choices are untouched.
 */
enum class SubtitlePreset {
    CLASSIC, CINEMA, LARGE, MINIMAL, HIGH_CONTRAST;

    fun applyTo(settings: SubtitleSettings): SubtitleSettings = when (this) {
        CLASSIC -> settings.copy(
            textColor = Color.YELLOW,
            borderColor = 0x80000000.toInt(),
            textSize = 17f,
            outlineColor = Color.BLACK,
            textOpacity = 1f, backgroundOpacity = 0.5f, outlineOpacity = 1f,
            outlineThicknessDp = 2f
        )
        CINEMA -> settings.copy(
            textColor = Color.WHITE,
            borderColor = Color.TRANSPARENT,
            textSize = 19f,
            outlineColor = Color.BLACK,
            textOpacity = 1f, backgroundOpacity = 0f, outlineOpacity = 1f,
            outlineThicknessDp = 3f
        )
        LARGE -> settings.copy(
            textColor = Color.WHITE,
            borderColor = 0x80000000.toInt(),
            textSize = 26f,
            outlineColor = Color.BLACK,
            textOpacity = 1f, backgroundOpacity = 0.6f, outlineOpacity = 1f,
            outlineThicknessDp = 3f
        )
        MINIMAL -> settings.copy(
            textColor = Color.WHITE,
            borderColor = Color.TRANSPARENT,
            textSize = 15f,
            outlineColor = Color.BLACK,
            textOpacity = 0.95f, backgroundOpacity = 0f, outlineOpacity = 0.8f,
            outlineThicknessDp = 1f
        )
        HIGH_CONTRAST -> settings.copy(
            textColor = Color.YELLOW,
            borderColor = Color.BLACK,
            textSize = 20f,
            outlineColor = Color.BLACK,
            textOpacity = 1f, backgroundOpacity = 0.85f, outlineOpacity = 1f,
            outlineThicknessDp = 4f
        )
    }

    /** True when [settings] still matches this preset's style fields. */
    fun matches(settings: SubtitleSettings): Boolean {
        val applied = applyTo(settings)
        return applied.textColor == settings.textColor &&
            applied.borderColor == settings.borderColor &&
            applied.textSize == settings.textSize &&
            applied.outlineColor == settings.outlineColor &&
            applied.textOpacity == settings.textOpacity &&
            applied.backgroundOpacity == settings.backgroundOpacity &&
            applied.outlineOpacity == settings.outlineOpacity &&
            applied.outlineThicknessDp == settings.outlineThicknessDp
    }

    companion object {
        fun matching(settings: SubtitleSettings): SubtitlePreset? =
            entries.firstOrNull { it.matches(settings) }
    }
}
