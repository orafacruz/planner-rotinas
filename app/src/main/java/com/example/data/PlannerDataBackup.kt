package com.example.data

data class PlannerDataBackup(
    val tasks: List<Task> = emptyList(),
    val categories: List<String> = emptyList(),
    val routines: List<String> = emptyList(),
    val routineCounts: Map<String, Int> = emptyMap(),
    val routineGoals: Map<String, Int> = emptyMap(),
    val routineNegativeStatus: Map<String, Boolean> = emptyMap(),
    val routineEligibleDays: Map<String, List<Int>> = emptyMap(),
    val routineHistory: Set<String> = emptySet(),
    val routineCategories: List<RoutineCategory> = emptyList(),
    val routineCategoryMap: Map<String, String> = emptyMap(),
    val actionLogs: String = "",
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)
