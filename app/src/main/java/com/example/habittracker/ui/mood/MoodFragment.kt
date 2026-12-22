package com.example.habittracker.ui.mood

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.LinearLayout
import androidx.core.view.setPadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.habittracker.data.room.RoomHabitTrackerRepository
import com.example.habittracker.data.room.RoomRepositoryProvider
import kotlinx.coroutines.launch
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.habittracker.data.model.MoodEntry
import com.example.habittracker.databinding.FragmentMoodBinding
import com.example.habittracker.util.MoodChartUtils
import com.example.habittracker.util.MoodSummaryUtils
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import java.util.UUID
import java.util.Calendar
import java.text.DateFormatSymbols
import java.util.Locale

class MoodFragment : Fragment() {
    private var _binding: FragmentMoodBinding? = null
    private val binding get() = _binding!!

    private var storage: RoomHabitTrackerRepository? = null
    private var latestMoods: List<MoodEntry> = emptyList()
    private lateinit var adapter: MoodListAdapter
    private var selectedEmoji: String = "🙂"
    private val selectedMonth: Calendar = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMoodBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupEmojiPicker()
        requireNotNull(binding.buttonPreviousMonth).setOnClickListener { selectedMonth.add(Calendar.MONTH, -1); renderMonthCalendar(); updateChart(latestMoods) }
        requireNotNull(binding.buttonNextMonth).setOnClickListener {
            val now = Calendar.getInstance()
            if (selectedMonth.get(Calendar.YEAR) < now.get(Calendar.YEAR) ||
                (selectedMonth.get(Calendar.YEAR) == now.get(Calendar.YEAR) && selectedMonth.get(Calendar.MONTH) < now.get(Calendar.MONTH))) {
                selectedMonth.add(Calendar.MONTH, 1)
                renderMonthCalendar()
                updateChart(latestMoods)
            }
        }

        adapter = MoodListAdapter()
        binding.recyclerMoods.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerMoods.adapter = adapter

