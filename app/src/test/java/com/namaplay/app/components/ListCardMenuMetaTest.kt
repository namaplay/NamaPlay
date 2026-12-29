package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import com.namaplay.app.utils.CardCountryDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 131, slice C (cards/list).
 *
 * 6. List view ⋮ lower placement: the Favourites ⋮ sits at
 *    the bottom end (40dp touch target inset by the 8dp card
 *    padding, bottom aligned with the poster bottom, logical
 *    end so fa/en mirror). The old top-end bookmark disc is
 *    gone: discovery rows carry a small visual bookmark mark
 *    on the poster thumb instead (BookmarkBadgeTest).
 * 7. Year/country under the single-line card title sat flush
 *    with both card edges: the meta line is inset 4dp on both
 *    sides on every poster card (shared CompactPosterCard,
 *    its placeholder, Continue Watching's country line), year
 *    still at the logical start and country at the logical
 *    end, title/poster/slot heights untouched.
 */
class ListCardMenuMetaTest {

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel"),
            File("../src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    // ---- 6. List ⋮ balanced at the bottom end ----

    @Test
    fun listMenuBottomAligned() {
        // Minimum row: 8 padding + 117 poster (78 x 3/2) + 8.
        val minRow = PosterListMetrics.cardPadding * 2 +
            PosterListMetrics.posterWidth * 3 / 2
        assertEquals(133.dp, minRow)
        // ⋮: 85..125 (bottom aligned with the poster bottom,
        // 125 = 8 + 117).
        val menuTop = PosterListMetrics.menuTop(minRow)
        assertEquals(85.dp, menuTop)
        assertEquals(125.dp, menuTop + PosterListMetrics.endTouch)
        // Bottom inset equals the card padding.
        assertEquals(
            PosterListMetrics.cardPadding,
            minRow - (menuTop + PosterListMetrics.endTouch)
        )
        // Taller row (large-font text drives the height): the
        // ⋮ follows the card bottom, insets stay balanced.
        val tallMenuTop = PosterListMetrics.menuTop(160.dp)
        assertEquals(112.dp, tallMenuTop)
        assertEquals(
            PosterListMetrics.cardPadding,
            160.dp - (tallMenuTop + PosterListMetrics.endTouch)
        )
        // Touch targets never shrink below 40dp.
        assertTrue(PosterListMetrics.endTouch >= 40.dp)
        assertEquals(40.dp, PosterListMetrics.endTouch)
    }

    @Test
    fun listControlsPinnedToOppositeLogicalCorners() {
        val list = mainSource("components/ListView.kt")
        // Pin top-end of the thumb, ⋮ bottom-end of the row
        // (logical end: fa left, en right, mirroring the
        // start-side poster); the discovery bookmark mark is
        // top-start on the thumb, never an end disc any more.
        assertTrue(list.contains("Modifier.align(Alignment.TopEnd)"))
        assertTrue(list.contains("Modifier.align(Alignment.BottomEnd)"))
        assertTrue(list.contains("BookmarkBadge("))
        assertFalse(list.contains("false && showHeart"))
        // Text column still reserves the ⋮ width when present.
        assertTrue(
            list.contains("Spacer(Modifier.width(PosterListMetrics.endTouch))")
        )
        // The ⋮ disc itself stays a 40dp touch target.
        val favorites = mainSource("screens/FavoritesScreen.kt")
        val listMenu = favorites.substringAfter("private fun FavoriteListMenu")
        assertTrue(listMenu.contains(".size(40.dp)"))
    }

    // ---- 7. Meta line inset from both card edges ----

    @Test
    fun metaInsetGeometryAndWrapWidth() {
        assertEquals(4.dp, PosterCardMetrics.metaHorizontalInset)
        // A 110dp card gives the meta 102dp: year + gap +
        // country is measured against the inset width, so a
        // country that only fitted edge-to-edge now wraps to
        // its own line instead of ellipsising beside the year.
        val insetWidth = 110f - 2 * PosterCardMetrics.metaHorizontalInset.value
        assertEquals(102f, insetWidth, 0.001f)
        assertFalse(countryWrapsToOwnLine(30f, 65f, 110f, 8f))
        assertTrue(countryWrapsToOwnLine(30f, 65f, insetWidth, 8f))
        assertFalse(countryWrapsToOwnLine(30f, 56f, insetWidth, 8f))
    }

    @Test
    fun metaInsetOnAllPosterCardsAlignmentPreserved() {
        val card = mainSource("components/CompactPosterCard.kt")
        // Real card: inset inside BoxWithConstraints, so the
        // wrap measurement uses the inset width.
        assertTrue(
            card.contains(
                ".padding(horizontal = PosterCardMetrics.metaHorizontalInset)"
            )
        )
        assertTrue(
            card.indexOf("BoxWithConstraints(") <
                card.indexOf("PosterCardMetrics.metaHorizontalInset",
                    card.indexOf("BoxWithConstraints("))
        )
        // Placeholder bar carries the same inset (no sideways
        // jump when the real meta replaces it).
        val placeholder = card.substringAfter("fun CompactPosterPlaceholder")
        assertTrue(
            placeholder.contains("PosterCardMetrics.metaHorizontalInset")
        )
        // Year at the logical start, country pinned to the
        // logical end inside the inset — fa/en alignment kept.
        assertTrue(card.contains("alignEnd = true"))
        assertTrue(
            card.indexOf("Text(yearText") <
                card.indexOf("alignEnd = true")
        )
        // Continue Watching's country line (same frameless
        // poster card shape) takes the same inset.
        val cw = mainSource("components/ContinueWatchingCard.kt")
        assertTrue(cw.contains("PosterCardMetrics.metaHorizontalInset"))
        assertTrue(cw.contains("alignEnd = true"))
    }

    @Test
    fun singleLineTitleUniformHeightAndBookmarksMenuPreserved() {
        // Single-line titles and the reserved meta slot are
        // untouched by the inset (height cannot drift).
        assertEquals(1, CARD_TITLE_LINES)
        assertEquals(
            1, posterMetaSlotLines(true, CardCountryDisplay.FLAG_AND_NAME)
        )
        assertEquals(2.dp, PosterCardMetrics.titleMetaGap)
        assertEquals(4.dp, PosterCardMetrics.posterTitleGap)
        // Bookmarks poster ⋮ stays medium: 35dp visual, 40dp
        // touch (48dp on TV), bottom-end of the poster.
        assertEquals(35.dp, PosterCardMetrics.bookmarksMenuVisual)
        assertEquals(40.dp, PosterCardMetrics.bookmarksMenuTouch)
        val favorites = mainSource("screens/FavoritesScreen.kt")
        assertTrue(favorites.contains("Modifier.align(Alignment.BottomEnd)"))
        assertTrue(
            favorites.contains(
                ".size(if (DeviceUtils.isTv(context)) 48.dp else 40.dp)"
            )
        )
        assertTrue(
            favorites.contains(
                "Modifier.size(if (DeviceUtils.isTv(context)) 40.dp else 35.dp)"
            )
        )
    }
}
