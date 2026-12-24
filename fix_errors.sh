#!/bin/bash
sed -i 's/Icons\.Filled\.Share/filled.Share/g' app/src/main/java/com/example/ui/InsightsDashboard.kt
sed -i 's/Icons\.Filled\.Share/filled.Share/g' app/src/main/java/com/example/ui/PlannerScreen.kt
sed -i 's/category = category/tag = category/g' app/src/main/java/com/example/ui/PlannerScreen.kt
sed -i 's/task.category/task.tag/g' app/src/main/java/com/example/ui/PlannerScreen.kt
