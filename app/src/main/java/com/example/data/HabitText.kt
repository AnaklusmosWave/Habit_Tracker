package com.example.data

import com.example.data.model.CheckIn
import com.example.data.model.Habit
import com.example.util.ReminderTimes
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalTime

/** One UTF-8 document per habit. Database IDs and list positions are local to the device. */
data class HabitText(val habit: Habit, val records: List<CheckIn>) {
    fun writeTo(output: OutputStream) {
        output.bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine(HEADER)
            val name = habit.name.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            out.appendLine("名稱：$name")
            out.appendLine("建立時間：${habit.createdAt}")
            out.appendLine("提醒：${if (habit.isReminderEnabled) "開啟" else "關閉"}")
            out.appendLine("時間：${ReminderTimes.forHabit(habit).joinToString(",")}")
            out.appendLine(COLUMNS)
            for (record in records) {
                val status = if (record.completed) "完成" else "未完成"
                out.appendLine("${record.dateString}\t$status\t${record.timestamp}")
            }
        }
    }

    companion object {
        private const val HEADER = "習慣打卡曆 v1"
        private const val COLUMNS = "日期\t狀態\t記錄時間"

        fun readFrom(input: InputStream, today: LocalDate = LocalDate.now()): HabitText {
            // Bound memory before splitting an untrusted file into lines.
            val text = input.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(8192)
                buildString {
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        require(length + count <= 4 * 1024 * 1024)
                        append(buffer, 0, count)
                    }
                }
            }
            val lines = text.removePrefix("\uFEFF").lineSequence().iterator()
            fun field(prefix: String): String {
                val line = lines.next()
                require(line.startsWith(prefix))
                return line.removePrefix(prefix)
            }
            require(lines.next() == HEADER)
            val name = field("名稱：").replace("%0A", "\n").replace("%0D", "\r").replace("%25", "%")
            require(name.isNotBlank() && name.length <= 4096)
            val created = field("建立時間：").toLong()
            val enabled = when (field("提醒：")) {
                "開啟" -> true
                "關閉" -> false
                else -> throw IllegalArgumentException()
            }
            val times = field("時間：").also { require(it.length <= 1440 * 6) }
                .split(',').filter { it.isNotEmpty() }.map {
                    require(it.length == 5)
                    LocalTime.parse(it)
                }
            require(!enabled || times.isNotEmpty())
            val habit = ReminderTimes.updated(Habit(name = name, createdAt = created), enabled, times)
            require(lines.next() == COLUMNS)
            val seen = mutableSetOf<String>()
            val records = mutableListOf<CheckIn>()
            for (line in lines) {
                if (line.isBlank()) continue
                val fields = line.split('\t', limit = 4)
                require(fields.size == 3)
                val (date, status, timestamp) = fields
                val day = LocalDate.parse(date)
                require(day.year in 1..9999 && day <= today && seen.add(date))
                require(status == "完成" || status == "未完成")
                records += CheckIn(0, date, timestamp.toLong(), completed = status == "完成")
            }
            return HabitText(habit, records)
        }
    }
}
