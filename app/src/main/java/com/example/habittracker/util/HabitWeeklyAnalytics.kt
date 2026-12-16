package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.text.ParseException

data class HabitDaySummary(val dateKey: String, val dayLabel: String, val dueCount: Int, val completedCount: Int, val percentage: Int)
data class WeeklyHabitSummary(val days: List<HabitDaySummary>, val dueDays: Int, val completedDays: Int, val consistencyPercentage: Int, val totalCompletions: Int)

object HabitWeeklyAnalytics {
    fun calculate(habits: List<Habit>, todayKey: String, timeZone: TimeZone = TimeZone.getDefault()): WeeklyHabitSummary {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val today = try { formatter.parse(todayKey) } catch (_: ParseException) { null }
            ?.takeIf { formatter.format(it) == todayKey }
            ?: return WeeklyHabitSummary(emptyList(), 0, 0, 0, 0)
        val calendar = Calendar.getInstance(timeZone)
        val dayFormatter = SimpleDateFormat("EEE", Locale.getDefault()).apply { this.timeZone = timeZone }
        val days = (6 downTo 0).map { offset ->
            calendar.time = today
            calendar.add(Calendar.DAY_OF_YEAR, -offset)
            val date = calendar.time
            val key = formatter.format(date)
            val due = habits.filter { HabitScheduleUtils.isDueOn(it, key, timeZone) }
            val completed = due.count { key in it.completedDates }
            HabitDaySummary(key, dayFormatter.format(date), due.size, completed, if (due.isEmpty()) 0 else completed * 100 / due.size)
        }
        val activeDays = days.filter { it.dueCount > 0 }
        val totalDue = activeDays.sumOf { it.dueCount }
        val totalCompleted = activeDays.sumOf { it.completedCount }
        return WeeklyHabitSummary(days, totalDue, totalCompleted, if (totalDue == 0) 0 else totalCompleted * 100 / totalDue, totalCompleted)
    }
}
