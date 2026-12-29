package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 110 touch math. The dragged Settings card is translated by
 * the accumulated offset, so a delta computed from remembered
 * *local* positions feeds the card's own movement back in:
 * finger +10px per event moved the card 10, 0, 10, 0 (stiff,
 * shaky, half speed). `positionChange()` deltas are in one
 * coordinate system, so the accumulated offset tracks the finger
 * 1:1. This simulates both formulas against a card that follows
 * the accumulated offset, exactly as the graphicsLayer does.
 */
class SettingsDragTouchMathTest {

    @Test fun rememberedLocalYAlternatesAndHalvesTravel() {
        var offset = 0f
        var lastLocalY = 0f
        val deltas = mutableListOf<Float>()
        // Finger moves +10px per event in window coordinates;
        // local y = window y - card translation (the offset).
        for (event in 1..6) {
            val localY = event * 10f - offset
            val delta = localY - lastLocalY
            lastLocalY = localY
            deltas += delta
            offset += delta
        }
        assertEquals(listOf(10f, 0f, 10f, 0f, 10f, 0f), deltas)
        assertEquals(30f, offset, 0.001f) // half the 60px finger travel
    }

    @Test fun positionChangeTracksFingerOneToOne() {
        var offset = 0f
        // positionChange() reports the finger's own movement,
        // unaffected by the card translation it causes.
        repeat(6) { offset += 10f }
        assertEquals(60f, offset, 0.001f)
    }

    @Test fun positionChangeVariableSpeedAndReverse() {
        val fingerDeltas = listOf(4f, 12f, 25f, -8f, -20f, 3f)
        var offset = 0f
        for (delta in fingerDeltas) offset += delta
        assertEquals(fingerDeltas.sum(), offset, 0.001f)
        // Neighbour logic receives the true offset: crossing a
        // neighbour centre happens at the real finger position.
        val h = listOf(100f, 80f, 120f)
        assertEquals(
            1,
            SettingsSectionOrderLogic.targetIndex(0, 60f, h)
        )
    }
}
