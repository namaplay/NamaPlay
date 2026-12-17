package com.namaplay.app.utils

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Jalali (Shamsi / Persian) calendar conversion and date display
 * (round 56, item 3).
 *
 * Persian UI shows Jalali dates with Persian digits; English UI keeps
 * Gregorian dates with Latin digits. Before this, the Continue
 * Watching / history card formatted `updatedAt` with the device
 * locale's Gregorian `DateFormat` and only localised the digits, so
 * Persian UI showed e.g. «۲۰۲۶/۱۲/۱۳ ۶:۴۵ ب.ظ.» — a Gregorian date in
 * Persian digits.
 *
 * Pure Kotlin arithmetic (the Birashk / jalaali algorithm with its
 * break-year table), no new dependency and no Android API, so it is
 * unit-testable on the JVM and works on minSdk 24 without relying on
 * `android.icu.util.PersianCalendar` (API 24+, but not available to
 * local unit tests). Epoch-millis entry points read the Gregorian
 * fields through [GregorianCalendar] in an explicit [TimeZone], so a
 * timestamp near midnight converts by the local calendar day, exactly
 * like the `DateFormat` it replaces.
 *
 * Scope note: this converts dates the app itself generates (watched
 * timestamps, backup filename stamps). Release years stay Gregorian
 * year-only values ([formatYear]) — a movie's 2026 is not a Jalali
 * date, and provider description text is content, not an app date.
 */

/** A Jalali calendar date. [month] is 1..12 (Farvardin..Esfand). */
data class JalaliDate(val year: Int, val month: Int, val day: Int)

/** A Gregorian calendar date. [month] is 1..12. */
data class GregorianDate(val year: Int, val month: Int, val day: Int)

// Break years of the 33-year leap cycles (jalaali algorithm). The
// table is what makes the arithmetic match the official calendar
// instead of a plain 33-year approximation.
private val JALALI_BREAKS = intArrayOf(
    -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
    1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
)

private class JalCal(val leap: Int, val gregorianYear: Int, val marchDay: Int)

/**
 * Leap status and Nowruz (1 Farvardin) placement for Jalali year [jy]:
 * [JalCal.leap] is 0 when [jy] itself is a leap year, otherwise the
 * number of years since the last leap year; 1 Farvardin of [jy] falls
 * on March [JalCal.marchDay] of [JalCal.gregorianYear].
 */
private fun jalCal(jy: Int): JalCal {
    val gregorianYear = jy + 621
    var leapJalali = -14
    var previousBreak = JALALI_BREAKS[0]
    var jump = 0
    for (i in 1 until JALALI_BREAKS.size) {
        val breakYear = JALALI_BREAKS[i]
        jump = breakYear - previousBreak
        if (jy < breakYear) break
        leapJalali += jump / 33 * 8 + (jump % 33) / 4
        previousBreak = breakYear
    }
    var n = jy - previousBreak
    leapJalali += n / 33 * 8 + (n % 33 + 3) / 4
    if (jump % 33 == 4 && jump - n == 4) leapJalali += 1

    val leapGregorian = gregorianYear / 4 -
        ((gregorianYear / 100 + 1) * 3) / 4 - 150
    val marchDay = 20 + leapJalali - leapGregorian

    if (jump - n < 6) n = n - jump + (jump + 4) / 33 * 33
    var leap = (n + 1) % 33 - 1
    leap %= 4
    if (leap == -1) leap = 4
    return JalCal(leap, gregorianYear, marchDay)
}

/** Gregorian date -> Julian day number. */
private fun gregorianToDayNumber(year: Int, month: Int, day: Int): Int {
    var d = (year + (month - 8) / 6 + 100100) * 1461 / 4 +
        (153 * ((month + 9) % 12) + 2) / 5 + day - 34840408
    d = d - ((year + 100100 + (month - 8) / 6) / 100 * 3) / 4 + 752
    return d
}

/** Julian day number -> Gregorian date. */
private fun dayNumberToGregorian(dayNumber: Int): GregorianDate {
    var j = 4 * dayNumber + 139361631
    j += ((4 * dayNumber + 183187720) / 146097 * 3) / 4 * 4 - 3908
    val i = (j % 1461) / 4 * 5 + 308
    val day = (i % 153) / 5 + 1
    val month = (i / 153) % 12 + 1
    val year = j / 1461 - 100100 + (8 - month) / 6
    return GregorianDate(year, month, day)
}

/** Jalali date -> Julian day number. */
private fun jalaliToDayNumber(year: Int, month: Int, day: Int): Int {
    val r = jalCal(year)
    return gregorianToDayNumber(r.gregorianYear, 3, r.marchDay) +
        (month - 1) * 31 - month / 7 * (month - 7) + day - 1
}

/** Julian day number -> Jalali date. */
private fun dayNumberToJalali(dayNumber: Int): JalaliDate {
    val gregorianYear = dayNumberToGregorian(dayNumber).year
    var jalaliYear = gregorianYear - 621
    val r = jalCal(jalaliYear)
    val nowruzDayNumber = gregorianToDayNumber(gregorianYear, 3, r.marchDay)
    var k = dayNumber - nowruzDayNumber
    return if (k >= 0) {
        if (k <= 185) {
            // Months 1..6 have 31 days.
            JalaliDate(jalaliYear, 1 + k / 31, k % 31 + 1)
        } else {
            k -= 186
            // Months 7..12 have 30 days (Esfand 29/30 at the end).
            JalaliDate(jalaliYear, 7 + k / 30, k % 30 + 1)
        }
    } else {
        // Before Nowruz: previous Jalali year. r.leap == 1 means the
        // previous year was the leap year, so Esfand had 30 days.
        jalaliYear -= 1
        k += 179
        if (r.leap == 1) k += 1
        JalaliDate(jalaliYear, 7 + k / 30, k % 30 + 1)
    }
}

