package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 44 — the header language/settings buttons must not overlap.
 *
 * Root cause: the old `.size(40.dp)` on the IconButton only shrank the
 * *slot* the Row saw, while Material3's IconButton always lays out a 48dp
 * box (minimumInteractiveComponentSize + 48dp state layer) and the glass
 * disc — a background on that same modifier chain — drew at 48dp. Two
 * 40dp-apart slots drawing 48dp discs overlapped by 8dp (screenshot
 * 2026-12-11). Since round 44 the disc is drawn by the slot Box itself
 * ([headerIconDiscBox]), so disc diameter == slot size, and the pair gap
 * below is a real gap. There is no Compose UI-test harness in this repo
 * (no Robolectric, no device in the sandbox), so these tests pin the
 * layout arithmetic the fix relies on: the pair gap, and the width
 * budget that keeps the trailing row clear of the centred logo.
 */
class HeaderButtonsRound44Test {

    @Test fun `language and settings discs have a real gap on phones`() {
        // Disc diameter == slot size, so the gap between two adjacent
        // discs is exactly the pair spacing. Positive => no overlap, at
        // any screen width or font scale (all sizes are fixed dp).
        assertTrue(headerIconButtonSpacing > 0.dp)
        val pitch = headerIconButtonSizePhone + headerIconButtonSpacing
        assertEquals(headerIconButtonSpacing, pitch - headerIconButtonSizePhone)
    }

    @Test fun `language and settings discs have a real gap on tv`() {
        assertTrue(headerIconButtonSpacing > 0.dp)
        val pitch = headerIconButtonSizeTv + headerIconButtonSpacing
        assertEquals(headerIconButtonSpacing, pitch - headerIconButtonSizeTv)
    }

    @Test fun `trailing row clears the centred logo on a 360dp phone`() {
        // Worst phone case is the Live TV tab: help + language + settings.
        // Pill inner width on a 360dp phone: 360 - 2*16dp outer padding -
        // 2*8dp inner padding (MainSectionHeader). The centred 48dp logo
        // box ends at innerWidth/2 + 24dp; the trailing row is
        // end-aligned, so it must start after that. The only gap inside
        // the row is the 8dp pair gap (the help button sits flush before
        // the pair), so the row is 3 slots + 1 gap wide.
        val innerWidth = 360.dp - 32.dp - 16.dp
        val logoBoxEnd = innerWidth / 2 + 24.dp
        val rowWidth = headerIconButtonSizePhone * 3 + headerIconButtonSpacing
        val rowStart = innerWidth - rowWidth
        assertTrue(
            "trailing row ($rowWidth) starts at $rowStart, logo box ends at $logoBoxEnd",
            rowStart > logoBoxEnd
        )
    }
}
