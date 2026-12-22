package com.example.habittracker.ui.habits

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.room.RoomHabitTrackerRepository
import com.example.habittracker.data.room.RoomRepositoryProvider
import com.example.habittracker.databinding.FragmentHabitsBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitNoteUtils
import com.example.habittracker.util.HabitProgressUtils
import com.example.habittracker.util.HabitScheduleUtils
import com.example.habittracker.widget.HabitWidgetProvider
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

class HabitsFragment : Fragment() {
    private var _binding: FragmentHabitsBinding? = null
    private val binding get() = _binding!!
    private var storage: RoomHabitTrackerRepository? = null
    private var latestHabits: List<Habit> = emptyList()
    private lateinit var adapter: HabitsListAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = HabitsListAdapter(
            onToggleToday = ::toggleToday,
            onDelete = ::deleteHabit,
            onSchedule = { showSchedulePicker(it) },
            onHistory = ::showHistory,
            onEdit = ::showEditHabitDialog
        )
        binding.recyclerHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHabits.adapter = adapter
        binding.buttonAddHabit.setOnClickListener {
            val title = binding.inputHabitTitle.text?.toString()?.trim().orEmpty()
            if (title.isNotEmpty()) {
                showSchedulePicker(Habit(id = UUID.randomUUID().toString(), title = title), true)
            } else {
                binding.inputHabitTitle.error = getString(com.example.habittracker.R.string.hint_add_habit)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { getRepository() }
                .onSuccess { refresh() }
                .onFailure { showStorageError(it) }
        }
    }

    private suspend fun getRepository(): RoomHabitTrackerRepository =
        storage ?: RoomRepositoryProvider.get(requireContext()).also { storage = it }

    private fun toggleToday(habit: Habit) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val today = DateUtils.todayKey()
                val updated = getRepository().toggleHabitCompletion(habit.id, today) ?: return@launch
                refresh()
                HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                if (updated.completedDates.contains(today)) promptForNote(updated, today)
            } catch (error: Exception) {
                showStorageError(error)
            }
        }
    }

    private fun deleteHabit(habit: Habit) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                getRepository().deleteHabit(habit.id)
                refresh()
                HabitWidgetProvider.sendRefreshBroadcast(requireContext())
            } catch (error: Exception) {
                showStorageError(error)
            }
        }
    }

    private fun showHistory(habit: Habit) {
        HabitHistoryDialog(
            context = requireContext(),
            habit = habit,
            loadHabit = { latestHabits.firstOrNull { it.id == habit.id } },
            onNoteChanged = { dateKey, note -> saveNote(habit.id, dateKey, note) }
        ).show()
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
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        getRepository().updateHabit(habit.id) { it.copy(title = newTitle) }
                        refresh()
                        HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                        dialog.dismiss()
                    } catch (error: Exception) {
                        showStorageError(error)
                    }
                }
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
                    Toast.makeText(requireContext(), "Select at least one day.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        val updated = habit.copy(scheduledDays = selected.toSet())
                        if (isNewHabit) getRepository().saveHabit(updated)
                        else getRepository().updateHabit(habit.id) { current ->
                            current.copy(scheduledDays = selected.toSet())
                        }
                        if (isNewHabit) binding.inputHabitTitle.setText("")
                        refresh()
                        HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                    } catch (error: Exception) {
                        showStorageError(error)
                    }
                }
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

    private fun saveNote(habitId: String, dateKey: String, text: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                getRepository().setHabitCompletionNote(habitId, dateKey, text)
                refresh()
            } catch (error: Exception) {
                showStorageError(error)
            }
        }
    }

    private suspend fun refresh() {
        val habits = getRepository().getHabits()
        latestHabits = habits
        val currentBinding = _binding ?: return
        adapter.submitList(habits)
        val progress = HabitProgressUtils.calculate(habits, DateUtils.todayKey())
        currentBinding.textProgress.text = "${progress.percentage}% today"
        currentBinding.textProgressDetail?.text = when {
            habits.isEmpty() -> getString(com.example.habittracker.R.string.habits_progress_empty)
            progress.totalHabits == 0 -> getString(com.example.habittracker.R.string.habits_none_due_today)
            progress.completedHabits == progress.totalHabits ->
                getString(com.example.habittracker.R.string.habits_progress_complete, progress.completedHabits)
            else -> getString(
                com.example.habittracker.R.string.habits_progress_remaining,
                progress.completedHabits,
                progress.totalHabits
            )
        }
        currentBinding.textEmptyHabits?.visibility = if (habits.isEmpty()) View.VISIBLE else View.GONE
        currentBinding.recyclerHabits.visibility = if (habits.isEmpty()) View.GONE else View.VISIBLE
        currentBinding.progressBar.progress = progress.percentage
    }

    private fun showStorageError(error: Throwable) {
        if (_binding == null || !isAdded) return
        android.util.Log.e("HabitsFragment", "Room operation failed", error)
        Toast.makeText(
            requireContext(),
            "Unable to access your saved habits. Your existing data has been preserved.",
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
