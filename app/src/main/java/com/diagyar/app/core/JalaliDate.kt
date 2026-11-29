package com.diagyar.app.core

import java.util.Calendar
import java.util.TimeZone

data class JalaliDateTime(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int)

/**
 * Solar Hijri (Jalali) conversion using the established jalaali algorithm
 * (the 2820-year-cycle arithmetic with the standard break-years table, as
 * used by maintained Jalali calendar libraries). Timestamps are always
 * stored as UTC epoch milliseconds; conversion happens only for display,
 * in the device timezone. Sorting is always by epoch, never by string.
 */
object JalaliDate {
    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    // The reference jalaali arithmetic uses truncating (C/JavaScript-style)
    // division; Kotlin's Int division and % already truncate toward zero.
    // Floor division here shifts some dates by a full year.
    private fun div(a: Int, b: Int) = a / b
    private fun mod(a: Int, b: Int) = a % b

    /** Julian day number of a Gregorian date. */
    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        val d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * mod(gm + 9, 12) + 2, 5) + gd - 34840408
        return d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
    }

    private fun d2g(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j += div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return Triple(gy, gm, gd)
    }

    /** (years since last leap year [0 = leap], Gregorian year, March day of Farvardin 1). */
    private fun jalCal(jy: Int): Triple<Int, Int, Int> {
        require(jy >= BREAKS[0] && jy < BREAKS.last()) { "Jalali year out of range: $jy" }
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        for (i in 1 until BREAKS.size) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return Triple(leap, gy, march)
    }

    fun isLeapYear(jy: Int): Boolean = jalCal(jy).first == 0

    /** Julian day number of a Jalali date. */
    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy)
        return g2d(r.second, 3, r.third) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    private fun d2j(jdn: Int): Triple<Int, Int, Int> {
        val gy = d2g(jdn).first
        var jy = gy - 621
        while (j2d(jy + 1, 1, 1) <= jdn) jy++
        while (j2d(jy, 1, 1) > jdn) jy--
        val dayOfYear = jdn - j2d(jy, 1, 1) // 0-based
        return if (dayOfYear < 186)
            Triple(jy, 1 + dayOfYear / 31, dayOfYear % 31 + 1)
        else
            Triple(jy, 7 + (dayOfYear - 186) / 30, (dayOfYear - 186) % 30 + 1)
    }

    /** Gregorian -> Jalali (pure date conversion, for tests and reports). */
    fun fromGregorian(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> = d2j(g2d(gy, gm, gd))

    fun toJalali(epochMs: Long, tz: TimeZone = TimeZone.getDefault()): JalaliDateTime {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        val (jy, jm, jd) = fromGregorian(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        return JalaliDateTime(jy, jm, jd, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    /** "۱۴۰۵/۰۹/۰۸" */
    fun formatDate(epochMs: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val j = toJalali(epochMs, tz)
        return PersianNumbers.convert("%04d/%02d/%02d".format(j.year, j.month, j.day))
    }

    /** "۱۴:۳۵" (24-hour). */
    fun formatTime(epochMs: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val j = toJalali(epochMs, tz)
        return PersianNumbers.convert("%02d:%02d".format(j.hour, j.minute))
    }

    /** "۱۴۰۵/۰۹/۰۸ - ۱۴:۳۵" */
    fun formatDateTime(epochMs: Long, tz: TimeZone = TimeZone.getDefault()): String =
        "${formatDate(epochMs, tz)} - ${formatTime(epochMs, tz)}"
}
