package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import java.util.Calendar
import java.util.TimeZone

object MoodChartUtils {

    /**
     * Returns seven daily mood scores, from six days ago through today.
     * Entries outside that local-calendar-day range are ignored.
     */
    fun buildDailyScores(
        moods: List<MoodEntry>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Float> {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }

        val scoresByDay = linkedMapOf<Long, Float>()

        repeat(7) {
            scoresByDay[calendar.timeInMillis] = 0f
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        moods.forEach { mood ->
            val moodCalendar = Calendar.getInstance(timeZone).apply {
                timeInMillis = mood.timestampMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val dayKey = moodCalendar.timeInMillis
            if (scoresByDay.containsKey(dayKey)) {
                scoresByDay[dayKey] =
                    (scoresByDay[dayKey] ?: 0f) + emojiScore(mood.emoji)
            }
        }

        return scoresByDay.values.toList()
    }

    private fun emojiScore(emoji: String): Float {
        return when (emoji) {
            "😀" -> 5f
            "🙂" -> 4f
            "😐" -> 3f
            "🙁" -> 2f
            "😢" -> 1f
            else -> 3f
        }
    }
}
