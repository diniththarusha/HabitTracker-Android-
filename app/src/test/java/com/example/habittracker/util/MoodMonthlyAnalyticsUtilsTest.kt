package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MoodMonthlyAnalyticsUtilsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(utc).apply { clear(); set(year, month, day, hour, 0, 0) }.timeInMillis

    @Test fun calculate_groupsCheckInsByLocalDayAndAveragesMoodScores() {
        val entries = listOf(
            MoodEntry("1", at(2026, Calendar.DECEMBER, 2), "😀"),
            MoodEntry("2", at(2026, Calendar.DECEMBER, 2, 18), "🙂"),
            MoodEntry("3", at(2026, Calendar.DECEMBER, 9), "😐"),
            MoodEntry("old", at(2026, Calendar.NOVEMBER, 30), "😢"),
            MoodEntry("future", at(2027, Calendar.JANUARY, 1), "😀")
        )
        val result = MoodMonthlyAnalyticsUtils.calculate(entries, 2026, Calendar.DECEMBER, utc)
        assertEquals(3, result.checkInCount)
        assertEquals(2, result.daysWithCheckIns)
        assertEquals(4f, result.averageScore!!, 0.001f)
        assertEquals(4.5f, result.dailySummaries[2]!!.averageScore, 0.001f)
        assertEquals("😀", result.dailySummaries[2]!!.dominantEmoji)
        assertEquals(1f, result.previousMonthAverage!!, 0.001f)
    }

    @Test fun calculate_emptyMonthHasNoAverageAndStillBuildsCalendar() {
        val result = MoodMonthlyAnalyticsUtils.calculate(emptyList(), 2026, Calendar.FEBRUARY, utc)
        assertEquals(0, result.checkInCount)
        assertNull(result.averageScore)
        assertTrue(result.calendarCells.size == 28 || result.calendarCells.size == 35)
        assertTrue(result.calendarCells.any { it.dayOfMonth == 1 })
        assertTrue(result.calendarCells.any { it.dayOfMonth == 28 })
    }

    @Test fun calculate_calendarCellsAreCompleteWeeksAndContainEveryDay() {
        val result = MoodMonthlyAnalyticsUtils.calculate(emptyList(), 2026, Calendar.MARCH, utc)
        val firstDay = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.MARCH, 1, 0, 0, 0)
        }
        val expectedLeadingCells =
            (firstDay.get(Calendar.DAY_OF_WEEK) - firstDay.firstDayOfWeek + 7) % 7
        val expectedCellCount = ((expectedLeadingCells + 31 + 6) / 7) * 7
        assertEquals(expectedCellCount, result.calendarCells.size)
        assertEquals((1..31).toList(), result.calendarCells.mapNotNull { it.dayOfMonth })
        assertTrue(result.calendarCells.size % 7 == 0)
    }

    @Test fun calculate_handlesLeapYearFebruary() {
        val result = MoodMonthlyAnalyticsUtils.calculate(emptyList(), 2028, Calendar.FEBRUARY, utc)
        assertEquals(29, result.calendarCells.mapNotNull { it.dayOfMonth }.size)
    }

    @Test fun dateKey_isStableAndZeroPadded() {
        assertEquals("2026-02-03", MoodMonthlyAnalyticsUtils.dateKey(2026, Calendar.FEBRUARY, 3, utc))
    }
}
