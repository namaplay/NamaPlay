package com.namaplay.app.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassFull
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.ModeNight
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import com.namaplay.app.data.model.ContentTypeFilter
import com.namaplay.app.data.model.DurationFilter
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.QualityFilter
import com.namaplay.app.data.model.SeriesStatusFilter
import com.namaplay.app.screens.tvCategoryIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Round 71 — app/filter icon review (Jason: some icons
 * inappropriate, e.g. horror was a moon).
 *
 * Every genre/collection/filter mapping still resolves, no two
 * real genres share an icon, and horror is never the DarkMode
 * moon the theme toggle uses (nor any other moon glyph).
 * Round 73 superseded round 71's Dangerous skull (Jason: it
 * read as an X/cross) with the custom [HorrorGhostIcon] ghost.
 */
class AppIconsGenreFilterReviewTest {

    private val realGenres = listOf(
        "اکشن", "انیمیشن + انیمه", "ترسناک", "جنگی", "خانوادگی",
        "ماجراجویی", "کمدی", "جنایی", "معمایی", "درام", "زندگی نامه",
        "ورزشی", "علمی تخیلی", "فانتزی", "هیجان انگیز", "کلاسیک",
        "تاریخی", "وسترن", "موزیک", "عاشقانه", "مستند", "رئالیتی شو",
        "آخر الزمانی", "پخش زنده", "صوتی"
    )

    private val collections = listOf(
        "250 برتر تاریخ", "محبوب ترین ها", "پیشنهاد سردبیر",
        "سریال های برتر", "سریال های بروز شده", "تازه های باحال",
        "بهترین ها در 5 ماه گذشته", "بیشترین دانلود ها",
        "پیشنهادی هفته", "مسابقات ورزشی",
        "اسکار 2021", "اسکار 2023", "اسکار 2024", "اسکار 2025",
        "اسکار 2026", "گلدن گلوب 2024", "گلدن گلوب 2025"
    )

    @Test
    fun horrorIsGhostNotSkullCrossMoonOrThemeIcon() {
        val horror = genreIconForTitle("ترسناک")
        // Round 73: custom ghost, not the round-71 Dangerous
        // skull-and-crossbones that read as an X/cross.
        assertEquals(HorrorGhostIcon, horror)
        assertNotEquals(Icons.Default.Dangerous, horror)
        assertNotEquals(Icons.Default.DarkMode, horror)
        assertNotEquals(Icons.Default.LightMode, horror)
        assertNotEquals(Icons.Default.ModeNight, horror)
        assertNotEquals(Icons.Default.NightsStay, horror)
        // Details chips use the same mapping.
        assertEquals(horror, genreChipIcon("ترسناک"))
    }

    @Test
    fun everyGenreHasADistinctIcon() {
        assertEquals(25, realGenres.size)
        val icons = realGenres.map { title ->
            genreIconForTitle(title).also {
                assertNotNull("no icon for genre $title", it)
            }
        }
        assertEquals(
            "two real genres share an icon",
            icons.size, icons.toSet().size
        )
    }

    @Test
    fun everyCollectionHasAnIconAndAwardKindsDiffer() {
        assertEquals(17, collections.size)
        for (title in collections) {
            assertNotNull("no icon for collection $title", genreIconForTitle(title))
        }
        // Non-award collections are pairwise distinct; award years
        // share within their award but Oscar != Golden Globe.
        val nonAward = collections.take(10).map { genreIconForTitle(it) }
        assertEquals(nonAward.size, nonAward.toSet().size)
        assertEquals(
            genreIconForTitle("اسکار 2021"), genreIconForTitle("اسکار 2026")
        )
        assertEquals(
            genreIconForTitle("گلدن گلوب 2024"),
            genreIconForTitle("گلدن گلوب 2025")
        )
        assertNotEquals(
            genreIconForTitle("اسکار 2026"), genreIconForTitle("گلدن گلوب 2025")
        )
        // Future award years still covered.
        assertNotNull(genreIconForTitle("اسکار 2027"))
        assertNotNull(genreIconForTitle("گلدن گلوب 2026"))
    }

    @Test
    fun iconReplacementsAreInPlace() {
        assertEquals(Icons.Default.Fingerprint, genreIconForTitle("جنایی"))
        // Round 72 superseded the round-71 whistle with a football.
        assertEquals(Icons.Default.SportsSoccer, genreIconForTitle("ورزشی"))
        assertEquals(Icons.Default.Terrain, genreIconForTitle("وسترن"))
        // Round 72 superseded the round-71 waving person with an eye.
        assertEquals(Icons.Default.Visibility, genreIconForTitle("رئالیتی شو"))
        assertEquals(Icons.Default.Today, genreIconForTitle("پیشنهادی هفته"))
        assertEquals(
            Icons.Default.MilitaryTech, genreIconForTitle("گلدن گلوب 2025")
        )
        assertEquals(Icons.Default.Star, sortIcon(FilterType.BY_IMDB))
        // Hourglass fill rises with duration.
        assertEquals(
            Icons.Default.HourglassEmpty, durationIcon(DurationFilter.UNDER_90)
        )
        assertEquals(
            Icons.Default.HourglassTop,
            durationIcon(DurationFilter.FROM_90_TO_120)
        )
        assertEquals(
            Icons.Default.HourglassFull, durationIcon(DurationFilter.OVER_120)
        )
        // TV categories agree with the genre/type mappings.
        assertEquals(Icons.Default.Tv, tvCategoryIcon("سریال"))
        assertEquals(Icons.Default.Videocam, tvCategoryIcon("مستند"))
        assertEquals(
            genreIconForTitle("مستند"), tvCategoryIcon("documentary")
        )
    }

    @Test
    fun everyFilterGroupIsCompleteAndDistinctWithinGroup() {
        val groups = listOf(
            SeriesStatusFilter.values().map { statusIcon(it) },
            FilterType.values().map { sortIcon(it) },
            QualityFilter.values().map { qualityIcon(it) },
            DurationFilter.values().map { durationIcon(it) },
            ContentTypeFilter.values().map { contentTypeIcon(it) }
        )
        for (icons in groups) {
            icons.forEach { assertNotNull(it) }
            assertEquals(icons.size, icons.toSet().size)
        }
    }
}
