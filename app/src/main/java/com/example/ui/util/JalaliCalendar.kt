package com.example.ui.util

import java.util.Calendar
import java.util.TimeZone

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
    val hour: Int,
    val minute: Int,
    val dayOfWeek: Int = 0 // java.util.Calendar.DAY_OF_WEEK (1=Sunday..7=Saturday)
) {
    val yearMonthKey: Int get() = year * 100 + month

    val monthName: String get() = JalaliCalendar.monthName(month)

    val dayOfWeekName: String get() = JalaliCalendar.dayOfWeekName(dayOfWeek)

    fun formatShortDate(): String {
        val mStr = month.toString().padStart(2, '0')
        val dStr = day.toString().padStart(2, '0')
        return "$year/$mStr/$dStr"
    }

    fun formatTime(): String {
        val hStr = hour.toString().padStart(2, '0')
        val minStr = minute.toString().padStart(2, '0')
        return "$hStr:$minStr"
    }

    fun formatShortDateTime(): String = "${formatShortDate()} ${formatTime()}"

    fun formatMonthYear(): String = "$monthName $year"

    fun formatFullDate(): String = "$day $monthName $year"

    fun formatFullDateWithWeekday(): String {
        val wd = dayOfWeekName
        return if (wd.isNotEmpty()) "$wd $day $monthName $year" else formatFullDate()
    }

    fun formatDayMonthTime(): String = "$day $monthName - ${formatTime()}"

    fun formatDayMonthWeekdayTime(): String {
        val wd = dayOfWeekName
        return if (wd.isNotEmpty()) "$wd $day $monthName - ${formatTime()}" else formatDayMonthTime()
    }

    fun formatDateTime(): String = "$day $monthName $year • ${formatTime()}"
}

object JalaliCalendar {

    private val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    fun monthName(month: Int): String {
        return monthNames.getOrElse(month - 1) { "" }
    }

    fun dayOfWeekName(calendarDayOfWeek: Int): String {
        return when (calendarDayOfWeek) {
            Calendar.SATURDAY -> "شنبه"
            Calendar.SUNDAY -> "یکشنبه"
            Calendar.MONDAY -> "دوشنبه"
            Calendar.TUESDAY -> "سه‌شنبه"
            Calendar.WEDNESDAY -> "چهارشنبه"
            Calendar.THURSDAY -> "پنج‌شنبه"
            Calendar.FRIDAY -> "جمعه"
            else -> ""
        }
    }

    fun formatYearMonthKey(key: Int): String {
        val year = key / 100
        val month = key % 100
        return "${monthName(month)} $year"
    }

    fun fromTimestamp(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): JalaliDate {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = millis
        val gY = cal.get(Calendar.YEAR)
        val gM = cal.get(Calendar.MONTH) + 1
        val gD = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val (jY, jM, jD) = gregorianToJalali(gY, gM, gD)
        return JalaliDate(jY, jM, jD, hour, minute, dow)
    }

    fun todayFullDateWithWeekday(timeZone: TimeZone = TimeZone.getDefault()): String {
        return fromTimestamp(System.currentTimeMillis(), timeZone).formatFullDateWithWeekday()
    }

    fun currentYearMonthKey(timeZone: TimeZone = TimeZone.getDefault()): Int {
        return fromTimestamp(System.currentTimeMillis(), timeZone).yearMonthKey
    }

    fun startOfTodayMillis(timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysAgoStartMillis(daysAgo: Int, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Exact Gregorian to Jalali (Shamsi) conversion.
     * Verified for leap years and standard Iranian calendar boundaries.
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }
}
