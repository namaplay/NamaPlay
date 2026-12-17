package com.namaplay.app.components

import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 71, item 2 — flags on cards were cut flat at the bottom
 * (Jason's shot: US flag on a Home card). Root cause: the emoji
 * flag was a bare Text with fontSize == lineHeight == flagWidth,
 * a one-em line box; flag glyph ink extends below that box and
 * Compose clips text drawing to the layout bounds. The metrics in
 * CountryFlag.kt now give the glyph a line box well over one em
 * inside a measured slot that still fits the row it sits in.
 * No Compose UI-test harness in this repo, so these tests pin the
 * metric invariants for every flag slot in use: cards / list /
 * Continue Watching / history (16dp) and the details header
 * (22dp). */
class FlagClipRound71Test {

    private val slots = listOf(16f, 22f)

    @Test fun `line box contains the glyph ink`() {
        for (slot in slots) {
            // At least 1.3x the font size — the old 1.0x box is
            // what sliced the flag's bottom edge off.
            assertTrue(
                flagEmojiLineHeightSp(slot) >=
                    1.3f * flagEmojiFontSizeSp(slot)
            )
        }
    }

    @Test fun `glyph is smaller than the slot it spans`() {
        for (slot in slots) {
            // Flag emoji advance ~1.25em, so a sub-slot font size
            // still spans about the slot width (matching the Iran
            // image flag beside it) without overflowing into the
            // country name.
            assertTrue(flagEmojiFontSizeSp(slot) < slot)
            assertTrue(flagEmojiFontSizeSp(slot) * 1.25f <= slot * 1.1f)
        }
    }

    @Test fun `measured slot fits its row`() {
        // Card year row: labelSmall line height 16dp at fontScale
        // 1.0, and the uniform 58dp info area / year pin depend on
        // the flag never growing that row.
        assertTrue(flagEmojiBoxHeightDp(16f) <= 16f)
        // Details header: bodyLarge line height 24dp.
        assertTrue(flagEmojiBoxHeightDp(22f) <= 24f)
        // The slot is still a real flag height, not a sliver:
        // at least the image flags' 2:3 height for the same width.
        for (slot in slots) {
            assertTrue(flagEmojiBoxHeightDp(slot) >= slot * 2f / 3f)
        }
    }
}
