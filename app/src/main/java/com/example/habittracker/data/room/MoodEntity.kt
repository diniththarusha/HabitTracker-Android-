package com.example.habittracker.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.habittracker.data.model.MoodEntry

@Entity(tableName = "mood_entries")
data class MoodEntity(
    @PrimaryKey val id: String,
    val timestampMillis: Long,
    val emoji: String,
    val note: String
) {
    fun toModel() = MoodEntry(id, timestampMillis, emoji, note)

    companion object {
        fun fromModel(mood: MoodEntry) =
            MoodEntity(mood.id, mood.timestampMillis, mood.emoji, mood.note)
    }
}
