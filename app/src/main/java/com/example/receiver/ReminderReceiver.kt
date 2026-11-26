package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.util.Log
import com.example.MainActivity
import com.example.data.local.AppDatabase
import com.example.util.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getIntExtra("habit_id", -1)
        val habitName = intent.getStringExtra("habit_name") ?: "習慣打卡"

        Log.d("ReminderReceiver", "Alarm triggered for habitId: $habitId, name: $habitName")

        if (habitId != -1) {
            // Show notification
            showNotification(context, habitId, habitName)

            // Reschedule for tomorrow to keep the reminder active
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getDatabase(context)
                val habit = db.habitDao().getHabitById(habitId)
                if (habit != null && habit.isReminderEnabled) {
                    ReminderScheduler.scheduleReminder(context, habit)
                }
            }
        }
    }

    private fun showNotification(context: Context, habitId: Int, habitName: String) {
        val channelId = "habit_high_priority_channel"
        val notificationId = habitId

        // Create Channel if API 26+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "習慣推送提醒"
            val descriptionText = "提醒您完成今日的打卡任務"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }

        // Open MainActivity when clicked
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            habitId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // Standard system info icon fallback
            .setContentTitle("習慣打卡提醒 🌟")
            .setContentText("記得今天有沒有做「$habitName」呢？點我點擊完成記錄吧！")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            // Check POST_NOTIFICATIONS permission for API 33+ (Handled at runtime in MainActivity, but we try/catch here to prevent crashes)
            notificationManager.notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            Log.e("ReminderReceiver", "Notification missing POST_NOTIFICATIONS permission", e)
        }
    }
}
