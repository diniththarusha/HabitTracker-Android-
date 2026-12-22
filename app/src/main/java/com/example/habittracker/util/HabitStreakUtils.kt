package com.example.habittracker.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class HabitStreak(val current: Int, val longest: Int)

object HabitStreakUtils {
    /**
     * Calculates calendar-day streaks. An incomplete current day does not break
     * a streak until the day ends. Retained for callers that need daily streaks.
     */
    fun calculate(
        completedDates: Set<String>,
        todayKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): HabitStreak = calculateInternal(completedDates, todayKey, null, timeZone)

    /**
     * Calculates streaks across scheduled occurrences. Non-scheduled days do not
     * interrupt a run; a missed scheduled day does. An incomplete due-today
     * occurrence is treated as pending until the day ends.
     */
    fun calculateScheduled(
        completedDates: Set<String>,
        todayKey: String,
        scheduledDays: Set<Int>?,
        timeZone: TimeZone = TimeZone.getDefault()
    ): HabitStreak {
        val selectedDays = scheduledDays ?: HabitScheduleUtils.ALL_DAYS
        val validDays = selectedDays.intersect(HabitScheduleUtils.ALL_DAYS)
        if (validDays.isEmpty()) return HabitStreak(0, 0)
        return calculateInternal(completedDates, todayKey, validDays, timeZone)
    }

    private fun calculateInternal(
        completedDates: Set<String>,
        todayKey: String,
        scheduledDays: Set<Int>?,
        timeZone: TimeZone
    ): HabitStreak {
        val formatter = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        fun parse(key: String): Long? {
            val position = ParsePosition(0)
            val date = formatter.parse(key, position) ?: return null
            if (position.index != key.length || formatter.format(date) != key) return null
            return Calendar.getInstance(timeZone).apply {
                timeInMillis = date.time
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        fun key(millis: Long) = formatter.format(millis)
        fun calendar(millis: Long) = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        fun isDue(millis: Long) = scheduledDays == null || calendar(millis).get(Calendar.DAY_OF_WEEK) in scheduledDays
        fun shift(millis: Long, amount: Int) = calendar(millis).apply { add(Calendar.DAY_OF_YEAR, amount) }.timeInMillis
        fun previousDue(millis: Long): Long {
            var cursor = shift(millis, -1)
            while (!isDue(cursor)) cursor = shift(cursor, -1)
            return cursor
        }
        fun nextDue(millis: Long): Long {
            var cursor = shift(millis, 1)
            while (!isDue(cursor)) cursor = shift(cursor, 1)
            return cursor
        }

        val today = parse(todayKey) ?: return HabitStreak(0, 0)
        val valid = completedDates.mapNotNull(::parse).filter(::isDue).toSet()
        if (valid.isEmpty()) return HabitStreak(0, 0)

        val currentStart = when {
            isDue(today) && today in valid -> today
            isDue(today) -> previousDue(today)
            else -> previousDue(today)
        }
        var current = 0
        var cursor: Long? = currentStart
        while (cursor != null && cursor in valid) {
            current++
            cursor = previousDue(cursor)
        }

        var longest = 0
        var run = 0
        var previous: Long? = null
        valid.sorted().forEach { date ->
            run = if (previous != null && nextDue(previous) == date) run + 1 else 1
            longest = maxOf(longest, run)
            previous = date
        }
        return HabitStreak(current, longest)
    }

    private const val DATE_PATTERN = "yyyy-MM-dd"
}
