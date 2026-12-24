#!/bin/bash
sed -i 's/androidx.compose.material.icons.Icons.Filled.Share/androidx.compose.material.icons.Icons.Default.Share/g' app/src/main/java/com/example/ui/InsightsDashboard.kt
sed -i 's/androidx.compose.material.icons.Icons.Filled.Delete/androidx.compose.material.icons.Icons.Default.Delete/g' app/src/main/java/com/example/ui/PlannerScreen.kt
