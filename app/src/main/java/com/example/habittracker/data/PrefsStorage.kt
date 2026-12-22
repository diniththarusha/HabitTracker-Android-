package com.example.habittracker.data

import android.content.Context
import android.content.SharedPreferences
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PrefsStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getHabits(): MutableList<Habit> {
        val json = prefs.getString(KEY_HABITS, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<Habit>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveHabits(habits: List<Habit>) {
        val json = gson.toJson(habits)
        prefs.edit().putString(KEY_HABITS, json).apply()
    }

    fun getMoods(): MutableList<MoodEntry> {
        val json = prefs.getString(KEY_MOODS, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<MoodEntry>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveMoods(moods: List<MoodEntry>) {
        val json = gson.toJson(moods)
        prefs.edit().putString(KEY_MOODS, json).apply()
    }

    fun getHydrationIntervalMinutes(defaultMinutes: Int = 120): Int {
        return prefs.getInt(KEY_HYDRATION_MINUTES, defaultMinutes).coerceIn(
            MIN_HYDRATION_INTERVAL_MINUTES,
            MAX_HYDRATION_INTERVAL_MINUTES
        )
    }

    fun setHydrationIntervalMinutes(minutes: Int) {
        prefs.edit().putInt(
            KEY_HYDRATION_MINUTES,
            minutes.coerceIn(MIN_HYDRATION_INTERVAL_MINUTES, MAX_HYDRATION_INTERVAL_MINUTES)
        ).apply()
    }

    fun getThemeMode(): String = prefs.getString(KEY_THEME_MODE, THEME_SYSTEM) ?: THEME_SYSTEM

    fun setThemeMode(mode: String) {
        val safeMode = if (mode in setOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK)) mode else THEME_SYSTEM
        prefs.edit().putString(KEY_THEME_MODE, safeMode).apply()
    }

    fun createBackupJson(): String = BackupCodec.encode(
        getHabits(), getMoods(), getHydrationIntervalMinutes(), getThemeMode()
    )

    /** Invalid files are rejected before any preference is changed. */
    fun restoreBackupJson(json: String): Boolean {
        val backup = BackupCodec.decode(json) ?: return false
        return prefs.edit()
            .putString(KEY_HABITS, gson.toJson(backup.habits))
            .putString(KEY_MOODS, gson.toJson(backup.moods))
            .putInt(KEY_HYDRATION_MINUTES, backup.hydrationIntervalMinutes)
            .putString(KEY_THEME_MODE, backup.themeMode)
            .commit()
    }

    companion object {
        private const val KEY_HABITS = "habits_json"
        private const val KEY_MOODS = "moods_json"
        private const val KEY_HYDRATION_MINUTES = "hydration_interval_minutes"
        private const val KEY_THEME_MODE = "theme_mode"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val MIN_HYDRATION_INTERVAL_MINUTES = 15
        const val MAX_HYDRATION_INTERVAL_MINUTES = 480
    }
}
