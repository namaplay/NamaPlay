package com.namaplay.app.utils
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
class SettingsDragContinuousShiftTest {
    private val h = listOf(100f, 80f, 120f, 90f)
    @Test fun leadingEdgeTarget() {
        // Bottom edge passes neighbour centre at offset 40, not 90.
        assertEquals(0, SettingsSectionOrderLogic.targetIndex(0, 39f, h))
        assertEquals(1, SettingsSectionOrderLogic.targetIndex(0, 41f, h))
        assertEquals(2, SettingsSectionOrderLogic.targetIndex(0, 141f, h))
        assertEquals(1, SettingsSectionOrderLogic.targetIndex(2, -41f, h))
        assertEquals(0, SettingsSectionOrderLogic.targetIndex(2, -131f, h))
    }
    @Test fun continuousShiftNoJumpUnequalHeights() {
        var prev = 0f
        var offset = 0f
        while (offset <= 200f) {
            val shift = SettingsSectionOrderLogic
                .neighbourShiftContinuous(1, 0, offset, h)
            assertTrue("jump at $offset", abs(shift - prev) < 4f)
            assertTrue(shift <= prev + 0.001f)
            prev = shift; offset += 2f
        }
        assertEquals(-100f, prev, .01f)
        // Second neighbour untouched until edge reaches it.
        assertEquals(0f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(2, 0, 80f, h), .01f)
        assertEquals(-100f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(2, 0, 200f, h), .01f)
        // Upward mirror.
        assertEquals(120f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(1, 2, -80f, h), .01f)
        assertEquals(0f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(1, 2, 50f, h), .01f)
    }
    @Test fun settleOffsetLandsNeighboursInFinalSlots() {
        // At slotDelta every crossed neighbour is fully shifted.
        val slot = SettingsSectionOrderLogic.slotDelta(0, 2, h)
        assertEquals(-100f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(1, 0, slot, h), .01f)
        assertEquals(-100f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(2, 0, slot, h), .01f)
        assertEquals(0f, SettingsSectionOrderLogic
            .neighbourShiftContinuous(3, 0, slot, h), .01f)
    }
}
