package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HabitScheduleUtilsTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test fun legacyHabitWithoutSchedule_isDueEveryDay() {
        val habit = Habit("1", "Read")
        assertTrue(HabitScheduleUtils.isDueOn(habit, "2026-12-14", utc))
        assertTrue(HabitScheduleUtils.isDueOn(habit, "2026-12-15", utc))
    }

    @Test fun scheduledHabit_isDueOnlyOnSelectedWeekdays() {
        val habit = Habit("1", "Run", scheduledDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY))
        assertTrue(HabitScheduleUtils.isDueOn(habit, "2026-12-14", utc))
        assertFalse(HabitScheduleUtils.isDueOn(habit, "2026-12-15", utc))
        assertTrue(HabitScheduleUtils.isDueOn(habit, "2026-12-16", utc))
    }

    @Test fun progressCountsOnlyHabitsDueToday() {
        val monday = "2026-12-14"
        val habits = listOf(
            Habit("1", "Read", completedDates = mutableSetOf(monday), scheduledDays = setOf(Calendar.MONDAY)),
            Habit("2", "Swim", scheduledDays = setOf(Calendar.WEDNESDAY))
        )
        assertEquals(HabitProgress(1, 1, 100), HabitProgressUtils.calculate(habits, monday))
    }

    @Test fun scheduleLabelUsesMondayFirstOrder() {
        assertEquals("Mon · Wed · Fri", HabitScheduleUtils.labelFor(setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)))
    }
}
