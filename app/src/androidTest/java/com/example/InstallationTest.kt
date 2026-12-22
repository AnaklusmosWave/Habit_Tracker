package com.example

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.receiver.ReminderReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstallationTest {
  @Test
  fun installedAppHasPrivateReminderReceiver() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    assertEquals("com.aistudio.habitcalendar.pqwmsb", context.packageName)
    val component = requireNotNull(Intent(context, ReminderReceiver::class.java).component)
    assertFalse(context.packageManager.getReceiverInfo(component, 0).exported)
  }
}
