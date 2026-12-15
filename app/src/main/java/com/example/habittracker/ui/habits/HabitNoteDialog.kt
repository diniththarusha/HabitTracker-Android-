package com.example.habittracker.ui.habits

import android.app.AlertDialog
import android.content.Context
import android.text.InputFilter
import android.widget.EditText
import android.widget.FrameLayout
import com.example.habittracker.R
import com.example.habittracker.util.HabitNoteUtils

/**
 * Small editor for a single completion note. Saving a blank note removes it; the optional
 * [onDelete] adds an explicit Delete button for existing notes.
 */
object HabitNoteDialog {
    fun show(
        context: Context,
        habitTitle: String,
        initialNote: String?,
        negativeLabelRes: Int = R.string.action_cancel,
        onDelete: (() -> Unit)? = null,
        onSave: (String) -> Unit
    ) {
        val padding = (20 * context.resources.displayMetrics.density).toInt()
        val input = EditText(context).apply {
            setText(initialNote.orEmpty())
            setSelection(text.length)
            hint = context.getString(R.string.hint_completion_note)
            filters = arrayOf(InputFilter.LengthFilter(HabitNoteUtils.MAX_NOTE_LENGTH))
            minLines = 2
            maxLines = 6
        }
        val container = FrameLayout(context).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }
        val builder = AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.title_completion_note, habitTitle))
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ -> onSave(input.text.toString()) }
            .setNegativeButton(negativeLabelRes, null)
        if (onDelete != null) {
            builder.setNeutralButton(R.string.action_delete) { _, _ -> onDelete() }
        }
        builder.show()
    }
}
