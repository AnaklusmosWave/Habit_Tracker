package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "check_ins",
    primaryKeys = ["habitId", "dateString"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId"]), Index(value = ["dateString"])]
)
data class CheckIn(
    val habitId: Int,
    val dateString: String, // Format: "yyyy-MM-dd"
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "1") val completed: Boolean = true
)
