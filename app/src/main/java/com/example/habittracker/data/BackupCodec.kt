package com.example.habittracker.data

import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken

data class HabitTrackerBackup(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val habits: List<Habit>,
    val moods: List<MoodEntry>,
    val hydrationIntervalMinutes: Int,
    val themeMode: String
)

object BackupCodec {
    const val CURRENT_SCHEMA_VERSION = 1
    private val gson = Gson()
    private val validThemeModes = setOf(
        PrefsStorage.THEME_SYSTEM,
        PrefsStorage.THEME_LIGHT,
        PrefsStorage.THEME_DARK
    )
    private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun encode(
        habits: List<Habit>,
        moods: List<MoodEntry>,
        hydrationIntervalMinutes: Int,
        themeMode: String,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String = gson.toJson(
        HabitTrackerBackup(
            CURRENT_SCHEMA_VERSION,
            exportedAtMillis.coerceAtLeast(0L),
            habits,
            moods,
            hydrationIntervalMinutes.coerceIn(
                PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
            ),
            themeMode.takeIf { it in validThemeModes } ?: PrefsStorage.THEME_SYSTEM
        )
    )

    /**
     * Decodes and validates the complete payload before callers mutate persisted data.
     * Unknown schema versions and structurally unsafe records are rejected.
     */
    fun decode(json: String): HabitTrackerBackup? {
        return try {
            val root = JsonParser.parseString(json)
            if (!root.isJsonObject) return null

            val obj = root.asJsonObject
            if (obj.get("schemaVersion")?.asInt != CURRENT_SCHEMA_VERSION) return null
            if (obj.get("habits")?.isJsonArray != true || obj.get("moods")?.isJsonArray != true) return null

            val habitsType = object : TypeToken<List<Habit>>() {}.type
            val moodsType = object : TypeToken<List<MoodEntry>>() {}.type
            val habits: List<Habit> = gson.fromJson(obj.get("habits"), habitsType) ?: return null
            val moods: List<MoodEntry> = gson.fromJson(obj.get("moods"), moodsType) ?: return null

            if (!areHabitsValid(habits) || !areMoodsValid(moods)) return null

            val exportedAt = obj.get("exportedAtMillis")?.asLong ?: 0L
            if (exportedAt < 0L) return null

            val interval = obj.get("hydrationIntervalMinutes")?.asInt
                ?: PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES
            val theme = obj.get("themeMode")?.asString
                ?.takeIf { it in validThemeModes }
                ?: PrefsStorage.THEME_SYSTEM

            HabitTrackerBackup(
                CURRENT_SCHEMA_VERSION,
                exportedAt,
                habits,
                moods,
                interval.coerceIn(
                    PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                    PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
                ),
                theme
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun areHabitsValid(habits: List<Habit>): Boolean {
        val ids = mutableSetOf<String>()
        return habits.all { habit ->
            val dates = habit.completedDates
            val notes = habit.completionNotes.orEmpty()
            val days = habit.scheduledDays
            habit.id.isNotBlank() &&
                ids.add(habit.id) &&
                habit.title.isNotBlank() &&
                habit.targetPerDay > 0 &&
                dates != null &&
                dates.all(::isDateKey) &&
                notes.keys.all(::isDateKey) &&
                (days == null || days.all { it in 1..7 })
        }
    }

    private fun areMoodsValid(moods: List<MoodEntry>): Boolean {
        val ids = mutableSetOf<String>()
        return moods.all { mood ->
            mood.id.isNotBlank() &&
                ids.add(mood.id) &&
                mood.timestampMillis >= 0L &&
                mood.emoji.isNotBlank()
        }
    }

    private fun isDateKey(value: String): Boolean = datePattern.matches(value)
}
