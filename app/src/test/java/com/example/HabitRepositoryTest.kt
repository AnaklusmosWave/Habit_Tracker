package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.HabitText
import com.example.data.local.AppDatabase
import com.example.data.repository.HabitRepository
import com.example.util.CalendarMonth
import com.example.util.Streaks
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HabitRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val day = LocalDate.of(2026, 2, 28)
    private val page = CalendarMonth(YearMonth.from(day))
    private lateinit var database: AppDatabase
    private lateinit var repository: HabitRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = HabitRepository(database)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun rapidRequestsAreIdempotentScopedAndRejectFutureDates() = runBlocking {
        val water = repository.addHabit("喝水")
        val book = repository.addHabit("看書")
        coroutineScope { repeat(12) { launch { repository.setChecked(water, day, true, day) } } }
        repository.setChecked(water, day.plusDays(1), true, day)
        repository.setChecked(book, day.minusDays(1), true, day)
        assertEquals(setOf(day), repository.progress(water, page, day).first().checked)
        assertEquals(setOf(day.minusDays(1)), repository.progress(book, page, day).first().checked)
        assertEquals(listOf(day.toString()), database.habitDao().history(water, "9999-12-31").first())
        repeat(2) { repository.setChecked(water, day, false, day) }
        assertEquals(0, repository.progress(water, page, day).first().count)
        assertEquals(1, repository.progress(book, page, day).first().count)
    }

    @Test
    fun calendarLoadsOnlyVisibleDaysButStreaksSpanAllMonths() = runBlocking {
        val id = repository.addHabit("閱讀")
        for (offset in 0L..60L) repository.setChecked(id, day.minusDays(offset), true, day)
        val february = repository.progress(id, page, day).first()
        assertEquals(28, february.checked.size)
        assertEquals(28, february.count)
        assertEquals(1f, february.rate, 0f)
        assertEquals(Streaks(61, 61, 61), repository.streaks(id, day).first())
        val january = repository.progress(id, CalendarMonth(YearMonth.of(2026, 1)), day).first()
        assertTrue(LocalDate.of(2025, 12, 31) in january.checked)
        assertEquals(31, january.count)
    }

    @Test
    fun missedIsRecordedButNotCompletedAndCanBeCorrected() = runBlocking {
        val id = repository.addHabit("散步")
        repository.setChecked(id, day.minusDays(1), true, day)
        assertEquals(1, repository.streaks(id, day).first().current)
        repository.recordToday(id, false, day)
        repository.recordToday(id, true, day) // a second swipe cannot replace today's answer
        val missed = repository.dailyRecords(day).first().single()
        assertFalse(missed.completed)
        assertEquals(Streaks(0, 1, 1), repository.streaks(id, day).first())
        val progress = repository.progress(id, page, day).first()
        assertEquals(setOf(day), progress.missed)
        assertEquals(1, progress.missedCount)
        assertEquals(1, progress.count)
        repository.undoToday(missed, day.plusDays(1))
        assertEquals(missed, repository.dailyRecords(day).first().single())
        repository.undoToday(missed, day)
        assertTrue(repository.dailyRecords(day).first().isEmpty())
        repository.recordToday(id, false, day)
        repository.setChecked(id, day, true, day)
        assertTrue(repository.dailyRecords(day).first().single().completed)
        assertEquals(0, repository.progress(id, page, day).first().missedCount)
        assertEquals(Streaks(2, 2, 2), repository.streaks(id, day).first())
    }

    @Test
    fun onlyTodaysMissForTheSelectedHabitBreaksItsCurrentStreak() = runBlocking {
        val selected = repository.addHabit("散步")
        val other = repository.addHabit("閱讀")
        repository.setChecked(selected, day.minusDays(1), true, day)
        repository.recordToday(selected, false, day.minusDays(2))
        repository.recordToday(other, false, day)
        assertEquals(Streaks(1, 1, 1), repository.streaks(selected, day).first())

        repository.recordToday(selected, false, day)
        assertEquals(Streaks(0, 1, 1), repository.streaks(selected, day).first())

        repository.setChecked(selected, day, false, day)
        assertEquals(Streaks(1, 1, 1), repository.streaks(selected, day).first())
    }

    @Test
    fun textRoundTripKeepsBothResultsRemindersAndOriginalOrder() = runBlocking {
        val first = repository.addHabit("喝水 100% 💧\n%0A")
        val second = repository.addHabit("閱讀")
        repository.reorder(listOf(second, first))
        repository.updateReminder(first, true, listOf(LocalTime.NOON, LocalTime.of(20, 30)))
        repository.setChecked(first, day.minusDays(1), true, day)
        repository.recordToday(first, false, day)
        val original = repository.exportHabit(first)
        val output = ByteArrayOutputStream()
        original.writeTo(output)
        val copy = repository.importHabit(HabitText.readFrom(output.toByteArray().inputStream(), day))
        assertEquals(listOf(second, first, copy.id), repository.allHabits.first().map { it.id })
        assertEquals(original.habit.copy(id = copy.id, sortOrder = 2), copy)
        assertEquals(
            original.records.map { it.copy(habitId = copy.id) },
            repository.exportHabit(copy.id).records
        )
        assertEquals(original, repository.exportHabit(first))
        val text = output.toString("UTF-8")
        for (invalid in listOf("", "not a habit", text + "$day\t完成\t0", text.replace("未完成", "未知"),
            text.replace("20:30", "30:10"), text.replace(day.toString(), "2026-03-01"))) {
            assertTrue(runCatching { HabitText.readFrom(invalid.byteInputStream(), day) }.isFailure)
        }
    }

    @Test
    fun exampleDataIsAdditiveAndNamesAreNeverUsedForDeletion() = runBlocking {
        val name = "新習慣，從今天開始自己做飯"
        val id = repository.addHabit(name)
        repository.setChecked(id, day, true, day)
        repository.updateReminder(id, true, listOf(LocalTime.of(10, 5)))
        val example = repository.addExamples(day, Random(99))
        val habits = repository.allHabits.first()
        assertEquals(5, habits.size)
        assertTrue(habits.single { it.id == example }.name.startsWith("範例"))
        assertEquals(name, habits.single { it.id == id }.name)
        assertEquals(setOf(day), repository.progress(id, page, day).first().checked)
        assertEquals("10:05", database.habitDao().enabledReminders().single().reminderTimes)
        assertEquals(id, repository.clear().single().id)
        assertTrue(repository.allHabits.first().isEmpty())
        assertTrue(database.habitDao().history(example, day.toString()).first().isEmpty())
        assertTrue(database.habitDao().history(id, day.toString()).first().isEmpty())
    }

    @Test
    fun failedExampleGenerationRollsBackPartiallyInsertedHabits() = runBlocking {
        val original = repository.addHabit("保留的習慣")
        repository.setChecked(original, day, true, day)
        val failingRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = error("Interrupted after inserting an example")
        }
        val result = runCatching { repository.addExamples(day, failingRandom) }
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(original, repository.allHabits.first().single().id)
        assertEquals(setOf(day), repository.progress(original, page, day).first().checked)
    }

    @Test
    fun clearingLastHabitStaysEmptyAfterDatabaseReopen() = runBlocking {
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, "first-run-test.db")
            .addCallback(AppDatabase.firstRun)
            .build()
        val first = open()
        try {
            val repo = HabitRepository(first)
            assertEquals(1, repo.allHabits.first().size)
            repo.clear()
        } finally {
            first.close()
        }
        val reopened = open()
        try {
            assertTrue(HabitRepository(reopened).allHabits.first().isEmpty())
        } finally {
            reopened.close()
        }
    }

    @Test
    fun renamePreservesReminderEditsAndLateTapCannotRecreateDeletedHabit() = runBlocking {
        val id = repository.addHabit("運動")
        repository.updateReminder(id, true, listOf(LocalTime.NOON))
        repository.rename(id, "  深蹲  ")
        repository.rename(id, "   ")
        val current = repository.allHabits.first().single()
        assertEquals("深蹲", current.name)
        assertTrue(current.isReminderEnabled)
        assertEquals("12:00", current.reminderTimes)
        repository.setChecked(id, day, true, day)
        assertEquals(current, repository.delete(id))
        repository.setChecked(id, day, true, day)
        assertTrue(repository.allHabits.first().isEmpty())
        assertEquals(Streaks(), repository.streaks(id, day).first())
    }

    @Test
    fun legacySingleReminderDatabaseUpgradesWithoutLosingRows() = runBlocking {
        val name = "upgrade-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
            legacy.execSQL("""CREATE TABLE habits (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL,
                reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL,
                isReminderEnabled INTEGER NOT NULL, createdAt INTEGER NOT NULL
            )""")
            legacy.execSQL("""CREATE TABLE check_ins (
                habitId INTEGER NOT NULL, dateString TEXT NOT NULL, timestamp INTEGER NOT NULL,
                PRIMARY KEY(habitId, dateString),
                FOREIGN KEY(habitId) REFERENCES habits(id) ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE INDEX index_check_ins_habitId ON check_ins(habitId)")
            legacy.execSQL("INSERT INTO habits VALUES (7, '閱讀', 7, 45, 1, 100)")
            legacy.execSQL("INSERT INTO check_ins VALUES (7, '2026-02-28', 200)")
            legacy.version = 1
        }
        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.migration1To2, AppDatabase.migration2To3)
            .addCallback(AppDatabase.firstRun)
            .build()
        try {
            val dao = upgraded.habitDao()
            val habit = dao.getAllHabits().first().single()
            assertEquals(7, habit.id)
            assertEquals("", habit.reminderTimes)
            assertEquals(7, habit.reminderHour)
            assertEquals(45, habit.reminderMinute)
            assertTrue(habit.isReminderEnabled)
            assertEquals(0, habit.sortOrder)
            assertTrue(dao.recordsOn(day.toString()).first().single().completed)
            assertEquals(listOf(day.toString()), dao.history(7, day.toString()).first())
        } finally {
            upgraded.close()
        }
    }
}
