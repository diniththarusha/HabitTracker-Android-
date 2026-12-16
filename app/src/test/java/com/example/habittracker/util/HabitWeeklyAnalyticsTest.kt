package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HabitWeeklyAnalyticsTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test fun calculatesTrailingSevenDaysAndIgnoresUnscheduledDays() {
        val habit = Habit("1", "Read", completedDates = mutableSetOf("2026-12-14", "2026-12-16"), scheduledDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY))
        val result = HabitWeeklyAnalytics.calculate(listOf(habit), "2026-12-18", utc)
        assertEquals(7, result.days.size)
        assertEquals(3, result.dueDays)
        assertEquals(2, result.completedDays)
        assertEquals(66, result.consistencyPercentage)
        assertEquals(2, result.totalCompletions)
    }

    @Test fun noHabitsProducesZeroConsistencyWithoutCrashing() {
        val result = HabitWeeklyAnalytics.calculate(emptyList(), "2026-12-18", utc)
        assertEquals(7, result.days.size)
        assertEquals(0, result.dueDays)
        assertEquals(0, result.consistencyPercentage)
        assertTrue(result.days.all { it.dueCount == 0 })
    }

    @Test fun invalidDateProducesEmptySummary() {
        assertTrue(HabitWeeklyAnalytics.calculate(emptyList(), "not-a-date", utc).days.isEmpty())
    }
}
