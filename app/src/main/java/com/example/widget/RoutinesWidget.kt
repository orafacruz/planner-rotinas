package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.data.PreferencesManager
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionStartActivity
import com.example.MainActivity

import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.size
import androidx.glance.layout.Box

const val ACTION_ROUTINE_COUNT_CHANGED = "com.example.ACTION_ROUTINE_COUNT_CHANGED"

class RoutinesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = PreferencesManager(context)
            prefs.checkAndResetRoutines()
            val routines = prefs.routines

            GlanceTheme {
                Column(
                    modifier = GlanceModifier.fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rotinas",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    if (routines.isEmpty()) {
                        Text(
                            text = "Nenhuma rotina configurada.",
                            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant)
                        )
                    } else {
                        val itemsList = routines.map { Triple(it, prefs.getRoutineCount(it), prefs.getRoutineGoal(it)) }
                        LazyColumn {
                            items(itemsList) { (routine, count, goal) ->
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable(actionStartActivity(Intent(context, MainActivity::class.java).apply {
                                            action = "ACTION_VIEW_ROUTINES"
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                            putExtra("ROUTINE_NAME", routine)
                                        })),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = routine,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 14.sp
                                        ),
                                        modifier = GlanceModifier.defaultWeight()
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = GlanceModifier
                                                .background(GlanceTheme.colors.surfaceVariant)
                                                .cornerRadius(12.dp)
                                                .padding(6.dp)
                                                .clickable(
                                                    actionRunCallback<DecrementAction>(
                                                        actionParametersOf(ActionParameters.Key<String>("routine") to routine)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("-", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontWeight = FontWeight.Bold))
                                        }
                                        Text(
                                            text = " $count / $goal ",
                                            style = TextStyle(
                                                color = GlanceTheme.colors.primary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Box(
                                            modifier = GlanceModifier
                                                .background(GlanceTheme.colors.primary)
                                                .cornerRadius(12.dp)
                                                .padding(6.dp)
                                                .clickable(
                                                    actionRunCallback<IncrementAction>(
                                                        actionParametersOf(ActionParameters.Key<String>("routine") to routine)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+", style = TextStyle(color = GlanceTheme.colors.onPrimary, fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class IncrementAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val routine = parameters[ActionParameters.Key<String>("routine")] ?: return
        val prefs = PreferencesManager(context)
        prefs.checkAndResetRoutines()
        val current = prefs.getRoutineCount(routine)
        prefs.setRoutineCount(routine, current + 1)
        try {
            RoutinesWidget().update(context, glanceId)
        } catch (e: Exception) {}
        WidgetUpdater.updateRoutinesWidget(context)

        // Send explicit broadcast to update the App UI if open
        val intent = Intent(ACTION_ROUTINE_COUNT_CHANGED).apply {
            setPackage(context.packageName)
        }
        context.sendBroadcast(intent)
    }
}

class DecrementAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val routine = parameters[ActionParameters.Key<String>("routine")] ?: return
        val prefs = PreferencesManager(context)
        prefs.checkAndResetRoutines()
        val current = prefs.getRoutineCount(routine)
        if (current > 0) {
            prefs.setRoutineCount(routine, current - 1)
            try {
                RoutinesWidget().update(context, glanceId)
            } catch (e: Exception) {}
            WidgetUpdater.updateRoutinesWidget(context)

            // Send explicit broadcast to update the App UI if open
            val intent = Intent(ACTION_ROUTINE_COUNT_CHANGED).apply {
                setPackage(context.packageName)
            }
            context.sendBroadcast(intent)
        }
    }
}

class RoutinesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RoutinesWidget()
}
