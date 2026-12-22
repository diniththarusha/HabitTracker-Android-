package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class HabitMonthlySummary(
    val completedCount: Int,
    val dueCount: Int,
    val completionPercentage: Int,
    val activeDays: Int,
    val bestHabitTitle: String?,
    val bestHabitPercentage: Int
)

object HabitMonthlyAnalytics {
    /** Summarizes the current calendar month from its first day through today. */
    fun calculate(
        habits: List<Habit>,
        todayKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): HabitMonthlySummary {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val today = try { formatter.parse(todayKey) } catch (_: ParseException) { null }
            ?.takeIf { formatter.format(it) == todayKey }
            ?: return HabitMonthlySummary(0, 0, 0, 0, null, 0)

        val calendar = Calendar.getInstance(timeZone).apply {
            time = today
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val perHabitDue = IntArray(habits.size)
        val perHabitDone = IntArray(habits.size)
        var dueTotal = 0
        var completedTotal = 0
        val activeDates = mutableSetOf<String>()

        while (calendar.time <= today) {
            val key = formatter.format(calendar.time)
            habits.forEachIndexed { index, habit ->
                if (HabitScheduleUtils.isDueOn(habit, key, timeZone)) {
                    dueTotal++
                    perHabitDue[index]++
                    if (key in habit.completedDates) {
                        completedTotal++
                        perHabitDone[index]++
                        activeDates.add(key)
                    }
                }
            }
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val bestIndex = habits.indices
            .filter { perHabitDue[it] > 0 }
            .maxByOrNull { perHabitDone[it] * 100 / perHabitDue[it] }
        val bestPercentage = bestIndex?.let { perHabitDone[it] * 100 / perHabitDue[it] } ?: 0
        return HabitMonthlySummary(
            completedCount = completedTotal,
            dueCount = dueTotal,
            completionPercentage = if (dueTotal == 0) 0 else completedTotal * 100 / dueTotal,
            activeDays = activeDates.size,
            bestHabitTitle = bestIndex?.let { habits[it].title },
            bestHabitPercentage = bestPercentage
        )
    }
}
