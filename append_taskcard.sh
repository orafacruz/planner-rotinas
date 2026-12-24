#!/bin/bash
cat << 'INNER_EOF' >> app/src/main/java/com/example/ui/PlannerScreen.kt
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
                    category = category,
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
                    if (task.category.isNotBlank()) {
                        Text(task.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (task.hasTime) {
                        val sdf = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
                        Text(sdf.format(java.util.Date(task.dateMillis)), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                    }
                }
            }
            IconButton(onClick = { viewModel.deleteTask(task) }) {
                Icon(imageVector = androidx.compose.material.icons.filled.Delete, contentDescription = "Deletar", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
INNER_EOF
