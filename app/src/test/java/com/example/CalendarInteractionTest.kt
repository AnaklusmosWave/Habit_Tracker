package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.components.HabitCalendarView
import com.example.ui.theme.MyApplicationTheme
import com.example.util.CalendarMonth
import com.example.util.MonthProgress
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh-rTW-w320dp-h480dp-port-xhdpi", sdk = [36])
class CalendarInteractionTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun pastRemovalRequiresConfirmationAndFutureCellsAreDisabled() {
        val day = LocalDate.of(2026, 5, 30)
        val past = day.minusDays(1)
        val changes = mutableListOf<Pair<LocalDate, Boolean>>()
        ui.setContent {
            MyApplicationTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HabitCalendarView(
                        name = "測試很長的習慣名稱也能在窄螢幕中顯示",
                        progress = MonthProgress(CalendarMonth(YearMonth.from(day)), day, setOf(past)),
                        onSwitch = {}, onNavigate = {}, onToday = {},
                        onSetChecked = { date, checked -> changes += date to checked }
                    )
                }
            }
        }
        ui.onNodeWithTag("calendar_day_2026-05-31").performScrollTo().assertIsNotEnabled()
        val cell = ui.onNodeWithTag("calendar_day_$past")
        cell.performScrollTo().performClick()
        ui.onNodeWithTag("dismiss_cancel_check_in_button").performClick()
        assertTrue(changes.isEmpty())
        cell.performClick()
        ui.onNodeWithTag("confirm_cancel_check_in_button").performClick()
        assertEquals(listOf(past to false), changes)
        ui.onNodeWithTag("calendar_day_$day").performClick()
        assertEquals(day to true, changes.last())
    }
}
