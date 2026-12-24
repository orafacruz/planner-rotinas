package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.util.Calendar

import com.example.data.Task

enum class ScheduleMode { TODAY, TOMORROW, THIS_WEEK, THIS_MONTH }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskDialog(
    categories: List<String>,
    initialTask: Task? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String, Boolean, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var description by remember { mutableStateOf(initialTask?.description ?: "") }
    var isHighPriority by remember { mutableStateOf(initialTask?.isHighPriority ?: false) }
    
    val initialCal = remember {
        Calendar.getInstance().apply {
            if (initialTask != null) timeInMillis = initialTask.dateMillis
        }
    }
    
    val todayCal = remember { Calendar.getInstance() }
    val tomorrowCal = remember { Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) } }

    val startOfThisWeek = remember(todayCal) {
        val todayDayOfWeek = todayCal.get(Calendar.DAY_OF_WEEK)
        val daysToMonday = if (todayDayOfWeek == Calendar.SUNDAY) 6 else todayDayOfWeek - Calendar.MONDAY
        (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -daysToMonday)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val endOfThisWeek = remember(startOfThisWeek) {
        startOfThisWeek + (7 * 24 * 60 * 60 * 1000L) - 1
    }

    var scheduleMode by remember {
        mutableStateOf(
            if (initialTask == null) ScheduleMode.TODAY
            else {
                if (initialCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) && initialCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)) {
                    ScheduleMode.TODAY
                } else if (initialCal.get(Calendar.YEAR) == tomorrowCal.get(Calendar.YEAR) && initialCal.get(Calendar.DAY_OF_YEAR) == tomorrowCal.get(Calendar.DAY_OF_YEAR)) {
                    ScheduleMode.TOMORROW
                } else if (initialCal.timeInMillis in startOfThisWeek..endOfThisWeek) {
                    ScheduleMode.THIS_WEEK
                } else if (initialCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) && initialCal.get(Calendar.MONTH) == todayCal.get(Calendar.MONTH)) {
                    ScheduleMode.THIS_MONTH
                } else {
                    ScheduleMode.THIS_MONTH // fallback
                }
            }
        )
    }

    var selectedDayOfWeek by remember { 
        mutableStateOf(if (scheduleMode == ScheduleMode.THIS_WEEK) initialCal.get(Calendar.DAY_OF_WEEK) else todayCal.get(Calendar.DAY_OF_WEEK)) 
    }
    var selectedDayOfMonth by remember { 
        mutableStateOf(if (scheduleMode == ScheduleMode.THIS_MONTH) initialCal.get(Calendar.DAY_OF_MONTH) else todayCal.get(Calendar.DAY_OF_MONTH)) 
    }

    var hourOfDay by remember { 
        mutableStateOf(
            if (initialTask != null) {
                initialCal.get(Calendar.HOUR_OF_DAY)
            } else {
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1
            }
        ) 
    }
    var minute by remember {
        mutableStateOf(
            if (initialTask != null) {
                initialCal.get(Calendar.MINUTE)
            } else {
                0
            }
        )
    }
    var recurrence by remember { mutableStateOf(initialTask?.recurrence ?: "NONE") }
    var hasTime by remember { mutableStateOf(initialTask?.hasTime ?: true) }
    var selectedTag by remember { mutableStateOf(initialTask?.tag ?: (categories.firstOrNull() ?: "Geral")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask != null) "Editar Tarefa" else "Nova Tarefa") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição (Opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                Text("Data", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    InputChip(
                        selected = scheduleMode == ScheduleMode.TODAY,
                        onClick = { scheduleMode = ScheduleMode.TODAY },
                        label = { Text("Hoje") }
                    )
                    InputChip(
                        selected = scheduleMode == ScheduleMode.TOMORROW,
                        onClick = { scheduleMode = ScheduleMode.TOMORROW },
                        label = { Text("Amanhã") }
                    )
                    InputChip(
                        selected = scheduleMode == ScheduleMode.THIS_WEEK,
                        onClick = { scheduleMode = ScheduleMode.THIS_WEEK },
                        label = { Text("Nesta Semana") }
                    )
                    InputChip(
                        selected = scheduleMode == ScheduleMode.THIS_MONTH,
                        onClick = { scheduleMode = ScheduleMode.THIS_MONTH },
                        label = { Text("Neste Mês") }
                    )
                }

                if (scheduleMode == ScheduleMode.THIS_WEEK) {
                    DayOfWeekSelector(
                        selectedDay = selectedDayOfWeek,
                        onDaySelected = { selectedDayOfWeek = it }
                    )
                } else if (scheduleMode == ScheduleMode.THIS_MONTH) {
                    DayOfMonthSelector(
                        selectedDay = selectedDayOfMonth,
                        onDaySelected = { selectedDayOfMonth = it }
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("Categoria", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    categories.forEach { tag ->
                        InputChip(selected = selectedTag == tag, onClick = { selectedTag = tag }, label = { Text(tag) })
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasTime, onCheckedChange = { hasTime = it })
                    Text("Definir horário específico", style = MaterialTheme.typography.bodyMedium)
                }
                if (hasTime) {
                    var expandedHour by remember { mutableStateOf(false) }
                    var expandedMinute by remember { mutableStateOf(false) }
                    
                    Text("Horário", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Hour Picker
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { expandedHour = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(String.format(java.util.Locale.US, "%02d h", hourOfDay))
                            }
                            DropdownMenu(
                                expanded = expandedHour,
                                onDismissRequest = { expandedHour = false },
                                modifier = Modifier.heightIn(max = 300.dp)
                            ) {
                                (0..23).forEach { h ->
                                    DropdownMenuItem(
                                        text = { Text(String.format(java.util.Locale.US, "%02d", h)) },
                                        onClick = {
                                            hourOfDay = h
                                            expandedHour = false
                                        }
                                    )
                                }
                            }
                        }
                        
                        // Minute Picker
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { expandedMinute = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(String.format(java.util.Locale.US, "%02d min", minute))
                            }
                            DropdownMenu(
                                expanded = expandedMinute,
                                onDismissRequest = { expandedMinute = false }
                            ) {
                                listOf(0, 30).forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(String.format(java.util.Locale.US, "%02d", m)) },
                                        onClick = {
                                            minute = m
                                            expandedMinute = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isHighPriority, onCheckedChange = { isHighPriority = it })
                    Text("Alta Prioridade (Peso 2x nos Insights)", style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Repetição", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    InputChip(selected = recurrence == "NONE", onClick = { recurrence = "NONE" }, label = { Text("Não") })
                    InputChip(selected = recurrence == "DAILY", onClick = { recurrence = "DAILY" }, label = { Text("Diária") })
                    InputChip(selected = recurrence == "WEEKLY", onClick = { recurrence = "WEEKLY" }, label = { Text("Semanal") })
                    InputChip(selected = recurrence == "MONTHLY", onClick = { recurrence = "MONTHLY" }, label = { Text("Mensal") })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = Calendar.getInstance()
                    when (scheduleMode) {
                        ScheduleMode.TODAY -> {} // already today
                        ScheduleMode.TOMORROW -> cal.add(Calendar.DAY_OF_YEAR, 1)
                        ScheduleMode.THIS_WEEK -> {
                            fun getMondayIndex(day: Int): Int = if (day == Calendar.SUNDAY) 7 else day - Calendar.MONDAY + 1
                            val currentDayIndex = getMondayIndex(cal.get(Calendar.DAY_OF_WEEK))
                            val selectedDayIndex = getMondayIndex(selectedDayOfWeek)
                            cal.add(Calendar.DAY_OF_YEAR, selectedDayIndex - currentDayIndex)
                        }
                        ScheduleMode.THIS_MONTH -> {
                            cal.set(Calendar.DAY_OF_MONTH, selectedDayOfMonth)
                        }
                    }
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    cal.set(Calendar.MINUTE, minute)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    
                    if (title.isNotBlank()) {
                        onConfirm(title, description, cal.timeInMillis, recurrence, hasTime, selectedTag, isHighPriority)
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun DayOfWeekSelector(
    selectedDay: Int,
    onDaySelected: (Int) -> Unit
) {
    val calNow = Calendar.getInstance()
    val currentDayOfWeek = calNow.get(Calendar.DAY_OF_WEEK)
    
    fun getMondayBasedIndex(day: Int): Int = if (day == Calendar.SUNDAY) 7 else day - Calendar.MONDAY + 1
    val todayIndex = getMondayBasedIndex(currentDayOfWeek)

    val daysOfWeek = listOf(
        Calendar.MONDAY to "S",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "Q",
        Calendar.THURSDAY to "Q",
        Calendar.FRIDAY to "S",
        Calendar.SATURDAY to "S",
        Calendar.SUNDAY to "D"
    )
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        daysOfWeek.forEach { (dayValue, label) ->
            val dayIndex = getMondayBasedIndex(dayValue)
            val isPast = dayIndex < todayIndex
            val isSelected = selectedDay == dayValue
            val isToday = dayIndex == todayIndex
            
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isPast -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .clickable(enabled = !isPast) { onDaySelected(dayValue) }
                    .then(
                        if (isToday && !isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                        else Modifier
                    )
            ) {
                Text(
                    text = label,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun DayOfMonthSelector(
    selectedDay: Int,
    onDaySelected: (Int) -> Unit
) {
    val cal = Calendar.getInstance()
    val currentDay = cal.get(Calendar.DAY_OF_MONTH)
    val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    
    // Calculate the day of the week for the 1st of the month
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // 1 (Sun) to 7 (Sat)
    
    // Day initials starting from Monday: S, T, Q, Q, S, S, D
    val dayInitials = listOf("S", "T", "Q", "Q", "S", "S", "D")
    
    fun getMondayBasedIndex(day: Int): Int = if (day == Calendar.SUNDAY) 7 else day - Calendar.MONDAY + 1
    val leadingEmptySlots = getMondayBasedIndex(firstDayOfWeek) - 1
    val slots = mutableListOf<Int?>()
    repeat(leadingEmptySlots) { slots.add(null) }
    
    // Day slots
    for (day in 1..maxDays) {
        slots.add(day)
    }
    
    val chunks = slots.chunked(7)
    
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        // Headers
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth()
        ) {
            dayInitials.forEach { initial ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = initial, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        chunks.forEach { rowDays ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowDays.forEach { day ->
                    if (day == null) {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val isPast = day < currentDay
                        val isSelected = selectedDay == day
                        val isToday = day == currentDay
                        
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isPast -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .clickable(enabled = !isPast) { onDaySelected(day) }
                                .then(
                                    if (isToday && !isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    else Modifier
                                )
                        ) {
                            Text(
                                text = day.toString(),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                
                // Add empty boxes for the last row if it has less than 7 items to keep alignment
                val emptySlots = 7 - rowDays.size
                repeat(emptySlots) {
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}
