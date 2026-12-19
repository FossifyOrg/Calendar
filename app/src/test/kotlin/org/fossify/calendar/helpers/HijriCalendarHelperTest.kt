package org.fossify.calendar.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.temporal.ChronoField
import java.util.Locale

class HijriCalendarHelperTest {

    @Test
    fun convertsKnownGregorianDatesToHijrah() {
        val eidFitr2026 = HijriCalendarHelper.toHijrahDate("20260320")
        assertNotNull(eidFitr2026)
        assertEquals(YEAR_1447, eidFitr2026!!.get(ChronoField.YEAR_OF_ERA))
        assertEquals(MONTH_SHAWWAL, eidFitr2026.get(ChronoField.MONTH_OF_YEAR))
        assertEquals(1, eidFitr2026.get(ChronoField.DAY_OF_MONTH))

        val islamicNewYear1448 = HijriCalendarHelper.toHijrahDate("20260616")
        assertNotNull(islamicNewYear1448)
        assertEquals(YEAR_1448, islamicNewYear1448!!.get(ChronoField.YEAR_OF_ERA))
        assertEquals(1, islamicNewYear1448.get(ChronoField.MONTH_OF_YEAR))
        assertEquals(1, islamicNewYear1448.get(ChronoField.DAY_OF_MONTH))

        val leapDay2024 = HijriCalendarHelper.toHijrahDate("20240229")
        assertNotNull(leapDay2024)
        assertEquals(YEAR_1445, leapDay2024!!.get(ChronoField.YEAR_OF_ERA))
        assertEquals(MONTH_SHABAN, leapDay2024.get(ChronoField.MONTH_OF_YEAR))
        assertEquals(DAY_19, leapDay2024.get(ChronoField.DAY_OF_MONTH))
    }

    @Test
    fun appliesPositiveAndNegativeOffsetsAcrossBoundaries() {
        val delayed = HijriCalendarHelper.toHijrahDate("20260320", -1)
        assertNotNull(delayed)
        assertEquals(MONTH_RAMADAN, delayed!!.get(ChronoField.MONTH_OF_YEAR))

        val advanced = HijriCalendarHelper.toHijrahDate("20260320", 1)
        assertNotNull(advanced)
        assertEquals(MONTH_SHAWWAL, advanced!!.get(ChronoField.MONTH_OF_YEAR))
        assertEquals(2, advanced.get(ChronoField.DAY_OF_MONTH))

        val prevYear = HijriCalendarHelper.toHijrahDate("20260616", -1)
        assertNotNull(prevYear)
        assertEquals(YEAR_1447, prevYear!!.get(ChronoField.YEAR_OF_ERA))
        assertEquals(MONTH_DHU_AL_HIJJAH, prevYear.get(ChronoField.MONTH_OF_YEAR))
    }

    @Test
    fun clampsOutOfBoundsOffsets() {
        assertEquals(HijriCalendarHelper.MIN_OFFSET_DAYS, HijriCalendarHelper.clampOffset(BELOW_MIN_OFFSET))
        assertEquals(HijriCalendarHelper.MAX_OFFSET_DAYS, HijriCalendarHelper.clampOffset(ABOVE_MAX_OFFSET))
        assertEquals(
            HijriCalendarHelper.toHijrahDate("20260320", HijriCalendarHelper.MIN_OFFSET_DAYS),
            HijriCalendarHelper.toHijrahDate("20260320", BELOW_MIN_OFFSET)
        )
        assertEquals(
            HijriCalendarHelper.toHijrahDate("20260320", HijriCalendarHelper.MAX_OFFSET_DAYS),
            HijriCalendarHelper.toHijrahDate("20260320", ABOVE_MAX_OFFSET)
        )
    }

    @Test
    fun formatsFullDateAcrossLocales() {
        val english = HijriCalendarHelper.formatFullDate("20260320", 0, Locale.ENGLISH)
        assertNotNull(english)
        assertTrue(english!!.startsWith("1 "))
        assertTrue(english.contains("1447"))

        val arabic = HijriCalendarHelper.formatFullDate("20260320", 0, Locale.forLanguageTag("ar"))
        assertNotNull(arabic)
        assertTrue(arabic!!.contains("1447"))

        val french = HijriCalendarHelper.formatFullDate("20260320", 0, Locale.FRENCH)
        assertNotNull(french)
        assertTrue(french!!.contains("1447"))
    }

    @Test
    fun formatsMonthSpanForSingleMonthTwoMonthsAndYearRollover() {
        val singleMonth = HijriCalendarHelper.formatMonthSpan(
            year = YEAR_2014,
            month = 2,
            daysInMonth = DAYS_IN_NON_LEAP_FEB,
            offsetDays = 0,
            locale = Locale.ENGLISH
        )
        assertNotNull(singleMonth)
        assertTrue(!singleMonth!!.contains(" - "))
        assertTrue(singleMonth.endsWith("1435"))

        val twoMonthsSameYear = HijriCalendarHelper.formatMonthSpan(
            year = YEAR_2026,
            month = MONTH_MARCH,
            daysInMonth = DAYS_IN_LONG_MONTH,
            offsetDays = 0,
            locale = Locale.ENGLISH
        )
        assertNotNull(twoMonthsSameYear)
        assertTrue(twoMonthsSameYear!!.contains(" - "))
        assertTrue(twoMonthsSameYear.endsWith("1447"))

        val yearRollover = HijriCalendarHelper.formatMonthSpan(
            year = YEAR_2026,
            month = MONTH_JUNE,
            daysInMonth = DAYS_IN_SHORT_MONTH,
            offsetDays = 0,
            locale = Locale.ENGLISH
        )
        assertNotNull(yearRollover)
        assertTrue(yearRollover!!.contains("1447 - "))
        assertTrue(yearRollover.endsWith("1448"))
    }

    @Test
    fun handlesMalformedDayCodesAndOutOfRangeYearsGracefully() {
        assertNull(HijriCalendarHelper.toHijrahDate(""))
        assertNull(HijriCalendarHelper.toHijrahDate("202603"))
        assertNull(HijriCalendarHelper.toHijrahDate("abcd0101"))
        assertNull(HijriCalendarHelper.toHijrahDate("20260230"))
        assertNull(HijriCalendarHelper.toHijrahDate("20261301"))
        assertNull(HijriCalendarHelper.toHijrahDate("17000101"))
        assertNull(HijriCalendarHelper.toHijrahDate("23000101"))
        assertNull(HijriCalendarHelper.getDayOfMonth("invalid"))
        assertNull(HijriCalendarHelper.formatFullDate("17000101"))
    }

    companion object {
        private const val YEAR_1445 = 1445
        private const val YEAR_1447 = 1447
        private const val YEAR_1448 = 1448
        private const val YEAR_2014 = 2014
        private const val YEAR_2026 = 2026
        private const val MONTH_MARCH = 3
        private const val MONTH_JUNE = 6
        private const val MONTH_SHABAN = 8
        private const val MONTH_RAMADAN = 9
        private const val MONTH_SHAWWAL = 10
        private const val MONTH_DHU_AL_HIJJAH = 12
        private const val DAY_19 = 19
        private const val DAYS_IN_NON_LEAP_FEB = 28
        private const val DAYS_IN_SHORT_MONTH = 30
        private const val DAYS_IN_LONG_MONTH = 31
        private const val BELOW_MIN_OFFSET = -10
        private const val ABOVE_MAX_OFFSET = 10
    }
}
