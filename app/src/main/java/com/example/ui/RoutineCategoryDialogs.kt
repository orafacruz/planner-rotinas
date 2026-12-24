package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RoutineCategory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageRoutineCategoriesDialog(
    categories: List<RoutineCategory>,
    routineCountsByCategory: Map<String, Int>,
    isDark: Boolean,
    initialEditingCategory: RoutineCategory? = null,
    onAddCategory: (name: String, colorKey: String, iconKey: String) -> Unit,
    onUpdateCategory: (RoutineCategory) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onReorderCategories: (List<RoutineCategory>) -> Unit,
    onDismiss: () -> Unit
) {
    var editingCategory by remember(initialEditingCategory) { mutableStateOf(initialEditingCategory) }
    var nameText by remember(initialEditingCategory) { mutableStateOf(initialEditingCategory?.name ?: "") }
    var selectedColorKey by remember(initialEditingCategory) {
        mutableStateOf(initialEditingCategory?.colorKey ?: RoutineCategoryStyle.colorKeys.first())
    }
    var selectedIconKey by remember(initialEditingCategory) {
        mutableStateOf(initialEditingCategory?.iconKey ?: RoutineCategoryStyle.iconOptions.first().first)
    }

    fun resetForm() {
        editingCategory = null
        nameText = ""
        selectedColorKey = RoutineCategoryStyle.colorKeys[categories.size % RoutineCategoryStyle.colorKeys.size]
        selectedIconKey = "star"
    }

    val previewStyle = RoutineCategoryStyle.colorsFor(selectedColorKey, isDark)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingCategory != null) "Editar categoria" else "Categorias de rotinas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Form card (Create or Edit)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = previewStyle.container.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, previewStyle.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(previewStyle.chipContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = RoutineCategoryStyle.iconFor(selectedIconKey),
                                    contentDescription = null,
                                    tint = previewStyle.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = if (editingCategory != null) "Editando \"${editingCategory!!.name}\"" else "Nova categoria",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = previewStyle.content
                            )
                        }

                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            label = { Text("Nome da categoria") },
                            placeholder = { Text("Ex: Estudos, Finanças, Lazer...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_name_input")
                        )

                        Text(
                            text = "Cor",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RoutineCategoryStyle.colorKeys.forEach { key ->
                                val style = RoutineCategoryStyle.colorsFor(key, isDark)
                                val isSelected = selectedColorKey == key
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(style.accent)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else style.accent.copy(alpha = 0.3f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColorKey = key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Cor ${style.label} selecionada",
                                            tint = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Ícone",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RoutineCategoryStyle.iconOptions.forEach { (iconKey, iconLabel) ->
                                val isSelected = selectedIconKey == iconKey
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedIconKey = iconKey },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = RoutineCategoryStyle.iconFor(iconKey),
                                            contentDescription = iconLabel,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = iconLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = previewStyle.chipContainer,
                                        selectedLabelColor = previewStyle.chipContent,
                                        selectedLeadingIconColor = previewStyle.accent
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingCategory != null) {
                                OutlinedButton(
                                    onClick = { resetForm() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancelar")
                                }
                            }
                            Button(
                                onClick = {
                                    val trimmed = nameText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val current = editingCategory
                                        if (current != null) {
                                            onUpdateCategory(
                                                current.copy(
                                                    name = trimmed,
                                                    colorKey = selectedColorKey,
                                                    iconKey = selectedIconKey
                                                )
                                            )
                                        } else {
                                            onAddCategory(trimmed, selectedColorKey, selectedIconKey)
                                        }
                                        resetForm()
                                    }
                                },
                                enabled = nameText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = previewStyle.accent,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_category_button")
                            ) {
                                Text(if (editingCategory != null) "Salvar" else "Adicionar")
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Categorias existentes (${categories.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                categories.forEachIndexed { index, category ->
                    val style = RoutineCategoryStyle.colorsFor(category.colorKey, isDark)
                    val count = routineCountsByCategory[category.id] ?: 0
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.chipContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = RoutineCategoryStyle.iconFor(category.iconKey),
                                    contentDescription = null,
                                    tint = style.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (count == 1) "1 rotina" else "$count rotinas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        val mutable = categories.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index - 1, item)
                                        onReorderCategories(mutable)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Mover ${category.name} para cima",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (index < categories.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val mutable = categories.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index + 1, item)
                                        onReorderCategories(mutable)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Mover ${category.name} para baixo",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingCategory = category
                                    nameText = category.name
                                    selectedColorKey = category.colorKey
                                    selectedIconKey = category.iconKey
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar ${category.name}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (editingCategory?.id == category.id) {
                                        resetForm()
                                    }
                                    onDeleteCategory(category.id)
                                },
                                enabled = categories.size > 1
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Excluir ${category.name}",
                                    tint = if (categories.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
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

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AddEditRoutineDialog(
    categories: List<RoutineCategory>,
    isDark: Boolean,
    initialRoutineName: String? = null,
    initialCategoryId: String? = null,
    initialIsNegative: Boolean = false,
    initialDailyGoal: Int = 1,
    initialWeeklyGoal: Int = 7,
    onConfirm: (name: String, isNegative: Boolean, dailyGoal: Int, weeklyGoal: Int, categoryId: String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isEditing = initialRoutineName != null
    val fallbackCatId = categories.firstOrNull()?.id ?: RoutineCategory.ID_HEALTH

    var name by remember(initialRoutineName) { mutableStateOf(initialRoutineName ?: "") }
    var selectedCategoryId by remember(initialCategoryId, categories) {
        mutableStateOf(
            if (initialCategoryId != null && categories.any { it.id == initialCategoryId }) {
                initialCategoryId
            } else {
                fallbackCatId
            }
        )
    }
    var isNegative by remember(initialIsNegative) { mutableStateOf(initialIsNegative) }
    var dailyGoal by remember(initialDailyGoal) { mutableIntStateOf(initialDailyGoal) }
    var weeklyGoal by remember(initialWeeklyGoal) { mutableIntStateOf(initialWeeklyGoal.coerceIn(1, 7)) }

    val avoidanceColors = RoutineCategoryStyle.avoidanceColors(isDark)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Editar rotina" else "Nova rotina",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da rotina") },
                    placeholder = { Text(if (isNegative) "Ex: Refrigerante, Redes sociais..." else "Ex: Beber água, Ler 20min...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_name_input")
                )

                // Category selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Categoria",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        categories.forEach { category ->
                            val style = RoutineCategoryStyle.colorsFor(category.colorKey, isDark)
                            val selected = selectedCategoryId == category.id
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategoryId = category.id },
                                leadingIcon = {
                                    Icon(
                                        imageVector = RoutineCategoryStyle.iconFor(category.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(category.name, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = style.chipContainer,
                                    selectedLabelColor = style.chipContent,
                                    selectedLeadingIconColor = style.accent
                                )
                            )
                        }
                    }
                }

                // Type segmented button: Hábito vs Evitar
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tipo de rotina",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !isNegative,
                            onClick = {
                                isNegative = false
                                if (dailyGoal < 1) dailyGoal = 1
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("type_habit_button")
                        ) {
                            Text("Hábito", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = isNegative,
                            onClick = { isNegative = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = RoutineCategoryStyle.avoidanceBadgeContainer(isDark),
                                activeContentColor = avoidanceColors.third
                            ),
                            modifier = Modifier.testTag("type_avoid_button")
                        ) {
                            Text("Evitar (Limite)", maxLines = 1)
                        }
                    }
                    Text(
                        text = if (isNegative) {
                            "A rotina fica dentro da categoria com alerta suave e limite diário."
                        } else {
                            "A meta conta como cumprida ao atingir o número de vezes no dia."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Daily goal / limit stepper
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNegative) "Limite diário" else "Meta diária",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isNegative) "Máximo permitido por dia" else "Vezes por dia",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val minGoal = if (isNegative) 0 else 1
                                    if (dailyGoal > minGoal) dailyGoal--
                                }
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Diminuir meta diária")
                            }
                            Text(
                                text = "$dailyGoal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { dailyGoal++ }) {
                                Icon(Icons.Default.Add, contentDescription = "Aumentar meta diária")
                            }
                        }
                    }
                }

                // Weekly goal stepper
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Meta semanal",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Dias por semana",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (weeklyGoal > 1) weeklyGoal-- }) {
                                Icon(Icons.Default.Remove, contentDescription = "Diminuir meta semanal")
                            }
                            Text(
                                text = "${weeklyGoal}d",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { if (weeklyGoal < 7) weeklyGoal++ }) {
                                Icon(Icons.Default.Add, contentDescription = "Aumentar meta semanal")
                            }
                        }
                    }
                }

                if (isEditing && onDelete != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Excluir rotina")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        val effectiveGoal = if (isNegative) dailyGoal.coerceAtLeast(0) else dailyGoal.coerceAtLeast(1)
                        onConfirm(trimmed, isNegative, effectiveGoal, weeklyGoal.coerceIn(1, 7), selectedCategoryId)
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_routine_button")
            ) {
                Text(if (isEditing) "Salvar" else "Criar rotina")
            }
        }
    )
}
