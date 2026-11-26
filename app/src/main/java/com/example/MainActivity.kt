package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.model.Habit
import com.example.ui.HabitViewModel
import com.example.ui.components.HabitCalendarView
import com.example.ui.components.HabitStatsView
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ReminderScheduler
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val sharedPrefs = remember { context.getSharedPreferences("habit_theme_prefs", android.content.Context.MODE_PRIVATE) }
            
            var solidColorIndex by remember { mutableStateOf(sharedPrefs.getInt("solid_color_index", 0)) }
            var bgColorIndex by remember { mutableStateOf(sharedPrefs.getInt("bg_color_index", 0)) }
            var customBgPath by remember { mutableStateOf(sharedPrefs.getString("custom_bg_path", null)) }
            var backgroundPresetIndex by remember { mutableStateOf(sharedPrefs.getInt("background_preset_index", 0)) }
            var uiMode by remember { mutableStateOf(sharedPrefs.getInt("ui_mode", 0)) } // 0: Follow System, 1: Light, 2: Dark

            val colorsList = listOf(
                Pair(Color(0xFF2E689C), Color(0xFFBFE1FF)),
                Pair(Color(0xFFE26D52), Color(0xFFFCDFD7)),
                Pair(Color(0xFF4A8C5E), Color(0xFFC8E6D1)),
                Pair(Color(0xFF6750A4), Color(0xFFD2E4FF)),
                Pair(Color(0xFF424E5A), Color(0xFFBACBD4))
            )

            val bgColorsList = listOf(
                Pair(Color(0xFFF8FAFC), Color(0xFF0F172A)), // Default
                Pair(Color(0xFFFFFFFF), Color(0xFF0A0A0A)), // Minimalist Pure
                Pair(Color(0xFFFAF6EE), Color(0xFF1C1A17)), // Warm Almond
                Pair(Color(0xFFFFF0F5), Color(0xFF1E121E)), // Soft Rose
                Pair(Color(0xFFF2F9F3), Color(0xFF0E1A11)), // Mint Green
                Pair(Color(0xFFF0F5FA), Color(0xFF0B132B))  // Ice Blue
            )

            // Auto-save selections
            LaunchedEffect(solidColorIndex, customBgPath, backgroundPresetIndex, uiMode, bgColorIndex) {
                sharedPrefs.edit().apply {
                    putInt("solid_color_index", solidColorIndex)
                    putString("custom_bg_path", customBgPath)
                    putInt("background_preset_index", backgroundPresetIndex)
                    putInt("ui_mode", uiMode)
                    putInt("bg_color_index", bgColorIndex)
                    apply()
                }
            }

            val currentPrimary = colorsList.getOrElse(solidColorIndex) { colorsList[0] }.first
            val currentSecondary = colorsList.getOrElse(solidColorIndex) { colorsList[0] }.second

            val systemInDarkTheme = isSystemInDarkTheme()
            val darkThemeEnabled = when (uiMode) {
                1 -> false
                2 -> true
                else -> systemInDarkTheme
            }

            val currentBgPair = bgColorsList.getOrElse(bgColorIndex) { bgColorsList[0] }
            val currentBgColor = if (darkThemeEnabled) currentBgPair.second else currentBgPair.first

            MyApplicationTheme(
                darkTheme = darkThemeEnabled,
                primaryColor = currentPrimary,
                secondaryColor = currentSecondary,
                backgroundColor = currentBgColor
            ) {
                MainAppScreen(
                    solidColorIndex = solidColorIndex,
                    onSolidColorIndexChange = { solidColorIndex = it },
                    bgColorIndex = bgColorIndex,
                    onBgColorIndexChange = { bgColorIndex = it },
                    customBgPath = customBgPath,
                    onCustomBgPathChange = { customBgPath = it },
                    backgroundPresetIndex = backgroundPresetIndex,
                    onBackgroundPresetIndexChange = { backgroundPresetIndex = it },
                    uiMode = uiMode,
                    onUiModeChange = { uiMode = it }
                )
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainAppScreen(
    viewModel: HabitViewModel = viewModel(),
    solidColorIndex: Int,
    onSolidColorIndexChange: (Int) -> Unit,
    bgColorIndex: Int,
    onBgColorIndexChange: (Int) -> Unit,
    customBgPath: String?,
    onCustomBgPathChange: (String?) -> Unit,
    backgroundPresetIndex: Int,
    onBackgroundPresetIndexChange: (Int) -> Unit,
    uiMode: Int,
    onUiModeChange: (Int) -> Unit
) {
    val context = LocalContext.current
    val habits by viewModel.allHabits.collectAsStateWithLifecycle()
    val activeHabit by viewModel.selectedHabit.collectAsStateWithLifecycle()
    val checkIns by viewModel.checkIns.collectAsStateWithLifecycle()

    val year by viewModel.selectedYear.collectAsStateWithLifecycle()
    val month by viewModel.selectedMonth.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0: Calendar, 1: Stats, 2: Reminders, 3: Settings

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Dialog trigger states
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showHabitsMenu by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var dateStringForCancelConfirm by remember { mutableStateOf<String?>(null) }

    // Request notification permission dynamically for API 33+
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (!isGranted) {
            Toast.makeText(context, "若不啟用提醒權限，將無法收到每日推送喔！", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight(),
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 24.dp)
                    ) {
                        Spacer(modifier = Modifier.height(28.dp))

                        // Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "我的核心習慣",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "點擊切換目標",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "習慣清單 (${habits.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
                        )

                        // Habits list scroll
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            habits.forEach { habit ->
                                val isSelected = activeHabit?.id == habit.id
                                NavigationDrawerItem(
                                    label = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = habit.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    },
                                    selected = isSelected,
                                    onClick = {
                                        viewModel.selectHabit(habit.id)
                                        activeTab = 0
                                        scope.launch { drawerState.close() }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        unselectedContainerColor = Color.Transparent,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.Star else Icons.Default.Check,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(12.dp))

                        // Quick Add Habit button
                        Button(
                            onClick = {
                                scope.launch { drawerState.close() }
                                showAddDialog = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("新增習慣打卡", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                topBar = {
                    @OptIn(ExperimentalMaterial3Api::class)
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        drawerState.open()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "開啟側欄選單",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "習慣打卡曆",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { activeTab = 4 },
                                modifier = Modifier.testTag("settings_center_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "設定中心",
                                    tint = if (activeTab == 4) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    content = {
                        val items = listOf("月曆打卡", "數據統計", "提醒設定", "項目設定")
                        val icons = listOf(
                            Icons.Default.DateRange,
                            Icons.Default.Check,
                            Icons.Default.Notifications,
                            Icons.Default.Edit
                        )
                        items.forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = activeTab == index,
                                onClick = { activeTab = index },
                                icon = {
                                    Icon(
                                        imageVector = icons[index],
                                        contentDescription = label,
                                        tint = if (activeTab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                )
                            )
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState(), enabled = activeTab != 1),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Spacer(modifier = Modifier.height(2.dp))

            // Active Habit Selector Header Card
            if (activeTab != 4) {
                activeHabit?.let { habit ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 17.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val monthPrefix = String.format("%04d-%02d-", year, month + 1)
                            val checkedCount = checkIns.count { it.dateString.startsWith(monthPrefix) }
                            val activeRateText = "本月已完成 $checkedCount 天 🎯"

                            Box(
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        CircleShape
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = activeRateText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(9.dp))
            }

            // Animated slide content swap
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally { width -> width } + fadeIn() with
                                slideOutHorizontally { width -> -width } + fadeOut()
                    } else {
                        slideInHorizontally { width -> -width } + fadeIn() with
                                slideOutHorizontally { width -> width } + fadeOut()
                    }.using(SizeTransform(clip = false))
                },
                label = "tab_content_anim"
            ) { targetTab ->
                when (targetTab) {
                    0 -> {
                        HabitCalendarView(
                            year = year,
                            month = month,
                            checkIns = checkIns,
                            onDayClick = { clickedDateString ->
                                val wasChecked = checkIns.any { it.dateString == clickedDateString }
                                val todayCal = Calendar.getInstance()
                                val todayDateString = String.format(java.util.Locale.US, "%04d-%02d-%02d", todayCal.get(Calendar.YEAR), todayCal.get(Calendar.MONTH) + 1, todayCal.get(Calendar.DAY_OF_MONTH))

                                if (wasChecked && clickedDateString != todayDateString) {
                                    dateStringForCancelConfirm = clickedDateString
                                } else {
                                    viewModel.toggleCheckIn(clickedDateString)
                                    val toastMsg = if (wasChecked) "已取消打卡 🌧️" else "打卡成功！繼續保持 🔥"
                                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onMonthNavigate = { delta ->
                                viewModel.navigateMonth(delta)
                            }
                        )
                    }
                    1 -> {
                        HabitStatsView(
                            year = year,
                            month = month,
                            checkIns = checkIns
                        )
                    }
                    2 -> {
                        ReminderSettingsView(
                            habit = activeHabit,
                            onSaveSettings = { enabled, timesString ->
                                viewModel.updateReminder(enabled, timesString)
                                val toastText = if (enabled) {
                                    "每日打卡提醒設定已儲存 ⏰"
                                } else {
                                    "打卡提醒已取消 📴"
                                }
                                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                            }
                        )
                    }
                    3 -> {
                        HabitItemSettingsView(
                            habit = activeHabit,
                            onRenameHabit = { newName ->
                                viewModel.renameActiveHabit(newName)
                            },
                            onDeleteHabit = {
                                viewModel.deleteCurrentHabit()
                                activeTab = 0
                            },
                            onAddNewHabit = { name ->
                                viewModel.addNewHabit(name)
                            }
                        )
                    }
                    4 -> {
                        SettingsCenterView(
                            solidColorIndex = solidColorIndex,
                            onSolidColorIndexChange = onSolidColorIndexChange,
                            bgColorIndex = bgColorIndex,
                            onBgColorIndexChange = onBgColorIndexChange,
                            customBgPath = customBgPath,
                            onCustomBgPathChange = onCustomBgPathChange,
                            backgroundPresetIndex = backgroundPresetIndex,
                            onBackgroundPresetIndexChange = onBackgroundPresetIndexChange,
                            uiMode = uiMode,
                            onUiModeChange = onUiModeChange,
                            onGenerateMockData = {
                                viewModel.generateMockData()
                                Toast.makeText(context, "已隨機產生美觀打卡數據！🎮🎯", Toast.LENGTH_SHORT).show()
                            },
                            onClearAllData = {
                                viewModel.clearAllDataAndReset()
                                Toast.makeText(context, "已清除所有習慣打卡數據與提醒 🗑️✨", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

    // Dialog overlay: Rename Active Habit
    if (showEditDialog) {
        var habitNameInput by remember { mutableStateOf(activeHabit?.name ?: "") }
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { showEditDialog = false },
            title = { Text("修改習慣名稱", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = habitNameInput,
                    onValueChange = { habitNameInput = it },
                    placeholder = { Text("例如：每日走 10000 步") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_habit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (habitNameInput.isNotBlank()) {
                            viewModel.renameActiveHabit(habitNameInput)
                            showEditDialog = false
                            Toast.makeText(context, "習慣已重新命名", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text("確定變更")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // Dialog overlay: Confirm Cancel Non-Today Check-In
    dateStringForCancelConfirm?.let { dateString ->
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { dateStringForCancelConfirm = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text("取消非今日打卡？", fontWeight = FontWeight.Bold) },
            text = {
                Text("您確定要取消 $dateString 的打卡紀錄嗎？\n這將移除此日期的打卡歷史。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.toggleCheckIn(dateString)
                        dateStringForCancelConfirm = null
                        Toast.makeText(context, "已取消打卡 🌧️", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_cancel_check_in_button")
                ) {
                    Text("確認取消")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dateStringForCancelConfirm = null },
                    modifier = Modifier.testTag("dismiss_cancel_check_in_button")
                ) {
                    Text("保留紀錄")
                }
            }
        )
    }

    // Dialog overlay: Add New Habit
    if (showAddDialog) {
        var newHabitName by remember { mutableStateOf("") }
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { showAddDialog = false },
            title = { Text("建立新打卡目標", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newHabitName,
                    onValueChange = { newHabitName = it },
                    placeholder = { Text("例如：做伏地挺身 30 下 💪") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_habit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newHabitName.isNotBlank()) {
                            viewModel.addNewHabit(newHabitName)
                            showAddDialog = false
                            Toast.makeText(context, "已新增習慣：$newHabitName", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_add_habit_button")
                ) {
                    Text("創建儲存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("取消")
                }
            }
        )
    }


    }
}

@Composable
fun HabitItemSettingsView(
    habit: Habit?,
    onRenameHabit: (String) -> Unit,
    onDeleteHabit: () -> Unit,
    onAddNewHabit: (String) -> Unit
) {
    if (habit == null) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier.padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "請先選擇或建立一個習慣目標 🎯",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var habitNameInput by remember(habit.id) { mutableStateOf(habit.name) }
    var isFirstLoadName by remember(habit.id) { mutableStateOf(true) }

    LaunchedEffect(habitNameInput) {
        if (isFirstLoadName) {
            isFirstLoadName = false
            return@LaunchedEffect
        }
        if (habitNameInput.isNotBlank() && habitNameInput != habit.name) {
            kotlinx.coroutines.delay(600)
            onRenameHabit(habitNameInput)
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddDialogLocal by remember { mutableStateOf(false) }
    var newHabitNameLocal by remember { mutableStateOf("") }
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "該項目習慣的設定",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // Edit Name Section
            Text(
                text = "修改習慣名稱",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = habitNameInput,
                onValueChange = { habitNameInput = it },
                placeholder = { Text("例如：每日慢跑 30 分鐘 🏃‍♂️") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_settings_rename_input")
            )

            val nameStatusText = when {
                habitNameInput.isBlank() -> "名稱不能為空白 ⚠️"
                habitNameInput == habit.name -> "名稱已自動儲存 ✨"
                else -> "儲存中..."
            }
            val nameStatusColor = when {
                habitNameInput.isBlank() -> MaterialTheme.colorScheme.error
                habitNameInput == habit.name -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val nameStatusIcon = when {
                habitNameInput.isBlank() -> Icons.Default.Warning
                habitNameInput == habit.name -> Icons.Default.CheckCircle
                else -> Icons.Default.Refresh
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            ) {
                Icon(
                    imageVector = nameStatusIcon,
                    contentDescription = null,
                    tint = nameStatusColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = nameStatusText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = nameStatusColor
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

            // Add other habits
            Text(
                text = "新增其他習慣目標",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Button(
                onClick = { showAddDialogLocal = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("habit_settings_add_other_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("建立新打卡項目", fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

            // Delete current habit section
            Text(
                text = "危險區域",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error
            )

            Button(
                onClick = { showDeleteConfirm = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("habit_settings_delete_button")
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("刪除當前這個習慣", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("確定刪除此習慣？", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            text = { Text("這會將「${habit.name}」習慣的所有打卡紀錄、設定一併永久刪除且無法復原喔！") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteHabit()
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_habit_button")
                ) {
                    Text("確定刪除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showAddDialogLocal) {
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { showAddDialogLocal = false },
            title = { Text("建立新打卡目標", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newHabitNameLocal,
                    onValueChange = { newHabitNameLocal = it },
                    placeholder = { Text("例如：每天看書 30 頁 📖") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_add_habit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newHabitNameLocal.isNotBlank()) {
                            onAddNewHabit(newHabitNameLocal)
                            newHabitNameLocal = ""
                            showAddDialogLocal = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_local_add_habit_button")
                ) {
                    Text("創建儲存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialogLocal = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun SegmentedControl(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val tabs = listOf("月曆打卡", "數據統計", "提醒設定")
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                val isSelected = selectedTab == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                        .clickable { onTabSelected(index) }
                        .padding(vertical = 12.dp)
                        .testTag("tab_button_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun ReminderSettingsView(
    habit: Habit?,
    onSaveSettings: (Boolean, String) -> Unit
) {
    if (habit == null) return

    val context = LocalContext.current
    var isReminderEnabled by remember(habit.id) { mutableStateOf(habit.isReminderEnabled) }
    var reminderTimesList by remember(habit.id) {
        mutableStateOf<List<Pair<Int, Int>>>(ReminderScheduler.parseReminderTimes(habit))
    }
    var isFirstLoad by remember(habit.id) { mutableStateOf(true) }

    LaunchedEffect(isReminderEnabled, reminderTimesList) {
        if (isFirstLoad) {
            isFirstLoad = false
            return@LaunchedEffect
        }
        val timesString = reminderTimesList.joinToString(",") { String.format("%02d:%02d", it.first, it.second) }
        onSaveSettings(isReminderEnabled, timesString)
    }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp)
        ) {
            // Header toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "每日推送提醒",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "開啟後，系統將在指定的多個時間提醒您進行今天有沒有做「${habit.name}」的紀錄。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isReminderEnabled,
                    onCheckedChange = { isReminderEnabled = it },
                    modifier = Modifier.testTag("reminder_active_switch")
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (isReminderEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                
                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "設定提醒時間",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    TextButton(
                        onClick = {
                            android.app.TimePickerDialog(
                                context,
                                { _, selectedHour, selectedMinute ->
                                    val newTime = Pair(selectedHour, selectedMinute)
                                    if (!reminderTimesList.contains(newTime)) {
                                        reminderTimesList = (reminderTimesList + newTime)
                                            .sortedWith(compareBy({ it.first }, { it.second }))
                                    }
                                },
                                12,
                                0,
                                true
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("新增提醒時間")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (reminderTimesList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "尚未新增任何提醒時間，請點擊右上角新增 ⏰",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        reminderTimesList.forEachIndexed { index, time ->
                            val (hour, minute) = time

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.clickable {
                                            android.app.TimePickerDialog(
                                                context,
                                                { _, selectedHour, selectedMinute ->
                                                    val updatedList = reminderTimesList.toMutableList()
                                                    updatedList[index] = Pair(selectedHour, selectedMinute)
                                                    reminderTimesList = updatedList.distinct()
                                                        .sortedWith(compareBy({ it.first }, { it.second }))
                                                },
                                                hour,
                                                minute,
                                                true
                                            ).show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = String.format("%02d : %02d", hour, minute),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "編輯",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val updated = reminderTimesList.toMutableList()
                                            updated.removeAt(index)
                                            reminderTimesList = updated
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "刪除時間",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "設定已自動儲存 ⏰",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsCenterView(
    solidColorIndex: Int,
    onSolidColorIndexChange: (Int) -> Unit,
    bgColorIndex: Int,
    onBgColorIndexChange: (Int) -> Unit,
    customBgPath: String?,
    onCustomBgPathChange: (String?) -> Unit,
    backgroundPresetIndex: Int,
    onBackgroundPresetIndexChange: (Int) -> Unit,
    uiMode: Int,
    onUiModeChange: (Int) -> Unit,
    onGenerateMockData: () -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current

    // Launcher to request notification permission dynamically in dev mode if missing
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(context, "通知權限已取得！請再次點擊「發送測試通知」🎉", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "未取得通知權限，無法顯示通知！😥", Toast.LENGTH_LONG).show()
        }
    }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "設定中心與主題",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // UI Mode Preferences
            Text(
                text = "UI 顯示主題 (深淺/跟隨)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // System mode
                Button(
                    onClick = { onUiModeChange(0) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiMode == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "跟隨系統",
                        color = if (uiMode == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Light mode
                Button(
                    onClick = { onUiModeChange(1) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiMode == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "淺色模式",
                        color = if (uiMode == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Dark mode
                Button(
                    onClick = { onUiModeChange(2) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiMode == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "深色模式",
                        color = if (uiMode == 2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

            // Color Selection Controls (available for both modes)
            Text(
                text = "選擇主題色調",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            val solidColors = listOf(
                Triple("蔚藍海", Color(0xFF2E689C), 0),
                Triple("蜜桃橘", Color(0xFFE26D52), 1),
                Triple("晴空綠", Color(0xFF4A8C5E), 2),
                Triple("薰衣草", Color(0xFF6750A4), 3),
                Triple("煙燻灰", Color(0xFF424E5A), 4)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                solidColors.forEach { (name, color, index) ->
                    val isSelected = solidColorIndex == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable { onSolidColorIndexChange(index) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已選",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

            // Background Color Selection Controls
            Text(
                text = "選擇背景色調",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            val bgColorsInfo = listOf(
                Triple("預設藍灰", Color(0xFFF8FAFC), Color(0xFF0F172A)),
                Triple("極簡純粹", Color(0xFFFFFFFF), Color(0xFF0A0A0A)),
                Triple("溫慢杏色", Color(0xFFFAF6EE), Color(0xFF1C1A17)),
                Triple("雅緻粉櫻", Color(0xFFFFF0F5), Color(0xFF1E121E)),
                Triple("清新薄荷", Color(0xFFF2F9F3), Color(0xFF0E1A11)),
                Triple("靜謐冰藍", Color(0xFFF0F5FA), Color(0xFF0B132B))
            )

            val isDark = when (uiMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bgColorsInfo.forEachIndexed { index, (name, lightColor, darkColor) ->
                    val isSelected = bgColorIndex == index
                    val previewColor = if (isDark) darkColor else lightColor
                    val borderColor = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                    
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clickable { onBgColorIndexChange(index) }
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(previewColor)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = borderColor,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                val checkTint = if (isDark) {
                                    if (previewColor == Color(0xFF0A0A0A)) Color.White else Color.White
                                } else {
                                    if (previewColor == Color(0xFFFFFFFF)) Color.Black else Color.Black
                                }
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已選",
                                    tint = checkTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }


            // --- DEV MODE SECTION ---
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))

            var devModeEnabled by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = if (devModeEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "開發者測試模式",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "提供隨機模擬數據與清除功能",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = devModeEnabled,
                    onCheckedChange = { devModeEnabled = it }
                )
            }

            AnimatedVisibility(
                visible = devModeEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "開發者測試功能區",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Text(
                        text = "本模式用於快速產生或抹除打卡資料，操作後將直接寫入本機 Room 資料庫。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Generate Mock Data Button
                        Button(
                            onClick = onGenerateMockData,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "產生隨機資料",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        // Clear All Data Button
                        Button(
                            onClick = onClearAllData,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "刪除所有資料",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    // Test Notification Button
                    Button(
                        onClick = {
                            val channelId = "habit_high_priority_channel"
                            val notificationId = 9999

                            // Check and request permission if on Android 13+
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                
                                if (!hasPerm) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@Button
                                }
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val name = "習慣推送提醒"
                                val descriptionText = "提醒您完成今日的打卡任務"
                                val importance = android.app.NotificationManager.IMPORTANCE_HIGH
                                val channel = android.app.NotificationChannel(channelId, name, importance).apply {
                                    description = descriptionText
                                    enableVibration(true)
                                    enableLights(true)
                                    setShowBadge(true)
                                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                                }
                                val notificationManager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                                notificationManager.createNotificationChannel(channel)
                            }

                            val intent = android.content.Intent(context, MainActivity::class.java).apply {
                                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                            val pendingIntent = android.app.PendingIntent.getActivity(
                                context,
                                notificationId,
                                intent,
                                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                            )

                            val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
                                .setSmallIcon(android.R.drawable.ic_dialog_info)
                                .setContentTitle("習慣打卡測試通知 🧪")
                                .setContentText("這是一則測試通知！恭喜您成功啟動開發者測試功能。 🎉")
                                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
                                .setDefaults(androidx.core.app.NotificationCompat.DEFAULT_ALL)
                                .setContentIntent(pendingIntent)
                                .setAutoCancel(true)

                            try {
                                val notificationManager = androidx.core.app.NotificationManagerCompat.from(context)
                                notificationManager.notify(notificationId, builder.build())
                                Toast.makeText(context, "測試通知已發送！🔔", Toast.LENGTH_SHORT).show()
                            } catch (e: SecurityException) {
                                Toast.makeText(context, "發送失敗：缺乏通知權限 😥", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "發送測試通知",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

fun saveUriToInternalStorage(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val outputFile = java.io.File(context.filesDir, "custom_background.jpg")
        val outputStream = java.io.FileOutputStream(outputFile)
        inputStream.use { input ->
            outputStream.use { output ->
                input.copyTo(output)
            }
        }
        outputFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
