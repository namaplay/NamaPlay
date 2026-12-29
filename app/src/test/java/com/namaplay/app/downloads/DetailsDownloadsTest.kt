package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 129 (Worker B) — details chips + downloads filter.
 *
 * 1) Genre chips and cast/director chips showed an extra
 * outer border/frame around each chip (double border): they
 * were GlassCards, whose surface edge/elevation sat outside
 * the stacked glass border. Quality chips carried the same
 * frame. All three are now one [DetailsChipSurface] — one
 * fill, one border, no card/shadow/wrapper — with taps,
 * sizes and labels preserved, fa/en, glass/light/dark.
 *
 * 2) Downloads: the round-128 six-chip row reverts to a
 * single row — status-filter button (selected full label)
 * beside «مکث همه» / «ادامهٔ همه», tapping opens the
 * «وضعیت بارگیری» sheet with the six full options, selected
 * marked. Intrinsic buttons, horizontal scroll if needed,
 * no ellipsis at any font size.
 */
class DetailsDownloadsTest {

    private fun source(path: String): String {
        val candidates = listOf(
            File(path), File("app/$path"), File("../$path")
        )
        return candidates.first { it.exists() }.readText()
    }

    private val chipSurface by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "DetailsChip.kt"
        )
    }
    private val expandable by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "ExpandableTextComponent.kt"
        )
    }
    private val movie by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "SingleMovieScreen.kt"
        )
    }
    private val series by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "SingleSeriesScreen.kt"
        )
    }
    private val downloads by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "DownloadsScreen.kt"
        )
    }

    // ---- One chip surface: one fill, one border, no frame ----

    @Test
    fun chipSurfaceSingleBorderNoCardFrame() {
        // Exactly one border draw and one fill.
        assertEquals(
            1,
            Regex("\\.border\\(").findAll(chipSurface).count()
        )
        assertEquals(
            1,
            Regex("\\.background\\(").findAll(chipSurface).count()
        )
        // Glass fill in glass styles, plain surfaceVariant in
        // DEFAULT (glassFill decides); border readable in both
        // (outlineVariant / onSurface alpha), light and dark.
        assertTrue(chipSurface.contains("glassFill(scheme.surfaceVariant)"))
        assertTrue(chipSurface.contains("scheme.outlineVariant"))
        assertTrue(chipSurface.contains("copy(alpha = 0.18f)"))
        assertTrue(chipSurface.contains("VisualStyle.DEFAULT"))
        // No card, elevation, shadow or neon tint — the outer
        // frame cannot come back through this surface.
        assertFalse(chipSurface.contains("GlassCard("))
        assertFalse(chipSurface.contains("CardDefaults"))
        assertFalse(chipSurface.contains("cardElevation"))
        assertFalse(chipSurface.contains(".shadow("))
        assertFalse(chipSurface.contains("neonTint"))
        // Tap preserved as a button; inert without a handler.
        assertTrue(chipSurface.contains("Role.Button"))
        assertTrue(chipSurface.contains("clickable(role = Role.Button"))
    }

    @Test
    fun genreChipsSingleSurfaceTapPreservedBothScreens() {
        for ((screen, focusKey) in listOf(
            movie to "movie-genre-",
            series to "series-genre-"
        )) {
            val genres = screen.substringAfter("chipGenres")
                .substringBefore("DescriptionDetailsSection(")
            // The chip is the single surface, not a GlassCard.
            assertTrue(genres.contains("DetailsChipSurface("))
            assertFalse(genres.contains("Card("))
            assertFalse(genres.contains("CardDefaults"))
            // Tap, size, focus and label/icon unchanged.
            assertTrue(
                genres.contains(
                    "navController?.navigate(\"genre/\${genre.id}\")"
                )
            )
            assertTrue(genres.contains(".height(32.dp)"))
            assertTrue(genres.contains(focusKey))
            assertTrue(genres.contains("genreChipIcon(genre.title)"))
            assertTrue(genres.contains("GenreTranslations.displayGenre("))
        }
    }

    @Test
    fun castCrewCardsSingleSurfaceTapPreserved() {
        // Round 129 addition: the cast/director chips merged
        // into unified Cast & Crew items; round 130 made them
        // frameless (no chip surface/card frame, rectangular
        // 3:4 photo, soft 12dp corners, no circle) with the
        // same Explore-filter tap/focus.
        val cast = source(
            "src/main/java/com/namaplay/app/components/" +
                "CastCrewSection.kt"
        )
        assertFalse(cast.contains("DetailsChipSurface("))
        assertFalse(cast.contains("GlassCard"))
        assertTrue(cast.contains("handler(person.name, person.kind)"))
        assertTrue(cast.contains("tvFocusItem(\"cast-crew-"))
        assertFalse(cast.contains("CircleShape"))
        assertTrue(cast.contains("RoundedCornerShape(12.dp)"))
        assertTrue(cast.contains("aspectRatio(3f / 4f)"))
        assertTrue(cast.contains("person.name"))
        // And the description section renders exactly that one
        // section instead of per-field chip rows.
        assertTrue(expandable.contains("CastCrewSection("))
        assertFalse(expandable.contains("DescriptionCreditChipsCard"))
    }

    @Test
    fun qualityChipsCensusSameSingleSurface() {
        val quality = expandable
            .substringAfter("private fun DescriptionQualityCard")
        assertTrue(quality.contains("DetailsChipSurface("))
        // No GlassCard chip remains in the quality row (the
        // unparseable fallback field card is a different,
        // labelled surface and stays).
        val pills = quality.substringAfter("pills.forEach")
        assertFalse(pills.contains("Card("))
        assertFalse(pills.contains("CardDefaults"))
        // Height and size-in-pill text unchanged, still inert.
        assertTrue(pills.contains("Modifier.height(32.dp)"))
        assertTrue(pills.contains("informational = true"))
        assertTrue(pills.contains("qualityPillText(token, size, language)"))
        assertFalse(pills.contains("onClick"))
    }

    // ---- Downloads: single row + status sheet ----

    private fun controlsSegment(): String {
        val start = downloads.indexOf(
            "private fun DownloadsBulkControls"
        )
        val end = downloads.indexOf("/** Sort disc", start)
        assertTrue(start >= 0 && end > start)
        return downloads.substring(start, end)
    }

    @Test
    fun downloadsSingleRowFilterPauseResume() {
        val segment = controlsSegment()
        // Order in the one row: filter, pause, resume.
        val filter = segment.indexOf("selectedFilterLabel")
        val pause = segment.indexOf("R.string.downloads_pause_all")
        val resume = segment.indexOf("R.string.downloads_resume_all")
        assertTrue(filter in 0 until pause)
        assertTrue(pause < resume)
        // One scrolling row, intrinsic buttons, no chip row,
        // no weight split, no ellipsis anywhere in controls.
        assertEquals(
            1,
            Regex("horizontalScroll\\(")
                .findAll(segment).count()
        )
        assertFalse(segment.contains("DownloadsStatusFilterChip"))
        assertFalse(segment.contains("buttonMinWidth"))
        assertFalse(segment.contains("TextOverflow.Ellipsis"))
        assertTrue(segment.contains("softWrap = false"))
        assertTrue(segment.contains("overflow = TextOverflow.Visible"))
        // Filter button: selected full label + expand affordance
        // + «وضعیت بارگیری: <label>» announcement; pause/resume
        // wiring untouched.
        assertTrue(
            segment.contains(
                "downloadsStatusFilterLabel(statusFilter)"
            )
        )
        assertTrue(segment.contains("Icons.Default.ExpandMore"))
        assertTrue(segment.contains("statusFilterTitle"))
        assertTrue(segment.contains("enabled = canPauseAll"))
        assertTrue(segment.contains("enabled = canResumeAll"))
        assertTrue(segment.contains("onClick = onPauseAll"))
        assertTrue(segment.contains("onClick = onResumeAll"))
    }

    @Test
    fun downloadsStatusSheetSixFullOptionsSelectedMarked() {
        val segment = controlsSegment()
        val sheet = segment.substringAfter(
            "private fun DownloadsStatusFilterSheet"
        )
        // Titled sheet on the glass dialog surface.
        assertTrue(segment.contains("AppModalBottomSheet("))
        assertTrue(segment.contains("glassDialogColor()"))
        assertTrue(
            sheet.contains("R.string.downloads_status_filter")
        )
        // All six options, in order, full labels via the one
        // label mapping (fa/en strings asserted in round 128).
        assertTrue(
            sheet.contains("DownloadStatusFilter.entries.forEach")
        )
        assertEquals(
            listOf(
                DownloadStatusFilter.ALL,
                DownloadStatusFilter.DOWNLOADING,
                DownloadStatusFilter.PAUSED,
                DownloadStatusFilter.QUEUED,
                DownloadStatusFilter.COMPLETED,
                DownloadStatusFilter.FAILED
            ),
            DownloadStatusFilter.entries.toList()
        )
        for (res in listOf(
            "R.string.downloads_filter_all",
            "R.string.downloads_filter_downloading",
            "R.string.downloads_filter_paused",
            "R.string.downloads_filter_queued",
            "R.string.downloads_filter_completed",
            "R.string.downloads_filter_failed"
        )) {
            assertTrue(res, segment.contains(res))
        }
        // Selected marked: radio semantics, the ONE filled
        // check-circle (slice A: no duplicate plain check
        // at the row's end), primary fill/border, semibold;
        // unselected glass.
        assertTrue(sheet.contains("role = Role.RadioButton"))
        assertTrue(sheet.contains("Icons.Default.CheckCircle"))
        assertTrue(sheet.contains("Icons.Default.RadioButtonUnchecked"))
        assertFalse(sheet.contains("Icons.Default.Check,"))
        assertTrue(sheet.contains("copy(alpha = 0.18f)"))
        assertTrue(sheet.contains("copy(alpha = 0.8f)"))
        assertTrue(sheet.contains("FontWeight.SemiBold"))
        assertTrue(sheet.contains("glassFill("))
        // Full label at any font: wraps, never ellipsises;
        // row height grows with the font.
        assertFalse(sheet.contains("TextOverflow.Ellipsis"))
        assertTrue(sheet.contains("maxLines = 2"))
        assertTrue(sheet.contains("heightIn(min = 48.dp)"))
        // Tap applies and closes (wired in the controls).
        assertTrue(segment.contains("showFilterSheet = false"))
        assertTrue(segment.contains("onStatusFilterChange(option)"))
    }
}
