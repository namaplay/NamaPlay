package com.namaplay.app.utils

import kotlin.math.roundToInt

/**
 * Round 52, item 1 — true ambient background for the full-screen poster
 * view. Jason saw round 51's dominant-colour gradient and asked for the
 * colour to become properly "ambient and modern": the background should
 * feel like light spilling from the poster itself.
 *
 * The viewer decodes a tiny copy of the poster (the same 96px Coil decode
 * round 51 already did for the dominant colour), runs it through
 * [ambientPixels] here — heavy box blur, a saturation lift, and a
 * darkening — and stretches the result over the whole screen behind the
 * sharp poster. Because the source is tiny and pre-blurred, upscaling it
 * is smooth on every API level (no RenderEffect blur, which needs
 * API 31+), costs no jank, and the colours genuinely come from the
 * artwork's own layout (a red top / dark bottom poster glows red at the
 * top), which a flat dominant-colour gradient cannot do.
 *
 * Pure pixel math (ARGB IntArrays, no Android types) so it is
 * unit-testable on the JVM.
 */
object PosterAmbientBlur {

    /**
     * Blur radius in source pixels. The source is at most ~96px on its
     * long side, so radius 9 with three passes (box blur converges to a
     * Gaussian) wipes out all detail while keeping the poster's broad
     * colour regions.
     */
    const val BLUR_RADIUS = 9
    const val BLUR_PASSES = 3

    /** Ambient glow is richer than the poster, never neon. */
    const val SATURATION_FACTOR = 1.3f

    /**
     * Overall darkening so the sharp poster and the white toolbar stay
     * readable over the glow, including for very light posters. The
     * viewer adds a further edge veil on top of this.
     */
    const val BRIGHTNESS_FACTOR = 0.62f

    /**
     * Turn raw poster [pixels] (row-major ARGB, [width] x [height]) into
     * ambient-background pixels: saturation lift + darkening first (so
     * the blur mixes already-shaped colours), then the heavy blur.
     * Alpha is forced opaque — the background must never be translucent.
     * Returns a new array; the input is not modified. Degenerate input
     * (empty, or size mismatch) returns an opaque copy of the input.
     */
    fun ambientPixels(pixels: IntArray, width: Int, height: Int): IntArray {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return IntArray(pixels.size) { pixels[it] or OPAQUE }
        }
        val shaped = IntArray(width * height)
        for (i in shaped.indices) {
            shaped[i] = shapePixel(pixels[i])
        }
        return boxBlur(shaped, width, height, BLUR_RADIUS, BLUR_PASSES)
    }

    /**
     * Separable box blur with edge clamping (edge pixels replicate
     * outward, so borders keep their colour instead of darkening toward
     * transparent black — important because the stretched result's edges
     * sit behind the toolbar). [passes] horizontal+vertical rounds;
     * three rounds approximate a Gaussian well.
     */
    fun boxBlur(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        passes: Int
    ): IntArray {
        if (width <= 0 || height <= 0 || pixels.size < width * height || radius <= 0) {
            return pixels.copyOf()
        }
        var current = pixels.copyOf(width * height)
        repeat(passes.coerceAtLeast(1)) {
            current = blurHorizontal(current, width, height, radius)
            current = blurVertical(current, width, height, radius)
        }
        return current
    }

    private fun blurHorizontal(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        val out = IntArray(width * height)
        val window = radius * 2 + 1
        for (y in 0 until height) {
            val row = y * width
            var sumR = 0
            var sumG = 0
            var sumB = 0
            // Seed the sliding window with edge-clamped samples.
            for (i in -radius..radius) {
                val p = pixels[row + i.coerceIn(0, width - 1)]
                sumR += p ushr 16 and 0xFF
                sumG += p ushr 8 and 0xFF
                sumB += p and 0xFF
            }
            for (x in 0 until width) {
                out[row + x] = argb(sumR / window, sumG / window, sumB / window)
                val leaving = pixels[row + (x - radius).coerceIn(0, width - 1)]
                val entering = pixels[row + (x + radius + 1).coerceIn(0, width - 1)]
                sumR += (entering ushr 16 and 0xFF) - (leaving ushr 16 and 0xFF)
                sumG += (entering ushr 8 and 0xFF) - (leaving ushr 8 and 0xFF)
                sumB += (entering and 0xFF) - (leaving and 0xFF)
            }
        }
        return out
    }

    private fun blurVertical(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        val out = IntArray(width * height)
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (i in -radius..radius) {
                val p = pixels[i.coerceIn(0, height - 1) * width + x]
                sumR += p ushr 16 and 0xFF
                sumG += p ushr 8 and 0xFF
                sumB += p and 0xFF
            }
            for (y in 0 until height) {
                out[y * width + x] = argb(sumR / window, sumG / window, sumB / window)
                val leaving = pixels[(y - radius).coerceIn(0, height - 1) * width + x]
                val entering = pixels[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sumR += (entering ushr 16 and 0xFF) - (leaving ushr 16 and 0xFF)
                sumG += (entering ushr 8 and 0xFF) - (leaving ushr 8 and 0xFF)
                sumB += (entering and 0xFF) - (leaving and 0xFF)
            }
        }
        return out
    }

    /**
     * Saturation lift around the pixel's own grey point, then darken.
     * Grey posters stay grey (no hue invented); colourful ones glow.
     */
    fun shapePixel(argb: Int): Int {
        val r = argb ushr 16 and 0xFF
        val g = argb ushr 8 and 0xFF
        val b = argb and 0xFF
        val grey = (0.299f * r + 0.587f * g + 0.114f * b)
        fun shape(channel: Int): Int {
            val saturated = grey + (channel - grey) * SATURATION_FACTOR
            return (saturated * BRIGHTNESS_FACTOR).roundToInt().coerceIn(0, 255)
        }
        return argb(shape(r), shape(g), shape(b))
    }

    private const val OPAQUE = 0xFF shl 24

    private fun argb(r: Int, g: Int, b: Int): Int =
        OPAQUE or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
}
