package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.HabitRepository
import com.example.util.ReminderScheduler
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderSchedulerTest {
    @Test
    fun restoresAllTimesAndIgnoresStaleBroadcasts() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
        val repository = HabitRepository(AppDatabase.getDatabase(app))
        val id = repository.addHabit("散步")
        val morning = LocalTime.of(7, 0)
        val evening = LocalTime.of(20, 30)
        repository.updateReminder(id, true, listOf(morning, evening))
        repeat(2) { ReminderScheduler.restore(app) }
        assertEquals(2, alarms.scheduledAlarms.size)

        repository.rename(id, "快走")
        ReminderScheduler.deliver(app, id, morning)
        assertEquals(2, alarms.scheduledAlarms.size)
        val message = requireNotNull(notifications.getNotification(id))
        assertTrue(message.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("快走"))
        val tap = shadowOf(message.contentIntent).savedIntent
        assertEquals(id, tap.getIntExtra(ReminderScheduler.HABIT_ID, -1))
        assertEquals(MainActivity::class.java.name, tap.component?.className)

        val old = repository.updateReminder(id, true, listOf(evening))!!
        ReminderScheduler.refresh(app, old)
        assertEquals(1, alarms.scheduledAlarms.size)
        app.getSystemService(NotificationManager::class.java).cancel(id)
        ReminderScheduler.deliver(app, id, morning)
        assertNull(notifications.getNotification(id))
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ReminderScheduler.deliver(app, id, evening)
        assertNull(notifications.getNotification(id))
        assertEquals(1, alarms.scheduledAlarms.size)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val removed = repository.delete(id)!!
        ReminderScheduler.refresh(app, removed)
        ReminderScheduler.deliver(app, id, evening)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertNull(notifications.getNotification(id))
    }
}
