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

    fun encode(habits: List<Habit>, moods: List<MoodEntry>, hydrationIntervalMinutes: Int,
               themeMode: String, exportedAtMillis: Long = System.currentTimeMillis()): String =
        gson.toJson(HabitTrackerBackup(
            CURRENT_SCHEMA_VERSION, exportedAtMillis, habits, moods,
            hydrationIntervalMinutes.coerceIn(PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES, PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES),
            themeMode.takeIf { it in setOf(PrefsStorage.THEME_SYSTEM, PrefsStorage.THEME_LIGHT, PrefsStorage.THEME_DARK) } ?: PrefsStorage.THEME_SYSTEM
        ))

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
            if (habits.any { it.id.isBlank() || it.title.isBlank() || it.completedDates == null }) return null
            if (moods.any { it.id.isBlank() || it.emoji.isBlank() }) return null
            val interval = obj.get("hydrationIntervalMinutes")?.asInt ?: PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES
            val theme = obj.get("themeMode")?.asString?.takeIf {
                it in setOf(PrefsStorage.THEME_SYSTEM, PrefsStorage.THEME_LIGHT, PrefsStorage.THEME_DARK)
            } ?: PrefsStorage.THEME_SYSTEM
            HabitTrackerBackup(
                CURRENT_SCHEMA_VERSION, obj.get("exportedAtMillis")?.asLong ?: 0L, habits, moods,
                interval.coerceIn(PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES, PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES), theme
            )
        } catch (_: Exception) {
            null
        }
    }
}
