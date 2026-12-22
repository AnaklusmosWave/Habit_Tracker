package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.data.local.AppDatabase
import com.example.data.model.CheckIn
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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

    @Test
    fun checkInSwitchHabitsAndKeepDataWhenDismissingClear() {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        waitFor(hasTestTag("today_check_in"))
        val dao = AppDatabase.getDatabase(ui.activity).habitDao()
        val habit = runBlocking { dao.getAllHabits().first().first() }
        runBlocking {
            dao.insertCheckIns(
                (1L..36L).filterNot { it % 5 == 0L || it % 11 == 0L }
                    .map { CheckIn(habit.id, today.minusDays(it).toString()) }
            )
        }
        ui.onNodeWithTag("today_check_in").performClick()
        waitFor(hasText("今日已完成"))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/calendar.png")

        ui.onNodeWithTag("prev_month_button").performClick()
        waitFor(hasTestTag("return_to_today"))
        val previous = month.minusMonths(1)
        ui.onNodeWithText("${previous.year} 年 ${previous.monthValue} 月").assertIsDisplayed()
        ui.onNodeWithTag("return_to_today").performClick()
        waitFor(hasText("今日已完成"))
        ui.onNodeWithText("數據統計").performClick()
        waitFor(hasText("5 天"))
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/statistics.png")

        ui.onNodeWithContentDescription("新增習慣").performClick()
        ui.onNodeWithTag("confirm_add_habit_button").assertIsNotEnabled()
        ui.onNodeWithTag("add_habit_input").performTextInput("閱讀")
        ui.onNodeWithTag("confirm_add_habit_button").performClick()
        waitFor(hasText("今日打卡"))
        ui.onNode(hasText("閱讀") and hasContentDescription("切換習慣")).assertIsDisplayed()
        ui.onNodeWithContentDescription("開啟側欄選單").performClick()
        ui.onNodeWithText(habit.name).performClick()
        waitFor(hasText("今日已完成"))

        ui.onNodeWithTag("settings_center_button").performClick()
        ui.onNodeWithText("深色").performClick()
        ui.onNodeWithTag("developer_mode").performScrollTo().performClick()
        ui.onNodeWithText("刪除所有資料").performScrollTo().performClick()
        ui.onNodeWithTag("dismiss_clear_all").performClick()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.onNodeWithText("今日已完成").assertIsDisplayed()
        assertEquals(2, runBlocking { dao.getAllHabits().first().size })
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/calendar-dark.png")
    }
}
