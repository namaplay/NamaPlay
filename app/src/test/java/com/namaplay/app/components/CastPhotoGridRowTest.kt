package com.namaplay.app.components

import com.namaplay.app.data.repository.personPhotoDisplayUrl
import com.namaplay.app.data.repository.personPhotoLargerUrl
import com.namaplay.app.data.repository.personPhotoThumbnailUrl
import com.namaplay.app.data.repository.tvmazePhotoFromJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 137 — cast photos bounded pre-download (20-50 KB
 * thumbnails), fullscreen display bounded like posters with
 * smaller/higher download-copy-share choices, progressive
 * display, and grid/list toggles opposite «فیلترها».
 * HEAD evidence 2026-12-28: Wikipedia 250px JPEG 16-31 KB
 * (20 actors), TVMaze medium_portrait 9-14 KB,
 * original_untouched up to ~1 MB, original_portrait 404,
 * PNG->JPEG conversion 400 at 250/330px, small JPEG at
 * 120/500/960px.
 */
class CastPhotoGridRowTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun pngThumbUses120JpegConversion() {
        val url = "https://thumb.wikimedia.org/wikipedia/commons/" +
            "thumb/a/ab/Actor.png/250px-Actor.png"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/120px-Actor.png.jpg",
            personPhotoThumbnailUrl(url)
        )
        assertTrue(
            personPhotoDisplayUrl(url).contains("/500px-Actor.png.jpg")
        )
        assertTrue(
            personPhotoLargerUrl(url).contains("/960px-Actor.png.jpg")
        )
        // Original PNG upload constructs the same bounded thumb.
        assertEquals(
            personPhotoThumbnailUrl(url),
            personPhotoThumbnailUrl(
                "https://upload.wikimedia.org/wikipedia/commons/" +
                    "a/ab/Actor.png"
            )
        )
    }

    @Test
    fun tvmazeOriginalOnlyNeverResolves() {
        val onlyOriginal = """
        [{"person":{"id":1,"name":"Actor One","image":{
          "medium":null,
          "original":"https://static.tvmaze.com/uploads/images/original_untouched/1/2.jpg"}}}]
        """.trimIndent()
        assertNull(tvmazePhotoFromJson(onlyOriginal, "Actor One"))
        val medium = """
        [{"person":{"id":1,"name":"Actor One","image":{
          "medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/2.jpg",
          "original":"https://static.tvmaze.com/uploads/images/original_untouched/1/2.jpg"}}}]
        """.trimIndent()
        assertEquals(
            "https://static.tvmaze.com/uploads/images/" +
                "medium_portrait/1/2.jpg",
            tvmazePhotoFromJson(medium, "Actor One")
        )
    }

    @Test
    fun progressiveDisplayAndCacheV5() {
        val repo = source(
            "src/main/java/com/namaplay/app/data/repository/PersonPhoto.kt"
        )
        assertTrue(repo.contains("person-photo-cache-v6.json"))
        assertTrue(repo.contains("onPartial"))
        val cast = source(
            "src/main/java/com/namaplay/app/components/CastCrewSection.kt"
        )
        assertTrue(cast.contains("{ partial -> photos = partial }"))
    }

    @Test
    fun fullscreenBoundedWithQualityChoices() {
        val results = source(
            "src/main/java/com/namaplay/app/screens/GenreResultsScreen.kt"
        )
        assertTrue(results.contains("imageUrl = personPhotoDisplayUrl(photoUrl)"))
        assertTrue(results.contains("smallerImageUrl ="))
        assertTrue(results.contains("largerImageUrl ="))
        assertFalse(results.contains("personPhotoFullscreenUrl"))
        val viewer = source(
            "src/main/java/com/namaplay/app/components/FullscreenImageViewer.kt"
        )
        assertTrue(viewer.contains("smallerImageUrl: String? = null"))
        assertTrue(viewer.contains("largerImageUrl: String? = null"))
        assertTrue(viewer.contains("person_image_quality_higher"))
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        assertTrue(fa.contains("کیفیت بالاتر"))
        assertTrue(fa.contains("حجم کمتر"))
        assertTrue(en.contains("Higher quality"))
        assertTrue(en.contains("Smaller size"))
    }

    @Test
    fun gridListOppositeFiltersHeading() {
        val filters = source(
            "src/main/java/com/namaplay/app/components/GenreFilterComponents.kt"
        )
        assertTrue(filters.contains("headerTrailing"))
        assertTrue(filters.contains("headerTrailing?.invoke()"))
        for (screen in listOf("MoviesScreen.kt", "SeriesScreen.kt")) {
            val text = source(
                "src/main/java/com/namaplay/app/screens/$screen"
            )
            assertTrue(screen, text.contains("headerTrailing = {"))
            // Exactly one toggle pair remains (in the heading
            // row); the old row below the pills is gone.
            assertEquals(
                screen, 1,
                text.split("ViewModeToggle(").size - 1
            )
            assertEquals(
                screen, 1,
                text.split("GridColumnsToggle(").size - 1
            )
        }
    }
}
