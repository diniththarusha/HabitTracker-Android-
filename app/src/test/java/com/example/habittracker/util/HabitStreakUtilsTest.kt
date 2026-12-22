package com.example.habittracker.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone
import java.util.Calendar

class HabitStreakUtilsTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val today = "2026-12-15"

    @Test
    fun emptyHistory_returnsZeroStreaks() {
        assertEquals(HabitStreak(0, 0), HabitStreakUtils.calculate(emptySet(), today, utc))
    }

    @Test
    fun consecutiveThroughToday_countsCurrentAndLongest() {
        val result = HabitStreakUtils.calculate(
            setOf("2026-12-13", "2026-12-14", today),
            today,
            utc
        )
        assertEquals(HabitStreak(3, 3), result)
    }

    @Test
    fun incompleteToday_keepsStreakAliveThroughYesterday() {
        val result = HabitStreakUtils.calculate(
            setOf("2026-12-13", "2026-12-14"),
            today,
            utc
        )
        assertEquals(HabitStreak(2, 2), result)
    }

    @Test
    fun missedYesterday_breaksCurrentButPreservesLongest() {
        val result = HabitStreakUtils.calculate(
            setOf("2026-12-10", "2026-12-11", "2026-12-15"),
            today,
            utc
        )
        assertEquals(HabitStreak(1, 2), result)
    }

    @Test
    fun oldConsecutiveRunIsNotCurrentStreak() {
        val result = HabitStreakUtils.calculate(
            setOf("2026-12-08", "2026-12-09", "2026-12-10"),
            today,
            utc
        )
        assertEquals(HabitStreak(0, 3), result)
    }

    @Test
    fun duplicateDatesDoNotInflateStreak() {
        val result = HabitStreakUtils.calculate(
            listOf("2026-12-14", "2026-12-14", today).toSet(),
            today,
            utc
        )
        assertEquals(HabitStreak(2, 2), result)
    }

    @Test
    fun invalidDateKeysAreIgnored() {
        val result = HabitStreakUtils.calculate(
            setOf("2026-02-30", "not-a-date", "2026-12-14", today),
            today,
            utc
        )
        assertEquals(HabitStreak(2, 2), result)
    }

    @Test
    fun handlesDaylightSavingBoundaryUsingCalendarDays() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        val result = HabitStreakUtils.calculate(
            setOf("2026-03-07", "2026-03-08", "2026-03-09"),
            "2026-03-09",
            newYork
        )
        assertEquals(HabitStreak(3, 3), result)
    }

    @Test
    fun scheduledStreakIgnoresRestDays() {
        val result = HabitStreakUtils.calculateScheduled(
            setOf("2026-12-14", "2026-12-16"),
            "2026-12-16",
            setOf(Calendar.MONDAY, Calendar.WEDNESDAY),
            utc
        )
        assertEquals(HabitStreak(2, 2), result)
    }

    @Test
    fun missedScheduledOccurrenceBreaksCurrentStreak() {
        val result = HabitStreakUtils.calculateScheduled(
            setOf("2026-12-09", "2026-12-14"),
            "2026-12-16",
            setOf(Calendar.MONDAY, Calendar.WEDNESDAY),
            utc
        )
        assertEquals(HabitStreak(1, 1), result)
    }

    @Test
    fun pendingDueTodayKeepsPreviousScheduledStreakAlive() {
        val result = HabitStreakUtils.calculateScheduled(
            setOf("2026-12-14"),
            "2026-12-16",
            setOf(Calendar.MONDAY, Calendar.WEDNESDAY),
            utc
        )
        assertEquals(HabitStreak(1, 1), result)
    }

    @Test
    fun emptyScheduleReturnsZeroWithoutSearchingForever() {
        assertEquals(
            HabitStreak(0, 0),
            HabitStreakUtils.calculateScheduled(setOf(today), today, emptySet(), utc)
        )
    }

    @Test
    fun invalidScheduleDaysReturnZero() {
        assertEquals(
            HabitStreak(0, 0),
            HabitStreakUtils.calculateScheduled(setOf(today), today, setOf(99), utc)
        )
    }

    @Test
    fun invalidTodayKey_returnsZeroStreaks() {
        assertEquals(
            HabitStreak(0, 0),
            HabitStreakUtils.calculate(setOf(today), "2026-02-30", utc)
        )
    }
}
