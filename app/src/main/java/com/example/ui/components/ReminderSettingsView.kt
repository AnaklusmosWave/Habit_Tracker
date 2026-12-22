package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.model.Habit
import com.example.util.ReminderNotifications
import com.example.util.ReminderTimes
import java.time.LocalTime

@Composable
fun ReminderSettingsView(habit: Habit, onSave: (Boolean, List<LocalTime>) -> Unit) {
    val context = LocalContext.current
    val times = remember(habit) { ReminderTimes.forHabit(habit) }
    val enabled = habit.isReminderEnabled
    var attempted by rememberSaveable(habit.id) { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(ReminderNotifications.available(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = ReminderNotifications.available(context)
        onPauseOrDispose { }
    }
    fun enableIfAllowed() {
        allowed = ReminderNotifications.available(context)
        if (allowed) onSave(true, times.ifEmpty { listOf(LocalTime.of(20, 0)) })
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enableIfAllowed()
    }

    Panel(spacing = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Heading("每日打卡提醒")
                Hint("依手機當地時間提醒，省電模式可能讓通知延後。")
            }
            Switch(
                checked = enabled,
                onCheckedChange = { turnOn ->
                    attempted = turnOn
                    when {
                        !turnOn -> onSave(false, times)
                        Build.VERSION.SDK_INT >= 33 && !ReminderNotifications.hasPermission(context) ->
                            request.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> enableIfAllowed()
                    }
                },
                modifier = Modifier.testTag("reminder_active_switch").semantics { contentDescription = "每日打卡提醒" }
            )
        }
        if (!allowed && (enabled || attempted)) {
            Text("系統通知尚未開啟，暫時無法收到提醒。", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                val settings = if (Build.VERSION.SDK_INT >= 26) {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                }
                context.startActivity(settings)
            }) { Text("前往通知設定") }
        }
    }
    if (enabled) {
        Panel(spacing = 12.dp) {
            Heading("提醒時間")
            fun pick(original: LocalTime?) {
                val initial = original ?: LocalTime.NOON
                TimePickerDialog(context, { _, hour, minute ->
                    val selected = LocalTime.of(hour, minute)
                    if (selected in times && selected != original) {
                        Toast.makeText(context, "這個時間已經設定過了", Toast.LENGTH_SHORT).show()
                    } else if (selected != original) {
                        onSave(true, times.filterNot { it == original } + selected)
                    }
                }, initial.hour, initial.minute, true).show()
            }
            for (time in times) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable(onClickLabel = "修改提醒時間") { pick(time) }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                        Text(time.toString(), style = MaterialTheme.typography.titleLarge)
                        Icon(Icons.Default.Edit, "編輯 $time", Modifier.size(18.dp))
                    }
                    if (times.size > 1) {
                        IconButton(onClick = { onSave(true, times - time) }) {
                            Icon(Icons.Default.Delete, "刪除 $time", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                HorizontalDivider()
            }
            OutlinedButton(onClick = { pick(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("新增提醒時間")
            }
            Hint("點選時間即可編輯。設定會自動儲存，關閉提醒後仍保留時間。")
        }
    }
}
