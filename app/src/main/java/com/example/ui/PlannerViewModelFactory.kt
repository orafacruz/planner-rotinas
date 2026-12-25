package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.TaskRepository

import com.example.data.PreferencesManager
import com.example.data.RoutineSyncRepository

class PlannerViewModelFactory(
    private val repository: TaskRepository,
    private val prefs: PreferencesManager,
    private val syncRepository: RoutineSyncRepository? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlannerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlannerViewModel(repository, prefs, syncRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

