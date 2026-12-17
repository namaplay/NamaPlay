package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 51, item 1: the centre buffering spinner. These tests pin
 * when it is up (buffering or an automatic retry, never over the
 * terminal error panel) and the tapered-arc maths behind its look
 * (faint slim tail, solid full-width head, clamped inputs).
 */
class BufferingSpinnerRound51Test {

    @Test
    fun `spinner shows while buffering without an error`() {
        assertTrue(shouldShowBufferingSpinner(
            isBuffering = true, isRetrying = false, hasPlayerError = false))
    }

    @Test
    fun `spinner shows through an automatic retry`() {
        // The error is still set during the retry wait and the
        // re-prepare; the spinner covers both.
        assertTrue(shouldShowBufferingSpinner(
            isBuffering = false, isRetrying = true, hasPlayerError = true))
        assertTrue(shouldShowBufferingSpinner(
            isBuffering = true, isRetrying = true, hasPlayerError = true))
    }

    @Test
    fun `spinner hides on resume and over the terminal error panel`() {
        assertFalse(shouldShowBufferingSpinner(
            isBuffering = false, isRetrying = false, hasPlayerError = false))
        assertFalse(shouldShowBufferingSpinner(
            isBuffering = false, isRetrying = false, hasPlayerError = true))
        assertFalse(shouldShowBufferingSpinner(
            isBuffering = true, isRetrying = false, hasPlayerError = true))
    }

    @Test
    fun `arc tail is transparent and slim, head is solid and full width`() {
        assertEquals(0f, bufferingArcAlpha(0f), 0.001f)
        assertEquals(1f, bufferingArcAlpha(1f), 0.001f)
        assertEquals(2.0f, bufferingArcStrokeDp(0f), 0.001f)
        assertEquals(4.8f, bufferingArcStrokeDp(1f), 0.001f)
    }

    @Test
    fun `arc taper is monotonic and clamps out-of-range fractions`() {
        var previousAlpha = -1f
        var previousStroke = -1f
        for (step in 0..20) {
            val fraction = step / 20f
            assertTrue(bufferingArcAlpha(fraction) >= previousAlpha)
            assertTrue(bufferingArcStrokeDp(fraction) >= previousStroke)
            previousAlpha = bufferingArcAlpha(fraction)
            previousStroke = bufferingArcStrokeDp(fraction)
        }
        assertEquals(bufferingArcAlpha(0f), bufferingArcAlpha(-1f), 0.001f)
        assertEquals(bufferingArcAlpha(1f), bufferingArcAlpha(2f), 0.001f)
        assertEquals(bufferingArcStrokeDp(0f), bufferingArcStrokeDp(-1f), 0.001f)
        assertEquals(bufferingArcStrokeDp(1f), bufferingArcStrokeDp(2f), 0.001f)
    }

    @Test
    fun `anti-flicker delay swallows sub-300ms rebuffers`() {
        assertEquals(300L, BUFFERING_SPINNER_SHOW_DELAY_MS)
    }
}
