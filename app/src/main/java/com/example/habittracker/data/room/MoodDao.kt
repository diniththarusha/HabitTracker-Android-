package com.example.habittracker.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface MoodDao {
    @Query("SELECT * FROM mood_entries ORDER BY timestampMillis DESC")
    suspend fun getAll(): List<MoodEntity>

    @Query("SELECT * FROM mood_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MoodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MoodEntity)

    @Query("DELETE FROM mood_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MoodEntity>)

    @Query("DELETE FROM mood_entries")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(items: List<MoodEntity>) {
        deleteAll()
        upsertAll(items)
    }

    @Query("SELECT COUNT(*) FROM mood_entries")
    suspend fun count(): Int
}
