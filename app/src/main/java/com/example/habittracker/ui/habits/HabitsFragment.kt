package com.example.habittracker.ui.habits

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.model.Habit
import com.example.habittracker.databinding.FragmentHabitsBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitNoteUtils
import com.example.habittracker.widget.HabitWidgetProvider
import java.util.UUID

class HabitsFragment : Fragment() {

    private var _binding: FragmentHabitsBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: PrefsStorage
    private lateinit var adapter: HabitsListAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = PrefsStorage(requireContext())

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
            onHistory = { habit ->
                HabitHistoryDialog(
                    context = requireContext(),
                    habit = habit,
                    loadHabit = { storage.getHabits().firstOrNull { it.id == habit.id } },
                    onNoteChanged = { dateKey, note -> saveNote(habit.id, dateKey, note) }
                ).show()
            },
            onEdit = { habit, newTitle ->
                val habits = storage.getHabits()
                val idx = habits.indexOfFirst { it.id == habit.id }
                if (idx >= 0) {
                    habits[idx] = habits[idx].copy(title = newTitle)
                    storage.saveHabits(habits)
                    refresh()
                    HabitWidgetProvider.sendRefreshBroadcast(requireContext())
                }
            }
        )

        binding.recyclerHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHabits.adapter = adapter

        binding.buttonAddHabit.setOnClickListener {
            val title = binding.inputHabitTitle.text?.toString()?.trim().orEmpty()
            if (title.isNotEmpty()) {
                val habits = storage.getHabits()
                habits.add(Habit(id = UUID.randomUUID().toString(), title = title))
                storage.saveHabits(habits)
                binding.inputHabitTitle.setText("")
                refresh()
                HabitWidgetProvider.sendRefreshBroadcast(requireContext())
            }
        }

        refresh()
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
            completed == habits.size -> getString(com.example.habittracker.R.string.habits_progress_complete, completed)
            else -> getString(com.example.habittracker.R.string.habits_progress_remaining, completed, habits.size)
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


