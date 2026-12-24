package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RoutineCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesConfigDialog(
    routines: List<String>,
    routineGoals: Map<String, Int>,
    routineWeeklyGoals: Map<String, Int> = emptyMap(),
    routineNegativeStatus: Map<String, Boolean>,
    routineCategories: List<RoutineCategory> = RoutineCategory.defaultCategories(),
    routineCategoryMap: Map<String, String> = emptyMap(),
    isDark: Boolean = false,
    onOpenMatrix: () -> Unit = {},
    onOpenManageCategories: () -> Unit = {},
    onOpenAddRoutine: () -> Unit = {},
    onAdd: (String, Boolean) -> Unit = { _, _ -> },
    onRemove: (String) -> Unit,
    onRename: (String, String) -> Unit = { _, _ -> },
    onSetGoal: (String, Int) -> Unit,
    onSetWeeklyGoal: (String, Int) -> Unit = { _, _ -> },
    onSetNegative: (String, Boolean) -> Unit,
    onSetCategory: (String, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var editingRoutine by remember { mutableStateOf<String?>(null) }
    var editNameText by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val routinesSorted = remember(routines) {
        routines.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    val filteredRoutines = remember(routinesSorted, searchQuery) {
        if (searchQuery.isBlank()) {
            routinesSorted
        } else {
            routinesSorted.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    val defaultCatId = routineCategories.firstOrNull()?.id ?: RoutineCategory.ID_HEALTH

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar Rotinas", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenAddRoutine()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nova rotina")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenManageCategories()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Categorias", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenMatrix()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dias", maxLines = 1)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Pesquisar rotinas...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Pesquisar") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Limpar pesquisa")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filteredRoutines.isEmpty() && searchQuery.isNotBlank()) {
                    Text(
                        text = "Nenhuma rotina encontrada com \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                filteredRoutines.forEach { routine ->
                    val currentCatId = routineCategoryMap[routine] ?: defaultCatId
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (editingRoutine == routine) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = editNameText,
                                        onValueChange = { editNameText = it },
                                        label = { Text("Nome da rotina") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val trimmed = editNameText.trim()
                                            if (trimmed.isNotBlank() && trimmed != routine) {
                                                onRename(routine, trimmed)
                                            }
                                            editingRoutine = null
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Salvar novo nome",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { editingRoutine = null }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cancelar edição"
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        routine,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            editingRoutine = routine
                                            editNameText = routine
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Editar nome",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onRemove(routine) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Remover",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }

                            // Category selector row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                routineCategories.forEach { cat ->
                                    val style = RoutineCategoryStyle.colorsFor(cat.colorKey, isDark)
                                    val selected = cat.id == currentCatId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetCategory(routine, cat.id) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = RoutineCategoryStyle.iconFor(cat.iconKey),
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = style.chipContainer,
                                            selectedLabelColor = style.chipContent,
                                            selectedLeadingIconColor = style.accent
                                        )
                                    )
                                }
                            }

                            val goal = routineGoals[routine] ?: 1
                            val weeklyGoal = routineWeeklyGoals[routine] ?: 7
                            val isNeg = routineNegativeStatus[routine] ?: false

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (isNeg) "Limite diário:" else "Meta diária:",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        val minGoal = if (isNeg) 0 else 1
                                        if (goal > minGoal) onSetGoal(routine, goal - 1)
                                    }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Diminuir meta diária")
                                    }
                                    Text("$goal", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onSetGoal(routine, goal + 1) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Aumentar meta diária")
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Meta semanal:", style = MaterialTheme.typography.bodySmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { if (weeklyGoal > 1) onSetWeeklyGoal(routine, weeklyGoal - 1) }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Diminuir meta semanal")
                                    }
                                    Text("${weeklyGoal}d", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { if (weeklyGoal < 7) onSetWeeklyGoal(routine, weeklyGoal + 1) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Aumentar meta semanal")
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = isNeg, onCheckedChange = { onSetNegative(routine, it) })
                                Text("Evitar (limite dentro da categoria)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesEligibilityMatrixDialog(
    routines: List<String>,
    routineEligibleDays: Map<String, Set<Int>>,
    routineNegativeStatus: Map<String, Boolean>,
    onSave: (Map<String, Set<Int>>) -> Unit,
    onDismiss: () -> Unit
) {
    val allDays = remember { setOf(1, 2, 3, 4, 5, 6, 7) }
    val weekdays = remember { setOf(2, 3, 4, 5, 6) }
    val weekends = remember { setOf(1, 7) }

    var searchQuery by remember { mutableStateOf("") }

    var matrixState by remember(routineEligibleDays, routines) {
        mutableStateOf(
            routines.associateWith { routine ->
                routineEligibleDays[routine] ?: allDays
            }
        )
    }

    val filteredRoutines = remember(routines, searchQuery) {
        if (searchQuery.isBlank()) routines
        else routines.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

    val daysHeaderShort = remember {
        listOf(
            2 to "S",
            3 to "T",
            4 to "Q",
            5 to "Q",
            6 to "S",
            7 to "S",
            1 to "D"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Grade de Elegibilidade",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${filteredRoutines.size} rotinas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "Ajuste e customize a presença em cada dia da semana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar...", style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall
                    )

                    AssistChip(
                        onClick = { matrixState = routines.associateWith { allDays } },
                        label = { Text("Todos", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = { matrixState = routines.associateWith { weekdays } },
                        label = { Text("Úteis", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = { matrixState = routines.associateWith { weekends } },
                        label = { Text("Fim", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (routines.isEmpty()) {
                    Text(
                        text = "Nenhuma rotina cadastrada.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Alternar todos para o dia:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                daysHeaderShort.forEach { (dayInt, dayShort) ->
                                    val isAllActiveOnDay = filteredRoutines.all { dayInt in (matrixState[it] ?: allDays) }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isAllActiveOnDay) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(
                                                1.dp,
                                                if (isAllActiveOnDay) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                CircleShape
                                            )
                                            .clickable {
                                                val newState = matrixState.toMutableMap()
                                                val shouldEnableAll = !isAllActiveOnDay
                                                filteredRoutines.forEach { r ->
                                                    val curr = newState[r] ?: allDays
                                                    newState[r] = if (shouldEnableAll) curr + dayInt else curr - dayInt
                                                }
                                                matrixState = newState
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayShort,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAllActiveOnDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredRoutines, key = { it }) { routine ->
                            val currentDays = matrixState[routine] ?: allDays
                            val isNegative = routineNegativeStatus[routine] ?: false
                            var showRowPresets by remember { mutableStateOf(false) }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isNegative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = routine,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { showRowPresets = !showRowPresets }
                                        )
                                        if (showRowPresets) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "Todos",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                                        .clickable {
                                                            matrixState = matrixState + (routine to allDays)
                                                            showRowPresets = false
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                                Text(
                                                    text = "Úteis",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                                        .clickable {
                                                            matrixState = matrixState + (routine to weekdays)
                                                            showRowPresets = false
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                                Text(
                                                    text = "Fim",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                                                        .clickable {
                                                            matrixState = matrixState + (routine to weekends)
                                                            showRowPresets = false
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        daysHeaderShort.forEach { (dayInt, dayShort) ->
                                            val isSelected = dayInt in currentDays
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) {
                                                            if (isNegative) MaterialTheme.colorScheme.errorContainer
                                                            else MaterialTheme.colorScheme.primaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                                        }
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (isSelected) {
                                                            if (isNegative) MaterialTheme.colorScheme.error
                                                            else MaterialTheme.colorScheme.primary
                                                        } else Color.Transparent,
                                                        CircleShape
                                                    )
                                                    .clickable {
                                                        val updated = if (isSelected) currentDays - dayInt else currentDays + dayInt
                                                        matrixState = matrixState + (routine to updated)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = dayShort,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) {
                                                        if (isNegative) MaterialTheme.colorScheme.onErrorContainer
                                                        else MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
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
        },
        confirmButton = {
            Button(onClick = {
                onSave(matrixState)
                onDismiss()
            }) {
                Text("Salvar Elegibilidade")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
