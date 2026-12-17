package com.example.habittracker.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HabitEntity::class, MoodEntity::class],
    version = 1,
    exportSchema = true
)
abstract class HabitTrackerDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun moodDao(): MoodDao

    companion object {
        /**
         * Reserved migration hook for the first schema evolution.
         * Version 1 is the initial Room schema; no destructive fallback is configured.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Additive migration statements belong here when schema version 2 is introduced.
                // Never drop habit or mood tables as a fallback.
            }
        }
    }
}
