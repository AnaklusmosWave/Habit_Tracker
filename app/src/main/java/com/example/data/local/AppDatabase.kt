package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CheckIn
import com.example.data.model.Habit

@Database(entities = [Habit::class, CheckIn::class], version = 3)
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

        internal val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Tied ranks retain the original createdAt/id ordering.
                db.execSQL("ALTER TABLE habits ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE check_ins ADD COLUMN completed INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX index_check_ins_dateString ON check_ins(dateString)")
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
                .addMigrations(migration1To2, migration2To3)
                .addCallback(firstRun)
                .build()
                .also { INSTANCE = it }
        }
    }
}
