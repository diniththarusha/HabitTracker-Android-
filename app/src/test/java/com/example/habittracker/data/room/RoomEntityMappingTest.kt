package com.example.habittracker.data.room

import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomEntityMappingTest {
    @Test fun habitEntityPreservesCompletionHistoryNotesAndSchedule() {
        val original = Habit(
            id = "habit-1",
            title = "Read",
            description = "Read a few pages",
            targetPerDay = 1,
            completedDates = mutableSetOf("2026-12-15", "2026-12-16"),
            completionNotes = mapOf("2026-12-15" to "Finished a chapter"),
            scheduledDays = setOf(1, 3, 5)
        )

        val restored = HabitEntity.fromModel(original).toModel()

        assertEquals(original, restored)
    }

    @Test fun moodEntityPreservesTimestampEmojiAndJournalNote() {
        val original = MoodEntry(
            id = "mood-1",
            timestampMillis = 1765843200000L,
            emoji = "😊",
            note = "A positive day"
        )

        val restored = MoodEntity.fromModel(original).toModel()

        assertEquals(original, restored)
    }
}
