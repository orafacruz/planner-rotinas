package com.example.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun updateRoutinesWidget(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                RoutinesWidget().updateAll(appContext)
            } catch (e: Exception) {
                // Ignore background update errors
            }
        }
    }
}


