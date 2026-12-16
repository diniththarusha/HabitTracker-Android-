package com.example.habittracker.data.model

data class Habit(
    val id: String,
    val title: String,
    val description: String = "",
    val targetPerDay: Int = 1,
    val completedDates: MutableSet<String> = mutableSetOf(),
    /**
     * Optional personal notes keyed by completion date (yyyy-MM-dd).
     *
     * Nullable on purpose: habits saved before this field existed are read back by Gson
     * without running Kotlin default values, so the field is `null` for them. Always go
     * through [com.example.habittracker.util.HabitNoteUtils] rather than reading it directly.
     */
    val completionNotes: Map<String, String>? = null,
    // Null means every day; this also keeps older Gson records compatible.
    val scheduledDays: Set<Int>? = null
)
