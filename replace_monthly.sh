#!/bin/bash
awk '
BEGIN { in_monthly = 0 }
/^@OptIn\(ExperimentalFoundationApi::class\)/ {
    if (getline next_line > 0) {
        if (next_line ~ /^@Composable/ && (getline nn_line > 0) && nn_line ~ /^fun MonthlyView/) {
            in_monthly = 1
            print "@Composable"
            print "fun MonthlyView("
            print "    allTasks: List<Task>, "
            print "    selectedDateMillis: Long, "
            print "    viewModel: PlannerViewModel, "
            print "    categories: List<String>,"
            print "    routineHistory: Set<String>,"
            print "    routineComments: Map<String, String>"
            print ") {"
            print "    val sdf = remember { java.text.SimpleDateFormat(\"yyyy-MM-dd\", java.util.Locale.getDefault()) }"
            print "    val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }"
            print "    cal.set(Calendar.DAY_OF_MONTH, 1)"
            print "    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)"
            print "    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1"
            print "    "
            print "    val currentMonthSdf = remember { java.text.SimpleDateFormat(\"yyyy-MM\", java.util.Locale.getDefault()) }"
            print "    val monthPrefix = currentMonthSdf.format(cal.time)"
            print ""
            print "    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {"
            print "        Text("
            print "            text = java.text.SimpleDateFormat(\"MMMM yyyy\", java.util.Locale(\"pt\", \"BR\")).format(java.util.Date(selectedDateMillis)).uppercase(java.util.Locale(\"pt\", \"BR\")),"
            print "            style = MaterialTheme.typography.titleLarge,"
            print "            color = MaterialTheme.colorScheme.primary,"
            print "            modifier = Modifier.padding(bottom = 16.dp)"
            print "        )"
            print "        "
            print "        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {"
            print "            listOf(\"Dom\", \"Seg\", \"Ter\", \"Qua\", \"Qui\", \"Sex\", \"Sáb\").forEach { day ->"
            print "                Text("
            print "                    text = day,"
            print "                    style = MaterialTheme.typography.labelMedium,"
            print "                    modifier = Modifier.weight(1f),"
            print "                    textAlign = androidx.compose.ui.text.style.TextAlign.Center"
            print "                )"
            print "            }"
            print "        }"
            print "        "
            print "        Spacer(modifier = Modifier.height(8.dp))"
            print "        "
            print "        val totalCells = daysInMonth + firstDayOfWeek"
            print "        val rows = Math.ceil(totalCells / 7.0).toInt()"
            print "        "
            print "        for (row in 0 until rows) {"
            print "            Row(modifier = Modifier.fillMaxWidth()) {"
            print "                for (col in 0..6) {"
            print "                    val cellIndex = row * 7 + col"
            print "                    val dayNum = cellIndex - firstDayOfWeek + 1"
            print "                    "
            print "                    Box("
            print "                        modifier = Modifier"
            print "                            .weight(1f)"
            print "                            .aspectRatio(1f)"
            print "                            .padding(2.dp),"
            print "                        contentAlignment = Alignment.TopCenter"
            print "                    ) {"
            print "                        if (dayNum in 1..daysInMonth) {"
            print "                            val dateStr = String.format(java.util.Locale.US, \"%s-%02d\", monthPrefix, dayNum)"
            print "                            "
            print "                            val hasTasks = allTasks.any { task ->"
            print "                                val tCal = Calendar.getInstance().apply { timeInMillis = task.dateMillis }"
            print "                                tCal.get(Calendar.DAY_OF_MONTH) == dayNum && tCal.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && tCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR)"
            print "                            }"
            print "                            val hasRoutine = routineHistory.any { it.startsWith(dateStr) }"
            print "                            val hasComments = routineComments.keys.any { it.startsWith(dateStr) }"
            print "                            "
            print "                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.3f), RoundedCornerShape(8.dp)).padding(4.dp)) {"
            print "                                Text("
            print "                                    text = dayNum.toString(),"
            print "                                    style = MaterialTheme.typography.bodyMedium,"
            print "                                    color = MaterialTheme.colorScheme.onSurface"
            print "                                )"
            print "                                Spacer(modifier = Modifier.weight(1f))"
            print "                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {"
            print "                                    if (hasTasks) {"
            print "                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))"
            print "                                    }"
            print "                                    if (hasRoutine) {"
            print "                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.tertiary, androidx.compose.foundation.shape.CircleShape))"
            print "                                    }"
            print "                                    if (hasComments) {"
            print "                                        Box(modifier = Modifier.size(6.dp).background(MaterialTheme.colorScheme.secondary, androidx.compose.foundation.shape.CircleShape))"
            print "                                    }"
            print "                                }"
            print "                            }"
            print "                        }"
            print "                    }"
            print "                }"
            print "            }"
            print "        }"
            print "        "
            print "        Spacer(modifier = Modifier.height(16.dp))"
            print "        "
            print "        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {"
            print "            Row(verticalAlignment = Alignment.CenterVertically) {"
            print "                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))"
            print "                Spacer(modifier = Modifier.width(4.dp))"
            print "                Text(\"Tarefas\", style = MaterialTheme.typography.labelSmall)"
            print "            }"
            print "            Row(verticalAlignment = Alignment.CenterVertically) {"
            print "                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, androidx.compose.foundation.shape.CircleShape))"
            print "                Spacer(modifier = Modifier.width(4.dp))"
            print "                Text(\"Rotinas\", style = MaterialTheme.typography.labelSmall)"
            print "            }"
            print "            Row(verticalAlignment = Alignment.CenterVertically) {"
            print "                Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.secondary, androidx.compose.foundation.shape.CircleShape))"
            print "                Spacer(modifier = Modifier.width(4.dp))"
            print "                Text(\"Anotações\", style = MaterialTheme.typography.labelSmall)"
            print "            }"
            print "        }"
            print "    }"
            print "}"
            next
        } else {
            print $0
            print next_line
            if (nn_line != "") print nn_line
            next
        }
    }
}
in_monthly == 1 {
    if ($0 ~ /^@OptIn\(ExperimentalFoundationApi::class\)/) {
        if (getline next_line > 0) {
            if (next_line ~ /^@Composable/ && (getline nn_line > 0) && nn_line ~ /^fun TaskCard/) {
                in_monthly = 0
                print $0
                print next_line
                print nn_line
                next
            } else {
                # It is possible it was another block, but usually we just want to stop at TaskCard
                in_monthly = 0
                print $0
                print next_line
                if (nn_line != "") print nn_line
            }
        } else {
            in_monthly = 0
            print $0
        }
    } else {
        # skip lines in monthly
    }
    next
}
{ print }
' app/src/main/java/com/example/ui/PlannerScreen.kt > temp.kt
mv temp.kt app/src/main/java/com/example/ui/PlannerScreen.kt
