package com.example.habittracker.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.habittracker.data.model.Habit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val targetPerDay: Int,
    val completedDatesJson: String,
    val completionNotesJson: String?,
    val scheduledDaysJson: String?
) {
    fun toModel(gson: Gson = Gson()): Habit {
        val datesType = object : TypeToken<MutableSet<String>>() {}.type
        val notesType = object : TypeToken<Map<String, String>>() {}.type
        val daysType = object : TypeToken<Set<Int>>() {}.type
        return Habit(
            id = id,
            title = title,
            description = description,
            targetPerDay = targetPerDay,
            completedDates = gson.fromJson<MutableSet<String>>(completedDatesJson, datesType) ?: mutableSetOf(),
            completionNotes = completionNotesJson?.let { gson.fromJson<Map<String, String>>(it, notesType) },
            scheduledDays = scheduledDaysJson?.let { gson.fromJson<Set<Int>>(it, daysType) }
        )
    }

    companion object {
        fun fromModel(habit: Habit, gson: Gson = Gson()) = HabitEntity(
            id = habit.id,
            title = habit.title,
            description = habit.description,
            targetPerDay = habit.targetPerDay,
            completedDatesJson = gson.toJson(habit.completedDates),
            completionNotesJson = habit.completionNotes?.let(gson::toJson),
            scheduledDaysJson = habit.scheduledDays?.let(gson::toJson)
        )
    }
}
