package com.example.habittracker.data

import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry

/**
 * Application-facing data contract. UI layers depend on this interface rather
 * than on the persistence mechanism, allowing a future Room implementation.
 */
interface HabitTrackerRepository {
    fun getHabits(): MutableList<Habit>
    fun saveHabits(habits: List<Habit>)
    fun getMoods(): MutableList<MoodEntry>
    fun saveMoods(moods: List<MoodEntry>)
    fun getHydrationIntervalMinutes(defaultMinutes: Int = 120): Int
    fun setHydrationIntervalMinutes(minutes: Int)
    fun getThemeMode(): String
    fun setThemeMode(mode: String)
    fun createBackupJson(): String
    fun restoreBackupJson(json: String): Boolean
}

/**
 * Compatibility implementation backed by the existing SharedPreferences keys.
 * No data conversion or destructive migration occurs here.
 */
class PrefsHabitTrackerRepository(
    private val storage: PrefsStorage
) : HabitTrackerRepository {
    override fun getHabits() = storage.getHabits()
    override fun saveHabits(habits: List<Habit>) = storage.saveHabits(habits)
    override fun getMoods() = storage.getMoods()
    override fun saveMoods(moods: List<MoodEntry>) = storage.saveMoods(moods)
    override fun getHydrationIntervalMinutes(defaultMinutes: Int) =
        storage.getHydrationIntervalMinutes(defaultMinutes)
    override fun setHydrationIntervalMinutes(minutes: Int) =
        storage.setHydrationIntervalMinutes(minutes)
    override fun getThemeMode() = storage.getThemeMode()
    override fun setThemeMode(mode: String) = storage.setThemeMode(mode)
    override fun createBackupJson() = storage.createBackupJson()
    override fun restoreBackupJson(json: String) = storage.restoreBackupJson(json)
}
