package com.namaplay.app.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 136 — carousel/backdrop letterbox fix. The fixed
 * 380dp carousel box with ContentScale.Fit on the mixed-aspect
 * cover left black bands (top/bottom for landscape covers,
 * sides for portrait posters); the details backdrop Fit
 * pillarboxed the poster. Now: phone carousel height follows
 * screen width, source is the poster, Crop anchored top;
 * details backdrop Crop top-anchored.
 *
 * Round 138, item 3: height reduced ~10% from 1.15x width
 * (clamped 345..520) to 1.035x (clamped 311..468); Crop
 * top-anchored unchanged, so still no black bands.
 */
class CarouselBackdropTest {

    private fun source(path: String) = File(path).readText()

    @Test
    fun phoneCarouselHeightFollowsScreenWidth() {
        assertEquals(373, HomeBannerGeometry.phoneHeightDp(360))
        assertEquals(407, HomeBannerGeometry.phoneHeightDp(393))
        assertEquals(311, HomeBannerGeometry.phoneHeightDp(280))
        assertEquals(468, HomeBannerGeometry.phoneHeightDp(600))
    }

    @Test
    fun phoneCarouselUsesPosterCropTopAnchored() {
        val banner = source(
            "src/main/java/com/namaplay/app/screens/HomeBanner.kt")
        assertTrue(banner.contains("else slide.poster"))
        assertTrue(banner.contains("if (wideBanner) slide.backdrop"))
        assertTrue(banner.contains("else Alignment.TopCenter"))
        // Round 138, item 3: shorter card still Crop-filled
        // (no black bands), never Fit-letterboxed.
        assertTrue(banner.contains("contentScale = ContentScale.Crop"))
        assertFalse(banner.contains("contentScale = ContentScale.Fit"))
        val slide = source(
            "src/main/java/com/namaplay/app/data/model/HomeSlide.kt")
        assertTrue(slide.contains(
            "override val poster = movie.image.ifBlank { movie.cover }"))
        assertTrue(slide.contains(
            "override val poster = series.image.ifBlank { series.cover }"))
        // TV/wide banner keeps the wide cover.
        assertTrue(slide.contains(
            "override val backdrop = movie.cover.ifBlank { movie.image }"))
    }

    @Test
    fun detailsBackdropCropFillsNoBands() {
        val header = source(
            "src/main/java/com/namaplay/app/components/DetailsHeader.kt")
        val backdrop = header.substringAfter("fun DetailsBackdrop(")
        assertTrue(backdrop.contains("contentScale = ContentScale.Crop"))
        assertTrue(backdrop.contains(".scale(Scale.FILL)"))
        assertTrue(backdrop.contains("Alignment.TopCenter"))
        assertFalse(backdrop.contains("ContentScale.Fit"))
    }
}
