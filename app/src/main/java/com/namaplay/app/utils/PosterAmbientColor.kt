package com.namaplay.app.utils

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Round 51, item 4 — ambient background for the full-screen poster view.
 *
 * Jason: «بر اساس رنگ پوستر، رنگ قسمت های بالا و پایین پوستر که سیاه هست
 * تنظیم بشه» — the black bars above/below the poster should take their
 * colour from the poster itself instead of plain black.
 *
 * Pure colour math (no Android types) so it is unit-testable on the JVM:
 * the viewer feeds in the pixels of a downscaled copy of the poster and
 * gets back two opaque ARGB tones for a vertical gradient — [Tones.nearArgb]
 * next to the poster edge, [Tones.edgeArgb] at the screen edges (where the
 * white دانلود/کپی/اشتراک/× toolbar sits).
 *
 * Extraction is a small palette-style score, not a plain average (a plain
 * average of a poster is muddy grey-brown): pixels are bucketed by their
 * top 4 bits per channel and each bucket is scored by
 * sqrt(population) * (0.25 + saturation) with a mild mid-lightness bonus.
 * The sqrt keeps a large flat background from always winning, so a
 * colourful subject on a mostly-black poster still colours the bars,
 * while a tiny saturated logo cannot take over. Near-black and near-white
 * buckets are only eligible when nothing else exists (an all-black or
 * all-white poster still yields a tone instead of failing).
 *
 * Tone shaping keeps the result elegant and the toolbar readable: the
 * dominant hue is kept, saturation is boosted slightly then clamped to
 * 0.55 (no neon), and lightness is clamped into a dark band — near tone
 * L in [0.13, 0.24], edge tone about 0.42x of that, L in [0.045, 0.10].
 * A very light poster therefore still produces a dark background, and
 * both tones are additionally forced to a WCAG contrast of at least 4.5:1
 * against white text (in practice the lightness band already guarantees
 * roughly 6.5:1 or better; the loop is a hard guarantee, not the norm).
 */
object PosterAmbientColor {

    /** Gradient tones derived from one dominant poster colour. */
    data class Tones(val edgeArgb: Int, val nearArgb: Int)

    private const val MIN_ALPHA = 128
    private const val NEAR_BLACK_LIGHTNESS = 0.04f
    private const val NEAR_WHITE_LIGHTNESS = 0.94f
    private const val MAX_SATURATION = 0.55f
    private const val SATURATION_BOOST = 1.15f
    private const val NEAR_MIN_LIGHTNESS = 0.13f
    private const val NEAR_MAX_LIGHTNESS = 0.24f
    private const val EDGE_LIGHTNESS_FACTOR = 0.42f
    private const val EDGE_MIN_LIGHTNESS = 0.045f
    private const val EDGE_MAX_LIGHTNESS = 0.10f
    private const val MIN_WHITE_CONTRAST = 4.5

    /**
     * Dominant colour of [pixels] (ARGB ints, any size — the caller
     * downscales), or null when there is no sufficiently opaque pixel.
     */
    fun extractDominantArgb(pixels: IntArray): Int? {
        // Bucket key: top 4 bits of each channel. Values: count, sumR/G/B.
        val buckets = HashMap<Int, LongArray>()
        var opaqueCount = 0L
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (pixel in pixels) {
            val alpha = pixel ushr 24 and 0xFF
            if (alpha < MIN_ALPHA) continue
            val r = pixel ushr 16 and 0xFF
            val g = pixel ushr 8 and 0xFF
            val b = pixel and 0xFF
            opaqueCount++
            sumR += r
            sumG += g
            sumB += b
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val bucket = buckets.getOrPut(key) { LongArray(4) }
            bucket[0]++
            bucket[1] += r
            bucket[2] += g
            bucket[3] += b
        }
        if (opaqueCount == 0L) return null

        var bestArgb: Int? = null
        var bestScore = -1.0
        for ((_, bucket) in buckets) {
            val count = bucket[0]
            val argb = argbOf(
                (bucket[1] / count).toInt(),
                (bucket[2] / count).toInt(),
                (bucket[3] / count).toInt()
            )
            val hsl = hslOf(argb)
            val lightness = hsl[2]
            // Near-black / near-white masses (letterbox borders baked into
            // the artwork, white poster backgrounds) must not win over any
            // real colour; they are handled by the average fallback below.
            if (lightness < NEAR_BLACK_LIGHTNESS || lightness > NEAR_WHITE_LIGHTNESS) continue
            val saturation = hsl[1]
            val midLightnessBonus = 0.7 + 0.3 * (1.0 - abs(2.0 * lightness - 1.0))
            val score = sqrt(count.toDouble()) * (0.25 + saturation) * midLightnessBonus
            if (score > bestScore) {
                bestScore = score
                bestArgb = argb
            }
        }
        if (bestArgb != null) return bestArgb

        // Everything was near-black, near-white, or both: plain average.
        return argbOf(
            (sumR / opaqueCount).toInt(),
            (sumG / opaqueCount).toInt(),
            (sumB / opaqueCount).toInt()
        )
    }

