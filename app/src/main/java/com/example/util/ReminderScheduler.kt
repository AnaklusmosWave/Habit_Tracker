package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.model.Habit
import com.example.receiver.ReminderReceiver
import java.util.Calendar

object ReminderScheduler {
    fun parseReminderTimes(habit: Habit): List<Pair<Int, Int>> {
        if (habit.reminderTimes.isBlank()) {
            return listOf(Pair(habit.reminderHour, habit.reminderMinute))
        }
        return habit.reminderTimes.split(",")
            .mapNotNull {
                val parts = it.trim().split(":")
                if (parts.size == 2) {
                    val h = parts[0].toIntOrNull()
                    val m = parts[1].toIntOrNull()
                    if (h != null && m != null && h in 0..23 && m in 0..59) {
                        Pair(h, m)
                    } else null
                } else null
            }
    }

    fun scheduleReminder(context: Context, habit: Habit) {
        // First cancel any existing/previous ones to avoid orphaned alarms
        cancelReminder(context, habit)

        if (!habit.isReminderEnabled) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val times = parseReminderTimes(habit)

        for (time in times) {
            val hour = time.first
            val minute = time.second

            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("habit_id", habit.id)
                putExtra("habit_name", habit.name)
                putExtra("reminder_hour", hour)
                putExtra("reminder_minute", minute)
            }

            // Generate unique and deterministic request code for this habit and time
            val requestCode = habit.id * 10000 + (hour * 100 + minute)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                timeInMillis = System.currentTimeMillis()
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // If time is already in past for today, schedule for tomorrow
            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }

            Log.d("ReminderScheduler", "Scheduling alarm for habit: ${habit.name} at: ${calendar.time} with requestCode: $requestCode")

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } catch (e: Exception) {
                Log.e("ReminderScheduler", "Failed to schedule alarm", e)
            }
        }
    }

    fun cancelReminder(context: Context, habit: Habit) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val times = parseReminderTimes(habit)

        for (time in times) {
            val hour = time.first
            val minute = time.second
            val requestCode = habit.id * 10000 + (hour * 100 + minute)

            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )

            if (pendingIntent != null) {
                Log.d("ReminderScheduler", "Canceling reminder for habit: ${habit.name}, requestCode: $requestCode")
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        // Also always try to cancel the old default fallback request code (just habit.id)
        val oldIntent = Intent(context, ReminderReceiver::class.java)
        val oldPendingIntent = PendingIntent.getBroadcast(
            context,
            habit.id,
            oldIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (oldPendingIntent != null) {
            Log.d("ReminderScheduler", "Canceling old default reminder for habit: ${habit.name}, requestCode: ${habit.id}")
            alarmManager.cancel(oldPendingIntent)
            oldPendingIntent.cancel()
        }
    }
}
