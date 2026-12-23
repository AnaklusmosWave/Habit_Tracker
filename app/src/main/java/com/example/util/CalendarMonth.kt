package com.example.util

import java.time.LocalDate
import java.time.YearMonth

/** Complete Sunday–Saturday weeks, including visible days from adjacent months. */
data class CalendarMonth(val month: YearMonth) {
    private val first = month.atDay(1)
    val start: LocalDate = first.minusDays((first.dayOfWeek.value % 7).toLong())
    val endExclusive: LocalDate = month.atEndOfMonth().let { last ->
        last.plusDays(7L - last.dayOfWeek.value % 7)
    }
    val weeks: List<List<LocalDate>> = List(
        ((endExclusive.toEpochDay() - start.toEpochDay()) / 7).toInt()
    ) { week ->
        List(7) { day -> start.plusDays(week * 7L + day) }
    }
}

data class MonthProgress(
    val calendar: CalendarMonth,
    val today: LocalDate,
    val checked: Set<LocalDate>,
    val missed: Set<LocalDate> = emptySet()
) {
    val month = calendar.month
    val count = checked.count { it <= today && YearMonth.from(it) == month }
    val missedCount = missed.count { it <= today && YearMonth.from(it) == month }
    val days = month.lengthOfMonth()
    val rate = count.toFloat() / days
}
