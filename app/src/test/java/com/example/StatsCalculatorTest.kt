package com.example

import com.example.util.StatsCalculator
import com.example.util.Streaks
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalculatorTest {
    private val today = LocalDate.of(2024, 3, 1)

    @Test
    fun `bad dates are not normalized into real check-ins`() {
        val invalid = listOf("2024-03-02", "2024-02-31", "2024-02-28abc", "2023-02-29", "not-a-date")
        assertEquals(Streaks(), StatsCalculator.calculate(invalid, today))
        assertEquals(Streaks(), StatsCalculator.calculate(emptyList(), today))
    }

    @Test
    fun `today and leap day are consecutive and duplicate dates do not inflate totals`() {
        val dates = listOf("2024-03-05", "2024-03-01", "2024-02-29", "2024-02-29", "2024-02-28")
        assertEquals(Streaks(3, 3, 3), StatsCalculator.calculate(dates, today))
    }

    @Test
    fun `yesterday keeps streak alive while older records count only towards best and total`() {
        val dates = listOf("2024-02-29", "2024-02-28", "2024-01-01", "2023-12-31", "2023-12-30")
        assertEquals(Streaks(2, 3, 5), StatsCalculator.calculate(dates, today))
        assertEquals(Streaks(0, 3, 5), StatsCalculator.calculate(dates, today.plusDays(1)))
    }

    @Test
    fun `single pass matches independent day by day reference across gaps`() {
        val random = Random(2026)
        repeat(150) {
            val entries = List(400) { random.nextInt(4) > 0 }
            val dates = entries.mapIndexedNotNull { index, checked ->
                if (checked) today.minusDays(index.toLong()).toString() else null
            }
            val current = entries.drop(if (entries.first()) 0 else 1).takeWhile { it }.size
            val longest = entries.joinToString("") { if (it) "1" else "0" }.split('0').maxOf(String::length)
            assertEquals(Streaks(current, longest, dates.size), StatsCalculator.calculate(dates, today))
        }
    }
}
