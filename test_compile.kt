package com.example.widget

import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.ActionParameters
import androidx.glance.GlanceId
import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey

class DummyAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[intPreferencesKey("trigger")] = (prefs[intPreferencesKey("trigger")] ?: 0) + 1
        }
    }
}
