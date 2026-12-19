package org.fossify.calendar.helpers

import java.time.DateTimeException
import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Locale

object HijriCalendarHelper {
    const val MIN_OFFSET_DAYS = -3
    const val MAX_OFFSET_DAYS = 3

    private const val DAY_CODE_LENGTH = 8
    private const val YEAR_END_INDEX = 4
    private const val MONTH_END_INDEX = 6
    private const val DAY_END_INDEX = 8
    private const val FULL_DATE_PATTERN = "d MMMM yyyy"
    private const val MONTH_PATTERN = "MMMM"

    fun clampOffset(offsetDays: Int): Int = offsetDays.coerceIn(MIN_OFFSET_DAYS, MAX_OFFSET_DAYS)

    fun toHijrahDate(
        year: Int,
        month: Int,
        dayOfMonth: Int,
        offsetDays: Int = 0
    ): HijrahDate? {
        return try {
            val gregorianDate = LocalDate.of(year, month, dayOfMonth)
                .plusDays(clampOffset(offsetDays).toLong())
            HijrahDate.from(gregorianDate)
        } catch (_: DateTimeException) {
            null
        }
    }

    fun toHijrahDate(dayCode: String, offsetDays: Int = 0): HijrahDate? {
        if (dayCode.length != DAY_CODE_LENGTH) {
            return null
        }

        val year = dayCode.substring(0, YEAR_END_INDEX).toIntOrNull() ?: return null
        val month = dayCode.substring(YEAR_END_INDEX, MONTH_END_INDEX).toIntOrNull() ?: return null
        val day = dayCode.substring(MONTH_END_INDEX, DAY_END_INDEX).toIntOrNull() ?: return null
        return toHijrahDate(year, month, day, offsetDays)
    }

    fun getDayOfMonth(dayCode: String, offsetDays: Int = 0): Int? {
        return toHijrahDate(dayCode, offsetDays)?.get(ChronoField.DAY_OF_MONTH)
    }

    fun formatFullDate(
        dayCode: String,
        offsetDays: Int = 0,
        locale: Locale = Locale.getDefault()
    ): String? {
        val hijrahDate = toHijrahDate(dayCode, offsetDays) ?: return null
        val formatter = DateTimeFormatter.ofPattern(FULL_DATE_PATTERN, locale)
            .withChronology(HijrahChronology.INSTANCE)
        return formatter.format(hijrahDate)
    }

    fun formatMonthSpan(
        year: Int,
        month: Int,
        daysInMonth: Int,
        offsetDays: Int = 0,
        locale: Locale = Locale.getDefault()
    ): String? {
        val startDate = toHijrahDate(year, month, 1, offsetDays) ?: return null
        val endDate = toHijrahDate(year, month, daysInMonth, offsetDays) ?: return null

        val monthFormatter = DateTimeFormatter.ofPattern(MONTH_PATTERN, locale)
            .withChronology(HijrahChronology.INSTANCE)
        val startMonth = monthFormatter.format(startDate)
        val endMonth = monthFormatter.format(endDate)
        val startYear = startDate.get(ChronoField.YEAR_OF_ERA)
        val endYear = endDate.get(ChronoField.YEAR_OF_ERA)

        return when {
            startYear == endYear && startMonth == endMonth -> "$startMonth $startYear"
            startYear == endYear -> "$startMonth - $endMonth $startYear"
            else -> "$startMonth $startYear - $endMonth $endYear"
        }
    }
}
