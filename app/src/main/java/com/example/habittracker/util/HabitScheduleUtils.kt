package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object HabitScheduleUtils {
    val ALL_DAYS: Set<Int> = (Calendar.SUNDAY..Calendar.SATURDAY).toSet()

    fun isDueOn(habit: Habit, dateKey: String, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val days = habit.scheduledDays ?: ALL_DAYS
        if (days.isEmpty()) return false
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val date = formatter.parse(dateKey) ?: return false
        val day = Calendar.getInstance(timeZone).apply { time = date }.get(Calendar.DAY_OF_WEEK)
        return day in days
    }

    fun labelFor(days: Set<Int>?): String {
        val selected = days ?: ALL_DAYS
        if (selected == ALL_DAYS) return "Every day"
        val names = mapOf(
            Calendar.MONDAY to "Mon", Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed", Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri", Calendar.SATURDAY to "Sat",
            Calendar.SUNDAY to "Sun"
        )
        return listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
            .filter { it in selected }.joinToString(" · ") { names.getValue(it) }
    }
}
