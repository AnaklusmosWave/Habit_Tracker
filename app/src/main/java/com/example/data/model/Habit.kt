package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderTimes: String = "",
    val isReminderEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
