package com.example.habittracker.util

import com.example.habittracker.data.model.Habit
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitNoteUtilsTest {

    private val completed = setOf("2026-12-13", "2026-12-14", "2026-12-15")

    @Test
    fun normalize_trimsAndTreatsBlankAsNoNote() {
        assertEquals("Felt great", HabitNoteUtils.normalize("  Felt great \n"))
        assertNull(HabitNoteUtils.normalize("   "))
        assertNull(HabitNoteUtils.normalize(""))
        assertNull(HabitNoteUtils.normalize(null))
    }

    @Test
    fun normalize_capsLength() {
        val result = HabitNoteUtils.normalize("a".repeat(HabitNoteUtils.MAX_NOTE_LENGTH + 50))
        assertEquals(HabitNoteUtils.MAX_NOTE_LENGTH, result?.length)
    }

    @Test
    fun withNote_addsNoteForCompletedDay() {
        val notes = HabitNoteUtils.withNote(null, completed, "2026-12-15", " Ran 5k ")
        assertEquals(mapOf("2026-12-15" to "Ran 5k"), notes)
        assertEquals("Ran 5k", HabitNoteUtils.noteFor(notes, completed, "2026-12-15"))
    }

    @Test
    fun withNote_editReplacesExistingNote() {
        val first = HabitNoteUtils.withNote(null, completed, "2026-12-15", "Short run")
        val second = HabitNoteUtils.withNote(first, completed, "2026-12-15", "Long run")
        assertEquals(mapOf("2026-12-15" to "Long run"), second)
    }

    @Test
    fun withNote_blankTextDeletesNoteAndKeepsOthers() {
        val start = mapOf("2026-12-14" to "Day two", "2026-12-15" to "Day three")
        val result = HabitNoteUtils.withNote(start, completed, "2026-12-15", "  ")
        assertEquals(mapOf("2026-12-14" to "Day two"), result)
    }

    @Test
    fun withNote_doesNotAddNoteForUncompletedDay() {
        val result = HabitNoteUtils.withNote(null, completed, "2026-12-10", "Sneaky")
        assertTrue(result.isEmpty())
    }

    @Test
    fun withNote_doesNotChangeInputMapOrCompletions() {
        val original = mapOf("2026-12-14" to "Day two")
        val completions = completed.toSet()
        HabitNoteUtils.withNote(original, completions, "2026-12-14", "Edited")
        assertEquals(mapOf("2026-12-14" to "Day two"), original)
        assertEquals(completed, completions)
    }

    @Test
    fun noteFor_hidesNoteWhenDayIsNoLongerCompleted() {
        val notes = mapOf("2026-12-15" to "Kept")
        assertNull(HabitNoteUtils.noteFor(notes, setOf("2026-12-14"), "2026-12-15"))
        // Re-completing the day brings the note back.
        assertEquals("Kept", HabitNoteUtils.noteFor(notes, completed, "2026-12-15"))
    }

    @Test
    fun noteFor_nullNotesReturnsNull() {
        assertNull(HabitNoteUtils.noteFor(null, completed, "2026-12-15"))
    }

    @Test
    fun notesForMonth_filtersToMonthAndSortsByDay() {
        val dates = setOf("2026-11-30", "2026-12-02", "2026-12-20", "2027-12-05")
        val notes = mapOf(
            "2026-12-20" to "Later",
            "2026-12-02" to "Earlier",
            "2026-11-30" to "Last month",
            "2027-12-05" to "Next year"
        )
        val result = HabitNoteUtils.notesForMonth(2026, 11, dates, notes)
        assertEquals(
            listOf(
                HabitNoteEntry("2026-12-02", 2, "Earlier"),
                HabitNoteEntry("2026-12-20", 20, "Later")
            ),
            result
        )
    }

    @Test
    fun notesForMonth_ignoresNotesOnUncompletedDaysAndBlankOrMalformedKeys() {
        val notes = mapOf(
            "2026-12-05" to "Not completed",
            "2026-12-02" to "   ",
            "2026-12-x2" to "Malformed",
            "2026-12-2" to "Short key"
        )
        val dates = setOf("2026-12-02", "2026-12-x2", "2026-12-2")
        assertTrue(HabitNoteUtils.notesForMonth(2026, 11, dates, notes).isEmpty())
    }

    @Test
    fun notesForMonth_nullOrEmptyNotes() {
        assertTrue(HabitNoteUtils.notesForMonth(2026, 11, completed, null).isEmpty())
        assertTrue(HabitNoteUtils.notesForMonth(2026, 11, completed, emptyMap()).isEmpty())
    }

    @Test
    fun legacyHabitJsonWithoutNotes_loadsAndWorksWithHelpers() {
        // Habit JSON as saved before completion notes existed.
        val legacyJson = """[{"id":"h1","title":"Read","description":"","targetPerDay":1,
            "completedDates":["2026-12-15"]}]"""
        val habit = Gson().fromJson(legacyJson, Array<Habit>::class.java).single()

        assertNull(habit.completionNotes)
        assertNull(HabitNoteUtils.noteFor(habit.completionNotes, habit.completedDates, "2026-12-15"))
        assertTrue(
            HabitNoteUtils.notesForMonth(2026, 11, habit.completedDates, habit.completionNotes).isEmpty()
        )
        val updated = habit.copy(
            completionNotes = HabitNoteUtils.withNote(
                habit.completionNotes, habit.completedDates, "2026-12-15", "Chapter 3"
            )
        )
        assertEquals("Chapter 3", HabitNoteUtils.noteFor(updated.completionNotes, updated.completedDates, "2026-12-15"))
    }

    @Test
    fun notesSurviveJsonRoundTrip_andCompletionsAreUnchanged() {
        val gson = Gson()
        val habit = Habit(
            id = "h1",
            title = "Read",
            completedDates = mutableSetOf("2026-12-14", "2026-12-15"),
            completionNotes = mapOf("2026-12-15" to "Chapter 3")
        )
        val restored = gson.fromJson(gson.toJson(listOf(habit)), Array<Habit>::class.java).single()

        assertEquals(habit, restored)
        assertEquals(setOf("2026-12-14", "2026-12-15"), restored.completedDates)

        val deleted = restored.copy(
            completionNotes = HabitNoteUtils.withNote(
                restored.completionNotes, restored.completedDates, "2026-12-15", ""
            )
        )
        assertEquals(restored.completedDates, deleted.completedDates)
        assertNull(HabitNoteUtils.noteFor(deleted.completionNotes, deleted.completedDates, "2026-12-15"))
    }
}
