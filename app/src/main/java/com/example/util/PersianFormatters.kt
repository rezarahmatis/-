package com.example.util

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

object PersianFormatters {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    private val jalaliMonths = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند",
    )

    // Index 1 = Saturday (شنبه) ... 7 = Friday (جمعه)
    val persianWeekdaysFull = listOf(
        "شنبه",
        "یکشنبه",
        "دوشنبه",
        "سه‌شنبه",
        "چهارشنبه",
        "پنج‌شنبه",
        "جمعه",
    )

    val persianWeekdaysShort = listOf(
        "ش",
        "ی",
        "د",
        "س",
        "چ",
        "پ",
        "ج",
    )

    fun String.toPersianDigits(): String {
        val sb = StringBuilder(length)
        for (ch in this) {
            if (ch in '0'..'9') {
                sb.append(persianDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun Int.toPersian(): String = toString().toPersianDigits()

    fun Long.toPersian(): String = toString().toPersianDigits()

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour, minute).toPersianDigits()

    fun formatCurrentTime(): String {
        val cal = Calendar.getInstance()
        return formatTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    fun formatMilliliters(ml: Long): String {
        return "${ml.toPersian()} میلی‌لیتر"
    }

    fun formatLitersOrMl(ml: Long): String {
        return if (ml >= 1000L && ml % 100L == 0L) {
            val liters = ml / 1000.0
            val formatted = if (ml % 1000L == 0L) {
                (ml / 1000L).toString()
            } else {
                String.format(Locale.US, "%.1f", liters).replace('.', '٫')
            }
            "${formatted.toPersianDigits()} لیتر"
        } else {
            "${ml.toPersian()} م‌ل"
        }
    }

    fun formatPercent(fraction: Float): String {
        val pct = (fraction.coerceIn(0f, 1f) * 100f).roundToInt()
        return "${pct.toPersian()}٪"
    }

    /** Returns ISO date key YYYY-MM-DD in local device timezone for today + offsetDays. */
    fun dateKeyOffset(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return calendarToDateKey(cal)
    }

    fun calendarToDateKey(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /**
     * Converts Calendar.DAY_OF_WEEK (Sun=1..Sat=7) into Persian week index (Sat=1, Sun=2..Fri=7).
     */
    fun persianDayOfWeekIndex(cal: Calendar): Int {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 1
            Calendar.SUNDAY -> 2
            Calendar.MONDAY -> 3
            Calendar.TUESDAY -> 4
            Calendar.WEDNESDAY -> 5
            Calendar.THURSDAY -> 6
            Calendar.FRIDAY -> 7
            else -> 1
        }
    }

    /** Returns the 7 date keys of the current Iranian week (Saturday .. Friday) along with labels. */
    data class WeekDayInfo(
        val dateKey: String,
        val persianDayIndex: Int, // 1..7
        val shortLabel: String,
        val fullLabel: String,
        val jalaliDayNumber: String,
        val isToday: Boolean,
        val isFuture: Boolean,
    )

    fun currentIranianWeekDays(): List<WeekDayInfo> {
        val today = Calendar.getInstance()
        val todayKey = calendarToDateKey(today)
        val todayPersianIndex = persianDayOfWeekIndex(today) // 1..7 (Sat=1)
        val daysSinceSaturday = todayPersianIndex - 1

        val saturday = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysSinceSaturday)
        }

        return (0 until 7).map { offset ->
            val dayCal = (saturday.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val key = calendarToDateKey(dayCal)
            val (_, _, jDay) = gregorianToJalali(
                dayCal.get(Calendar.YEAR),
                dayCal.get(Calendar.MONTH) + 1,
                dayCal.get(Calendar.DAY_OF_MONTH),
            )
            val idx = offset + 1
            WeekDayInfo(
                dateKey = key,
                persianDayIndex = idx,
                shortLabel = persianWeekdaysShort[offset],
                fullLabel = persianWeekdaysFull[offset],
                jalaliDayNumber = jDay.toPersian(),
                isToday = key == todayKey,
                isFuture = offset > daysSinceSaturday,
            )
        }
    }

    /** Returns today's formatted Persian Jalali date, e.g. "شنبه ۵ دی ۱۴۰۵". */
    fun todayJalaliFormatted(): String {
        val cal = Calendar.getInstance()
        val weekday = persianWeekdaysFull[persianDayOfWeekIndex(cal) - 1]
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
        val monthName = jalaliMonths[(jm - 1).coerceIn(0, 11)]
        return "$weekday ${jd.toPersian()} $monthName ${jy.toPersian()}"
    }

    fun formatActiveDaysSummary(days: List<Long>): String {
        val sorted = days.map { it.toInt() }.distinct().filter { it in 1..7 }.sorted()
        if (sorted.size == 7) return "هر روز"
        if (sorted == listOf(1, 2, 3, 4, 5, 6)) return "شنبه تا پنج‌شنبه"
        if (sorted == listOf(1, 2, 3, 4, 5)) return "روزهای کاری"
        if (sorted == listOf(6, 7)) return "آخر هفته"
        return sorted.joinToString("، ") { persianWeekdaysShort[it - 1] }
    }

    /** Standard Gregorian to Solar Hijri (Jalali) conversion. */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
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
