package com.example.util

import com.example.data.model.Habit
import java.time.LocalTime

object ReminderTimes {
    fun forHabit(habit: Habit): List<LocalTime> {
        if (habit.reminderTimes.isBlank()) {
            return listOfNotNull(validTime(habit.reminderHour, habit.reminderMinute))
        }
        return habit.reminderTimes.split(',').mapNotNull { text ->
            val parts = text.trim().split(':')
            if (parts.size != 2) return@mapNotNull null
            validTime(parts[0].toIntOrNull(), parts[1].toIntOrNull())
        }.distinct().sorted()
    }

    private fun validTime(hour: Int?, minute: Int?): LocalTime? =
        if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            LocalTime.of(hour, minute)
        } else null

    fun updated(habit: Habit, enabled: Boolean, times: List<LocalTime>): Habit {
        val ordered = times.map { LocalTime.of(it.hour, it.minute) }.distinct().sorted()
        val first = ordered.firstOrNull()
        return habit.copy(
            isReminderEnabled = enabled && first != null,
            reminderTimes = ordered.joinToString(","),
            reminderHour = first?.hour ?: habit.reminderHour,
            reminderMinute = first?.minute ?: habit.reminderMinute
        )
    }
}
