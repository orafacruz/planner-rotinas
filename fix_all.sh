#!/bin/bash
sed -i 's/import androidx.compose.material.icons.Icons.Default.Delete/import androidx.compose.material.icons.filled.Delete/g' app/src/main/java/com/example/ui/PlannerScreen.kt
sed -i 's/androidx.compose.material.icons.Icons.Default.Delete/androidx.compose.material.icons.filled.Delete/g' app/src/main/java/com/example/ui/PlannerScreen.kt
sed -i 's/import androidx.compose.material.icons.Icons.Default.Share/import androidx.compose.material.icons.filled.Share/g' app/src/main/java/com/example/ui/InsightsDashboard.kt
sed -i 's/androidx.compose.material.icons.Icons.Default.Share/androidx.compose.material.icons.filled.Send/g' app/src/main/java/com/example/ui/InsightsDashboard.kt
