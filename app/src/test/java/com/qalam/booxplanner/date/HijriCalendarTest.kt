package com.qalam.booxplanner.date

import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.WeekStartDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HijriCalendarTest {

    @Test
    fun roundTripConversionWorksAcrossAllOffsets() {
        val sampleDates = listOf(
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2026, 2, 18),
            LocalDate.of(2026, 5, 25),
            LocalDate.of(2026, 12, 25),
            LocalDate.of(2027, 6, 15)
        )
        for (offset in -2..2) {
            for (greg in sampleDates) {
                val hijri = HijriCalendar.fromGregorian(greg, offset)
                val back = HijriCalendar.toGregorian(hijri.year, hijri.month, hijri.day, offset)
                assertNotNull("Failed inverse conversion for $greg offset=$offset", back)
                assertEquals("Round-trip mismatch for $greg offset=$offset", greg, back)
            }
        }
    }

    @Test
    fun moonSightingOffsetShiftsHijriDateConsistently() {
        val baseDate = LocalDate.of(2026, 3, 20)
        val zero = HijriCalendar.fromGregorian(baseDate, 0)
        val plusOne = HijriCalendar.fromGregorian(baseDate, +1)
        val minusOne = HijriCalendar.fromGregorian(baseDate, -1)

        // +1 offset on baseDate equals 0 offset on baseDate + 1 day
        assertEquals(HijriCalendar.fromGregorian(baseDate.plusDays(1), 0), plusOne)
        // -1 offset on baseDate equals 0 offset on baseDate - 1 day
        assertEquals(HijriCalendar.fromGregorian(baseDate.minusDays(1), 0), minusOne)
        // Clamping beyond [-2, +2]
        assertEquals(HijriCalendar.fromGregorian(baseDate, 2), HijriCalendar.fromGregorian(baseDate, 99))
        assertEquals(HijriCalendar.fromGregorian(baseDate, -2), HijriCalendar.fromGregorian(baseDate, -99))
        assertTrue(zero.year >= 1447)
    }

    @Test
    fun levantineArabicMonthNamesAreCorrect() {
        assertEquals("كانون الثاني", HijriCalendar.gregorianMonthName(1, AppLanguage.AR))
        assertEquals("آذار", HijriCalendar.gregorianMonthName(3, AppLanguage.AR))
        assertEquals("أيار", HijriCalendar.gregorianMonthName(5, AppLanguage.AR))
        assertEquals("آب", HijriCalendar.gregorianMonthName(8, AppLanguage.AR))
        assertEquals("تشرين الأول", HijriCalendar.gregorianMonthName(10, AppLanguage.AR))
        assertEquals("كانون الأول", HijriCalendar.gregorianMonthName(12, AppLanguage.AR))
    }

    @Test
    fun jordanWeekStartAndWeekendAreAccurate() {
        val orderedSun = HijriCalendar.orderedDaysOfWeek(WeekStartDay.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, orderedSun.first())
        assertEquals(DayOfWeek.SATURDAY, orderedSun.last())

        val orderedSat = HijriCalendar.orderedDaysOfWeek(WeekStartDay.SATURDAY)
        assertEquals(DayOfWeek.SATURDAY, orderedSat.first())

        val orderedMon = HijriCalendar.orderedDaysOfWeek(WeekStartDay.MONDAY)
        assertEquals(DayOfWeek.MONDAY, orderedMon.first())

        // Jordan weekend is Friday & Saturday
        assertTrue(HijriCalendar.isJordanWeekend(DayOfWeek.FRIDAY))
        assertTrue(HijriCalendar.isJordanWeekend(DayOfWeek.SATURDAY))
        assertFalse(HijriCalendar.isJordanWeekend(DayOfWeek.SUNDAY))
        assertFalse(HijriCalendar.isJordanWeekend(DayOfWeek.THURSDAY))

        // Dec 25, 2026 is Friday -> week starting Sunday begins Dec 20, 2026
        val dec25 = LocalDate.of(2026, 12, 25)
        val week = HijriCalendar.weekDates(dec25, WeekStartDay.SUNDAY)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 20), week.first())
        assertEquals(LocalDate.of(2026, 12, 26), week.last())
    }
}
