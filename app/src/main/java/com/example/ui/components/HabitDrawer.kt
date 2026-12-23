package com.example.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.Habit
import kotlin.math.roundToInt

@Composable
internal fun HabitDrawer(
    isOpen: Boolean, habits: List<Habit>, selected: Int?, onSelect: (Int) -> Unit,
    onReorder: (List<Int>) -> Unit, onAdd: () -> Unit
) {
    var editing by rememberSaveable(isOpen) { mutableStateOf(false) }
    ModalDrawerSheet(
        modifier = Modifier.width(320.dp),
        drawerContainerColor = MaterialTheme.colorScheme.background,
        drawerTonalElevation = 0.dp
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "我的習慣（${habits.size}）", Modifier.weight(1f).padding(start = 8.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                )
                if (editing) {
                    TextButton(onClick = { editing = false }) { Text("完成") }
                } else {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Default.Settings, "設定習慣排序")
                    }
                }
            }
            HorizontalDivider()
            if (editing) {
                Hint("拖曳右側把手調整順序，放開即可儲存。")
                ReorderList(habits, onReorder, Modifier.weight(1f))
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(habits, key = { it.id }) { habit ->
                        NavigationDrawerItem(
                            label = { Text(habit.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            selected = habit.id == selected,
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                            onClick = { onSelect(habit.id) },
                            icon = {
                                Icon(if (habit.id == selected) Icons.Default.CheckCircle else Icons.Default.DateRange, null)
                            }
                        )
                    }
                }
            }
            Button(
                onClick = { editing = false; onAdd() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, null, Modifier.align(Alignment.CenterStart))
                    Text("新增習慣打卡", Modifier.padding(horizontal = 24.dp))
                }
            }
        }
    }
}

@Composable
private fun ReorderList(habits: List<Habit>, onReorder: (List<Int>) -> Unit, modifier: Modifier) {
    val scroll = rememberScrollState()
    val rowHeight = 64.dp
    val step = with(LocalDensity.current) { rowHeight.roundToPx().toFloat() }
    val ids = habits.map { it.id }
    var source by remember(ids) { mutableIntStateOf(-1) }
    var drag by remember { mutableFloatStateOf(0f) }
    var startScroll by remember { mutableIntStateOf(0) }
    fun offset() = drag + scroll.value - startScroll
    fun target() = (source + (offset() / step).roundToInt()).coerceIn(ids.indices)
    fun move(from: Int, to: Int): Boolean {
        if (from == to || to !in ids.indices) return false
        onReorder(ids.toMutableList().apply { add(to, removeAt(from)) })
        return true
    }
    fun finish() {
        if (source >= 0) move(source, target())
        source = -1
    }

    // The dragged row stays composed while the viewport scrolls under the finger.
    LaunchedEffect(source) {
        if (source < 0) return@LaunchedEffect
        while (source >= 0) {
            withFrameNanos { }
            val top = source * step + drag - startScroll
            when {
                top < 0 -> scroll.scrollBy(maxOf(top, -step / 8))
                top + step > scroll.viewportSize -> scroll.scrollBy(minOf(top + step - scroll.viewportSize, step / 8))
            }
        }
    }
    Column(modifier.fillMaxWidth().verticalScroll(scroll)) {
        habits.forEachIndexed { index, habit ->
            fun begin() {
                drag = 0f
                startScroll = scroll.value
                source = index
            }
            val moving = source == index
            Surface(
                modifier = Modifier.fillMaxWidth().height(rowHeight).zIndex(if (moving) 1f else 0f)
                    .graphicsLayer {
                        translationY = when {
                            source < 0 -> 0f
                            moving -> offset()
                            index > source && index <= target() -> -step
                            index < source && index >= target() -> step
                            else -> 0f
                        }
                    }.padding(vertical = 3.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("上移") { move(index, index - 1) },
                            CustomAccessibilityAction("下移") { move(index, index + 1) }
                        )
                    },
                shape = MaterialTheme.shapes.large,
                color = if (moving) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                shadowElevation = if (moving) 5.dp else 0.dp
            ) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        habit.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).pointerInput(ids) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { begin() }, onDragEnd = ::finish, onDragCancel = { source = -1 }
                            ) { change, amount -> change.consume(); drag += amount.y }
                        }
                    )
                    Icon(
                        Icons.Default.Menu, "拖曳排序：${habit.name}",
                        Modifier.size(52.dp).testTag("drag_habit_${habit.id}").pointerInput(ids) {
                            detectVerticalDragGestures(
                                onDragStart = { begin() }, onDragEnd = ::finish, onDragCancel = { source = -1 }
                            ) { _, amount -> drag += amount }
                        }.padding(14.dp)
                    )
                }
            }
        }
    }
}
