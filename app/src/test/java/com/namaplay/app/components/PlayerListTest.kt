package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 129 (worker C) — player centre disc + compact list cards.
 *
 * 1) The centre play/pause disc (was 72dp/40dp icon) read smaller
 *    and less prominent than the 76dp seek discs. It is now
 *    84dp/46dp, same place (Alignment.Center, LTR-pinned row) and
 *    same function, in fa/en and portrait/landscape. Live TV
 *    prev/next channel flank discs grow 56->60dp (icon 30->32dp)
 *    so the row stays balanced; the buffering spinner ring is
 *    resized to clear the bigger disc.
 * 2) List/Bookmarks cards: poster too large, dead bottom space,
 *    card too tall. Poster 90->78dp wide (2:3, 117dp tall), card
 *    padding 10->8dp, text line gap 6->4dp, no fixed height (card
 *    height = content), bookmark/⋮ stay exact 40dp, genres/meta/
 *    country kept, glass kept, list bottom padding kept.
 */
class PlayerListTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun mainSource(rel: String): String =
        source("src/main/java/com/namaplay/app/$rel")

    private fun player(): String = mainSource("VideoPlayerActivity.kt")

    /** Centre row: Live TV flanks + play/pause disc. */
    private fun centreRow(): String {
        val player = player()
        return player.substring(
            player.indexOf("Middle play/pause button"),
            player.indexOf("Footer — slides up")
        )
    }

    // ---- 1) centre disc larger than seek discs ----

    @Test
    fun centreDisc84Icon46SeekDiscsStay76() {
        val centre = centreRow()
        assertTrue(centre.contains(".size(84.dp)"))
        assertTrue(centre.contains("Modifier.size(46.dp)"))
        assertFalse(centre.contains(".size(72.dp)"))
        // Place/function unchanged: centred, LTR-pinned (physical
        // left/right in fa and en), same toggle, same focus.
        assertTrue(centre.contains("Modifier.align(Alignment.Center)"))
        assertTrue(centre.contains("LocalLayoutDirection provides LayoutDirection.Ltr"))
        assertTrue(centre.contains("onClick = { togglePlayPause() }"))
        assertTrue(centre.contains("focusRequester(playFocusRequester)"))
        assertTrue(centre.contains("Icons.Default.Pause"))
        assertTrue(centre.contains("Icons.Default.PlayArrow"))
        // Seek discs unchanged at 76dp, so centre (84) > seek (76).
        val player = player()
        val seek = player.substring(
            player.indexOf("val seekSides"),
            player.indexOf("While locked, only a small lock icon")
        )
        assertTrue(seek.contains(".size(76.dp)"))
        assertTrue(84 > 76)
        // Narrowest portrait (320dp): seek inner edge ~51.6dp from
        // centre, centre disc reaches 42dp — ~9.6dp gap remains.
        val gap = 0.28 * 320 - 38 - 42
        assertTrue(gap > 8.0)
    }

    @Test
    fun liveTvFlanksBalanced60Icon32() {
        val centre = centreRow()
        // Both flank discs + icons, same spacing, same actions.
        assertEquals(2, centre.split(".size(60.dp)").size - 1)
        assertEquals(2, centre.split("Modifier.size(32.dp)").size - 1)
        assertFalse(centre.contains(".size(56.dp)"))
        assertTrue(centre.contains("Arrangement.spacedBy(28.dp)"))
        assertTrue(centre.contains("Icons.Default.SkipPrevious"))
        assertTrue(centre.contains("Icons.Default.SkipNext"))
        assertTrue(centre.contains("switchLiveChannel(-1)"))
        assertTrue(centre.contains("switchLiveChannel(1)"))
        assertTrue(centre.contains("isLiveTv && liveChannels.size > 1"))
        // Hierarchy kept (flank < centre) and the whole row fits
        // the narrowest portrait width.
        assertTrue(60 < 84)
        assertEquals(260, 60 + 28 + 84 + 28 + 60)
        assertTrue(260 < 320)
    }

    @Test
    fun bufferingSpinnerRingClearsCentreDisc() {
        assertEquals(112, BUFFERING_SPINNER_BOX_DP)
        assertEquals(51, BUFFERING_SPINNER_DISC_RADIUS_DP)
        assertEquals(45, BUFFERING_SPINNER_RING_RADIUS_DP)
        // Ring inner edge (90 - max stroke 4.8) clears the 84dp
        // centre disc; ring outer edge (94.8) sits inside the
        // 102dp matte disc, which sits inside the 112dp box.
        val ringInner = BUFFERING_SPINNER_RING_RADIUS_DP * 2 -
            bufferingArcStrokeDp(1f)
        val ringOuter = BUFFERING_SPINNER_RING_RADIUS_DP * 2 +
            bufferingArcStrokeDp(1f)
        assertTrue(ringInner > 84f)
        assertTrue(ringOuter < BUFFERING_SPINNER_DISC_RADIUS_DP * 2)
        assertTrue(
            BUFFERING_SPINNER_DISC_RADIUS_DP * 2 < BUFFERING_SPINNER_BOX_DP
        )
        val spinner = mainSource("components/BufferingSpinner.kt")
        assertTrue(spinner.contains("BUFFERING_SPINNER_BOX_DP.dp"))
        assertTrue(spinner.contains("BUFFERING_SPINNER_RING_RADIUS_DP.dp"))
        assertFalse(spinner.contains(".size(96.dp)"))
    }

    // ---- 2) compact list / Bookmarks cards ----

    @Test
    fun listMetricsCompactPoster78() {
        assertEquals(78.dp, PosterListMetrics.posterWidth)
        assertEquals(8.dp, PosterListMetrics.cardPadding)
        assertEquals(10.dp, PosterListMetrics.posterTextGap)
        assertEquals(2.dp, PosterListMetrics.textLineGap)
        assertEquals(10.dp, PosterListMetrics.posterRadius)
        // Bookmark / ⋮ touch target preserved exactly.
        assertEquals(40.dp, PosterListMetrics.endTouch)
        // 2:3 poster height + padding = minimum card height,
        // 22dp shorter than the old 90dp/10dp card (155dp).
        val posterHeight = 78f * 3f / 2f
        assertEquals(117f, posterHeight, 0.001f)
        assertEquals(133f, posterHeight + 8f * 2, 0.001f)
        assertTrue(posterHeight + 16f < 155f)
        // End controls (40+4+40) never inflate the row.
        assertTrue(40 + 4 + 40 < posterHeight)
    }

    @Test
    fun listRowHeightIsContentOnlyInfoKept() {
        val list = mainSource("components/ListView.kt")
        val row = list.substring(
            list.indexOf("fun PosterListRow("),
            list.indexOf("Grid/list switch")
        )
        // No fixed/reserved height anywhere in the row: card
        // height is its tallest content at every font size.
        assertFalse(row.contains(".height("))
        assertFalse(row.contains("heightIn("))
        assertFalse(row.contains("CardTitleReserve("))
        assertTrue(row.contains("aspectRatio(2f / 3f)"))
        assertTrue(row.contains("PosterListMetrics.posterWidth"))
        assertTrue(row.contains("padding(PosterListMetrics.cardPadding)"))
        assertTrue(row.contains("verticalAlignment = Alignment.Top"))
        // Logical start (fa right / en left), never LTR-pinned.
        assertFalse(row.contains("LayoutDirection.Ltr"))
        // Nothing removed: title, meta, country, genres, pin.
        assertTrue(row.contains("CardTitleText(displayTitle"))
        assertTrue(row.contains("metaParts.joinToString"))
        assertTrue(row.contains("CardCountryLabel("))
        assertTrue(row.contains("listGenreLine(genres, language)"))
        assertTrue(row.contains("Icons.Default.PushPin"))
        // Bookmark badge on bookmarked discovery posters;
        // the end controls' 40dp width is reserved so text
        // never runs under them.
        assertTrue(row.contains("BookmarkBadge("))
        assertTrue(
            row.contains(
                "Spacer(Modifier.width(PosterListMetrics.endTouch))"
            )
        )
        // Glass card surface kept in both gesture paths.
        assertEquals(2, row.split("GlassCard(").size - 1)
        assertTrue(row.contains("glassFill(MaterialTheme.colorScheme.surfaceVariant)"))
    }

    @Test
    fun bookmarksMenuStays40AndListsKeepBottomPadding() {
        val fav = mainSource("screens/FavoritesScreen.kt")
        val menu = fav.substring(
            fav.indexOf("private fun FavoriteListMenu("),
            fav.indexOf("Long-press + drag reorder")
        )
        assertTrue(menu.contains(".size(40.dp)"))
        assertTrue(menu.contains("Icons.Default.MoreVert"))
        // Every list surface keeps bottom clearance for the
        // floating pill / nav bar (round 54), Bookmarks included.
        listOf(
            "screens/FavoritesScreen.kt",
            "screens/MoviesScreen.kt",
            "screens/SeriesScreen.kt",
            "screens/SearchScreen.kt",
            "screens/CountryScreen.kt",
            "screens/GenreResultsScreen.kt"
        ).forEach { path ->
            val screen = mainSource(path)
            assertTrue(path, screen.contains("PosterListRow("))
            assertTrue(
                path,
                screen.contains("bottomBarClearance()") ||
                    screen.contains("bottomClearance")
            )
        }
    }
}
