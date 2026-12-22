package com.example.habittracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HabitCalendarUtilsTest {
    private fun date(year: Int, month: Int, day: Int) =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day)
        }

    @Test fun leapYearFebruaryHasTwentyNineDays() {
        val result = HabitCalendarUtils.summarize(
            2024, Calendar.FEBRUARY, emptySet(), date(2024, Calendar.MARCH, 1),
            TimeZone.getTimeZone("UTC")
        )
        assertEquals(29, result.daysInMonth)
        assertEquals(29, result.elapsedDays)
    }

    @Test fun calendarStartsWithMonday() {
        val result = HabitCalendarUtils.summarize(
            2024, Calendar.SEPTEMBER, emptySet(), date(2024, Calendar.OCTOBER, 1),
            TimeZone.getTimeZone("UTC")
        )
        assertEquals(6, result.leadingEmptyCells)
    }

    @Test fun currentMonthDenominatorStopsAtToday() {
        val result = HabitCalendarUtils.summarize(
            2026, Calendar.DECEMBER,
            setOf("2026-12-01", "2026-12-15", "2026-12-20"),
            date(2026, Calendar.DECEMBER, 15), TimeZone.getTimeZone("UTC")
        )
        assertEquals(15, result.elapsedDays)
        assertEquals(13, result.completionPercent)
        assertEquals(HabitDayStatus.FUTURE, result.days[19].status)
    }

    @Test fun pastMonthCountsAllDaysAndIgnoresInvalidAndDuplicateKeys() {
        val result = HabitCalendarUtils.summarize(
            2024, Calendar.FEBRUARY,
            setOf("2024-02-01", "2024-02-01", "2024-02-31", "not-a-date"),
            date(2024, Calendar.MARCH, 1), TimeZone.getTimeZone("UTC")
        )
        assertEquals(29, result.elapsedDays)
        assertEquals(1, result.completedDays)
        assertEquals(3, result.completionPercent)
    }

    @Test fun scheduledCalendarExcludesRestDaysFromDenominator() {
        val result = HabitCalendarUtils.summarize(
            2026, Calendar.DECEMBER,
            setOf("2026-12-14", "2026-12-16"),
            date(2026, Calendar.DECEMBER, 16),
            TimeZone.getTimeZone("UTC"),
            setOf(Calendar.MONDAY, Calendar.WEDNESDAY)
        )
        assertEquals(16, result.elapsedDays)
        assertEquals(5, result.dueDays)
        assertEquals(2, result.completedDueDays)
        assertEquals(40, result.completionPercent)
        assertEquals(HabitDayStatus.NOT_SCHEDULED, result.days[1].status)
    }

    @Test fun completedHistoryRemainsVisibleAfterScheduleChanges() {
        val result = HabitCalendarUtils.summarize(
            2026, Calendar.DECEMBER,
            setOf("2026-12-15"),
            date(2026, Calendar.DECEMBER, 16),
            TimeZone.getTimeZone("UTC"),
            setOf(Calendar.MONDAY, Calendar.WEDNESDAY)
        )
        assertEquals(HabitDayStatus.COMPLETED, result.days[14].status)
        assertEquals(0, result.completedDueDays)
    }

    @Test fun futureMonthHasNoElapsedDays() {
        val result = HabitCalendarUtils.summarize(
            2027, Calendar.JANUARY, emptySet(),
            date(2026, Calendar.DECEMBER, 15), TimeZone.getTimeZone("UTC")
        )
        assertEquals(0, result.elapsedDays)
        assertEquals(0, result.completionPercent)
        assertTrue(result.days.all { it.status == HabitDayStatus.FUTURE })
    }

    @Test fun monthNavigationCalculationHandlesYearBoundary() {
        val result = HabitCalendarUtils.summarize(
            2026, Calendar.DECEMBER, setOf("2026-12-31"),
            date(2027, Calendar.JANUARY, 1), TimeZone.getTimeZone("UTC")
        )
        assertEquals(31, result.daysInMonth)
        assertEquals(31, result.elapsedDays)
        assertEquals(1, result.completedDays)
    }
}
