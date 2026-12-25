package com.namaplay.app.screens

import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.navigation.AppScreens
import org.junit.Assert.assertEquals
import com.namaplay.app.screens.FavoritesHeaderLogic.TypeFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 121 — All / Movies / Series filter under the tabs
 * in the Last Watched tab only (tabs + filter collapse
 * together on scroll there), and the teaser card's own
 * watched line in the movie sheet.
 */
class FavoritesFilterRound121Test {

    @Test
    fun `type filter matches movie and series types`() {
        assertTrue(FavoritesHeaderLogic.typeMatches(TypeFilter.ALL, "movie"))
        assertTrue(FavoritesHeaderLogic.typeMatches(TypeFilter.ALL, "series"))
        assertTrue(FavoritesHeaderLogic.typeMatches(TypeFilter.MOVIES, "movie"))
        assertFalse(FavoritesHeaderLogic.typeMatches(TypeFilter.MOVIES, "series"))
        assertTrue(FavoritesHeaderLogic.typeMatches(TypeFilter.SERIES, "series"))
        assertFalse(FavoritesHeaderLogic.typeMatches(TypeFilter.SERIES, "movie"))
    }

    @Test
    fun `header collapses in both tabs, empty states keep it`() {
        assertTrue(
            FavoritesHeaderLogic.headerCollapsed(
                collapseStateCollapsed = true,
                hasContent = true, hasDisplayed = true
            )
        )
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                true, hasContent = false, hasDisplayed = true
            )
        )
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                true, hasContent = true, hasDisplayed = false
            )
        )
        assertFalse(
            FavoritesHeaderLogic.headerCollapsed(
                false, hasContent = true, hasDisplayed = true
            )
        )
    }

    @Test
    fun `teaser quality is recognised for its watched line`() {
        assertTrue(isTrailerQuality("تیزر"))
        assertTrue(isTrailerQuality("تیزر 720"))
        assertTrue(isTrailerQuality("Trailer"))
        assertFalse(isTrailerQuality("1080 زیرنویس"))
        assertFalse(isTrailerQuality(null))
    }

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("source not found: $relative")
    }

    @Test
    fun `filter row sits under tabs inside the collapse`() {
        val screen = sourceText(
            "app/src/main/java/com/namaplay/app/screens/FavoritesScreen.kt"
        )
        val collapse = screen.indexOf("visible = !tabsCollapsed")
        val tabs = screen.indexOf("favorite-tab-history", collapse)
        val filterAll = screen.indexOf("favorite-filter-all", collapse)
        val filterSeries = screen.indexOf("favorite-filter-series", collapse)
        assertTrue(collapse >= 0 && tabs > collapse)
        assertTrue(filterAll > tabs && filterSeries > filterAll)
        // Filter row is gated to the Last Watched tab only.
        val gate = screen.indexOf("if (showHistory) {", tabs)
        assertTrue(gate > tabs && gate < filterAll)
        // The history list drives the same collapse state.
        assertTrue(screen.contains("phoneHistoryListState"))
        assertTrue(screen.contains("typeFilter = typeFilter"))
    }

    @Test
    fun `favourites renamed to bookmarks in both languages`() {
        val fa = sourceText("app/src/main/res/values-fa/strings.xml")
        val en = sourceText("app/src/main/res/values/strings.xml")
        assertTrue(fa.contains(">نشانک‌ها</string>"))
        assertFalse(fa.contains("علاقه‌مندی"))
        assertTrue(en.contains(">Bookmarks</string>"))
        // Keys/logic unchanged: only the wording moved.
        assertTrue(en.contains("name=\"favorites\""))
        assertFalse(
            en.lines().any {
                it.contains("</string>") &&
                    it.substringAfter(">").contains("avorite")
            }
        )
    }

    @Test
    fun `opening downloads from a detail pops the sub-route first`() {
        // Bookmarks -> detail -> download: Downloads must not
        // stack over the detail, or later Bookmarks taps
        // restore the detail instead of opening Bookmarks.
        val plan = AppScreens.sectionNavigationPlan(
            backStackRoutes = listOf(
                "home", "favorites", "single_movie/{movieId}"
            ),
            currentRoute = "single_movie/{movieId}",
            targetRoute = "downloads"
        )
        assertEquals("favorites", plan.popToRoute)
        assertEquals("downloads", plan.navigateRoute)
        assertTrue(plan.restoreState)
        assertTrue(plan.saveState)
        for (path in listOf(
            "app/src/main/java/com/namaplay/app/screens/" +
                "SingleMovieScreen.kt",
            "app/src/main/java/com/namaplay/app/screens/" +
                "SingleSeriesScreen.kt",
            "app/src/main/java/com/namaplay/app/MainActivity.kt"
        )) {
            val src = sourceText(path)
            assertFalse(src.contains("navigate(\"downloads\")"))
            assertTrue(src.contains("navigateToSection("))
        }
    }

    @Test
    fun `teaser card renders trailer history`() {
        val section = sourceText(
            "app/src/main/java/com/namaplay/app/screens/MovieLinksSection.kt"
        )
        assertTrue(section.contains("isTrailerQuality(source.quality)"))
        assertTrue(section.contains("trailerHistory"))
        assertTrue(section.contains("WatchedProgressLine("))
    }
}
