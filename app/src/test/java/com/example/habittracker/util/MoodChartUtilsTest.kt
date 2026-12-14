package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MoodChartUtilsTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun timestamp(
        daysFromToday: Int,
        hour: Int = 12
    ): Long {
        return Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 14, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, daysFromToday)
        }.timeInMillis
    }

    private fun mood(
        daysFromToday: Int,
        emoji: String
    ) = MoodEntry(
        id = "test-$daysFromToday-$emoji",
        timestampMillis = timestamp(daysFromToday),
        emoji = emoji,
        note = ""
    )

    @Test
    fun buildDailyScores_returnsSevenDays() {
        val scores = MoodChartUtils.buildDailyScores(
            moods = emptyList(),
            nowMillis = timestamp(0),
            timeZone = utc
        )

        assertEquals(7, scores.size)
        assertEquals(List(7) { 0f }, scores)
    }

    @Test
    fun buildDailyScores_excludesEntriesOutsideSevenDayRange() {
        val moods = listOf(
            mood(-7, "😀"),
            mood(1, "😀")
        )

        val scores = MoodChartUtils.buildDailyScores(
            moods = moods,
            nowMillis = timestamp(0),
            timeZone = utc
        )

        assertEquals(List(7) { 0f }, scores)
    }

    @Test
    fun buildDailyScores_sumsMultipleEntriesOnSameDay() {
        val moods = listOf(
            mood(0, "😀"),
            mood(0, "🙂"),
            mood(0, "😐")
        )

        val scores = MoodChartUtils.buildDailyScores(
            moods = moods,
            nowMillis = timestamp(0),
            timeZone = utc
        )

        assertEquals(12f, scores[6], 0.001f)
    }

    @Test
    fun buildDailyScores_includesFirstDayOfSevenDayRange() {
        val scores = MoodChartUtils.buildDailyScores(
            moods = listOf(mood(-6, "😀")),
            nowMillis = timestamp(0),
            timeZone = utc
        )

        assertEquals(5f, scores[0], 0.001f)
    }
}
