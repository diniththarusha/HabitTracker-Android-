package com.example.habittracker.ui.habits

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import java.util.Calendar
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.HabitTrackerRepository
import com.example.habittracker.data.PrefsHabitTrackerRepository
import com.example.habittracker.data.model.Habit
import com.example.habittracker.databinding.FragmentHabitsBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitNoteUtils
import com.example.habittracker.util.HabitScheduleUtils
import com.example.habittracker.widget.HabitWidgetProvider
import java.util.UUID

class HabitsFragment : Fragment() {

    private var _binding: FragmentHabitsBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: HabitTrackerRepository
    private lateinit var adapter: HabitsListAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = PrefsHabitTrackerRepository(PrefsStorage(requireContext()))

        adapter = HabitsListAdapter(
            onToggleToday = { habit ->
                val habits = storage.getHabits()
                val idx = habits.indexOfFirst { it.id == habit.id }
                if (idx >= 0) {
                    val today = DateUtils.todayKey()
                    val updated = habits[idx].copy(completedDates = habits[idx].completedDates.toMutableSet().apply {
                        if (contains(today)) remove(today) else add(today)
                    })
                    habits[idx] = updated
                    storage.saveHabits(habits)
                    refresh()
                    HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                    // The completion is already saved above; the note prompt is optional.
                    if (updated.completedDates.contains(today)) promptForNote(updated, today)
                }
            },
            onDelete = { habit ->
                val habits = storage.getHabits().filter { it.id != habit.id }
                storage.saveHabits(habits)
                refresh()
                HabitWidgetProvider.sendRefreshBroadcast(requireContext())
            },
            onSchedule = { habit -> showSchedulePicker(habit) },
            onHistory = { habit ->
                HabitHistoryDialog(
                    context = requireContext(),
                    habit = habit,
                    loadHabit = { storage.getHabits().firstOrNull { it.id == habit.id } },
                    onNoteChanged = { dateKey, note -> saveNote(habit.id, dateKey, note) }
                ).show()
            },
            onEdit = { habit -> showEditHabitDialog(habit) }
        )

        binding.recyclerHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHabits.adapter = adapter

        binding.buttonAddHabit.setOnClickListener {
            val title = binding.inputHabitTitle.text?.toString()?.trim().orEmpty()
            if (title.isNotEmpty()) {
                showSchedulePicker(Habit(id = UUID.randomUUID().toString(), title = title), isNewHabit = true)
            }
        }

        refresh()
    }

    private fun showEditHabitDialog(habit: Habit) {
        val padding = (20 * resources.displayMetrics.density).toInt()
        val input = EditText(requireContext()).apply {
            setText(habit.title)
            setSelection(text.length)
            hint = "Habit name"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            setPadding(padding, padding / 2, padding, padding / 2)
            setTextColor(resources.getColor(com.example.habittracker.R.color.textPrimary, null))
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Edit habit")
            .setView(input)
            .setNegativeButton(com.example.habittracker.R.string.action_cancel, null)
            .setPositiveButton(com.example.habittracker.R.string.action_save, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newTitle = input.text?.toString()?.trim().orEmpty()
                if (newTitle.isBlank()) {
                    input.error = "Enter a habit name"
                    return@setOnClickListener
                }
                val habits = storage.getHabits()
                val index = habits.indexOfFirst { it.id == habit.id }
                if (index >= 0) {
                    habits[index] = habits[index].copy(title = newTitle)
                    storage.saveHabits(habits)
                    refresh()
                    HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                }
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showSchedulePicker(habit: Habit, isNewHabit: Boolean = false) {
        val labels = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val calendarDays = intArrayOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )
        val selected = (habit.scheduledDays ?: HabitScheduleUtils.ALL_DAYS).toMutableSet()
        val checked = BooleanArray(calendarDays.size) { calendarDays[it] in selected }
        AlertDialog.Builder(requireContext())
            .setTitle("Choose habit days")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) selected.add(calendarDays[which]) else selected.remove(calendarDays[which])
            }
            .setNegativeButton(com.example.habittracker.R.string.action_cancel, null)
            .setPositiveButton(com.example.habittracker.R.string.action_save) { _, _ ->
                if (selected.isEmpty()) {
                    android.widget.Toast.makeText(requireContext(), "Select at least one day.", android.widget.Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val habits = storage.getHabits()
                val updated = habit.copy(scheduledDays = selected.toSet())
                if (isNewHabit) habits.add(updated) else {
                    val index = habits.indexOfFirst { it.id == habit.id }
                    if (index < 0) return@setPositiveButton
                    habits[index] = updated
                }
                storage.saveHabits(habits)
                if (isNewHabit) binding.inputHabitTitle.setText("")
                refresh()
                HabitWidgetProvider.sendRefreshBroadcast(requireContext())
            }
            .show()
    }

    private fun promptForNote(habit: Habit, dateKey: String) {
        HabitNoteDialog.show(
            context = requireContext(),
            habitTitle = habit.title,
            initialNote = HabitNoteUtils.noteFor(habit.completionNotes, habit.completedDates, dateKey),
            negativeLabelRes = com.example.habittracker.R.string.action_skip,
            onSave = { text -> saveNote(habit.id, dateKey, text) }
        )
    }

    /** Saves or deletes (blank text) a note without touching the habit's completions. */
    private fun saveNote(habitId: String, dateKey: String, text: String) {
        val habits = storage.getHabits()
        val idx = habits.indexOfFirst { it.id == habitId }
        if (idx < 0) return
        val habit = habits[idx]
        habits[idx] = habit.copy(
            completionNotes = HabitNoteUtils.withNote(
                habit.completionNotes, habit.completedDates, dateKey, text
            )
        )
        storage.saveHabits(habits)
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val habits = storage.getHabits()
        adapter.submitList(habits)
        val today = DateUtils.todayKey()
        val progress = com.example.habittracker.util.HabitProgressUtils.calculate(habits, today)
        val completed = progress.completedHabits
        val percent = progress.percentage
        binding.textProgress.text = "$percent% today"
        binding.textProgressDetail?.text = when {
            habits.isEmpty() -> getString(com.example.habittracker.R.string.habits_progress_empty)
            progress.totalHabits == 0 -> getString(com.example.habittracker.R.string.habits_none_due_today)
            completed == progress.totalHabits -> getString(com.example.habittracker.R.string.habits_progress_complete, completed)
            else -> getString(com.example.habittracker.R.string.habits_progress_remaining, completed, progress.totalHabits)
        }
        binding.textEmptyHabits?.visibility = if (habits.isEmpty()) View.VISIBLE else View.GONE
        binding.recyclerHabits.visibility = if (habits.isEmpty()) View.GONE else View.VISIBLE
        binding.progressBar.progress = percent
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}


