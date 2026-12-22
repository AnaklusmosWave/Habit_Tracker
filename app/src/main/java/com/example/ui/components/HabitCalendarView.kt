package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.MonthProgress
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun HabitCalendarView(
    name: String,
    progress: MonthProgress,
    onSwitch: () -> Unit,
    onSetChecked: (LocalDate, Boolean) -> Unit,
    onNavigate: (Int) -> Unit,
    onToday: () -> Unit
) {
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val today = progress.today
    val colors = MaterialTheme.colorScheme
    val done = today in progress.checked
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(shape = RoundedCornerShape(22.dp), color = colors.primary) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.weight(1f).heightIn(min = 48.dp)
                            .clickable(onClickLabel = "切換習慣", onClick = onSwitch),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            name, Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 3, overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.KeyboardArrowDown, "切換習慣", Modifier.size(22.dp))
                    }
                    val thisMonth = progress.month == YearMonth.from(today)
                    Button(
                        onClick = { if (thisMonth) onSetChecked(today, !done) else onToday() },
                        modifier = Modifier.testTag(if (thisMonth) "today_check_in" else "return_to_today")
                            .semantics {
                                if (thisMonth && done) stateDescription = "已完成，點選可取消今日打卡"
                            },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.onPrimary, contentColor = colors.primary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (thisMonth) {
                            Icon(
                                if (done) Icons.Default.CheckCircle else Icons.Default.Check,
                                null, Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            when {
                                !thisMonth -> "回到本月"
                                done -> "今日已完成"
                                else -> "今日打卡"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${progress.month.monthValue} 月已完成 ${progress.count} / ${progress.days} 天",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("${(progress.rate * 100).roundToInt()}%", fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { progress.rate },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = colors.onPrimary,
                        trackColor = colors.onPrimary.copy(alpha = .22f)
                    )
                }
            }
        }
        Panel(padding = 12.dp) {
            MonthNavigation(progress, onNavigate)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                for (label in "日一二三四五六") {
                    Text(
                        label.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (label == '日' || label == '六') colors.primary else colors.onSurfaceVariant
                    )
                }
            }
            for (week in progress.calendar.weeks) {
                Row(Modifier.fillMaxWidth()) {
                    for (date in week) {
                        val checked = date in progress.checked
                        CalendarCell(
                            date, progress.month, today, checked, modifier = Modifier.weight(1f)
                        ) {
                            if (checked && date != today) removing = date.toString()
                            else onSetChecked(date, !checked)
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 10.dp))
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(12.dp).border(1.5.dp, colors.primary, CircleShape))
                Text("今天", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(20.dp))
                Box(Modifier.size(12.dp).background(colors.primary, CircleShape))
                Text("已打卡", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(20.dp))
                Text("可點選過去日期補登", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
    removing?.let { value ->
        ConfirmDialog(
            title = "取消這天的打卡？",
            description = "移除 $value 的打卡紀錄，連續天數也會重新計算。",
            confirm = "確認取消",
            dismiss = "保留紀錄",
            tag = "confirm_cancel_check_in_button",
            onDismiss = { removing = null },
            onConfirm = {
                onSetChecked(LocalDate.parse(value), false)
                removing = null
            }
        )
    }
}

@Composable
internal fun MonthNavigation(progress: MonthProgress, onNavigate: (Int) -> Unit) {
    val month = progress.month
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onNavigate(-1) }, modifier = Modifier.testTag("prev_month_button")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上一個月")
        }
        Text(
            "${month.year} 年 ${month.monthValue} 月",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = { onNavigate(1) }, modifier = Modifier.testTag("next_month_button")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "下一個月")
        }
    }
}

@Composable
private fun CalendarCell(
    date: LocalDate,
    month: YearMonth,
    today: LocalDate,
    checked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val inMonth = date.monthValue == month.monthValue
    val isToday = date == today
    // Old versions allowed future check-ins. They can still be removed, never added.
    val enabled = date <= today || checked
    val fill = when {
        checked && inMonth -> colors.primary
        checked || isToday -> colors.primaryContainer
        else -> Color.Transparent
    }
    val text = when {
        checked && inMonth -> colors.onPrimary
        checked || isToday -> colors.primary
        !enabled -> colors.onSurfaceVariant.copy(alpha = .5f)
        !inMonth -> colors.onSurfaceVariant.copy(alpha = .72f)
        else -> colors.onSurface
    }
    Box(
        modifier.height(48.dp).testTag("calendar_day_$date")
            .semantics {
                contentDescription = "${date.year}年${date.monthValue}月${date.dayOfMonth}日" + if (isToday) "，今天" else ""
                stateDescription = when {
                    checked -> "已打卡"
                    !enabled -> "未到日期"
                    else -> "未打卡"
                }
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled, role = Role.Button,
                onClickLabel = if (checked) "取消打卡" else "打卡", onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.widthIn(max = 42.dp).aspectRatio(1f)
                .then(if (isToday) Modifier.border(1.5.dp, colors.primary, CircleShape) else Modifier)
                .padding(if (isToday) 3.dp else 2.dp)
                .background(fill, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                date.dayOfMonth.toString(), color = text,
                fontWeight = if (isToday || checked) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
