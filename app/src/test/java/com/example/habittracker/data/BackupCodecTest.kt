package com.example.habittracker.data

import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class BackupCodecTest {
    @Test fun roundTripsHabitNotesMoodAndPreferences() {
        val habit = Habit("h1", "Read", "Daily", completedDates = mutableSetOf("2026-12-15"),
            completionNotes = mapOf("2026-12-15" to "One chapter"),
            scheduledDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY))
        val mood = MoodEntry("m1", 1765843200000L, "😊", "Good day")
        val decoded = BackupCodec.decode(BackupCodec.encode(listOf(habit), listOf(mood), 120, PrefsStorage.THEME_DARK, 100L))
        assertNotNull(decoded)
        assertEquals(habit, decoded!!.habits.single())
        assertEquals(mood, decoded.moods.single())
        assertEquals(120, decoded.hydrationIntervalMinutes)
        assertEquals(PrefsStorage.THEME_DARK, decoded.themeMode)
    }

    @Test fun rejectsUnsupportedVersionsAndMalformedFiles() {
        assertNull(BackupCodec.decode("""{"schemaVersion":99,"habits":[],"moods":[]}"""))
        assertNull(BackupCodec.decode("not json"))
        assertNull(BackupCodec.decode("""{"schemaVersion":1,"habits":{},"moods":[]}"""))
    }

    @Test fun clampsReminderIntervalAndSanitizesTheme() {
        val decoded = BackupCodec.decode("""{"schemaVersion":1,"habits":[],"moods":[],"hydrationIntervalMinutes":1,"themeMode":"unknown"}""")
        assertNotNull(decoded)
        assertEquals(PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES, decoded!!.hydrationIntervalMinutes)
        assertEquals(PrefsStorage.THEME_SYSTEM, decoded.themeMode)
    }

    @Test fun rejectsHabitsWithoutRequiredIdentity() {
        assertNull(BackupCodec.decode("""{"schemaVersion":1,"habits":[{"id":"","title":"Read","completedDates":[]}],"moods":[]}"""))
    }
}
