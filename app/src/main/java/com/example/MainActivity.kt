package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.ui.HabitApp
import com.example.ui.HabitViewModel
import com.example.ui.theme.Appearance
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ReminderScheduler

class MainActivity : ComponentActivity() {
    private val model by viewModels<HabitViewModel>()
    private val dateChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = model.refreshDate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openReminder(intent)
        val prefs = getSharedPreferences("habit_theme_prefs", MODE_PRIVATE)
        setContent {
            var appearance by remember { mutableStateOf(Appearance.load(prefs)) }
            val dark = appearance.isDark()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MyApplicationTheme(appearance, dark) {
                HabitApp(model, appearance) {
                    appearance = it
                    it.save(prefs)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openReminder(intent)
    }

    private fun openReminder(intent: Intent) {
        val id = intent.getIntExtra(ReminderScheduler.HABIT_ID, -1)
        if (id > 0) {
            model.selectHabit(id)
            model.goToToday()
        }
    }

    override fun onStart() {
        super.onStart()
        model.refreshDate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, dateChanges, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(dateChanges)
        super.onStop()
    }
}
