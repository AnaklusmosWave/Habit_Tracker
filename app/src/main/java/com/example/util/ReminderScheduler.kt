package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.model.Habit
import com.example.receiver.ReminderReceiver
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object ReminderScheduler {
    const val HABIT_ID = "habit_id"
    const val HOUR = "reminder_hour"
    const val MINUTE = "reminder_minute"

    // A broadcast and a settings edit can arrive together. Always read the latest
    // saved schedule inside this lock, rather than applying a stale UI snapshot.
    private val lock = Mutex()

    suspend fun refresh(context: Context, previous: Habit) = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = AppDatabase.getDatabase(context).habitDao().getHabitById(previous.id)
            val times = current?.takeIf { it.isReminderEnabled }?.let(ReminderTimes::forHabit).orEmpty()
            for (time in ReminderTimes.forHabit(previous) - times.toSet()) {
                pendingAlarm(context, previous.id, time, PendingIntent.FLAG_NO_CREATE)?.let {
                    context.getSystemService(AlarmManager::class.java).cancel(it)
                    it.cancel()
                }
            }
            if (times.isEmpty()) ReminderNotifications.cancel(context, previous.id)
            times.forEach { schedule(context, previous.id, it) }
        }
    }

    suspend fun restore(context: Context) = lock.withLock {
        val enabled = AppDatabase.getDatabase(context).habitDao().enabledReminders()
        for (habit in enabled) {
            for (time in ReminderTimes.forHabit(habit)) schedule(context, habit.id, time)
        }
    }

    suspend fun deliver(context: Context, id: Int, time: LocalTime) = lock.withLock {
        val habit = AppDatabase.getDatabase(context).habitDao().getHabitById(id) ?: return@withLock
        if (!habit.isReminderEnabled || time !in ReminderTimes.forHabit(habit)) return@withLock

        // Reschedule just this slot: cancelling the whole day can swallow another
        // reminder that Android has batched into the same delivery window.
        schedule(context, id, time)
        ReminderNotifications.show(context, habit)
    }

    internal fun nextTrigger(time: LocalTime, now: ZonedDateTime): ZonedDateTime {
        val today = now.toLocalDate()
        val candidate = today.atTime(time).atZone(now.zone)
        return if (candidate > now) candidate else today.plusDays(1).atTime(time).atZone(now.zone)
    }

    private fun schedule(context: Context, id: Int, time: LocalTime) {
        val alarm = pendingAlarm(context, id, time, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val trigger = nextTrigger(time, ZonedDateTime.now())
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, trigger.toInstant().toEpochMilli(), alarm
        )
    }

    private fun pendingAlarm(context: Context, id: Int, time: LocalTime, flag: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(HABIT_ID, id)
            .putExtra(HOUR, time.hour)
            .putExtra(MINUTE, time.minute)
        // Keep the identity used by existing installations so updates replace old alarms.
        val requestCode = id * 10_000 + time.hour * 100 + time.minute
        return PendingIntent.getBroadcast(context, requestCode, intent, flag or PendingIntent.FLAG_IMMUTABLE)
    }
}
