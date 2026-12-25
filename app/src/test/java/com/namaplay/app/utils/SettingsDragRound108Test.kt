package com.namaplay.app.utils
import org.junit.Assert.*
import org.junit.Test
class SettingsDragRound108Test {
    private val h = listOf(100f, 80f, 120f, 90f)
    @Test fun targetCrossesCentres() {
        assertEquals(0, SettingsSectionOrderLogic.targetIndex(0, 30f, h))
        assertEquals(1, SettingsSectionOrderLogic.targetIndex(0, 100f, h))
        assertEquals(2, SettingsSectionOrderLogic.targetIndex(0, 200f, h))
        assertEquals(0, SettingsSectionOrderLogic.targetIndex(2, -200f, h))
    }
    @Test fun clampAndShiftAndFinal() {
        assertEquals(290f, SettingsSectionOrderLogic.clampDragOffset(0, 999f, h), .01f)
        assertEquals(-180f, SettingsSectionOrderLogic.clampDragOffset(2, -999f, h), .01f)
        assertEquals(-100f, SettingsSectionOrderLogic.neighbourShift(1,0,2,100f),.01f)
        assertEquals(120f, SettingsSectionOrderLogic.neighbourShift(1,2,0,120f),.01f)
        assertEquals(0f, SettingsSectionOrderLogic.neighbourShift(3,0,2,100f),.01f)
        assertEquals(listOf("b","c","a","d"),
            SettingsSectionOrderLogic.finalOrder(listOf("a","b","c","d"),0,2))
        assertEquals(200f, SettingsSectionOrderLogic.slotDelta(0,2,h),.01f)
        assertEquals(-180f, SettingsSectionOrderLogic.slotDelta(2,0,h),.01f)
    }
}
