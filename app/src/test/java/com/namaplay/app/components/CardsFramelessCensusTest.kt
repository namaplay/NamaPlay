package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import com.namaplay.app.data.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

/**
 * Round 128, items 2/6/7/8/10 — card census.
 *
 * Item 2: frameless grid/row cards everywhere, Continue Watching
 * included (it was the last GlassCard poster card; CompactPosterCard
 * and ChannelCard were already frameless). List rows keep their
 * glass surface (item 10 asks for glass/colours there).
 * Item 6 (Claude, screenshot-only): LiveTV logo->name 8dp,
 * name->chip 4dp, uniform logo stage, 16dp row gap. (Round 129
 * superseded the natural name/category heights with fixed
 * compact slots; see CardsUniformTitleSlotsTest.)
 * Item 7 (Claude, screenshot-only): poster->title 6dp,
 * title->meta 4dp, compact line heights, country wraps to its
 * own full line instead of truncating («انگلس..»), badge growth
 * dampened at large font, 16dp grid row gap. (Round 129
 * superseded the natural title/meta heights with uniform
 * compact slots.)
 * Item 8 (Claude, screenshot-only): Bookmarks ⋮ off the poster
 * into the title row end, exact 40dp touch, meta 4dp.
 * Item 10 (Claude, screenshot-only): list row poster (90dp then,
 * 78dp since round 129), padding/gap, top texts, rating•year•duration•
 * type, flag+country line, up to two real genres, bookmark at
 * the top end opposite the poster, no fixed height.
 */
class CardsFramelessCensusTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun mainSource(rel: String): String =
        source("src/main/java/com/namaplay/app/$rel")

    // ---- Item 7 pure geometry ----

    @Test
    fun badgeTextGrowthIsDampenedAtLargeFont() {
        // At/below default the badge is the original 10sp.
        assertEquals(10f, posterBadgeFontSizeSp(10f, 0.85f), 0.001f)
        assertEquals(10f, posterBadgeFontSizeSp(10f, 1f), 0.001f)
        // Extra-large slider (1.3): renders 10*sqrt(1.3) ~ 11.4dp,
        // not the ballooned 13dp; combined 1.69 renders 13dp.
        val xl = posterBadgeFontSizeSp(10f, 1.3f)
        assertEquals(10f / sqrt(1.3f), xl, 0.001f)
        assertTrue(xl * 1.3f < 12f)
        assertEquals(13f, posterBadgeFontSizeSp(10f, 1.69f) * 1.69f, 0.01f)
    }

    @Test
    fun compactLineHeightCapsLooseTypography() {
        // bodyMedium/titleSmall 14/20 -> 17.92; labelSmall 11/16 -> 14.08
        // (round 130: 1.28x compact factor).
        assertEquals(17.92f, compactCardLineHeightSp(14f, 20f), 0.001f)
        assertEquals(14.08f, compactCardLineHeightSp(11f, 16f), 0.001f)
        // Already-tight styles are never stretched.
        assertEquals(15.36f, compactCardLineHeightSp(12f, 16f), 0.001f)
        assertEquals(15f, compactCardLineHeightSp(12f, 15f), 0.001f)
    }

    @Test
    fun countryWrapsOnlyWhenItWouldTruncate() {
        // 3-column card ~110dp: year 34 + gap 8 + England ~52 fits.
        assertFalse(countryWrapsToOwnLine(34f, 52f, 110f, 8f))
        // Longer name at extra-large font: wraps full-width instead
        // of «انگلس..» beside the year.
        assertTrue(countryWrapsToOwnLine(44f, 68f, 110f, 8f))
        // No year: nothing to wrap away from, stays on its line.
        assertFalse(countryWrapsToOwnLine(0f, 200f, 110f, 8f))
        // 2-column card has room for the same long name.
        assertFalse(countryWrapsToOwnLine(44f, 68f, 170f, 8f))
    }

    @Test
    fun sharedMetricsAreTheFramelessCardValues() {
        assertEquals(4.dp, PosterCardMetrics.posterTitleGap)
        assertEquals(2.dp, PosterCardMetrics.titleMetaGap)
        assertEquals(2.dp, PosterCardMetrics.metaPosterGap)
        assertEquals(16.dp, PosterCardMetrics.gridRowGap)
        assertEquals(35.dp, PosterCardMetrics.bookmarksMenuVisual)
        assertEquals(40.dp, PosterCardMetrics.bookmarksMenuTouch)
        // Round 129 compact list metrics supersede item 10's.
        assertEquals(78.dp, PosterListMetrics.posterWidth)
        assertEquals(8.dp, PosterListMetrics.cardPadding)
        assertEquals(10.dp, PosterListMetrics.posterTextGap)
        assertEquals(2.dp, PosterListMetrics.textLineGap)
        assertEquals(40.dp, PosterListMetrics.endTouch)
    }

    // ---- Item 10 genres: real data only ----

    @Test
    fun genreLineShowsUpToTwoLocalisedGenres() {
        val genres = listOf(
            Genre(1, "اکشن"), Genre(2, "درام"), Genre(3, "کمدی")
        )
        assertEquals("اکشن • درام", listGenreLine(genres, "fa"))
        assertEquals("Action • Drama", listGenreLine(genres, "en"))
        assertEquals("", listGenreLine(emptyList(), "fa"))
        // The one UI-hidden genre (round 85) never resurfaces here.
        assertEquals(
            "اکشن",
            listGenreLine(listOf(Genre(37, "چینی ژاپنی"), Genre(1, "اکشن")), "fa")
        )
        // Duplicates collapse.
        assertEquals(
            "اکشن",
            listGenreLine(listOf(Genre(1, "اکشن"), Genre(9, "اکشن")), "fa")
        )
    }

    // ---- Source invariants per surface ----

    @Test
    fun gridCardUniformSlotsAndFrameless() {
        val card = mainSource("components/CompactPosterCard.kt")
        // Round 129: fixed compact title + meta slots.
        assertTrue(card.contains("CardTitleReserve("))
        assertTrue(card.contains("CardTextSlot(slotHeight = metaSlotHeight)"))
        assertFalse(card.contains("val infoHeight"))
        assertFalse(card.contains("GlassCard("))
        assertTrue(card.contains("PosterCardMetrics.posterTitleGap"))
        assertTrue(card.contains("PosterCardMetrics.titleMetaGap"))
        assertTrue(card.contains("val wraps = false"))
        assertTrue(card.contains("posterBadgeFontSizeSp("))
        assertFalse(card.contains("titleTrailing"))
    }

    @Test
    fun continueWatchingIsFrameless() {
        val cw = mainSource("components/ContinueWatchingCard.kt")
        assertFalse(cw.contains("GlassCard("))
        // Round 129: fixed compact title slot, pill pinned.
        assertTrue(cw.contains("CardTitleReserve("))
        assertFalse(cw.contains("padding(6.dp)"))
        assertTrue(cw.contains("RoundedCornerShape(LargeCardCornerRadius)"))
        // Function kept: poster details, pill play, menu, progress.
        assertTrue(cw.contains("onOpenDetails()"))
        assertTrue(cw.contains("ModernProgressBar("))
        assertTrue(cw.contains("CwPressTarget.PLAY_BUTTON"))
    }

    @Test
    fun liveTvCardGapsAndUniformSlots() {
        val live = mainSource("screens/LiveTvScreen.kt")
        assertTrue(live.contains("val logoNameGap = 6.dp"))
        assertTrue(live.contains("val nameCategoryGap = 2.dp"))
        // Round 129: fixed compact name + category slots.
        assertTrue(live.contains("cardTextSlotHeight(nameStyle, ChannelCardMetrics.NAME_LINES)"))
        assertTrue(live.contains("cardTextSlotHeight(chipStyle, 1)"))
        assertTrue(live.contains("verticalArrangement = Arrangement.spacedBy(16.dp)"))
        val tv = mainSource("screens/TvLiveTvContent.kt")
        assertTrue(tv.contains("verticalArrangement = Arrangement.spacedBy(16.dp)"))
    }

    @Test
    fun bookmarksMenuLivesOnPoster() {
        val fav = mainSource("screens/FavoritesScreen.kt")
        assertTrue(fav.contains("Alignment.BottomEnd"))
        assertTrue(fav.contains("35.dp"))
        assertFalse(fav.contains("titleTrailing"))
        // Round 130: medium bottom-end poster disc is back.
        val cardStart = fav.indexOf("fun FavoriteItemCard(")
        val cardEnd = fav.indexOf("private fun FavoriteMenuItems(")
        val card = fav.substring(cardStart, cardEnd)
        assertTrue(card.contains("Alignment.BottomEnd"))
        assertTrue(card.contains("48.dp else 40.dp"))
        // Grid row gap + drag spacing agree.
        assertTrue(fav.contains("verticalArrangement = Arrangement.spacedBy(16.dp)"))
        assertTrue(fav.contains("verticalSpacing = 16.dp"))
        // List rows receive real genres.
        assertTrue(fav.contains("genres = favorite.genres"))
    }

    @Test
    fun listRowRedesignAndGenreCallSites() {
        val list = mainSource("components/ListView.kt")
        assertTrue(list.contains("PosterListMetrics.posterWidth"))
        assertTrue(list.contains("aspectRatio(2f / 3f)"))
        assertFalse(list.contains("CardTitleReserve("))
        assertFalse(list.contains("width(76.dp)"))
        assertTrue(list.contains("listGenreLine(genres, language)"))
        // Glass surface kept for list rows (item 10).
        assertTrue(list.contains("GlassCard("))
        listOf(
            "screens/MoviesScreen.kt" to "genres = movie.genres",
            "screens/SeriesScreen.kt" to "genres = seriesItem.genres",
            "screens/SearchScreen.kt" to "genres = poster.genres",
            "screens/CountryScreen.kt" to "genres = poster.genres",
            "screens/GenreResultsScreen.kt" to "item.movie?.genres"
        ).forEach { (path, needle) ->
            assertTrue(path, mainSource(path).contains(needle))
        }
    }

    @Test
    fun everyPosterGridUses16dpRowGap() {
        listOf(
            "screens/MoviesScreen.kt",
            "screens/SeriesScreen.kt",
            "screens/SearchScreen.kt",
            "screens/GenreResultsScreen.kt",
            "screens/CountryScreen.kt",
            "screens/FavoritesScreen.kt",
            "screens/TvPosterGrid.kt",
            "screens/TvSearchResultsContent.kt",
            "screens/TvFavoritesContent.kt"
        ).forEach { path ->
            assertTrue(
                path,
                mainSource(path).contains("spacedBy(16.dp)")
            )
        }
    }
}
