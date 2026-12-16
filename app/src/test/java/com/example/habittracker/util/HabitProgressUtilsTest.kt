package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitProgressUtilsTest {
    @Test
    fun calculate_emptyList_returnsZeroProgress() {
        assertEquals(HabitProgress(0, 0, 0), HabitProgressUtils.calculate(emptyList(), "2026-12-16"))
    }

    @Test
    fun calculate_partialCompletion_returnsCorrectPercentage() {
        val habits = listOf(
            Habit(id = "1", title = "Read", completedDates = mutableSetOf("2026-12-16")),
            Habit(id = "2", title = "Walk"),
            Habit(id = "3", title = "Water", completedDates = mutableSetOf("2026-12-15"))
        )
        assertEquals(HabitProgress(3, 1, 33), HabitProgressUtils.calculate(habits, "2026-12-16"))
    }

    @Test
    fun calculate_allCompleted_returnsOneHundredPercent() {
        val habits = listOf(
            Habit(id = "1", title = "Read", completedDates = mutableSetOf("2026-12-16")),
            Habit(id = "2", title = "Walk", completedDates = mutableSetOf("2026-12-16"))
        )
        assertEquals(HabitProgress(2, 2, 100), HabitProgressUtils.calculate(habits, "2026-12-16"))
    }
}
