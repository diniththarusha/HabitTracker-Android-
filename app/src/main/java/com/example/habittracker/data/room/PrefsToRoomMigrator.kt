package com.example.habittracker.data.room

import android.content.Context
import androidx.room.withTransaction
import com.example.habittracker.data.BackupCodec
import com.example.habittracker.data.PrefsStorage
import java.io.File

/**
 * One-time, non-destructive import from the legacy SharedPreferences store.
 *
 * The legacy store is never cleared. The safety backup is validated before it
 * is written, imported rows are checked before the completion marker is stored,
 * and every Room write remains inside one transaction.
 */
class PrefsToRoomMigrator(
    private val context: Context,
    private val database: HabitTrackerDatabase,
    private val prefsStorage: PrefsStorage
) {
    suspend fun migrateIfNeeded(): MigrationResult {
        val settingsDao = database.appSettingsDao()
        return try {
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
            val decodedBackup = BackupCodec.decode(backup)
                ?: return MigrationResult.Failure("Legacy data did not pass backup validation")
            if (decodedBackup.habits != habits || decodedBackup.moods != moods) {
                return MigrationResult.Failure("Safety backup did not match the legacy records")
            }

            val backupFile = writeAndVerifyBackup(backup)
            database.withTransaction {
                database.habitDao().upsertAll(habits.map(HabitEntity::fromModel))
                database.moodDao().upsertAll(moods.map(MoodEntity::fromModel))

                val importedHabits = database.habitDao().getAll().map { it.toModel() }.associateBy { it.id }
                val importedMoods = database.moodDao().getAll().map { it.toModel() }.associateBy { it.id }
                check(importedHabits == habits.associateBy { it.id }) {
                    "Imported habits failed verification"
                }
                check(importedMoods == moods.associateBy { it.id }) {
                    "Imported mood entries failed verification"
                }

                settingsDao.putAll(
                    listOf(
                        AppSettingsEntity(HYDRATION_KEY, decodedBackup.hydrationIntervalMinutes.toString()),
                        AppSettingsEntity(THEME_KEY, decodedBackup.themeMode),
                        AppSettingsEntity(MIGRATION_COMPLETE_KEY, "true")
                    )
                )
            }
            MigrationResult.Success(
                habitsImported = habits.size,
                moodsImported = moods.size,
                backupPath = backupFile.absolutePath
            )
        } catch (error: Exception) {
            MigrationResult.Failure(error.message ?: "Unknown migration error")
        }
    }

    private fun writeAndVerifyBackup(json: String): File {
        val backupFile = File(context.filesDir, BACKUP_FILE_NAME)
        val temporaryBackup = File(context.filesDir, "$BACKUP_FILE_NAME.tmp")
        temporaryBackup.writeText(json, Charsets.UTF_8)

        val temporaryContents = temporaryBackup.readText(Charsets.UTF_8)
        check(BackupCodec.decode(temporaryContents) != null) {
            "Temporary safety backup failed validation"
        }

        temporaryBackup.copyTo(backupFile, overwrite = true)
        check(BackupCodec.decode(backupFile.readText(Charsets.UTF_8)) != null) {
            "Safety backup could not be verified after writing"
        }
        temporaryBackup.delete()
        return backupFile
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
