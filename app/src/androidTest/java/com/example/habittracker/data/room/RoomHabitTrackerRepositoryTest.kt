package com.example.habittracker.data.room

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHabitTrackerRepositoryTest {
    private lateinit var database: HabitTrackerDatabase
    private lateinit var repository: RoomHabitTrackerRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            HabitTrackerDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = RoomHabitTrackerRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun savesAndReadsHabitsMoodsAndSettings() = runBlocking {
        val habit = Habit(
            id = "habit-1",
            title = "Read",
            description = "Read daily",
            completedDates = mutableSetOf("2026-12-16"),
            completionNotes = mapOf("2026-12-16" to "One chapter"),
            scheduledDays = setOf(1, 3, 5)
        )
        val mood = MoodEntry("mood-1", 1765843200000L, "🙂", "Calm")

        repository.saveHabits(listOf(habit))
        repository.saveMoods(listOf(mood))
        repository.setHydrationIntervalMinutes(90)
        repository.setThemeMode(PrefsStorage.THEME_DARK)

        assertEquals(listOf(habit), repository.getHabits())
        assertEquals(listOf(mood), repository.getMoods())
        assertEquals(90, repository.getHydrationIntervalMinutes())
        assertEquals(PrefsStorage.THEME_DARK, repository.getThemeMode())
    }

    @Test
    fun updateHabitChangesOnlyRequestedFieldsAndPreservesHistory() = runBlocking {
        val original = Habit(
            id = "habit-1",
            title = "Read",
            description = "Ten pages",
            targetPerDay = 2,
            completedDates = mutableSetOf("2026-12-19"),
            completionNotes = mapOf("2026-12-19" to "Finished a chapter"),
            scheduledDays = setOf(2, 4, 6)
        )
        repository.saveHabit(original)

        val updated = repository.updateHabit(original.id) { it.copy(title = "Read books") }

        assertEquals("Read books", updated?.title)
        assertEquals(original.copy(title = "Read books"), updated)
        assertEquals(listOf(original.copy(title = "Read books")), repository.getHabits())
    }

    @Test
    fun toggleCompletionAndUpdateNoteAreAtomicAndPreserveOtherHabitFields() = runBlocking {
        val original = Habit(
            id = "habit-atomic",
            title = "Walk",
            description = "Evening walk",
            completedDates = mutableSetOf("2026-12-20"),
            completionNotes = mapOf("2026-12-20" to "Park walk"),
            scheduledDays = setOf(2, 4, 6)
        )
        repository.saveHabit(original)

        val completed = repository.toggleHabitCompletion(original.id, "2026-12-21")
        assertEquals(
            original.copy(completedDates = mutableSetOf("2026-12-20", "2026-12-21")),
            completed
        )

        val withNote = repository.setHabitCompletionNote(
            original.id, "2026-12-21", "  Long walk  "
        )
        assertEquals("Long walk", withNote?.completionNotes?.get("2026-12-21"))
        assertEquals(setOf("2026-12-20", "2026-12-21"), withNote?.completedDates)
        assertEquals(original.scheduledDays, withNote?.scheduledDays)

        // Notes cannot be added to an incomplete date.
        val withoutInvalidNote = repository.setHabitCompletionNote(
            original.id, "2026-12-22", "Should not be stored"
        )
        assertFalse(withoutInvalidNote?.completionNotes?.containsKey("2026-12-22") == true)

        // Toggling the completed date off removes only that date and its note.
        val toggledOff = repository.toggleHabitCompletion(original.id, "2026-12-21")
        assertEquals(setOf("2026-12-20"), toggledOff?.completedDates)
        assertEquals(mapOf("2026-12-20" to "Park walk"), toggledOff?.completionNotes)
    }

    @Test
    fun updateAndDeleteHabitHandleMissingRecords() = runBlocking {
        assertNull(repository.updateHabit("missing") { it.copy(title = "No-op") })
        repository.deleteHabit("missing")

        repository.saveHabit(Habit(id = "one", title = "One"))
        repository.deleteHabit("one")

        assertTrue(repository.getHabits().isEmpty())
    }

    @Test
    fun saveMoodAddsSingleEntryWithoutReplacingHistory() = runBlocking {
        val first = MoodEntry("first", 100L, "🙂", "Calm")
        val second = MoodEntry("second", 200L, "😀", "Happy")
        repository.saveMood(first)
        repository.saveMood(second)

        assertEquals(listOf(second, first), repository.getMoods())
    }

    @Test
    fun updateAndDeleteMoodPreserveOtherCheckIns() = runBlocking {
        val first = MoodEntry("first", 100L, "🙂", "Calm")
        val second = MoodEntry("second", 200L, "😀", "Happy")
        repository.saveMoods(listOf(first, second))

        val updated = repository.updateMood("first") { it.copy(note = "Relaxed") }

        assertEquals(first.copy(note = "Relaxed"), updated)
        assertEquals(listOf(second, first.copy(note = "Relaxed")), repository.getMoods())

        assertNull(repository.updateMood("missing") { it.copy(note = "No-op") })
        repository.deleteMood("second")
        repository.deleteMood("missing")
        assertEquals(listOf(first.copy(note = "Relaxed")), repository.getMoods())
    }

    @Test
    fun backupRestoreReplacesUserDataAtomicallyAndPreservesMigrationMarker() = runBlocking {
        repository.saveHabits(listOf(Habit(id = "old", title = "Old habit")))
        repository.saveMoods(listOf(MoodEntry("old-mood", 100L, "😐", "Old")))
        repository.setHydrationIntervalMinutes(60)
        repository.setThemeMode(PrefsStorage.THEME_LIGHT)
        database.appSettingsDao().put(
            AppSettingsEntity(PrefsToRoomMigrator.MIGRATION_COMPLETE_KEY, "true")
        )

        val backup = com.example.habittracker.data.BackupCodec.encode(
            habits = listOf(Habit(id = "new", title = "New habit")),
            moods = listOf(MoodEntry("new-mood", 200L, "🙂", "New")),
            hydrationIntervalMinutes = 120,
            themeMode = PrefsStorage.THEME_DARK
        )

        assertTrue(repository.restoreBackupJson(backup))
        assertEquals(listOf("new"), repository.getHabits().map { it.id })
        assertEquals(listOf("new-mood"), repository.getMoods().map { it.id })
        assertEquals(120, repository.getHydrationIntervalMinutes())
        assertEquals(PrefsStorage.THEME_DARK, repository.getThemeMode())
        assertEquals(
            "true",
            database.appSettingsDao().get(PrefsToRoomMigrator.MIGRATION_COMPLETE_KEY)?.value
        )
    }

    @Test
    fun invalidBackupDoesNotChangeExistingRecords() = runBlocking {
        val existing = Habit(id = "keep", title = "Keep this")
        repository.saveHabits(listOf(existing))

        assertFalse(repository.restoreBackupJson("{not valid json"))
        assertEquals(listOf(existing), repository.getHabits())
    }

    @Test
    fun invalidThemeAndOutOfRangeIntervalAreSanitized() = runBlocking {
        repository.setThemeMode("unknown")
        repository.setHydrationIntervalMinutes(9999)

        assertEquals(PrefsStorage.THEME_SYSTEM, repository.getThemeMode())
        assertEquals(PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES, repository.getHydrationIntervalMinutes())
    }
}
