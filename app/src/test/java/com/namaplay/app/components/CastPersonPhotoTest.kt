package com.namaplay.app.components

import com.namaplay.app.data.repository.PERSON_PHOTO_CACHE_MAX_ENTRIES
import com.namaplay.app.data.repository.PERSON_PHOTO_DISPLAY_CONVERTED_WIDTH_PX
import com.namaplay.app.data.repository.PERSON_PHOTO_DISPLAY_WIDTH_PX
import com.namaplay.app.data.repository.PERSON_PHOTO_LARGER_WIDTH_PX
import com.namaplay.app.data.repository.PERSON_PHOTO_THUMB_WIDTH_PX
import com.namaplay.app.data.repository.personPhotoDisplayUrl
import com.namaplay.app.data.repository.personPhotoLargerUrl
import com.namaplay.app.data.repository.personPhotoThumbnailUrl
import com.namaplay.app.data.repository.wikipediaPersonPhotoUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 132, slices B+C — cast/person photos only:
 * 1) low volume like posters: the cast card (96×128dp) and
 *    the person header's round photo (40dp) display the
 *    shared 250px Wikimedia thumbnail (120px converted)
 *    (a rewritten 320px/800px width is HTTP 400 — Wikimedia
 *    serves standard widths only) through a Coil request
 *    sized to the display box in px (no full-size download
 *    or decode; memory + disk cache on, the app-wide bounded
 *    caches), and the resolved-URL cache is capped;
 * 2) tapping the person header's round photo — only when a
 *    photo exists — opens the shared poster
 *    FullscreenImageViewer (zoom/pan/close/download/copy/
 *    share) on the bounded 330px display file; no photo =
 *    Person icon, not clickable. fa/en label for the photo.
 */
class CastPersonPhotoTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private val cast by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "CastCrewSection.kt"
        )
    }
    private val results by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "GenreResultsScreen.kt"
        )
    }
    private val personPhoto by lazy {
        source(
            "src/main/java/com/namaplay/app/data/repository/" +
                "PersonPhoto.kt"
        )
    }
    private val viewer by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "FullscreenImageViewer.kt"
        )
    }

    // ---- 1) Thumbnail / fullscreen URL variants ----

    @Test
    fun thumbWidthMatchesWikipediaThumbRequest() {
        // 330 is a Wikimedia standard thumbnail width; 320
        // and 800 are not (rewritten URLs answer HTTP 400).
        assertEquals(250, PERSON_PHOTO_THUMB_WIDTH_PX)
        // The batch lookup asks Wikipedia for exactly that
        // thumbnail, so the card/header URL is byte-identical
        // to the resolved one (shared cache).
        assertTrue(
            wikipediaPersonPhotoUrl("en", listOf("Bryan Cranston"))
                .contains("pithumbsize=250")
        )
        assertTrue(
            wikipediaPersonPhotoUrl("fa", listOf("اصغر فرهادی"))
                .contains("pithumbsize=250")
        )
    }

    @Test
    fun wikimediaSizesAreBoundedNeverOriginal() {
        val thumb = "https://thumb.wikimedia.org/wikipedia/commons/" +
            "thumb/a/ab/Bryan_Cranston.jpg/330px-Bryan_Cranston.jpg"
        assertEquals(
            thumb.replace("330px-", "250px-"),
            personPhotoThumbnailUrl(thumb)
        )
        // Round 137, tightened on Jason's low-volume report:
        // fullscreen display is the 330px standard width
        // (estimated ~28-54 KB from the sampled 16-31 KB
        // 250px JPEGs — poster-thumbnail volume, not the
        // old 500px file at ~2.3x the bytes), higher-quality
        // choice 960px — never the original file.
        assertEquals(330, PERSON_PHOTO_DISPLAY_WIDTH_PX)
        assertEquals(500, PERSON_PHOTO_DISPLAY_CONVERTED_WIDTH_PX)
        assertEquals(960, PERSON_PHOTO_LARGER_WIDTH_PX)
        assertEquals(
            thumb,
            personPhotoDisplayUrl(thumb)
        )
        assertFalse(
            personPhotoDisplayUrl(thumb).contains("500px-")
        )
        assertEquals(
            thumb.replace("330px-", "960px-"),
            personPhotoLargerUrl(thumb)
        )
        val fa = "https://thumb.wikimedia.org/wikipedia/fa/" +
            "thumb/3/34/Actor.jpg/330px-Actor.jpg" +
            "?utm_source=fa.wikipedia.org"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/fa/" +
                "thumb/3/34/Actor.jpg/250px-Actor.jpg",
            personPhotoThumbnailUrl(fa)
        )
        // An original the API handed back directly is NOT
        // displayed as-is any more (the ~3 MB leak): a
        // standard thumbnail is constructed from it.
        val original = "https://upload.wikimedia.org/wikipedia/" +
            "commons/a/ab/Bryan_Cranston.jpg"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Bryan_Cranston.jpg/" +
                "250px-Bryan_Cranston.jpg",
            personPhotoThumbnailUrl(original)
        )
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Bryan_Cranston.jpg/" +
                "330px-Bryan_Cranston.jpg",
            personPhotoDisplayUrl(original)
        )
        for (url in listOf(thumb, fa, original)) {
            assertFalse(
                personPhotoThumbnailUrl(url).contains("320px-")
            )
            assertFalse(
                personPhotoLargerUrl(url).contains("800px-")
            )
        }
    }

    @Test
    fun tvmazeMediumForDisplayUntouchedOnlyAsChoice() {
        val medium = "https://static.tvmaze.com/uploads/images/" +
            "medium_portrait/1/2345.jpg"
        val untouched = "https://static.tvmaze.com/uploads/images/" +
            "original_untouched/1/2345.jpg"
        assertEquals(medium, personPhotoThumbnailUrl(medium))
        assertEquals(medium, personPhotoThumbnailUrl(untouched))
        assertEquals(medium, personPhotoDisplayUrl(medium))
        assertEquals(medium, personPhotoDisplayUrl(untouched))
        // Higher quality is the explicit choice only.
        assertEquals(untouched, personPhotoLargerUrl(medium))
        assertEquals(untouched, personPhotoLargerUrl(untouched))
    }

    @Test
    fun convertedDisplayStays500Because330ConversionIs400() {
        // Non-JPEG sources convert to JPEG; that conversion
        // serves 120/500/960px only (330px is HTTP 400,
        // verified live round 137), so fullscreen keeps the
        // smallest serving converted width above the thumb.
        val png = "https://upload.wikimedia.org/wikipedia/" +
            "commons/a/ab/Actor.png"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/120px-Actor.png.jpg",
            personPhotoThumbnailUrl(png)
        )
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/500px-Actor.png.jpg",
            personPhotoDisplayUrl(png)
        )
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/" +
                "thumb/a/ab/Actor.png/960px-Actor.png.jpg",
            personPhotoLargerUrl(png)
        )
    }

    @Test
    fun ambientGlowExtractsFromCachedThumbnailNotDisplayFile() {
        // The 96px ambient decode must ride the smaller
        // variant the header already cached; extracting
        // from the display URL raced the AsyncImage fetch
        // and could download the fullscreen file twice.
        assertTrue(
            viewer.contains(
                "val ambientSourceUrl = smallerImageUrl"
            )
        )
        assertTrue(
            viewer.contains(
                "extractAmbient(context, ambientSourceUrl)"
            )
        )
        assertFalse(
            viewer.contains("extractAmbient(context, imageUrl)")
        )
        // No prefetch of any person-photo size anywhere in
        // the viewer: display/larger load only on tap/choice.
        assertFalse(viewer.contains("enqueue("))
    }

    @Test
    fun unrecognisedUrlsAreRejectedNotDownloaded() {
        assertEquals("", personPhotoThumbnailUrl("  "))
        assertEquals(
            "",
            personPhotoThumbnailUrl("https://example.com/photo.jpg")
        )
        assertEquals(
            "",
            personPhotoDisplayUrl("https://example.com/photo.jpg")
        )
        assertEquals(
            "",
            personPhotoThumbnailUrl(
                "https://m.media-amazon.com/images/M/a.jpg"
            )
        )
        assertEquals(
            "",
            personPhotoLargerUrl(
                "https://m.media-amazon.com/images/M/a.jpg"
            )
        )
    }

    // ---- 1) Display sites: sized Coil requests ----

    @Test
    fun castCardRequestsThumbnailAtCardPx() {
        val card = cast.substringAfter("private fun CastCrewCard")
        assertTrue(card.contains("personPhotoThumbnailUrl(photoUrl)"))
        assertTrue(card.contains("96.dp.roundToPx()"))
        assertTrue(card.contains("128.dp.roundToPx()"))
        assertTrue(card.contains(".memoryCachePolicy(CachePolicy.ENABLED)"))
        assertTrue(card.contains(".diskCachePolicy(CachePolicy.ENABLED)"))
        // The card tap still opens the person screen — the
        // fullscreen viewer is the header photo's, not the
        // card's.
        assertFalse(cast.contains("FullscreenImageViewer"))
        assertFalse(card.contains(".data(photoUrl)"))
    }

    @Test
    fun personHeaderRequestsThumbnailAtHeaderPx() {
        val header = results.substringAfter(
            "// Round 130: a person instead gets their round"
        ).substringBefore("genreChipIcon")
        assertTrue(header.contains(".size(40.dp)"))
        assertTrue(header.contains("personPhotoThumbnailUrl(photoUrl)"))
        assertEquals(
            2, header.split("40.dp.roundToPx()").size - 1
        )
        assertTrue(header.contains("CachePolicy.ENABLED"))
        // Same thumbnail bucket as the cast card, so the
        // header reuses the card's cached bytes.
        assertFalse(header.contains("personPhotoDisplayUrl(photoUrl)"))
    }

    @Test
    fun resolvedUrlCacheIsCapped() {
        assertEquals(500, PERSON_PHOTO_CACHE_MAX_ENTRIES)
        assertTrue(
            personPhoto.contains(
                "memory.size <= PERSON_PHOTO_CACHE_MAX_ENTRIES"
            )
        )
        // Pruned on both disk load and disk save.
        assertTrue(personPhoto.split("pruneCache()").size - 1 >= 3)
    }

    // ---- 2) Header photo tap → shared fullscreen viewer ----

    @Test
    fun headerPhotoTapOpensSharedFullscreenViewer() {
        // Clickable (button role + TV focus) only inside the
        // photo-exists branch; the no-photo icon circle has
        // no clickable at all.
        val header = results.substringAfter(
            "// Round 130: a person instead gets their round"
        ).substringBefore("genreChipIcon")
        val photoBranch = header.indexOf("if (personPhotoUrl != null)")
        val clickable = header.indexOf(
            ".clickable(role = Role.Button)"
        )
        assertTrue(photoBranch >= 0)
        assertTrue(clickable > photoBranch)
        assertTrue(header.contains("tvFocusItem(\"person-photo\")"))
        assertTrue(
            header.contains("showPersonPhotoFullscreen = true")
        )
        assertTrue(header.contains("Icons.Default.Person"))
        // The viewer: shared component, bounded display file,
        // person name as title, close resets the state —
        // and only for person results with a photo.
        assertTrue(results.contains("FullscreenImageViewer("))
        assertTrue(
            results.contains(
                "imageUrl = personPhotoDisplayUrl(photoUrl)"
            )
        )
        assertTrue(results.contains("title = filter.name"))
        assertTrue(
            results.contains(
                "onClose = { showPersonPhotoFullscreen = false }"
            )
        )
        assertTrue(
            results.contains("filter is ResultsFilter.Person &&")
        )
        // Genre results keep their genre icon, unchanged.
        assertTrue(results.contains("genreChipIcon(it)"))
    }

    @Test
    fun sharedViewerKeepsPosterCapabilities() {
        // Reuse means the person photo gets exactly the
        // poster's viewer: pinch zoom/pan, close, and the
        // download / copy-link / share actions.
        assertTrue(viewer.contains(".transformable(transformState)"))
        assertTrue(viewer.contains("PosterAction.DOWNLOAD"))
        assertTrue(viewer.contains("PosterAction.COPY"))
        assertTrue(viewer.contains("PosterAction.SHARE"))
        assertTrue(viewer.contains("Icons.Default.Close"))
        assertTrue(viewer.contains("BackHandler(onBack = onClose)"))
    }

    @Test
    fun personPhotoLabelInFaAndEn() {
        assertTrue(
            results.contains("R.string.person_photo_of, filter.name")
        )
        val en = source("src/main/res/values/strings.xml")
        val fa = source("src/main/res/values-fa/strings.xml")
        assertTrue(
            en.contains(
                "<string name=\"person_photo_of\">" +
                    "Photo of %1\$s</string>"
            )
        )
        assertTrue(
            fa.contains(
                "<string name=\"person_photo_of\">عکس %1\$s</string>"
            )
        )
    }
}
