package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.MonthProgress
import com.example.util.Streaks
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun HabitStatsView(
    progress: MonthProgress,
    streaks: Streaks?,
    onNavigate: (Int) -> Unit,
    onToday: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val fraction by animateFloatAsState(progress.rate, label = "monthProgress")
    Panel(padding = 12.dp, spacing = 12.dp) {
        MonthNavigation(progress, onNavigate)
        Box(Modifier.align(Alignment.CenterHorizontally).size(154.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 12.dp,
                trackColor = colors.surfaceVariant
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${(progress.rate * 100).roundToInt()}%",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold, color = colors.primary
                )
                Hint("全月完成度")
            }
        }
        Text(
            "已打卡 ${progress.count} 天，共 ${progress.days} 天",
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
            style = MaterialTheme.typography.bodyMedium
        )
        if (progress.month != YearMonth.from(progress.today)) {
            TextButton(onClick = onToday, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("回到本月")
            }
        }
    }
    Panel(spacing = 14.dp) {
        Heading("歷來打卡紀錄")
        Row(Modifier.fillMaxWidth()) {
            Metric("連續打卡", streaks?.current, Modifier.weight(1f))
            Metric("最長連續", streaks?.longest, Modifier.weight(1f))
            Metric("累計打卡", streaks?.total, Modifier.weight(1f))
        }
        HorizontalDivider()
        Hint("今天還沒打卡時，連續天數會保留到昨天。")
    }
}

@Composable
private fun Metric(label: String, count: Int?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint(label)
        Text(
            count?.let { "$it 天" } ?: "—",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
