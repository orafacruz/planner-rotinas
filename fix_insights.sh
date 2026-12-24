#!/bin/bash
awk '
/val chartData = remember/ {
    print "    val filteredComments = remember(routineComments, evalDates, selectedRoutine) {"
    print "        routineComments.filterKeys { key ->"
    print "            val date = key.substringBefore(\"|\")"
    print "            val rName = key.substringAfter(\"|\")"
    print "            date in evalDates && rName == selectedRoutine"
    print "        }.toList().sortedByDescending { it.first.substringBefore(\"|\") }"
    print "    }"
    print ""
    print $0
    next
}
/val filteredComments = routineComments.filterKeys/ {
    skip = 1
    next
}
skip == 1 {
    if ($0 ~ /\.toList\(\)\.sortedByDescending/) {
        skip = 0
    }
    next
}
{ print }
' app/src/main/java/com/example/ui/InsightsDashboard.kt > temp4.kt
mv temp4.kt app/src/main/java/com/example/ui/InsightsDashboard.kt
