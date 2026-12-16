package com.example.habittracker.ui.habits

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.habittracker.R
import com.example.habittracker.data.model.Habit
import com.example.habittracker.databinding.ItemHabitBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitStreakUtils
import com.example.habittracker.util.HabitScheduleUtils

class HabitsListAdapter(
    private val onToggleToday: (Habit) -> Unit,
    private val onDelete: (Habit) -> Unit,
    private val onEdit: (Habit, String) -> Unit,
    private val onHistory: (Habit) -> Unit,
    private val onSchedule: (Habit) -> Unit
) : ListAdapter<Habit, HabitsListAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<Habit>() {
        override fun areItemsTheSame(oldItem: Habit, newItem: Habit) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Habit, newItem: Habit) = oldItem == newItem
    }

    inner class VH(val binding: ItemHabitBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemHabitBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        holder.binding.textTitle.text = item.title
        val today = DateUtils.todayKey()
        val isDueToday = HabitScheduleUtils.isDueOn(item, today)
        holder.binding.checkboxToday.isChecked = item.completedDates.contains(today)
        holder.binding.checkboxToday.isEnabled = isDueToday
        holder.binding.textSchedule.text = HabitScheduleUtils.labelFor(item.scheduledDays)
        holder.binding.textSchedule.alpha = if (isDueToday) 1f else 0.65f

        val streak = HabitStreakUtils.calculate(
            completedDates = item.completedDates,
            todayKey = DateUtils.todayKey()
        )
        holder.binding.textStreak.text = holder.itemView.context.getString(
            R.string.label_habit_streak,
            streak.current,
            streak.longest
        )

        holder.binding.checkboxToday.setOnClickListener { if (isDueToday) onToggleToday(item) }
        holder.binding.buttonSchedule.setOnClickListener { onSchedule(item) }
        holder.binding.buttonDelete.setOnClickListener { onDelete(item) }
        holder.binding.buttonHistory.setOnClickListener { onHistory(item) }
        holder.binding.buttonEdit.setOnClickListener {
            val newTitle = holder.binding.editTitle.text?.toString()?.trim().orEmpty()
            if (newTitle.isNotEmpty() && newTitle != item.title) {
                onEdit(item, newTitle)
            }
        }
    }
}
