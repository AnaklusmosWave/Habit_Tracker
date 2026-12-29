package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY sortOrder, createdAt, id")
    fun getAllHabits(): Flow<List<Habit>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM habits")
    suspend fun nextOrder(): Int

    @Query("UPDATE habits SET sortOrder = :position WHERE id = :id")
    suspend fun setOrder(id: Int, position: Int)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabitById(id: Int): Habit?

    @Query("SELECT * FROM habits WHERE isReminderEnabled = 1")
    suspend fun enabledReminders(): List<Habit>

    @Insert
    suspend fun insertHabit(habit: Habit): Long

    @Query("UPDATE habits SET name = :name WHERE id = :id")
    suspend fun renameHabit(id: Int, name: String)

    @Update
    suspend fun updateHabit(habit: Habit)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabit(id: Int)

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    @Query("""
        SELECT * FROM check_ins
        WHERE habitId = :id AND dateString >= :start AND dateString < :endExclusive
    """)
    fun visibleDates(id: Int, start: String, endExclusive: String): Flow<List<CheckIn>>

    @Query("SELECT * FROM check_ins WHERE dateString = :date ORDER BY timestamp DESC, habitId")
    fun recordsOn(date: String): Flow<List<CheckIn>>

    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM check_ins
            WHERE habitId = :id AND dateString = :date AND completed = 0
        )
    """)
    fun hasMissedCheckIn(id: Int, date: String): Flow<Boolean>

    @Query("SELECT * FROM check_ins WHERE habitId = :id ORDER BY dateString")
    suspend fun allRecords(id: Int): List<CheckIn>

    @Query("""
        SELECT dateString FROM check_ins
        WHERE habitId = :id AND completed = 1 AND dateString <= :through
        ORDER BY dateString DESC
    """)
    fun history(id: Int, through: String): Flow<List<String>>

    // A late swipe must not overwrite a record or recreate a deleted habit.
    @Query("""
        INSERT OR IGNORE INTO check_ins (habitId, dateString, timestamp, completed)
        SELECT id, :date, :timestamp, :completed FROM habits WHERE id = :id
    """)
    suspend fun addRecord(id: Int, date: String, timestamp: Long, completed: Boolean)

    @Query("""
        UPDATE check_ins SET completed = 1, timestamp = :timestamp
        WHERE habitId = :id AND dateString = :date AND completed = 0
    """)
    suspend fun markCompleted(id: Int, date: String, timestamp: Long)

    @Query("DELETE FROM check_ins WHERE habitId = :id AND dateString = :date AND timestamp = :timestamp")
    suspend fun undoRecord(id: Int, date: String, timestamp: Long)

    @Query("DELETE FROM check_ins WHERE habitId = :id AND dateString = :date")
    suspend fun deleteCheckIn(id: Int, date: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckIns(entries: List<CheckIn>)
}
