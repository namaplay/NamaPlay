package com.namaplay.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 67, item 4 — long dropdown menus (season/track selector with
 * 15+ entries, genre selector, filter picker, favourite groups)
 * rendered as a near-full-screen translucent sheet: Material3's
 * DropdownMenu has no max height and no scrim, and GlassDropdownMenu
 * used the 0.68 dialog alpha floor that assumed scrim-dimmed
 * content. There is no Compose UI-test harness in this repo, so
 * these tests pin the arithmetic the fix relies on: the height cap
 * (60% of screen height, bounded) and the menu alpha floor. */
class GlassDropdownMenuRound67Test {

    @Test fun `menu height is capped at sixty percent of a phone screen`() {
        // Typical phone portrait height ~800dp: cap 480dp, leaving
        // the anchor row and the content behind in view; the menu's
        // internal scroll covers the rest of a long list.
        assertEquals(480, dropdownMenuMaxHeightDp(800))
        assertTrue(dropdownMenuMaxHeightDp(800) < 800)
    }

    @Test fun `menu height cap holds on tv and landscape`() {
        // TV 1080p at density 2 is 540dp tall; landscape phone ~360dp.
        assertEquals(324, dropdownMenuMaxHeightDp(540))
        assertEquals(216, dropdownMenuMaxHeightDp(360))
    }

    @Test fun `menu height cap is bounded on very tall and very short screens`() {
        assertEquals(520, dropdownMenuMaxHeightDp(1200))
        assertEquals(216, dropdownMenuMaxHeightDp(300))
    }

    @Test fun `short menus are not stretched by the cap`() {
        // The cap is a max (heightIn), so a 3-item menu keeps its
        // natural height; the cap only needs to stay above a few
        // rows on every screen so it never clips a short menu.
        assertTrue(dropdownMenuMaxHeightDp(360) >= 4 * 48)
    }

    @Test fun `menu alpha floor keeps labels off the content behind`() {
        // No scrim behind a menu popup, so the floor must be far
        // above the dialog floor: at most 6% of the busy content
        // behind can show through the menu surface.
        assertTrue(GlassMenuAlphaFloor >= 0.9f)
        assertTrue(GlassMenuAlphaFloor > GlassDialogAlphaFloor)
    }
}
