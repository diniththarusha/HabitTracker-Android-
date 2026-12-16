package com.example.habittracker.ui.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.habittracker.R
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.databinding.FragmentDashboardBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitProgressUtils
import com.example.habittracker.util.HabitStreakUtils
import com.example.habittracker.util.MoodInsightsUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.buttonOpenHabits.setOnClickListener { findNavController().navigate(R.id.habitsFragment) }
        binding.buttonLogMood.setOnClickListener { findNavController().navigate(R.id.moodFragment) }
        renderDashboard()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) renderDashboard()
    }

    private fun renderDashboard() {
        val storage = PrefsStorage(requireContext())
        val habits = storage.getHabits()
        val moods = storage.getMoods()
        val today = DateUtils.todayKey()
        val progress = HabitProgressUtils.calculate(habits, today)
        val currentStreak = habits.maxOfOrNull { HabitStreakUtils.calculate(it.completedDates, today).current } ?: 0
        val insights = MoodInsightsUtils.calculate(moods, System.currentTimeMillis())
        binding.textToday.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        binding.textProgressValue.text = getString(R.string.dashboard_progress_value, progress.percentage)
        binding.progressToday.progress = progress.percentage
        binding.textProgressDetail.text = when {
            habits.isEmpty() -> getString(R.string.dashboard_no_habits)
            progress.totalHabits == 0 -> getString(R.string.habits_none_due_today)
            else -> getString(R.string.dashboard_progress_detail, progress.completedHabits, progress.totalHabits)
        }
        binding.textStreakValue.text = getString(R.string.dashboard_streak_value, currentStreak)
        binding.textMoodValue.text = if (insights.checkInCount == 0) getString(R.string.dashboard_mood_empty) else getString(R.string.dashboard_mood_value, insights.checkInCount)
        binding.textMoodAverage.text = insights.averageScore?.let { getString(R.string.dashboard_mood_average, it) } ?: getString(R.string.dashboard_no_average)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}