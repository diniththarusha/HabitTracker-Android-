package com.example.habittracker.ui.mood

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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

class MoodFragment : Fragment() {
    private var _binding: FragmentMoodBinding? = null
    private val binding get() = _binding!!

    private var storage: RoomHabitTrackerRepository? = null
    private var latestMoods: List<MoodEntry> = emptyList()
    private lateinit var adapter: MoodListAdapter
    private var selectedEmoji: String = "🙂"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMoodBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupEmojiPicker()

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
        updateChart(moods)
    }

    private fun updateChart(moods: List<MoodEntry>) {
        val dailyScores = MoodChartUtils.buildDailyScores(
            moods = moods,
            nowMillis = System.currentTimeMillis()
        )

        val entries = dailyScores.mapIndexed { index, score ->
            Entry(index.toFloat(), score)
        }

        val dataSet = LineDataSet(entries, "Mood Score").apply {
            setDrawCircles(true)
            lineWidth = 2f
        }

        val currentBinding = _binding ?: return
        currentBinding.chartMood.data = LineData(dataSet)
        currentBinding.chartMood.xAxis.position = XAxis.XAxisPosition.BOTTOM
        currentBinding.chartMood.axisRight.isEnabled = false
        currentBinding.chartMood.description.isEnabled = false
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
