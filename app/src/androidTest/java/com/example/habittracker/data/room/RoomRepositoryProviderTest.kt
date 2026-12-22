package com.example.habittracker.data.room

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomRepositoryProviderTest {
    private lateinit var context: Context
    private lateinit var prefs: PrefsStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.deleteDatabase("habit_tracker_v2.db")
        context.deleteFile(PrefsToRoomMigrator.BACKUP_FILE_NAME)
        prefs = PrefsStorage(context)
    }

    @Test
    fun firstAccessMigratesLegacyDataBeforeReturningRepository() = runBlocking {
        val habit = Habit(
            id = "legacy-habit",
            title = "Legacy habit",
            completedDates = mutableSetOf("2026-12-16"),
            completionNotes = mapOf("2026-12-16" to "Kept"),
            scheduledDays = setOf(1, 2, 3)
        )
        val mood = MoodEntry("legacy-mood", 1234L, "🙂", "Legacy mood")
        prefs.saveHabits(listOf(habit))
        prefs.saveMoods(listOf(mood))
        prefs.setHydrationIntervalMinutes(75)
        prefs.setThemeMode(PrefsStorage.THEME_DARK)

        val repository = RoomRepositoryProvider.get(context)

        assertEquals(listOf(habit), repository.getHabits())
        assertEquals(listOf(mood), repository.getMoods())
        assertEquals(75, repository.getHydrationIntervalMinutes())
        assertEquals(PrefsStorage.THEME_DARK, repository.getThemeMode())
        assertEquals(listOf(habit), prefs.getHabits())
        assertEquals(listOf(mood), prefs.getMoods())
        assertEquals(true, context.getFileStreamPath(PrefsToRoomMigrator.BACKUP_FILE_NAME).exists())
        assertSame(repository, RoomRepositoryProvider.get(context))
    }
}
