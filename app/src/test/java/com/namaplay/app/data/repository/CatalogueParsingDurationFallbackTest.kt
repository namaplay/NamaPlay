package com.namaplay.app.data.repository

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 43 — [parseDuration] description fallback: 1,029 of 5,713 movies
 * in the round-42 corpus show no duration on the details screen (810
 * structured null + 219 "N/A"); 18 of those carry a usable duration in
 * the description's مدت/مدت زمان line. The structured value always
 * wins when present — in 895/982 movies where both exist they disagree
 * numerically (e.g. Hotel Transylvania: structured "98 min" vs
 * description "87 دقیقه"), so the description value must never
 * override it. The fallback is movies-only: a series description مدت
 * is per-episode and must never stand in for the season count.
 */
class CatalogueParsingDurationFallbackTest {

    private fun movieObj(duration: Any?, description: String) = JSONObject(
        mapOf(
            "id" to 1,
            "type" to "movie",
            "title" to "T",
            "duration" to (duration ?: JSONObject.NULL),
            "description" to description
        )
    )

    private fun serieObj(duration: Any?, description: String) = JSONObject(
        mapOf(
            "id" to 2,
            "type" to "serie",
            "title" to "S",
            "duration" to (duration ?: JSONObject.NULL),
            "description" to description
        )
    )

    @Test
    fun structuredValueAlwaysWinsOverDescription() {
        // Hotel Transylvania: Transformania (14093): structured "98 min",
        // description "87 دقیقه" — the header shows 98, not 87.
        val obj = movieObj(
            "98 min",
            "نام پارسی: هتل ترانسیلوانیا\n\nمدت زمان: 87 دقیقه"
        )
        assertEquals("1h 38m", parseDuration(obj))
    }

    @Test
    fun nullStructuredFallsBackToDescription() {
        // An Audience with Adele (13972): structured null, "69 دقیقه".
        val obj = movieObj(
            null,
            "نام پارسی: آدل\n\nمدت زمان: 69 دقیقه"
        )
        assertEquals("1h 9m", parseDuration(obj))
    }

    @Test
    fun naStructuredFallsBackToDescription() {
        // The Power of the Dog (13026): structured "N/A", "125 دقیقه".
        val obj = movieObj(
            "N/A",
            "نام پارسی: قدرت سگ\n\nمدت زمان: 125 دقیقه"
        )
        assertEquals("2h 5m", parseDuration(obj))
    }

    @Test
    fun bareMedtLabelFallsBack() {
        // Monster Hunter: Legends of the Guild (12776): "مدت: 58 دقیقه".
        val obj = movieObj(null, "نام پارسی: شکارچی هیولا\n\nمدت: 58 دقیقه")
        assertEquals("58m", parseDuration(obj))
    }

    @Test
    fun typoLabelFallsBack() {
        // A Streetcar Named Desire (9292): "مدت فیل: 122 دقیقه".
        val obj = movieObj(null, "نام پارسی: اتوبوسی به نام هوس\n\nمدت فیل: 122 دقیقه")
        assertEquals("2h 2m", parseDuration(obj))
    }

    @Test
    fun wordHourAndClockValuesFallBack() {
        // Midnight (13063): "یک ساعت و 42 دقیقه".
        assertEquals(
            "1h 42m",
            parseDuration(movieObj(null, "مدت: یک ساعت و 42 دقیقه"))
        )
        // Moana (1201): "01:46:51".
        assertEquals(
            "1h 47m",
            parseDuration(movieObj(null, "مدت: 01:46:51"))
        )
    }

    @Test
    fun valueOnNextLineFallsBack() {
        val obj = movieObj(
            null,
            "مدت زمان:\n92 دقیقه\n\nسال انتشار: 2021"
        )
        assertEquals("1h 32m", parseDuration(obj))
    }

    @Test
    fun emptyLabelLineDoesNotFallBack() {
        // Ronnie Coleman: The King (3308): "مدت زمان :" with no value,
        // followed by another field — genuinely missing, stays null.
        val obj = movieObj(
            null,
            "ژانر: مستند\n\nمدت زمان :\n\nسال انتشار : 2018"
        )
        assertNull(parseDuration(obj))
    }

    @Test
    fun genuinelyMissingStaysNull() {
        // Scene (36311): no structured duration, no مدت line at all.
        val obj = movieObj(
            null,
            "نام پارسی: صحنه\n\nژانر: درام\n\nسال انتشار: 2025"
        )
        assertNull(parseDuration(obj))
    }

    @Test
    fun unparseableDescriptionValueKeepsSearching() {
        // A first مدت line with "N/A", a later one with a real value.
        val obj = movieObj(
            null,
            "مدت زمان: N/A\n\nمدت زمان: 94 دقیقه"
        )
        assertEquals("1h 34m", parseDuration(obj))
    }

    @Test
    fun corruptStructuredValueWithNoDescriptionStaysNull() {
        // 8-Bit Christmas (13663): "6.8"; Thor: Love and Thunder (16267):
        // "31S min" — neither has a description duration to fall back to.
        assertNull(parseDuration(movieObj("6.8", "ژانر: کمدی")))
        assertNull(parseDuration(movieObj("31S min", "ژانر: اکشن")))
    }

    @Test
    fun seriesNeverFallsBackToPerEpisodeDuration() {
        // Squid Game style: structured null, description per-episode مدت.
        val obj = serieObj(null, "نام پارسی: بازی مرکب\n\nمدت زمان: هر قسمت 50 دقیقه")
        assertNull(parseDuration(obj))
        // Structured season count passes through unchanged.
        assertEquals(
            "1 فصل",
            parseDuration(serieObj("1 فصل", "مدت زمان: هر قسمت 50 دقیقه"))
        )
    }

    @Test
    fun numericStructuredDurationStillWorks() {
        assertEquals("2h 13m", parseDuration(movieObj(133, "ژانر: درام")))
    }

    @Test
    fun durationWordInPlotProseIsNotALabel() {
        // The plot mentions "زمان"/"مدت" but no مدت line exists.
        val obj = movieObj(
            null,
            "نام پارسی: دونده\n\nخلاصه داستان: او با زمان مسابقه می‌دهد و مدت‌ها منتظر مانده بود."
        )
        assertNull(parseDuration(obj))
    }
}
