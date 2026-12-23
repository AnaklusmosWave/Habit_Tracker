package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.data.local.AppDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh-rTW-w393dp-h852dp-port-xhdpi", sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HabitAppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        ui.waitUntil(timeoutMillis = 10_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    @After
    fun resetTestData() {
        // The Robolectric sandbox retains the process-wide Room singleton across tests.
        val dao = AppDatabase.getDatabase(ui.activity).habitDao()
        runBlocking {
            dao.deleteAllHabits()
            dao.insertHabit(Habit(name = "每天喝水 2L 💧"))
        }
    }

    @Test
    fun checkInSwitchHabitsAndKeepDataWhenDismissingClear() {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val todayCell = "calendar_day_$today"
        waitFor(hasTestTag(todayCell))
        ui.onNodeWithTag("today_check_in").assertDoesNotExist()
        ui.onNodeWithContentDescription("切換習慣").assertDoesNotExist()
        val dao = AppDatabase.getDatabase(ui.activity).habitDao()
        val habit = runBlocking { dao.getAllHabits().first().first() }
        runBlocking {
            dao.insertCheckIns(
                (1L..36L).filterNot { it % 5 == 0L || it % 11 == 0L }
                    .map { CheckIn(habit.id, today.minusDays(it).toString()) }
            )
        }
        ui.onNodeWithTag(todayCell).performClick()
        waitFor(hasTestTag(todayCell) and hasStateDescription("已打卡"))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/calendar.png")

        ui.onNodeWithTag("prev_month_button").performClick()
        waitFor(hasTestTag("return_to_today"))
        val previous = month.minusMonths(1)
        ui.onNodeWithText("${previous.year} 年 ${previous.monthValue} 月").assertIsDisplayed()
        ui.onNodeWithTag("return_to_today").performClick()
        waitFor(hasTestTag(todayCell) and hasStateDescription("已打卡"))
        ui.onNodeWithText("數據統計").performClick()
        waitFor(hasText("5 天"))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/statistics.png")

        ui.onNodeWithContentDescription("新增習慣").performClick()
        ui.onNodeWithTag("import_habit").assertIsDisplayed()
        ui.onNodeWithTag("confirm_add_habit_button").assertIsNotEnabled()
        ui.onNodeWithTag("add_habit_input").performTextInput("閱讀")
        ui.onNodeWithTag("confirm_add_habit_button").performClick()
        waitFor(hasTestTag(todayCell) and hasStateDescription("未打卡"))
        ui.onNode(hasText("閱讀") and hasAnyAncestor(hasTestTag("habit_pages"))).assertHasNoClickAction()
        ui.onNodeWithContentDescription("開啟側欄選單").performClick()
        ui.onNodeWithText(habit.name).performClick()
        waitFor(hasTestTag(todayCell) and hasStateDescription("已打卡"))

        ui.onNodeWithTag("settings_center_button").performClick()
        ui.onNodeWithText("深色").performClick()
        ui.onNodeWithTag("developer_mode").performScrollTo().performClick()
        ui.onNodeWithText("刪除所有資料").performScrollTo().performClick()
        ui.onNodeWithTag("dismiss_clear_all").performClick()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithTag(todayCell).assert(hasStateDescription("已打卡"))
        assertEquals(2, runBlocking { dao.getAllHabits().first().size })
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/calendar-dark.png")
    }

    @Test
    fun exportAndImportThroughDocumentPickers() {
        waitFor(hasTestTag("habit_pages"))
        val dao = AppDatabase.getDatabase(ui.activity).habitDao()
        val original = runBlocking { dao.getAllHabits().first().single() }
        val day = LocalDate.now().toString()
        runBlocking { dao.addRecord(original.id, day, 123L, false) }
        val uri = Uri.parse("content://test.documents/habit.txt")
        val data = ByteArrayOutputStream()
        val resolver = shadowOf(ui.activity.contentResolver)
        resolver.registerOutputStream(uri, data)
        val activity = shadowOf(ui.activity)
        ui.onNodeWithText("項目設定").performClick()
        ui.onNodeWithTag("export_habit").performScrollTo().performClick()
        ui.runOnIdle {
            val create = activity.nextStartedActivityForResult.intent
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, create.action)
            assertEquals("${original.name}.txt", create.getStringExtra(Intent.EXTRA_TITLE))
            activity.receiveResult(create, Activity.RESULT_OK, Intent().setData(uri))
        }
        waitFor(hasText("已輸出習慣資料"))
        resolver.registerInputStream(uri, data.toByteArray().inputStream())
        ui.onNodeWithTag("habit_settings_add_other_button").performScrollTo().performClick()
        ui.onNodeWithTag("import_habit").performClick()
        ui.runOnIdle {
            val open = activity.nextStartedActivityForResult.intent
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, open.action)
            activity.receiveResult(open, Activity.RESULT_OK, Intent().setData(uri))
        }
        waitFor(hasTestTag("calendar_day_$day") and hasStateDescription("未完成"))
        val habits = runBlocking { dao.getAllHabits().first() }
        assertEquals(listOf(original.name, original.name), habits.map { it.name })
        assertEquals(2, runBlocking { dao.recordsOn(day).first().size })
    }

    @Test
    fun reorderThenSwipeNotesAndSwipeOutsideToChangePage() {
        val today = LocalDate.now()
        waitFor(hasTestTag("habit_pages"))
        val dao = AppDatabase.getDatabase(ui.activity).habitDao()
        val first = runBlocking { dao.getAllHabits().first().first() }
        val second = runBlocking { dao.insertHabit(Habit(name = "閱讀 30 分鐘", sortOrder = 1)).toInt() }
        ui.onNodeWithContentDescription("開啟側欄選單").performClick()
        waitFor(hasText("閱讀 30 分鐘"))
        ui.onNodeWithContentDescription("設定習慣排序").performClick()
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/sorting.png")
        ui.onNodeWithTag("drag_habit_$second").performTouchInput {
            swipe(center, center - Offset(0f, height * 1.35f))
        }
        ui.waitUntil(10_000) { runBlocking { dao.getAllHabits().first().first().id == second } }
        ui.onNodeWithText("完成").performClick()
        ui.onNode(hasText(first.name) and hasClickAction()).performClick()
        ui.onNodeWithTag("habit_pages").performTouchInput { swipeRight() }
        waitFor(hasTestTag("daily_note"))
        ui.onNodeWithTag("daily_note").assert(hasAnyDescendant(hasText("閱讀 30 分鐘")))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/daily.png")
        ui.onNodeWithTag("daily_note").performTouchInput { swipeLeft() }
        waitFor(hasText("已記錄 1 / 2 項"))
        ui.onNodeWithTag("daily_note").performTouchInput { swipeRight() }
        waitFor(hasText("今天都記錄好了"))
        val records = runBlocking { dao.recordsOn(today.toString()).first() }
        assertEquals(mapOf(second to true, first.id to false), records.associate { it.habitId to it.completed })
        ui.onNodeWithText("復原上一筆").performClick()
        waitFor(hasTestTag("daily_note"))
        ui.onNodeWithTag("habit_pages").performTouchInput { swipe(percentOffset(.9f, .08f), percentOffset(.1f, .08f)) }
        waitFor(hasTestTag("calendar_day_$today"))
        ui.onNodeWithTag("calendar_day_$today").assert(hasStateDescription("未打卡"))
        ui.onNodeWithText("每日打卡").performClick()
        ui.onNodeWithTag("daily_note").performTouchInput { swipeRight() }
        waitFor(hasText("今天都記錄好了"))
        ui.onNodeWithText("月曆打卡").performClick()
        waitFor(hasTestTag("calendar_day_$today") and hasStateDescription("未完成"))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/calendar-missed.png")
        ui.onNodeWithTag("calendar_day_$today").performClick()
        waitFor(hasTestTag("calendar_day_$today") and hasStateDescription("已打卡"))
        ui.onNodeWithTag("habit_pages").performTouchInput { swipeLeft() }
        waitFor(hasText("歷來打卡紀錄"))
        ui.onNodeWithText("項目設定").performClick()
        ui.onNodeWithTag("export_habit").performScrollTo().assertIsEnabled()
    }
}
