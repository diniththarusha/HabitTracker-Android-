package com.example.habittracker.ui.habits

import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.habittracker.data.model.Habit
import com.example.habittracker.util.HabitCalendarUtils
import com.example.habittracker.util.HabitDayStatus
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

class HabitHistoryDialog(
    private val context: Context,
    private val habit: Habit
) {
    fun show() {
        val selectedMonth = Calendar.getInstance()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val navigation = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val previous = Button(context).apply { text = "‹"; contentDescription = "Previous month" }
        val next = Button(context).apply { text = "›"; contentDescription = "Next month" }
        val monthTitle = TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        }
        navigation.addView(previous, LinearLayout.LayoutParams(dp(48), dp(48)))
        navigation.addView(monthTitle, LinearLayout.LayoutParams(0, dp(48), 1f))
        navigation.addView(next, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(navigation)

        val summary = TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 14f
            setPadding(0, dp(4), 0, dp(12))
        }
        root.addView(summary)

        val weekdays = GridLayout(context).apply { columnCount = 7 }
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
            weekdays.addView(cell(it, true), cellParams())
        }
        root.addView(weekdays)
        val daysGrid = GridLayout(context).apply { columnCount = 7 }
        root.addView(daysGrid)

        val legend = TextView(context).apply {
            text = "✓ Completed     • Missed     Future"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        root.addView(legend)

        fun render() {
            val data = HabitCalendarUtils.summarize(
                selectedMonth.get(Calendar.YEAR),
                selectedMonth.get(Calendar.MONTH),
                habit.completedDates
            )
            monthTitle.text = DateFormatSymbols.getInstance(Locale.getDefault())
                .months[selectedMonth.get(Calendar.MONTH)] + " " + selectedMonth.get(Calendar.YEAR)
            summary.text = context.getString(
                com.example.habittracker.R.string.label_habit_month_summary,
                data.completedDays,
                data.elapsedDays,
                data.completionPercent
            )
            daysGrid.removeAllViews()
            repeat(data.leadingEmptyCells) { daysGrid.addView(cell(""), cellParams()) }
            data.days.forEach { day ->
                val label = when (day.status) {
                    HabitDayStatus.COMPLETED -> "✓\n${day.dayOfMonth}"
                    HabitDayStatus.MISSED -> "•\n${day.dayOfMonth}"
                    HabitDayStatus.FUTURE -> "${day.dayOfMonth}"
                }
                val dayView = cell(label)
                when (day.status) {
                    HabitDayStatus.COMPLETED -> dayView.setBackgroundColor(0xFFDDF3E2.toInt())
                    HabitDayStatus.MISSED -> dayView.setBackgroundColor(0xFFFFE7E7.toInt())
                    HabitDayStatus.FUTURE -> dayView.alpha = 0.45f
                }
                daysGrid.addView(dayView, cellParams())
            }
            previous.isEnabled = selectedMonth.get(Calendar.YEAR) > 1 ||
                selectedMonth.get(Calendar.MONTH) > Calendar.JANUARY
            next.isEnabled = selectedMonth.get(Calendar.YEAR) < 9999 ||
                selectedMonth.get(Calendar.MONTH) < Calendar.DECEMBER
        }

        previous.setOnClickListener { selectedMonth.add(Calendar.MONTH, -1); render() }
        next.setOnClickListener { selectedMonth.add(Calendar.MONTH, 1); render() }
        render()

        AlertDialog.Builder(context)
            .setTitle(context.getString(com.example.habittracker.R.string.title_habit_history, habit.title))
            .setView(root)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun cell(value: String, bold: Boolean = false) = TextView(context).apply {
        text = value
        gravity = Gravity.CENTER
        textSize = 12f
        minHeight = dp(42)
        setPadding(dp(1), dp(2), dp(1), dp(2))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun cellParams() = GridLayout.LayoutParams().apply {
        width = 0
        height = dp(46)
        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
        setMargins(dp(2), dp(2), dp(2), dp(2))
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
