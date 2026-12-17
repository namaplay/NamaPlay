package com.namaplay.app.components

import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Round 78, items 2 + 6 — English UI + Persian card titles lost
 * the start of the title («میکی موس تنها…» rendered «یکی موس ت…» on
 * one ellipsised line inside the two-line reserve). The title now
 * lays out in its own script's direction (CardTitleText) and wraps
 * to two lines before ellipsising. No Compose UI-test harness in
 * this repo, so these tests pin the pure decisions the composable
 * is built on: first-strong-character direction (digits/quotes/
 * ZWNJ never decide) and display normalization (non-breaking
 * spaces become breakable, edge space runs trimmed, ZWNJ kept). */
class CardTitleRound78Test {

    @Test fun `persian title is rtl`() {
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("میکی موس تنها در خانه"))
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("احساس خانه را دارد"))
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("حفار"))
    }

    @Test fun `english title is ltr`() {
        assertEquals(LayoutDirection.Ltr, titleScriptDirection("Mickey's Alone"))
        assertEquals(LayoutDirection.Ltr, titleScriptDirection("Digger"))
    }

    @Test fun `weak leading characters do not decide direction`() {
        // Digits, quotes, brackets and ZWNJ are weak/neutral: the
        // first strong letter decides.
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("۲ شهر"))
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("«حفار»"))
        assertEquals(LayoutDirection.Ltr, titleScriptDirection("(2024) Digger"))
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("‌می‌رود"))
    }

    @Test fun `no strong character keeps ambient direction`() {
        assertNull(titleScriptDirection("1917"))
        assertNull(titleScriptDirection("…"))
        assertNull(titleScriptDirection(""))
    }

    @Test fun `mixed title follows its first strong character`() {
        assertEquals(LayoutDirection.Rtl, titleScriptDirection("هانتر x هانتر"))
        assertEquals(LayoutDirection.Ltr, titleScriptDirection("Hunter x Hunter"))
    }

    @Test fun `non-breaking spaces become breakable`() {
        assertEquals(
            "میکی موس تنها",
            normalizeCardTitle("میکی\u00A0موس\u202Fتنها")
        )
        assertEquals("A B", normalizeCardTitle("A\u2007B"))
    }

    @Test fun `edge and repeated spaces are trimmed`() {
        // A trailing space run shifted an RTL line off its start
        // edge (the left-floating «آفتابی» in Jason's screenshot).
        assertEquals("آفتابی", normalizeCardTitle("  آفتابی   "))
        assertEquals("جرقه تعطیلات", normalizeCardTitle("جرقه   تعطیلات"))
    }

    @Test fun `zwnj half-spaces are kept`() {
        assertEquals("می‌رود", normalizeCardTitle("می‌رود"))
        assertEquals("خانه‌ی من", normalizeCardTitle("خانه‌ی من"))
    }
}
