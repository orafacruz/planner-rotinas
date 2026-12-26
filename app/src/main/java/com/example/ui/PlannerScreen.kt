package com.example.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import com.example.data.ExportHelper
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Task
import com.example.notifications.NotificationHelper
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.example.data.ImportHelper
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun PlannerScreen(viewModel: PlannerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val routineCounts by viewModel.routineCounts.collectAsStateWithLifecycle()
    val routineGoals by viewModel.routineGoals.collectAsStateWithLifecycle()
    val routineNegativeStatus by viewModel.routineNegativeStatus.collectAsStateWithLifecycle()
    val routineHistory by viewModel.routineHistory.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val routineCategories by viewModel.routineCategories.collectAsStateWithLifecycle()
    val routineCategoryMap by viewModel.routineCategoryMap.collectAsStateWithLifecycle()
    val cloudUserEmail by viewModel.cloudUserEmail.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    var showSettingsDialog by remember { mutableStateOf(false) }
    var isCloudAuthBusy by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showAddRoutineDialog by remember { mutableStateOf(false) }
    var createNoteSignal by remember { mutableStateOf(0) }
    var isNoteEditorOpen by remember { mutableStateOf(false) }
    val cloudUid = remember(cloudUserEmail) { Firebase.auth.currentUser?.uid }
    var lastTaskViewMode by rememberSaveable { mutableStateOf(ViewMode.DAILY) }
    LaunchedEffect(uiState.viewMode) {
        if (uiState.viewMode == ViewMode.DAILY || uiState.viewMode == ViewMode.WEEKLY || uiState.viewMode == ViewMode.MONTHLY) {
            lastTaskViewMode = uiState.viewMode
        }
    }
    val isTasksTabSelected = uiState.viewMode == ViewMode.DAILY || uiState.viewMode == ViewMode.WEEKLY || uiState.viewMode == ViewMode.MONTHLY
    val isNotificationsEnabled by viewModel.isNotificationsEnabled.collectAsStateWithLifecycle()
    val reminderTimeframeMinutes by viewModel.reminderTimeframeMinutes.collectAsStateWithLifecycle()
    
    val notificationHelper = remember { NotificationHelper(context) }

    val filteredTasks = remember(allTasks, uiState.searchQuery, uiState.selectedTag) {
        var list = allTasks
        if (uiState.selectedTag != "Todos") {
            list = list.filter { it.tag == uiState.selectedTag }
        }
        if (uiState.searchQuery.isNotBlank()) {
            list = list.filter {
                it.title.contains(uiState.searchQuery, ignoreCase = true) ||
                it.description.contains(uiState.searchQuery, ignoreCase = true)
            }
        }
        list
    }

    var pendingSyncMode by remember { mutableStateOf(com.example.data.SyncMode.TWO_WAY) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
                if (account != null) {
                    if (pendingSyncMode == com.example.data.SyncMode.CALENDAR_SYNC) {
                        viewModel.syncWithGoogleCalendar(context, account.account?.name ?: "")
                    } else {
                        viewModel.syncWithGoogleDrive(context, account, pendingSyncMode)
                    }
                } else {
                    viewModel.setSyncError("Não foi possível obter a conta do Google.")
                }
            } catch (e: com.google.android.gms.common.api.ApiException) {
                val errorDetails = when (e.statusCode) {
                    12500 -> "Erro 12500: O aplicativo requer chave SHA-1 e ID do Cliente OAuth configurados no Google Cloud Console com permissão do Google Drive."
                    10 -> "Erro 10 (DEVELOPER_ERROR): Assinatura/SHA-1 do aplicativo não cadastrada no Google Cloud Console."
                    7 -> "Erro 7: Falha de conexão de rede."
                    12501 -> "Sincronização cancelada pelo usuário."
                    else -> "Erro no Google Sign-In (Código ${e.statusCode}): ${e.localizedMessage}"
                }
                viewModel.setSyncError(errorDetails)
                Toast.makeText(context, errorDetails, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                val msg = "Erro ao conectar com o Google Drive: ${e.localizedMessage}"
                viewModel.setSyncError(msg)
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        } else {
            viewModel.setSyncError("Sincronização cancelada ou falha no login Google (Código de resultado: ${result.resultCode}).")
        }
    }

    fun initiateGoogleSignIn(mode: com.example.data.SyncMode) {
        pendingSyncMode = mode
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
            .requestScopes(Scope("https://www.googleapis.com/auth/calendar"))
            .requestScopes(Scope("https://www.googleapis.com/auth/calendar.events"))
            .requestEmail()
            .build()
        val mGoogleSignInClient = GoogleSignIn.getClient(context, gso)
        googleSignInLauncher.launch(mGoogleSignInClient.signInIntent)
    }

    val importDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val result = ImportHelper.parseCsv(context, it)
            viewModel.importData(result)
            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionState = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
        LaunchedEffect(Unit) {
            if (!permissionState.status.isGranted) {
                permissionState.launchPermissionRequest()
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (uiState.viewMode != ViewMode.ROUTINES && !(uiState.viewMode == ViewMode.NOTES && isNoteEditorOpen)) {
                TopAppBar(
                    title = {
                        Text(
                            text = when (uiState.viewMode) {
                                ViewMode.INSIGHTS -> "Insights"
                                ViewMode.NOTES -> "Notas"
                                else -> "Tarefas"
                            },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    actions = {
                        if (isTasksTabSelected) {
                            IconButton(onClick = { showCategoriesDialog = true }) {
                                Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Categorias de Tarefas", tint = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                        IconButton(onClick = { viewModel.toggleTheme() }) {
                            Icon(if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Alternar Tema", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Refresh, contentDescription = "Rotinas") },
                    label = { Text("Rotinas", maxLines = 1) },
                    selected = uiState.viewMode == ViewMode.ROUTINES,
                    onClick = { viewModel.setViewMode(ViewMode.ROUTINES) },
                    modifier = Modifier.testTag("nav_tab_routines")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Checklist, contentDescription = "Tarefas") },
                    label = { Text("Tarefas", maxLines = 1) },
                    selected = isTasksTabSelected,
                    onClick = { viewModel.setViewMode(lastTaskViewMode) },
                    modifier = Modifier.testTag("nav_tab_tasks")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Insights") },
                    label = { Text("Insights", maxLines = 1) },
                    selected = uiState.viewMode == ViewMode.INSIGHTS,
                    onClick = { viewModel.setViewMode(ViewMode.INSIGHTS) },
                    modifier = Modifier.testTag("nav_tab_insights")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Description, contentDescription = "Notas") },
                    label = { Text("Notas", maxLines = 1) },
                    selected = uiState.viewMode == ViewMode.NOTES,
                    onClick = { viewModel.setViewMode(ViewMode.NOTES) },
                    modifier = Modifier.testTag("nav_tab_notes")
                )
            }
        },
        floatingActionButton = {
            when (uiState.viewMode) {
                ViewMode.ROUTINES -> FloatingActionButton(
                    onClick = { showAddRoutineDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("add_routine_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nova Rotina")
                }
                ViewMode.DAILY, ViewMode.WEEKLY -> FloatingActionButton(
                    onClick = { viewModel.setShowAddTaskDialog(true) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("add_task_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nova Tarefa")
                }
                ViewMode.NOTES -> if (!isNoteEditorOpen && !cloudUid.isNullOrBlank()) {
                    FloatingActionButton(
                        onClick = { createNoteSignal++ },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("add_note_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nova Nota")
                    }
                }
                ViewMode.MONTHLY, ViewMode.INSIGHTS -> Unit
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                if (isTasksTabSelected) {
                    val taskSubTabs = listOf(
                        ViewMode.DAILY to "Diário",
                        ViewMode.WEEKLY to "Semanal",
                        ViewMode.MONTHLY to "Mensal"
                    )
                    val selectedSubIndex = taskSubTabs.indexOfFirst { it.first == uiState.viewMode }.coerceAtLeast(0)
                    SecondaryTabRow(
                        selectedTabIndex = selectedSubIndex,
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        taskSubTabs.forEach { (mode, label) ->
                            Tab(
                                selected = uiState.viewMode == mode,
                                onClick = {
                                    lastTaskViewMode = mode
                                    viewModel.setViewMode(mode)
                                },
                                text = { Text(label, maxLines = 1, fontWeight = if (uiState.viewMode == mode) FontWeight.Bold else FontWeight.Medium) },
                                modifier = Modifier.testTag("tasks_subtab_${label.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text("Pesquisar tarefas...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                    val allTags = listOf("Todos") + categories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allTags.forEach { tag ->
                            FilterChip(
                                selected = uiState.selectedTag == tag,
                                onClick = { viewModel.setTagFilter(tag) },
                                label = { Text(tag) }
                            )
                        }
                    }
                }

                AnimatedContent(targetState = uiState.viewMode, label = "view_transition") { viewMode ->
                    when (viewMode) {
                        ViewMode.DAILY -> DailyView(filteredTasks, uiState.selectedDateMillis, viewModel, categories)
                        ViewMode.WEEKLY -> WeeklyView(filteredTasks, uiState.selectedDateMillis, viewModel, categories)
                        ViewMode.MONTHLY -> MonthlyView(
                            filteredTasks,
                            uiState.selectedDateMillis,
                            viewModel,
                            categories,
                            viewModel.routineHistory.collectAsStateWithLifecycle().value,
                            viewModel.routineComments.collectAsStateWithLifecycle().value
                        )
                        ViewMode.ROUTINES -> RoutinesView(
                            routines = routines,
                            routineCounts = routineCounts,
                            yesterdayRoutineCounts = viewModel.yesterdayRoutineCounts.collectAsStateWithLifecycle().value,
                            routineGoals = viewModel.routineGoals.collectAsStateWithLifecycle().value,
                            routineWeeklyGoals = viewModel.routineWeeklyGoals.collectAsStateWithLifecycle().value,
                            weeklyRoutineDaysCompleted = viewModel.weeklyRoutineDaysCompleted.collectAsStateWithLifecycle().value,
                            routineNegativeStatus = viewModel.routineNegativeStatus.collectAsStateWithLifecycle().value,
                            weeklyRoutineRates = viewModel.weeklyRoutineRates.collectAsStateWithLifecycle().value,
                            routineHistoryMap = viewModel.routineHistoryMap.collectAsStateWithLifecycle().value,
                            routineCategories = routineCategories,
                            routineCategoryMap = routineCategoryMap,
                            routineStreaks = viewModel.routineStreaks.collectAsStateWithLifecycle().value,
                            isSoundEnabled = viewModel.isSoundEnabled.collectAsStateWithLifecycle().value,
                            isDarkMode = isDarkMode,
                            targetRoutine = uiState.targetRoutine,
                            clearTargetRoutine = { viewModel.clearTargetRoutine() },
                            onToggleSound = { viewModel.toggleSound() },
                            onToggleTheme = { viewModel.toggleTheme() },
                            onOpenSettings = { showSettingsDialog = true },
                            onIncrement = { viewModel.incrementRoutine(it) },
                            onDecrement = { viewModel.decrementRoutine(it) },
                            onIncrementYesterday = { viewModel.incrementYesterdayRoutine(it) },
                            onDecrementYesterday = { viewModel.decrementYesterdayRoutine(it) },
                            onAddRoutine = { name, isNeg, dailyGoal, weeklyGoal, catId ->
                                viewModel.addRoutine(name, isNeg, dailyGoal, weeklyGoal, catId)
                            },
                            onRemoveRoutine = { viewModel.removeRoutine(it) },
                            onRenameRoutine = { oldName, newName -> viewModel.renameRoutine(oldName, newName) },
                            onReorder = { viewModel.reorderRoutines(it) },
                            onSetRoutineGoal = { r, g -> viewModel.setRoutineGoal(r, g) },
                            onSetRoutineWeeklyGoal = { r, g -> viewModel.setRoutineWeeklyGoal(r, g) },
                            onSetRoutineNegative = { r, n -> viewModel.setRoutineNegative(r, n) },
                            onSetRoutineCategory = { r, catId -> viewModel.setRoutineCategory(r, catId) },
                            onAddRoutineCategory = { name, colorKey, iconKey ->
                                viewModel.addRoutineCategory(name, colorKey, iconKey)
                            },
                            onUpdateRoutineCategory = { cat -> viewModel.updateRoutineCategory(cat) },
                            onDeleteRoutineCategory = { catId -> viewModel.deleteRoutineCategory(catId) },
                            onReorderRoutineCategories = { order -> viewModel.reorderRoutineCategories(order) },
                            routineEligibleDays = viewModel.routineEligibleDays.collectAsStateWithLifecycle().value,
                            onSetAllRoutineEligibleDays = { matrix -> viewModel.setAllRoutineEligibleDays(matrix) },
                            routineComments = viewModel.routineComments.collectAsStateWithLifecycle().value,
                            onSetRoutineComment = { date, routine, comment -> viewModel.setRoutineComment(date, routine, comment) },
                            showAddRoutineDialog = showAddRoutineDialog,
                            onDismissAddRoutineDialog = { showAddRoutineDialog = false },
                            onRequestAddRoutine = { showAddRoutineDialog = true }
                        )
                        ViewMode.INSIGHTS -> InsightsDashboard(allTasks, viewModel, categories)
                        ViewMode.NOTES -> NotesView(
                            cloudUid = cloudUid,
                            onOpenSettings = { showSettingsDialog = true },
                            openCreateSignal = createNoteSignal,
                            onEditorVisibilityChange = { open -> isNoteEditorOpen = open }
                        )
                    }
                }
            }
        }
    }

    if (uiState.showAddTaskDialog) {
        AddTaskDialog(
            categories = categories,
            onDismiss = { viewModel.setShowAddTaskDialog(false) },
            onConfirm = { title, desc, timeInMillis, recurrence, hasTime, tag, isHighPriority ->
                viewModel.addTask(title, desc, timeInMillis, recurrence, hasTime, tag, isHighPriority)
                viewModel.setShowAddTaskDialog(false)
            }
        )
    }

    if (uiState.editingTask != null) {
        val taskToEdit = uiState.editingTask!!
        AddTaskDialog(
            categories = categories,
            initialTask = taskToEdit,
            onDismiss = { viewModel.setEditingTask(null) },
            onConfirm = { title, desc, timeInMillis, recurrence, hasTime, tag, isHighPriority ->
                val updatedTask = taskToEdit.copy(
                    title = title,
                    description = desc,
                    dateMillis = timeInMillis,
                    recurrence = recurrence,
                    hasTime = hasTime,
                    tag = tag,
                    isHighPriority = isHighPriority,
                    isSynced = false
                )
                viewModel.updateTask(updatedTask)
                viewModel.setEditingTask(null)
            }
        )
    }
    
    if (showSettingsDialog) {
        SettingsDialog(
            isNotificationsEnabled = isNotificationsEnabled,
            onToggleNotifications = { viewModel.toggleNotifications() },
            reminderTimeframeMinutes = reminderTimeframeMinutes,
            onReminderTimeframeChange = { viewModel.setReminderTimeframeMinutes(it) },
            isSyncing = uiState.isSyncing,
            syncMessage = uiState.syncMessage,
            isSyncError = uiState.isSyncError,
            cloudUserEmail = cloudUserEmail,
            cloudSyncStatus = cloudSyncStatus,
            isCloudAuthBusy = isCloudAuthBusy,
            onCloudSignIn = {
                coroutineScope.launch {
                    isCloudAuthBusy = true
                    when (val result = GoogleAuthHelper.onGoogleSignInClicked(context)) {
                        is AuthResult.Success -> {
                            viewModel.attachCloudUser(result.uid, result.email)
                            Toast.makeText(context, "Sincronização em tempo real ativada!", Toast.LENGTH_SHORT).show()
                        }
                        AuthResult.Cancelled -> {
                            Toast.makeText(context, "Login cancelado.", Toast.LENGTH_SHORT).show()
                        }
                        AuthResult.NoAuthorizedAccount -> {
                            Toast.makeText(context, "Nenhuma conta Google disponível neste aparelho.", Toast.LENGTH_LONG).show()
                        }
                        is AuthResult.Error -> {
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                    isCloudAuthBusy = false
                }
            },
            onCloudSignOut = {
                coroutineScope.launch {
                    isCloudAuthBusy = true
                    viewModel.detachCloudUser()
                    GoogleAuthHelper.signOut(context)
                    isCloudAuthBusy = false
                    Toast.makeText(context, "Conta Google desconectada.", Toast.LENGTH_SHORT).show()
                }
            },
            onExportCsv = {
                val csvData = ExportHelper.generateCsv(
                    tasks = allTasks,
                    categories = categories,
                    routines = routines,
                    routineCounts = routineCounts,
                    routineGoals = routineGoals,
                    routineNegativeStatus = routineNegativeStatus,
                    routineHistory = routineHistory,
                    actionLogs = com.example.data.ActionLogger.getLogs(context)
                )
                ExportHelper.shareCsv(context, csvData)
            },
            onSaveLocalCsv = {
                val csvData = ExportHelper.generateCsv(
                    tasks = allTasks,
                    categories = categories,
                    routines = routines,
                    routineCounts = routineCounts,
                    routineGoals = routineGoals,
                    routineNegativeStatus = routineNegativeStatus,
                    routineHistory = routineHistory,
                    actionLogs = com.example.data.ActionLogger.getLogs(context)
                )
                ExportHelper.saveCsvLocally(context, csvData)
            },
            onImportData = {
                importDataLauncher.launch(arrayOf("text/plain", "text/comma-separated-values", "text/csv"))
            },
            onSyncCloud = { mode ->
                initiateGoogleSignIn(mode)
            },
            onSyncCalendar = {
                initiateGoogleSignIn(com.example.data.SyncMode.CALENDAR_SYNC)
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showCategoriesDialog) {
        CategoriesDialog(
            categories = categories,
            onAddCategory = { viewModel.addCategory(it) },
            onRemoveCategory = { viewModel.removeCategory(it) },
            onDismiss = { showCategoriesDialog = false },
            onSave = { newOrder ->
                viewModel.reorderCategories(newOrder)
                showCategoriesDialog = false
            }
        )
    }
    
    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val account = GoogleSignIn.getLastSignedInAccount(context)
            if (account != null) {
                viewModel.syncWithGoogleCalendar(context, account.account?.name ?: "")
            }
        } else {
            viewModel.cancelCalendarSync()
        }
    }
    
    uiState.calendarSyncAnalysis?.let { analysis ->
        if (analysis.authIntent != null) {
            // Require permissions
            LaunchedEffect(analysis.authIntent) {
                authLauncher.launch(analysis.authIntent)
            }
        } else {
            CalendarSyncDialog(
                analysisResult = analysis,
                onConfirm = {
                    val account = GoogleSignIn.getLastSignedInAccount(context)
                    if (account != null) {
                        viewModel.applyCalendarSync(context, account.account?.name ?: "", analysis)
                    }
                },
                onCancel = { viewModel.cancelCalendarSync() }
            )
        }
    }
}

@Composable
fun DailyView(allTasks: List<Task>, selectedDateMillis: Long, viewModel: PlannerViewModel, categories: List<String>) {
    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    val startOfDay = cal.timeInMillis
    cal.add(Calendar.DAY_OF_MONTH, 1)
    val endOfDay = cal.timeInMillis - 1

    val tasksForDay = allTasks.filter { it.dateMillis in startOfDay..endOfDay }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "HOJE, ${SimpleDateFormat("dd MMM", Locale("pt", "BR")).format(Date(selectedDateMillis)).uppercase(Locale("pt", "BR"))}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        if (tasksForDay.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sem tarefas agendadas.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasksForDay, key = { it.id }) { task ->
                    TaskCard(task, viewModel, modifier = Modifier.animateItem(), categories = categories)
                }
            }
        }
    }
}

@Composable
fun DashboardWidget(tasks: List<Task>) {
    val total = tasks.size
    val completed = tasks.count { it.isCompleted }
    val pending = total - completed
    val progress = if (total == 0) 0f else completed.toFloat() / total.toFloat()
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Progresso da Semana",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "$completed Concluídas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "$pending Pendentes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeeklyView(allTasks: List<Task>, selectedDateMillis: Long, viewModel: PlannerViewModel, categories: List<String>) {
    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val daysToMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
    cal.add(Calendar.DAY_OF_YEAR, -daysToMonday)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val startOfWeek = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 7)
    val endOfWeek = cal.timeInMillis - 1

    val tasksForWeek = allTasks.filter { it.dateMillis in startOfWeek..endOfWeek }

    // Group tasks by formatted date string (e.g., "15 - Seg")
    val groupedTasks = tasksForWeek.groupBy { task ->
        val taskCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
        val dayOfMonth = taskCal.get(Calendar.DAY_OF_MONTH)
        val dayOfWeekStr = when (taskCal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Seg"
            Calendar.TUESDAY -> "Ter"
            Calendar.WEDNESDAY -> "Qua"
            Calendar.THURSDAY -> "Qui"
            Calendar.FRIDAY -> "Sex"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
        val dateKey = taskCal.apply { 
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        Pair(dateKey, "$dayOfMonth - $dayOfWeekStr")
    }.toSortedMap(compareBy { it.first })

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
         Text(
            text = "ESTA SEMANA",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
         
         DashboardWidget(tasksForWeek)
         
         if (tasksForWeek.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sem tarefas agendadas para esta semana.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groupedTasks.forEach { (pairKey, tasksList) ->
                    stickyHeader {
                        Text(
                            text = pairKey.second,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .padding(vertical = 4.dp, horizontal = 8.dp)
                        )
                    }
                    items(tasksList.sortedBy { it.dateMillis }, key = { it.id }) { task ->
                        TaskCard(task, viewModel, modifier = Modifier.animateItem(), categories = categories)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyView(
    allTasks: List<Task>, 
    selectedDateMillis: Long, 
    viewModel: PlannerViewModel, 
    categories: List<String>,
    routineHistory: Set<String>,
    routineComments: Map<String, String>
) {
    val routineCounts by viewModel.routineCounts.collectAsStateWithLifecycle()
    val routineGoals by viewModel.routineGoals.collectAsStateWithLifecycle()
    val routineNegativeStatus by viewModel.routineNegativeStatus.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
    val todayCal = remember { Calendar.getInstance() }
    val todayStr = remember { sdf.format(todayCal.time) }

    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
    
    val currentMonthSdf = remember { java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()) }
    val monthPrefix = currentMonthSdf.format(cal.time)

    val historyDates = remember(routineHistory) {
        routineHistory.mapNotNull { it.split("|").getOrNull(0) }.toSet()
    }
    val commentDates = remember(routineComments) {
        routineComments.keys.mapNotNull { it.split("|").getOrNull(0) }.toSet()
    }

    val isCurrentMonth = todayCal.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && todayCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
    val defaultDay = if (isCurrentMonth) todayCal.get(Calendar.DAY_OF_MONTH) else 1

    var selectedDayNum by remember(selectedDateMillis) { mutableStateOf<Int?>(defaultDay) }
    var showCreateForDayDialog by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 30
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                coroutineScope.launch {
                    viewModel.refreshAllData()
                    kotlinx.coroutines.delay(650)
                    isRefreshing = false
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale("pt", "BR")).format(java.util.Date(selectedDateMillis)).uppercase(java.util.Locale("pt", "BR")),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach { day ->
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    val totalCells = daysInMonth + firstDayOfWeek
                    val rows = Math.ceil(totalCells / 7.0).toInt()
                    
                    for (row in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (col in 0..6) {
                                val cellIndex = row * 7 + col
                                val dayNum = cellIndex - firstDayOfWeek + 1
                                
                                if (dayNum in 1..daysInMonth) {
                                    val isSelected = selectedDayNum == dayNum
                                    val isToday = isCurrentMonth && dayNum == todayCal.get(Calendar.DAY_OF_MONTH)
                                    val dateStr = String.format(java.util.Locale.US, "%s-%02d", monthPrefix, dayNum)
                                    
                                    val hasTasks = allTasks.any { task ->
                                        val tCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
                                        tCal.get(Calendar.DAY_OF_MONTH) == dayNum && tCal.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && tCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
                                    }
                                    val hasRoutine = if (dateStr == todayStr) {
                                        routineCounts.values.any { it > 0 }
                                    } else {
                                        dateStr in historyDates
                                    }
                                    val hasComments = dateStr in commentDates

                                    val cellBorder = if (isSelected) {
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    }

                                    val cellBgColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .then(if (cellBorder != null) Modifier.border(cellBorder, RoundedCornerShape(8.dp)) else Modifier)
                                            .background(cellBgColor, RoundedCornerShape(8.dp))
                                            .clickable { 
                                                selectedDayNum = dayNum 
                                            }
                                            .padding(4.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            if (isToday) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                                            CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = dayNum.toString(),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Spacer(modifier = Modifier.weight(1f))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (hasTasks) {
                                                    Box(modifier = Modifier.size(5.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                                }
                                                if (hasRoutine) {
                                                    Box(modifier = Modifier.size(5.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                                                }
                                                if (hasComments) {
                                                    Box(modifier = Modifier.size(5.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Legend
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tarefas", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rotinas", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Anotações", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                }

                // Detail sections for selectedDayNum with smooth slide transition
                item(key = "day_details_container") {
                    AnimatedContent(
                        targetState = selectedDayNum,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(180)) { 20 })
                                .togetherWith(fadeOut(animationSpec = tween(120)))
                        },
                        label = "DayDetailsSlideTransition"
                    ) { day ->
                        if (day != null) {
                            val currentSelectedDay = day
                            val selectedCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, currentSelectedDay) }
                            val selectedDateStr = String.format(java.util.Locale.US, "%s-%02d", monthPrefix, currentSelectedDay)
                            val formattedSelectedDate = java.text.SimpleDateFormat("EEEE, dd 'de' MMMM", java.util.Locale("pt", "BR")).format(selectedCal.time).replaceFirstChar { it.uppercase() }

                            val dayTasks = allTasks.filter { task ->
                                val tCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
                                tCal.get(Calendar.DAY_OF_MONTH) == currentSelectedDay && 
                                tCal.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && 
                                tCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
                            }.sortedBy { it.dateMillis }

                            val dayRoutines: List<Pair<String, Int>> = if (selectedDateStr == todayStr) {
                                routines.mapNotNull { r ->
                                    val count = routineCounts[r] ?: 0
                                    if (count > 0) Pair(r, count) else null
                                }
                            } else {
                                routineHistory.filter { it.startsWith("$selectedDateStr|") }.mapNotNull { entry ->
                                    val parts = entry.split("|")
                                    val rName = parts.getOrNull(1) ?: return@mapNotNull null
                                    val rCount = parts.getOrNull(2)?.toIntOrNull() ?: 0
                                    if (rCount > 0) Pair(rName, rCount) else null
                                }
                            }

                            val dayComments = routineComments.filterKeys { it.startsWith("$selectedDateStr|") }.map { (key, comment) ->
                                val rName = key.substringAfter("|")
                                Pair(rName, comment)
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Date Header Card (clean without inactive chip)
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = formattedSelectedDate,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                // Section 1: Tarefas
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Tarefas (${dayTasks.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    if (dayTasks.isEmpty()) {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "Nenhuma tarefa agendada para este dia.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    } else {
                                        dayTasks.forEach { task ->
                                            TaskCard(task, viewModel, modifier = Modifier.fillMaxWidth(), categories = categories)
                                        }
                                    }
                                }

                                // Section 2: Rotinas Realizadas
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Rotinas com Marcações (${dayRoutines.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )

                                    if (dayRoutines.isEmpty()) {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "Nenhuma rotina registrada neste dia.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    } else {
                                        dayRoutines.forEach { (routineName, count) ->
                                            val goal = routineGoals[routineName] ?: 0
                                            val isNegative = routineNegativeStatus[routineName] ?: false
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = routineName,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (goal > 0) {
                                                            Text(
                                                                text = if (isNegative) "Meta máx: $goal" else "Meta diária: $goal",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    SuggestionChip(
                                                        onClick = {},
                                                        label = {
                                                            Text(
                                                                text = "$count ${if (count == 1) "vez" else "vezes"}",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Section 3: Anotações
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Anotações (${dayComments.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )

                                    if (dayComments.isEmpty()) {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "Nenhuma anotação registrada neste dia.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    } else {
                                        dayComments.forEach { (routineName, comment) ->
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Info,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = routineName,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = comment,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }

        // Floating Action Button (FAB) to add Task, Routine or Note for selected day
        FloatingActionButton(
            onClick = { showCreateForDayDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(56.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Adicionar ao Dia")
        }

        // Floating scroll to top button (positioned above the bottom FAB)
        AnimatedVisibility(
            visible = showScrollToTop,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 82.dp, end = 20.dp)
        ) {
            SmallFloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        listState.animateScrollToItem(0)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Rolar para o topo"
                )
            }
        }
    }

    if (showCreateForDayDialog && selectedDayNum != null) {
        val currentSelectedDay = selectedDayNum!!
        val selectedCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, currentSelectedDay) }
        val selectedDateStr = String.format(java.util.Locale.US, "%s-%02d", monthPrefix, currentSelectedDay)
        val formattedSelectedDate = java.text.SimpleDateFormat("EEEE, dd 'de' MMMM", java.util.Locale("pt", "BR")).format(selectedCal.time).replaceFirstChar { it.uppercase() }

        val dayCounts = if (selectedDateStr == todayStr) {
            routineCounts
        } else {
            routineHistory.filter { it.startsWith("$selectedDateStr|") }.associate { entry ->
                val parts = entry.split("|")
                val rName = parts.getOrNull(1) ?: ""
                val rCount = parts.getOrNull(2)?.toIntOrNull() ?: 0
                rName to rCount
            }
        }

        val dayComments = routineComments.filterKeys { it.startsWith("$selectedDateStr|") }.mapKeys { it.key.substringAfter("|") }

        CreateForDayDialog(
            selectedDateMillis = selectedCal.timeInMillis,
            selectedDateStr = selectedDateStr,
            formattedDate = formattedSelectedDate,
            categories = categories,
            routines = routines,
            routineNegativeStatus = routineNegativeStatus,
            routineCountsForDay = dayCounts,
            routineCommentsForDay = dayComments,
            onDismiss = { showCreateForDayDialog = false },
            onAddTask = { title, desc, timeInMillis, hasTime, tag, isHighPriority ->
                viewModel.addTask(
                    title = title,
                    description = desc,
                    dateMillis = timeInMillis,
                    recurrence = "Não repetir",
                    hasTime = hasTime,
                    tag = tag,
                    isHighPriority = isHighPriority
                )
            },
            onRecordRoutine = { routine, count ->
                viewModel.setRoutineCountForDate(selectedDateStr, routine, count)
            },
            onAddNewRoutine = { routine, isNegative, dailyGoal ->
                viewModel.addRoutine(routine, isNegative, dailyGoal)
            },
            onSaveNote = { routine, note ->
                viewModel.setRoutineComment(selectedDateStr, routine, note)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    task: Task, 
    viewModel: PlannerViewModel, 
    modifier: Modifier = Modifier,
    categories: List<String> = emptyList()
) {
    val context = LocalContext.current
    val isNotificationsEnabled by viewModel.isNotificationsEnabled.collectAsStateWithLifecycle()
    val reminderTimeframeMinutes by viewModel.reminderTimeframeMinutes.collectAsStateWithLifecycle()
    
    val cardColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer, label = "cardColor")
    val borderColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.tertiary, label = "borderColor")
    val textColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer, label = "textColor")

    var showEditDialog by remember { mutableStateOf(false) }

    if (showEditDialog) {
        AddTaskDialog(
            categories = categories,
            initialTask = task,
            onDismiss = { showEditDialog = false },
            onConfirm = { title, description, dateMillis, recurrence, hasTime, category, isHighPriority ->
                val updatedTask = task.copy(
                    title = title,
                    description = description,
                    dateMillis = dateMillis,
                    recurrence = recurrence,
                    hasTime = hasTime,
                    tag = category,
                    isHighPriority = isHighPriority
                )
                viewModel.updateTask(updatedTask)
                showEditDialog = false
            }
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showEditDialog = true },
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { viewModel.toggleTaskCompletion(task) },
                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor,
                    textDecoration = if (task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.isHighPriority) {
                        Text("Alta", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (task.tag.isNotBlank()) {
                        Text(task.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (task.hasTime) {
                        val sdf = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
                        Text(sdf.format(java.util.Date(task.dateMillis)), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                    }
                }
            }
            IconButton(onClick = { viewModel.deleteTask(task) }) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = "Deletar", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
