package com.example.habittracker.data.room

import android.content.Context
import androidx.room.Room
import com.example.habittracker.data.PrefsStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Application-wide Room entry point. Legacy data is imported and verified
 * before a Room repository is exposed to any caller.
 *
 * Must be called from a coroutine. Database work runs on Dispatchers.IO.
 */
object RoomRepositoryProvider {
    @Volatile
    private var database: HabitTrackerDatabase? = null

    @Volatile
    private var repository: RoomHabitTrackerRepository? = null

    private val initializationMutex = Mutex()

    suspend fun get(context: Context): RoomHabitTrackerRepository {
        repository?.let { return it }
        return initializationMutex.withLock {
            repository?.let { return@withLock it }

            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val db = database ?: Room.databaseBuilder(
                    appContext,
                    HabitTrackerDatabase::class.java,
                    DATABASE_NAME
                ).build().also { database = it }

                when (val migration = PrefsToRoomMigrator(
                    appContext,
                    db,
                    PrefsStorage(appContext)
                ).migrateIfNeeded()) {
                    is MigrationResult.Success,
                    MigrationResult.AlreadyMigrated -> Unit

                    is MigrationResult.ExistingRoomData -> error(
                        "Room already contains data but legacy migration is incomplete " +
                            "(${migration.habits} habits, ${migration.moods} moods). No data was changed."
                    )

                    is MigrationResult.Failure -> error(
                        "HabitTracker data migration failed safely: ${migration.reason}"
                    )
                }

                RoomHabitTrackerRepository(db).also { repository = it }
            }
        }
    }

    private const val DATABASE_NAME = "habit_tracker_v2.db"
}
