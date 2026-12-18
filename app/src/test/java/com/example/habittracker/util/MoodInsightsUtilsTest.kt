package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MoodInsightsUtilsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now = Calendar.getInstance(utc).apply {
        set(2026, Calendar.DECEMBER, 16, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun calculate_emptyWeek_returnsNoAverageOrFavourite() {
        val result = MoodInsightsUtils.calculate(emptyList(), now, utc)
        assertEquals(0, result.checkInCount)
        assertNull(result.averageScore)
        assertNull(result.mostFrequentEmoji)
    }

    @Test
    fun calculate_recentEntries_returnsAverageAndMostFrequentMood() {
        val moods = listOf(
            MoodEntry("1", now - 1000, "😀"),
            MoodEntry("2", now - 2000, "🙂"),
            MoodEntry("3", now - 3000, "😀"),
            MoodEntry("old", now - 8L * 24 * 60 * 60 * 1000, "😢")
        )
        val result = MoodInsightsUtils.calculate(moods, now, utc)
        assertEquals(3, result.checkInCount)
        assertEquals(4.67f, result.averageScore!!, 0.01f)
        assertEquals("😀", result.mostFrequentEmoji)
    }

    @Test
    fun calculate_unknownEmojiUsesNeutralScore() {
        val result = MoodInsightsUtils.calculate(
            listOf(MoodEntry("1", now, "🤔")),
            now,
            utc
        )
        assertEquals(3f, result.averageScore!!, 0.001f)
    }
}
