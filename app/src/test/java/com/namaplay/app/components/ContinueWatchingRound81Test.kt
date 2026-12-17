package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 81, items 1/2/7 (CW part) — no Compose UI-test harness
 * in this repo, so these pin the shared decisions both CW cards
 * are built on (ContinueWatchingCardDesign.kt): the play/replay
 * button long-press is a no-op on every surface while card and
 * poster long-press keep the menu, and the compact metrics stay
 * compact (the tall-card regression Jason screenshotted). */
class ContinueWatchingRound81Test {

    @Test fun `long-press on play button is a no-op`() {
        assertFalse(cwLongPressOpensMenu(CwPressTarget.PLAY_BUTTON))
        var opened = false
        onCwLongPress(CwPressTarget.PLAY_BUTTON) { opened = true }
        assertFalse("ادامهٔ پخش / پخش دوباره long-press must do nothing", opened)
    }

    @Test fun `long-press on card body and poster still opens menu`() {
        assertTrue(cwLongPressOpensMenu(CwPressTarget.CARD_BODY))
        assertTrue(cwLongPressOpensMenu(CwPressTarget.POSTER))
        var opened = 0
        onCwLongPress(CwPressTarget.CARD_BODY) { opened++ }
        onCwLongPress(CwPressTarget.POSTER) { opened++ }
        assertEquals(2, opened)
    }

    @Test fun `history poster stays 2 to 3 and compact`() {
        assertEquals(
            CwCardMetrics.historyPosterWidth * 3,
            CwCardMetrics.historyPosterHeight * 2
        )
        assertTrue(CwCardMetrics.historyPosterHeight <= 84.dp)
        assertTrue(CwCardMetrics.historyCardPadding <= 10.dp)
        assertTrue(CwCardMetrics.historyTrashDisc <= 40.dp)
    }

    @Test fun `empty section state does not stretch`() {
        assertTrue(CwCardMetrics.emptyDisc <= 48.dp)
        assertTrue(CwCardMetrics.emptyVerticalPadding <= 10.dp)
    }
}
