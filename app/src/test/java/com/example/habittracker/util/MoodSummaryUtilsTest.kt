package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MoodSummaryUtilsTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun timestamp(day: Int, hour: Int = 12): Long =
        Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun mood(id: String, day: Int, hour: Int = 12) = MoodEntry(
        id = id,
        timestampMillis = timestamp(day, hour),
        emoji = "🙂"
    )

    @Test
    fun recentEntries_includesCurrentAndPreviousSixCalendarDays() {
        val moods = listOf(
            mood("too-old", 8),
            mood("first-day", 9),
            mood("yesterday", 14),
            mood("today", 15)
        )

        val result = MoodSummaryUtils.recentEntries(
            moods = moods,
            nowMillis = timestamp(15),
            timeZone = utc
        )

        assertEquals(listOf("today", "yesterday", "first-day"), result.map { it.id })
    }

    @Test
    fun recentEntries_excludesFutureTimestamps() {
        val result = MoodSummaryUtils.recentEntries(
            moods = listOf(mood("today", 15), mood("future", 16)),
            nowMillis = timestamp(15, 13),
            timeZone = utc
        )

        assertEquals(listOf("today"), result.map { it.id })
    }

    @Test
    fun recentEntries_sortsNewestFirst() {
        val result = MoodSummaryUtils.recentEntries(
            moods = listOf(mood("morning", 15, 8), mood("evening", 15, 18)),
            nowMillis = timestamp(15, 20),
            timeZone = utc
        )

        assertEquals(listOf("evening", "morning"), result.map { it.id })
    }

    @Test
    fun recentEntries_usesLocalCalendarDaysAcrossDaylightSaving() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        val now = Calendar.getInstance(newYork).apply {
            set(2026, Calendar.MARCH, 9, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val start = Calendar.getInstance(newYork).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val result = MoodSummaryUtils.recentEntries(
            moods = listOf(
                MoodEntry("boundary", start, "🙂"),
                MoodEntry("outside", start - 1, "🙂")
            ),
            nowMillis = now,
            timeZone = newYork
        )

        assertEquals(listOf("boundary"), result.map { it.id })
    }
}
