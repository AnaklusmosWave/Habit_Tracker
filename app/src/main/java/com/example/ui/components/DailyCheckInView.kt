package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckIn
import com.example.data.model.Habit
import java.time.LocalDate
import kotlin.math.abs

@Composable
internal fun DailyCheckInView(
    habits: List<Habit>,
    today: LocalDate,
    records: List<CheckIn>,
    onRecord: (Int, LocalDate, Boolean) -> Unit,
    onUndo: (CheckIn) -> Unit
) {
    val recorded = records.mapTo(mutableSetOf()) { it.habitId }
    val next = habits.firstOrNull { it.id !in recorded }
    val last = records.firstOrNull()
    var direction by remember(today) { mutableIntStateOf(0) }
    fun record(completed: Boolean) {
        if (next == null) return
        direction = if (completed) -1 else 1
        onRecord(next.id, today, completed)
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(320.dp, maxWidth - 84.dp, (maxHeight - 266.dp).coerceAtLeast(190.dp))
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val weekday = "日一二三四五六"[today.dayOfWeek.value % 7]
            Text(
                "${today.monthValue} 月 ${today.dayOfMonth} 日　星期$weekday",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "已記錄 ${records.size} / ${habits.size} 項",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(44.dp))
            Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(5.dp)
                Box(Modifier.fillMaxSize().rotate(-8f).shadow(5.dp, shape).background(Color(0xFFB9D9FA)))
                Box(Modifier.fillMaxSize().rotate(5f).shadow(5.dp, shape).background(Color(0xFFACE4D6)))
                AnimatedContent(
                    targetState = next,
                    transitionSpec = {
                        val exit = slideOutHorizontally(tween(180)) { direction * it } + fadeOut(tween(180))
                        (fadeIn(tween(130)) togetherWith exit).using(null)
                    },
                    label = "dailyNote"
                ) { habit ->
                    StickyNote(habit, today, records) { completed ->
                        if (habit?.id == next?.id) record(completed)
                    }
                }
            }
            Spacer(Modifier.height(44.dp))
            if (next != null) {
                Row(
                    Modifier.widthIn(max = 370.dp).fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { record(true) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(8.dp),
                        colors = ButtonDefaults.buttonColors(Color(0xFFD5F4E8), Color(0xFF116046))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("左滑完成", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { record(false) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(8.dp),
                        colors = ButtonDefaults.buttonColors(Color(0xFFFFE4DD), Color(0xFF943E2F))
                    ) {
                        Text("右滑未完成", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                    }
                }
            }
            Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                if (last != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val name = habits.find { it.id == last.habitId }?.name.orEmpty()
                        Text(
                            name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Hint(if (last.completed) "・已完成" else "・未完成")
                        TextButton(onClick = { direction = 0; onUndo(last) }) { Text("復原上一筆") }
                    }
                } else {
                    Hint("在便條外左右滑動可切換頁面")
                }
            }
        }
    }
}

@Composable
private fun StickyNote(habit: Habit?, today: LocalDate, records: List<CheckIn>, onRecord: (Boolean) -> Unit) {
    var drag by remember(today) { mutableFloatStateOf(0f) }
    val record by rememberUpdatedState(onRecord)
    val gestures = if (habit == null) Modifier else Modifier.testTag("daily_note").pointerInput(today, habit.id) {
        detectHorizontalDragGestures(
            onDragStart = { drag = 0f },
            onDragCancel = { drag = 0f },
            onDragEnd = {
                if (abs(drag) >= size.width * .24f) record(drag < 0)
                drag = 0f
            }
        ) { _, dx -> drag += dx }
    }
    Box(
        Modifier.fillMaxSize().then(gestures).graphicsLayer {
            translationX = drag
            rotationZ = 10f * drag / size.width
        },
        contentAlignment = Alignment.Center
    ) {
        val ink = Color(0xFF403929)
        Box(
            Modifier.fillMaxSize().shadow(6.dp, RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFED9E), Color(0xFFFFF6C5))))
                .drawBehind {
                    val w = size.width
                    for (n in 2..8) {
                        val y = size.height * n / 9
                        drawLine(ink.copy(alpha = .085f), Offset(w * .08f, y), Offset(w * .92f, y), 1.dp.toPx())
                    }
                    drawPath(Path().apply {
                        moveTo(w * .87f, w)
                        lineTo(w, w * .87f)
                        lineTo(w * .87f, w * .87f)
                        close()
                    }, Color(0xFFEAD581))
                }.padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (habit != null) {
                Text(
                    habit.name, color = ink, textAlign = TextAlign.Center,
                    style = if (habit.name.length > 14) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, maxLines = 4, overflow = TextOverflow.Ellipsis
                )
                if (abs(drag) > 24f) {
                    Text(
                        if (drag < 0) "完成" else "未完成",
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                        fontWeight = FontWeight.Bold, color = if (drag < 0) Color(0xFF116046) else Color(0xFF943E2F)
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.CheckCircle, null, Modifier.size(42.dp), tint = Color(0xFF206C50))
                    Text("今天都記錄好了", style = MaterialTheme.typography.titleLarge, color = ink, fontWeight = FontWeight.Bold)
                    val done = records.count { it.completed }
                    Text("完成 $done 項　未完成 ${records.size - done} 項", style = MaterialTheme.typography.bodyMedium, color = ink)
                }
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).rotate(-4f)
                .fillMaxWidth(.37f).height(28.dp).background(Color(0xB8E6C8A4))
        )
    }
}
