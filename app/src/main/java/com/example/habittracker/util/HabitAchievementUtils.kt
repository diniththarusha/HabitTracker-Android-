package com.example.habittracker.util

import com.example.habittracker.data.model.Habit

data class HabitAchievement(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val progress: Int,
    val target: Int,
    val unlocked: Boolean
)

object HabitAchievementUtils {
    fun calculate(habits: List<Habit>, todayKey: String): List<HabitAchievement> {
        val completionCount = habits.sumOf { it.completedDates.size }
        val longestStreak = habits.maxOfOrNull {
            HabitStreakUtils.calculate(it.completedDates, todayKey).longest
        } ?: 0
        val weekly = HabitWeeklyAnalytics.calculate(habits, todayKey)

        fun achievement(id: String, title: String, description: String, icon: String, value: Int, target: Int) =
            HabitAchievement(id, title, description, icon, value.coerceAtMost(target), target, value >= target)

        return listOf(
            achievement("first_habit", "Getting started", "Create your first habit", "🌱", habits.size, 1),
            achievement("first_completion", "First step", "Complete a habit once", "✨", completionCount, 1),
            achievement("week_streak", "Week warrior", "Reach a 7-day personal streak", "🔥", longestStreak, 7),
            achievement("month_streak", "Consistency champion", "Reach a 30-day personal streak", "🏆", longestStreak, 30),
            achievement("century", "Century club", "Record 100 habit completions", "💯", completionCount, 100),
            achievement("weekly_consistency", "On a roll", "Reach 80% weekly consistency", "📈", weekly.consistencyPercentage, 80)
        )
    }
}
