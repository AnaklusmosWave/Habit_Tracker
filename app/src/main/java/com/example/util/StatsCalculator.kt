package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object StatsCalculator {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun calculateCurrentStreak(dateStrings: List<String>): Int {
        if (dateStrings.isEmpty()) return 0
        val sortedDates = dateStrings.mapNotNull { parseDate(it) }.distinct().sortedDescending()
        if (sortedDates.isEmpty()) return 0

        val today = Calendar.getInstance().apply { resetTime() }
        val yesterday = Calendar.getInstance().apply {
            resetTime()
            add(Calendar.DAY_OF_YEAR, -1)
        }

        val firstCheckIn = Calendar.getInstance().apply {
            time = sortedDates.first()
            resetTime()
        }

        // Streak is only active if checked in today or yesterday
        val isCheckedToday = today.timeInMillis == firstCheckIn.timeInMillis
        val isCheckedYesterday = yesterday.timeInMillis == firstCheckIn.timeInMillis

        if (!isCheckedToday && !isCheckedYesterday) {
            return 0
        }

        var streak = 1
        val currentDay = Calendar.getInstance().apply {
            time = firstCheckIn.time
            resetTime()
        }

        for (i in 1 until sortedDates.size) {
            val prevCheckIn = Calendar.getInstance().apply {
                time = sortedDates[i]
                resetTime()
            }
            
            // Subtract one day from active date tracker
            currentDay.add(Calendar.DAY_OF_YEAR, -1)
            
            if (currentDay.timeInMillis == prevCheckIn.timeInMillis) {
                streak++
            } else {
                break
            }
        }
        return streak
    }

    fun calculateMaxStreak(dateStrings: List<String>): Int {
        if (dateStrings.isEmpty()) return 0
        val sortedDates = dateStrings.mapNotNull { parseDate(it) }.distinct().sorted()
        if (sortedDates.isEmpty()) return 0

        var maxStreak = 1
        var currentStreak = 1
        val currentDay = Calendar.getInstance().apply {
            time = sortedDates.first()
            resetTime()
        }

        for (i in 1 until sortedDates.size) {
            val nextCheckIn = Calendar.getInstance().apply {
                time = sortedDates[i]
                resetTime()
            }

            // Check if nextCheckIn is exactly 1 day after currentDay
            val nextDay = Calendar.getInstance().apply {
                time = currentDay.time
                add(Calendar.DAY_OF_YEAR, 1)
                resetTime()
            }

            if (nextDay.timeInMillis == nextCheckIn.timeInMillis) {
                currentStreak++
            } else if (nextCheckIn.timeInMillis > nextDay.timeInMillis) {
                currentStreak = 1
            }
            
            if (currentStreak > maxStreak) {
                maxStreak = currentStreak
            }
            currentDay.time = nextCheckIn.time
        }
        return Math.max(maxStreak, currentStreak)
    }

    private fun parseDate(dateStr: String): Date? {
        return try {
            dateFormat.parse(dateStr)
        } catch (e: Exception) {
            null
        }
    }

    private fun Calendar.resetTime() {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}
