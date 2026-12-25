package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import com.example.data.AppDatabase
import com.example.data.RoutineSyncRepository
import com.example.data.TaskRepository
import com.example.ui.AuthResult
import com.example.ui.GoogleAuthHelper
import com.example.ui.PlannerScreen
import com.example.ui.PlannerViewModel
import com.example.ui.PlannerViewModelFactory
import com.example.ui.theme.PlannerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var viewModelInstance: PlannerViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val database = AppDatabase.getDatabase(this)
        val repository = TaskRepository(database.taskDao(), database.categoryDao(), database.routineHistoryDao())
        val prefs = com.example.data.PreferencesManager(this)
        val syncRepository = RoutineSyncRepository(this)

        enableEdgeToEdge()
        setContent {
            val viewModel: PlannerViewModel = viewModel(
                factory = PlannerViewModelFactory(repository, prefs, syncRepository)
            )
            viewModelInstance = viewModel
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            
            LaunchedEffect(intent) {
                handleIntent(intent, viewModel)
            }

            LaunchedEffect(Unit) {
                val existingUser = Firebase.auth.currentUser
                if (existingUser != null) {
                    viewModel.attachCloudUser(existingUser.uid, existingUser.email.orEmpty())
                } else {
                    val autoResult = GoogleAuthHelper.attemptAutoSignIn(this@MainActivity)
                    if (autoResult is AuthResult.Success) {
                        viewModel.attachCloudUser(autoResult.uid, autoResult.email)
                    }
                }
            }

            PlannerTheme(darkTheme = isDarkMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PlannerScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModelInstance?.let { handleIntent(intent, it) }
    }

    private fun handleIntent(intent: android.content.Intent?, viewModel: PlannerViewModel) {
        if (intent == null) return
        when (intent.action) {
            "ACTION_ADD_TASK" -> {
                viewModel.setShowAddTaskDialog(true)
            }
            "ACTION_VIEW_ROUTINES" -> {
                viewModel.setViewMode(com.example.ui.ViewMode.ROUTINES)
                val targetRoutine = intent.getStringExtra("ROUTINE_NAME")
                if (targetRoutine != null) {
                    viewModel.setTargetRoutine(targetRoutine)
                }
            }
            "ACTION_VIEW_TASK" -> {
                val taskId = intent.getIntExtra("TASK_ID", 0)
                val taskDateMillis = intent.getLongExtra("TASK_DATE_MILLIS", 0L)
                viewModel.openTaskFromNotification(taskId, taskDateMillis)
            }
        }
    }
}
