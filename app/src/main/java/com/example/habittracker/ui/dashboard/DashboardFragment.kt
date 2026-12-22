package com.example.habittracker.ui.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.view.Gravity
import android.util.TypedValue
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.habittracker.data.model.Habit
import com.example.habittracker.data.model.MoodEntry
import com.example.habittracker.data.room.RoomRepositoryProvider
import kotlinx.coroutines.launch
import androidx.navigation.fragment.findNavController
import com.example.habittracker.R
import com.example.habittracker.databinding.FragmentDashboardBinding
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitProgressUtils
import com.example.habittracker.util.HabitAchievementUtils
import com.example.habittracker.util.HabitStreakUtils
import com.example.habittracker.util.HabitWeeklyAnalytics
import com.example.habittracker.util.HabitMonthlyAnalytics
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
        loadDashboard()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) loadDashboard()
    }

    private fun loadDashboard() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val repository = RoomRepositoryProvider.get(requireContext())
                val habits = repository.getHabits()
                val moods = repository.getMoods()
                if (_binding != null) renderDashboard(habits, moods)
            } catch (error: Exception) {
                if (_binding != null && isAdded) {
                    android.util.Log.e("DashboardFragment", "Unable to load dashboard data", error)
                    android.widget.Toast.makeText(
                        requireContext(),
                        "Unable to load your dashboard data. Your saved data has been preserved.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun renderDashboard(habits: List<Habit>, moods: List<MoodEntry>) {
        val today = DateUtils.todayKey()
        val progress = HabitProgressUtils.calculate(habits, today)
        val streaks = habits.map { HabitStreakUtils.calculate(it.completedDates, today) }
        val currentStreak = streaks.maxOfOrNull { it.current } ?: 0
        val bestStreak = streaks.maxOfOrNull { it.longest } ?: 0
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
        binding.textMoodFavorite.text = insights.mostFrequentEmoji?.let {
            getString(R.string.dashboard_mood_favorite, it)
        } ?: getString(R.string.dashboard_mood_favorite_empty)
        binding.textStreakDetail.text = getString(R.string.dashboard_streak_best, bestStreak)
        binding.progressToday.contentDescription = getString(
            R.string.dashboard_progress_accessibility, progress.percentage
        )
        val weekly = HabitWeeklyAnalytics.calculate(habits, today)
        binding.textWeeklySummary.text = if (weekly.dueDays == 0) {
            getString(R.string.dashboard_weekly_empty)
        } else {
            getString(R.string.dashboard_weekly_summary, weekly.consistencyPercentage, weekly.completedDays, weekly.dueDays)
        }
        val monthly = HabitMonthlyAnalytics.calculate(habits, today)
        binding.textMonthlySummary.text = if (monthly.dueCount == 0) {
            getString(R.string.dashboard_monthly_empty)
        } else {
            getString(R.string.dashboard_monthly_summary, monthly.completionPercentage, monthly.completedCount, monthly.dueCount, monthly.activeDays)
        }
        binding.textMonthlyBest.text = monthly.bestHabitTitle?.let {
            getString(R.string.dashboard_monthly_best, it, monthly.bestHabitPercentage)
        } ?: getString(R.string.dashboard_monthly_no_best)
        val achievements = HabitAchievementUtils.calculate(habits, today)
        val unlockedCount = achievements.count { it.unlocked }
        binding.textAchievementSummary.text = getString(R.string.dashboard_achievements_summary, unlockedCount, achievements.size)
        binding.achievementsContainer.removeAllViews()
        achievements.forEach { achievement ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val vertical = (8 * resources.displayMetrics.density).toInt()
                setPadding(0, vertical, 0, vertical)
            }
            val icon = TextView(requireContext()).apply {
                text = achievement.icon
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            }
            row.addView(icon, LinearLayout.LayoutParams((42 * resources.displayMetrics.density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
            val details = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
            val title = TextView(requireContext()).apply {
                text = achievement.title
                setTextColor(resources.getColor(R.color.textPrimary, requireContext().theme))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            details.addView(title)
            val description = TextView(requireContext()).apply {
                text = achievement.description
                setTextColor(resources.getColor(R.color.textSecondary, requireContext().theme))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            details.addView(description)
            val progressText = TextView(requireContext()).apply {
                text = if (achievement.unlocked) getString(R.string.dashboard_achievement_unlocked)
                    else getString(R.string.dashboard_achievement_progress, achievement.progress, achievement.target)
                setTextColor(resources.getColor(if (achievement.unlocked) R.color.colorPrimary else R.color.textSecondary, requireContext().theme))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            }
            details.addView(progressText)
            row.addView(details, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            binding.achievementsContainer.addView(row)
        }
        binding.weeklyBarsContainer.removeAllViews()
        weekly.days.forEach { day ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val vertical = (7 * resources.displayMetrics.density).toInt()
                setPadding(0, vertical, 0, vertical)
            }
            val dayLabel = TextView(requireContext()).apply {
                text = day.dayLabel
                setTextColor(resources.getColor(R.color.textSecondary, requireContext().theme))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            row.addView(dayLabel, LinearLayout.LayoutParams((38 * resources.displayMetrics.density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
            val bar = ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                this.progress = day.percentage
                progressTintList = android.content.res.ColorStateList.valueOf(resources.getColor(R.color.colorPrimary, requireContext().theme))
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(resources.getColor(R.color.progressTrack, requireContext().theme))
                isIndeterminate = false
            }
            val barParams = LinearLayout.LayoutParams(0, (7 * resources.displayMetrics.density).toInt(), 1f).apply {
                marginStart = (8 * resources.displayMetrics.density).toInt()
                marginEnd = (10 * resources.displayMetrics.density).toInt()
            }
            row.addView(bar, barParams)
            val count = TextView(requireContext()).apply {
                text = if (day.dueCount == 0) getString(R.string.dashboard_weekly_rest) else "${day.completedCount}/${day.dueCount}"
                setTextColor(resources.getColor(R.color.textSecondary, requireContext().theme))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                gravity = Gravity.END
            }
            row.addView(count, LinearLayout.LayoutParams((68 * resources.displayMetrics.density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
            binding.weeklyBarsContainer.addView(row)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}