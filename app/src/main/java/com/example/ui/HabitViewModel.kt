package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.data.HabitText
import com.example.data.local.AppDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import com.example.data.repository.HabitRepository
import com.example.util.CalendarMonth
import com.example.util.MonthProgress
import com.example.util.ReminderNotifications
import com.example.util.ReminderScheduler
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class Section { Daily, Calendar, Stats, Reminders, Habit, Settings }

sealed interface HabitState {
    data object Loading : HabitState
    data object Failed : HabitState
    data object Empty : HabitState
    data class Ready(
        val habits: List<Habit>,
        val habit: Habit,
        val progress: MonthProgress,
        val todayRecords: List<CheckIn>
    ) : HabitState
}

@OptIn(ExperimentalCoroutinesApi::class)
class HabitViewModel(application: Application, private val saved: SavedStateHandle) :
    AndroidViewModel(application) {
    private val repository = HabitRepository(AppDatabase.getDatabase(application))
    private val selectedId = saved.getStateFlow<Int?>("selectedHabit", null)
    private val monthOverride = saved.getStateFlow<String?>("calendarMonth", null)
    private val today = MutableStateFlow(LocalDate.now())
    private val reload = MutableStateFlow(0)
    private val writes = Mutex()
    private val pendingRenames = mutableMapOf<Int, Job>()
    private val notices = Channel<String>(Channel.BUFFERED)
    val messages = notices.receiveAsFlow()
    val section = saved.getStateFlow("section", Section.Calendar)

    // Publish the habit and its matching calendar together. A delayed query for
    // the previous habit must never drive a tap on the newly selected one.
    val state: StateFlow<HabitState> = reload.flatMapLatest {
        combine(repository.allHabits, selectedId, monthOverride, today) { habits, id, selectedMonth, day ->
            val active = habits.find { it.id == id } ?: habits.firstOrNull()
            if (active == null) {
                flowOf<HabitState>(HabitState.Empty)
            } else {
                val month = selectedMonth?.let(YearMonth::parse) ?: YearMonth.from(day)
                combine(repository.progress(active.id, CalendarMonth(month), day), repository.dailyRecords(day)) {
                    progress, records -> HabitState.Ready(habits, active, progress, records)
                }
            }
        }.flatMapLatest { it }.catch { emit(HabitState.Failed) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitState.Loading)

    // Only the statistics page subscribes to all-time history.
    fun streaks(id: Int, day: LocalDate) = repository.streaks(id, day).catch {
        notices.trySend("無法讀取歷來紀錄，請重新開啟統計頁")
    }

    fun retry() { reload.value++ }

    fun refreshDate() { today.value = LocalDate.now() }

    fun show(section: Section) { saved["section"] = section }

    fun selectHabit(id: Int) {
        saved["selectedHabit"] = id
        show(Section.Calendar)
    }

    fun navigateMonth(delta: Int) {
        val present = YearMonth.from(today.value)
        val current = monthOverride.value?.let(YearMonth::parse) ?: present
        val target = current.plusMonths(delta.toLong())
        if (target.year in 1..9999) saved["calendarMonth"] = target.takeUnless { it == present }?.toString()
    }

    fun goToToday() {
        refreshDate()
        saved["calendarMonth"] = null
    }

    fun setChecked(id: Int, day: LocalDate, checked: Boolean) = write {
        repository.setChecked(id, day, checked)
    }

    fun recordToday(id: Int, day: LocalDate, completed: Boolean) = write {
        refreshDate()
        if (day == today.value) repository.recordToday(id, completed, day)
    }

    fun undoToday(record: CheckIn) = write {
        refreshDate()
        repository.undoToday(record, today.value)
    }

    fun reorder(ids: List<Int>) = write {
        // Reordering the default first row shouldn't switch the selected calendar.
        saved["selectedHabit"] = (state.value as? HabitState.Ready)?.habit?.id
        repository.reorder(ids)
    }

    fun exportHabit(id: Int, uri: Uri) = write("輸出失敗，請確認儲存位置後再試") {
        val data = repository.exportHabit(id)
        withContext(Dispatchers.IO) {
            val output = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
            data.writeTo(requireNotNull(output))
        }
        notices.trySend("已輸出習慣資料")
    }

    fun importHabit(uri: Uri) = write("匯入失敗，請選擇本程式輸出的 .txt 檔案") {
        val data = withContext(Dispatchers.IO) {
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
            HabitText.readFrom(requireNotNull(input))
        }
        val habit = repository.importHabit(data)
        selectHabit(habit.id)
        goToToday()
        if (habit.isReminderEnabled) {
            try {
                ReminderScheduler.refresh(getApplication(), habit)
                if (!ReminderNotifications.available(getApplication())) {
                    notices.trySend("已匯入習慣，請在提醒設定開啟系統通知")
                    return@write
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                notices.trySend("已匯入習慣，但提醒未排程，請重新設定提醒")
                return@write
            }
        }
        notices.trySend("已匯入為新習慣")
    }

    fun addHabit(name: String) = write {
        selectHabit(repository.addHabit(name))
        goToToday()
    }

    // Debounce per habit, not per composition. Leaving this tab must not lose an
    // edit, and switching habits must not redirect it to a different record.
    fun rename(id: Int, name: String) {
        pendingRenames.remove(id)?.cancel()
        if (name.isBlank()) return
        pendingRenames[id] = viewModelScope.launch {
            delay(400)
            pendingRenames.remove(id)
            write { repository.rename(id, name) }
        }
    }

    fun updateReminder(id: Int, enabled: Boolean, times: List<LocalTime>) = write {
        val previous = repository.updateReminder(id, enabled, times) ?: return@write
        ReminderScheduler.refresh(getApplication(), previous)
    }

    fun deleteHabit(id: Int) = write {
        pendingRenames.remove(id)?.cancel()
        val old = repository.delete(id) ?: return@write
        if (selectedId.value == id) saved["selectedHabit"] = null
        show(Section.Calendar)
        ReminderScheduler.refresh(getApplication(), old)
    }

    fun addExamples() = write {
        selectHabit(repository.addExamples())
        goToToday()
        notices.trySend("已新增 4 個範例，原有紀錄已保留")
    }

    fun clear() = write {
        pendingRenames.values.forEach { it.cancel() }
        pendingRenames.clear()
        val reminders = repository.clear()
        saved["selectedHabit"] = null
        goToToday()
        show(Section.Calendar)
        reminders.forEach { ReminderScheduler.refresh(getApplication(), it) }
        notices.trySend("已清除所有習慣和打卡紀錄")
    }

    private fun write(error: String = "操作未完成，請稍後再試", block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                writes.withLock { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notices.trySend(error)
            }
        }
    }
}
