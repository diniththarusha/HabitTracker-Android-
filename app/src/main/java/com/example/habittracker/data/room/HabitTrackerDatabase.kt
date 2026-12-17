package com.example.habittracker.data.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [HabitEntity::class, MoodEntity::class, AppSettingsEntity::class],
    version = 1,
    exportSchema = true
)
abstract class HabitTrackerDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun moodDao(): MoodDao
    abstract fun appSettingsDao(): AppSettingsDao
}
