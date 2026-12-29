package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 132 addition (Jason, person screen shot 3, Bryan
 * Cranston): on the genre/person results screen the sort
 * chips move BESIDE the Movies/Series tabs in one
 * horizontally scrolling row — no second row below the
 * tabs — and no label is ever truncated (intrinsic chip
 * widths inside the LazyRow, one non-wrapping line each,
 * fa/en at any font size; the row scrolls further instead).
 *
 * Slice A (Jason, Aaron Paul shot): the five sort chips
 * still overflowed that row and were cut at the edge, so
 * they collapse into ONE sort chip in the same row beside
 * Movies/Series — it shows the current sort's full label
 * and opens a menu with all five full labels.
 *
 * Census of the similar screens (same round): only
 * GenreResultsScreen had the identical tabs-row +
 * sort-chips-row-below pattern, and it is the one shared
 * screen behind genre, person and collection titles, so
 * all three get the one row. The others are different
 * patterns and stay untouched: Explore (draggable
 * Movies/Series/Live TV tabs, then each tab's own
 * GenreFilterSection pill row), Country (no type tabs;
 * sort is a header dropdown), Search (no type tabs; the
 * shared GenreFilterSection), Bookmarks (full-width
 * segmented tabs + the round-121 All/Movies/Series
 * segmented filter under them) and Downloads (segmented
 * tabs + search/sort-disc row, no sort chips).
 */
class TabsSortOneRowTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun screen(name: String): String = source(
        "src/main/java/com/namaplay/app/screens/$name"
    )

    private val results by lazy { screen("GenreResultsScreen.kt") }

    /** The tabs+sort area only: from its comment to the grid. */
    private val rowArea: String by lazy {
        results.substringAfter(
            "// Slice A (Jason, person screen shot):"
        ).substringBefore("// Reset scroll position when switching tabs.")
    }

    @Test
    fun tabsAndOneSortChipShareOneScrollingRow() {
        // Exactly one LazyRow in the whole screen, and it is
        // the tabs+sort row: tabs first, divider, then the
        // ONE sort chip (slice A — no five-chip sort group).
        assertEquals(1, results.split("LazyRow(").size - 1)
        assertEquals(1, rowArea.split("LazyRow(").size - 1)
        // No plain Row left in the area (the old tabs row and
        // the old sort row below it are both gone).
        assertFalse(rowArea.contains("\n        Row("))
        val tabs = rowArea.indexOf("GenreResultsTab.values()")
        val divider = rowArea.indexOf("tabs-sort-divider")
        val sortChip = rowArea.indexOf("item(key = \"results-sort\")")
        assertTrue(tabs >= 0)
        assertTrue(divider > tabs)
        assertTrue(sortChip > divider)
        // Two chip composables only: the tab chip (rendered
        // per tab) and the single sort chip. The five sorts
        // live in its menu, not as chips.
        assertEquals(2, rowArea.split("FilterChip(").size - 1)
        assertEquals(1, rowArea.split("GlassDropdownMenu(").size - 1)
        assertEquals(1, rowArea.split("DropdownMenuItem(").size - 1)
        assertTrue(rowArea.contains("onClick = { showSortMenu = true }"))
        assertTrue(rowArea.contains("expanded = showSortMenu"))
        // The chip shows the CURRENT sort, highlighted only
        // while a non-default sort is active.
        assertTrue(
            rowArea.contains(
                "val sortActive = selectedSort != FilterType.DEFAULT"
            )
        )
        assertTrue(rowArea.contains("sortIcon(selectedSort)"))
        assertTrue(rowArea.contains("Icons.Default.ExpandMore"))
    }

    @Test
    fun labelsAreNeverTruncated() {
        // Intrinsic widths: no weight and no fixed chip width
        // in the row (the divider's 1dp is the only width).
        assertFalse(rowArea.contains(".weight("))
        assertEquals(1, rowArea.split(".width(").size - 1)
        assertTrue(rowArea.contains(".width(1.dp)"))
        // Tab label, sort-chip label and menu label: one
        // line, never wrapping, never ellipsised — the
        // LazyRow scrolls and the menu widens instead, at
        // any font size (full labels in the menu, slice A).
        assertEquals(3, rowArea.split("maxLines = 1").size - 1)
        assertEquals(3, rowArea.split("softWrap = false").size - 1)
        assertFalse(rowArea.contains("TextOverflow"))
        // Full fa/en labels behind those chips.
        val en = source("src/main/res/values/strings.xml")
        val fa = source("src/main/res/values-fa/strings.xml")
        for ((name, enText, faText) in listOf(
            Triple("movies", "Movies", "فیلم‌ها"),
            Triple("series", "Series", "سریال‌ها"),
            Triple("sort_default", "Default", "پیش‌فرض"),
            Triple("sort_by_year", "By Year", "بر اساس سال"),
            Triple("sort_by_imdb", "By IMDb", "بر اساس IMDb"),
            Triple("sort_newest", "Newest", "جدیدترین"),
            Triple("sort_oldest", "Oldest", "قدیمی‌ترین")
        )) {
            assertTrue(en.contains("<string name=\"$name\">$enText</string>"))
            assertTrue(fa.contains("<string name=\"$name\">$faText</string>"))
        }
    }

    @Test
    fun tabAndSortBehaviourUnchanged() {
        // Same tabs, same five sorts (votes sort already
        // removed earlier in round 132 — not re-added here),
        // same actions and TV focus keys as the two-row layout.
        assertTrue(rowArea.contains("R.string.movies"))
        assertTrue(rowArea.contains("R.string.series"))
        assertTrue(rowArea.contains("onClick = { selectedTab = tab }"))
        assertTrue(rowArea.contains("tvFocusItem(\"genre-tab-\${tab.name}\")"))
        for (sort in listOf(
            "FilterType.DEFAULT", "FilterType.BY_YEAR",
            "FilterType.BY_IMDB", "FilterType.NEWEST",
            "FilterType.OLDEST"
        )) {
            assertTrue(rowArea.contains(sort))
        }
        assertFalse(rowArea.contains("vote", ignoreCase = true))
        // Picking a menu sort applies it to both tabs and
        // closes the menu; the selected menu row is checked
        // and takes TV initial focus.
        assertTrue(rowArea.contains("selectedSort = sort"))
        assertTrue(rowArea.contains("showSortMenu = false"))
        assertTrue(rowArea.contains(".selectFilterType(sort)"))
        assertEquals(
            2, rowArea.split(".selectFilterType(sort)").size - 1
        )
        assertTrue(rowArea.contains("Icons.Default.Check"))
        assertTrue(rowArea.contains("tvDialogInitialFocus()"))
        assertTrue(
            rowArea.contains("tvFocusItem(\"results-sort\")")
        )
        assertTrue(rowArea.contains("sortIcon(sort)"))
    }

    @Test
    fun genrePersonAndCollectionTitlesShareTheScreen() {
        // One shared FilteredResultsScreen behind the genre
        // entry (genre and collection titles alike) and the
        // person entry, so the one row applies to all three.
        assertEquals(
            2, results.split("FilteredResultsScreen(\n        filter =")
                .size - 1
        )
        assertTrue(results.contains("fun GenreResultsScreen("))
        assertTrue(results.contains("fun PersonResultsScreen("))
    }

    @Test
    fun censusOtherScreensKeepTheirOwnPattern() {
        // Explore: draggable tabs + each tab's filter section.
        val home = screen("HomeScreen.kt")
        assertTrue(home.contains("DraggableDiscoverTab("))
        assertTrue(screen("MoviesScreen.kt").contains("GenreFilterSection("))
        // Country: no type tabs, sort stays a header dropdown.
        val country = screen("CountryScreen.kt")
        assertFalse(country.contains("GenreResultsTab"))
        assertTrue(country.contains("DropdownMenu("))
        // Search: no type tabs, shared filter section.
        val search = screen("SearchScreen.kt")
        assertFalse(search.contains("GenreResultsTab"))
        assertTrue(search.contains("GenreFilterSection("))
        // Bookmarks: segmented tabs + round-121 type filter.
        val favorites = screen("FavoritesScreen.kt")
        assertTrue(favorites.contains("CompactLibraryTab("))
        assertTrue(favorites.contains("FavoritesHeaderLogic.TypeFilter"))
        // Downloads: segmented tabs + sort disc, no sort chips.
        val downloads = screen("DownloadsScreen.kt")
        assertTrue(downloads.contains("private fun DownloadsTabs("))
        assertTrue(downloads.contains("private fun DownloadsSortDisc("))
    }
}
