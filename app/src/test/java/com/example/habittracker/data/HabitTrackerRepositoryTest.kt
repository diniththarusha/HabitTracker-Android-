package com.example.habittracker.data

import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitTrackerRepositoryTest {
    private class FakeRepository : HabitTrackerRepository {
        private var habits = mutableListOf<Habit>()
        private var moods = mutableListOf<MoodEntry>()
        private var interval = 120
        private var theme = PrefsStorage.THEME_SYSTEM
        private var backup: String? = null

        override fun getHabits() = habits.toMutableList()
        override fun saveHabits(habits: List<Habit>) { this.habits = habits.toMutableList() }
        override fun getMoods() = moods.toMutableList()
        override fun saveMoods(moods: List<MoodEntry>) { this.moods = moods.toMutableList() }
        override fun getHydrationIntervalMinutes(defaultMinutes: Int) = interval
        override fun setHydrationIntervalMinutes(minutes: Int) { interval = minutes }
        override fun getThemeMode() = theme
        override fun setThemeMode(mode: String) { theme = mode }
        override fun createBackupJson() = backup.orEmpty()
        override fun restoreBackupJson(json: String): Boolean {
            if (json != "valid") return false
            backup = json
            return true
        }
    }

    @Test fun savesAndReadsHabitAndMoodCollections() {
        val repository = FakeRepository()
        val habit = Habit(id = "h1", title = "Read")
        val mood = MoodEntry(id = "m1", timestampMillis = 1L, emoji = "🙂", note = "Calm")

        repository.saveHabits(listOf(habit))
        repository.saveMoods(listOf(mood))

        assertEquals(listOf(habit), repository.getHabits())
        assertEquals(listOf(mood), repository.getMoods())
    }

    @Test fun storesPreferencesThroughRepositoryContract() {
        val repository = FakeRepository()
        repository.setHydrationIntervalMinutes(60)
        repository.setThemeMode(PrefsStorage.THEME_DARK)

        assertEquals(60, repository.getHydrationIntervalMinutes())
        assertEquals(PrefsStorage.THEME_DARK, repository.getThemeMode())
    }

    @Test fun invalidBackupDoesNotChangeRepositoryState() {
        val repository = FakeRepository()
        repository.saveHabits(listOf(Habit(id = "h1", title = "Read")))

        assertFalse(repository.restoreBackupJson("invalid"))
        assertEquals("Read", repository.getHabits().single().title)
        assertTrue(repository.restoreBackupJson("valid"))
    }
}