/** Converts a Gregorian date to Jalali, e.g. 2026-12-13 -> 1405-09-22. */
fun gregorianToJalali(year: Int, month: Int, day: Int): JalaliDate {
    require(month in 1..12) { "Gregorian month out of range: $month" }
    require(day in 1..31) { "Gregorian day out of range: $day" }
    return dayNumberToJalali(gregorianToDayNumber(year, month, day))
}

/** Converts a Jalali date back to Gregorian. */
fun jalaliToGregorian(date: JalaliDate): GregorianDate {
    require(date.month in 1..12) { "Jalali month out of range: ${date.month}" }
    require(date.day in 1..jalaliMonthLength(date.year, date.month)) {
        "Jalali day out of range: ${date.day} for ${date.year}-${date.month}"
    }
    return dayNumberToGregorian(jalaliToDayNumber(date.year, date.month, date.day))
}

/** True when Jalali [year] is a leap year (Esfand has 30 days). */
fun isJalaliLeapYear(year: Int): Boolean = jalCal(year).leap == 0

/** Days in Jalali [month] of [year]: 31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29/30. */
fun jalaliMonthLength(year: Int, month: Int): Int {
    require(month in 1..12) { "Jalali month out of range: $month" }
    return when {
        month <= 6 -> 31
        month <= 11 -> 30
        isJalaliLeapYear(year) -> 30
        else -> 29
    }
}

private fun gregorianCalendar(epochMillis: Long, timeZone: TimeZone): GregorianCalendar =
    GregorianCalendar(timeZone).apply { timeInMillis = epochMillis }

/** The Jalali calendar date of [epochMillis] in [timeZone]. */
fun jalaliDateOf(
    epochMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): JalaliDate {
    val cal = gregorianCalendar(epochMillis, timeZone)
    return gregorianToJalali(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

/**
 * Watched-at line for the history / Continue Watching card, in the
 * app language:
 * - fa: Jalali date + time, Persian digits, «ق.ظ.»/«ب.ظ.» markers —
 *   «۱۴۰۵/۰۹/۲۲ · ۶:۴۵ ب.ظ.» (24-hour devices: «۱۴۰۵/۰۹/۲۲ · ۱۸:۴۵»).
 * - en: Gregorian date + time, Latin digits — "2026/12/13 · 6:45 PM"
 *   (24-hour devices: "2026/12/13 · 18:45").
 *
 * [is24Hour] is the device preference
 * (`android.text.format.DateFormat.is24HourFormat` at the call site),
 * so the time keeps the shape the user chose in system settings.
 * The date order is yyyy/MM/dd in both languages: it matches the
 * Persian layout the card already had and is unambiguous in English.
 */
fun formatDisplayDateTime(
    epochMillis: Long,
    language: String,
    is24Hour: Boolean,
    timeZone: TimeZone = TimeZone.getDefault()
): String {
    val cal = gregorianCalendar(epochMillis, timeZone)
    val hour24 = cal.get(Calendar.HOUR_OF_DAY)
    val minute = twoDigits(cal.get(Calendar.MINUTE))
    return if (language == "fa") {
        val jalali = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val date = "${jalali.year}/${twoDigits(jalali.month)}/${twoDigits(jalali.day)}"
        val time = if (is24Hour) {
            "${twoDigits(hour24)}:$minute"
        } else {
            val hour12 = when (val h = hour24 % 12) {
                0 -> 12
                else -> h
            }
            val marker = if (hour24 < 12) "ق.ظ." else "ب.ظ."
            "$hour12:$minute $marker"
        }
        "$date · $time".toPersianDigits()
    } else {
        val date = "${cal.get(Calendar.YEAR)}/" +
            "${twoDigits(cal.get(Calendar.MONTH) + 1)}/" +
            twoDigits(cal.get(Calendar.DAY_OF_MONTH))
        val time = if (is24Hour) {
            "${twoDigits(hour24)}:$minute"
        } else {
            val hour12 = when (val h = hour24 % 12) {
                0 -> 12
                else -> h
            }
            val marker = if (hour24 < 12) "AM" else "PM"
            "$hour12:$minute $marker"
        }
        "$date · $time"
    }
}

/**
 * Date stamp for a user-visible filename (backup export), in the app
 * language's calendar but always Latin digits — filenames keep Latin
 * digits by the round-25 rule, and yyyy-MM-dd stays sortable:
 * fa -> "1405-09-22" (Jalali), en -> "2026-12-13" (Gregorian).
 */
fun formatFileDateStamp(
    epochMillis: Long,
    language: String,
    timeZone: TimeZone = TimeZone.getDefault()
): String {
    val cal = gregorianCalendar(epochMillis, timeZone)
    return if (language == "fa") {
        val jalali = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        "${jalali.year}-${twoDigits(jalali.month)}-${twoDigits(jalali.day)}"
    } else {
        "${cal.get(Calendar.YEAR)}-" +
            "${twoDigits(cal.get(Calendar.MONTH) + 1)}-" +
            twoDigits(cal.get(Calendar.DAY_OF_MONTH))
    }
}
