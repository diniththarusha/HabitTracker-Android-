package com.example.habittracker.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Owns the single periodic hydration reminder schedule.
 *
 * Startup uses KEEP so opening the app does not reset the user's next reminder.
 * Explicit setting changes use UPDATE so the existing schedule adopts the new interval.
 */
class HydrationReminderScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun ensureScheduled(intervalMinutes: Int) {
        enqueue(intervalMinutes, ExistingPeriodicWorkPolicy.KEEP)
    }

    fun updateSchedule(intervalMinutes: Int) {
        enqueue(intervalMinutes, ExistingPeriodicWorkPolicy.UPDATE)
    }

    private fun enqueue(intervalMinutes: Int, policy: ExistingPeriodicWorkPolicy) {
        val safeMinutes = HydrationReminderInterval.normalize(intervalMinutes)
        val request = PeriodicWorkRequestBuilder<HydrationWorker>(
            safeMinutes.toLong(), TimeUnit.MINUTES
        ).build()

        workManager.enqueueUniquePeriodicWork(
            HydrationWorker.WORK_NAME,
            policy,
            request
        )
    }
}

object HydrationReminderInterval {
    fun normalize(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    const val MIN_MINUTES = 15
    const val MAX_MINUTES = 480
}
