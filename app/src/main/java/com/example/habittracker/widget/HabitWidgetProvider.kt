package com.example.habittracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.habittracker.MainActivity
import com.example.habittracker.R
import com.example.habittracker.data.room.RoomRepositoryProvider
import com.example.habittracker.util.DateUtils
import com.example.habittracker.util.HabitScheduleUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HabitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HabitWidgetProvider::class.java))
            updateWidgetsAsync(context, manager, ids)
        }
    }

    private fun updateWidgetsAsync(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        if (ids.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = RoomRepositoryProvider.get(context)
                val habits = repository.getHabits()
                val today = DateUtils.todayKey()
                val dueToday = habits.filter { HabitScheduleUtils.isDueOn(it, today) }
                val completed = dueToday.count { it.completedDates.contains(today) }
                val percent = if (dueToday.isEmpty()) 100 else (completed * 100) / dueToday.size

                ids.forEach { appWidgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_habit)
                    views.setTextViewText(R.id.text_percentage, "$percent%")
                    val launchIntent = Intent(context, MainActivity::class.java)
                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        launchIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                    manager.updateAppWidget(appWidgetId, views)
                }
            } catch (_: Exception) {
                // Leave the last successfully rendered widget content in place on data errors.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.habittracker.widget.REFRESH"

        fun sendRefreshBroadcast(context: Context) {
            val intent = Intent(context, HabitWidgetProvider::class.java).apply { action = ACTION_REFRESH }
            context.sendBroadcast(intent)
        }
    }
}
