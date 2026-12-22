package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HabitAchievementUtilsTest {
    @Test fun emptyProfileHasNoUnlockedAchievements() {
        val achievements = HabitAchievementUtils.calculate(emptyList(), "2026-12-18")
        assertEquals(6, achievements.size)
        assertTrue(achievements.none { it.unlocked })
    }

    @Test fun firstHabitAndFirstCompletionUnlockCorrectMilestones() {
        val habit = Habit("a", "Read", completedDates = mutableSetOf("2026-12-18"))
        val achievements = HabitAchievementUtils.calculate(listOf(habit), "2026-12-18")
        assertTrue(achievements.first { it.id == "first_habit" }.unlocked)
        assertTrue(achievements.first { it.id == "first_completion" }.unlocked)
        assertFalse(achievements.first { it.id == "week_streak" }.unlocked)
    }

    @Test fun longestStreakUnlocksWeekMilestone() {
        val habit = Habit("a", "Read", completedDates = mutableSetOf(
            "2026-12-12", "2026-12-13", "2026-12-14", "2026-12-15",
            "2026-12-16", "2026-12-17", "2026-12-18"
        ))
        val achievement = HabitAchievementUtils.calculate(listOf(habit), "2026-12-18")
            .first { it.id == "week_streak" }
        assertTrue(achievement.unlocked)
        assertEquals(7, achievement.progress)
    }

    @Test fun weeklyAchievementUsesScheduledDaysOnly() {
        val habit = Habit("a", "Walk",
            completedDates = mutableSetOf("2026-12-14", "2026-12-16"),
            scheduledDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY))
        val achievement = HabitAchievementUtils.calculate(listOf(habit), "2026-12-18")
            .first { it.id == "weekly_consistency" }
        assertEquals(80, achievement.progress)
        assertTrue(achievement.unlocked)
    }

    @Test fun completionMilestoneCountsSavedCompletionDatesAcrossHabits() {
        val habit = Habit("a", "Read", completedDates = (1..100).map { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(1767225600000L + (it - 1) * 86400000L)) }.toMutableSet())
        val result = HabitAchievementUtils.calculate(listOf(habit), "2026-12-18")
        assertTrue(result.first { it.id == "century" }.unlocked)
        assertEquals(100, result.first { it.id == "century" }.progress)
    }
}
