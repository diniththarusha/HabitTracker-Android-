package com.example.habittracker.work

import org.junit.Assert.assertEquals
import org.junit.Test

class HydrationReminderIntervalTest {
    @Test fun keepsIntervalsWithinAndroidPeriodicWorkLimits() {
        assertEquals(15, HydrationReminderInterval.normalize(1))
        assertEquals(15, HydrationReminderInterval.normalize(15))
        assertEquals(120, HydrationReminderInterval.normalize(120))
        assertEquals(480, HydrationReminderInterval.normalize(480))
        assertEquals(480, HydrationReminderInterval.normalize(999))
    }
}
