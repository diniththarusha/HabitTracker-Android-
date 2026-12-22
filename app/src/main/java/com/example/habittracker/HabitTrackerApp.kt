package com.example.habittracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.work.HydrationReminderScheduler

class HabitTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        applySavedTheme()
        createHydrationChannel()
        ensureHydrationReminderScheduled()
    }

    private fun applySavedTheme() {
        val mode = when (PrefsStorage(this).getThemeMode()) {
            PrefsStorage.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            PrefsStorage.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    private fun ensureHydrationReminderScheduled() {
        val intervalMinutes = PrefsStorage(this).getHydrationIntervalMinutes()
        HydrationReminderScheduler(this).ensureScheduled(intervalMinutes)
    }

    private fun createHydrationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                HYDRATION_CHANNEL_ID,
                "Hydration Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders to drink water at your chosen interval"
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val HYDRATION_CHANNEL_ID = "hydration_reminders"
    }
}
