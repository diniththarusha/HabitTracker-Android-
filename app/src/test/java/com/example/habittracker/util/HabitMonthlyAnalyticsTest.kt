package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HabitMonthlyAnalyticsTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test fun countsOnlyScheduledDaysThroughToday() {
        val habit = Habit(
            id = "read", title = "Read",
            completedDates = mutableSetOf("2026-12-14", "2026-12-16", "2026-12-20"),
            scheduledDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)
        )
        val summary = HabitMonthlyAnalytics.calculate(listOf(habit), "2026-12-16", utc)
        assertEquals(7, summary.dueCount)
        assertEquals(2, summary.completedCount)
        assertEquals(28, summary.completionPercentage)
        assertEquals("Read", summary.bestHabitTitle)
        assertEquals(28, summary.bestHabitPercentage)
        assertEquals(2, summary.activeDays)
    }

    @Test fun handlesNoHabitsAndInvalidDates() {
        val empty = HabitMonthlyAnalytics.calculate(emptyList(), "2026-12-16", utc)
        assertEquals(0, empty.dueCount)
        assertEquals(0, empty.completionPercentage)
        assertNull(empty.bestHabitTitle)
        val invalid = HabitMonthlyAnalytics.calculate(emptyList(), "not-a-date", utc)
        assertEquals(0, invalid.dueCount)
    }
}
