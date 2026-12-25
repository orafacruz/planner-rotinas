package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Task
import java.util.Calendar
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.RoutineCategory
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.m3.style.m3ChartStyle
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.entry.entryModelOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsDashboard(allTasks: List<Task>, viewModel: PlannerViewModel, categories: List<String>) {
    var selectedTabIndex by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                text = { Text("Rotinas", fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("insights_subtab_rotinas")
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                text = { Text("Tarefas", fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("insights_subtab_tarefas")
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (selectedTabIndex == 0) {
                RoutinesInsights(viewModel)
            } else {
                TasksInsights(allTasks, viewModel, categories)
            }
        }
    }
}

enum class TimeFilter(val label: String) {
    ALL("Todo o período"),
    THIS_WEEK("Esta semana"),
    LAST_WEEK("Semana passada"),
    THIS_MONTH("Este mês"),
    LAST_MONTH("Mês passado")
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TasksInsights(allTasks: List<Task>, viewModel: PlannerViewModel, categories: List<String>) {
    var currentFilter by remember { mutableStateOf(TimeFilter.ALL) }
    var expandedFilter by remember { mutableStateOf(false) }
    
    val filteredTasks = remember(allTasks, currentFilter) {
        val now = Calendar.getInstance()
        val dayOfWeek = now.get(Calendar.DAY_OF_WEEK)
        val daysToMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
        val startOfThisWeek = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -daysToMonday)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endOfThisWeek = startOfThisWeek + (7 * 24 * 60 * 60 * 1000L) - 1

        val startOfLastWeek = startOfThisWeek - (7 * 24 * 60 * 60 * 1000L)
        val endOfLastWeek = startOfThisWeek - 1

        allTasks.filter { task ->
            if (currentFilter == TimeFilter.ALL) return@filter true
            
            when (currentFilter) {
                TimeFilter.THIS_WEEK -> task.dateMillis in startOfThisWeek..endOfThisWeek
                TimeFilter.LAST_WEEK -> task.dateMillis in startOfLastWeek..endOfLastWeek
                TimeFilter.THIS_MONTH -> {
                    val taskCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
                    taskCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    taskCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                }
                TimeFilter.LAST_MONTH -> {
                    val taskCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
                    val lastMonth = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
                    taskCal.get(Calendar.YEAR) == lastMonth.get(Calendar.YEAR) &&
                    taskCal.get(Calendar.MONTH) == lastMonth.get(Calendar.MONTH)
                }
                else -> true
            }
        }
    }

    val totalTasks = filteredTasks.size
    val completedTasks = filteredTasks.filter { it.isCompleted }
    val pendingTasks = totalTasks - completedTasks.size
    
    val totalWeight = filteredTasks.sumOf { if (it.isHighPriority) 2 else 1 }
    val completedWeight = filteredTasks.filter { it.isCompleted }.sumOf { if (it.isHighPriority) 2 else 1 }
    val weightedCompletionRate = if (totalWeight == 0) 0f else completedWeight.toFloat() / totalWeight.toFloat()
    val rawCompletionRate = if (totalTasks == 0) 0f else completedTasks.size.toFloat() / totalTasks.toFloat()

    val highPriorityTasks = filteredTasks.filter { it.isHighPriority }
    val highPriorityCompleted = highPriorityTasks.count { it.isCompleted }
    
    val categoryCounts = filteredTasks.groupBy { it.tag }.mapValues { (_, tasks) ->
        val total = tasks.size
        val completed = tasks.count { it.isCompleted }
        Pair(total, completed)
    }.toList().sortedByDescending { it.second.first }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Visão Geral",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                
                Box {
                    OutlinedButton(onClick = { expandedFilter = true }) {
                        Text(currentFilter.label)
                    }
                    DropdownMenu(
                        expanded = expandedFilter,
                        onDismissRequest = { expandedFilter = false }
                    ) {
                        TimeFilter.values().forEach { filter ->
                            DropdownMenuItem(
                                text = { Text(filter.label) },
                                onClick = {
                                    currentFilter = filter
                                    expandedFilter = false
                                }
                            )
                        }
                    }
                }
            }
        }
        
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InsightCard(
                    modifier = Modifier.weight(1f),
                    title = "Taxa Ponderada",
                    value = "${(weightedCompletionRate * 100).toInt()}%",
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                )
                InsightCard(
                    modifier = Modifier.weight(1f),
                    title = "Taxa Direta",
                    value = "${(rawCompletionRate * 100).toInt()}%",
                    icon = { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) }
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ℹ️ Ponderação ativada: Tarefas com Alta Prioridade possuem peso 2x no cálculo da Taxa Ponderada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Status das Tarefas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Concluídas", style = MaterialTheme.typography.bodyMedium)
                            Text("${completedTasks.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Column {
                            Text("Pendentes", style = MaterialTheme.typography.bodyMedium)
                            Text("$pendingTasks", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }
                        Column {
                            Text("Alta Priorid.", style = MaterialTheme.typography.bodyMedium)
                            Text("${highPriorityCompleted}/${highPriorityTasks.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Column {
                            Text("Total", style = MaterialTheme.typography.bodyMedium)
                            Text("$totalTasks", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        
        if (categoryCounts.isNotEmpty()) {
            item {
                Text(
                    text = "Progresso por Categoria",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                )
            }
            
            items(categoryCounts.size) { index ->
                val (category, counts) = categoryCounts[index]
                val (total, completed) = counts
                val progress = if (total == 0) 0f else completed.toFloat() / total.toFloat()
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = progress,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 1000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "progress_animation"
                )
                
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(category, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("$completed / $total", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }
        
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Tarefas no Período",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
            )
        }
        
        if (filteredTasks.isEmpty()) {
            item {
                Text("Nenhuma tarefa neste período.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(filteredTasks.size, key = { filteredTasks[it].id }) { index ->
                val task = filteredTasks[index]
                TaskCard(
                    task = task,
                    viewModel = viewModel,
                    modifier = Modifier.animateItem(),
                    categories = categories
                )
            }
        }
        
        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
@Composable
fun RoutinesInsights(viewModel: PlannerViewModel) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val routineCounts by viewModel.routineCounts.collectAsStateWithLifecycle()
    val routineGoals by viewModel.routineGoals.collectAsStateWithLifecycle()
    val routineNegativeStatus by viewModel.routineNegativeStatus.collectAsStateWithLifecycle()
    val routineEligibleDays by viewModel.routineEligibleDays.collectAsStateWithLifecycle()
    val routineHistory by viewModel.routineHistory.collectAsStateWithLifecycle()
    val routineComments by viewModel.routineComments.collectAsStateWithLifecycle()
    val routineCategories by viewModel.routineCategories.collectAsStateWithLifecycle()
    val routineCategoryMap by viewModel.routineCategoryMap.collectAsStateWithLifecycle()
    val routineStreaks by viewModel.routineStreaks.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    var currentFilter by remember { mutableStateOf(TimeFilter.THIS_WEEK) }
    var expandedFilter by remember { mutableStateOf(false) }

    val nowCal = remember { Calendar.getInstance() }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth0 = nowCal.get(Calendar.MONTH)
    var heatmapYear by remember { mutableStateOf(currentYear) }
    var heatmapMonth0 by remember { mutableStateOf(currentMonth0) }
    var heatmapCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedHeatmapDay by remember { mutableStateOf<HeatmapDayStatus?>(null) }

    LaunchedEffect(routineCategories, heatmapCategoryId) {
        if (heatmapCategoryId != null && routineCategories.none { it.id == heatmapCategoryId }) {
            heatmapCategoryId = null
        }
    }

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")) }
    val todayStr = remember { sdf.format(java.util.Date()) }

    val historyIndex = remember(routineHistory) {
        RoutineAnalytics.computeHistoryIndex(routineHistory)
    }
    val categoriesById = remember(routineCategories) {
        routineCategories.associateBy { it.id }
    }
    val fallbackCatId = routineCategories.firstOrNull()?.id ?: RoutineCategory.ID_HEALTH

    val evalDates = remember(currentFilter, historyIndex, todayStr) {
        val dates = mutableListOf<String>()
        val cal = Calendar.getInstance()
        when (currentFilter) {
            TimeFilter.ALL -> {
                val set = historyIndex.allDates.toMutableSet()
                set.add(todayStr)
                set.filter { it <= todayStr }.sorted()
            }
            TimeFilter.THIS_WEEK -> {
                val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                val daysToMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
                cal.add(Calendar.DAY_OF_YEAR, -daysToMonday)
                for (i in 0..6) {
                    dates.add(sdf.format(cal.time))
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                dates
            }
            TimeFilter.LAST_WEEK -> {
                val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                val daysToMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
                cal.add(Calendar.DAY_OF_YEAR, -daysToMonday - 7)
                for (i in 0..6) {
                    dates.add(sdf.format(cal.time))
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                dates
            }
            TimeFilter.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                for (i in 1..maxDay) {
                    dates.add(sdf.format(cal.time))
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                }
                dates
            }
            TimeFilter.LAST_MONTH -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                for (i in 1..maxDay) {
                    dates.add(sdf.format(cal.time))
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                }
                dates
            }
        }
    }

    val routineStats = remember(evalDates, routines, routineCounts, routineGoals, routineNegativeStatus, routineEligibleDays, historyIndex, todayStr) {
        val checkCal = Calendar.getInstance()
        val historyCounts = historyIndex.countsByDateAndRoutine
        val routineMinDates = historyIndex.minDateByRoutine

        routines.associateWith { routine ->
            val goal = routineGoals[routine] ?: 1
            val isNegative = routineNegativeStatus[routine] ?: false
            val eligibleDays = routineEligibleDays[routine] ?: setOf(1, 2, 3, 4, 5, 6, 7)
            val minDate = routineMinDates[routine] ?: todayStr

            var successes = 0
            var totalEligibleDays = 0

            evalDates.forEach { dateStr ->
                val dateObj = try { sdf.parse(dateStr) } catch (_: Exception) { null }
                val currentDayOfWeek = if (dateObj != null) {
                    checkCal.time = dateObj
                    checkCal.get(Calendar.DAY_OF_WEEK)
                } else 1

                if (currentDayOfWeek in eligibleDays && dateStr >= minDate && dateStr <= todayStr) {
                    totalEligibleDays++
                    val count = if (dateStr == todayStr) {
                        routineCounts[routine] ?: 0
                    } else {
                        historyCounts["$dateStr|$routine"] ?: 0
                    }
                    if (RoutineAnalytics.isRoutineDaySuccessful(count, goal, isNegative)) {
                        successes++
                    }
                }
            }
            val rate = if (totalEligibleDays == 0) 0f else successes.toFloat() / totalEligibleDays.toFloat()
            Triple(successes, rate, totalEligibleDays)
        }
    }

    val cultivationRoutines = routines.filter { !(routineNegativeStatus[it] ?: false) }
    val avoidanceRoutines = routines.filter { routineNegativeStatus[it] ?: false }

    val overallCultivationRate = if (cultivationRoutines.isEmpty()) 0f else cultivationRoutines.map { routineStats[it]?.second ?: 0f }.average().toFloat()
    val overallAvoidanceRate = if (avoidanceRoutines.isEmpty()) 0f else avoidanceRoutines.map { routineStats[it]?.second ?: 0f }.average().toFloat()
    val topBestStreak = remember(routineStreaks) {
        routineStreaks.values.maxOfOrNull { it.bestStreak } ?: 0
    }

    val categoryRankings = remember(
        routineCategories,
        routines,
        routineCategoryMap,
        routineNegativeStatus,
        routineStats,
        routineStreaks
    ) {
        RoutineAnalytics.computeCategoryRankings(
            categories = routineCategories,
            routines = routines,
            routineCategoryMap = routineCategoryMap,
            routineNegativeStatus = routineNegativeStatus,
            routineRates = routineStats.mapValues { it.value.second },
            routineStreaks = routineStreaks
        )
    }

    val heatmapRoutines = remember(routines, routineCategoryMap, heatmapCategoryId, fallbackCatId, categoriesById) {
        if (heatmapCategoryId == null) {
            routines
        } else {
            routines.filter { routine ->
                val mapped = routineCategoryMap[routine]
                val resolved = if (mapped != null && mapped in categoriesById) mapped else fallbackCatId
                resolved == heatmapCategoryId
            }
        }
    }

    val heatmapCommentKeys = remember(routineComments) {
        routineComments.filterValues { it.isNotBlank() }.keys
    }

    val heatmapDays = remember(
        heatmapYear,
        heatmapMonth0,
        heatmapRoutines,
        routineCounts,
        routineGoals,
        routineNegativeStatus,
        routineEligibleDays,
        historyIndex,
        heatmapCommentKeys,
        todayStr
    ) {
        RoutineAnalytics.computeMonthlyHeatmap(
            year = heatmapYear,
            month0Based = heatmapMonth0,
            routines = heatmapRoutines,
            routineCounts = routineCounts,
            routineGoals = routineGoals,
            routineNegativeStatus = routineNegativeStatus,
            routineEligibleDays = routineEligibleDays,
            historyIndex = historyIndex,
            commentDatesAndRoutines = heatmapCommentKeys,
            todayStr = todayStr
        )
    }

    val commentsForSelectedDay = remember(selectedHeatmapDay, routineComments, heatmapRoutines) {
        val day = selectedHeatmapDay ?: return@remember emptyList<Pair<String, String>>()
        val allowedSet = heatmapRoutines.toSet()
        routineComments.entries
            .filter { (key, value) ->
                value.isNotBlank() &&
                    key.substringBefore("|") == day.dateStr &&
                    key.substringAfter("|") in allowedSet
            }
            .map { (key, value) -> key.substringAfter("|") to value }
    }

    val isNextMonthDisabled = heatmapYear > currentYear || (heatmapYear == currentYear && heatmapMonth0 >= currentMonth0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RoutineChartSection(
                routines = routines,
                routineCounts = routineCounts,
                routineGoals = routineGoals,
                routineNegativeStatus = routineNegativeStatus,
                routineEligibleDays = routineEligibleDays,
                routineHistory = routineHistory,
                routineComments = routineComments,
                routineCategories = routineCategories,
                routineCategoryMap = routineCategoryMap,
                routineStreaks = routineStreaks,
                isDarkMode = isDarkMode
            )
        }

        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Resumo do Período",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Box {
                    OutlinedButton(
                        onClick = { expandedFilter = true },
                        modifier = Modifier.testTag("insights_period_filter")
                    ) {
                        Text(currentFilter.label, maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = expandedFilter,
                        onDismissRequest = { expandedFilter = false }
                    ) {
                        TimeFilter.values().forEach { filter ->
                            DropdownMenuItem(
                                text = { Text(filter.label) },
                                onClick = {
                                    currentFilter = filter
                                    expandedFilter = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Cultivar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "${(overallCultivationRate * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "sucesso",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Evitar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text(
                            "${(overallAvoidanceRate * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            "no limite",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text("Recorde", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Text(
                            "${topBestStreak}d",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            "seguidos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        item {
            CategoryRankingCard(
                rankings = categoryRankings,
                isDark = isDarkMode
            )
        }

        item {
            MonthlyHeatmapCard(
                year = heatmapYear,
                month0Based = heatmapMonth0,
                onPrevMonth = {
                    selectedHeatmapDay = null
                    if (heatmapMonth0 == 0) {
                        heatmapMonth0 = 11
                        heatmapYear -= 1
                    } else {
                        heatmapMonth0 -= 1
                    }
                },
                onNextMonth = {
                    if (!isNextMonthDisabled) {
                        selectedHeatmapDay = null
                        if (heatmapMonth0 == 11) {
                            heatmapMonth0 = 0
                            heatmapYear += 1
                        } else {
                            heatmapMonth0 += 1
                        }
                    }
                },
                isNextMonthDisabled = isNextMonthDisabled,
                categories = routineCategories,
                selectedCategoryId = heatmapCategoryId,
                onSelectCategory = {
                    heatmapCategoryId = it
                    selectedHeatmapDay = null
                },
                days = heatmapDays,
                selectedDay = selectedHeatmapDay,
                onSelectDay = { selectedHeatmapDay = it },
                commentsForSelectedDay = commentsForSelectedDay,
                isDark = isDarkMode
            )
        }

        if (cultivationRoutines.isNotEmpty()) {
            item {
                Text(
                    text = "Taxa e Sequências: Cultivar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(cultivationRoutines.size) { index ->
                val routine = cultivationRoutines[index]
                val (successes, rate, totalDays) = routineStats[routine] ?: Triple(0, 0f, 0)
                val cat = categoriesById[routineCategoryMap[routine] ?: fallbackCatId]
                val catStyle = cat?.let { RoutineCategoryStyle.colorsFor(it.colorKey, isDarkMode) }
                val streak = routineStreaks[routine] ?: RoutineStreakStats()
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = rate,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "progress_animation_cultivate_$routine"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = routine,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (cat != null && catStyle != null) {
                                    Surface(
                                        color = catStyle.chipContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catStyle.chipContent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (streak.currentStreak > 0) {
                                    StreakPill(days = streak.currentStreak, isDark = isDarkMode, compact = true, isWeekly = streak.isWeeklyStreak)
                                }
                                if (streak.bestStreak > 0) {
                                    BestStreakPill(days = streak.bestStreak, isDark = isDarkMode, isWeekly = streak.isWeeklyStreak)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$successes/$totalDays (${(rate * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = catStyle?.accent ?: MaterialTheme.colorScheme.primary,
                        trackColor = catStyle?.chipContainer ?: MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }

        if (avoidanceRoutines.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Taxa e Sequências: Evitar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RoutineCategoryStyle.avoidanceColors(isDarkMode).third
                )
            }

            items(avoidanceRoutines.size) { index ->
                val routine = avoidanceRoutines[index]
                val (successes, rate, totalDays) = routineStats[routine] ?: Triple(0, 0f, 0)
                val cat = categoriesById[routineCategoryMap[routine] ?: fallbackCatId]
                val catStyle = cat?.let { RoutineCategoryStyle.colorsFor(it.colorKey, isDarkMode) }
                val avoidanceColors = RoutineCategoryStyle.avoidanceColors(isDarkMode)
                val streak = routineStreaks[routine] ?: RoutineStreakStats()
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = rate,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "progress_animation_avoid_$routine"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = routine,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (cat != null && catStyle != null) {
                                    Surface(
                                        color = catStyle.chipContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catStyle.chipContent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (streak.currentStreak > 0) {
                                    StreakPill(days = streak.currentStreak, isDark = isDarkMode, compact = true, isWeekly = streak.isWeeklyStreak)
                                }
                                if (streak.bestStreak > 0) {
                                    BestStreakPill(days = streak.bestStreak, isDark = isDarkMode, isWeekly = streak.isWeeklyStreak)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$successes/$totalDays (${(rate * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = avoidanceColors.third,
                        trackColor = RoutineCategoryStyle.avoidanceBadgeContainer(isDarkMode)
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun InsightCard(modifier: Modifier = Modifier, title: String, value: String, icon: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
fun RoutineChartSection(
    routines: List<String>,
    routineCounts: Map<String, Int>,
    routineGoals: Map<String, Int> = emptyMap(),
    routineNegativeStatus: Map<String, Boolean> = emptyMap(),
    routineEligibleDays: Map<String, Set<Int>> = emptyMap(),
    routineHistory: Set<String>,
    routineComments: Map<String, String> = emptyMap(),
    routineCategories: List<RoutineCategory> = emptyList(),
    routineCategoryMap: Map<String, String> = emptyMap(),
    routineStreaks: Map<String, RoutineStreakStats> = emptyMap(),
    isDarkMode: Boolean = false
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedRoutine by remember { mutableStateOf(routines.firstOrNull() ?: "") }
    var selectedPeriod by remember { mutableStateOf(TimeFilter.THIS_WEEK) }
    var expandedRoutine by remember { mutableStateOf(false) }
    var expandedPeriod by remember { mutableStateOf(false) }

    LaunchedEffect(routines) {
        if (routines.isEmpty()) {
            selectedRoutine = ""
        } else if (selectedRoutine !in routines) {
            selectedRoutine = routines.first()
        }
    }

    val selectedGoal = routineGoals[selectedRoutine] ?: 1
    val selectedIsNegative = routineNegativeStatus[selectedRoutine] ?: false
    val selectedEligibleDays = routineEligibleDays[selectedRoutine] ?: setOf(1, 2, 3, 4, 5, 6, 7)
    val selectedStreak = routineStreaks[selectedRoutine] ?: RoutineStreakStats()
    val selectedCategory = remember(selectedRoutine, routineCategories, routineCategoryMap) {
        val catId = routineCategoryMap[selectedRoutine]
        routineCategories.find { it.id == catId } ?: routineCategories.firstOrNull()
    }

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")) }
    val todayStr = remember { sdf.format(java.util.Date()) }

    // Generate dates for the period
    val evalDates = remember(selectedPeriod, routineHistory, todayStr) {
        val dates = mutableListOf<String>()
        val cal = java.util.Calendar.getInstance()
        when (selectedPeriod) {
            TimeFilter.ALL -> {
                val set = routineHistory.mapNotNull { it.split("|").getOrNull(0) }.toMutableSet()
                set.add(todayStr)
                set.filter { it <= todayStr }.sorted()
            }
            TimeFilter.THIS_WEEK -> {
                val dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
                val daysToMonday = if (dayOfWeek == java.util.Calendar.SUNDAY) 6 else dayOfWeek - java.util.Calendar.MONDAY
                cal.add(java.util.Calendar.DAY_OF_YEAR, -daysToMonday)
                for (i in 0..6) {
                    dates.add(sdf.format(cal.time))
                    cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                dates
            }
            TimeFilter.LAST_WEEK -> {
                val dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
                val daysToMonday = if (dayOfWeek == java.util.Calendar.SUNDAY) 6 else dayOfWeek - java.util.Calendar.MONDAY
                cal.add(java.util.Calendar.DAY_OF_YEAR, -daysToMonday - 7)
                for (i in 0..6) {
                    dates.add(sdf.format(cal.time))
                    cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                dates
            }
            TimeFilter.THIS_MONTH -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                for (i in 1..maxDay) {
                    dates.add(sdf.format(cal.time))
                    cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
                }
                dates
            }
            TimeFilter.LAST_MONTH -> {
                cal.add(java.util.Calendar.MONTH, -1)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                for (i in 1..maxDay) {
                    dates.add(sdf.format(cal.time))
                    cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
                }
                dates
            }
        }
    }

    // Chart Data
    val filteredComments = remember(routineComments, evalDates, selectedRoutine) {
        routineComments.filterKeys { key ->
            val date = key.substringBefore("|")
            val rName = key.substringAfter("|")
            date in evalDates && rName == selectedRoutine
        }.toList().sortedByDescending { it.first.substringBefore("|") }
    }

    val chartData = remember(selectedRoutine, evalDates, routineCounts, routineHistory, todayStr) {
        if (selectedRoutine.isBlank() || evalDates.isEmpty()) return@remember emptyList<Float>()
        
        val historyCounts = HashMap<String, Float>()
        for (entry in routineHistory) {
            val parts = entry.split("|")
            if (parts.size >= 3 && parts[1] == selectedRoutine) {
                historyCounts[parts[0]] = parts[2].toFloatOrNull() ?: 0f
            }
        }

        evalDates.map { dateStr ->
            if (dateStr == todayStr) {
                (routineCounts[selectedRoutine] ?: 0).toFloat()
            } else {
                historyCounts[dateStr] ?: 0f
            }
        }
    }
    
    Column(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Acompanhamento de Rotinas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        if (selectedRoutine.isNotBlank()) {
                            exportPdf(
                                context = context,
                                routineName = selectedRoutine,
                                periodLabel = selectedPeriod.label,
                                evalDates = evalDates,
                                routineCounts = routineCounts,
                                routineHistory = routineHistory,
                                filteredComments = filteredComments,
                                goal = selectedGoal,
                                isNegative = selectedIsNegative,
                                eligibleDays = selectedEligibleDays,
                                categoryName = selectedCategory?.name ?: "",
                                streakStats = selectedStreak
                            )
                        }
                    },
                    enabled = selectedRoutine.isNotBlank(),
                    modifier = Modifier.testTag("export_routine_pdf_button")
                ) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "Exportar PDF")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Routine Selector
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { expandedRoutine = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selectedRoutine.isBlank()) "Rotina..." else selectedRoutine,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = expandedRoutine,
                        onDismissRequest = { expandedRoutine = false }
                    ) {
                        routines.forEach { r ->
                            DropdownMenuItem(
                                text = { Text(r) },
                                onClick = {
                                    selectedRoutine = r
                                    expandedRoutine = false
                                }
                            )
                        }
                    }
                }
                // Period Selector
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { expandedPeriod = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedPeriod.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(
                        expanded = expandedPeriod,
                        onDismissRequest = { expandedPeriod = false }
                    ) {
                        TimeFilter.values().forEach { filter ->
                            DropdownMenuItem(
                                text = { Text(filter.label) },
                                onClick = {
                                    selectedPeriod = filter
                                    expandedPeriod = false
                                }
                            )
                        }
                    }
                }
            }

            if (selectedRoutine.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedCategory?.let { cat ->
                        val catStyle = RoutineCategoryStyle.colorsFor(cat.colorKey, isDarkMode)
                        Surface(
                            color = catStyle.chipContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = catStyle.chipContent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (selectedStreak.currentStreak > 0) {
                        StreakPill(days = selectedStreak.currentStreak, isDark = isDarkMode, isWeekly = selectedStreak.isWeeklyStreak)
                    }
                    if (selectedStreak.bestStreak > 0) {
                        BestStreakPill(days = selectedStreak.bestStreak, isDark = isDarkMode, showLabel = true, isWeekly = selectedStreak.isWeeklyStreak)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            if (chartData.isNotEmpty()) {
                val chartEntryModel = entryModelOf(*chartData.toTypedArray())
                val maxData = chartData.maxOrNull() ?: 0f
                val customMaxY = if (maxData > 3f) maxOf(5f, maxData) else 3f
                
                ProvideChartStyle(m3ChartStyle()) {
                    val pointColor = MaterialTheme.colorScheme.primary.toArgb()
                    val defaultLine = com.patrykandpatrick.vico.compose.style.currentChartStyle.lineChart.lines.first()
                    Chart(
                        chart = lineChart(
                            lines = listOf(
                                com.patrykandpatrick.vico.core.chart.line.LineChart.LineSpec(
                                    lineColor = defaultLine.lineColor,
                                    lineBackgroundShader = defaultLine.lineBackgroundShader,
                                    lineThicknessDp = defaultLine.lineThicknessDp,
                                    point = com.patrykandpatrick.vico.core.component.shape.ShapeComponent(
                                        shape = com.patrykandpatrick.vico.core.component.shape.Shapes.pillShape,
                                        color = pointColor
                                    ),
                                    pointSizeDp = 6f
                                )
                            ),
                            axisValuesOverrider = com.patrykandpatrick.vico.core.chart.values.AxisValuesOverrider.fixed(minY = 0f, maxY = customMaxY)
                        ),
                        model = chartEntryModel,
                        startAxis = rememberStartAxis(
                            itemPlacer = com.patrykandpatrick.vico.core.axis.AxisItemPlacer.Vertical.default(
                                maxItemCount = customMaxY.toInt() + 1
                            ),
                            valueFormatter = { value, _ -> value.toInt().toString() }
                        ),
                        bottomAxis = rememberBottomAxis(
                            valueFormatter = { value, _ -> 
                                val index = value.toInt()
                                if (index >= 0 && index < evalDates.size) {
                                    val dateStr = evalDates[index]
                                    dateStr.substring(8, 10)
                                } else {
                                    ""
                                }
                            }
                        )
                    )
                }
            } else {
                Text(
                    text = "Nenhum dado disponível",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
        
        
        if (filteredComments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Anotações do Período",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            filteredComments.forEach { (key, comment) ->
                val dateStr = key.substringBefore("|")
                val routineName = key.substringAfter("|")
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = routineName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = comment,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

fun exportPdf(
    context: android.content.Context,
    routineName: String,
    periodLabel: String,
    evalDates: List<String>,
    routineCounts: Map<String, Int>,
    routineHistory: Set<String>,
    filteredComments: List<Pair<String, String>>,
    goal: Int = 1,
    isNegative: Boolean = false,
    eligibleDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    categoryName: String = "",
    streakStats: RoutineStreakStats = RoutineStreakStats()
) {
    val pdfDocument = android.graphics.pdf.PdfDocument()
    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
    var page = pdfDocument.startPage(pageInfo)
    var canvas = page.canvas
    val paint = android.graphics.Paint().apply {
        textSize = 13f
        color = android.graphics.Color.BLACK
    }
    val titlePaint = android.graphics.Paint().apply {
        textSize = 20f
        color = android.graphics.Color.BLACK
        isFakeBoldText = true
    }

    var y = 50f

    canvas.drawText("Relatório: $routineName", 50f, y, titlePaint)
    y += 26f
    if (categoryName.isNotBlank()) {
        canvas.drawText("Categoria: $categoryName", 50f, y, paint)
        y += 20f
    }
    val goalLabel = if (isNegative) "Evitar (Limite: ${goal.coerceAtLeast(0)}/dia)" else "Cultivar (Meta: ${maxOf(1, goal)}/dia)"
    canvas.drawText("Tipo / Meta: $goalLabel", 50f, y, paint)
    y += 20f
    canvas.drawText("Período: $periodLabel", 50f, y, paint)
    y += 26f

    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR"))
    val todayStr = sdf.format(java.util.Date())
    val historyIndex = RoutineAnalytics.computeHistoryIndex(routineHistory)
    val minDate = historyIndex.minDateByRoutine[routineName] ?: todayStr
    val checkCal = Calendar.getInstance()

    var successes = 0
    var totalEligibleDays = 0
    evalDates.forEach { dateStr ->
        val dateObj = try { sdf.parse(dateStr) } catch (_: Exception) { null }
        val dayOfWeek = if (dateObj != null) {
            checkCal.time = dateObj
            checkCal.get(Calendar.DAY_OF_WEEK)
        } else 1
        if (dayOfWeek in eligibleDays && dateStr >= minDate && dateStr <= todayStr) {
            totalEligibleDays++
            val count = if (dateStr == todayStr) {
                routineCounts[routineName] ?: 0
            } else {
                historyIndex.countsByDateAndRoutine["$dateStr|$routineName"] ?: 0
            }
            if (RoutineAnalytics.isRoutineDaySuccessful(count, goal, isNegative)) {
                successes++
            }
        }
    }

    val ratePercent = if (totalEligibleDays == 0) 0 else ((successes.toFloat() / totalEligibleDays.toFloat()) * 100).toInt()
    canvas.drawText("Dias com sucesso: $successes / $totalEligibleDays ($ratePercent%)", 50f, y, paint)
    y += 20f
    val streakUnit = if (streakStats.isWeeklyStreak) "semanas" else "dias"
    canvas.drawText(
        "Sequência atual: ${streakStats.currentStreak} $streakUnit  |  Recorde: ${streakStats.bestStreak} $streakUnit",
        50f,
        y,
        paint
    )
    y += 36f
    
    canvas.drawText("Anotações do período:", 50f, y, titlePaint)
    y += 30f
    
    var pageNum = 1
    if (filteredComments.isEmpty()) {
        canvas.drawText("Nenhuma anotação encontrada.", 50f, y, paint)
    } else {
        for ((key, comment) in filteredComments) {
            val dateStr = key.substringBefore("|")
            canvas.drawText("Data: $dateStr", 50f, y, paint)
            y += 20f
            val words = comment.split(" ")
            var line = ""
            for (word in words) {
                if (paint.measureText(line + word) < 500f) {
                    line += "$word "
                } else {
                    canvas.drawText(line, 50f, y, paint)
                    y += 20f
                    line = "$word "
                    if (y > 800f) {
                        pdfDocument.finishPage(page)
                        pageNum++
                        val newPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                        page = pdfDocument.startPage(newPageInfo)
                        canvas = page.canvas
                        y = 50f
                    }
                }
            }
            if (line.isNotBlank()) {
                canvas.drawText(line, 50f, y, paint)
                y += 30f
            }
            
            if (y > 780f) {
                pdfDocument.finishPage(page)
                pageNum++
                val newPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                page = pdfDocument.startPage(newPageInfo)
                canvas = page.canvas
                y = 50f
            }
        }
    }
    
    pdfDocument.finishPage(page)
    
    try {
        val file = java.io.File(context.cacheDir, "relatorio_${routineName.replace(" ", "_")}.pdf")
        val outputStream = java.io.FileOutputStream(file)
        pdfDocument.writeTo(outputStream)
        pdfDocument.close()
        
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Compartilhar Relatório"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
