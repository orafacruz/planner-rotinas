package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.RoutineCategory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RoutinesView(
    routines: List<String>,
    routineCounts: Map<String, Int>,
    yesterdayRoutineCounts: Map<String, Int>,
    routineGoals: Map<String, Int>,
    routineWeeklyGoals: Map<String, Int> = emptyMap(),
    weeklyRoutineDaysCompleted: Map<String, Int> = emptyMap(),
    routineNegativeStatus: Map<String, Boolean>,
    weeklyRoutineRates: Map<String, Float>,
    routineHistoryMap: Map<String, Int>,
    routineCategories: List<RoutineCategory> = RoutineCategory.defaultCategories(),
    routineCategoryMap: Map<String, String> = emptyMap(),
    routineStreaks: Map<String, RoutineStreakStats> = emptyMap(),
    isSoundEnabled: Boolean,
    isDarkMode: Boolean = false,
    targetRoutine: String?,
    clearTargetRoutine: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleTheme: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onIncrementYesterday: (String) -> Unit,
    onDecrementYesterday: (String) -> Unit,
    onAddRoutine: (name: String, isNegative: Boolean, dailyGoal: Int, weeklyGoal: Int, categoryId: String?) -> Unit,
    onRemoveRoutine: (String) -> Unit,
    onRenameRoutine: (String, String) -> Unit = { _, _ -> },
    onReorder: (List<String>) -> Unit,
    onSetRoutineGoal: (String, Int) -> Unit,
    onSetRoutineWeeklyGoal: (String, Int) -> Unit = { _, _ -> },
    onSetRoutineNegative: (String, Boolean) -> Unit,
    onSetRoutineCategory: (String, String) -> Unit = { _, _ -> },
    onAddRoutineCategory: (name: String, colorKey: String, iconKey: String) -> Unit = { _, _, _ -> },
    onUpdateRoutineCategory: (RoutineCategory) -> Unit = {},
    onDeleteRoutineCategory: (String) -> Unit = {},
    onReorderRoutineCategories: (List<RoutineCategory>) -> Unit = {},
    routineEligibleDays: Map<String, Set<Int>> = emptyMap(),
    onSetAllRoutineEligibleDays: (Map<String, Set<Int>>) -> Unit = {},
    routineComments: Map<String, String> = emptyMap(),
    onSetRoutineComment: (String, String, String) -> Unit = { _, _, _ -> },
    showAddRoutineDialog: Boolean = false,
    onDismissAddRoutineDialog: () -> Unit = {},
    onRequestAddRoutine: () -> Unit = {}
) {
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var showMatrixDialog by remember { mutableStateOf(false) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<RoutineCategory?>(null) }
    var routineToComment by remember { mutableStateOf<String?>(null) }
    var routineToEdit by remember { mutableStateOf<String?>(null) }
    var isEditingYesterday by rememberSaveable { mutableStateOf(false) }
    var showOnlyPending by rememberSaveable { mutableStateOf(false) }
    var isMinhasRotinasExpanded by rememberSaveable { mutableStateOf(false) }
    var isCategorySummaryExpanded by rememberSaveable { mutableStateOf(true) }

    val categoriesById = remember(routineCategories) { routineCategories.associateBy { it.id } }
    val fallbackCatId = routineCategories.firstOrNull()?.id ?: RoutineCategory.ID_HEALTH

    // If selected category was removed, fall back cleanly to Bento dashboard
    LaunchedEffect(routineCategories, selectedCategoryId) {
        if (selectedCategoryId != null && routineCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = null
        }
    }

    val scrollState = rememberScrollState()
    var containerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var targetItemCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(targetRoutine) {
        targetRoutine ?: return@LaunchedEffect
        selectedCategoryId = null
        showOnlyPending = false
        var attempts = 0
        while ((containerCoordinates == null || targetItemCoordinates == null ||
                containerCoordinates?.isAttached != true || targetItemCoordinates?.isAttached != true) && attempts < 20
        ) {
            kotlinx.coroutines.delay(50)
            attempts++
        }
        val container = containerCoordinates
        val item = targetItemCoordinates
        if (container != null && item != null && container.isAttached && item.isAttached) {
            val yInContainer = container.localPositionOf(item, Offset.Zero).y
            val targetScroll = (scrollState.value + yInContainer).toInt().coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetScroll)
            clearTargetRoutine()
        }
    }

    val currentCounts = if (isEditingYesterday) yesterdayRoutineCounts else routineCounts
    val currentIncrement = if (isEditingYesterday) onIncrementYesterday else onIncrement
    val currentDecrement = if (isEditingYesterday) onDecrementYesterday else onDecrement

    val ptBr = remember { Locale("pt", "BR") }
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", ptBr).format(Date()) }
    val yesterdayStr = remember {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -1)
        SimpleDateFormat("yyyy-MM-dd", ptBr).format(c.time)
    }
    val todayDisplayLabel = remember {
        SimpleDateFormat("EEE, dd 'de' MMM", ptBr).format(Date()).replaceFirstChar { it.uppercase() }
    }
    val yesterdayDisplayLabel = remember {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -1)
        SimpleDateFormat("EEE, dd 'de' MMM", ptBr).format(c.time).replaceFirstChar { it.uppercase() }
    }
    val targetDateStr = if (isEditingYesterday) yesterdayStr else todayStr
    val dayShortLabel = if (isEditingYesterday) "Ontem" else "Hoje"

    // Group routines by resolved categoryId once
    val routinesByCategory = remember(routines, routineCategoryMap, fallbackCatId, categoriesById) {
        val grouped = LinkedHashMap<String, MutableList<String>>()
        for (cat in routineCategories) {
            grouped[cat.id] = mutableListOf()
        }
        for (routine in routines) {
            val mapped = routineCategoryMap[routine]
            val catId = if (mapped != null && mapped in categoriesById) mapped else fallbackCatId
            grouped.getOrPut(catId) { mutableListOf() }.add(routine)
        }
        grouped
    }

    val routineCountsByCategory = remember(routinesByCategory) {
        routinesByCategory.mapValues { it.value.size }
    }

    fun isRoutineMet(routine: String): Boolean {
        val count = currentCounts[routine] ?: 0
        val goal = routineGoals[routine] ?: 1
        val isNeg = routineNegativeStatus[routine] ?: false
        val effectiveGoal = if (isNeg) goal else maxOf(1, goal)
        return if (isNeg) count <= effectiveGoal else count >= effectiveGoal
    }

    // Reorder helper that preserves global positions of items NOT in the subset
    fun applySubsetReorder(reorderedSubset: List<String>) {
        val subsetSet = reorderedSubset.toSet()
        var idx = 0
        val merged = routines.map { item ->
            if (item in subsetSet) {
                reorderedSubset[idx++]
            } else {
                item
            }
        }
        onReorder(merged)
    }

    val selectedCategory = selectedCategoryId?.let { categoriesById[it] }

    AnimatedContent(
        targetState = selectedCategory?.id,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(animationSpec = tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(220)) { -it / 4 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(220)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "routines_screen_switch"
    ) { activeCatId ->
        if (activeCatId == null) {
            // ================= BENTO DASHBOARD =================
            val pendingRoutines = routines.filter { !isRoutineMet(it) }
            val unifiedList = if (showOnlyPending) pendingRoutines else routines

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
                    .onGloballyPositioned { containerCoordinates = it },
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rotinas",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isEditingYesterday) yesterdayDisplayLabel else todayDisplayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showConfigDialog = true },
                            modifier = Modifier.testTag("routines_config_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Configurar rotinas e dias",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier.testTag("toggle_sound_button")
                        ) {
                            Icon(
                                imageVector = if (isSoundEnabled) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                                contentDescription = if (isSoundEnabled) "Desativar som" else "Ativar som",
                                tint = if (isSoundEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Alternar tema",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Configurações do app",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Hoje / Ontem toggle
                DayToggleRow(
                    isEditingYesterday = isEditingYesterday,
                    onSelectToday = { isEditingYesterday = false },
                    onSelectYesterday = { isEditingYesterday = true },
                    completedCount = routines.count { isRoutineMet(it) },
                    totalCount = routines.size
                )

                // Bento Grid section title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Suas Categorias",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            categoryToEdit = null
                            showManageCategoriesDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Gerenciar", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // 2-Column Bento Grid (+ dashed "+ Categoria" card)
                val gridCells: List<RoutineCategory?> = routineCategories + listOf(null)
                val rows = gridCells.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { category ->
                                if (category != null) {
                                    val catRoutines = routinesByCategory[category.id].orEmpty()
                                    val catHabits = catRoutines.filter { !(routineNegativeStatus[it] ?: false) }
                                    val catLimits = catRoutines.filter { routineNegativeStatus[it] ?: false }
                                    val habitsMet = catHabits.count { isRoutineMet(it) }
                                    val limitsAlert = catLimits.count { !isRoutineMet(it) }
                                    val totalMet = catRoutines.count { isRoutineMet(it) }
                                    val progress = if (catRoutines.isEmpty()) 0f else totalMet.toFloat() / catRoutines.size.toFloat()

                                    CategoryBentoCard(
                                        category = category,
                                        isDark = isDarkMode,
                                        progress = progress,
                                        habitsDone = habitsMet,
                                        habitsTotal = catHabits.size,
                                        limitsTotal = catLimits.size,
                                        limitsExceeded = limitsAlert,
                                        totalRoutines = catRoutines.size,
                                        onClick = { selectedCategoryId = category.id },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    AddCategoryDashedCard(
                                        onClick = {
                                            categoryToEdit = null
                                            showManageCategoriesDialog = true
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Unified Routines section (Hábitos + Evitar inside one list with category chips)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isEditingYesterday) "Rotinas de ontem" else "Rotinas de hoje",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (pendingRoutines.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${pendingRoutines.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    FilterChip(
                        selected = showOnlyPending,
                        onClick = { showOnlyPending = !showOnlyPending },
                        label = {
                            Text(
                                text = if (showOnlyPending) "Só pendentes" else "Ver todas",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("pending_filter_chip")
                    )
                }

                if (unifiedList.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showOnlyPending) {
                                "Tudo cumprido por aqui! Nenhuma rotina pendente."
                            } else {
                                "Nenhuma rotina cadastrada ainda. Toque no + para começar."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else if (!showOnlyPending) {
                    ReorderableRoutinesList(
                        routines = unifiedList,
                        onReorder = { onReorder(it) }
                    ) { routine, dragHandleModifier ->
                        val cat = categoriesById[routineCategoryMap[routine] ?: fallbackCatId]
                        val cardModifier = if (routine == targetRoutine) {
                            Modifier.onGloballyPositioned { targetItemCoordinates = it }
                        } else {
                            Modifier
                        }
                        RoutineCardItem(
                            routine = routine,
                            count = currentCounts[routine] ?: 0,
                            goal = routineGoals[routine] ?: 1,
                            weeklyGoal = routineWeeklyGoals[routine] ?: 7,
                            weeklyDaysDone = weeklyRoutineDaysCompleted[routine] ?: 0,
                            isNegative = routineNegativeStatus[routine] ?: false,
                            category = cat,
                            isDark = isDarkMode,
                            showCategoryChip = true,
                            currentStreak = routineStreaks[routine]?.currentStreak ?: 0,
                            isWeeklyStreak = routineStreaks[routine]?.isWeeklyStreak ?: false,
                            dragHandleModifier = dragHandleModifier,
                            cardModifier = cardModifier,
                            hasComment = routineComments["$targetDateStr|$routine"]?.isNotBlank() == true,
                            onCommentClick = { routineToComment = routine },
                            onEditClick = { routineToEdit = routine },
                            onIncrement = currentIncrement,
                            onDecrement = currentDecrement
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        unifiedList.forEach { routine ->
                            key(routine) {
                                val cat = categoriesById[routineCategoryMap[routine] ?: fallbackCatId]
                                RoutineCardItem(
                                    routine = routine,
                                    count = currentCounts[routine] ?: 0,
                                    goal = routineGoals[routine] ?: 1,
                                    weeklyGoal = routineWeeklyGoals[routine] ?: 7,
                                    weeklyDaysDone = weeklyRoutineDaysCompleted[routine] ?: 0,
                                    isNegative = routineNegativeStatus[routine] ?: false,
                                    category = cat,
                                    isDark = isDarkMode,
                                    showCategoryChip = true,
                                    currentStreak = routineStreaks[routine]?.currentStreak ?: 0,
                                    isWeeklyStreak = routineStreaks[routine]?.isWeeklyStreak ?: false,
                                    showDragHandle = false,
                                    hasComment = routineComments["$targetDateStr|$routine"]?.isNotBlank() == true,
                                    onCommentClick = { routineToComment = routine },
                                    onEditClick = { routineToEdit = routine },
                                    onIncrement = currentIncrement,
                                    onDecrement = currentDecrement
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // MINHAS ROTINAS (Weekly summary collapsed below the main filling area)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isMinhasRotinasExpanded = !isMinhasRotinasExpanded }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = if (isMinhasRotinasExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isMinhasRotinasExpanded) "Recolher Minhas Rotinas" else "Expandir Minhas Rotinas",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = "Minhas Rotinas (Resumo semanal)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                AnimatedVisibility(
                    visible = isMinhasRotinasExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    WeeklyRoutineSummary(
                        routines = routines,
                        rates = weeklyRoutineRates,
                        routineNegativeStatus = routineNegativeStatus,
                        routineGoals = routineGoals,
                        routineWeeklyGoals = routineWeeklyGoals,
                        weeklyRoutineDaysCompleted = weeklyRoutineDaysCompleted
                    )
                }

                // Generous bottom spacer so the floating '+' FAB never overlaps the last card
                Spacer(modifier = Modifier.height(96.dp))
            }
        } else {
            // ================= CATEGORY DETAIL VIEW =================
            BackHandler { selectedCategoryId = null }

            val category = categoriesById[activeCatId] ?: return@AnimatedContent
            val style = RoutineCategoryStyle.colorsFor(category.colorKey, isDarkMode)
            val catRoutines = routinesByCategory[category.id].orEmpty()
            val catHabits = catRoutines.filter { !(routineNegativeStatus[it] ?: false) }
            val catLimits = catRoutines.filter { routineNegativeStatus[it] ?: false }
            val habitsDone = catHabits.count { isRoutineMet(it) }
            val totalMet = catRoutines.count { isRoutineMet(it) }
            val progress = if (catRoutines.isEmpty()) 0f else totalMet.toFloat() / catRoutines.size.toFloat()

            val detailScrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(detailScrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Soft pastel tinted header banner
                Surface(
                    color = style.container,
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { selectedCategoryId = null },
                                modifier = Modifier.testTag("back_to_categories_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar às categorias",
                                    tint = style.content
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(style.chipContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = RoutineCategoryStyle.iconFor(category.iconKey),
                                    contentDescription = null,
                                    tint = style.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = style.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleParts = buildList {
                                    add(dayShortLabel)
                                    if (catHabits.isNotEmpty()) {
                                        add("$habitsDone/${catHabits.size} hábitos")
                                    }
                                    if (catLimits.isNotEmpty()) {
                                        add("${catLimits.size} ${if (catLimits.size == 1) "limite" else "limites"}")
                                    }
                                }
                                Text(
                                    text = if (catRoutines.isEmpty()) "$dayShortLabel • Sem rotinas ainda" else subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = style.content.copy(alpha = 0.8f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    categoryToEdit = category
                                    showManageCategoriesDialog = true
                                },
                                modifier = Modifier.testTag("edit_category_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar categoria ${category.name}",
                                    tint = style.content
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            CategoryProgressRing(
                                progress = progress,
                                accentColor = style.accent,
                                trackColor = style.chipContainer,
                                contentColor = style.content,
                                size = 50.dp,
                                strokeWidth = 5.dp,
                                showCheckWhenComplete = catRoutines.isNotEmpty() && totalMet == catRoutines.size
                            )
                        }
                    }
                }

                // Controls inside Category Detail
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = !isEditingYesterday,
                                onClick = { isEditingYesterday = false },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                label = { Text("Hoje", maxLines = 1) }
                            )
                            SegmentedButton(
                                selected = isEditingYesterday,
                                onClick = { isEditingYesterday = true },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                label = { Text("Ontem", maxLines = 1) }
                            )
                        }
                        FilledTonalButton(
                            onClick = onRequestAddRoutine,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = style.chipContainer,
                                contentColor = style.chipContent
                            ),
                            modifier = Modifier.testTag("add_routine_in_category_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nova rotina", maxLines = 1)
                        }
                    }

                    // Internal Subsection 1: HÁBITOS (CULTIVAR)
                    Text(
                        text = "HÁBITOS (CULTIVAR)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = style.accent
                    )
                    if (catHabits.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nenhum hábito nesta categoria ainda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        ReorderableRoutinesList(
                            routines = catHabits,
                            onReorder = { reordered -> applySubsetReorder(reordered) }
                        ) { routine, dragHandleModifier ->
                            RoutineCardItem(
                                routine = routine,
                                count = currentCounts[routine] ?: 0,
                                goal = routineGoals[routine] ?: 1,
                                weeklyGoal = routineWeeklyGoals[routine] ?: 7,
                                weeklyDaysDone = weeklyRoutineDaysCompleted[routine] ?: 0,
                                isNegative = false,
                                category = category,
                                isDark = isDarkMode,
                                showCategoryChip = false,
                                currentStreak = routineStreaks[routine]?.currentStreak ?: 0,
                                isWeeklyStreak = routineStreaks[routine]?.isWeeklyStreak ?: false,
                                dragHandleModifier = dragHandleModifier,
                                hasComment = routineComments["$targetDateStr|$routine"]?.isNotBlank() == true,
                                onCommentClick = { routineToComment = routine },
                                onEditClick = { routineToEdit = routine },
                                onIncrement = currentIncrement,
                                onDecrement = currentDecrement
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Internal Subsection 2: A EVITAR (LIMITES) — INSIDE the same category
                    val avoidanceColors = RoutineCategoryStyle.avoidanceColors(isDarkMode)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "A EVITAR (LIMITES)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = avoidanceColors.third
                        )
                        if (catLimits.isNotEmpty()) {
                            Surface(
                                color = RoutineCategoryStyle.avoidanceBadgeContainer(isDarkMode),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${catLimits.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = avoidanceColors.third,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    if (catLimits.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = avoidanceColors.first.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, avoidanceColors.second.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nenhum limite a evitar nesta categoria. Você pode adicionar um com o tipo \"Evitar (Limite)\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        ReorderableRoutinesList(
                            routines = catLimits,
                            onReorder = { reordered -> applySubsetReorder(reordered) }
                        ) { routine, dragHandleModifier ->
                            RoutineCardItem(
                                routine = routine,
                                count = currentCounts[routine] ?: 0,
                                goal = routineGoals[routine] ?: 0,
                                weeklyGoal = routineWeeklyGoals[routine] ?: 7,
                                weeklyDaysDone = weeklyRoutineDaysCompleted[routine] ?: 0,
                                isNegative = true,
                                category = category,
                                isDark = isDarkMode,
                                showCategoryChip = false,
                                currentStreak = routineStreaks[routine]?.currentStreak ?: 0,
                                isWeeklyStreak = routineStreaks[routine]?.isWeeklyStreak ?: false,
                                dragHandleModifier = dragHandleModifier,
                                hasComment = routineComments["$targetDateStr|$routine"]?.isNotBlank() == true,
                                onCommentClick = { routineToComment = routine },
                                onEditClick = { routineToEdit = routine },
                                onIncrement = currentIncrement,
                                onDecrement = currentDecrement
                            )
                        }
                    }

                    if (catRoutines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { isCategorySummaryExpanded = !isCategorySummaryExpanded }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isCategorySummaryExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isCategorySummaryExpanded) "Recolher resumo" else "Expandir resumo",
                                tint = style.accent,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(
                                text = "Resumo semanal de ${category.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = style.accent
                            )
                        }
                        AnimatedVisibility(
                            visible = isCategorySummaryExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            WeeklyRoutineSummary(
                                routines = catRoutines,
                                rates = weeklyRoutineRates,
                                routineNegativeStatus = routineNegativeStatus,
                                routineGoals = routineGoals,
                                routineWeeklyGoals = routineWeeklyGoals,
                                weeklyRoutineDaysCompleted = weeklyRoutineDaysCompleted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(96.dp))
                }
            }
        }
    }

    // Comment Dialog
    if (routineToComment != null) {
        val routine = routineToComment!!
        val currentComment = routineComments["$targetDateStr|$routine"] ?: ""
        var tempComment by remember(routine, targetDateStr) { mutableStateOf(currentComment) }

        AlertDialog(
            onDismissRequest = { routineToComment = null },
            title = { Text("Anotação: $routine") },
            text = {
                OutlinedTextField(
                    value = tempComment,
                    onValueChange = { tempComment = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text("Escreva algo sobre $dayShortLabel...") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetRoutineComment(targetDateStr, routine, tempComment)
                        routineToComment = null
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { routineToComment = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Add Routine Dialog (pre-linked to selectedCategoryId if inside a category)
    if (showAddRoutineDialog) {
        AddEditRoutineDialog(
            categories = routineCategories,
            isDark = isDarkMode,
            initialCategoryId = selectedCategoryId,
            onConfirm = { name, isNeg, dailyGoal, weeklyGoal, catId ->
                onAddRoutine(name, isNeg, dailyGoal, weeklyGoal, catId)
                onDismissAddRoutineDialog()
            },
            onDismiss = onDismissAddRoutineDialog
        )
    }

    // Edit Routine Dialog
    if (routineToEdit != null) {
        val oldName = routineToEdit!!
        AddEditRoutineDialog(
            categories = routineCategories,
            isDark = isDarkMode,
            initialRoutineName = oldName,
            initialCategoryId = routineCategoryMap[oldName] ?: fallbackCatId,
            initialIsNegative = routineNegativeStatus[oldName] ?: false,
            initialDailyGoal = routineGoals[oldName] ?: 1,
            initialWeeklyGoal = routineWeeklyGoals[oldName] ?: 7,
            onConfirm = { newName, isNeg, dailyGoal, weeklyGoal, catId ->
                val finalName = if (newName != oldName && newName !in routines) {
                    onRenameRoutine(oldName, newName)
                    newName
                } else {
                    oldName
                }
                onSetRoutineNegative(finalName, isNeg)
                onSetRoutineGoal(finalName, dailyGoal)
                onSetRoutineWeeklyGoal(finalName, weeklyGoal)
                onSetRoutineCategory(finalName, catId)
                routineToEdit = null
            },
            onDelete = {
                onRemoveRoutine(oldName)
                routineToEdit = null
            },
            onDismiss = { routineToEdit = null }
        )
    }

    if (showManageCategoriesDialog) {
        ManageRoutineCategoriesDialog(
            categories = routineCategories,
            routineCountsByCategory = routineCountsByCategory,
            isDark = isDarkMode,
            initialEditingCategory = categoryToEdit,
            onAddCategory = onAddRoutineCategory,
            onUpdateCategory = onUpdateRoutineCategory,
            onDeleteCategory = onDeleteRoutineCategory,
            onReorderCategories = onReorderRoutineCategories,
            onDismiss = {
                showManageCategoriesDialog = false
                categoryToEdit = null
            }
        )
    }

    if (showConfigDialog) {
        RoutinesConfigDialog(
            routines = routines,
            routineGoals = routineGoals,
            routineWeeklyGoals = routineWeeklyGoals,
            routineNegativeStatus = routineNegativeStatus,
            routineCategories = routineCategories,
            routineCategoryMap = routineCategoryMap,
            isDark = isDarkMode,
            onOpenMatrix = { showMatrixDialog = true },
            onOpenManageCategories = {
                categoryToEdit = null
                showManageCategoriesDialog = true
            },
            onOpenAddRoutine = onRequestAddRoutine,
            onRemove = onRemoveRoutine,
            onRename = onRenameRoutine,
            onSetGoal = onSetRoutineGoal,
            onSetWeeklyGoal = onSetRoutineWeeklyGoal,
            onSetNegative = onSetRoutineNegative,
            onSetCategory = onSetRoutineCategory,
            onDismiss = { showConfigDialog = false }
        )
    }

    if (showMatrixDialog) {
        RoutinesEligibilityMatrixDialog(
            routines = routines,
            routineEligibleDays = routineEligibleDays,
            routineNegativeStatus = routineNegativeStatus,
            onSave = { updatedMap -> onSetAllRoutineEligibleDays(updatedMap) },
            onDismiss = { showMatrixDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayToggleRow(
    isEditingYesterday: Boolean,
    onSelectToday: () -> Unit,
    onSelectYesterday: () -> Unit,
    completedCount: Int,
    totalCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SingleChoiceSegmentedButtonRow {
            SegmentedButton(
                selected = !isEditingYesterday,
                onClick = onSelectToday,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("day_toggle_today")
            ) {
                Text("Hoje", maxLines = 1)
            }
            SegmentedButton(
                selected = isEditingYesterday,
                onClick = onSelectYesterday,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("day_toggle_yesterday")
            ) {
                Text("Ontem", maxLines = 1)
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        ) {
            Text(
                text = "$completedCount/$totalCount ok",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun CategoryBentoCard(
    category: RoutineCategory,
    isDark: Boolean,
    progress: Float,
    habitsDone: Int,
    habitsTotal: Int,
    limitsTotal: Int,
    limitsExceeded: Int,
    totalRoutines: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = RoutineCategoryStyle.colorsFor(category.colorKey, isDark)
    val avoidanceColors = RoutineCategoryStyle.avoidanceColors(isDark)
    val isAllDone = totalRoutines > 0 && progress >= 1f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = style.container,
        border = BorderStroke(1.dp, style.accent.copy(alpha = 0.22f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("category_card_${category.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Single tinted category icon per Bento card
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(style.chipContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = RoutineCategoryStyle.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = style.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                CategoryProgressRing(
                    progress = progress,
                    accentColor = style.accent,
                    trackColor = style.chipContainer,
                    contentColor = style.content,
                    size = 44.dp,
                    strokeWidth = 4.5.dp,
                    showCheckWhenComplete = isAllDone
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = style.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val summaryText = when {
                    totalRoutines == 0 -> "Sem rotinas"
                    limitsTotal > 0 && habitsTotal > 0 ->
                        "$habitsDone/$habitsTotal • $limitsTotal ${if (limitsTotal == 1) "limite" else "limites"}"
                    limitsTotal > 0 ->
                        "$limitsTotal ${if (limitsTotal == 1) "limite" else "limites"}"
                    isAllDone -> "$habitsDone/$habitsTotal ✓"
                    else -> "$habitsDone/$habitsTotal hábitos"
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = style.content.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (limitsExceeded > 0) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(avoidanceColors.third)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCategoryDashedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("add_category_card"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = borderColor,
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Adicionar categoria",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "+ Categoria",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryProgressRing(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    contentColor: Color,
    size: Dp = 44.dp,
    strokeWidth: Dp = 4.5.dp,
    showCheckWhenComplete: Boolean = false
) {
    val clamped = progress.coerceIn(0f, 1f)
    val percent = (clamped * 100).toInt()
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (clamped > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        if (showCheckWhenComplete) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Concluído",
                tint = accentColor,
                modifier = Modifier.size(size * 0.42f)
            )
        } else {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun RoutineCardItem(
    routine: String,
    count: Int,
    goal: Int,
    weeklyGoal: Int = 7,
    weeklyDaysDone: Int = 0,
    isNegative: Boolean,
    category: RoutineCategory? = null,
    isDark: Boolean = false,
    showCategoryChip: Boolean = false,
    currentStreak: Int = 0,
    isWeeklyStreak: Boolean = false,
    showDragHandle: Boolean = true,
    dragHandleModifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    hasComment: Boolean = false,
    onCommentClick: () -> Unit = {},
    onEditClick: (() -> Unit)? = null,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit
) {
    val effectiveGoal = if (isNegative) goal else maxOf(1, goal)
    val isGoalMet = if (isNegative) count <= effectiveGoal else count >= effectiveGoal
    val isAlert = isNegative && count > effectiveGoal
    val isWeeklyMet = weeklyDaysDone >= weeklyGoal

    val avoidanceColors = RoutineCategoryStyle.avoidanceColors(isDark)
    val badgeBg = RoutineCategoryStyle.avoidanceBadgeContainer(isDark)

    val targetContainerColor = when {
        isAlert -> MaterialTheme.colorScheme.errorContainer
        isNegative -> avoidanceColors.first
        isGoalMet -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    val targetOnContainerColor = when {
        isAlert -> MaterialTheme.colorScheme.onErrorContainer
        isNegative -> MaterialTheme.colorScheme.onSurface
        isGoalMet -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val borderStroke = when {
        isAlert -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
        isNegative -> BorderStroke(1.dp, avoidanceColors.second)
        isGoalMet -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    val containerColor by animateColorAsState(targetContainerColor, label = "card_color")
    val onContainerColor by animateColorAsState(targetOnContainerColor, label = "card_on_color")

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(cardModifier)
            .let { mod ->
                if (onEditClick != null) mod.clickable { onEditClick() } else mod
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDragHandle) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .then(dragHandleModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Reordenar $routine",
                            tint = onContainerColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = routine,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            color = onContainerColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (currentStreak >= 2) {
                            StreakPill(days = currentStreak, isDark = isDark, compact = true, isWeekly = isWeeklyStreak)
                        }
                        if (isWeeklyMet) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "✓ Sem",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNegative) onContainerColor else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    // Chips row (Category chip + Evitar badge)
                    if ((showCategoryChip && category != null) || isNegative) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showCategoryChip && category != null) {
                                val catStyle = RoutineCategoryStyle.colorsFor(category.colorKey, isDark)
                                Surface(
                                    color = catStyle.chipContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = catStyle.chipContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isNegative) {
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isAlert) "Limite excedido" else "Evitar",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = avoidanceColors.third,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Compact comment icon
                IconButton(onClick = onCommentClick) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Anotação de $routine",
                        tint = onContainerColor.copy(alpha = if (hasComment) 1f else 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Bottom row: Meta/Limite + Semanal readout on left, compact tally controls on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (showDragHandle) 30.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val prefix = if (isNegative) "Limite" else "Meta"
                Text(
                    text = "$prefix: $effectiveGoal/dia • Sem: $weeklyDaysDone/${weeklyGoal}d",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = onContainerColor.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isGoalMet || isAlert) MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.primaryContainer
                            )
                            .clickable { onDecrement(routine) }
                            .testTag("dec_routine_$routine"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Diminuir $routine",
                            tint = onContainerColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Box(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = count,
                            transitionSpec = {
                                if (targetState > initialState) {
                                    slideInVertically(animationSpec = tween(220)) { h -> h } + fadeIn(tween(220)) togetherWith
                                        slideOutVertically(animationSpec = tween(220)) { h -> -h } + fadeOut(tween(220))
                                } else {
                                    slideInVertically(animationSpec = tween(220)) { h -> -h } + fadeIn(tween(220)) togetherWith
                                        slideOutVertically(animationSpec = tween(220)) { h -> h } + fadeOut(tween(220))
                                }
                            },
                            label = "count_animation"
                        ) { targetCount ->
                            SquareTallyCounter(
                                count = targetCount,
                                color = if (isAlert) MaterialTheme.colorScheme.error else onContainerColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAlert) MaterialTheme.colorScheme.error
                                else if (isNegative) avoidanceColors.third
                                else MaterialTheme.colorScheme.primary
                            )
                            .clickable { onIncrement(routine) }
                            .testTag("inc_routine_$routine"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Aumentar $routine",
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SquareTallyCounter(count: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(
        modifier = modifier.height(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (count == 0) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = color.copy(alpha = 0.5f)
                )
            } else {
                val fullSquares = count / 5
                val remainder = count % 5
                for (i in 0 until fullSquares) {
                    TallySquare(5, color)
                }
                if (remainder > 0) {
                    TallySquare(remainder, color)
                }
            }
        }
    }
}

@Composable
fun TallySquare(value: Int, color: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val strokeW = 2.2.dp.toPx()
        if (value >= 1) drawLine(color, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = strokeW)
        if (value >= 2) drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = strokeW)
        if (value >= 3) drawLine(color, Offset(size.width, size.height), Offset(size.width, 0f), strokeWidth = strokeW)
        if (value >= 4) drawLine(color, Offset(size.width, 0f), Offset(0f, 0f), strokeWidth = strokeW)
        if (value >= 5) drawLine(color, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = strokeW)
    }
}

@Composable
fun ReorderableRoutinesList(
    routines: List<String>,
    onReorder: (List<String>) -> Unit,
    itemContent: @Composable (String, Modifier) -> Unit
) {
    var currentItems by remember { mutableStateOf(routines) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var totalDragOffset by remember { mutableStateOf(0f) }
    var startIndex by remember { mutableStateOf(0) }
    var currentDragIndex by remember { mutableStateOf(0) }

    val currentItemsState = rememberUpdatedState(currentItems)
    val onReorderState = rememberUpdatedState(onReorder)

    LaunchedEffect(routines) {
        if (draggingKey == null) {
            currentItems = routines
        }
    }

    val density = LocalDensity.current
    var measuredItemHeightPx by remember { mutableStateOf(0f) }
    val spacingPx = with(density) { 10.dp.toPx() }
    val fallbackHeightPx = with(density) { 88.dp.toPx() }
    val stepHeightPx = if (measuredItemHeightPx > 0f) (measuredItemHeightPx + spacingPx) else (fallbackHeightPx + spacingPx)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        currentItems.forEach { item ->
            key(item) {
                val isDragging = item == draggingKey
                val zIndex = if (isDragging) 10f else 0f

                val visualYOffset = if (isDragging) {
                    totalDragOffset - ((currentDragIndex - startIndex) * stepHeightPx)
                } else 0f

                val dragHandleModifier = Modifier.pointerInput(item) {
                    detectDragGestures(
                        onDragStart = {
                            draggingKey = item
                            val idx = currentItemsState.value.indexOf(item)
                            startIndex = if (idx != -1) idx else 0
                            currentDragIndex = startIndex
                            totalDragOffset = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragOffset += dragAmount.y

                            val activeKey = draggingKey ?: return@detectDragGestures
                            val list = currentItemsState.value
                            val curIdx = list.indexOf(activeKey)
                            if (curIdx != -1 && stepHeightPx > 0f) {
                                var newIdx = currentDragIndex
                                while (true) {
                                    val relSlots = (totalDragOffset / stepHeightPx) - (newIdx - startIndex)
                                    if (relSlots > 0.55f && newIdx < list.lastIndex) {
                                        newIdx++
                                    } else if (relSlots < -0.55f && newIdx > 0) {
                                        newIdx--
                                    } else {
                                        break
                                    }
                                }

                                if (newIdx != curIdx) {
                                    val mutable = list.toMutableList()
                                    val moved = mutable.removeAt(curIdx)
                                    mutable.add(newIdx, moved)
                                    currentItems = mutable
                                    currentDragIndex = newIdx
                                }
                            }
                        },
                        onDragEnd = {
                            val finalItems = currentItemsState.value
                            draggingKey = null
                            totalDragOffset = 0f
                            onReorderState.value(finalItems)
                        },
                        onDragCancel = {
                            val finalItems = currentItemsState.value
                            draggingKey = null
                            totalDragOffset = 0f
                            onReorderState.value(finalItems)
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(zIndex)
                        .onSizeChanged { size ->
                            if (size.height > 0 && measuredItemHeightPx == 0f) {
                                measuredItemHeightPx = size.height.toFloat()
                            }
                        }
                        .graphicsLayer {
                            translationY = visualYOffset
                            if (isDragging) {
                                scaleX = 1.02f
                                scaleY = 1.02f
                                shadowElevation = 8.dp.toPx()
                            }
                        }
                ) {
                    itemContent(item, dragHandleModifier)
                }
            }
        }
    }
}

@Composable
fun WeeklyRoutineSummary(
    routines: List<String>,
    rates: Map<String, Float>,
    routineNegativeStatus: Map<String, Boolean>,
    routineGoals: Map<String, Int>,
    routineWeeklyGoals: Map<String, Int> = emptyMap(),
    weeklyRoutineDaysCompleted: Map<String, Int> = emptyMap()
) {
    if (routines.isEmpty()) return

    val cultivationRoutines = routines.filter { !(routineNegativeStatus[it] ?: false) }
    val avoidanceRoutines = routines.filter { routineNegativeStatus[it] ?: false }

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        if (cultivationRoutines.isNotEmpty()) {
            Text("Hábitos a Cultivar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Dias cumpridos nesta semana", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))

            cultivationRoutines.forEach { routine ->
                val rate = rates[routine] ?: 0f
                val goal = maxOf(1, routineGoals[routine] ?: 1)
                val weeklyGoal = routineWeeklyGoals[routine] ?: 7
                val daysDone = weeklyRoutineDaysCompleted[routine] ?: 0
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(0.44f)) {
                        Text(
                            text = routine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("Meta: $goal/dia • Sem: ${weeklyGoal}d", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { rate },
                        modifier = Modifier.weight(0.41f).height(8.dp).padding(horizontal = 8.dp),
                        color = if (daysDone >= weeklyGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    Text("$daysDone/${weeklyGoal}d", modifier = Modifier.weight(0.15f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }

        if (avoidanceRoutines.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text("Limites a Evitar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
            Text("Dias dentro do limite nesta semana", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))

            avoidanceRoutines.forEach { routine ->
                val rate = rates[routine] ?: 0f
                val goal = routineGoals[routine] ?: 0
                val weeklyGoal = routineWeeklyGoals[routine] ?: 7
                val daysDone = weeklyRoutineDaysCompleted[routine] ?: 0
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(0.44f)) {
                        Text(
                            text = routine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("Limite: $goal/dia • Sem: ${weeklyGoal}d", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { rate },
                        modifier = Modifier.weight(0.41f).height(8.dp).padding(horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                    Text("$daysDone/${weeklyGoal}d", modifier = Modifier.weight(0.15f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }
    }
}
