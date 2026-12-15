package com.example.habittracker.util

import java.util.Locale

data class HabitNoteEntry(
    val dateKey: String,
    val dayOfMonth: Int,
    val note: String
)

/**
 * Pure helpers for optional per-completion notes. Notes are keyed by yyyy-MM-dd date keys
 * and only exist for completed days. All functions accept a null notes map so habits saved
 * before notes were introduced keep working.
 */
object HabitNoteUtils {
    const val MAX_NOTE_LENGTH = 500

    /** Trims the input; blank input means "no note" and returns null. */
    fun normalize(rawNote: String?): String? {
        val trimmed = rawNote?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_NOTE_LENGTH).trimEnd()
    }

    /** The note for [dateKey], or null if none exists or the day is not a completed day. */
    fun noteFor(
        notes: Map<String, String>?,
        completedDates: Set<String>,
        dateKey: String
    ): String? {
        if (dateKey !in completedDates) return null
        return notes?.get(dateKey)?.takeIf { it.isNotBlank() }
    }

    /**
     * Returns a new notes map with [rawNote] saved for [dateKey]. A blank note deletes the
     * entry. A note can only be added for a completed day; this never changes the
     * completion itself.
     */
    fun withNote(
        notes: Map<String, String>?,
        completedDates: Set<String>,
        dateKey: String,
        rawNote: String?
    ): Map<String, String> {
        val updated = notes.orEmpty().toMutableMap()
        val normalized = normalize(rawNote)
        when {
            normalized == null -> updated.remove(dateKey)
            dateKey in completedDates -> updated[dateKey] = normalized
        }
        return updated
    }

    /** Notes for completed days in the given month (month is 0-based), oldest first. */
    fun notesForMonth(
        year: Int,
        month: Int,
        completedDates: Set<String>,
        notes: Map<String, String>?
    ): List<HabitNoteEntry> {
        if (notes.isNullOrEmpty()) return emptyList()
        val prefix = String.format(Locale.US, "%04d-%02d-", year, month + 1)
        return notes.mapNotNull { (key, value) ->
            if (key.length != DATE_KEY_LENGTH || !key.startsWith(prefix) || key !in completedDates) {
                return@mapNotNull null
            }
            val day = key.substring(DATE_KEY_LENGTH - 2).toIntOrNull() ?: return@mapNotNull null
            if (value.isBlank()) null else HabitNoteEntry(key, day, value)
        }.sortedBy { it.dayOfMonth }
    }

    private const val DATE_KEY_LENGTH = 10
}
