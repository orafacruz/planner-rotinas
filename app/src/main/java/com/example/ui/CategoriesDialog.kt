package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CategoriesDialog(
    categories: List<String>,
    onAddCategory: (String) -> Unit,
    onRemoveCategory: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    // Espelho mutável para capturar as mudanças de drag-and-drop em tempo real
    val currentCategories = remember(categories) {
        androidx.compose.runtime.mutableStateListOf(*categories.toTypedArray())
    }
    
    var newCategory by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(currentCategories.toList()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(bottom = 8.dp, end = 8.dp)
            ) {
                Text("Concluir e Salvar", fontWeight = FontWeight.Bold)
            }
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Categorias",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Pesquisar categorias...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Pesquisar")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Form Adicionar Categoria
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategory,
                            onValueChange = { newCategory = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Nova categoria...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newCategory.isNotBlank()) {
                                    onAddCategory(newCategory.trim())
                                    newCategory = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar")
                        }
                    }

                    // Lista de Categorias com Drag & Drop Reordering
                    val filteredCategories = if (searchQuery.isBlank()) {
                        currentCategories.toList()
                    } else {
                        currentCategories.filter { it.contains(searchQuery, ignoreCase = true) }
                    }

                    ReorderableCategoryList(
                        items = currentCategories,
                        filteredCategories = filteredCategories, // List to display
                        onMove = { fromIndex, toIndex ->
                            val item = currentCategories.removeAt(fromIndex)
                            currentCategories.add(toIndex, item)
                        },
                        onRemoveCategory = onRemoveCategory,
                        isSearchActive = searchQuery.isNotBlank()
                    )
                }
            }
        }
    )
}

@Composable
fun ReorderableCategoryList(
    items: androidx.compose.runtime.snapshots.SnapshotStateList<String>,
    filteredCategories: List<String>,
    onMove: (Int, Int) -> Unit,
    onRemoveCategory: (String) -> Unit,
    isSearchActive: Boolean
) {
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (filteredCategories.isEmpty()) {
            Text(
                text = if (isSearchActive) "Nenhuma categoria encontrada" else "Nenhuma categoria cadastrada",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            filteredCategories.forEachIndexed { filteredIndex, cat ->
                val originalIndex = items.indexOf(cat)
                if (originalIndex == -1) return@forEachIndexed
                val isDragging = originalIndex == draggingIndex

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDragging)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(
                        if (isDragging) 2.dp else 1.dp,
                        if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDragging) 6.dp else 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            alpha = if (isDragging) 0.9f else 1.0f
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        // Ícone Arrastar (Drag Handle com Gesture Detector Instantâneo e Fluido)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isDragging)
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    else if (isSearchActive)
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .pointerInput(items, isSearchActive) {
                                    if (isSearchActive) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingIndex = originalIndex
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val itemHeightPx = 56.dp.toPx()
                                            val offsetStep = Math.round(dragOffsetY / itemHeightPx)

                                            if (offsetStep != 0 && draggingIndex != -1) {
                                                val targetIndex = (draggingIndex + offsetStep).coerceIn(0, items.size - 1)
                                                if (targetIndex != draggingIndex) {
                                                    onMove(draggingIndex, targetIndex)
                                                    draggingIndex = targetIndex
                                                    dragOffsetY -= (offsetStep * itemHeightPx)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = -1
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Arrastar para reordenar",
                                tint = if (isDragging) MaterialTheme.colorScheme.primary 
                                       else if (isSearchActive) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                       else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Posição Numérica (#1, #2...)
                        Surface(
                            shape = CircleShape,
                            color = if (isSearchActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${originalIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Nome da Categoria
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        // Botão Deletar (Não permite deletar 'Geral')
                        if (cat != "Geral") {
                            IconButton(
                                onClick = { onRemoveCategory(cat) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Excluir Categoria",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CategoriesDialogPreview() {
    MaterialTheme {
        CategoriesDialog(
            categories = listOf("Geral", "Trabalho", "Pessoal", "Estudos"),
            onAddCategory = {},
            onRemoveCategory = {},
            onDismiss = {},
            onSave = {}
        )
    }
}
