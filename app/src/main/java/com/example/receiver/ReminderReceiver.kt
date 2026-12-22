package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.util.ReminderScheduler
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED -> ReminderScheduler.restore(app)
                    else -> {
                        val id = intent.getIntExtra(ReminderScheduler.HABIT_ID, -1)
                        val hour = intent.getIntExtra(ReminderScheduler.HOUR, -1)
                        val minute = intent.getIntExtra(ReminderScheduler.MINUTE, -1)
                        if (id > 0 && hour in 0..23 && minute in 0..59) {
                            ReminderScheduler.deliver(app, id, LocalTime.of(hour, minute))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ReminderReceiver", "Could not process reminder: ${e.javaClass.simpleName}")
            } finally {
                result.finish()
            }
        }
    }
}
