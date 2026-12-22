package com.example.habittracker.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class HabitDayStatus { COMPLETED, MISSED, NOT_SCHEDULED, FUTURE }

data class HabitCalendarDay(val dayOfMonth: Int, val status: HabitDayStatus)

data class HabitMonthSummary(
    val year: Int,
    val month: Int,
    val daysInMonth: Int,
    val elapsedDays: Int,
    val completedDays: Int,
    val completionPercent: Int,
    val leadingEmptyCells: Int,
    val days: List<HabitCalendarDay>,
    val dueDays: Int = elapsedDays,
    val completedDueDays: Int = completedDays
)

object HabitCalendarUtils {
    fun summarize(
        year: Int,
        month: Int,
        completedDates: Set<String>,
        today: Calendar = Calendar.getInstance(),
        timeZone: TimeZone = TimeZone.getDefault(),
        scheduledDays: Set<Int>? = null
    ): HabitMonthSummary {
        require(month in Calendar.JANUARY..Calendar.DECEMBER) { "month must be 0..11" }

        val firstDay = Calendar.getInstance(timeZone).apply { clear(); set(year, month, 1) }
        val daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstWeekday = (firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val todayDate = Calendar.getInstance(timeZone).apply {
            timeInMillis = today.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val currentMonth = year == todayDate.get(Calendar.YEAR) && month == todayDate.get(Calendar.MONTH)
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
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }.format(date.time)
            val due = scheduledDays == null || date.get(Calendar.DAY_OF_WEEK) in scheduledDays
            val status = when {
                date.after(todayDate) -> HabitDayStatus.FUTURE
                date.timeInMillis in validCompleted -> HabitDayStatus.COMPLETED
                !due -> HabitDayStatus.NOT_SCHEDULED
                else -> HabitDayStatus.MISSED
            }
            HabitCalendarDay(day, status)
        }
        val completedCount = days.count { it.status == HabitDayStatus.COMPLETED }
        val dueDays = days.count { it.dayOfMonth <= elapsedDays &&
            (scheduledDays == null || dayOfWeek(year, month, it.dayOfMonth, timeZone) in scheduledDays) }
        val completedDue = days.count { it.dayOfMonth <= elapsedDays &&
            it.status == HabitDayStatus.COMPLETED &&
            (scheduledDays == null || dayOfWeek(year, month, it.dayOfMonth, timeZone) in scheduledDays) }
        val percent = if (dueDays == 0) 0 else completedDue * 100 / dueDays

        return HabitMonthSummary(
            year, month, daysInMonth, elapsedDays, completedCount, percent,
            firstWeekday, days, dueDays, completedDue
        )
    }

    private fun dayOfWeek(year: Int, month: Int, day: Int, timeZone: TimeZone): Int =
        Calendar.getInstance(timeZone).apply { clear(); set(year, month, day) }.get(Calendar.DAY_OF_WEEK)

    private fun parseDate(key: String, timeZone: TimeZone): Long? {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val position = ParsePosition(0)
        val parsed = formatter.parse(key, position) ?: return null
        if (position.index != key.length || formatter.format(parsed) != key) return null
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = parsed.time
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
