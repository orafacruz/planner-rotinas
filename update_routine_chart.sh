#!/bin/bash
awk '
/Column\(modifier = Modifier.padding\(16.dp\)\)/ {
    print $0
    print "            val filteredComments = routineComments.filterKeys { key ->"
    print "                val date = key.substringBefore(\"|\")"
    print "                val rName = key.substringAfter(\"|\")"
    print "                date in evalDates && rName == selectedRoutine"
    print "            }.toList().sortedByDescending { it.first.substringBefore(\"|\") }"
    print ""
    print "            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {"
    print "                Text("
    print "                    text = \"Acompanhamento de Rotinas\","
    print "                    style = MaterialTheme.typography.titleMedium,"
    print "                    fontWeight = FontWeight.Bold"
    print "                )"
    print "                IconButton(onClick = {"
    print "                    exportPdf(context, selectedRoutine, selectedPeriod.label, evalDates, routineCounts, routineHistory, filteredComments)"
    print "                }) {"
    print "                    Icon(imageVector = androidx.compose.material.icons.filled.Share, contentDescription = \"Exportar PDF\")"
    print "                }"
    print "            }"
    next
}
/text = "Acompanhamento de Rotinas"/ {
    # Skip this line and the next 4 lines
    getline
    getline
    getline
    next
}
/val filteredComments = routineComments.filterKeys/ {
    # Skip this block until sorting is done
    getline
    getline
    getline
    getline
    next
}
{ print }
' app/src/main/java/com/example/ui/InsightsDashboard.kt > temp2.kt
mv temp2.kt app/src/main/java/com/example/ui/InsightsDashboard.kt
