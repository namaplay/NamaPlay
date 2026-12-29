package com.namaplay.app.data.repository

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 45 — bare structured duration "100" is the provider's
 * unknown-placeholder, not a 100-minute runtime. La La Land (3058,
 * description مدت زمان 128 دقیقه) and The Big Short (5506, 130
 * دقیقه) both carry it, so the header showed a fake "1h 40m"
 * against the مدت زمان card. Census on 13,014 cached items: bare
 * "100" on 1,224 movies + 221 series; of the 792 such movies with
 * a description مدت only 14 run 100 minutes. "100 min" is the real
 * format and stays a real 1h 40m.
 */
class CatalogueParsingBareHundredDurationTest {

    private fun obj(type: String, duration: Any?, description: String) = JSONObject(
        mapOf(
            "id" to 1,
            "type" to type,
            "title" to "T",
            "duration" to (duration ?: JSONObject.NULL),
            "description" to description
        )
    )

    @Test
    fun bareHundredFallsBackToDescriptionDuration() {
        // La La Land / The Big Short shapes: header must agree with
        // the مدت زمان card, not show the placeholder as 1h 40m.
        assertEquals(
            "2h 8m",
            parseDuration(obj("movie", "100", "مدت زمان : 128 دقیقه"))
        )
        assertEquals(
            "2h 10m",
            parseDuration(obj("movie", "100", "مدت زمان: 130 دقیقه"))
        )
    }

    @Test
    fun bareHundredWithNoDescriptionDurationIsUnknown() {
        assertNull(parseDuration(obj("movie", "100", "ژانر : درام")))
    }

    @Test
    fun hundredMinIsARealDuration() {
        assertEquals(
            "1h 40m",
            parseDuration(obj("movie", "100 min", "مدت زمان : 128 دقیقه"))
        )
    }

    @Test
    fun otherBareNumbersStayReal() {
        // Bare numerics other than 100 are rare (9 in the corpus)
        // and real — only the exact placeholder is missing.
        assertEquals("1h 44m", parseDuration(obj("movie", "104", "ژانر : درام")))
    }

    @Test
    fun seriesBareHundredShowsNoFakeRuntime() {
        // A series structured duration is its season count; the
        // placeholder must not render as "1h 40m", and the
        // per-episode description مدت must not stand in for it.
        assertNull(
            parseDuration(obj("serie", "100", "مدت زمان : 51 دقیقه"))
        )
        assertEquals(
            "2 فصل",
            parseDuration(obj("serie", "2 فصل", "مدت زمان : 51 دقیقه"))
        )
    }
}
