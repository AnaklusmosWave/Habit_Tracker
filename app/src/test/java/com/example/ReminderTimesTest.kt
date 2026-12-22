package com.example

import com.example.data.model.Habit
import com.example.util.ReminderScheduler
import com.example.util.ReminderTimes
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class ReminderTimesTest {
    private val habit = Habit(name = "閱讀", reminderHour = 8, reminderMinute = 15)

    @Test
    fun `legacy reminders retain their time and invalid times are not scheduled`() {
        assertEquals(listOf(LocalTime.of(8, 15)), ReminderTimes.forHabit(habit))
        assertTrue(ReminderTimes.forHabit(habit.copy(reminderHour = 24)).isEmpty())
        val mixed = habit.copy(reminderTimes = "21:15,05:00, 5:00 ,bad,25:15,-1:30,12:60,12:30:00")
        assertEquals(listOf(LocalTime.of(5, 0), LocalTime.of(21, 15)), ReminderTimes.forHabit(mixed))
    }

    @Test
    fun `empty times do not enable an unintended fallback reminder`() {
        val disabled = ReminderTimes.updated(habit, true, emptyList())
        assertFalse(disabled.isReminderEnabled)
        assertEquals(8, disabled.reminderHour)
    }

    @Test
    fun `multiple times round trip sorted with minute precision`() {
        val times = listOf(LocalTime.of(19, 5, 10), LocalTime.MIDNIGHT, LocalTime.of(19, 5))
        val updated = ReminderTimes.updated(habit, true, times)
        assertTrue(updated.isReminderEnabled)
        assertEquals("00:00,19:05", updated.reminderTimes)
        assertEquals(0, updated.reminderHour)
        assertEquals(listOf(LocalTime.MIDNIGHT, LocalTime.of(19, 5)), ReminderTimes.forHabit(updated))
    }

    @Test
    fun `next alarm stays on local wall time over daylight saving`() {
        val now = ZonedDateTime.parse("2026-03-07T08:00:00-05:00[America/New_York]")
        val next = ReminderScheduler.nextTrigger(LocalTime.of(8, 0), now)
        assertEquals(now.plusDays(1), next)
        assertEquals(23 * 3600L, next.toEpochSecond() - now.toEpochSecond())
        assertEquals(now.plusMinutes(1), ReminderScheduler.nextTrigger(LocalTime.of(8, 1), now))
    }
}
