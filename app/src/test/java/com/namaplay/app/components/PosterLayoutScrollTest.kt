package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 138, item 2 — grid/list and 2/3-column switches keep the
 * scroll position instead of jumping to the top.
 *
 * Root cause was branch-local lazy states: MovieGrid/MovieList
 * (and the Series/Country/Search/Genre twins) each created their
 * own rememberLazyGridState/rememberLazyListState, so a toggle
 * disposed the visible branch and the other started at item 0.
 * Favourites hoisted both states but never synced them, so the
 * first switch still landed at the top.
 *
 * The fix is one PosterLayoutScroll per screen above the branch,
 * owning both states; toggle callbacks capture the first visible
 * item before the mode changes and requestScrollToItem it on the
 * target layout in the same handler, then restore the within-item
 * offset as a fraction of the target item's height (grid row,
 * 2-column row, 3-column row and list row heights all differ).
 * Header anchors restore exact pixels: the header is the same
 * composable at the same width in both layouts.
 *
 * These tests pin the pure anchor math and census the wiring of
 * every screen that has the grid/list or 2/3 toggle (Explore
 * Movies/Series, Country, Genre/person results, Search,
 * Favourites). There is no Compose UI-test harness in this repo,
 * so the on-device landing itself is a phone check.
 */
class PosterLayoutScrollTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun screen(name: String): String =
        source("src/main/java/com/namaplay/app/screens/$name")

    // ---- anchor math: header ----

    @Test
    fun `header anchor restores exact pixels in both layouts`() {
        // Explore: header span is lazy item 0, toggle inside it;
        // scrolled 640px into the header when tapped.
        val anchor = PosterScrollAnchor(
            index = 0, offsetPx = 640, itemHeightPx = 1500, headerItems = 1)
        assertTrue(anchor.isHeader)
        assertEquals(640, anchor.initialRestoreOffsetPx())
        // Whatever the target layout, the header height is the
        // same composable: exact pixels, no fraction.
        assertEquals(640, anchor.restoreOffsetPx(targetItemHeightPx = 1500))
        assertEquals(640, anchor.restoreOffsetPx(targetItemHeightPx = 300))
        assertEquals(0f, anchor.offsetFraction(), 0.0001f)
    }

    @Test
    fun `search toggle-row anchor is a header anchor`() {
        // Search: header slot (0) + toggle row (1), posters from 2.
        val anchor = PosterScrollAnchor(
            index = 1, offsetPx = 24, itemHeightPx = 120, headerItems = 2)
        assertTrue(anchor.isHeader)
        assertEquals(-1, anchor.posterIndex)
        assertEquals(24, anchor.restoreOffsetPx(targetItemHeightPx = 120))
    }

    // ---- anchor math: posters across layouts ----

    @Test
    fun `grid to list keeps the poster and its scrolled fraction`() {
        // 3-column grid, first visible lazy item 31 = poster 30
        // (1 header item), halfway through a 540px row.
        val anchor = PosterScrollAnchor(
            index = 31, offsetPx = 270, itemHeightPx = 540, headerItems = 1)
        assertFalse(anchor.isHeader)
        assertEquals(30, anchor.posterIndex)
        // Phase one lands on the item itself, never past it.
        assertEquals(0, anchor.initialRestoreOffsetPx())
        // Phase two: half of a 400px list row.
        assertEquals(200, anchor.restoreOffsetPx(targetItemHeightPx = 400))
    }

    @Test
    fun `list to grid keeps the poster and its scrolled fraction`() {
        // Genre results: no header items, poster 17 is lazy item 17,
        // a quarter through a 400px list row.
        val anchor = PosterScrollAnchor(
            index = 17, offsetPx = 100, itemHeightPx = 400, headerItems = 0)
        assertEquals(17, anchor.posterIndex)
        assertEquals(135, anchor.restoreOffsetPx(targetItemHeightPx = 540))
    }

    @Test
    fun `two to three columns rescales the offset to the shorter row`() {
        // Favourites 2-column row 780px, 390px scrolled (half);
        // 3-column row is 540px, so half is 270px — carrying the
        // raw 390px would push the row most of the way off.
        val anchor = PosterScrollAnchor(
            index = 12, offsetPx = 390, itemHeightPx = 780, headerItems = 0)
        assertEquals(270, anchor.restoreOffsetPx(targetItemHeightPx = 540))
        // And back: half of the taller row again.
        val back = PosterScrollAnchor(
            index = 12, offsetPx = 270, itemHeightPx = 540, headerItems = 0)
        assertEquals(390, back.restoreOffsetPx(targetItemHeightPx = 780))
    }

    @Test
    fun `fraction is clamped so the anchor stays first visible`() {
        // Offset can include the inter-item spacing, so it may
        // reach or pass the item height; the restore must still
        // keep the anchor item itself on screen.
        val anchor = PosterScrollAnchor(
            index = 5, offsetPx = 560, itemHeightPx = 540, headerItems = 1)
        assertTrue(anchor.offsetFraction() < 1f)
        assertTrue(anchor.restoreOffsetPx(targetItemHeightPx = 400) < 400)
        val negative = PosterScrollAnchor(
            index = 5, offsetPx = -10, itemHeightPx = 540, headerItems = 1)
        assertEquals(0, negative.restoreOffsetPx(targetItemHeightPx = 400))
    }

    @Test
    fun `unknown item height restores the item at offset zero`() {
        // Detached state (resume re-read): index/offset survive
        // but the measured height may not; land on the item
        // itself rather than guessing a fraction.
        val anchor = PosterScrollAnchor(
            index = 42, offsetPx = 300, itemHeightPx = 0, headerItems = 1)
        assertEquals(0f, anchor.offsetFraction(), 0.0001f)
        assertEquals(0, anchor.restoreOffsetPx(targetItemHeightPx = 400))
        assertEquals(0, anchor.restoreOffsetPx(targetItemHeightPx = 0))
    }

    @Test
    fun `top of the list stays at the top`() {
        val anchor = PosterScrollAnchor(
            index = 0, offsetPx = 0, itemHeightPx = 1500, headerItems = 1)
        assertEquals(0, anchor.initialRestoreOffsetPx())
        assertEquals(0, anchor.restoreOffsetPx(targetItemHeightPx = 1500))
    }

    // ---- wiring census ----

    @Test
    fun `every toggle screen routes switches through the holder`() {
        val screens = listOf(
            "MoviesScreen.kt", "SeriesScreen.kt", "CountryScreen.kt",
            "GenreResultsScreen.kt", "SearchScreen.kt", "FavoritesScreen.kt"
        )
        for (name in screens) {
            val text = screen(name)
            assertTrue("$name: holder", text.contains("layoutScroll"))
            assertTrue(
                "$name: view-mode switch captured",
                text.contains("layoutScroll.switchViewMode("))
            assertTrue(
                "$name: column switch captured",
                text.contains("layoutScroll.switchGridColumns("))
            assertTrue(
                "$name: restore effect",
                text.contains("layoutScroll.RestoreEffect("))
        }
    }

    @Test
    fun `header item counts match each screen layout`() {
        // Explore/Country: one header span before the posters.
        for (name in listOf("MoviesScreen.kt", "SeriesScreen.kt", "CountryScreen.kt")) {
            assertTrue(
                name,
                screen(name).contains("rememberPosterLayoutScroll(headerItems = 1)"))
        }
        // Search: header slot + toggle row.
        assertTrue(
            screen("SearchScreen.kt")
                .contains("rememberPosterLayoutScroll(headerItems = 2)"))
        // Genre/person results and Favourites: posters from item 0.
        assertTrue(
            screen("GenreResultsScreen.kt")
                .contains("PosterLayoutScroll(headerItems = 0)"))
        assertTrue(
            screen("FavoritesScreen.kt").contains("headerItems = 0,"))
    }

    @Test
    fun `grid and list branches no longer own their lazy states`() {
        // The branch composables take the holder's states as
        // parameters (defaults only for other callers); none of
        // them creates a state in its body any more, which was
        // the dispose-and-jump-to-top root cause.
        val branchLocal = Regex("""val (gridState|listState) = rememberLazy""")
        for (name in listOf(
            "MoviesScreen.kt", "SeriesScreen.kt", "CountryScreen.kt",
            "GenreResultsScreen.kt", "SearchScreen.kt"
        )) {
            assertFalse(name, branchLocal.containsMatchIn(screen(name)))
        }
        // The holder's states are what the branches receive.
        assertTrue(screen("MoviesScreen.kt").contains("gridState = layoutScroll.gridState"))
        assertTrue(screen("MoviesScreen.kt").contains("listState = layoutScroll.listState"))
        assertTrue(screen("SeriesScreen.kt").contains("gridState = layoutScroll.gridState"))
        assertTrue(screen("SeriesScreen.kt").contains("listState = layoutScroll.listState"))
        assertTrue(screen("CountryScreen.kt").contains("gridState = layoutScroll.gridState"))
        assertTrue(screen("CountryScreen.kt").contains("listState = layoutScroll.listState"))
        assertTrue(screen("SearchScreen.kt").contains("listState = layoutScroll.listState"))
        assertTrue(screen("SearchScreen.kt").contains("val gridState = layoutScroll.gridState"))
        assertTrue(screen("GenreResultsScreen.kt").contains("state = layoutScroll.gridState"))
        assertTrue(screen("GenreResultsScreen.kt").contains("state = layoutScroll.listState"))
        // Favourites wraps its round-77 hoisted states.
        val favorites = screen("FavoritesScreen.kt")
        assertTrue(favorites.contains("gridState = phoneFavGridState"))
        assertTrue(favorites.contains("listState = phoneFavListState"))
    }

    @Test
    fun `loading and error branches still reset to the top`() {
        // Screens whose loading/error branch used to dispose the
        // branch-local states keep fresh-results-at-the-top.
        for (name in listOf(
            "MoviesScreen.kt", "SeriesScreen.kt", "CountryScreen.kt",
            "GenreResultsScreen.kt"
        )) {
            assertTrue(name, screen(name).contains("layoutScroll.reset()"))
        }
    }
}
