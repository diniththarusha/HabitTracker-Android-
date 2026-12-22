package com.example.habittracker.data.room

import androidx.room.withTransaction
import com.example.habittracker.data.BackupCodec
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import com.example.habittracker.util.HabitNoteUtils

/**
 * Coroutine-first persistence API for Room.
 *
 * Kept separate from the legacy synchronous repository contract until every UI
 * and background caller has been migrated to lifecycle-aware coroutine calls.
 */
class RoomHabitTrackerRepository(
    private val database: HabitTrackerDatabase
) {
    suspend fun getHabits(): List<Habit> =
        database.habitDao().getAll().map(HabitEntity::toModel)

    suspend fun saveHabits(habits: List<Habit>) {
        database.habitDao().replaceAll(habits.map(HabitEntity::fromModel))
    }

    /**
     * Inserts or replaces one habit without rewriting the rest of the collection.
     * This is the preferred primitive for UI actions such as adding or editing.
     */
    suspend fun saveHabit(habit: Habit) {
        database.habitDao().upsert(HabitEntity.fromModel(habit))
    }

    /**
     * Applies a change to the latest persisted value in a transaction. This
     * prevents two quick UI actions from overwriting each other's habit fields.
     */
    suspend fun updateHabit(id: String, transform: (Habit) -> Habit): Habit? =
        database.withTransaction {
            val current = database.habitDao().getById(id)?.toModel() ?: return@withTransaction null
            transform(current).also { updated ->
                require(updated.id == id) { "A habit update cannot change its ID" }
                database.habitDao().upsert(HabitEntity.fromModel(updated))
            }
        }

    suspend fun deleteHabit(id: String) {
        database.habitDao().deleteById(id)
    }

    /**
     * Toggles one completion against the latest stored habit in a transaction.
     * Removing a completion also removes its optional note.
     */
    suspend fun toggleHabitCompletion(id: String, dateKey: String): Habit? =
        updateHabit(id) { current ->
            val completedDates = current.completedDates.toMutableSet()
            val notes = current.completionNotes.orEmpty().toMutableMap()
            if (completedDates.add(dateKey)) {
                // A newly completed date starts without a note.
            } else {
                completedDates.remove(dateKey)
                notes.remove(dateKey)
            }
            current.copy(
                completedDates = completedDates,
                completionNotes = notes.takeIf { it.isNotEmpty() }
            )
        }

    /** Saves or clears a note without changing completion history. */
    suspend fun setHabitCompletionNote(
        id: String,
        dateKey: String,
        rawNote: String?
    ): Habit? = updateHabit(id) { current ->
        current.copy(
            completionNotes = HabitNoteUtils.withNote(
                current.completionNotes,
                current.completedDates,
                dateKey,
                rawNote
            ).takeIf { it.isNotEmpty() }
        )
    }

    suspend fun getMoods(): List<MoodEntry> =
        database.moodDao().getAll().map(MoodEntity::toModel)

    suspend fun saveMoods(moods: List<MoodEntry>) {
        database.moodDao().replaceAll(moods.map(MoodEntity::fromModel))
    }

    suspend fun saveMood(mood: MoodEntry) {
        database.moodDao().upsert(MoodEntity.fromModel(mood))
    }

    /** Updates one mood entry atomically, preserving unrelated check-ins. */
    suspend fun updateMood(id: String, transform: (MoodEntry) -> MoodEntry): MoodEntry? =
        database.withTransaction {
            val current = database.moodDao().getById(id)?.toModel() ?: return@withTransaction null
            transform(current).also { updated ->
                require(updated.id == id) { "A mood update cannot change its ID" }
                database.moodDao().upsert(MoodEntity.fromModel(updated))
            }
        }

    suspend fun deleteMood(id: String) {
        database.moodDao().deleteById(id)
    }

    suspend fun getHydrationIntervalMinutes(defaultMinutes: Int = 120): Int =
        database.appSettingsDao().get(HYDRATION_KEY)?.value?.toIntOrNull()
            ?.coerceIn(
                PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
            ) ?: defaultMinutes.coerceIn(
                PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
            )

    suspend fun setHydrationIntervalMinutes(minutes: Int) {
        database.appSettingsDao().put(
            AppSettingsEntity(
                HYDRATION_KEY,
                minutes.coerceIn(
                    PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                    PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
                ).toString()
            )
        )
    }

    suspend fun getThemeMode(): String =
        database.appSettingsDao().get(THEME_KEY)?.value
            ?.takeIf { it in VALID_THEME_MODES }
            ?: PrefsStorage.THEME_SYSTEM

    suspend fun setThemeMode(mode: String) {
        database.appSettingsDao().put(
            AppSettingsEntity(
                THEME_KEY,
                mode.takeIf { it in VALID_THEME_MODES } ?: PrefsStorage.THEME_SYSTEM
            )
        )
    }

    /**
     * Reads every backup component from one Room transaction so a habit update
     * cannot be captured halfway through an export.
     */
    suspend fun createBackupJson(): String = database.withTransaction {
        val habits = database.habitDao().getAll().map(HabitEntity::toModel)
        val moods = database.moodDao().getAll().map(MoodEntity::toModel)
        val hydrationInterval = database.appSettingsDao()
            .get(HYDRATION_KEY)?.value?.toIntOrNull()
            ?.coerceIn(
                PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
                PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
            ) ?: 120
        val themeMode = database.appSettingsDao().get(THEME_KEY)?.value
            ?.takeIf { it in VALID_THEME_MODES }
            ?: PrefsStorage.THEME_SYSTEM

        BackupCodec.encode(
            habits = habits,
            moods = moods,
            hydrationIntervalMinutes = hydrationInterval,
            themeMode = themeMode
        )
    }

    /**
     * Validates the entire backup before making any change, then replaces all
     * user data and settings atomically. The migration marker is intentionally
     * left untouched.
     */
    suspend fun restoreBackupJson(json: String): Boolean {
        val backup = BackupCodec.decode(json) ?: return false
        return try {
            database.withTransaction {
                database.habitDao().replaceAll(backup.habits.map(HabitEntity::fromModel))
                database.moodDao().replaceAll(backup.moods.map(MoodEntity::fromModel))
                database.appSettingsDao().putAll(
                    listOf(
                        AppSettingsEntity(HYDRATION_KEY, backup.hydrationIntervalMinutes.toString()),
                        AppSettingsEntity(THEME_KEY, backup.themeMode)
                    )
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val HYDRATION_KEY = "hydration_interval_minutes"
        const val THEME_KEY = "theme_mode"
        private val VALID_THEME_MODES = setOf(
            PrefsStorage.THEME_SYSTEM,
            PrefsStorage.THEME_LIGHT,
            PrefsStorage.THEME_DARK
        )
    }
}
