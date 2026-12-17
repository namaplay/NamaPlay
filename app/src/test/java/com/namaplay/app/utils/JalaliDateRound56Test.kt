package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Round 56, item 3 — Jalali/Shamsi dates in Persian UI.
 *
 * The history / Continue Watching card showed a Gregorian date in
 * Persian digits («۲۰۲۶/۱۲/۱۳ ۶:۴۵ ب.ظ.»). Persian UI must show the
 * Jalali date (۱۴۰۵/۰۹/۲۲), English UI stays Gregorian. These tests
 * pin the arithmetic converter against known calendar anchors
 * (Nowruz boundaries, leap Esfand), the month lengths, a daily
 * round-trip sweep, and the exact display/filename strings.
 */
class JalaliDateRound56Test {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(
        year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0,
        timeZone: TimeZone = utc
    ): Long = GregorianCalendar(timeZone).apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }.timeInMillis

    // ---- Known conversions ----

    @Test
    fun `screenshot date converts to Jalali`() {
        assertEquals(JalaliDate(1405, 9, 22), gregorianToJalali(2026, 12, 13))
        assertEquals(
            GregorianDate(2026, 12, 13),
            jalaliToGregorian(JalaliDate(1405, 9, 22))
        )
    }

    @Test
    fun `known anchors`() {
        assertEquals(JalaliDate(1378, 10, 11), gregorianToJalali(2000, 1, 1))
        assertEquals(JalaliDate(1357, 11, 22), gregorianToJalali(1979, 2, 11))
        assertEquals(JalaliDate(1402, 1, 1), gregorianToJalali(2023, 3, 21))
        assertEquals(JalaliDate(1401, 1, 1), gregorianToJalali(2022, 3, 21))
        assertEquals(JalaliDate(1400, 1, 1), gregorianToJalali(2021, 3, 21))
    }

    @Test
    fun `nowruz boundaries around leap and non-leap esfand`() {
        // 1402 not leap: Esfand ends on the 29th, Nowruz 1403 = 2024-03-20.
        assertEquals(JalaliDate(1402, 12, 29), gregorianToJalali(2024, 3, 19))
        assertEquals(JalaliDate(1403, 1, 1), gregorianToJalali(2024, 3, 20))
        // 1403 leap: Esfand has a 30th, Nowruz 1404 = 2025-03-21.
        assertEquals(JalaliDate(1403, 12, 30), gregorianToJalali(2025, 3, 20))
        assertEquals(JalaliDate(1404, 1, 1), gregorianToJalali(2025, 3, 21))
        // 1404 not leap: Nowruz 1405 = 2026-03-21.
        assertEquals(JalaliDate(1404, 12, 29), gregorianToJalali(2026, 3, 20))
        assertEquals(JalaliDate(1405, 1, 1), gregorianToJalali(2026, 3, 21))
        // 1399 leap: Esfand 30 = 2021-03-20.
        assertEquals(JalaliDate(1399, 12, 30), gregorianToJalali(2021, 3, 20))
        assertEquals(JalaliDate(1398, 12, 29), gregorianToJalali(2020, 3, 19))
        assertEquals(JalaliDate(1399, 1, 1), gregorianToJalali(2020, 3, 20))
    }

    @Test
    fun `leap years`() {
        assertTrue(isJalaliLeapYear(1399))
        assertTrue(isJalaliLeapYear(1403))
        assertTrue(isJalaliLeapYear(1408))
        assertFalse(isJalaliLeapYear(1400))
        assertFalse(isJalaliLeapYear(1404))
        assertFalse(isJalaliLeapYear(1405))
    }

    @Test
    fun `month lengths`() {
        val nonLeap = listOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29)
        val leap = listOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 30)
        assertEquals(nonLeap, (1..12).map { jalaliMonthLength(1404, it) })
        assertEquals(leap, (1..12).map { jalaliMonthLength(1403, it) })
        assertEquals(365, nonLeap.sum())
        assertEquals(366, leap.sum())
    }

    @Test
    fun `every day round-trips gregorian to jalali and back`() {
        val cal = GregorianCalendar(utc).apply {
            clear()
            set(2015, Calendar.JANUARY, 1)
        }
        repeat(365 * 21) {
            val gy = cal.get(Calendar.YEAR)
            val gm = cal.get(Calendar.MONTH) + 1
            val gd = cal.get(Calendar.DAY_OF_MONTH)
            val jalali = gregorianToJalali(gy, gm, gd)
            assertTrue(
                "month out of range for $gy-$gm-$gd -> $jalali",
                jalali.month in 1..12
            )
            assertTrue(
                "day out of range for $gy-$gm-$gd -> $jalali",
                jalali.day in 1..jalaliMonthLength(jalali.year, jalali.month)
            )
            assertEquals(
                "round trip failed for $gy-$gm-$gd -> $jalali",
                GregorianDate(gy, gm, gd),
                jalaliToGregorian(jalali)
            )
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
    }

    // ---- Display formatting ----

    @Test
    fun `persian card line is jalali with persian digits and marker`() {
        val watched = millis(2026, 12, 13, hour = 18, minute = 45)
        assertEquals(
            "۱۴۰۵/۰۹/۲۲ · ۶:۴۵ ب.ظ.",
            formatDisplayDateTime(watched, "fa", is24Hour = false, timeZone = utc)
        )
        assertEquals(
            "۱۴۰۵/۰۹/۲۲ · ۱۸:۴۵",
            formatDisplayDateTime(watched, "fa", is24Hour = true, timeZone = utc)
        )
    }

    @Test
    fun `persian morning midnight and noon markers`() {
        assertEquals(
            "۱۴۰۵/۰۹/۲۲ · ۶:۰۵ ق.ظ.",
            formatDisplayDateTime(
                millis(2026, 12, 13, hour = 6, minute = 5), "fa",
                is24Hour = false, timeZone = utc
            )
        )
        assertEquals(
            "۱۴۰۵/۰۹/۲۲ · ۱۲:۳۰ ق.ظ.",
            formatDisplayDateTime(
                millis(2026, 12, 13, hour = 0, minute = 30), "fa",
                is24Hour = false, timeZone = utc
            )
        )
        assertEquals(
            "۱۴۰۵/۰۹/۲۲ · ۱۲:۰۰ ب.ظ.",
            formatDisplayDateTime(
                millis(2026, 12, 13, hour = 12, minute = 0), "fa",
                is24Hour = false, timeZone = utc
            )
        )
    }

    @Test
    fun `english card line stays gregorian with latin digits`() {
        val watched = millis(2026, 12, 13, hour = 18, minute = 45)
        assertEquals(
            "2026/12/13 · 6:45 PM",
            formatDisplayDateTime(watched, "en", is24Hour = false, timeZone = utc)
        )
        assertEquals(
            "2026/12/13 · 18:45",
            formatDisplayDateTime(watched, "en", is24Hour = true, timeZone = utc)
        )
        assertEquals(
            "2026/12/13 · 12:30 AM",
            formatDisplayDateTime(
                millis(2026, 12, 13, hour = 0, minute = 30), "en",
                is24Hour = false, timeZone = utc
            )
        )
    }

    @Test
    fun `conversion follows the local calendar day`() {
        val tehran = TimeZone.getTimeZone("Asia/Tehran")
        // 20:00 UTC = 23:30 in Tehran, still 22 Azar.
        assertEquals(
            JalaliDate(1405, 9, 22),
            jalaliDateOf(millis(2026, 12, 13, hour = 20), tehran)
        )
        // 21:00 UTC = 00:30 next day in Tehran, 23 Azar.
        assertEquals(
            JalaliDate(1405, 9, 23),
            jalaliDateOf(millis(2026, 12, 13, hour = 21), tehran)
        )
    }

    // ---- Backup filename stamps ----

    @Test
    fun `file stamp is jalali in fa and gregorian in en, latin digits both`() {
        val now = millis(2026, 12, 13, hour = 18, minute = 45)
        assertEquals("1405-09-22", formatFileDateStamp(now, "fa", utc))
        assertEquals("2026-12-13", formatFileDateStamp(now, "en", utc))
    }

    @Test
    fun `backup filenames carry the language calendar stamp`() {
        val now = millis(2026, 12, 13, hour = 18, minute = 45)
        // Default timezone of the test JVM decides the calendar day
        // here; only the shape/calendar is pinned via the stamp test
        // above, so assert the fa/en names differ in year and keep
        // their extensions.
        val fa = BackupUtils.backupFileName("fa", now)
        val en = BackupUtils.backupFileName("en", now)
        assertTrue(fa, fa.startsWith("namaplay-backup-140"))
        assertTrue(fa, fa.endsWith(".json"))
        assertTrue(en, en.startsWith("namaplay-backup-202"))
        assertTrue(en, en.endsWith(".json"))
        assertTrue(
            BackupUtils.encryptedBackupFileName("fa", now)
                .startsWith("namaplay-backup-140")
        )
        assertTrue(
            BackupUtils.encryptedBackupFileName("en", now).endsWith(".npbak")
        )
    }
}
