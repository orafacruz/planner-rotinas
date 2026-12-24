#!/bin/bash
awk '
/val chartData = remember/ {
    print "    val chartData = remember(selectedRoutine, evalDates, routineCounts, routineHistory, todayStr) {"
    print "        if (selectedRoutine.isBlank() || evalDates.isEmpty()) return@remember emptyList<Float>()"
    print "        "
    print "        evalDates.map { dateStr ->"
    print "            if (dateStr == todayStr) {"
    print "                (routineCounts[selectedRoutine] ?: 0).toFloat()"
    print "            } else {"
    print "                val entry = routineHistory.find { it.startsWith(\"$dateStr|$selectedRoutine|\") }"
    print "                (entry?.split(\"|\")?.getOrNull(2)?.toFloatOrNull() ?: 0f)"
    print "            }"
    print "        }"
    print "    }"
    print "    "
    print "    Column(modifier = Modifier.fillMaxWidth()) {"
    print "        Card("
    print "            modifier = Modifier.fillMaxWidth(),"
    print "            shape = RoundedCornerShape(12.dp)"
    print "        ) {"
    print "        Column(modifier = Modifier.padding(16.dp)) {"
    print "            val filteredComments = routineComments.filterKeys { key ->"
    print "                val date = key.substringBefore(\"|\")"
    print "                val rName = key.substringAfter(\"|\")"
    print "                date in evalDates && rName == selectedRoutine"
    print "            }.toList().sortedByDescending { it.first.substringBefore(\"|\") }"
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
    print "            Spacer(modifier = Modifier.height(16.dp))"
    in_chart_fix = 1
    next
}
in_chart_fix == 1 {
    if ($0 ~ /Row\(modifier = Modifier\.fillMaxWidth\(\), horizontalArrangement = Arrangement\.spacedBy\(8\.dp\)\) \{/) {
        in_chart_fix = 0
        print $0
    }
    next
}
{ print }
' app/src/main/java/com/example/ui/InsightsDashboard.kt > temp3.kt
mv temp3.kt app/src/main/java/com/example/ui/InsightsDashboard.kt
