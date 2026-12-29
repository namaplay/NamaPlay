package com.namaplay.app

import com.namaplay.app.components.SUMMARY_COLLAPSED_LINES
import com.namaplay.app.components.isHeaderDuplicateField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 128, items 9 + 11 — details page order/spacing verified
 * against the code (Claude's screenshot-only suggestions):
 * header, play/download, small genre chips (no heading),
 * summary (3 lines), cast & crew, one-card info rows,
 * similar. (Round 129 addition: the cast/director chip
 * sliders merged into the unified «دست‌اندرکاران» section;
 * round 130: qualities moved inside the info card and the
 * cast items went frameless with rectangular photos;
 * slice A: cast & crew moved BELOW the «توضیحات» info
 * card — the order/framing pins below follow all three.)
 */
class DetailsPageOrderTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private val expandable by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "ExpandableTextComponent.kt"
        )
    }
    private val movie by lazy {
        source("src/main/java/com/namaplay/app/screens/SingleMovieScreen.kt")
    }
    private val series by lazy {
        source("src/main/java/com/namaplay/app/screens/SingleSeriesScreen.kt")
    }

    @Test
    fun summaryCollapsedToThreeLines() {
        assertEquals(3, SUMMARY_COLLAPSED_LINES)
        assertTrue(expandable.contains("collapsedMaxLines: Int = 3"))
        assertTrue(
            expandable.contains("collapsedMaxLines = SUMMARY_COLLAPSED_LINES")
        )
    }

    @Test
    fun headerDuplicatesDropButReleaseDateStays() {
        assertTrue(isHeaderDuplicateField("محصول کشور", true, false, false, null))
        assertTrue(isHeaderDuplicateField("سال انتشار", false, true, false, null))
        assertTrue(isHeaderDuplicateField("مدت زمان", false, false, true, null))
        assertTrue(isHeaderDuplicateField("امتیاز فیلم", false, false, false, 8.1))
        // Full release date is not a duplicate of the header year.
        assertFalse(
            isHeaderDuplicateField("تاریخ انتشار", false, true, false, null)
        )
        // Critic score is not the header IMDb rating.
        assertFalse(
            isHeaderDuplicateField("امتیاز منتقدین", false, false, false, 8.1)
        )
        // Nothing shown in the header, nothing dropped.
        assertFalse(
            isHeaderDuplicateField("محصول کشور", false, false, false, null)
        )
        assertFalse(isHeaderDuplicateField("امتیاز", false, false, false, 0.0))
    }

    @Test
    fun sectionOrderSummaryInfoCastBelowInfoQualityInsideInfo() {
        val section = expandable.substringAfter(
            "internal fun DescriptionDetailsSection("
        )
        val summary = expandable.indexOf("// Summary first, frameless")
        val cast = expandable.indexOf("CastCrewSection(")
        val info = expandable.indexOf(
            "visible = collapsedInfoFields.isNotEmpty() ||"
        )
        // No quality section in the description any more;
        // cast renders BELOW the whole توضیحات info
        // section (movie + series share this section).
        val sectionBody = section.substringBefore(
            "private fun DescriptionFieldLabel"
        )
        assertFalse(sectionBody.contains("DescriptionQualityCard("))
        val rows = expandable.indexOf("InfoRows(collapsedInfoFields)")
        assertTrue(summary in 0 until info)
        assertTrue(info < rows)
        assertTrue(rows < cast)
        // 24dp between sections, 8dp inside.
        assertTrue(expandable.contains("Arrangement.spacedBy(24.dp)"))
        assertTrue(section.contains("Arrangement.spacedBy(8.dp)"))
        // One info card, label:value rows, subtle dividers.
        assertTrue(section.contains("HorizontalDivider("))
        assertTrue(section.contains("outlineVariant"))
    }

    @Test
    fun castCrewUnifiedFramelessPhotoCardsInitialFallback() {
        // Round 129 addition: no per-field chip rows remain in
        // the description section; one CastCrewSection instead.
        assertFalse(expandable.contains("DescriptionCreditChipsCard"))
        assertFalse(expandable.contains("creditFields.forEach"))
        val cast = source(
            "src/main/java/com/namaplay/app/components/" +
                "CastCrewSection.kt"
        )
        // Frameless heading + horizontal row, 8dp gaps.
        assertTrue(cast.contains("R.string.cast_crew_label"))
        assertTrue(cast.contains("LazyRow("))
        assertTrue(cast.contains("Arrangement.spacedBy(6.dp)")) // round131 tighter cast gaps
        // Round 130: frameless item, rectangular 3:4 photo
        // with soft 12dp corners over the initial fallback —
        // no card surface, no circle; a photo only ever comes
        // from the guarded repository.
        assertFalse(cast.contains("DetailsChipSurface("))
        assertFalse(cast.contains("CircleShape"))
        assertTrue(cast.contains("RoundedCornerShape(12.dp)"))
        assertTrue(cast.contains("aspectRatio(3f / 4f)"))
        assertTrue(cast.contains("firstOrNull()?.uppercase()"))
        assertTrue(cast.contains("AsyncImage("))
        assertTrue(cast.contains("PersonPhotoRepository.resolve("))
    }

    @Test
    fun qualitiesHorizontalChipsSameHeightNeutral() {
        val quality = expandable.substringAfter(
            "private fun DescriptionQualityCard"
        )
        // Chips wrap to the next line (FlowRow), never
        // clipped at the card edge.
        assertTrue(quality.contains("FlowRow("))
        // Small, flat informational tags (32dp, no fill/click),
        // in the card direction — never forced LTR, which put
        // them on the opposite side and bidi-reordered the text.
        assertTrue(quality.contains("Modifier.height(32.dp)"))
        assertTrue(quality.contains("informational = true"))
        assertFalse(quality.contains("LayoutDirection.Ltr"))
        assertFalse(quality.contains("primaryContainer"))
    }

    @Test
    fun genreChipsSmallNoHeadingBothScreens() {
        for (screen in listOf(movie, series)) {
            assertFalse(screen.contains("R.string.genres_label"))
            assertTrue(screen.contains(".height(32.dp)"))
        }
        // Details order on the screens: actions, genres,
        // description, similar.
        val actions = movie.indexOf("WatchDownloadActionsRow(")
        val genres = movie.indexOf("chipGenres")
        val description = movie.indexOf("DescriptionDetailsSection(")
        val similar = movie.indexOf("SimilarMoviesSection(")
        assertTrue(actions in 0 until genres)
        assertTrue(genres < description)
        assertTrue(description < similar)
    }
}
