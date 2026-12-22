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
    @Query("SELECT * FROM habits ORDER BY createdAt, id")
    fun getAllHabits(): Flow<List<Habit>>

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
        SELECT dateString FROM check_ins
        WHERE habitId = :id AND dateString >= :start AND dateString < :endExclusive
    """)
    fun visibleDates(id: Int, start: String, endExclusive: String): Flow<List<String>>

    @Query("""
        SELECT dateString FROM check_ins
        WHERE habitId = :id AND dateString <= :through
        ORDER BY dateString DESC
    """)
    fun history(id: Int, through: String): Flow<List<String>>

    // Set the requested state rather than toggling a potentially stale UI snapshot.
    // The SELECT also makes a late tap after deleting this habit a no-op.
    @Query("""
        INSERT OR IGNORE INTO check_ins (habitId, dateString, timestamp)
        SELECT id, :date, :timestamp FROM habits WHERE id = :id
    """)
    suspend fun addCheckIn(id: Int, date: String, timestamp: Long)

    @Query("DELETE FROM check_ins WHERE habitId = :id AND dateString = :date")
    suspend fun deleteCheckIn(id: Int, date: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckIns(entries: List<CheckIn>)
}
