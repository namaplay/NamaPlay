package com.namaplay.app.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CrisisAlert
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Whatshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Round 72 — genre/collection icon review round 2 (Jason's
 * screenshots of both lists).
 *
 * Every real genre and every collection kind resolves to an icon,
 * all of them pairwise distinct — within the genre list, within
 * the Collections list, and across both lists (a details page can
 * show a genre chip and a collection chip side by side). The only
 * sharing left is deliberate: award years share within their
 * award (Oscar != Golden Globe) and the country/language
 * details-chip rows share Translate. Details chips use the exact
 * same mapping ([genreChipIcon] delegates to [genreIconForTitle]).
 */
class GenreIconsDistinctnessTest {

    /** The 25 real genres in the All Genres picker (API titles). */
    private val realGenres = listOf(
        "اکشن", "انیمیشن + انیمه", "ترسناک", "جنگی", "خانوادگی",
        "ماجراجویی", "کمدی", "جنایی", "معمایی", "درام", "زندگی نامه",
        "ورزشی", "علمی تخیلی", "فانتزی", "هیجان انگیز", "کلاسیک",
        "تاریخی", "وسترن", "موزیک", "عاشقانه", "مستند", "رئالیتی شو",
        "آخر الزمانی", "پخش زنده", "صوتی"
    )

    /** The 12 collection kinds (award years collapse to one each). */
    private val collectionKinds = listOf(
        "250 برتر تاریخ", "محبوب ترین ها", "پیشنهاد سردبیر",
        "سریال های برتر", "سریال های بروز شده", "تازه های باحال",
        "بهترین ها در 5 ماه گذشته", "بیشترین دانلود ها",
        "پیشنهادی هفته", "مسابقات ورزشی",
        "اسکار 2026", "گلدن گلوب 2025"
    )

    @Test
    fun genresAndCollectionKindsArePairwiseDistinctAcrossBothLists() {
        assertEquals(25, realGenres.size)
        assertEquals(12, collectionKinds.size)
        val titles = realGenres + collectionKinds
        val icons = titles.map { title ->
            genreIconForTitle(title).also {
                assertNotNull("no icon for $title", it)
            }
        }
        assertEquals(
            "two genres/collection kinds share an icon",
            icons.size, icons.toSet().size
        )
        // Details chips carry the same icon as the filter lists.
        for (title in titles) {
            assertEquals(genreIconForTitle(title), genreChipIcon(title))
        }
    }

    @Test
    fun genreCollectionReplacementsAreInPlace() {
        // Genres.
        assertEquals(Icons.Default.DirectionsRun, genreIconForTitle("اکشن"))
        assertEquals(Icons.Default.Castle, genreIconForTitle("تاریخی"))
        assertEquals(Icons.Default.QuestionMark, genreIconForTitle("معمایی"))
        assertEquals(Icons.Default.SportsSoccer, genreIconForTitle("ورزشی"))
        assertEquals(Icons.Default.Visibility, genreIconForTitle("رئالیتی شو"))
        assertEquals(Icons.Default.CrisisAlert, genreIconForTitle("آخر الزمانی"))
        assertEquals(Icons.Default.Podcasts, genreIconForTitle("صوتی"))
        // Collections.
        assertEquals(Icons.Default.RateReview, genreIconForTitle("پیشنهاد سردبیر"))
        assertEquals(Icons.Default.Autorenew, genreIconForTitle("سریال های بروز شده"))
        assertEquals(Icons.Default.FiberNew, genreIconForTitle("تازه های باحال"))
        assertEquals(Icons.Default.CloudDownload, genreIconForTitle("بیشترین دانلود ها"))
        // The flame is now محبوب ترین ها alone; the clock-arrow is
        // کلاسیک alone (updated series no longer duplicates it).
        assertEquals(Icons.Default.Whatshot, genreIconForTitle("محبوب ترین ها"))
        assertNotEquals(
            genreIconForTitle("آخر الزمانی"), genreIconForTitle("محبوب ترین ها")
        )
        assertEquals(Icons.Default.History, genreIconForTitle("کلاسیک"))
        assertNotEquals(
            genreIconForTitle("سریال های بروز شده"), genreIconForTitle("کلاسیک")
        )
        // Reviewed and kept in round 72.
        assertEquals(Icons.Default.Terrain, genreIconForTitle("وسترن"))
        assertEquals(Icons.Default.Today, genreIconForTitle("پیشنهادی هفته"))
    }

    @Test
    fun awardYearsStillShareWithinTheirAwardOnly() {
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
        // Future years / list sizes still covered by pattern.
        assertNotNull(genreIconForTitle("اسکار 2027"))
        assertNotNull(genreIconForTitle("گلدن گلوب 2026"))
    }
}
