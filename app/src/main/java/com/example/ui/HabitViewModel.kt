package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import com.example.data.repository.HabitRepository
import com.example.util.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class HabitViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: HabitRepository

    val allHabits: StateFlow<List<Habit>>
    val selectedHabitId = MutableStateFlow<Int?>(null)

    val selectedHabit: StateFlow<Habit?>
    val checkIns: StateFlow<List<CheckIn>>

    val selectedYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val selectedMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH)) // 0 to 11

    init {
        val database = AppDatabase.getDatabase(application)
        repository = HabitRepository(database.habitDao())

        // Load all habits and initialize base setup
        allHabits = repository.allHabits
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        // Keep track ofSelected Habit
        selectedHabit = selectedHabitId
            .flatMapLatest { id ->
                if (id == null) {
                    flowOf(null)
                } else {
                    allHabits.map { list -> list.find { it.id == id } }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null
            )

        // Flow of check-ins for the active habit
        checkIns = selectedHabitId
            .flatMapLatest { id ->
                if (id == null) {
                    flowOf(emptyList())
                } else {
                    repository.getCheckIns(id)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        // Initialize default core habit if empty
        viewModelScope.launch {
            val list = repository.allHabits.first()
            if (list.isEmpty()) {
                val defaultId = repository.insertHabit(
                    Habit(name = "每日喝水 2k CC 💧")
                )
                selectedHabitId.value = defaultId.toInt()
            } else {
                if (selectedHabitId.value == null) {
                    selectedHabitId.value = list.first().id
                }
                if (list.size > 1) {
                    val defaultHabit = list.find { it.name.startsWith("新習慣，從今天開始") }
                    if (defaultHabit != null) {
                        repository.deleteHabit(defaultHabit)
                        if (selectedHabitId.value == defaultHabit.id) {
                            selectedHabitId.value = list.firstOrNull { it.id != defaultHabit.id }?.id
                        }
                    }
                }
            }
        }
    }

    fun selectHabit(id: Int) {
        selectedHabitId.value = id
    }

    fun toggleCheckIn(dateString: String) {
        val habitId = selectedHabitId.value ?: return
        viewModelScope.launch {
            val list = checkIns.value
            val isChecked = list.any { it.dateString == dateString }
            if (isChecked) {
                repository.deleteCheckIn(habitId, dateString)
            } else {
                repository.insertCheckIn(CheckIn(habitId, dateString))
            }
        }
    }

    fun renameActiveHabit(newName: String) {
        val habit = selectedHabit.value ?: return
        if (newName.isBlank()) return
        viewModelScope.launch {
            val updated = habit.copy(name = newName)
            repository.updateHabit(updated)
            
            // Re-schedule alarm with the new name if enabled
            if (updated.isReminderEnabled) {
                ReminderScheduler.scheduleReminder(getApplication(), updated)
            }
        }
    }

    fun updateReminder(enabled: Boolean, reminderTimesString: String) {
        val habit = selectedHabit.value ?: return
        viewModelScope.launch {
            // First cancel existing reminder alarms based on current (old) habit state
            ReminderScheduler.cancelReminder(getApplication(), habit)

            val firstTime = reminderTimesString.split(",").firstOrNull { it.isNotBlank() } ?: "20:00"
            val parts = firstTime.trim().split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 20
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

            val updated = habit.copy(
                isReminderEnabled = enabled,
                reminderTimes = reminderTimesString,
                reminderHour = hour,
                reminderMinute = minute
            )
            repository.updateHabit(updated)

            if (enabled) {
                ReminderScheduler.scheduleReminder(getApplication(), updated)
            }
        }
    }

    fun addNewHabit(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = repository.insertHabit(Habit(name = name))
            selectedHabitId.value = newId.toInt()
            
            // Clean up default/placeholder habit if a new habit is set
            val list = allHabits.value
            val defaultHabit = list.find { it.name.startsWith("新習慣，從今天開始") }
            if (defaultHabit != null) {
                repository.deleteHabit(defaultHabit)
            }
        }
    }

    fun deleteCurrentHabit() {
        val habit = selectedHabit.value ?: return
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(getApplication(), habit)
            repository.deleteHabit(habit)
            
            val remnants = allHabits.value.filter { it.id != habit.id }
            if (remnants.isNotEmpty()) {
                selectedHabitId.value = remnants.first().id
            } else {
                // If there is none left, initialization in init block or here will create a default
                val defaultId = repository.insertHabit(
                    Habit(name = "每日閱讀 📚")
                )
                selectedHabitId.value = defaultId.toInt()
            }
        }
    }

    fun navigateMonth(delta: Int) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, selectedYear.value)
        cal.set(Calendar.MONTH, selectedMonth.value)
        cal.add(Calendar.MONTH, delta)
        selectedYear.value = cal.get(Calendar.YEAR)
        selectedMonth.value = cal.get(Calendar.MONTH)
    }

    fun generateMockData() {
        viewModelScope.launch {
            repository.clearAllData()

            val habitsToCreate = listOf(
                "早起喝溫水 2000cc 溫水 🥛",
                "每天閱讀 30 分鐘 📚",
                "戶外慢跑與心肺健身 🏃‍♂️",
                "完成程式開發與維護 💻"
            )

            var firstInsertedId: Int? = null

            for ((index, name) in habitsToCreate.withIndex()) {
                val habitIdLong = repository.insertHabit(Habit(name = name))
                val habitId = habitIdLong.toInt()
                if (firstInsertedId == null) {
                    firstInsertedId = habitId
                }

                val probability = when (index) {
                    0 -> 0.85
                    1 -> 0.60
                    2 -> 0.45
                    else -> 0.70
                }

                for (dayOffset in 0..40) {
                    val tempCal = Calendar.getInstance()
                    tempCal.add(Calendar.DAY_OF_YEAR, -dayOffset)
                    if (Math.random() < probability) {
                        val year = tempCal.get(Calendar.YEAR)
                        val month = tempCal.get(Calendar.MONTH) + 1
                        val day = tempCal.get(Calendar.DAY_OF_MONTH)
                        val dateString = String.format("%04d-%02d-%02d", year, month, day)
                        repository.insertCheckIn(CheckIn(habitId = habitId, dateString = dateString))
                    }
                }
            }

            if (firstInsertedId != null) {
                selectedHabitId.value = firstInsertedId
            }
        }
    }

    fun clearAllDataAndReset() {
        viewModelScope.launch {
            for (habit in allHabits.value) {
                ReminderScheduler.cancelReminder(getApplication(), habit)
            }
            repository.clearAllData()
            val defaultId = repository.insertHabit(Habit(name = "新習慣，從今天開始！ 🌱"))
            selectedHabitId.value = defaultId.toInt()
        }
    }
}
