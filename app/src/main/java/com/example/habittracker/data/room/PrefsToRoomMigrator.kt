package com.example.habittracker.data.room

import android.content.Context
import androidx.room.withTransaction
import com.example.habittracker.data.PrefsStorage
import com.google.gson.Gson
import java.io.File

/**
 * One-time, non-destructive import from the legacy SharedPreferences store.
 *
 * SharedPreferences remain untouched. Import is marked complete only after all
 * rows are written in one Room transaction. A JSON safety copy is written first.
 */
class PrefsToRoomMigrator(
    private val context: Context,
    private val database: HabitTrackerDatabase,
    private val prefsStorage: PrefsStorage
) {
    suspend fun migrateIfNeeded(): MigrationResult {
        val settingsDao = database.appSettingsDao()
        if (settingsDao.get(MIGRATION_COMPLETE_KEY)?.value == "true") {
            return MigrationResult.AlreadyMigrated
        }

        // Never merge into or overwrite a non-empty Room database during a legacy import.
        val existingHabitCount = database.habitDao().count()
        val existingMoodCount = database.moodDao().count()
        if (existingHabitCount > 0 || existingMoodCount > 0) {
            return MigrationResult.ExistingRoomData(existingHabitCount, existingMoodCount)
        }

        val habits = prefsStorage.getHabits()
        val moods = prefsStorage.getMoods()
        val backup = prefsStorage.createBackupJson()
        val backupFile = File(context.filesDir, BACKUP_FILE_NAME)
        val temporaryBackup = File(context.filesDir, "$"+"BACKUP_FILE_NAME.tmp")

        try {
            temporaryBackup.writeText(backup, Charsets.UTF_8)
            if (!temporaryBackup.renameTo(backupFile)) {
                temporaryBackup.copyTo(backupFile, overwrite = true)
                temporaryBackup.delete()
            }
            database.withTransaction {
                database.habitDao().upsertAll(habits.map(HabitEntity::fromModel))
                database.moodDao().upsertAll(moods.map(MoodEntity::fromModel))
                settingsDao.putAll(
                    listOf(
                        AppSettingsEntity(HYDRATION_KEY, prefsStorage.getHydrationIntervalMinutes().toString()),
                        AppSettingsEntity(THEME_KEY, prefsStorage.getThemeMode()),
                        AppSettingsEntity(MIGRATION_COMPLETE_KEY, "true")
                    )
                )
            }
            return MigrationResult.Success(
                habitsImported = habits.size,
                moodsImported = moods.size,
                backupPath = backupFile.absolutePath
            )
        } catch (error: Exception) {
            return MigrationResult.Failure(error.message ?: "Unknown migration error")
        }
    }

    companion object {
        const val MIGRATION_COMPLETE_KEY = "legacy_prefs_import_complete"
        const val BACKUP_FILE_NAME = "pre_room_migration_backup.json"
        const val HYDRATION_KEY = "hydration_interval_minutes"
        const val THEME_KEY = "theme_mode"
    }
}

sealed interface MigrationResult {
    data object AlreadyMigrated : MigrationResult
    data class ExistingRoomData(val habits: Int, val moods: Int) : MigrationResult
    data class Success(val habitsImported: Int, val moodsImported: Int, val backupPath: String) : MigrationResult
    data class Failure(val reason: String) : MigrationResult
}