    /** Dark, toolbar-safe gradient tones for a dominant poster colour. */
    fun tonesFor(dominantArgb: Int): Tones {
        val hsl = hslOf(dominantArgb)
        val hue = hsl[0]
        val saturation = (hsl[1] * SATURATION_BOOST).coerceIn(0f, MAX_SATURATION)
        var nearLightness = hsl[2].coerceIn(NEAR_MIN_LIGHTNESS, NEAR_MAX_LIGHTNESS)
        var nearArgb = argbOfHsl(hue, saturation, nearLightness)
        // Hard guarantee for the white toolbar text, whatever the hue.
        while (contrastWithWhite(nearArgb) < MIN_WHITE_CONTRAST && nearLightness > 0.02f) {
            nearLightness -= 0.01f
            nearArgb = argbOfHsl(hue, saturation, nearLightness)
        }
        val edgeLightness = (nearLightness * EDGE_LIGHTNESS_FACTOR)
            .coerceIn(EDGE_MIN_LIGHTNESS, EDGE_MAX_LIGHTNESS)
        val edgeArgb = argbOfHsl(hue, saturation, edgeLightness)
        return Tones(edgeArgb = edgeArgb, nearArgb = nearArgb)
    }

    /**
     * Vertical gradient stops (offset to ARGB) for the viewer background:
     * darkest at the top/bottom screen edges, poster tone in the middle
     * where it meets the poster. The poster itself covers the centre, so
     * the visible bars fade from the edge tone into the near tone.
     */
    fun gradientStops(tones: Tones): List<Pair<Float, Int>> = listOf(
        0f to tones.edgeArgb,
        0.5f to tones.nearArgb,
        1f to tones.edgeArgb
    )

    /** HSL of an ARGB colour: hue 0..360, saturation/lightness 0..1. */
    fun hslOf(argb: Int): FloatArray {
        val r = (argb ushr 16 and 0xFF) / 255f
        val g = (argb ushr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxChannel = max(r, max(g, b))
        val minChannel = min(r, min(g, b))
        val lightness = (maxChannel + minChannel) / 2f
        val delta = maxChannel - minChannel
        if (delta == 0f) return floatArrayOf(0f, 0f, lightness)
        val saturation = if (lightness > 0.5f) {
            delta / (2f - maxChannel - minChannel)
        } else {
            delta / (maxChannel + minChannel)
        }
        val hue = when (maxChannel) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        return floatArrayOf(if (hue < 0f) hue + 360f else hue, saturation, lightness)
    }

    /** Opaque ARGB from HSL (hue 0..360, saturation/lightness 0..1). */
    fun argbOfHsl(hue: Float, saturation: Float, lightness: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val chroma = (1f - abs(2f * l - 1f)) * s
        val x = chroma * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - chroma / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(chroma, x, 0f)
            h < 120f -> Triple(x, chroma, 0f)
            h < 180f -> Triple(0f, chroma, x)
            h < 240f -> Triple(0f, x, chroma)
            h < 300f -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        return argbOf(
            ((r + m) * 255f).roundToInt(),
            ((g + m) * 255f).roundToInt(),
            ((b + m) * 255f).roundToInt()
        )
    }

    /** WCAG relative luminance of an ARGB colour, 0..1. */
    fun relativeLuminance(argb: Int): Double {
        fun linear(channel: Int): Double {
            val srgb = channel / 255.0
            return if (srgb <= 0.03928) srgb / 12.92
            else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        val r = linear(argb ushr 16 and 0xFF)
        val g = linear(argb ushr 8 and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** WCAG contrast ratio of white text on [argb]. */
    fun contrastWithWhite(argb: Int): Double =
        1.05 / (relativeLuminance(argb) + 0.05)

    private fun argbOf(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
}

/**
 * Tiny per-poster-URL cache of extracted tones, so reopening the same
 * poster (or the movie and series entries sharing artwork) does not
 * re-decode and re-extract. Bounded; oldest entries drop out.
 */
object PosterAmbientCache {
    private const val MAX_ENTRIES = 48

    private val entries = object : LinkedHashMap<String, PosterAmbientColor.Tones>(
        MAX_ENTRIES, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, PosterAmbientColor.Tones>?
        ): Boolean = size > MAX_ENTRIES
    }

    @Synchronized
    fun get(url: String): PosterAmbientColor.Tones? = entries[url]

    @Synchronized
    fun put(url: String, tones: PosterAmbientColor.Tones) {
        entries[url] = tones
    }
}
