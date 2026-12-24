@Composable
fun MonthlyView(
    allTasks: List<Task>, 
    selectedDateMillis: Long, 
    viewModel: PlannerViewModel, 
    categories: List<String>,
    routineHistory: Set<String>,
    routineComments: Map<String, String>
) {
    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday, 1 = Monday...
    
    val currentMonthSdf = remember { java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()) }
    val monthPrefix = currentMonthSdf.format(cal.time)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale("pt", "BR")).format(java.util.Date(selectedDateMillis)).uppercase(java.util.Locale("pt", "BR")),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Grid
        val totalCells = daysInMonth + firstDayOfWeek
        val rows = Math.ceil(totalCells / 7.0).toInt()
        
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0..6) {
                    val cellIndex = row * 7 + col
                    val dayNum = cellIndex - firstDayOfWeek + 1
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (dayNum in 1..daysInMonth) {
                            val dateStr = String.format("%s-%02d", monthPrefix, dayNum)
                            
                            // Check for indicators
                            val hasTasks = allTasks.any { task ->
                                val tCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
                                tCal.get(Calendar.DAY_OF_MONTH) == dayNum && tCal.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && tCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
                            }
                            val hasRoutine = routineHistory.any { it.startsWith(dateStr) }
                            val hasComments = routineComments.keys.any { it.startsWith(dateStr) }
                            
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.3f), RoundedCornerShape(8.dp)).padding(4.dp)) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (hasTasks) {
                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))
                                    }
                                    if (hasRoutine) {
                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.tertiary, androidx.compose.foundation.shape.CircleShape))
                                    }
                                    if (hasComments) {
                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.secondary, androidx.compose.foundation.shape.CircleShape))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tarefas", style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, androidx.compose.foundation.shape.CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rotinas", style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.secondary, androidx.compose.foundation.shape.CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Anotações", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
