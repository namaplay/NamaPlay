package com.namaplay.app.screens

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namaplay.app.ui.theme.appTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 83, Worker C, item 5 — Live TV channel card text back
 * to the original (pre-round-81) size, uniform card height and
 * the small star chip kept.
 *
 * Original card (upstream, unchanged through round 80):
 * name bodySmall Medium, group labelSmall at 10sp.
 * Round 81 enlarged them to titleSmall SemiBold (14sp) / 11sp;
 * round 82 made the info heights exact and shrank the star.
 */
class ChannelCardTextRound83Test {

    @Test
    fun nameStyle_isOriginalBodySmall12sp() {
        val typography = appTypography(null)
        // The card renders the name in bodySmall; pin its size so
        // a typography change cannot silently re-enlarge the card.
        assertEquals(12.sp, typography.bodySmall.fontSize)
        assertEquals(16.sp, typography.bodySmall.lineHeight)
        // And it is smaller than round 81's titleSmall.
        assertTrue(typography.bodySmall.fontSize < typography.titleSmall.fontSize)
    }

    @Test
    fun categoryFontSize_isOriginal10sp() {
        assertEquals(10.sp, ChannelCardMetrics.categoryFontSize)
        // Smaller than round 81's 11sp pill text.
        assertTrue(ChannelCardMetrics.categoryFontSize < 11.sp)
    }

    @Test
    fun reservedHeights_exactAndFontScaleAware() {
        // Name: 2 lines of bodySmall (16sp line height) = 32dp at
        // fontScale 1 — exact, so 1-line and 2-line names keep
        // every card the same height (round 82 behaviour kept).
        assertEquals(2, ChannelCardMetrics.NAME_LINES)
        assertEquals(32.dp, ChannelCardMetrics.reservedHeight(16.dp, ChannelCardMetrics.NAME_LINES))
        // Larger font scale grows the reserve instead of clipping:
        // 16sp at fontScale 1.3 -> 20.8dp lines.
        assertEquals(
            41.6.dp,
            ChannelCardMetrics.reservedHeight(20.8.dp, ChannelCardMetrics.NAME_LINES)
        )
        // Category pill: labelSmall line height (16sp) + 2x3dp
        // vertical padding = 22dp at fontScale 1, as in round 82.
        assertEquals(3.dp, ChannelCardMetrics.categoryVerticalPadding)
        assertEquals(22.dp, 16.dp + ChannelCardMetrics.categoryVerticalPadding * 2)
    }

    @Test
    fun starChip_keptSmall() {
        // Round 82 sizes kept exactly: 24/13dp phone, 36/15dp TV.
        assertEquals(24.dp, ChannelCardMetrics.starChipPhone)
        assertEquals(13.dp, ChannelCardMetrics.starIconPhone)
        assertEquals(36.dp, ChannelCardMetrics.starChipTv)
        assertEquals(15.dp, ChannelCardMetrics.starIconTv)
    }
}
