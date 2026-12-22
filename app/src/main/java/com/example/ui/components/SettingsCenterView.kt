package com.example.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Appearance
import com.example.ui.theme.Swatch
import com.example.ui.theme.accents
import com.example.ui.theme.backgrounds
import com.example.util.ReminderNotifications

@Composable
fun SettingsCenterView(
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    onExamples: () -> Unit,
    onClear: () -> Unit
) {
    Panel(spacing = 14.dp) {
        Heading("顯示模式")
        Row(
            Modifier.fillMaxWidth().selectableGroup().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf("跟隨系統", "淺色", "深色").forEachIndexed { index, title ->
                FilterChip(
                    selected = appearance.mode == index,
                    onClick = { onAppearance(appearance.copy(mode = index)) },
                    label = { Text(title) }
                )
            }
        }
        HorizontalDivider()
        Heading("主題色")
        Swatches(accents, appearance.accent, appearance.isDark()) { onAppearance(appearance.copy(accent = it)) }
        HorizontalDivider()
        Heading("背景色")
        Swatches(backgrounds, appearance.background, appearance.isDark()) {
            onAppearance(appearance.copy(background = it))
        }
    }
    DeveloperTools(onExamples, onClear)
}

@Composable
private fun Swatches(options: List<Swatch>, selected: Int, dark: Boolean, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().selectableGroup().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        options.forEachIndexed { index, option ->
            val color = option.color(dark)
            val active = selected == index
            Column(
                Modifier.widthIn(min = 48.dp).selectable(active, role = Role.RadioButton) { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier.size(42.dp)
                        .border(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant, CircleShape)
                        .padding(if (active) 4.dp else 1.dp)
                        .background(color, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (active) {
                        Icon(
                            Icons.Default.Check, null, Modifier.size(20.dp),
                            tint = if (color.luminance() > .4f) Color.Black else Color.White
                        )
                    }
                }
                Text(option.name, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun DeveloperTools(onExamples: () -> Unit, onClear: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmExamples by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    fun testNotification() {
        val message = if (ReminderNotifications.show(context)) "已發送測試通知" else "請先在系統設定中允許通知"
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        testNotification()
    }
    Panel(spacing = 12.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading("開發者測試模式")
                Hint("範例資料、測試通知與清除功能")
            }
            Switch(
                checked = expanded,
                onCheckedChange = { expanded = it },
                modifier = Modifier.testTag("developer_mode").semantics { contentDescription = "開發者測試模式" }
            )
        }
        if (expanded) {
            HorizontalDivider()
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !ReminderNotifications.hasPermission(context)) {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else testNotification()
            }, modifier = Modifier.fillMaxWidth()) { Text("發送測試通知") }
            OutlinedButton(onClick = { confirmExamples = true }, modifier = Modifier.fillMaxWidth()) {
                Text("新增範例資料")
            }
            TextButton(
                onClick = { confirmClear = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) { Text("刪除所有資料") }
        }
    }
    if (confirmExamples) {
        ConfirmDialog(
            title = "新增範例資料？",
            description = "會新增 4 個標示為「範例」的習慣及其模擬打卡紀錄，不會覆蓋現有資料。",
            confirm = "新增範例", tag = "confirm_add_examples", destructive = false,
            onDismiss = { confirmExamples = false },
            onConfirm = {
                confirmExamples = false
                onExamples()
            }
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = "永久刪除所有習慣？",
            description = "所有習慣、打卡紀錄與提醒都會消失，包含你自己建立的資料。此操作無法復原。",
            confirm = "永久刪除", tag = "confirm_clear_all",
            onDismiss = { confirmClear = false },
            onConfirm = {
                confirmClear = false
                onClear()
            }
        )
    }
}
