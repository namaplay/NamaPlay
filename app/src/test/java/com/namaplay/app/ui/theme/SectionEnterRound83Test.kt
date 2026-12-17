package com.namaplay.app.ui.theme

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 83, items 3+4 — bottom-bar switching must be soft and
 * clean with NO dim/flash: round 82's entering fade from alpha
 * 0.40 washed the whole entering section grey/dim over the
 * near-black backdrop (Jason's Explore screenshot: header and
 * bottom chrome full-bright, carousel/filter pills ~0.46x
 * settled brightness, cards greyed with them). The swap stays
 * a cut (leaving destination alpha 0 once the entering one is
 * composed, zero overlap, header drawn once —
 * Round83SectionCutGuardTest) and the entering section now
 * softens with the RISE ONLY via [SectionEnterGate]: progress
 * drives the offset, callers draw at alpha exactly 1.
 *
 * These tests pin the gate's synchronous contract, which is
 * what keeps it flash-free: the swap frame already reports
 * the start progress (no resting frame then jump down), rapid
 * taps/scrub hops never decrease progress (the rise offset
 * never jumps back, no pulse), and forward/pop/first-entry/
 * TV/reduced-motion never arm it. The animation itself needs
 * a frame clock and is a phone check, like every motion feel
 * in this app.
 */
class SectionEnterRound83Test {

    private val sectionSwitch = { previous: String?, route: String? ->
        previous != null && route != null &&
            previous != "details" && route != "details"
    }

    @Test
    fun `rise softens without any alpha dim`() {
        // No start-alpha token exists any more: the only
        // softening values are the rise distance/duration.
        assertTrue(NamaMotion.SectionEnterMs in 120..260)
        assertTrue(NamaMotion.SectionEnterRiseDp in 3f..10f)
    }

    @Test
    fun `settled switch starts at full rise`() {
        assertEquals(
            0f,
            NamaMotion.sectionEnterStartProgress(1f), 0.001f
        )
    }

    @Test
    fun `mid-flight switch never jumps progress back`() {
        // Rapid tap / scrub hop: continue from current progress,
        // so the rise offset can only shrink across a switch.
        for (current in listOf(0f, 0.2f, 0.55f, 0.7f, 0.9f, 0.98f)) {
            val start = NamaMotion.sectionEnterStartProgress(current)
            assertTrue("$current -> $start", start >= current)
            assertTrue(start <= 1f)
        }
    }

    @Test
    fun `duration scales with remaining distance`() {
        assertEquals(
            NamaMotion.SectionEnterMs,
            NamaMotion.sectionEnterDurationMs(0f)
        )
        val mid = NamaMotion.sectionEnterDurationMs(0.7f)
        assertTrue(mid in 50 until NamaMotion.SectionEnterMs)
        assertTrue(NamaMotion.sectionEnterDurationMs(0.99f) >= 50)
    }

    @Test
    fun `first entry never arms the gate`() {
        val gate = SectionEnterGate()
        assertTrue(gate.onEntry("e1", "home", true, sectionSwitch))
        assertEquals(1f, gate.progressFor("e1"), 0.001f)
    }

    @Test
    fun `section switch arms at rise start on the swap frame`() {
        val gate = SectionEnterGate()
        gate.onEntry("e1", "home", true, sectionSwitch)
        assertTrue(gate.onEntry("e2", "discover", true, sectionSwitch))
        // Before run() snaps the Animatable, progressFor already
        // reports the start progress: no resting frame, then a
        // jump down. Alpha is the caller's constant 1 either way.
        assertEquals(0f, gate.progressFor("e2"), 0.001f)
        // The leaving entry does not read the start progress
        // (the caller draws it at alpha 0 via the guard, or
        // still at rest until the entering entry composes).
        assertEquals(1f, gate.progressFor("e1"), 0.001f)
    }

    @Test
    fun `same entry recomposition does not re-arm`() {
        val gate = SectionEnterGate()
        gate.onEntry("e1", "home", true, sectionSwitch)
        gate.onEntry("e2", "discover", true, sectionSwitch)
        assertFalse(gate.onEntry("e2", "discover", true, sectionSwitch))
        assertEquals(0f, gate.progressFor("e2"), 0.001f)
    }

    @Test
    fun `forward and pop never arm the gate`() {
        val gate = SectionEnterGate()
        gate.onEntry("e1", "home", true, sectionSwitch)
        gate.onEntry("e2", "details", true, sectionSwitch)
        assertEquals(1f, gate.progressFor("e2"), 0.001f)
        gate.onEntry("e3", "home", true, sectionSwitch)
        assertEquals(1f, gate.progressFor("e3"), 0.001f)
    }

    @Test
    fun `disabled gate keeps the instant cut`() {
        // TV / reduced motion.
        val gate = SectionEnterGate()
        gate.onEntry("e1", "home", false, sectionSwitch)
        gate.onEntry("e2", "discover", false, sectionSwitch)
        assertEquals(1f, gate.progressFor("e2"), 0.001f)
    }

    @Test
    fun `unarmed run is a no-op at rest`() = runBlocking {
        val gate = SectionEnterGate()
        gate.onEntry("e1", "home", true, sectionSwitch)
        gate.run()
        assertEquals(1f, gate.progress.value, 0.001f)
    }
}
