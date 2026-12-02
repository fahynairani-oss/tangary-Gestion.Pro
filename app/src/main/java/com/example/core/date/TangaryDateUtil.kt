package com.example.core.date

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

data class TangaryDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<TangaryDate> {

    override fun compareTo(other: TangaryDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIsoString(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toFrenchShort(): String = String.format(Locale.FRENCH, "%02d/%02d/%04d", day, month, year)

    fun toFrenchLong(): String {
        val dow = TangaryDateUtil.dayOfWeekNameFrench(year, month, day)
        val monthName = TangaryDateUtil.monthNameFrench(month)
        return "$dow $day $monthName $year"
    }

    fun toEpochDay(): Long = TangaryDateUtil.toEpochDay(year, month, day)

    fun plusDays(days: Int): TangaryDate = TangaryDateUtil.fromEpochDay(toEpochDay() + days)

    fun plusMonths(months: Int): TangaryDate {
        val totalMonths = (year * 12 + (month - 1)) + months
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = TangaryDateUtil.daysInMonth(newYear, newMonth)
        return TangaryDate(newYear, newMonth, day.coerceAtMost(maxDay))
    }

    fun plusYears(years: Int): TangaryDate {
        val newYear = year + years
        val maxDay = TangaryDateUtil.daysInMonth(newYear, month)
        return TangaryDate(newYear, month, day.coerceAtMost(maxDay))
    }
}

object TangaryDateUtil {
    fun currentYear(): Int = today().year

    private val frenchMonths = listOf(
        "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
        "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    )

    private val frenchMonthsShort = listOf(
        "Jan", "Fév", "Mar", "Avr", "Mai", "Jun",
        "Jul", "Aoû", "Sep", "Oct", "Nov", "Déc"
    )

    // ISO: 1 = Lundi .. 7 = Dimanche
    private val frenchDays = listOf(
        "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"
    )

    private val frenchDaysShort = listOf(
        "Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim"
    )

    fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> throw IllegalArgumentException("Mois invalide: $month")
        }
    }

    fun monthNameFrench(month: Int): String = frenchMonths[(month - 1).coerceIn(0, 11)]

    fun monthNameShortFrench(month: Int): String = frenchMonthsShort[(month - 1).coerceIn(0, 11)]

    fun dayShortFrench(isoDayOfWeek: Int): String = frenchDaysShort[(isoDayOfWeek - 1).coerceIn(0, 6)]

    /**
     * Proleptic Gregorian algorithm (Sakamoto/Howard Hinnant) -> Days since 1970-01-01.
     */
    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val y = year.toLong() - if (month <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = month.toLong()
        val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun fromEpochDay(epochDay: Long): TangaryDate {
        val z = epochDay + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        val finalYear = y + if (m <= 2) 1 else 0
        return TangaryDate(finalYear.toInt(), m.toInt(), d.toInt())
    }

    /**
     * Returns 1 = Lundi .. 7 = Dimanche (1970-01-01 was Thursday = 4)
     */
    fun dayOfWeekIso(year: Int, month: Int, day: Int): Int {
        val epochDay = toEpochDay(year, month, day)
        val zeroBased = Math.floorMod(epochDay + 3L, 7L).toInt() // 0=Mon..6=Sun
        return zeroBased + 1
    }

    fun dayOfWeekNameFrench(year: Int, month: Int, day: Int): String {
        return frenchDays[dayOfWeekIso(year, month, day) - 1]
    }

    fun today(): TangaryDate {
        val cal = GregorianCalendar.getInstance()
        return TangaryDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Date initiale par défaut au démarrage : correspond toujours à la date réelle du téléphone.
     */
    fun initialCalendarDate(): TangaryDate = today()

    fun currentTimeFormatted(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.FRENCH)
        return sdf.format(Date())
    }

    fun formatTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRENCH)
        return sdf.format(Date(epochMillis))
    }

    fun parseIso(iso: String): TangaryDate? {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        val maxD = daysInMonth(y, m)
        if (d !in 1..maxD) return null
        return TangaryDate(y, m, d)
    }

    fun monthStartEpochDay(year: Int, month: Int): Long = toEpochDay(year, month, 1)

    fun monthEndEpochDay(year: Int, month: Int): Long = toEpochDay(year, month, daysInMonth(year, month))

    fun yearStartEpochDay(year: Int): Long = toEpochDay(year, 1, 1)

    fun yearEndEpochDay(year: Int): Long = toEpochDay(year, 12, 31)

    fun weekDaysFor(date: TangaryDate): List<TangaryDate> {
        val dow = dayOfWeekIso(date.year, date.month, date.day)
        val monday = date.plusDays(-(dow - 1))
        return (0..6).map { monday.plusDays(it) }
    }

    fun quarterOfMonth(month: Int): Int = ((month - 1) / 3) + 1

    fun toMillisAtHour(date: TangaryDate, hour: Int = 8, minute: Int = 0): Long {
        val cal = GregorianCalendar(date.year, date.month - 1, date.day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun taskOneWeekBeforeReminderMillis(startEpochDay: Long, hour: Int = 8, minute: Int = 0): Long {
        val executionDate = fromEpochDay(startEpochDay)
        val reminderDate = executionDate.plusDays(-7)
        return toMillisAtHour(reminderDate, hour, minute)
    }
}
