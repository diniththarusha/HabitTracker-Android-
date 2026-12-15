package com.example.habittracker.util

import com.example.habittracker.data.model.MoodEntry
import java.util.Calendar
import java.util.TimeZone

object MoodSummaryUtils {

    /**
     * Returns mood entries recorded during the current local day and previous
     * six calendar days, newest first. Future timestamps are excluded.
     */
    fun recentEntries(
        moods: List<MoodEntry>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<MoodEntry> {
        val startOfRange = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }.timeInMillis

        return moods
            .filter { it.timestampMillis in startOfRange..nowMillis }
            .sortedByDescending { it.timestampMillis }
    }
}
