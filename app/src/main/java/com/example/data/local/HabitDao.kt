package com.example.data.local

import androidx.room.*
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY createdAt ASC")
    fun getAllHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getHabitById(id: Int): Habit?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    @Query("SELECT * FROM check_ins WHERE habitId = :habitId")
    fun getCheckInsFlow(habitId: Int): Flow<List<CheckIn>>

    @Query("SELECT * FROM check_ins WHERE habitId = :habitId")
    suspend fun getCheckIns(habitId: Int): List<CheckIn>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckIn(checkIn: CheckIn)

    @Query("DELETE FROM check_ins WHERE habitId = :habitId AND dateString = :dateString")
    suspend fun deleteCheckIn(habitId: Int, dateString: String)

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    @Query("DELETE FROM check_ins")
    suspend fun deleteAllCheckIns()
}
