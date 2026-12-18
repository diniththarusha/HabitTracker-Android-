package com.example.habittracker.util

import com.example.habittracker.data.model.Habit

data class HabitProgress(
    val totalHabits: Int,
    val completedHabits: Int,
    val percentage: Int
)

object HabitProgressUtils {
    fun calculate(habits: List<Habit>, todayKey: String): HabitProgress {
        val dueHabits = habits.filter { HabitScheduleUtils.isDueOn(it, todayKey) }
        val total = dueHabits.size
        val completed = dueHabits.count { it.completedDates.contains(todayKey) }
        val percentage = if (total == 0) 0 else (completed * 100) / total
        return HabitProgress(
            totalHabits = total,
            completedHabits = completed,
            percentage = percentage
        )
    }
}
