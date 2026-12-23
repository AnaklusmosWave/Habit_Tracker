package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Habit

@Composable
fun HabitItemSettingsView(
    habit: Habit, onRename: (String) -> Unit, onAdd: () -> Unit,
    onExport: () -> Unit, onDelete: () -> Unit
) {
    var name by rememberSaveable(habit.id) { mutableStateOf(habit.name) }
    var editing by rememberSaveable(habit.id) { mutableStateOf(false) }
    var confirming by rememberSaveable(habit.id) { mutableStateOf(false) }
    // A pending rename may finish just after this page is reopened.
    LaunchedEffect(habit.name) {
        if (!editing) name = habit.name
        if (name.trim() == habit.name) editing = false
    }
    Panel(spacing = 14.dp) {
        Heading("管理習慣")
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                editing = true
                onRename(it)
            },
            label = { Text("習慣名稱") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            isError = name.isBlank(),
            supportingText = {
                Text(when {
                    name.isBlank() -> "名稱不能是空白"
                    name.trim() == habit.name -> "已自動儲存"
                    else -> "儲存中…"
                })
            },
            modifier = Modifier.fillMaxWidth().testTag("habit_settings_rename_input")
        )
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("habit_settings_add_other_button")
        ) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("新增其他習慣")
        }
        OutlinedButton(
            onClick = onExport,
            enabled = name.trim() == habit.name,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_habit")
        ) { Text("輸出資料") }
        Hint("將此習慣的打卡紀錄與提醒設定儲存為 .txt 檔。")
    }
    Panel(spacing = 12.dp) {
        Heading("移除此習慣")
        Hint("這個習慣的所有打卡紀錄和提醒也會一併刪除。")
        OutlinedButton(
            onClick = { confirming = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("habit_settings_delete_button")
        ) {
            Icon(Icons.Default.Delete, null)
            Spacer(Modifier.width(8.dp))
            Text("刪除習慣")
        }
    }
    if (confirming) {
        ConfirmDialog(
            title = "確定刪除此習慣？",
            description = "「${habit.name}」的紀錄和提醒會永久刪除，無法復原。",
            confirm = "確定刪除", tag = "confirm_delete_habit_button",
            onDismiss = { confirming = false },
            onConfirm = {
                confirming = false
                onDelete()
            }
        )
    }
}
