package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class MoodDaySummary(
    val dayOfMonth: Int,
    val checkInCount: Int,
    val averageScore: Float,
    val dominantEmoji: String
)

data class MoodCalendarCell(
    val dayOfMonth: Int?,
    val checkInCount: Int = 0,
    val averageScore: Float? = null
)

data class MoodMonthAnalytics(
    val year: Int,
    val month: Int,
    val checkInCount: Int,
    val daysWithCheckIns: Int,
    val averageScore: Float?,
    val mostFrequentEmoji: String?,
    val previousMonthAverage: Float?,
    val dailySummaries: Map<Int, MoodDaySummary>,
    val calendarCells: List<MoodCalendarCell>
)

object MoodMonthlyAnalyticsUtils {
    fun calculate(
        moods: List<MoodEntry>,
        year: Int,
        month: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): MoodMonthAnalytics {
        require(month in Calendar.JANUARY..Calendar.DECEMBER) { "Month must be a Calendar month value" }
        val start = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month, 1, 0, 0, 0)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val previousStart = (start.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val monthEntries = moods.filter { it.timestampMillis >= start.timeInMillis && it.timestampMillis < end.timeInMillis }
        val previousEntries = moods.filter {
            it.timestampMillis >= previousStart.timeInMillis && it.timestampMillis < start.timeInMillis
        }
        val grouped = monthEntries.groupBy { entry ->
            Calendar.getInstance(timeZone).apply { timeInMillis = entry.timestampMillis }
                .get(Calendar.DAY_OF_MONTH)
        }
        val daily = grouped.mapValues { (day, entries) ->
            MoodDaySummary(
                dayOfMonth = day,
                checkInCount = entries.size,
                averageScore = entries.map { score(it.emoji) }.average().toFloat(),
                dominantEmoji = entries.groupingBy { it.emoji }.eachCount()
                    .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .first().key
            )
        }
        val firstDayOffset = ((start.get(Calendar.DAY_OF_WEEK) - start.firstDayOfWeek) + 7) % 7
        val daysInMonth = start.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<MoodCalendarCell>()
        repeat(firstDayOffset) { cells += MoodCalendarCell(null) }
        for (day in 1..daysInMonth) {
            val summary = daily[day]
            cells += MoodCalendarCell(day, summary?.checkInCount ?: 0, summary?.averageScore)
        }
        while (cells.size % 7 != 0) cells += MoodCalendarCell(null)

        return MoodMonthAnalytics(
            year = year,
            month = month,
            checkInCount = monthEntries.size,
            daysWithCheckIns = daily.size,
            averageScore = monthEntries.takeIf { it.isNotEmpty() }
                ?.map { score(it.emoji) }?.average()?.toFloat(),
            mostFrequentEmoji = monthEntries.groupingBy { it.emoji }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .firstOrNull()?.key,
            previousMonthAverage = previousEntries.takeIf { it.isNotEmpty() }
                ?.map { score(it.emoji) }?.average()?.toFloat(),
            dailySummaries = daily,
            calendarCells = cells
        )
    }

    fun score(emoji: String): Int = when (emoji) {
        "😀" -> 5
        "🙂" -> 4
        "😐" -> 3
        "🙁" -> 2
        "😢" -> 1
        else -> 3
    }

    fun dateKey(year: Int, month: Int, day: Int, timeZone: TimeZone = TimeZone.getDefault()): String {
        val calendar = Calendar.getInstance(timeZone).apply { clear(); set(year, month, day, 12, 0, 0) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { this.timeZone = timeZone }
            .format(calendar.time)
    }
}
