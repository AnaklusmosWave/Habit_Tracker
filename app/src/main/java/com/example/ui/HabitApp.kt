package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.*
import com.example.ui.theme.Appearance
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitApp(model: HabitViewModel, appearance: Appearance, onAppearance: (Appearance) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val section by model.section.collectAsStateWithLifecycle()
    val active = state as? HabitState.Ready
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    var adding by rememberSaveable { mutableStateOf(false) }
    var exportId by rememberSaveable { mutableStateOf<Int?>(null) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) exportId?.let { model.exportHabit(it, uri) }
        exportId = null
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            adding = false
            model.importHabit(uri)
        }
    }
    var previous by rememberSaveable { mutableStateOf(Section.Calendar) }
    val inSettings = section == Section.Settings
    val openDrawer: () -> Unit = { scope.launch { drawer.open() } }
    val goBack = { model.show(if (inSettings) previous else Section.Calendar) }

    LaunchedEffect(model) {
        model.messages.collect { messages.showSnackbar(it) }
    }
    BackHandler(!drawer.isOpen && section != Section.Calendar, onBack = goBack)
    ModalNavigationDrawer(
        drawerState = drawer,
        // A rightward drag on a closed drawer belongs to the pager or daily note.
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            HabitDrawer(
                isOpen = drawer.isOpen,
                habits = active?.habits.orEmpty(),
                selected = active?.habit?.id,
                onReorder = model::reorder,
                onSelect = {
                    model.selectHabit(it)
                    scope.launch { drawer.close() }
                },
                onAdd = {
                    scope.launch { drawer.close() }
                    adding = true
                }
            )
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(messages) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (inSettings) "設定中心" else stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        if (inSettings) {
                            IconButton(onClick = goBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                            }
                        } else {
                            IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "開啟側欄選單") }
                        }
                    },
                    actions = {
                        if (!inSettings) {
                            IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "新增習慣") }
                            IconButton(
                                onClick = {
                                    previous = section
                                    model.show(Section.Settings)
                                },
                                modifier = Modifier.testTag("settings_center_button")
                            ) { Icon(Icons.Default.Settings, "設定中心") }
                        }
                    }
                )
            },
            bottomBar = {
                if (!inSettings && active != null) HabitNavigation(section, model::show)
            }
        ) { padding ->
            Box(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (!inSettings && active != null) {
                    val current = pages.indexOfFirst { it.first == section }
                    val pager = rememberPagerState(initialPage = current) { pages.size }
                    LaunchedEffect(section) {
                        if (pager.settledPage != current) pager.scrollToPage(current)
                        snapshotFlow { pager.settledPage }.collect { page ->
                            if (page != current) model.show(pages[page].first)
                        }
                    }
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize().testTag("habit_pages"),
                        verticalAlignment = Alignment.Top
                    ) { index ->
                        val page = pages[index].first
                        if (page == Section.Daily) {
                            DailyCheckInView(
                                habits = active.habits,
                                today = active.progress.today,
                                records = active.todayRecords,
                                onRecord = model::recordToday,
                                onUndo = model::undoToday
                            )
                        } else key(active.habit.id) {
                            PageColumn {
                                HabitPage(active, page, model, onAdd = { adding = true }, onExport = {
                                    exportId = active.habit.id
                                    val name = active.habit.name.take(50).replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
                                    saveFile.launch("$name.txt")
                                })
                            }
                        }
                    }
                } else {
                    PageColumn {
                        when {
                            inSettings -> SettingsCenterView(appearance, onAppearance, model::addExamples, model::clear)
                            state == HabitState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            state == HabitState.Failed -> EmptyPage(
                                "無法讀取本機資料", "紀錄未被清除，請重試。", "重新載入", model::retry
                            )
                            else -> EmptyPage(
                                "從一個小目標開始", "新增想養成的習慣，每天都能在月曆上記一筆。", "新增習慣"
                            ) { adding = true }
                        }
                    }
                }
            }
        }
    }
    if (adding) {
        AddHabitDialog(
            onDismiss = { adding = false },
            onImport = { openFile.launch(arrayOf("text/plain")) },
            onAdd = {
                model.addHabit(it)
                adding = false
            }
        )
    }
}

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun HabitPage(
    state: HabitState.Ready,
    section: Section,
    model: HabitViewModel,
    onAdd: () -> Unit,
    onExport: () -> Unit
) {
    val habit = state.habit
    val progress = state.progress
    if (section != Section.Calendar) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.DateRange, null)
                Text(
                    habit.name, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    when (section) {
        Section.Calendar -> HabitCalendarView(
            name = habit.name,
            progress = progress,
            onSetChecked = { date, checked -> model.setChecked(habit.id, date, checked) },
            onNavigate = model::navigateMonth,
            onToday = model::goToToday
        )
        Section.Stats -> {
            val history = remember(habit.id, progress.today) { model.streaks(habit.id, progress.today) }
            val streaks by history.collectAsStateWithLifecycle(initialValue = null)
            HabitStatsView(progress, streaks, model::navigateMonth, model::goToToday)
        }
        Section.Reminders -> ReminderSettingsView(habit) { enabled, times ->
            model.updateReminder(habit.id, enabled, times)
        }
        Section.Habit -> HabitItemSettingsView(
            habit, onRename = { model.rename(habit.id, it) }, onAdd = onAdd, onExport = onExport,
            onDelete = { model.deleteHabit(habit.id) }
        )
        Section.Daily, Section.Settings -> Unit
    }
}

private val pages = listOf(
    Triple(Section.Daily, "每日打卡", Icons.Default.Done),
    Triple(Section.Calendar, "月曆打卡", Icons.Default.DateRange),
    Triple(Section.Stats, "數據統計", Icons.Default.CheckCircle),
    Triple(Section.Reminders, "提醒設定", Icons.Default.Notifications),
    Triple(Section.Habit, "項目設定", Icons.Default.Edit)
)

@Composable
private fun HabitNavigation(selected: Section, onSelect: (Section) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        for ((page, label, icon) in pages) {
            NavigationBarItem(
                selected = selected == page,
                onClick = { onSelect(page) },
                icon = { Icon(icon, null) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun EmptyPage(title: String, description: String, action: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(Icons.Default.DateRange, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onClick) { Text(action) }
    }
}
