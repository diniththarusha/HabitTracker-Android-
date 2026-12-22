package com.example.habittracker.data.room

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitTrackerDatabaseTest {
    private lateinit var database: HabitTrackerDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            HabitTrackerDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun habitAndMoodRecordsRoundTripThroughDaos() = runBlocking {
        val habit = HabitEntity(
            id = "habit-1",
            title = "Read",
            description = "Read daily",
            targetPerDay = 1,
            completedDatesJson = """["2026-12-16"]""",
            completionNotesJson = """{"2026-12-16":"One chapter"}""",
            scheduledDaysJson = """[1,3,5]"""
        )
        val mood = MoodEntity(
            id = "mood-1",
            timestampMillis = 1765843200000L,
            emoji = "🙂",
            note = "Calm"
        )

        database.habitDao().upsertAll(listOf(habit))
        database.moodDao().upsertAll(listOf(mood))

        assertEquals(listOf(habit), database.habitDao().getAll())
        assertEquals(listOf(mood), database.moodDao().getAll())
        assertEquals(1, database.habitDao().count())
        assertEquals(1, database.moodDao().count())
    }

    @Test
    fun settingsDaoStoresAndReadsMigrationMarker() = runBlocking {
        val setting = AppSettingsEntity("migration_complete", "true")
        database.appSettingsDao().put(setting)

        assertEquals(setting, database.appSettingsDao().get("migration_complete"))
        assertTrue(database.appSettingsDao().getAll().contains(setting))
    }

    @Test
    fun replaceAllDoesNotLeaveStaleRows() = runBlocking {
        val first = HabitEntity("old", "Old", "", 1, "[]", null, null)
        val replacement = HabitEntity("new", "New", "", 1, "[]", null, null)
        database.habitDao().upsertAll(listOf(first))

        database.habitDao().replaceAll(listOf(replacement))

        assertEquals(listOf(replacement), database.habitDao().getAll())
        assertEquals(1, database.habitDao().count())
    }
}
