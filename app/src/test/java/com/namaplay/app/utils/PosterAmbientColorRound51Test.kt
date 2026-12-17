package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Round 51, item 4 — poster-view ambient background.
 *
 * Jason: the black bars above/below the full-screen poster should be
 * coloured from the poster itself. These tests pin the pure colour math
 * in [PosterAmbientColor]: dominant-colour extraction (a colourful
 * subject beats a mostly-black poster, a tiny saturated logo does not
 * take over, near-black/white masses only win when nothing else exists),
 * tone shaping (hue kept, saturation clamped, lightness darkened into a
 * band that keeps white toolbar text at WCAG 4.5:1 or better even for a
 * very light poster), the gradient stops, and the per-URL cache bound.
 */
class PosterAmbientColorRound51Test {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 0xFF): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun pixels(vararg runs: Pair<Int, Int>): IntArray {
        val out = IntArray(runs.sumOf { it.second })
        var index = 0
        for ((color, count) in runs) repeat(count) { out[index++] = color }
        return out
    }

    private fun hueDistance(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return if (diff > 180f) 360f - diff else diff
    }

    // ---- extraction ----------------------------------------------------

    @Test
    fun colourfulSubjectBeatsMostlyBlackPoster() {
        // 70% near-black background, 20% teal subject, 10% grey.
        val dominant = PosterAmbientColor.extractDominantArgb(
            pixels(
                argb(12, 12, 14) to 7000,
                argb(0, 128, 128) to 2000,
                argb(110, 110, 110) to 1000
            )
        )
        assertNotNull(dominant)
        val hsl = PosterAmbientColor.hslOf(dominant!!)
        assertTrue("expected teal hue, got ${hsl[0]}", hueDistance(hsl[0], 180f) < 15f)
    }

    @Test
    fun tinySaturatedLogoDoesNotTakeOver() {
        // 90% dark teal artwork, 1% magenta logo, rest near-black.
        val dominant = PosterAmbientColor.extractDominantArgb(
            pixels(
                argb(10, 70, 70) to 9000,
                argb(255, 0, 255) to 100,
                argb(8, 8, 8) to 900
            )
        )
        assertNotNull(dominant)
        val hsl = PosterAmbientColor.hslOf(dominant!!)
        assertTrue("expected teal hue, got ${hsl[0]}", hueDistance(hsl[0], 180f) < 15f)
    }

    @Test
    fun allBlackPosterStillYieldsATone() {
        val dominant = PosterAmbientColor.extractDominantArgb(
            pixels(argb(0, 0, 0) to 5000)
        )
        assertEquals(argb(0, 0, 0), dominant)
        val tones = PosterAmbientColor.tonesFor(dominant!!)
        // Lifted to a dark grey gradient, still very dark.
        assertTrue(PosterAmbientColor.relativeLuminance(tones.nearArgb) < 0.05)
        assertTrue(
            PosterAmbientColor.relativeLuminance(tones.edgeArgb) <
                PosterAmbientColor.relativeLuminance(tones.nearArgb)
        )
    }

    @Test
    fun allWhitePosterFallsBackToAverage() {
        val dominant = PosterAmbientColor.extractDominantArgb(
            pixels(argb(255, 255, 255) to 4000, argb(250, 250, 250) to 1000)
        )
        assertNotNull(dominant)
        val tones = PosterAmbientColor.tonesFor(dominant!!)
        // White poster -> dark grey bars, white text stays readable.
        assertTrue(PosterAmbientColor.contrastWithWhite(tones.nearArgb) >= 4.5)
        assertTrue(PosterAmbientColor.contrastWithWhite(tones.edgeArgb) >= 4.5)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        assertNull(
            PosterAmbientColor.extractDominantArgb(
                pixels(argb(255, 0, 0, a = 0) to 1000, argb(0, 255, 0, a = 40) to 1000)
            )
        )
        assertNull(PosterAmbientColor.extractDominantArgb(IntArray(0)))
    }

    // ---- tone shaping --------------------------------------------------

    @Test
    fun veryLightPosterIsDarkenedButKeepsItsHue() {
        // Bright yellow poster artwork.
        val tones = PosterAmbientColor.tonesFor(argb(255, 235, 59))
        val nearHsl = PosterAmbientColor.hslOf(tones.nearArgb)
        assertTrue("hue kept, got ${nearHsl[0]}", hueDistance(nearHsl[0], 54f) < 10f)
        assertTrue("near lightness dark, got ${nearHsl[2]}", nearHsl[2] <= 0.25f)
        assertTrue(PosterAmbientColor.contrastWithWhite(tones.nearArgb) >= 4.5)
        assertTrue(PosterAmbientColor.contrastWithWhite(tones.edgeArgb) >= 4.5)
    }

    @Test
    fun saturationIsClampedSoBarsNeverGoNeon() {
        val tones = PosterAmbientColor.tonesFor(argb(255, 0, 0))
        val nearHsl = PosterAmbientColor.hslOf(tones.nearArgb)
        assertTrue("saturation clamped, got ${nearHsl[1]}", nearHsl[1] <= 0.56f)
        assertTrue(hueDistance(nearHsl[0], 0f) < 10f)
    }

    @Test
    fun darkPosterIsLiftedEnoughToShowItsColour() {
        // Very dark blue: near tone lightness is floored at 0.13 so the
        // bars read as dark blue, not as the old plain black.
        val tones = PosterAmbientColor.tonesFor(argb(10, 10, 40))
        val nearHsl = PosterAmbientColor.hslOf(tones.nearArgb)
        assertTrue("lightness floored, got ${nearHsl[2]}", nearHsl[2] >= 0.12f)
        assertTrue(hueDistance(nearHsl[0], 240f) < 10f)
    }

    @Test
    fun edgeToneIsAlwaysDarkerThanNearTone() {
        val samples = listOf(
            argb(255, 235, 59), argb(255, 255, 255), argb(0, 0, 0),
            argb(255, 0, 0), argb(0, 128, 128), argb(20, 60, 40),
            argb(240, 200, 160), argb(128, 128, 128), argb(10, 10, 40),
            argb(0, 255, 0), argb(255, 128, 0)
        )
        for (sample in samples) {
            val tones = PosterAmbientColor.tonesFor(sample)
            assertTrue(
                "edge darker than near for $sample",
                PosterAmbientColor.relativeLuminance(tones.edgeArgb) <
                    PosterAmbientColor.relativeLuminance(tones.nearArgb)
            )
            // The toolbar sits on the edge tone; both must keep white
            // دانلود/کپی/اشتراک/× text readable.
            assertTrue(
                "near contrast for $sample",
                PosterAmbientColor.contrastWithWhite(tones.nearArgb) >= 4.5
            )
            assertTrue(
                "edge contrast for $sample",
                PosterAmbientColor.contrastWithWhite(tones.edgeArgb) >= 4.5
            )
            // Both tones fully opaque.
            assertEquals(0xFF, tones.nearArgb ushr 24 and 0xFF)
            assertEquals(0xFF, tones.edgeArgb ushr 24 and 0xFF)
        }
    }

    @Test
    fun greyPosterGivesNeutralGreyBars() {
        val tones = PosterAmbientColor.tonesFor(argb(128, 128, 128))
        val nearHsl = PosterAmbientColor.hslOf(tones.nearArgb)
        assertTrue("no invented hue, saturation ${nearHsl[1]}", nearHsl[1] < 0.02f)
    }

    // ---- gradient + cache ----------------------------------------------

    @Test
    fun gradientStopsAreEdgeNearEdge() {
        val tones = PosterAmbientColor.tonesFor(argb(0, 128, 128))
        val stops = PosterAmbientColor.gradientStops(tones)
        assertEquals(3, stops.size)
        assertEquals(0f, stops[0].first, 0f)
        assertEquals(tones.edgeArgb, stops[0].second)
        assertEquals(0.5f, stops[1].first, 0f)
        assertEquals(tones.nearArgb, stops[1].second)
        assertEquals(1f, stops[2].first, 0f)
        assertEquals(tones.edgeArgb, stops[2].second)
    }

    @Test
    fun cacheRoundTripsAndStaysBounded() {
        val tones = PosterAmbientColor.tonesFor(argb(0, 128, 128))
        PosterAmbientCache.put("https://example.test/poster.jpg", tones)
        assertEquals(tones, PosterAmbientCache.get("https://example.test/poster.jpg"))
        assertNull(PosterAmbientCache.get("https://example.test/never-seen.jpg"))
        // Flooding the cache evicts the oldest entries instead of growing.
        repeat(200) { PosterAmbientCache.put("https://example.test/$it.jpg", tones) }
        assertNull(PosterAmbientCache.get("https://example.test/poster.jpg"))
        assertEquals(tones, PosterAmbientCache.get("https://example.test/199.jpg"))
    }
}
