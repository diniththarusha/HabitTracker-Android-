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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PrefsToRoomMigratorTest {
    private lateinit var context: Context
    private lateinit var prefs: PrefsStorage
    private lateinit var database: HabitTrackerDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        File(context.filesDir, PrefsToRoomMigrator.BACKUP_FILE_NAME).delete()
        prefs = PrefsStorage(context)
        database = Room.inMemoryDatabaseBuilder(
            context, HabitTrackerDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        File(context.filesDir, PrefsToRoomMigrator.BACKUP_FILE_NAME).delete()
    }

    @Test
    fun importsExistingRecordsAndSettingsAndWritesBackup() = runBlocking {
        val habit = Habit(
            id = "h1", title = "Read", description = "Daily reading",
            completedDates = mutableSetOf("2026-12-16"),
            completionNotes = mapOf("2026-12-16" to "One chapter"),
            scheduledDays = setOf(1, 3, 5)
        )
        val mood = MoodEntry("m1", 1765843200000L, "🙂", "Calm")
        prefs.saveHabits(listOf(habit))
        prefs.saveMoods(listOf(mood))
        prefs.setHydrationIntervalMinutes(90)
        prefs.setThemeMode(PrefsStorage.THEME_DARK)

        val result = PrefsToRoomMigrator(context, database, prefs).migrateIfNeeded()

        assertTrue(result is MigrationResult.Success)
        assertEquals(listOf(habit), database.habitDao().getAll().map { it.toModel() })
        assertEquals(listOf(mood), database.moodDao().getAll().map { it.toModel() })
        assertEquals("90", database.appSettingsDao().get(PrefsToRoomMigrator.HYDRATION_KEY)?.value)
        assertEquals(PrefsStorage.THEME_DARK, database.appSettingsDao().get(PrefsToRoomMigrator.THEME_KEY)?.value)
        assertTrue(File(context.filesDir, PrefsToRoomMigrator.BACKUP_FILE_NAME).exists())
        // Legacy data remains available after migration.
        assertEquals(listOf(habit), prefs.getHabits())
        assertEquals(listOf(mood), prefs.getMoods())
    }

    @Test
    fun backupAndImportedRowsIncludeEmptyCollectionsAndLegacySettings() = runBlocking {
        prefs.setHydrationIntervalMinutes(45)
        prefs.setThemeMode(PrefsStorage.THEME_LIGHT)

        val result = PrefsToRoomMigrator(context, database, prefs).migrateIfNeeded()

        assertTrue(result is MigrationResult.Success)
        assertEquals(0, database.habitDao().count())
        assertEquals(0, database.moodDao().count())
        assertEquals("45", database.appSettingsDao().get(PrefsToRoomMigrator.HYDRATION_KEY)?.value)
        assertEquals(PrefsStorage.THEME_LIGHT, database.appSettingsDao().get(PrefsToRoomMigrator.THEME_KEY)?.value)
        assertTrue(File(context.filesDir, PrefsToRoomMigrator.BACKUP_FILE_NAME).exists())
    }

    @Test
    fun successfulMigrationIsNotRepeated() = runBlocking {
        prefs.saveHabits(listOf(Habit(id = "h1", title = "Read")))
        val migrator = PrefsToRoomMigrator(context, database, prefs)

        assertTrue(migrator.migrateIfNeeded() is MigrationResult.Success)
        assertTrue(migrator.migrateIfNeeded() is MigrationResult.AlreadyMigrated)
        assertEquals(1, database.habitDao().count())
    }

    @Test
    fun nonEmptyRoomDatabaseIsNotOverwritten() = runBlocking {
        val existing = HabitEntity("room-habit", "Room record", "", 1, "[]", null, null)
        database.habitDao().upsertAll(listOf(existing))
        prefs.saveHabits(listOf(Habit(id = "legacy", title = "Legacy")))

        val result = PrefsToRoomMigrator(context, database, prefs).migrateIfNeeded()

        assertTrue(result is MigrationResult.ExistingRoomData)
        assertEquals(listOf(existing), database.habitDao().getAll())
        assertFalse(database.appSettingsDao().get(PrefsToRoomMigrator.MIGRATION_COMPLETE_KEY) != null)
    }

    @Test
    fun malformedLegacyPreferencesFailWithoutMarkingMigrationComplete() = runBlocking {
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
            .edit().putString("habits_json", "{malformed").commit()

        val result = PrefsToRoomMigrator(context, database, prefs).migrateIfNeeded()

        assertTrue(result is MigrationResult.Failure)
        assertEquals(0, database.habitDao().count())
        assertEquals(0, database.moodDao().count())
        assertEquals(null, database.appSettingsDao()
            .get(PrefsToRoomMigrator.MIGRATION_COMPLETE_KEY))
        assertFalse(File(context.filesDir, PrefsToRoomMigrator.BACKUP_FILE_NAME).exists())
    }
}
