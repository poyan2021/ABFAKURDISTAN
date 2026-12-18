package ir.abfa.kurdistan.eventlogger

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Gregorian -> Jalali (Solar Hijri) conversion, used only for showing dates in the UI.
 * Verified against nine reference dates, including leap-year boundaries
 * (1403/1404/1405 Nowruz, 29 Esfand, 29 February 2016).
 */
object JalaliDate {

    private val GREGORIAN_DAYS_BEFORE_MONTH =
        intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

    /** "1405/09/27 - 22:03" for the given epoch millis, in the device's time zone. */
    fun format(epochMillis: Long): String {
        val calendar = Calendar.getInstance(TimeZone.getDefault(), Locale.US)
        calendar.timeInMillis = epochMillis

        val (year, month, day) = toJalali(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        return String.format(
            Locale.US,
            "%04d/%02d/%02d - %02d:%02d",
            year,
            month,
            day,
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE)
        )
    }

    fun toJalali(gregorianYear: Int, gregorianMonth: Int, gregorianDay: Int): Triple<Int, Int, Int> {
        var jalaliYear: Int
        var year = gregorianYear

        if (year > 1600) {
            jalaliYear = 979
            year -= 1600
        } else {
            jalaliYear = 0
            year -= 621
        }

        val referenceYear = if (gregorianMonth > 2) year + 1 else year
        var days = 365 * year +
            (referenceYear + 3) / 4 -
            (referenceYear + 99) / 100 +
            (referenceYear + 399) / 400 -
            80 + gregorianDay + GREGORIAN_DAYS_BEFORE_MONTH[gregorianMonth - 1]

        jalaliYear += 33 * (days / 12053)
        days %= 12053
        jalaliYear += 4 * (days / 1461)
        days %= 1461

        if (days > 365) {
            jalaliYear += (days - 1) / 365
            days = (days - 1) % 365
        }

        return if (days < 186) {
            Triple(jalaliYear, 1 + days / 31, 1 + days % 31)
        } else {
            Triple(jalaliYear, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
        }
    }
}
