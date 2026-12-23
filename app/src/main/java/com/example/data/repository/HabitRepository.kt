package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.HabitText
import com.example.data.local.AppDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import com.example.util.CalendarMonth
import com.example.util.MonthProgress
import com.example.util.ReminderTimes
import com.example.util.StatsCalculator
import com.example.util.Streaks
import com.example.util.parseDay
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class HabitRepository(private val database: AppDatabase) {
    private val dao = database.habitDao()
    val allHabits = dao.getAllHabits().distinctUntilChanged()

    fun progress(id: Int, calendar: CalendarMonth, today: LocalDate): Flow<MonthProgress> =
        dao.visibleDates(id, calendar.start.toString(), calendar.endExclusive.toString())
            .distinctUntilChanged()
            .map { records ->
                val checked = mutableSetOf<LocalDate>()
                val missed = mutableSetOf<LocalDate>()
                for (record in records) {
                    val date = parseDay(record.dateString) ?: continue
                    if (record.completed) checked += date else missed += date
                }
                MonthProgress(calendar, today, checked, missed)
            }
            .flowOn(Dispatchers.Default)

    fun dailyRecords(today: LocalDate) = dao.recordsOn(today.toString()).distinctUntilChanged()

    fun streaks(id: Int, today: LocalDate): Flow<Streaks> =
        dao.history(id, today.toString())
            .distinctUntilChanged()
            .map { StatsCalculator.calculate(it, today) }
            .combine(dailyRecords(today)) { streaks, records ->
                if (records.any { it.habitId == id && !it.completed }) streaks.copy(current = 0)
                else streaks
            }
            .flowOn(Dispatchers.Default)

    suspend fun recordToday(id: Int, completed: Boolean, today: LocalDate = LocalDate.now()) {
        dao.addRecord(id, today.toString(), System.currentTimeMillis(), completed)
    }

    suspend fun undoToday(record: CheckIn, today: LocalDate = LocalDate.now()) {
        if (record.dateString == today.toString()) {
            dao.undoRecord(record.habitId, record.dateString, record.timestamp)
        }
    }

    suspend fun setChecked(id: Int, date: LocalDate, checked: Boolean, today: LocalDate = LocalDate.now()) {
        if (!checked) {
            dao.deleteCheckIn(id, date.toString())
        } else if (date <= today) {
            database.withTransaction {
                val timestamp = System.currentTimeMillis()
                dao.addRecord(id, date.toString(), timestamp, true)
                dao.markCompleted(id, date.toString(), timestamp)
            }
        }
    }

    suspend fun addHabit(name: String): Int = database.withTransaction {
        require(name.isNotBlank())
        dao.insertHabit(Habit(name = name.trim(), sortOrder = dao.nextOrder())).toInt()
    }

    suspend fun reorder(ids: List<Int>) = database.withTransaction {
        ids.forEachIndexed { index, id -> dao.setOrder(id, index) }
    }

    suspend fun exportHabit(id: Int): HabitText = database.withTransaction {
        HabitText(requireNotNull(dao.getHabitById(id)), dao.allRecords(id))
    }

    suspend fun importHabit(data: HabitText): Habit = database.withTransaction {
        val habit = data.habit.copy(id = 0, sortOrder = dao.nextOrder())
        val id = dao.insertHabit(habit).toInt()
        dao.insertCheckIns(data.records.map { it.copy(habitId = id) })
        habit.copy(id = id)
    }

    suspend fun rename(id: Int, name: String) {
        if (name.isNotBlank()) dao.renameHabit(id, name.trim())
    }

    suspend fun updateReminder(id: Int, enabled: Boolean, times: List<LocalTime>): Habit? =
        database.withTransaction {
            val old = dao.getHabitById(id) ?: return@withTransaction null
            dao.updateHabit(ReminderTimes.updated(old, enabled, times))
            old
        }

    suspend fun delete(id: Int): Habit? = database.withTransaction {
        val old = dao.getHabitById(id) ?: return@withTransaction null
        dao.deleteHabit(id)
        old
    }

    // Foreign keys remove check-ins in the same transaction as the parent rows.
    suspend fun clear(): List<Habit> = database.withTransaction {
        val reminders = dao.enabledReminders()
        dao.deleteAllHabits()
        reminders
    }

    /** Append examples in one transaction, never replace the user's habits. */
    suspend fun addExamples(today: LocalDate = LocalDate.now(), random: Random = Random.Default): Int =
        database.withTransaction {
            val examples = listOf(
                "每天喝水 2,000 ml" to 85,
                "閱讀 30 分鐘" to 60,
                "戶外慢跑" to 45,
                "練習寫程式" to 70
            )
            val entries = mutableListOf<CheckIn>()
            val ids = examples.map { (name, chance) ->
                val id = addHabit("範例・$name")
                for (offset in 0L..40L) {
                    if (random.nextInt(100) < chance) {
                        entries += CheckIn(id, today.minusDays(offset).toString())
                    }
                }
                id
            }
            dao.insertCheckIns(entries)
            ids.first()
        }
}
