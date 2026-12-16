package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import java.util.TimeZone

data class MoodInsights(
    val checkInCount: Int,
    val averageScore: Float?,
    val mostFrequentEmoji: String?
)

object MoodInsightsUtils {
    fun calculate(
        moods: List<MoodEntry>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): MoodInsights {
        val recent = MoodSummaryUtils.recentEntries(moods, nowMillis, timeZone)
        if (recent.isEmpty()) return MoodInsights(0, null, null)

        val average = recent.map { score(it.emoji) }.average().toFloat()
        val frequent = recent.groupingBy { it.emoji }.eachCount().maxByOrNull { it.value }?.key
        return MoodInsights(recent.size, average, frequent)
    }

    private fun score(emoji: String): Int = when (emoji) {
        "😀" -> 5
        "🙂" -> 4
        "😐" -> 3
        "🙁" -> 2
        "😢" -> 1
        else -> 3
    }
}