        binding.buttonLogMood.setOnClickListener {
            val note = binding.inputNote.text?.toString().orEmpty()
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val repository = getRepository()
                    repository.saveMood(
                        MoodEntry(
                            id = UUID.randomUUID().toString(),
                            timestampMillis = System.currentTimeMillis(),
                            emoji = selectedEmoji,
                            note = note
                        )
                    )
                    _binding?.inputNote?.setText("")
                    refresh()
                } catch (error: Exception) {
                    showStorageError(error)
                }
            }
        }

        binding.buttonShareSummary.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val summary = buildWeeklySummary()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, summary)
                    }
                    startActivity(Intent.createChooser(intent, getString(com.example.habittracker.R.string.share_title)))
                } catch (error: Exception) {
                    showStorageError(error)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                storage = RoomRepositoryProvider.get(requireContext())
                refresh()
            } catch (error: Exception) {
                showStorageError(error)
            }
        }
    }

    private suspend fun getRepository(): RoomHabitTrackerRepository =
        storage ?: RoomRepositoryProvider.get(requireContext()).also { storage = it }

    private fun showStorageError(error: Exception) {
        if (_binding == null || !isAdded) return
        android.widget.Toast.makeText(
            requireContext(),
            "Unable to access saved mood entries. Your existing data has been preserved.",
            android.widget.Toast.LENGTH_LONG
        ).show()
        android.util.Log.e("MoodFragment", "Room operation failed", error)
    }

    private fun setupEmojiPicker() {
        val emojis = listOf("😀","🙂","😐","🙁","😢","😡","😴","😌","🤒","🤗")
        binding.emojiContainer.removeAllViews()
        emojis.forEach { emoji ->
            val tv = TextView(requireContext()).apply {
                text = emoji
                textSize = 24f
                gravity = android.view.Gravity.CENTER
                setPadding(resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_emoji_padding))
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_emoji_size),
                    resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_emoji_size)
                ).apply {
                    marginEnd = resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_emoji_spacing)
                }
                contentDescription = getString(com.example.habittracker.R.string.select_mood_accessibility, emoji)
                isSelected = emoji == selectedEmoji
                setBackgroundResource(
                    if (isSelected) com.example.habittracker.R.drawable.bg_mood_selected
                    else com.example.habittracker.R.drawable.bg_mood_unselected
                )
                setOnClickListener {
                    selectedEmoji = emoji
                    updateEmojiSelection()
                }
            }
            binding.emojiContainer.addView(tv)
        }
        updateEmojiSelection()
    }

    private fun updateEmojiSelection() {
        for (index in 0 until binding.emojiContainer.childCount) {
            val item = binding.emojiContainer.getChildAt(index) as? TextView ?: continue
            val selected = item.text.toString() == selectedEmoji
            item.isSelected = selected
            item.setBackgroundResource(
                if (selected) com.example.habittracker.R.drawable.bg_mood_selected
                else com.example.habittracker.R.drawable.bg_mood_unselected
            )
            item.contentDescription = getString(
                com.example.habittracker.R.string.select_mood_accessibility,
                item.text
            ) + if (selected) ", selected" else ""
        }
    }

    private suspend fun refresh() {
        val moods = getRepository().getMoods().sortedByDescending { it.timestampMillis }
        latestMoods = moods
        val currentBinding = _binding ?: return
        adapter.submitList(moods)
        currentBinding.textEmptyMoods.visibility = if (moods.isEmpty()) View.VISIBLE else View.GONE
        currentBinding.recyclerMoods.visibility = if (moods.isEmpty()) View.GONE else View.VISIBLE
        val insights = com.example.habittracker.util.MoodInsightsUtils.calculate(
            moods = moods,
            nowMillis = System.currentTimeMillis()
        )
        currentBinding.textMoodInsights.text = if (insights.checkInCount == 0) {
            getString(com.example.habittracker.R.string.mood_insights_empty)
        } else {
            getString(
                com.example.habittracker.R.string.mood_insights_summary,
                insights.checkInCount,
                insights.averageScore,
                insights.mostFrequentEmoji
            )
        }
        renderMonthCalendar()
        updateChart(moods)
    }

    private fun renderMonthCalendar() {
        val year = selectedMonth.get(Calendar.YEAR)
        val month = selectedMonth.get(Calendar.MONTH)
        val analytics = com.example.habittracker.util.MoodMonthlyAnalyticsUtils.calculate(latestMoods, year, month)
        val currentBinding = _binding ?: return
        requireNotNull(currentBinding.textMonthTitle).text = java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(selectedMonth.time)
        val now = Calendar.getInstance()
        requireNotNull(currentBinding.buttonNextMonth).isEnabled =
            year < now.get(Calendar.YEAR) || (year == now.get(Calendar.YEAR) && month < now.get(Calendar.MONTH))
        requireNotNull(currentBinding.textMonthSummary).text = if (analytics.checkInCount == 0) {
            getString(com.example.habittracker.R.string.mood_month_empty)
        } else {
            getString(com.example.habittracker.R.string.mood_month_summary,
                analytics.checkInCount, analytics.daysWithCheckIns,
                analytics.averageScore ?: 0f, analytics.mostFrequentEmoji.orEmpty())
        }
        val grid = requireNotNull(currentBinding.moodCalendarGrid)
        grid.removeAllViews()
        val weekdays = DateFormatSymbols.getInstance(Locale.getDefault()).shortWeekdays
        val header = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
        repeat(7) { offset ->
            val dayIndex = (selectedMonth.firstDayOfWeek - 1 + offset) % 7 + 1
            header.addView(TextView(requireContext()).apply {
                text = weekdays[dayIndex].take(2)
                gravity = android.view.Gravity.CENTER
                textSize = 11f
                setTextColor(resources.getColor(com.example.habittracker.R.color.textSecondary, null))
                layoutParams = LinearLayout.LayoutParams(0, resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_calendar_cell_height), 1f)
            })
        }
        grid.addView(header)
        analytics.calendarCells.chunked(7).forEach { week ->
            val row = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
            week.forEach { cell ->
                val day = cell.dayOfMonth
                row.addView(TextView(requireContext()).apply {
                    text = if (day == null) "" else if (cell.checkInCount > 0) "$day\n•" else day.toString()
                    gravity = android.view.Gravity.CENTER
                    textSize = 13f
                    setTextColor(resources.getColor(com.example.habittracker.R.color.textPrimary, null))
                    contentDescription = day?.let {
                        if (cell.checkInCount > 0) getString(com.example.habittracker.R.string.mood_calendar_day_logged, it, cell.checkInCount)
                        else getString(com.example.habittracker.R.string.mood_calendar_day_empty, it)
                    }
                    if (day != null && cell.checkInCount > 0) setBackgroundResource(com.example.habittracker.R.drawable.bg_mood_selected)
                    layoutParams = LinearLayout.LayoutParams(0, resources.getDimensionPixelSize(com.example.habittracker.R.dimen.mood_calendar_cell_height), 1f).apply { setMargins(2, 2, 2, 2) }
                })
            }
            grid.addView(row)
        }
    }

    private fun updateChart(moods: List<MoodEntry>) {
        val analytics = com.example.habittracker.util.MoodMonthlyAnalyticsUtils.calculate(
            moods, selectedMonth.get(Calendar.YEAR), selectedMonth.get(Calendar.MONTH)
        )
        val entries = analytics.dailySummaries.values.sortedBy { it.dayOfMonth }
            .map { Entry(it.dayOfMonth.toFloat(), it.averageScore) }
        val dataSet = LineDataSet(entries, "Average mood").apply {
            setDrawCircles(true)
            setDrawValues(false)
            lineWidth = 2f
        }
        val currentBinding = _binding ?: return
        currentBinding.chartMood.data = LineData(dataSet)
        currentBinding.chartMood.xAxis.position = XAxis.XAxisPosition.BOTTOM
        currentBinding.chartMood.xAxis.axisMinimum = 1f
        currentBinding.chartMood.xAxis.axisMaximum = selectedMonth.getActualMaximum(Calendar.DAY_OF_MONTH).toFloat()
        currentBinding.chartMood.xAxis.granularity = 1f
        currentBinding.chartMood.axisLeft.axisMinimum = 1f
        currentBinding.chartMood.axisLeft.axisMaximum = 5f
        currentBinding.chartMood.axisRight.isEnabled = false
        currentBinding.chartMood.description.isEnabled = false
        currentBinding.chartMood.legend.isEnabled = false
        currentBinding.chartMood.invalidate()
    }

    private suspend fun buildWeeklySummary(): String {
        val moods = MoodSummaryUtils.recentEntries(
            moods = latestMoods,
            nowMillis = System.currentTimeMillis()
        )
        val lines = moods.map { "${it.emoji} - ${it.note}".trim() }
        return "My week in moods:\n" + lines.joinToString("\n")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
