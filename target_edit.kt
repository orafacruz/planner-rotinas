    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthlyView(allTasks: List<Task>, selectedDateMillis: Long, viewModel: PlannerViewModel, categories: List<String>) {
    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    val startOfMonth = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    val endOfMonth = cal.timeInMillis - 1

    val tasksForMonth = allTasks.filter { it.dateMillis in startOfMonth..endOfMonth }
    
    // Group tasks by formatted date string (e.g., "15 - S")
    val groupedTasks = tasksForMonth.groupBy { task ->
        val taskCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }
        val dayOfMonth = taskCal.get(Calendar.DAY_OF_MONTH)
        val dayOfWeekStr = when (taskCal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Seg"
            Calendar.TUESDAY -> "Ter"
            Calendar.WEDNESDAY -> "Qua"
            Calendar.THURSDAY -> "Qui"
            Calendar.FRIDAY -> "Sex"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
        val dateKey = taskCal.apply { 
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        Pair(dateKey, "$dayOfMonth - $dayOfWeekStr")
    }.toSortedMap(compareBy { it.first })

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
         Text(
            text = SimpleDateFormat("MMMM yyyy", Locale("pt", "BR")).format(Date(selectedDateMillis)).uppercase(Locale("pt", "BR")),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
         if (tasksForMonth.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sem tarefas agendadas para este mês.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groupedTasks.forEach { (pairKey, tasksList) ->
                    stickyHeader {
                        Text(
                            text = pairKey.second,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .padding(vertical = 4.dp, horizontal = 8.dp)
                        )
                    }
                    items(tasksList.sortedBy { it.dateMillis }, key = { it.id }) { task ->
                        TaskCard(task, viewModel, modifier = Modifier.animateItem(), categories = categories)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    task: Task, 
    viewModel: PlannerViewModel, 
    modifier: Modifier = Modifier,
    categories: List<String> = emptyList()
) {
    val context = LocalContext.current
    val isNotificationsEnabled by viewModel.isNotificationsEnabled.collectAsStateWithLifecycle()
    val reminderTimeframeMinutes by viewModel.reminderTimeframeMinutes.collectAsStateWithLifecycle()
    
    val cardColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer, label = "cardColor")
    val borderColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.tertiary, label = "borderColor")
    val textColor by animateColorAsState(if (task.isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer, label = "textColor")
