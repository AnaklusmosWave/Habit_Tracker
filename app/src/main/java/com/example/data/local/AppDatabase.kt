package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit

@Database(entities = [Habit::class, CheckIn::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // An empty list of times means the original hour/minute pair is still in use.
        internal val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val hasTimes = db.query("SELECT * FROM habits LIMIT 0").use {
                    it.getColumnIndex("reminderTimes") >= 0
                }
                if (!hasTimes) {
                    db.execSQL("ALTER TABLE habits ADD COLUMN reminderTimes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        // Only seed a newly created database. Deleting the last habit is intentional.
        internal val firstRun = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """INSERT INTO habits
                        (name, reminderHour, reminderMinute, reminderTimes, isReminderEnabled, createdAt)
                        VALUES (?, 20, 0, '', 0, ?)""",
                    arrayOf<Any>("每天喝水 2L 💧", System.currentTimeMillis())
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "habit_tracker_database"
            )
                .addMigrations(migration1To2)
                .addCallback(firstRun)
                .build()
                .also { INSTANCE = it }
        }
    }
}
