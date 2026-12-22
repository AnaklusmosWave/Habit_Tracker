package com.example

import android.Manifest
import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.data.local.AppDatabase
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh-rTW-w360dp-h740dp-port-xhdpi", sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HabitSettingsTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        ui.waitUntil(timeoutMillis = 10_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun reminderAndPendingRenameSurviveNavigationAndRecreation() {
        val app = ui.activity.application
        val dao = AppDatabase.getDatabase(app).habitDao()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        waitFor(hasTestTag("today_check_in"))
        ui.onNodeWithText("項目設定").performClick()
        ui.onNodeWithTag("habit_settings_rename_input").performTextReplacement("每日散步")
        ui.onNodeWithText("提醒設定").performClick()
        ui.onNodeWithTag("reminder_active_switch").performClick()
        waitFor(hasText("20:00"))
        // Drive the ViewModel's delayed save on Android's paused main looper,
        // which is independent of Compose's test frame clock.
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS)
        waitFor(hasText("每日散步"))
        val habit = runBlocking { dao.enabledReminders().single() }
        assertEquals("每日散步", habit.name)
        assertEquals("20:00", habit.reminderTimes)
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/reminders.png")

        ui.activityRule.scenario.recreate()
        waitFor(hasTestTag("reminder_active_switch"))
        ui.onNodeWithTag("reminder_active_switch").assertIsOn().performClick()
        waitFor(hasTestTag("reminder_active_switch") and isOff())
        assertTrue(runBlocking { dao.enabledReminders().isEmpty() })
        ui.onNodeWithText("項目設定").performClick()
        ui.onNodeWithTag("habit_settings_delete_button").performScrollTo().performClick()
        ui.onNodeWithTag("confirm_delete_habit_button").performClick()
        waitFor(hasText("從一個小目標開始"))
        ui.activityRule.scenario.recreate()
        waitFor(hasText("從一個小目標開始"))
        ui.onNodeWithText("新增習慣").performClick()
        ui.onNodeWithTag("add_habit_input").performTextInput("重新開始")
        ui.onNodeWithTag("confirm_add_habit_button").performClick()
        waitFor(hasTestTag("today_check_in"))
    }
}
