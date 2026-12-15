package com.example.habittracker.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class HabitStreak(
    val current: Int,
    val longest: Int
)

object HabitStreakUtils {

    /**
     * Calculates consecutive-day streaks from yyyy-MM-dd local date keys.
     * An incomplete current day does not break a streak until the day ends.
     */
    fun calculate(
        completedDates: Set<String>,
        todayKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): HabitStreak {
        val formatter = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }

        fun parseDate(key: String): Long? {
            val position = ParsePosition(0)
            val date = formatter.parse(key, position) ?: return null
            if (position.index != key.length) return null
            // Require canonical yyyy-MM-dd input, not alternate representations.
            if (formatter.format(date) != key) return null
            return date.time
        }

        fun dateKey(millis: Long): String = formatter.format(millis)

        fun addDays(millis: Long, amount: Int): Long {
            return Calendar.getInstance(timeZone).apply {
                timeInMillis = millis
                add(Calendar.DAY_OF_YEAR, amount)
            }.timeInMillis
        }

        val todayMillis = parseDate(todayKey) ?: return HabitStreak(0, 0)
        val validDates = completedDates.mapNotNull(::parseDate).toSet()
        if (validDates.isEmpty()) return HabitStreak(0, 0)

        val currentStart = when {
            todayMillis in validDates -> todayMillis
            addDays(todayMillis, -1) in validDates -> addDays(todayMillis, -1)
            else -> null
        }

        var current = 0
        if (currentStart != null) {
            var cursor = currentStart
            while (cursor in validDates) {
                current++
                cursor = addDays(cursor, -1)
            }
        }

        val sortedDates = validDates.sorted()
        var longest = 0
        var run = 0
        var previousMillis: Long? = null

        for (millis in sortedDates) {
            val previous = previousMillis
            run = if (previous != null && dateKey(addDays(previous, 1)) == dateKey(millis)) {
                run + 1
            } else {
                1
            }
            if (run > longest) longest = run
            previousMillis = millis
        }

        return HabitStreak(current = current, longest = longest)
    }

    private const val DATE_PATTERN = "yyyy-MM-dd"
}
