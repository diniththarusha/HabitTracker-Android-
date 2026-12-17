package com.example.habittracker.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY title COLLATE NOCASE")
    suspend fun getAll(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HabitEntity>)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(items: List<HabitEntity>) {
        deleteAll()
        upsertAll(items)
    }

    @Query("SELECT COUNT(*) FROM habits")
    suspend fun count(): Int
}
