package com.namaplay.app.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Round 73 (items 2+3) — horror and animation/anime genre icons.
 *
 * Jason: horror's Dangerous skull-and-crossbones read as an
 * X/cross, and animation/anime's Animation glyph (two
 * overlapping circles) was unsuitable. Icons-extended has no
 * ghost and no fitting anime glyph, so both genres now use the
 * custom tintable vectors in CustomGenreIcons — [HorrorGhostIcon]
 * (sheet ghost) and [AnimationAnimeIcon] (spiky-haired anime
 * head) — through the same shared [genreIconForTitle] mapping,
 * so filter rows, details chips and the genre header all agree.
 * All 25 real genres stay pairwise distinct, and distinct from
 * every collection kind.
 */
class GenreIconsHorrorAnimeTest {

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
    fun horrorIsCustomGhostEverywhere() {
        val horror = genreIconForTitle("ترسناک")
        assertEquals(HorrorGhostIcon, horror)
        assertNotEquals(Icons.Default.Dangerous, horror)
        // Details chips / genre header use the same mapping.
        assertEquals(horror, genreChipIcon("ترسناک"))
    }

    @Test
    fun animationAnimeIsCustomAnimeHeadEverywhere() {
        // Both API spellings resolve to the same custom icon.
        assertEquals(AnimationAnimeIcon, genreIconForTitle("انیمیشن + انیمه"))
        assertEquals(AnimationAnimeIcon, genreIconForTitle("انیمیشن و انیمه"))
        assertNotEquals(
            Icons.Default.Animation, genreIconForTitle("انیمیشن + انیمه")
        )
        assertEquals(
            AnimationAnimeIcon, genreChipIcon("انیمیشن + انیمه")
        )
        assertEquals(
            AnimationAnimeIcon, genreChipIcon("انیمیشن و انیمه")
        )
    }

    @Test
    fun customIconsSitOnTheMaterialIconGrid() {
        // Same 24dp / 24-unit grid as the Material icons around
        // them, so rows and chips line up unchanged.
        for (icon in listOf(HorrorGhostIcon, AnimationAnimeIcon)) {
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertEquals(24f, icon.viewportWidth, 0f)
            assertEquals(24f, icon.viewportHeight, 0f)
        }
        assertNotEquals(HorrorGhostIcon, AnimationAnimeIcon)
    }

    @Test
    fun allGenresStayPairwiseDistinctAndClearOfCollections() {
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
        for (title in titles) {
            assertEquals(genreIconForTitle(title), genreChipIcon(title))
        }
    }
}
