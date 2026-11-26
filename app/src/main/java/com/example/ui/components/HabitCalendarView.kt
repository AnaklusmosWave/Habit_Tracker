package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CheckIn
import java.util.Calendar
import java.util.Locale

data class CalendarDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val isCurrentMonth: Boolean
) {
    val dateString: String
        get() = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
}

@Composable
fun HabitCalendarView(
    year: Int,
    month: Int,
    checkIns: List<CheckIn>,
    onDayClick: (String) -> Unit,
    onMonthNavigate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val checkInDatesSet = remember(checkIns) {
        checkIns.map { it.dateString }.toSet()
    }

    val calendarDates = remember(year, month) {
        val list = ArrayList<CalendarDate>()
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        cal.set(Calendar.DAY_OF_MONTH, 1)

        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Adjust for starting on Sunday
        val prevDaysCount = firstDayOfWeek - 1

        val prevMonthCal = cal.clone() as Calendar
        prevMonthCal.add(Calendar.MONTH, -1)
        val prevMonthMax = prevMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (i in prevDaysCount - 1 downTo 0) {
            val day = prevMonthMax - i
            list.add(CalendarDate(
                year = prevMonthCal.get(Calendar.YEAR),
                month = prevMonthCal.get(Calendar.MONTH),
                day = day,
                isCurrentMonth = false
            ))
        }

        val currentMax = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (day in 1..currentMax) {
            list.add(CalendarDate(
                year = year,
                month = month,
                day = day,
                isCurrentMonth = true
            ))
        }

        val nextMonthCal = cal.clone() as Calendar
        nextMonthCal.add(Calendar.MONTH, 1)
        var nextDay = 1
        while (list.size < 42) {
            list.add(CalendarDate(
                year = nextMonthCal.get(Calendar.YEAR),
                month = nextMonthCal.get(Calendar.MONTH),
                day = nextDay++,
                isCurrentMonth = false
            ))
        }
        list
    }

    // Header displaying current month (e.g. "2026年 6月")
    val monthNames = arrayOf("1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月")
    val yearMonthText = "${year}年 ${monthNames.getOrElse(month) { "${month + 1}月" }}"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Month navigation row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onMonthNavigate(-1) },
                    modifier = Modifier.testTag("prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "上一個月",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = yearMonthText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                IconButton(
                    onClick = { onMonthNavigate(1) },
                    modifier = Modifier.testTag("next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "下一個月",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weekday labels
            val weekdayLabels = arrayOf("日", "一", "二", "三", "四", "五", "六")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (label == "日" || label == "六") {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 7x6 Calendar dates grid
            val rows = 6
            val columns = 7
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (c in 0 until columns) {
                        val index = r * columns + c
                        val date = calendarDates.getOrNull(index)
                        if (date != null) {
                            val isChecked = checkInDatesSet.contains(date.dateString)
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(1.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val cellModifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .testTag("calendar_day_${date.dateString}")
                                    .clickable { onDayClick(date.dateString) }

                                val isToday = remember(date) {
                                    val today = Calendar.getInstance()
                                    today.get(Calendar.YEAR) == date.year &&
                                            today.get(Calendar.MONTH) == date.month &&
                                            today.get(Calendar.DAY_OF_MONTH) == date.day
                                }

                                if (isChecked) {
                                    Box(
                                        modifier = cellModifier.background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = date.day.toString(),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "已完成",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = cellModifier
                                            .background(
                                                if (isToday) {
                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                                                } else if (date.isCurrentMonth) {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = date.day.toString(),
                                            color = if (date.isCurrentMonth) {
                                                if (isToday) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                            },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                            )
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
