package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class CreateForDayType(val title: String) {
    TASK("Tarefa"),
    ROUTINE("Rotina"),
    NOTE("Anotação")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateForDayDialog(
    selectedDateMillis: Long,
    selectedDateStr: String,
    formattedDate: String,
    categories: List<String>,
    routines: List<String>,
    routineNegativeStatus: Map<String, Boolean> = emptyMap(),
    routineCountsForDay: Map<String, Int>,
    routineCommentsForDay: Map<String, String>,
    onDismiss: () -> Unit,
    onAddTask: (title: String, desc: String, timeInMillis: Long, hasTime: Boolean, tag: String, isHighPriority: Boolean) -> Unit,
    onRecordRoutine: (routine: String, count: Int) -> Unit,
    onAddNewRoutine: (routine: String, isNegative: Boolean, dailyGoal: Int) -> Unit,
    onSaveNote: (routine: String, note: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(CreateForDayType.TASK) }

    // Sort routines according to habit manager: habits to cultivate first, then vices to eliminate
    val orderedRoutines = remember(routines, routineNegativeStatus) {
        val habits = routines.filter { !(routineNegativeStatus[it] ?: false) }
        val vices = routines.filter { routineNegativeStatus[it] ?: false }
        habits + vices
    }

    // Task fields
    var taskTitle by remember { mutableStateOf("") }
    var taskDescription by remember { mutableStateOf("") }
    var taskCategory by remember { mutableStateOf(categories.firstOrNull() ?: "Geral") }
    var taskIsHighPriority by remember { mutableStateOf(false) }
    var taskHasTime by remember { mutableStateOf(false) }
    var taskHour by remember { mutableStateOf(12) }
    var taskMinute by remember { mutableStateOf(0) }
    var showTimePicker by remember { mutableStateOf(false) }

    // Routine fields
    var selectedRoutineForLog by remember(orderedRoutines) { mutableStateOf(orderedRoutines.firstOrNull() ?: "") }
    var routineCountInput by remember(selectedRoutineForLog) {
        mutableStateOf(routineCountsForDay[selectedRoutineForLog] ?: 1)
    }
    var isCreatingNewRoutine by remember { mutableStateOf(routines.isEmpty()) }
    var newRoutineName by remember { mutableStateOf("") }
    var newRoutineIsNegative by remember { mutableStateOf(false) }
    var newRoutineDailyGoal by remember { mutableStateOf(1) }

    // Note fields
    var selectedRoutineForNote by remember(orderedRoutines) { mutableStateOf(orderedRoutines.firstOrNull() ?: "") }
    var noteText by remember(selectedRoutineForNote) {
        mutableStateOf(routineCommentsForDay[selectedRoutineForNote] ?: "")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adicionar ao Dia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Selector Tabs
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    CreateForDayType.values().forEachIndexed { index, type ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = CreateForDayType.values().size),
                            onClick = { selectedType = type },
                            selected = selectedType == type
                        ) {
                            Text(type.title, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Dynamic Form Content
                AnimatedContent(targetState = selectedType, label = "FormTransition") { type ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (type) {
                            CreateForDayType.TASK -> {
                                OutlinedTextField(
                                    value = taskTitle,
                                    onValueChange = { taskTitle = it },
                                    label = { Text("Título da Tarefa") },
                                    placeholder = { Text("Ex: Reunião com a equipe") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = taskDescription,
                                    onValueChange = { taskDescription = it },
                                    label = { Text("Descrição (Opcional)") },
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                // Category Chips
                                Text(
                                    text = "Categoria",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val allCats = if (categories.isEmpty()) listOf("Geral") else categories
                                    allCats.forEach { cat ->
                                        FilterChip(
                                            selected = taskCategory == cat,
                                            onClick = { taskCategory = cat },
                                            label = { Text(cat) }
                                        )
                                    }
                                }

                                // Time selector
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = taskHasTime,
                                            onCheckedChange = { taskHasTime = it }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Definir Horário", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (taskHasTime) {
                                        OutlinedButton(
                                            onClick = { showTimePicker = true },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(String.format(Locale.US, "%02d:%02d", taskHour, taskMinute))
                                        }
                                    }
                                }

                                // High priority switch
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Prioridade Alta", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = taskIsHighPriority,
                                        onCheckedChange = { taskIsHighPriority = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.error)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        if (taskTitle.isNotBlank()) {
                                            val cal = Calendar.getInstance().apply {
                                                timeInMillis = selectedDateMillis
                                                if (taskHasTime) {
                                                    set(Calendar.HOUR_OF_DAY, taskHour)
                                                    set(Calendar.MINUTE, taskMinute)
                                                    set(Calendar.SECOND, 0)
                                                } else {
                                                    set(Calendar.HOUR_OF_DAY, 9)
                                                    set(Calendar.MINUTE, 0)
                                                    set(Calendar.SECOND, 0)
                                                }
                                            }
                                            onAddTask(
                                                taskTitle.trim(),
                                                taskDescription.trim(),
                                                cal.timeInMillis,
                                                taskHasTime,
                                                taskCategory,
                                                taskIsHighPriority
                                            )
                                            onDismiss()
                                        }
                                    },
                                    enabled = taskTitle.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Salvar Tarefa")
                                }
                            }

                            CreateForDayType.ROUTINE -> {
                                if (routines.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Modo:", style = MaterialTheme.typography.labelMedium)
                                        Row {
                                            FilterChip(
                                                selected = !isCreatingNewRoutine,
                                                onClick = { isCreatingNewRoutine = false },
                                                label = { Text("Registrar") }
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            FilterChip(
                                                selected = isCreatingNewRoutine,
                                                onClick = { isCreatingNewRoutine = true },
                                                label = { Text("Criar Nova") }
                                            )
                                        }
                                    }
                                }

                                if (!isCreatingNewRoutine && orderedRoutines.isNotEmpty()) {
                                    Text(
                                        text = "Selecione a Rotina",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        orderedRoutines.forEach { r ->
                                            val isNeg = routineNegativeStatus[r] ?: false
                                            FilterChip(
                                                selected = selectedRoutineForLog == r,
                                                onClick = {
                                                    selectedRoutineForLog = r
                                                    routineCountInput = routineCountsForDay[r] ?: 1
                                                },
                                                label = { 
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (isNeg) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .background(MaterialTheme.colorScheme.error, CircleShape)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                        }
                                                        Text(r)
                                                    }
                                                },
                                                colors = if (isNeg) {
                                                    FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                                        labelColor = MaterialTheme.colorScheme.error
                                                    )
                                                } else {
                                                    FilterChipDefaults.filterChipColors()
                                                },
                                                border = if (isNeg) {
                                                    FilterChipDefaults.filterChipBorder(
                                                        enabled = true,
                                                        selected = selectedRoutineForLog == r,
                                                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                                                        selectedBorderColor = MaterialTheme.colorScheme.error
                                                    )
                                                } else {
                                                    FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedRoutineForLog == r)
                                                }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Counter adjustment
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Vezes realizadas:",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                IconButton(
                                                    onClick = { if (routineCountInput > 0) routineCountInput-- },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(Icons.Default.Clear, contentDescription = "Diminuir")
                                                }
                                                Text(
                                                    text = routineCountInput.toString(),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                IconButton(
                                                    onClick = { routineCountInput++ },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = "Aumentar")
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Button(
                                        onClick = {
                                            if (selectedRoutineForLog.isNotBlank()) {
                                                onRecordRoutine(selectedRoutineForLog, routineCountInput)
                                                onDismiss()
                                            }
                                        },
                                        enabled = selectedRoutineForLog.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Registrar Rotina")
                                    }
                                } else {
                                    // Form for new routine
                                    OutlinedTextField(
                                        value = newRoutineName,
                                        onValueChange = { newRoutineName = it },
                                        label = { Text("Nome da Rotina / Hábito") },
                                        placeholder = { Text("Ex: Beber 2L de Água") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Tipo de Hábito", style = MaterialTheme.typography.bodyMedium)
                                        Row {
                                            FilterChip(
                                                selected = !newRoutineIsNegative,
                                                onClick = { newRoutineIsNegative = false },
                                                label = { Text("Cultivar") }
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            FilterChip(
                                                selected = newRoutineIsNegative,
                                                onClick = { newRoutineIsNegative = true },
                                                label = { Text("Evitar") }
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (newRoutineIsNegative) "Meta Máxima Diária" else "Meta Diária",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            IconButton(
                                                onClick = { if (newRoutineDailyGoal > 1) newRoutineDailyGoal-- },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Clear, contentDescription = "-")
                                            }
                                            Text(
                                                text = newRoutineDailyGoal.toString(),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(
                                                onClick = { newRoutineDailyGoal++ },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "+")
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Button(
                                        onClick = {
                                            if (newRoutineName.isNotBlank()) {
                                                onAddNewRoutine(newRoutineName.trim(), newRoutineIsNegative, newRoutineDailyGoal)
                                                // Also record for day
                                                onRecordRoutine(newRoutineName.trim(), 1)
                                                onDismiss()
                                            }
                                        },
                                        enabled = newRoutineName.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Criar e Registrar")
                                    }
                                }
                            }

                            CreateForDayType.NOTE -> {
                                if (orderedRoutines.isEmpty()) {
                                    Text(
                                        "Crie uma rotina primeiro para poder adicionar anotações vinculadas.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = "Vincular à Rotina",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        orderedRoutines.forEach { r ->
                                            val isNeg = routineNegativeStatus[r] ?: false
                                            FilterChip(
                                                selected = selectedRoutineForNote == r,
                                                onClick = {
                                                    selectedRoutineForNote = r
                                                    noteText = routineCommentsForDay[r] ?: ""
                                                },
                                                label = { 
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (isNeg) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .background(MaterialTheme.colorScheme.error, CircleShape)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                        }
                                                        Text(r)
                                                    }
                                                },
                                                colors = if (isNeg) {
                                                    FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                                        labelColor = MaterialTheme.colorScheme.error
                                                    )
                                                } else {
                                                    FilterChipDefaults.filterChipColors()
                                                },
                                                border = if (isNeg) {
                                                    FilterChipDefaults.filterChipBorder(
                                                        enabled = true,
                                                        selected = selectedRoutineForNote == r,
                                                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                                                        selectedBorderColor = MaterialTheme.colorScheme.error
                                                    )
                                                } else {
                                                    FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedRoutineForNote == r)
                                                }
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = noteText,
                                        onValueChange = { noteText = it },
                                        label = { Text("Anotação / Observação") },
                                        placeholder = { Text("Ex: Treino concluído com foco em pernas.") },
                                        minLines = 3,
                                        maxLines = 5,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Button(
                                        onClick = {
                                            if (selectedRoutineForNote.isNotBlank()) {
                                                onSaveNote(selectedRoutineForNote, noteText.trim())
                                                onDismiss()
                                            }
                                        },
                                        enabled = selectedRoutineForNote.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Salvar Anotação")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = taskHour,
            initialMinute = taskMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        taskHour = timePickerState.hour
                        taskMinute = timePickerState.minute
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            }
        )
    }
}
