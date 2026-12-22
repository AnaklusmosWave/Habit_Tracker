package com.example

import com.example.util.CalendarMonth
import com.example.util.MonthProgress
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarTest {
    @Test
    fun `calendar covers exactly the weeks touching each month`() {
        for (year in 1999..2101) for (month in 1..12) {
            val target = YearMonth.of(year, month)
            val calendar = CalendarMonth(target)
            val days = calendar.weeks.flatten()
            assertTrue(calendar.weeks.size in 4..6)
            assertEquals(DayOfWeek.SUNDAY, days.first().dayOfWeek)
            assertEquals(DayOfWeek.SATURDAY, days.last().dayOfWeek)
            assertEquals(target.atDay(1), days.first { YearMonth.from(it) == target })
            assertEquals(target.atEndOfMonth(), days.last { YearMonth.from(it) == target })
            assertEquals(target.lengthOfMonth(), days.count { YearMonth.from(it) == target })
            assertEquals(calendar.endExclusive, days.last().plusDays(1))
            assertTrue(days.zipWithNext().all { (prev, next) -> prev.plusDays(1) == next })
        }
    }

    @Test
    fun `no extra empty weeks for February beginning Sunday`() {
        val february = CalendarMonth(YearMonth.of(2026, 2))
        assertEquals(4, february.weeks.size)
        assertEquals(LocalDate.of(2026, 3, 1), february.endExclusive)
    }

    @Test
    fun `leap month excludes adjacent and legacy future records from progress`() {
        val page = CalendarMonth(YearMonth.of(2024, 2))
        val dates = setOf("2024-01-31", "2024-02-01", "2024-02-28", "2024-02-29", "2024-03-01")
            .map { LocalDate.parse(it) }.toSet()
        val progress = MonthProgress(page, LocalDate.of(2024, 2, 28), dates)
        assertEquals(29, progress.days)
        assertEquals(2, progress.count)
        assertEquals(2 / 29f, progress.rate, .00001f)
        assertEquals(3, progress.copy(today = LocalDate.of(2024, 3, 1)).count)
    }
}
