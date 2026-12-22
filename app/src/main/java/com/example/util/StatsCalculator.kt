package com.example.util

import java.time.LocalDate
import java.time.format.DateTimeParseException

data class Streaks(val current: Int = 0, val longest: Int = 0, val total: Int = 0)

object StatsCalculator {
    // Room reads the composite primary key in descending date order. Compute both
    // streaks in a single pass with no sorting or per-day Calendar allocations.
    fun calculate(datesDescending: Iterable<String>, today: LocalDate): Streaks {
        val todayDay = today.toEpochDay()
        var previous: Long? = null
        var run = 0
        var current = 0
        var longest = 0
        var total = 0
        for (value in datesDescending) {
            val day = parseDay(value)?.toEpochDay() ?: continue
            if (day > todayDay || day == previous) continue
            run = if (previous == day + 1) run + 1 else 1
            // A streak ending yesterday stays active until today's check-in.
            val lastDayOfRun = day + run - 1
            if (lastDayOfRun >= todayDay - 1) current = run
            longest = maxOf(longest, run)
            previous = day
            total++
        }
        return Streaks(current, longest, total)
    }
}

internal fun parseDay(value: String): LocalDate? = try {
    LocalDate.parse(value)
} catch (_: DateTimeParseException) {
    null
}
