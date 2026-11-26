package com.example.data.repository

import com.example.data.local.HabitDao
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import kotlinx.coroutines.flow.Flow

class HabitRepository(private val habitDao: HabitDao) {
    val allHabits: Flow<List<Habit>> = habitDao.getAllHabits()

    suspend fun getHabitById(id: Int): Habit? = habitDao.getHabitById(id)

    suspend fun insertHabit(habit: Habit): Long = habitDao.insertHabit(habit)

    suspend fun updateHabit(habit: Habit) = habitDao.updateHabit(habit)

    suspend fun deleteHabit(habit: Habit) = habitDao.deleteHabit(habit)

    fun getCheckIns(habitId: Int): Flow<List<CheckIn>> = habitDao.getCheckInsFlow(habitId)

    suspend fun getCheckInsList(habitId: Int): List<CheckIn> = habitDao.getCheckIns(habitId)

    suspend fun insertCheckIn(checkIn: CheckIn) = habitDao.insertCheckIn(checkIn)

    suspend fun deleteCheckIn(habitId: Int, dateString: String) = habitDao.deleteCheckIn(habitId, dateString)

    suspend fun clearAllData() {
        habitDao.deleteAllCheckIns()
        habitDao.deleteAllHabits()
    }
}
