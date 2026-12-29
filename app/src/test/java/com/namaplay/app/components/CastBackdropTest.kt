package com.namaplay.app.components

import com.namaplay.app.data.repository.isPromotionalTitle
import com.namaplay.app.data.repository.personPhotoLargerUrl
import com.namaplay.app.data.repository.personPhotoThumbnailUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CastBackdropTest {
    @Test fun pngThumbBecomesSmallJpeg() {
        val url = "https://thumb.wikimedia.org/wikipedia/commons/" +
            "thumb/a/ab/Actor.png/330px-Actor.png"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/120px-Actor.png.jpg",
            personPhotoThumbnailUrl(url)
        )
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/960px-Actor.png.jpg",
            personPhotoLargerUrl(url)
        )
    }
    @Test fun promotionalFilterKeepsLatinTitleWithPersianNote() {
        assertEquals(false, isPromotionalTitle("Dune (نسخه پرده‌ای)"))
        assertEquals(false, isPromotionalTitle("Dune [نسخه پرده‌ای]"))
        assertEquals(true, isPromotionalTitle("فیلم تبلیغاتی"))
        assertEquals(true, isPromotionalTitle("(نسخه پرده‌ای)"))
        assertEquals(true, isPromotionalTitle("Dune نسخه پرده‌ای"))
        assertEquals(false, isPromotionalTitle("Dune Part Two"))
    }
    @Test fun backdropFillsWidthTopAnchored() {
        // Round 136 supersedes the Fit/inset backdrop: Crop
        // anchored top fills the width, no black side bands.
        val src = File(
            "src/main/java/com/namaplay/app/components/DetailsHeader.kt"
        ).readText()
        assertTrue(src.contains("contentScale = ContentScale.Crop"))
        assertTrue(src.contains("Alignment.TopCenter"))
        assertEquals(1.05f, DetailsBackdropPosterHeightRatio, 0.001f)
    }
}
