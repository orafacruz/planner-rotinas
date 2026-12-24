#!/bin/bash
sed -i '556,574c\
                routineComments = routineComments\
            )\
        }\
        item {\
            Spacer(modifier = Modifier.height(32.dp))\
        }\
    }\
}\
\
@Composable\
fun InsightCard(modifier: Modifier = Modifier, title: String, value: String, icon: @Composable () -> Unit) {\
    Card(\
        modifier = modifier,\
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),\
        shape = RoundedCornerShape(16.dp)\
    ) {\
        Column(modifier = Modifier.padding(16.dp)) {' app/src/main/java/com/example/ui/InsightsDashboard.kt
