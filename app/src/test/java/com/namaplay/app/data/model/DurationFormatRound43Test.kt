package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 43 — duration normalisation: the description text carries
 * durations in Persian shapes the old code returned verbatim, and the
 * structured field carries two corrupt values. Every case below is a
 * shape from the round-42 census corpus (item ids in the comments),
 * not a guess — plus the shapes the task named that the corpus never
 * shows ("1h 30m", seconds-only), pinned so a future provider change
 * lights them up instead of silently displaying raw text.
 */
class DurationFormatRound43Test {

    // ---- previously working shapes (regressions) ----

    @Test
    fun latinMinutesAndBareNumber() {
        assertEquals("1h 27m", formatDuration("87 min"))
        assertEquals("1h 27m", formatDuration("87 mins"))
        assertEquals("1h 40m", formatDuration("100"))
    }

    @Test
    fun alreadyFormattedPassesThrough() {
        assertEquals("2h 15m", formatDuration("2h 15m"))
        assertEquals("1h 30m", formatDuration("1h 30m"))
        assertEquals("45m", formatDuration("45m"))
        assertEquals("1h", formatDuration("1h"))
    }

    @Test
    fun seriesSeasonCountPassesThrough() {
        assertEquals("1 فصل", formatDuration("1 فصل"))
        assertEquals("به پایان رسیده است", formatDuration("به پایان رسیده است"))
    }

    @Test
    fun missingValuesAreNull() {
        assertNull(formatDuration(null))
        assertNull(formatDuration(""))
        assertNull(formatDuration("   "))
        assertNull(formatDuration("null"))
        assertNull(formatDuration("N/A"))
    }

    // ---- Persian shapes (description مدت values) ----

    @Test
    fun persianMinutes() {
        assertEquals("1h 27m", formatDuration("87 دقیقه"))
        assertEquals("1h 27m", formatDuration("۸۷ دقیقه"))
        assertEquals("1h 48m", formatDuration("۱۰۸"))
    }

    @Test
    fun arabicLetterFormsAreNormalised() {
        // Rango (1211): "112 دقيقه" — Arabic Yeh in دقیقه.
        assertEquals("1h 52m", formatDuration("112 دقيقه"))
    }

    @Test
    fun persianHours() {
        // Khakee (9492): "3 ساعت"; the kid who would be king (1785): "2 ساعت".
        assertEquals("3h", formatDuration("3 ساعت"))
        assertEquals("2h", formatDuration("2 ساعت"))
    }

    @Test
    fun persianHoursAndMinutes() {
        assertEquals("1h 48m", formatDuration("1 ساعت و 48 دقیقه"))
        assertEquals("2h 30m", formatDuration("2 ساعت 30 دقیقه"))
    }

    @Test
    fun wordHours() {
        // Midnight (13063): "یک ساعت و 42 دقیقه"; Siccin 2 (9761):
        // "یک ساعت و 31 دقیقه" — word hour + digit minutes.
        assertEquals("1h 42m", formatDuration("یک ساعت و 42 دقیقه"))
        assertEquals("1h 31m", formatDuration("یک ساعت و 31 دقیقه"))
        assertEquals("1h", formatDuration("یک ساعت"))
        assertEquals("1h 30m", formatDuration("یک ساعت و نیم"))
        assertEquals("2h 15m", formatDuration("دو ساعت و 15 دقیقه"))
    }

    @Test
    fun clocks() {
        // White Snake (5371): "01:39:13"; Moana (1201): "01:46:51".
        assertEquals("1h 39m", formatDuration("01:39:13"))
        assertEquals("1h 47m", formatDuration("01:46:51"))
        assertEquals("1h 39m", formatDuration("1:39"))
        assertEquals("2h 19m", formatDuration("2:18:41"))
    }

    // ---- messy values: first fragment in reading order wins ----

    @Test
    fun trailingJunkAfterValidHead() {
        // V.I.P. (8612): "128 دقیقه 720x265"; Saw (3400): "103 دقیقه اره".
        assertEquals("2h 8m", formatDuration("128 دقیقه 720x265"))
        assertEquals("1h 43m", formatDuration("103 دقیقه اره"))
        assertEquals("1h 45m", formatDuration("105 دقیقه 720x265"))
        assertEquals("2h 26m", formatDuration("146 دقیقه دقیقه"))
        assertEquals("59m", formatDuration("59 دقیقه | محصول کشور آمریکا"))
        assertEquals("1h 53m", formatDuration("113 دقیقه تاریخ اننتشار:  2014"))
    }

    @Test
    fun severalDurationsFirstFragmentWins() {
        // Princess Mononoke (3896): "134 دقیقه؛ ۱۳۳ دقیقه" (real: 134).
        assertEquals("2h 14m", formatDuration("134 دقیقه؛ ۱۳۳ دقیقه"))
        // Rurouni Kenshin collection (6124): "134 دقیقه؛ 2:18:41؛ 2:14:30".
        assertEquals("2h 14m", formatDuration("134 دقیقه؛ 2:18:41؛ 2:14:30"))
        // Despicable Me 2 (1184): "98 دقيقه؛ 1 ساعت و 35 دقیقه" (real: 98).
        assertEquals("1h 38m", formatDuration("98 دقيقه؛ 1 ساعت و 35 دقیقه"))
        // Before Sunset (3651): "80 دقیقه؛ 109 دقیقه (Before Midnight)".
        assertEquals("1h 20m", formatDuration("80 دقیقه؛ 109 دقیقه (Before Midnight)"))
    }

    @Test
    fun durationMidValueAndLeadingDash() {
        // The Trial of the Chicago 7 (9125): "می شوند؛ 129 دقیقه".
        assertEquals("2h 9m", formatDuration("می شوند؛ 129 دقیقه"))
        // Braveheart (2574): "-178 دقیقه".
        assertEquals("2h 58m", formatDuration("-178 دقیقه"))
        // White Snake (5371): clock + short junk.
        assertEquals("1h 39m", formatDuration("01:39:13 زیرنویس چسبیده فارسی: دارد"))
        // UFC 229 (6586): hours + minutes + trailing junk.
        assertEquals("3h 15m", formatDuration("3 ساعت و 15 دقیقه امتیاز بر اساسimdb : 8.6"))
    }

    @Test
    fun latinMinutesWithTrailingJunk() {
        assertEquals("1h 30m", formatDuration("1h 30mins"))
        assertEquals("1h 27m", formatDuration("87 min (extended)"))
    }

    // ---- seconds (not observed in the corpus; pinned for the future) ----

    @Test
    fun seconds() {
        assertEquals("1h 30m", formatDuration("5400 ثانیه"))
        assertEquals("2m", formatDuration("90 ثانیه"))
        assertEquals("1h 30m", formatDuration("5400 seconds"))
    }

    // ---- corrupt values: hide, never show raw ----

    @Test
    fun corruptStructuredValuesAreNull() {
        // 8-Bit Christmas (13663): a rating leaked into the duration slot.
        assertNull(formatDuration("6.8"))
        // Thor: Love and Thunder (16267): "31S min".
        assertNull(formatDuration("31S min"))
        // The Devils Advocate (3440), Melancholia (3024): bare "دقیقه".
        assertNull(formatDuration("دقیقه"))
        // Falling Inn Love (988): description "N/A".
        assertNull(formatDuration("N/A"))
    }

    @Test
    fun durationWordInsideProseWithoutANumberIsNull() {
        // Ad Astra (3182): "دقیقه روی مک‌براید …" — no number, no duration.
        assertNull(formatDuration("دقیقه روی مک‌براید در جستجوی پدر خود"))
    }
}
