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
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.m3.style.m3ChartStyle
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.entry.entryModelOf

@Composable
fun InsightsDashboard(allTasks: List<Task>, viewModel: PlannerViewModel, categories: List<String>) {
    var selectedTabIndex by remember { mutableStateOf(0) }
    
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                text = { Text("Tarefas") }
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                text = { Text("Rotinas") }
            )
        }
        
        Box(modifier = Modifier.weight(1f)) {
            if (selectedTabIndex == 0) {
                TasksInsights(allTasks, viewModel, categories)
            } else {
                RoutinesInsights(viewModel)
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
                    icon = { Icon(Icons.Default.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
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
                    modifier = Modifier.animateItemPlacement(),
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

    var currentFilter by remember { mutableStateOf(TimeFilter.THIS_WEEK) }
    var expandedFilter by remember { mutableStateOf(false) }

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
    val todayStr = remember { sdf.format(java.util.Date()) }

    val evalDates = remember(currentFilter, routineHistory, todayStr) {
        val dates = mutableListOf<String>()
        val cal = Calendar.getInstance()
        when (currentFilter) {
            TimeFilter.ALL -> {
                val set = routineHistory.mapNotNull { it.split("|").getOrNull(0) }.toMutableSet()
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

    val routineStats = remember(evalDates, routines, routineCounts, routineGoals, routineNegativeStatus, routineEligibleDays, routineHistory, todayStr) {
        val checkCal = Calendar.getInstance()
        val historyCounts = HashMap<String, Int>(routineHistory.size)
        val routineMinDates = HashMap<String, String>()
        for (entry in routineHistory) {
            val parts = entry.split("|")
            if (parts.size >= 3) {
                val date = parts[0]
                val name = parts[1]
                val count = parts[2].toIntOrNull() ?: 0
                historyCounts["$date|$name"] = count
                val currentMin = routineMinDates[name]
                if (currentMin == null || date < currentMin) {
                    routineMinDates[name] = date
                }
            }
        }

        routines.associateWith { routine ->
            val goal = routineGoals[routine] ?: 1
            val isNegative = routineNegativeStatus[routine] ?: false
            val eligibleDays = routineEligibleDays[routine] ?: setOf(1, 2, 3, 4, 5, 6, 7)
            val effectiveGoal = if (isNegative) goal else maxOf(1, goal)
            val minDate = routineMinDates[routine] ?: todayStr

            var successes = 0
            var totalEligibleDays = 0

            evalDates.forEach { dateStr ->
                val dateObj = try { sdf.parse(dateStr) } catch (e: Exception) { null }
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
                    val isSuccess = if (isNegative) count <= effectiveGoal else count >= effectiveGoal
                    if (isSuccess) successes++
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RoutineChartSection(
                routines = routines,
                routineCounts = routineCounts,
                routineHistory = routineHistory,
                routineComments = routineComments
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Insights sobre Hábitos",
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Cultivar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${(overallCultivationRate * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("sucesso no período", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Evitar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text("${(overallAvoidanceRate * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text("dentro do limite", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha=0.7f))
                    }
                }
            }
        }

        if (cultivationRoutines.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Taxa de Sucesso: Cultivar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            items(cultivationRoutines.size) { index ->
                val routine = cultivationRoutines[index]
                val (successes, rate, totalDays) = routineStats[routine] ?: Triple(0, 0f, 0)
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = rate,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 1000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "progress_animation_cultivate"
                )

                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(routine, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("$successes / $totalDays dias (${(rate * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        if (avoidanceRoutines.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Taxa de Sucesso: Evitar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            items(avoidanceRoutines.size) { index ->
                val routine = avoidanceRoutines[index]
                val (successes, rate, totalDays) = routineStats[routine] ?: Triple(0, 0f, 0)
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = rate,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 1000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "progress_animation_avoid"
                )

                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(routine, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("$successes / $totalDays dias (${(rate * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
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
    routineHistory: Set<String>,
    routineComments: Map<String, String> = emptyMap()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedRoutine by remember { mutableStateOf(routines.firstOrNull() ?: "") }
    var selectedPeriod by remember { mutableStateOf(TimeFilter.THIS_WEEK) }
    var expandedRoutine by remember { mutableStateOf(false) }
    var expandedPeriod by remember { mutableStateOf(false) }

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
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
                IconButton(onClick = {
                    exportPdf(context, selectedRoutine, selectedPeriod.label, evalDates, routineCounts, routineHistory, filteredComments)
                }) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "Exportar PDF")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Routine Selector
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { expandedRoutine = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = if (selectedRoutine.isBlank()) "Rotina..." else selectedRoutine, maxLines = 1)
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
                        Text(selectedPeriod.label, maxLines = 1)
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
    filteredComments: List<Pair<String, String>>
) {
    val pdfDocument = android.graphics.pdf.PdfDocument()
    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
    var page = pdfDocument.startPage(pageInfo)
    var canvas = page.canvas
    val paint = android.graphics.Paint().apply {
        textSize = 14f
        color = android.graphics.Color.BLACK
    }
    val titlePaint = android.graphics.Paint().apply {
        textSize = 20f
        color = android.graphics.Color.BLACK
        isFakeBoldText = true
    }
    
    var y = 50f
    
    canvas.drawText("Relatório: $routineName", 50f, y, titlePaint)
    y += 30f
    canvas.drawText("Período: $periodLabel", 50f, y, paint)
    y += 40f
    
    var successes = 0
    val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    evalDates.forEach { dateStr ->
        val count = if (dateStr == todayStr) {
            routineCounts[routineName] ?: 0
        } else {
            val entry = routineHistory.find { it.startsWith("$dateStr|$routineName|") }
            entry?.split("|")?.getOrNull(2)?.toIntOrNull() ?: 0
        }
        if (count > 0) successes++
    }
    
    canvas.drawText("Dias com sucesso: $successes / ${evalDates.size}", 50f, y, paint)
    y += 40f
    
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
