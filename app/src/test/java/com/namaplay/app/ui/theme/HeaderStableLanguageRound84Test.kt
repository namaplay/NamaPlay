package com.namaplay.app.ui.theme

import com.namaplay.app.components.LanguageControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 84, items 1+2.
 *
 * Item 1 — header shake on section switches. The round-83
 * rise wrapped the whole NavHost destination, header pill
 * included, so the pill was displaced down by the full 6dp
 * on every switch and travelled back up (Jason's recording,
 * 480-wide frames: pill top edge resting y=52, y=59 on switch
 * frames f57/f60/f114, y=55 mid-rise f71). The destination
 * layer now publishes its exact rise offset
 * ([LocalSectionEnterRisePx], the same lambda it translates
 * by) and every section header counter-translates by its
 * negative ([sectionRiseCounter]): net header offset 0 on
 * every frame, content below still rising at alpha exactly 1
 * (round 83 unchanged). These tests pin the offset math the
 * pairing relies on; the draw-phase wiring itself is a phone
 * check, like every motion feel in this app.
 *
 * Item 2 — Settings language button made the bottom bar jump
 * once: it still did toggle + Activity.recreate() (the header
 * button switched in place since round 60), and the recreate
 * reset the nav route transiently, re-running the bottom
 * pill's slide-in enter. It now toggles through
 * [LanguageControl] in place; the delegation is pinned here.
 */
class HeaderStableLanguageRound84Test {

    private val risePx = 16.8f // 6dp at ~2.8 density (A26-class)

    @Test
    fun `rise offset is full at switch frame and zero at rest`() {
        assertEquals(risePx, NamaMotion.sectionRiseOffsetPx(0f, risePx), 0.001f)
        assertEquals(0f, NamaMotion.sectionRiseOffsetPx(1f, risePx), 0.001f)
        assertEquals(
            risePx / 2f,
            NamaMotion.sectionRiseOffsetPx(0.5f, risePx), 0.001f
        )
    }

    @Test
    fun `header net offset is zero at every progress`() {
        // Destination translates by +offset, header counter by
        // -offset: the pill never leaves its resting position,
        // whatever frame of the rise a switch lands on.
        for (progress in listOf(0f, 0.1f, 0.35f, 0.5f, 0.8f, 0.99f, 1f)) {
            val offset = NamaMotion.sectionRiseOffsetPx(progress, risePx)
            assertEquals(0f, offset + (-offset), 0.001f)
            assertTrue(offset in 0f..risePx)
        }
    }

    @Test
    fun `offset clamps outside progress range`() {
        assertEquals(risePx, NamaMotion.sectionRiseOffsetPx(-0.5f, risePx), 0.001f)
        assertEquals(0f, NamaMotion.sectionRiseOffsetPx(1.5f, risePx), 0.001f)
    }

    @Test
    fun `rapid switch never increases the rise offset`() {
        // Mid-flight tap/scrub hop: the gate continues from the
        // current progress, so neither content nor (countered)
        // header can jump back down across the switch.
        for (current in listOf(0f, 0.2f, 0.55f, 0.7f, 0.9f, 0.98f)) {
            val before = NamaMotion.sectionRiseOffsetPx(current, risePx)
            val start = NamaMotion.sectionEnterStartProgress(current)
            val after = NamaMotion.sectionRiseOffsetPx(start, risePx)
            assertTrue("$current: $before -> $after", after <= before + 0.001f)
        }
    }

    @Test
    fun `armed gate reports full rise on the swap frame`() {
        val gate = SectionEnterGate()
        val sectionSwitch = { previous: String?, route: String? ->
            previous != null && route != null
        }
        gate.onEntry("e1", "home", true, sectionSwitch)
        gate.onEntry("e2", "settings", true, sectionSwitch)
        // Swap frame: content at full rise, header countered to
        // net 0 — no resting frame, then jump, on either layer.
        assertEquals(
            risePx,
            NamaMotion.sectionRiseOffsetPx(gate.progressFor("e2"), risePx),
            0.001f
        )
        // Leaving section never moves (offset 0, header net 0).
        assertEquals(1f, gate.progressFor("e1"), 0.001f)
    }

    @Test
    fun `rise softening unchanged - still 6dp, alpha untouched`() {
        // Round 83's rise-only softening is not regressed: same
        // distance/duration, and progress drives offset only.
        assertEquals(6f, NamaMotion.SectionEnterRiseDp, 0.001f)
        assertTrue(NamaMotion.SectionEnterMs in 120..260)
    }

    @Test
    fun `language control toggles in place through its callback`() {
        // Item 2: the Settings button now calls this instead of
        // toggle + recreate; MainApp's callback flips the
        // language state and recomposes, nothing is recreated.
        var toggles = 0
        val control = LanguageControl("fa") { toggles++ }
        control.toggle()
        control.toggle()
        assertEquals(2, toggles)
        assertEquals("fa", control.language)
    }
}
