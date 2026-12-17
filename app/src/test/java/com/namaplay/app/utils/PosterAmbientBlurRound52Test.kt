package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 52, item 1 — ambient blurred poster background.
 *
 * Jason wanted the full-screen poster background properly ambient and
 * modern, beyond round 51's flat dominant-colour gradient. The viewer
 * stretches a tiny, heavily blurred, darkened copy of the poster over
 * the whole screen; these tests pin the pure pixel math behind it:
 * the blur really mixes neighbouring colours (and clamps at edges
 * instead of darkening toward black), the shaping darkens and lifts
 * saturation without inventing hue for grey posters, and degenerate
 * input never crashes or goes translucent.
 */
class PosterAmbientBlurRound52Test {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 0xFF): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun channels(pixel: Int): Triple<Int, Int, Int> = Triple(
        pixel ushr 16 and 0xFF,
        pixel ushr 8 and 0xFF,
        pixel and 0xFF
    )

    @Test
    fun uniformImageStaysUniformAndOpaque() {
        val pixels = IntArray(64 * 96) { argb(200, 40, 40) }
        val out = PosterAmbientBlur.ambientPixels(pixels, 64, 96)
        assertEquals(pixels.size, out.size)
        val first = out[0]
        assertTrue(out.all { it == first })
        assertEquals(0xFF, first ushr 24)
        // Darkened by the brightness factor, hue kept (red dominant).
        val (r, g, b) = channels(first)
        assertTrue(r > g && r > b)
        assertTrue(r < 200)
    }

    @Test
    fun blurMixesNeighbouringColours() {
        // Left half red, right half blue: after the heavy blur the
        // middle must be a purple mix, not a hard red/blue edge.
        val width = 64
        val height = 32
        val pixels = IntArray(width * height) { i ->
            if (i % width < width / 2) argb(255, 0, 0) else argb(0, 0, 255)
        }
        val out = PosterAmbientBlur.boxBlur(pixels, width, height, radius = 9, passes = 3)
        val (mr, _, mb) = channels(out[height / 2 * width + width / 2])
        assertTrue("middle should mix red and blue, was r=$mr b=$mb", mr > 40 && mb > 40)
        // Far from the seam the colours stay recognisably themselves.
        val (lr, _, lb) = channels(out[height / 2 * width + 2])
        val (rr, _, rb) = channels(out[height / 2 * width + width - 3])
        assertTrue(lr > lb)
        assertTrue(rb > rr)
    }

    @Test
    fun blurClampsEdgesInsteadOfDarkening() {
        // A white image must stay white right up to the border — edge
        // clamping, no fade toward transparent black.
        val pixels = IntArray(32 * 32) { argb(255, 255, 255) }
        val out = PosterAmbientBlur.boxBlur(pixels, 32, 32, radius = 9, passes = 3)
        assertTrue(out.all { it == argb(255, 255, 255) })
    }

    @Test
    fun shapingDarkensAndLiftsSaturation() {
        val (r, g, b) = channels(PosterAmbientBlur.shapePixel(argb(180, 90, 90)))
        // Darker overall than the source...
        assertTrue(r < 180)
        // ...and more saturated: red pulls further from green.
        assertTrue(r - g > (180 - 90) * PosterAmbientBlur.BRIGHTNESS_FACTOR - 2)
        assertEquals(g, b)
    }

    @Test
    fun greyStaysGrey() {
        val (r, g, b) = channels(PosterAmbientBlur.shapePixel(argb(160, 160, 160)))
        assertEquals(r, g)
        assertEquals(g, b)
        assertTrue(r < 160)
    }

    @Test
    fun degenerateInputIsSafeAndOpaque() {
        assertEquals(0, PosterAmbientBlur.ambientPixels(IntArray(0), 0, 0).size)
        val tiny = PosterAmbientBlur.ambientPixels(
            intArrayOf(argb(10, 20, 30, a = 0)), 1, 1
        )
        assertEquals(1, tiny.size)
        assertEquals(0xFF, tiny[0] ushr 24)
        // Size mismatch returns an opaque copy, never a crash.
        val mismatch = PosterAmbientBlur.ambientPixels(
            intArrayOf(argb(1, 2, 3), argb(4, 5, 6)), 10, 10
        )
        assertEquals(2, mismatch.size)
        assertTrue(mismatch.all { it ushr 24 == 0xFF })
    }
}
