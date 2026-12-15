package com.example.habittracker.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class HabitDayStatus { COMPLETED, MISSED, FUTURE }

data class HabitCalendarDay(val dayOfMonth: Int, val status: HabitDayStatus)

data class HabitMonthSummary(
    val year: Int,
    val month: Int,
    val daysInMonth: Int,
    val elapsedDays: Int,
    val completedDays: Int,
    val completionPercent: Int,
    val leadingEmptyCells: Int,
    val days: List<HabitCalendarDay>
)

object HabitCalendarUtils {
    fun summarize(
        year: Int,
        month: Int,
        completedDates: Set<String>,
        today: Calendar = Calendar.getInstance(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): HabitMonthSummary {
        require(month in Calendar.JANUARY..Calendar.DECEMBER) { "month must be 0..11" }

        val firstDay = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month, 1)
        }
        val daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstWeekday = (firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val todayDate = Calendar.getInstance(timeZone).apply {
            timeInMillis = today.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentMonth = year == todayDate.get(Calendar.YEAR) &&
            month == todayDate.get(Calendar.MONTH)
        val selectedMonthBeforeToday = firstDay.before(
            Calendar.getInstance(timeZone).apply {
                timeInMillis = todayDate.timeInMillis
                set(Calendar.DAY_OF_MONTH, 1)
            }
        )
        val elapsedDays = when {
            currentMonth -> todayDate.get(Calendar.DAY_OF_MONTH)
            selectedMonthBeforeToday -> daysInMonth
            else -> 0
        }

        val validCompleted = completedDates.mapNotNull { parseDate(it, timeZone) }.toSet()
        val days = (1..daysInMonth).map { day ->
            val date = Calendar.getInstance(timeZone).apply { clear(); set(year, month, day) }
            val status = when {
                date.after(todayDate) -> HabitDayStatus.FUTURE
                date.timeInMillis in validCompleted -> HabitDayStatus.COMPLETED
                else -> HabitDayStatus.MISSED
            }
            HabitCalendarDay(day, status)
        }
        val completedCount = days.count { it.status == HabitDayStatus.COMPLETED }
        val completedElapsed = days.count {
            it.dayOfMonth <= elapsedDays && it.status == HabitDayStatus.COMPLETED
        }
        val percent = if (elapsedDays == 0) 0 else (completedElapsed * 100) / elapsedDays

        return HabitMonthSummary(
            year, month, daysInMonth, elapsedDays, completedCount, percent,
            firstWeekday, days
        )
    }

    private fun parseDate(key: String, timeZone: TimeZone): Long? {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val position = ParsePosition(0)
        val parsed = formatter.parse(key, position) ?: return null
        if (position.index != key.length || formatter.format(parsed) != key) return null
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = parsed.time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }
}
