package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RoutineCommentEntity
import com.example.data.RoutineHistoryEntity
import com.example.data.Task
import com.example.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class PlannerUiState(
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
    val isSyncError: Boolean = false,
    val viewMode: ViewMode = ViewMode.ROUTINES,
    val searchQuery: String = "",
    val selectedTag: String = "Todos",
    val showAddTaskDialog: Boolean = false,
    val targetRoutine: String? = null,
    val editingTask: Task? = null,
    val calendarSyncAnalysis: com.example.data.SyncAnalysisResult? = null
)

enum class ViewMode {
    DAILY, WEEKLY, MONTHLY, ROUTINES, INSIGHTS
}

class PlannerViewModel(
    private val repository: TaskRepository,
    private val prefs: com.example.data.PreferencesManager,
    private val syncRepository: com.example.data.RoutineSyncRepository? = null
) : ViewModel() {

    private val _cloudUserEmail = MutableStateFlow<String?>(null)
    val cloudUserEmail: StateFlow<String?> = _cloudUserEmail

    private val _cloudSyncStatus = MutableStateFlow<String?>(null)
    val cloudSyncStatus: StateFlow<String?> = _cloudSyncStatus

    private val _isCloudConnected = MutableStateFlow(false)
    val isCloudConnected: StateFlow<Boolean> = _isCloudConnected

    @Volatile
    private var activeCloudUid: String? = null
    @Volatile
    private var isApplyingRemote: Boolean = false
    private var cloudSyncJob: Job? = null
    private var remoteRoutineNamesById: Map<String, String> = emptyMap()

    private val _isDarkMode = MutableStateFlow(prefs.isDarkMode)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode

    private val _categories = MutableStateFlow(prefs.categories)
    val categories: StateFlow<List<String>> = _categories

    private val _routines = MutableStateFlow(prefs.routines)
    val routines: StateFlow<List<String>> = _routines
    
    private val _routineCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val routineCounts: StateFlow<Map<String, Int>> = _routineCounts

    private val _yesterdayRoutineCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val yesterdayRoutineCounts: StateFlow<Map<String, Int>> = _yesterdayRoutineCounts

    private val _routineGoals = MutableStateFlow<Map<String, Int>>(emptyMap())
    val routineGoals: StateFlow<Map<String, Int>> = _routineGoals

    private val _routineWeeklyGoals = MutableStateFlow<Map<String, Int>>(emptyMap())
    val routineWeeklyGoals: StateFlow<Map<String, Int>> = _routineWeeklyGoals

    private val _weeklyRoutineDaysCompleted = MutableStateFlow<Map<String, Int>>(emptyMap())
    val weeklyRoutineDaysCompleted: StateFlow<Map<String, Int>> = _weeklyRoutineDaysCompleted

    private val _routineNegativeStatus = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val routineNegativeStatus: StateFlow<Map<String, Boolean>> = _routineNegativeStatus

    private val _routineEligibleDays = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    val routineEligibleDays: StateFlow<Map<String, Set<Int>>> = _routineEligibleDays

    private val _weeklyRoutineRates = MutableStateFlow<Map<String, Float>>(emptyMap())
    val weeklyRoutineRates: StateFlow<Map<String, Float>> = _weeklyRoutineRates

    private val _routineCategories = MutableStateFlow(prefs.routineCategories)
    val routineCategories: StateFlow<List<com.example.data.RoutineCategory>> = _routineCategories

    private val _routineCategoryMap = MutableStateFlow<Map<String, String>>(emptyMap())
    val routineCategoryMap: StateFlow<Map<String, String>> = _routineCategoryMap

    private val _isSoundEnabled = MutableStateFlow(prefs.isSoundEnabled)
    val isSoundEnabled: StateFlow<Boolean> = _isSoundEnabled

    private val _isNotificationsEnabled = MutableStateFlow(prefs.isNotificationsEnabled)
    val isNotificationsEnabled: StateFlow<Boolean> = _isNotificationsEnabled

    private val _reminderTimeframeMinutes = MutableStateFlow(prefs.reminderTimeframeMinutes)
    val reminderTimeframeMinutes: StateFlow<Int> = _reminderTimeframeMinutes

    private val _routineHistoryMap = MutableStateFlow<Map<String, Int>>(emptyMap())
    val routineHistoryMap: StateFlow<Map<String, Int>> = _routineHistoryMap

    private val _routineHistory = MutableStateFlow<Set<String>>(prefs.routineHistory)
    val routineHistory: StateFlow<Set<String>> = _routineHistory

    private val _routineComments = MutableStateFlow<Map<String, String>>(prefs.routineComments)
    val routineComments: StateFlow<Map<String, String>> = _routineComments

    private val _routineStreaks = MutableStateFlow<Map<String, RoutineStreakStats>>(emptyMap())
    val routineStreaks: StateFlow<Map<String, RoutineStreakStats>> = _routineStreaks

    private var cachedHistoryIndex: HistoryIndex = RoutineAnalytics.computeHistoryIndex(_routineHistory.value)
    private var streakJob: Job? = null

    private var toneGen: android.media.ToneGenerator? = null

    private val _uiState = MutableStateFlow(PlannerUiState())
    val uiState: StateFlow<PlannerUiState> = _uiState

    val allTasks: StateFlow<List<Task>> = repository.allTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null) {
            if (key.startsWith("routine_count_")) {
                updateRoutineCounts()
            } else if (key == "routines_ordered" || key == "routines") {
                _routines.value = prefs.routines
                updateRoutineCounts()
            }
        }
    }

    private val routineBroadcastReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            if (intent?.action == com.example.widget.ACTION_ROUTINE_COUNT_CHANGED) {
                checkAndResetRoutines()
                updateRoutineCounts()
            }
        }
    }

    init {
        prefs.sharedPrefs.registerOnSharedPreferenceChangeListener(prefsListener)
        checkAndResetRoutines()
        updateRoutineCategoriesState()
        updateHistoryMap()
        updateRoutineCounts()
        if (repository.hasRoutineRoomStorage) {
            initializeRoomRoutineStorage()
        }

        val filter = android.content.IntentFilter(com.example.widget.ACTION_ROUTINE_COUNT_CHANGED)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            prefs.context.registerReceiver(routineBroadcastReceiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            prefs.context.registerReceiver(routineBroadcastReceiver, filter)
        }
    }

    private fun initializeRoomRoutineStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            if (!prefs.isRoutineDataMigratedToRoom) {
                val historyEntities = prefs.routineHistory.mapNotNull { entry ->
                    val parts = entry.split("|")
                    if (parts.size >= 3) {
                        val dateStr = parts[0].trim()
                        val routineName = parts[1]
                        val count = parts[2].toIntOrNull() ?: 0
                        if (dateStr.isNotEmpty() && routineName.isNotEmpty() && count > 0) {
                            RoutineHistoryEntity(dateStr = dateStr, routineName = routineName, count = count)
                        } else null
                    } else null
                }
                val commentEntities = prefs.routineComments.mapNotNull { (key, comment) ->
                    val parts = key.split("|")
                    if (parts.size >= 2 && comment.isNotBlank()) {
                        val dateStr = parts[0].trim()
                        val routineName = parts[1]
                        if (dateStr.isNotEmpty() && routineName.isNotEmpty()) {
                            RoutineCommentEntity(dateStr = dateStr, routineName = routineName, comment = comment)
                        } else null
                    } else null
                }
                if (historyEntities.isNotEmpty()) {
                    repository.upsertAllRoutineHistory(historyEntities)
                }
                if (commentEntities.isNotEmpty()) {
                    repository.upsertAllRoutineComments(commentEntities)
                }
                prefs.isRoutineDataMigratedToRoom = true
            }

            launch {
                repository.allRoutineHistory.collect { entities ->
                    val formatted = entities.mapTo(HashSet(entities.size)) {
                        "${it.dateStr}|${it.routineName}|${it.count}"
                    }
                    _routineHistory.value = formatted
                    cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(formatted)
                    updateHistoryMap()
                    updateYesterdayRoutineCounts()
                    updateWeeklyRates()
                    updateRoutineStreaks()
                }
            }

            launch {
                repository.allRoutineComments.collect { entities ->
                    val mapped = HashMap<String, String>(entities.size)
                    entities.forEach { entity ->
                        if (entity.comment.isNotBlank()) {
                            mapped["${entity.dateStr}|${entity.routineName}"] = entity.comment
                        }
                    }
                    _routineComments.value = mapped
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cloudSyncJob?.cancel()
        try {
            prefs.context.unregisterReceiver(routineBroadcastReceiver)
        } catch (e: Exception) {}
        try {
            prefs.sharedPrefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        } catch (e: Exception) {}
    }

    fun attachCloudUser(uid: String, email: String) {
        val repo = syncRepository ?: return
        if (activeCloudUid == uid && cloudSyncJob?.isActive == true) {
            _cloudUserEmail.value = email
            return
        }
        cloudSyncJob?.cancel()
        activeCloudUid = uid
        _cloudUserEmail.value = email
        _isCloudConnected.value = true
        _cloudSyncStatus.value = "Sincronizando rotinas..."

        cloudSyncJob = viewModelScope.launch(Dispatchers.IO) {
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
            val seedRes = repo.seedCloudFromLocalIfEmpty(
                uid = uid,
                categories = _routineCategories.value,
                routines = _routines.value,
                routineIdResolver = { name -> prefs.getOrCreateRoutineId(name) },
                goals = _routines.value.associateWith { prefs.getRoutineGoal(it) },
                weeklyGoals = _routines.value.associateWith { prefs.getRoutineWeeklyGoal(it) },
                negativeMap = _routines.value.associateWith { prefs.isRoutineNegative(it) },
                eligibleDaysMap = _routines.value.associateWith { prefs.getRoutineEligibleDays(it) },
                categoryMap = _routineCategoryMap.value,
                todayStr = todayStr,
                todayCounts = _routines.value.associateWith { prefs.getRoutineCount(it) },
                historyEntries = _routineHistory.value,
                comments = _routineComments.value
            )
            seedRes.onSuccess { seeded ->
                if (seeded) {
                    _cloudSyncStatus.value = "Dados locais enviados para a nuvem"
                }
            }.onFailure { err ->
                _cloudSyncStatus.value = "Aguardando conexão: ${err.message}"
            }

            launch {
                try {
                    repo.observeCategories(uid).collect { snap ->
                        if (snap.items.isEmpty()) return@collect
                        isApplyingRemote = true
                        try {
                            val mapped = snap.items.map { remote ->
                                com.example.data.RoutineCategory(
                                    id = remote.id,
                                    name = remote.name,
                                    colorKey = remote.colorKey,
                                    iconKey = remote.iconKey
                                )
                            }
                            prefs.routineCategories = mapped
                            updateRoutineCategoriesState()
                            _cloudSyncStatus.value = if (snap.isFromCache) "Offline (cache local)" else "Sincronizado em tempo real"
                        } finally {
                            isApplyingRemote = false
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _cloudSyncStatus.value = "Erro ao ouvir categorias: ${e.message}"
                }
            }

            launch {
                try {
                    repo.observeRoutines(uid).collect { snap ->
                        if (snap.items.isEmpty()) return@collect
                        isApplyingRemote = true
                        try {
                            val newNames = snap.items.map { it.name }.filter { it.isNotBlank() }.distinct()
                            val newIdMap = mutableMapOf<String, String>()
                            val reverseMap = mutableMapOf<String, String>()
                            val newCatMap = mutableMapOf<String, String>()
                            snap.items.forEach { remote ->
                                if (remote.name.isBlank() || remote.id.isBlank()) return@forEach
                                newIdMap[remote.name] = remote.id
                                reverseMap[remote.id] = remote.name
                                prefs.setRoutineGoal(remote.name, remote.dailyGoal.toInt().coerceIn(0, 999))
                                prefs.setRoutineWeeklyGoal(remote.name, remote.weeklyGoal.toInt().coerceIn(1, 7))
                                prefs.setRoutineNegative(remote.name, remote.negative)
                                val eligible = remote.eligibleDays.map { it.toInt() }.filter { it in 1..7 }.toSet()
                                    .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
                                prefs.setRoutineEligibleDays(remote.name, eligible)
                                newCatMap[remote.name] = remote.categoryId
                            }
                            remoteRoutineNamesById = reverseMap
                            prefs.routineIdMap = newIdMap
                            prefs.routineCategoryMap = newCatMap
                            prefs.routines = newNames
                            _routines.value = newNames
                            updateRoutineCounts()
                            com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
                            _cloudSyncStatus.value = if (snap.isFromCache) "Offline (cache local)" else "Sincronizado em tempo real"
                        } finally {
                            isApplyingRemote = false
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _cloudSyncStatus.value = "Erro ao ouvir rotinas: ${e.message}"
                }
            }

            launch {
                try {
                    repo.observeLogs(uid).collect { snap ->
                        isApplyingRemote = true
                        try {
                            val currentToday = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
                            val idToLocalName = prefs.routineIdMap.entries.associate { (k, v) -> v to k }
                            val historyToUpsert = mutableListOf<RoutineHistoryEntity>()
                            val commentsToUpsert = mutableListOf<RoutineCommentEntity>()
                            val historySet = _routineHistory.value.toMutableSet()
                            val commentsMap = _routineComments.value.toMutableMap()
                            var touchedToday = false

                            snap.items.forEach { log ->
                                val resolvedName = remoteRoutineNamesById[log.routineId]
                                    ?: idToLocalName[log.routineId]
                                    ?: log.routineName
                                if (resolvedName.isBlank() || log.dateStr.isBlank()) return@forEach
                                val count = log.count.toInt().coerceAtLeast(0)
                                val comment = log.comment

                                if (log.dateStr == currentToday) {
                                    if (prefs.getRoutineCount(resolvedName) != count) {
                                        prefs.setRoutineCount(resolvedName, count)
                                        touchedToday = true
                                    }
                                } else {
                                    historySet.removeAll { it.startsWith("${log.dateStr}|$resolvedName|") }
                                    if (count > 0) {
                                        historySet.add("${log.dateStr}|$resolvedName|$count")
                                    }
                                    historyToUpsert.add(
                                        RoutineHistoryEntity(
                                            dateStr = log.dateStr,
                                            routineName = resolvedName,
                                            count = count
                                        )
                                    )
                                }

                                val key = "${log.dateStr}|$resolvedName"
                                if (comment.isBlank()) {
                                    commentsMap.remove(key)
                                } else {
                                    commentsMap[key] = comment
                                }
                                commentsToUpsert.add(
                                    RoutineCommentEntity(
                                        dateStr = log.dateStr,
                                        routineName = resolvedName,
                                        comment = comment
                                    )
                                )
                            }

                            _routineHistory.value = historySet
                            cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(historySet)
                            _routineComments.value = commentsMap

                            if (repository.hasRoutineRoomStorage) {
                                if (historyToUpsert.isNotEmpty()) {
                                    repository.upsertAllRoutineHistory(historyToUpsert)
                                }
                                if (commentsToUpsert.isNotEmpty()) {
                                    repository.upsertAllRoutineComments(commentsToUpsert)
                                }
                            } else {
                                prefs.routineHistory = historySet
                                prefs.routineComments = commentsMap
                            }

                            if (touchedToday) {
                                _routineCounts.value = _routines.value.associateWith { prefs.getRoutineCount(it) }
                                com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
                            }
                            updateHistoryMap()
                            updateYesterdayRoutineCounts()
                            updateWeeklyRates()
                            updateRoutineStreaks()
                            _cloudSyncStatus.value = if (snap.isFromCache) "Offline (cache local)" else "Sincronizado em tempo real"
                        } finally {
                            isApplyingRemote = false
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _cloudSyncStatus.value = "Erro ao ouvir histórico: ${e.message}"
                }
            }
        }
    }

    fun detachCloudUser() {
        cloudSyncJob?.cancel()
        cloudSyncJob = null
        activeCloudUid = null
        remoteRoutineNamesById = emptyMap()
        syncRepository?.clearKnownIds()
        _cloudUserEmail.value = null
        _isCloudConnected.value = false
        _cloudSyncStatus.value = null
    }

    private fun pushRoutineToCloud(routineName: String) {
        val repo = syncRepository ?: return
        if (activeCloudUid == null || isApplyingRemote) return
        val index = _routines.value.indexOf(routineName).takeIf { it >= 0 } ?: _routines.value.size
        val rid = prefs.getOrCreateRoutineId(routineName)
        val catId = _routineCategoryMap.value[routineName]
            ?: _routineCategories.value.firstOrNull()?.id
            ?: com.example.data.RoutineCategory.ID_HEALTH
        val dailyGoal = prefs.getRoutineGoal(routineName)
        val weeklyGoal = prefs.getRoutineWeeklyGoal(routineName)
        val isNeg = prefs.isRoutineNegative(routineName)
        val eligible = prefs.getRoutineEligibleDays(routineName)
        viewModelScope.launch(Dispatchers.IO) {
            repo.upsertRoutine(rid, routineName, dailyGoal, weeklyGoal, isNeg, eligible, catId, index)
        }
    }

    private fun pushAllRoutinesOrderToCloud() {
        val repo = syncRepository ?: return
        if (activeCloudUid == null || isApplyingRemote) return
        val snapshot = _routines.value
        viewModelScope.launch(Dispatchers.IO) {
            snapshot.forEachIndexed { index, name ->
                val rid = prefs.getOrCreateRoutineId(name)
                val catId = _routineCategoryMap.value[name]
                    ?: _routineCategories.value.firstOrNull()?.id
                    ?: com.example.data.RoutineCategory.ID_HEALTH
                repo.upsertRoutine(
                    routineId = rid,
                    name = name,
                    dailyGoal = prefs.getRoutineGoal(name),
                    weeklyGoal = prefs.getRoutineWeeklyGoal(name),
                    negative = prefs.isRoutineNegative(name),
                    eligibleDays = prefs.getRoutineEligibleDays(name),
                    categoryId = catId,
                    order = index
                )
            }
        }
    }

    private fun pushCategoryToCloud(category: com.example.data.RoutineCategory, order: Int) {
        val repo = syncRepository ?: return
        if (activeCloudUid == null || isApplyingRemote) return
        viewModelScope.launch(Dispatchers.IO) {
            repo.upsertCategory(category, order)
        }
    }

    private fun pushAllCategoriesOrderToCloud() {
        val repo = syncRepository ?: return
        if (activeCloudUid == null || isApplyingRemote) return
        val snapshot = _routineCategories.value
        viewModelScope.launch(Dispatchers.IO) {
            snapshot.forEachIndexed { index, cat ->
                repo.upsertCategory(cat, index)
            }
        }
    }

    private fun pushLogToCloud(dateStr: String, routineName: String, count: Int, comment: String? = null) {
        val repo = syncRepository ?: return
        if (activeCloudUid == null || isApplyingRemote) return
        val rid = prefs.getOrCreateRoutineId(routineName)
        val finalComment = comment ?: _routineComments.value["$dateStr|$routineName"].orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            repo.upsertLog(dateStr, rid, routineName, count, finalComment)
        }
    }

    private fun checkAndResetRoutines() {
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        if (prefs.routineCountsDate != todayStr) {
            val archivedEntries = prefs.checkAndResetRoutinesReturningEntries()
            if (repository.hasRoutineRoomStorage && archivedEntries.isNotEmpty()) {
                val merged = _routineHistory.value.toMutableSet()
                archivedEntries.forEach { entity ->
                    merged.removeAll { it.startsWith("${entity.dateStr}|${entity.routineName}|") }
                    merged.add("${entity.dateStr}|${entity.routineName}|${entity.count}")
                }
                _routineHistory.value = merged
                cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(merged)
                viewModelScope.launch(Dispatchers.IO) {
                    repository.upsertAllRoutineHistory(archivedEntries)
                }
            } else if (!repository.hasRoutineRoomStorage) {
                val updated = prefs.routineHistory
                _routineHistory.value = updated
                cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(updated)
            }
            updateHistoryMap()
            updateRoutineCounts()
        }
    }

    private fun updateHistoryMap() {
        val index = cachedHistoryIndex
        if (index.allDates.isEmpty()) {
            _routineHistoryMap.value = emptyMap()
            return
        }

        val historyCounts = index.countsByDateAndRoutine
        val goals = _routineGoals.value
        val negStatus = _routineNegativeStatus.value
        val historyMap = mutableMapOf<String, Int>()

        index.allDates.forEach { date ->
            var daySuccesses = 0
            _routines.value.forEach { routine ->
                val count = historyCounts["$date|$routine"]
                val goal = goals[routine] ?: prefs.getRoutineGoal(routine)
                val isNegative = negStatus[routine] ?: prefs.isRoutineNegative(routine)
                if (count != null) {
                    if (RoutineAnalytics.isRoutineDaySuccessful(count, goal, isNegative)) {
                        daySuccesses++
                    }
                } else {
                    if (isNegative && 0 <= goal.coerceAtLeast(0)) {
                        daySuccesses++
                    }
                }
            }
            historyMap[date] = daySuccesses
        }
        _routineHistoryMap.value = historyMap
    }

    private fun updateRoutineCounts() {
        val counts = _routines.value.associateWith { prefs.getRoutineCount(it) }
        _routineCounts.value = counts
        updateRoutineGoals()
        updateRoutineWeeklyGoals()
        updateRoutineNegativeStatus()
        updateRoutineEligibleDays()
        updateRoutineCategoriesState()
        updateWeeklyRates()
        updateYesterdayRoutineCounts()
        updateRoutineStreaks()
    }

    private fun updateYesterdayRoutineCounts() {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR"))
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = sdf.format(c.time)

        val historyCounts = cachedHistoryIndex.countsByDateAndRoutine
        val counts = mutableMapOf<String, Int>()
        _routines.value.forEach { routine ->
            counts[routine] = historyCounts["$yesterdayStr|$routine"] ?: 0
        }
        _yesterdayRoutineCounts.value = counts
    }

    private fun updateRoutineStreaks() {
        val routinesSnapshot = _routines.value
        val countsSnapshot = _routineCounts.value
        val goalsSnapshot = _routineGoals.value
        val negSnapshot = _routineNegativeStatus.value
        val eligibleSnapshot = _routineEligibleDays.value
        val indexSnapshot = cachedHistoryIndex
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())

        streakJob?.cancel()
        streakJob = viewModelScope.launch(Dispatchers.Default) {
            val computed = RoutineAnalytics.computeRoutineStreaks(
                routines = routinesSnapshot,
                routineCounts = countsSnapshot,
                routineGoals = goalsSnapshot,
                routineNegativeStatus = negSnapshot,
                routineEligibleDays = eligibleSnapshot,
                historyIndex = indexSnapshot,
                todayStr = todayStr
            )
            _routineStreaks.value = computed
        }
    }

    private fun updateRoutineGoals() {
        val goals = _routines.value.associateWith { prefs.getRoutineGoal(it) }
        _routineGoals.value = goals
    }

    private fun updateRoutineWeeklyGoals() {
        val goals = _routines.value.associateWith { prefs.getRoutineWeeklyGoal(it) }
        _routineWeeklyGoals.value = goals
    }

    private fun updateRoutineNegativeStatus() {
        val neg = _routines.value.associateWith { prefs.isRoutineNegative(it) }
        _routineNegativeStatus.value = neg
    }

    private fun updateRoutineEligibleDays() {
        val days = _routines.value.associateWith { prefs.getRoutineEligibleDays(it) }
        _routineEligibleDays.value = days
    }

    private fun updateRoutineCategoriesState() {
        val cats = prefs.routineCategories
        val validIds = cats.map { it.id }.toSet()
        val fallbackId = cats.first().id
        val rawMap = prefs.routineCategoryMap
        val resolved = _routines.value.associateWith { routine ->
            val mapped = rawMap[routine]
            if (mapped != null && mapped in validIds) {
                mapped
            } else {
                val defaultId = com.example.data.RoutineCategory.defaultCategoryForRoutine(routine, fallbackId)
                if (defaultId in validIds) defaultId else fallbackId
            }
        }
        _routineCategories.value = cats
        _routineCategoryMap.value = resolved
    }

    private fun updateWeeklyRates() {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR"))
        val cal = java.util.Calendar.getInstance()
        val todayStr = sdf.format(cal.time)

        val dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
        val daysToMonday = if (dayOfWeek == java.util.Calendar.SUNDAY) 6 else dayOfWeek - java.util.Calendar.MONDAY
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysToMonday)

        val thisWeekDays = ArrayList<String>(7)
        val tempCal = cal.clone() as java.util.Calendar
        for (i in 0..6) {
            thisWeekDays.add(sdf.format(tempCal.time))
            tempCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        }

        val historyCounts = cachedHistoryIndex.countsByDateAndRoutine
        val routineMinDates = cachedHistoryIndex.minDateByRoutine

        val routineRates = mutableMapOf<String, Float>()
        val routineDaysDoneMap = mutableMapOf<String, Int>()
        val checkCal = java.util.Calendar.getInstance()
        val currentCounts = _routineCounts.value
        val goals = _routineGoals.value
        val weeklyGoals = _routineWeeklyGoals.value
        val negStatus = _routineNegativeStatus.value
        val eligibleMap = _routineEligibleDays.value

        _routines.value.forEach { routine ->
            var daysDone = 0
            val goal = goals[routine] ?: prefs.getRoutineGoal(routine)
            val weeklyGoal = weeklyGoals[routine] ?: prefs.getRoutineWeeklyGoal(routine)
            val isNegative = negStatus[routine] ?: prefs.isRoutineNegative(routine)
            val eligibleDays = eligibleMap[routine] ?: prefs.getRoutineEligibleDays(routine)

            val minDate = routineMinDates[routine] ?: todayStr

            thisWeekDays.forEach { dateStr ->
                val dateObj = try { sdf.parse(dateStr) } catch (e: Exception) { null }
                val currentDayOfWeek = if (dateObj != null) {
                    checkCal.time = dateObj
                    checkCal.get(java.util.Calendar.DAY_OF_WEEK)
                } else 1

                if (currentDayOfWeek in eligibleDays && dateStr >= minDate && dateStr <= todayStr) {
                    val count = if (dateStr == todayStr) {
                        currentCounts[routine] ?: prefs.getRoutineCount(routine)
                    } else {
                        historyCounts["$dateStr|$routine"] ?: 0
                    }
                    if (RoutineAnalytics.isRoutineDaySuccessful(count, goal, isNegative)) {
                        daysDone++
                    }
                }
            }

            routineDaysDoneMap[routine] = daysDone
            val effectiveWeeklyGoal = minOf(weeklyGoal, eligibleDays.size).coerceAtLeast(1)
            routineRates[routine] = (daysDone.toFloat() / effectiveWeeklyGoal.toFloat()).coerceIn(0f, 1f)
        }
        _weeklyRoutineDaysCompleted.value = routineDaysDoneMap
        _weeklyRoutineRates.value = routineRates
    }

    fun setRoutineGoal(routine: String, goal: Int) {
        prefs.setRoutineGoal(routine, goal)
        updateRoutineGoals()
        updateWeeklyRates()
        updateHistoryMap()
        updateRoutineStreaks()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Alterou a meta diária da rotina '$routine' para $goal")
        pushRoutineToCloud(routine)
    }

    fun setRoutineWeeklyGoal(routine: String, goal: Int) {
        prefs.setRoutineWeeklyGoal(routine, goal)
        updateRoutineWeeklyGoals()
        updateWeeklyRates()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Alterou a meta semanal da rotina '$routine' para $goal")
        pushRoutineToCloud(routine)
    }

    fun setRoutineNegative(routine: String, isNegative: Boolean) {
        prefs.setRoutineNegative(routine, isNegative)
        updateRoutineNegativeStatus()
        updateWeeklyRates()
        updateHistoryMap()
        updateRoutineStreaks()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        val tipo = if (isNegative) "Evitar" else "Cultivar"
        com.example.data.ActionLogger.log(prefs.context, "Alterou o tipo da rotina '$routine' para $tipo")
        pushRoutineToCloud(routine)
    }

    fun setRoutineEligibleDays(routine: String, days: Set<Int>) {
        prefs.setRoutineEligibleDays(routine, days)
        updateRoutineEligibleDays()
        updateWeeklyRates()
        updateRoutineStreaks()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Alterou os dias de elegibilidade da rotina '$routine'")
        pushRoutineToCloud(routine)
    }

    fun setAllRoutineEligibleDays(matrix: Map<String, Set<Int>>) {
        matrix.forEach { (routine, days) ->
            prefs.setRoutineEligibleDays(routine, days)
        }
        updateRoutineEligibleDays()
        updateWeeklyRates()
        updateRoutineStreaks()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Atualizou a matriz de elegibilidade de rotinas")
        pushAllRoutinesOrderToCloud()
    }

    fun toggleSound() {
        val newSound = !_isSoundEnabled.value
        prefs.isSoundEnabled = newSound
        _isSoundEnabled.value = newSound
    }

    fun toggleNotifications() {
        val newNotif = !_isNotificationsEnabled.value
        prefs.isNotificationsEnabled = newNotif
        _isNotificationsEnabled.value = newNotif
    }

    fun setReminderTimeframeMinutes(minutes: Int) {
        prefs.reminderTimeframeMinutes = minutes
        _reminderTimeframeMinutes.value = minutes
    }

    fun playIncrementSound() {
        if (_isSoundEnabled.value) {
            try {
                if (toneGen == null) {
                    toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 100)
                }
                toneGen?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 50)
            } catch (e: Exception) {}
        }
    }

    fun incrementRoutine(routine: String) {
        checkAndResetRoutines() // Ensure we're still on the same day
        val current = _routineCounts.value[routine] ?: prefs.getRoutineCount(routine)
        val newCount = current + 1
        prefs.setRoutineCount(routine, newCount)
        _routineCounts.update { it + (routine to newCount) }
        updateWeeklyRates()
        updateRoutineStreaks()
        playIncrementSound()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Adicionou +1 à rotina '$routine'")
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        pushLogToCloud(todayStr, routine, newCount)
    }

    fun decrementRoutine(routine: String) {
        checkAndResetRoutines()
        val current = _routineCounts.value[routine] ?: prefs.getRoutineCount(routine)
        if (current > 0) {
            val newCount = current - 1
            prefs.setRoutineCount(routine, newCount)
            _routineCounts.update { it + (routine to newCount) }
            updateWeeklyRates()
            updateRoutineStreaks()
            com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
            com.example.data.ActionLogger.log(prefs.context, "Removeu -1 da rotina '$routine'")
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
            pushLogToCloud(todayStr, routine, newCount)
        }
    }

    private fun applyHistoryMutation(dateStr: String, routine: String, newCount: Int) {
        val finalCount = maxOf(0, newCount)
        val updated = _routineHistory.value.toMutableSet()
        updated.removeAll { it.startsWith("$dateStr|$routine|") }
        if (finalCount > 0) {
            updated.add("$dateStr|$routine|$finalCount")
        }
        _routineHistory.value = updated
        cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(updated)
        if (repository.hasRoutineRoomStorage) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.upsertRoutineHistory(dateStr, routine, finalCount)
            }
        } else {
            prefs.routineHistory = updated
        }
        updateHistoryMap()
        updateWeeklyRates()
        updateYesterdayRoutineCounts()
        updateRoutineStreaks()
        pushLogToCloud(dateStr, routine, finalCount)
    }

    fun incrementYesterdayRoutine(routine: String) {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR"))
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = sdf.format(c.time)

        val current = cachedHistoryIndex.countsByDateAndRoutine["$yesterdayStr|$routine"] ?: 0
        val newCount = current + 1
        applyHistoryMutation(yesterdayStr, routine, newCount)
        playIncrementSound()
        com.example.data.ActionLogger.log(prefs.context, "Adicionou +1 à rotina '$routine' (Ontem)")
    }

    fun decrementYesterdayRoutine(routine: String) {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR"))
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = sdf.format(c.time)

        val current = cachedHistoryIndex.countsByDateAndRoutine["$yesterdayStr|$routine"] ?: 0
        if (current > 0) {
            val newCount = current - 1
            applyHistoryMutation(yesterdayStr, routine, newCount)
            com.example.data.ActionLogger.log(prefs.context, "Removeu -1 da rotina '$routine' (Ontem)")
        }
    }

    fun recordRoutineForDate(dateStr: String, routine: String, countChange: Int) {
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        if (dateStr == todayStr) {
            if (countChange > 0) {
                incrementRoutine(routine)
            } else if (countChange < 0) {
                decrementRoutine(routine)
            }
        } else {
            val current = cachedHistoryIndex.countsByDateAndRoutine["$dateStr|$routine"] ?: 0
            val newCount = maxOf(0, current + countChange)
            applyHistoryMutation(dateStr, routine, newCount)
            if (countChange > 0) playIncrementSound()
            com.example.data.ActionLogger.log(prefs.context, "Alterou contagem da rotina '$routine' ($dateStr) para $newCount")
        }
    }

    fun setRoutineCountForDate(dateStr: String, routine: String, newCount: Int) {
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        val finalCount = maxOf(0, newCount)
        if (dateStr == todayStr) {
            prefs.setRoutineCount(routine, finalCount)
            _routineCounts.update { it + (routine to finalCount) }
            updateWeeklyRates()
            updateRoutineStreaks()
            com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
            pushLogToCloud(todayStr, routine, finalCount)
        } else {
            applyHistoryMutation(dateStr, routine, finalCount)
        }
        com.example.data.ActionLogger.log(prefs.context, "Definiu contagem da rotina '$routine' ($dateStr) para $finalCount")
    }

    fun refreshAllData() {
        checkAndResetRoutines()
        if (!repository.hasRoutineRoomStorage) {
            _routineComments.value = prefs.routineComments
            _routineHistory.value = prefs.routineHistory
            cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(_routineHistory.value)
        }
        _routines.value = prefs.routines
        updateRoutineCategoriesState()
        updateHistoryMap()
        updateRoutineCounts()
    }

    fun addRoutine(
        routine: String,
        isNegative: Boolean = false,
        dailyGoal: Int = 1,
        weeklyGoal: Int = 7,
        categoryId: String? = null
    ) {
        val trimmed = routine.trim()
        if (trimmed.isNotBlank() && !_routines.value.contains(trimmed)) {
            val newList = _routines.value + trimmed
            prefs.routines = newList
            _routines.value = newList
            prefs.setRoutineGoal(trimmed, dailyGoal)
            prefs.setRoutineWeeklyGoal(trimmed, weeklyGoal)
            prefs.setRoutineNegative(trimmed, isNegative)
            if (!categoryId.isNullOrBlank()) {
                prefs.setRoutineCategory(trimmed, categoryId)
            }
            prefs.getOrCreateRoutineId(trimmed)
            updateRoutineNegativeStatus()
            updateRoutineCounts()
            com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
            com.example.data.ActionLogger.log(prefs.context, "Criou a rotina '$trimmed'")
            pushRoutineToCloud(trimmed)
        }
    }

    fun setRoutineCategory(routine: String, categoryId: String) {
        prefs.setRoutineCategory(routine, categoryId)
        updateRoutineCategoriesState()
        com.example.data.ActionLogger.log(prefs.context, "Moveu a rotina '$routine' de categoria")
        pushRoutineToCloud(routine)
    }

    fun addRoutineCategory(name: String, colorKey: String = "lavender", iconKey: String = "star"): com.example.data.RoutineCategory? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        val slug = java.text.Normalizer.normalize(trimmed.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "categoria" }
        val existingIds = _routineCategories.value.map { it.id }.toSet()
        var uniqueId = slug
        var suffix = 2
        while (uniqueId in existingIds) {
            uniqueId = "${slug}_$suffix"
            suffix++
        }
        val newCategory = com.example.data.RoutineCategory(
            id = uniqueId,
            name = trimmed,
            colorKey = colorKey,
            iconKey = iconKey
        )
        val updated = _routineCategories.value + newCategory
        prefs.routineCategories = updated
        updateRoutineCategoriesState()
        com.example.data.ActionLogger.log(prefs.context, "Criou a categoria de rotina '$trimmed'")
        pushCategoryToCloud(newCategory, updated.lastIndex)
        return newCategory
    }

    fun updateRoutineCategory(category: com.example.data.RoutineCategory) {
        val trimmedName = category.name.trim()
        if (trimmedName.isBlank()) return
        val updatedCat = category.copy(name = trimmedName)
        val updated = _routineCategories.value.map {
            if (it.id == category.id) updatedCat else it
        }
        prefs.routineCategories = updated
        updateRoutineCategoriesState()
        com.example.data.ActionLogger.log(prefs.context, "Atualizou a categoria de rotina '$trimmedName'")
        val idx = updated.indexOfFirst { it.id == category.id }.coerceAtLeast(0)
        pushCategoryToCloud(updatedCat, idx)
    }

    fun deleteRoutineCategory(categoryId: String) {
        if (_routineCategories.value.size <= 1) return
        val name = _routineCategories.value.find { it.id == categoryId }?.name ?: categoryId
        prefs.removeRoutineCategory(categoryId)
        updateRoutineCategoriesState()
        com.example.data.ActionLogger.log(prefs.context, "Removeu a categoria de rotina '$name'")
        val repo = syncRepository
        if (repo != null && activeCloudUid != null && !isApplyingRemote) {
            viewModelScope.launch(Dispatchers.IO) {
                repo.deleteCategory(categoryId)
            }
            pushAllRoutinesOrderToCloud()
        }
    }

    fun reorderRoutineCategories(newOrder: List<com.example.data.RoutineCategory>) {
        if (newOrder.isEmpty()) return
        prefs.routineCategories = newOrder
        updateRoutineCategoriesState()
        com.example.data.ActionLogger.log(prefs.context, "Reordenou as categorias de rotina")
        pushAllCategoriesOrderToCloud()
    }

    fun renameRoutine(oldName: String, newName: String) {
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim()
        if (trimmedNew.isNotBlank() && trimmedNew != trimmedOld && !_routines.value.contains(trimmedNew)) {
            prefs.renameRoutineIdMapping(trimmedOld, trimmedNew)
            prefs.renameRoutine(trimmedOld, trimmedNew)
            _routines.value = prefs.routines
            val renamedHistory = _routineHistory.value.map { entry ->
                val parts = entry.split("|")
                if (parts.size >= 3 && parts[1] == trimmedOld) "${parts[0]}|$trimmedNew|${parts[2]}" else entry
            }.toSet()
            _routineHistory.value = renamedHistory
            cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(renamedHistory)
            _routineComments.value = _routineComments.value.mapKeys { (key, _) ->
                val parts = key.split("|")
                if (parts.size >= 2 && parts[1] == trimmedOld) "${parts[0]}|$trimmedNew" else key
            }
            if (repository.hasRoutineRoomStorage) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.renameRoutineInDb(trimmedOld, trimmedNew)
                }
            }
            updateRoutineCategoriesState()
            updateHistoryMap()
            updateRoutineCounts()
            com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
            com.example.data.ActionLogger.log(prefs.context, "Renomeou a rotina '$oldName' para '$newName'")
            pushRoutineToCloud(trimmedNew)
        }
    }

    fun removeRoutine(routine: String) {
        val removedId = prefs.routineIdMap[routine] ?: com.example.data.RoutineSyncIds.stableRoutineId(routine)
        prefs.removeRoutineIdMapping(routine)
        val newList = _routines.value - routine
        prefs.routines = newList
        _routines.value = newList
        val updatedMap = prefs.routineCategoryMap.toMutableMap()
        if (updatedMap.remove(routine) != null) {
            prefs.routineCategoryMap = updatedMap
        }
        val filteredHistory = _routineHistory.value.filterNot {
            val parts = it.split("|")
            parts.size >= 3 && parts[1] == routine
        }.toSet()
        _routineHistory.value = filteredHistory
        cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(filteredHistory)
        _routineComments.value = _routineComments.value.filterKeys { key ->
            key.substringAfter("|") != routine
        }
        if (repository.hasRoutineRoomStorage) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.deleteRoutineFromDb(routine)
            }
        }
        updateRoutineCounts()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Deletou a rotina '$routine'")
        val repo = syncRepository
        if (repo != null && activeCloudUid != null && !isApplyingRemote) {
            viewModelScope.launch(Dispatchers.IO) {
                repo.deleteRoutine(removedId)
            }
        }
    }

    fun reorderRoutines(newOrder: List<String>) {
        prefs.routines = newOrder
        _routines.value = newOrder
        updateRoutineCounts()
        com.example.widget.WidgetUpdater.updateRoutinesWidget(prefs.context)
        com.example.data.ActionLogger.log(prefs.context, "Reordenou a lista de rotinas")
        pushAllRoutinesOrderToCloud()
    }

    fun setDate(dateMillis: Long) {
        _uiState.update { it.copy(selectedDateMillis = dateMillis) }
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setTagFilter(tag: String) {
        _uiState.update { it.copy(selectedTag = tag) }
    }

    fun setShowAddTaskDialog(show: Boolean) {
        _uiState.update { it.copy(showAddTaskDialog = show) }
    }

    fun setTargetRoutine(routine: String?) {
        _uiState.update { it.copy(targetRoutine = routine) }
    }

    fun clearTargetRoutine() {
        _uiState.update { it.copy(targetRoutine = null) }
    }

    fun setRoutineComment(dateStr: String, routine: String, comment: String) {
        val key = "$dateStr|$routine"
        val updated = _routineComments.value.toMutableMap()
        if (comment.isBlank()) {
            updated.remove(key)
        } else {
            updated[key] = comment
        }
        _routineComments.value = updated
        if (repository.hasRoutineRoomStorage) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.upsertRoutineComment(dateStr, routine, comment)
            }
        } else {
            prefs.setRoutineComment(dateStr, routine, comment)
        }
        com.example.data.ActionLogger.log(prefs.context, "Adicionou um comentário na rotina '$routine'")
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale("pt", "BR")).format(java.util.Date())
        val count = if (dateStr == todayStr) {
            _routineCounts.value[routine] ?: prefs.getRoutineCount(routine)
        } else {
            cachedHistoryIndex.countsByDateAndRoutine["$dateStr|$routine"] ?: 0
        }
        pushLogToCloud(dateStr, routine, count, comment.trim())
    }

    fun toggleTheme() {
        val newTheme = !_isDarkMode.value
        prefs.isDarkMode = newTheme
        _isDarkMode.value = newTheme
    }

    fun addCategory(category: String) {
        if (category.isNotBlank() && !_categories.value.contains(category)) {
            val newList = _categories.value + category
            prefs.categories = newList
            _categories.value = newList
            viewModelScope.launch {
                repository.saveCategoriesToRoom(newList)
            }
            com.example.data.ActionLogger.log(prefs.context, "Criou a categoria '$category'")
        }
    }

    fun removeCategory(category: String) {
        val newList = _categories.value - category
        prefs.categories = newList
        _categories.value = newList
        if (_uiState.value.selectedTag == category) {
            setTagFilter("Todos")
        }
        viewModelScope.launch {
            repository.saveCategoriesToRoom(newList)
        }
        com.example.data.ActionLogger.log(prefs.context, "Deletou a categoria '$category'")
    }

    fun reorderCategories(newOrder: List<String>) {
        prefs.categories = newOrder
        _categories.value = newOrder
        viewModelScope.launch {
            repository.saveCategoriesToRoom(newOrder)
        }
        com.example.data.ActionLogger.log(prefs.context, "Reordenou a lista de categorias")
    }

    fun setEditingTask(task: Task?) {
        _uiState.update { it.copy(editingTask = task) }
    }

    fun openTaskFromNotification(taskId: Int, taskDateMillis: Long) {
        if (taskDateMillis > 0) {
            val calTask = Calendar.getInstance().apply { timeInMillis = taskDateMillis }
            val calNow = Calendar.getInstance()

            val isSameDay = calTask.get(Calendar.YEAR) == calNow.get(Calendar.YEAR) &&
                    calTask.get(Calendar.DAY_OF_YEAR) == calNow.get(Calendar.DAY_OF_YEAR)

            val dayOfWeek = calNow.get(Calendar.DAY_OF_WEEK)
            val daysToMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
            val startOfWeek = (calNow.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysToMonday)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val endOfWeek = (startOfWeek.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 7)
            }

            val isSameWeek = taskDateMillis >= startOfWeek.timeInMillis && taskDateMillis < endOfWeek.timeInMillis

            _uiState.update { state ->
                val targetMode = when {
                    isSameDay -> ViewMode.DAILY
                    isSameWeek -> ViewMode.WEEKLY
                    else -> ViewMode.DAILY
                }
                state.copy(
                    selectedDateMillis = taskDateMillis,
                    viewMode = targetMode
                )
            }
        }

        if (taskId != 0) {
            viewModelScope.launch {
                val existingTask = allTasks.value.find { it.id == taskId }
                if (existingTask != null) {
                    setEditingTask(existingTask)
                } else {
                    val matchingList = allTasks.firstOrNull { list -> list.any { it.id == taskId } }
                    matchingList?.find { it.id == taskId }?.let { found ->
                        setEditingTask(found)
                    }
                }
            }
        }
    }

    fun addTask(title: String, description: String, dateMillis: Long, recurrence: String, hasTime: Boolean, tag: String, isHighPriority: Boolean = false) {
        viewModelScope.launch {
            val limit = if (recurrence == "NONE") 1 else 10
            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
            val notificationHelper = com.example.notifications.NotificationHelper(prefs.context)
            for (i in 0 until limit) {
                val currentTaskDate = cal.timeInMillis
                val insertedId = repository.insert(Task(title = title, description = description, dateMillis = currentTaskDate, recurrence = recurrence, hasTime = hasTime, tag = tag, isHighPriority = isHighPriority))
                if (hasTime && _isNotificationsEnabled.value) {
                    val notifTime = currentTaskDate - (_reminderTimeframeMinutes.value * 60 * 1000L)
                    notificationHelper.scheduleTaskNotification(
                        insertedId.toInt(),
                        title,
                        description,
                        notifTime,
                        taskDateMillis = currentTaskDate
                    )
                }
                when (recurrence) {
                    "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                    "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                    "MONTHLY" -> cal.add(Calendar.MONTH, 1)
                }
            }
            com.example.data.ActionLogger.log(prefs.context, "Criou a tarefa '$title'")
        }
    }

    fun importTasks(tasks: List<Task>) {
        viewModelScope.launch {
            for (task in tasks) {
                repository.insert(task)
            }
            com.example.data.ActionLogger.log(prefs.context, "Importou tarefas (Cópia Local)")
        }
    }

    fun importData(result: com.example.data.ImportResult) {
        viewModelScope.launch {
            for (task in result.tasks) {
                repository.insert(task)
            }

            val backupData = com.example.data.PlannerDataBackup(
                categories = result.categories,
                routines = result.routines.map { it.name },
                routineCounts = result.routines.associate { it.name to it.count },
                routineGoals = result.routines.associate { it.name to it.goal },
                routineNegativeStatus = result.routines.associate { it.name to it.isNegative },
                routineHistory = result.historyEntries.toSet(),
                actionLogs = result.actionLogs
            )
            applyBackupData(backupData)
            com.example.data.ActionLogger.log(prefs.context, "Importou dados completos (Nuvem/Local)")
        }
    }

    fun applyBackupData(data: com.example.data.PlannerDataBackup) {
        viewModelScope.launch {
            if (data.categories.isNotEmpty()) {
                val newCategories = (_categories.value + data.categories).distinct().filter { it.isNotBlank() }
                prefs.categories = newCategories
                _categories.value = newCategories
                repository.saveCategoriesToRoom(newCategories)
            }

            if (data.routines.isNotEmpty()) {
                val newRoutines = (_routines.value + data.routines).distinct().filter { it.isNotBlank() }
                prefs.routines = newRoutines
                _routines.value = newRoutines
            }

            if (data.routineCategories.isNotEmpty()) {
                val mergedCategories = (_routineCategories.value + data.routineCategories)
                    .distinctBy { it.id }
                    .filter { it.name.isNotBlank() }
                if (mergedCategories.isNotEmpty()) {
                    prefs.routineCategories = mergedCategories
                }
            }

            if (data.routineCategoryMap.isNotEmpty()) {
                val mergedMap = prefs.routineCategoryMap.toMutableMap()
                data.routineCategoryMap.forEach { (routine, catId) ->
                    if (routine.isNotBlank() && catId.isNotBlank()) {
                        mergedMap[routine] = catId
                    }
                }
                prefs.routineCategoryMap = mergedMap
            }

            data.routineGoals.forEach { (routine, goal) ->
                prefs.setRoutineGoal(routine, goal)
            }
            data.routineNegativeStatus.forEach { (routine, isNeg) ->
                prefs.setRoutineNegative(routine, isNeg)
            }
            data.routineEligibleDays.forEach { (routine, days) ->
                if (days.isNotEmpty()) {
                    prefs.setRoutineEligibleDays(routine, days.toSet())
                }
            }

            data.routineCounts.forEach { (routine, count) ->
                if (count > 0) {
                    prefs.setRoutineCount(routine, count)
                }
            }

            if (data.routineHistory.isNotEmpty()) {
                val currentHistory = _routineHistory.value.toMutableSet()
                val entitiesToUpsert = mutableListOf<RoutineHistoryEntity>()
                data.routineHistory.forEach { entry ->
                    val parts = entry.split("|")
                    if (parts.size >= 3) {
                        val dateStr = parts[0].trim()
                        val routineName = parts[1]
                        val count = parts[2].toIntOrNull() ?: 0
                        if (dateStr.isNotEmpty() && routineName.isNotEmpty()) {
                            currentHistory.removeAll { it.startsWith("$dateStr|$routineName|") }
                            if (count > 0) {
                                currentHistory.add("$dateStr|$routineName|$count")
                                entitiesToUpsert.add(
                                    RoutineHistoryEntity(
                                        dateStr = dateStr,
                                        routineName = routineName,
                                        count = count
                                    )
                                )
                            }
                        }
                    }
                }
                _routineHistory.value = currentHistory
                cachedHistoryIndex = RoutineAnalytics.computeHistoryIndex(currentHistory)
                if (repository.hasRoutineRoomStorage) {
                    if (entitiesToUpsert.isNotEmpty()) {
                        repository.upsertAllRoutineHistory(entitiesToUpsert)
                    }
                } else {
                    prefs.routineHistory = currentHistory
                }
            }

            if (data.actionLogs.isNotBlank()) {
                try {
                    val file = java.io.File(prefs.context.filesDir, "action_logs.csv")
                    file.writeText(data.actionLogs, Charsets.UTF_8)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            checkAndResetRoutines()
            updateHistoryMap()
            updateRoutineCounts()
            updateRoutineGoals()
            updateRoutineNegativeStatus()
        }
    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            val isCompletedNow = !task.isCompleted
            val completedAt = if (isCompletedNow) System.currentTimeMillis() else null
            val updatedTask = task.copy(isCompleted = isCompletedNow, completedAtMillis = completedAt, isSynced = false)
            repository.update(updatedTask)
            
            val notificationHelper = com.example.notifications.NotificationHelper(prefs.context)
            if (isCompletedNow) {
                notificationHelper.cancelTaskNotification(task.id)
            } else if (updatedTask.hasTime && _isNotificationsEnabled.value) {
                val notifTime = updatedTask.dateMillis - (_reminderTimeframeMinutes.value * 60 * 1000L)
                notificationHelper.scheduleTaskNotification(
                    updatedTask.id,
                    updatedTask.title,
                    updatedTask.description,
                    notifTime,
                    taskDateMillis = updatedTask.dateMillis
                )
            }
            val logMsg = if (isCompletedNow) "Concluiu a tarefa '${task.title}'" else "Desmarcou a conclusão da tarefa '${task.title}'"
            com.example.data.ActionLogger.log(prefs.context, logMsg)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.update(task)
            val notificationHelper = com.example.notifications.NotificationHelper(prefs.context)
            if (task.hasTime && !task.isCompleted && _isNotificationsEnabled.value) {
                val notifTime = task.dateMillis - (_reminderTimeframeMinutes.value * 60 * 1000L)
                notificationHelper.scheduleTaskNotification(
                    task.id,
                    task.title,
                    task.description,
                    notifTime,
                    taskDateMillis = task.dateMillis
                )
            } else {
                notificationHelper.cancelTaskNotification(task.id)
            }
            com.example.data.ActionLogger.log(prefs.context, "Editou a tarefa '${task.title}'")
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.deleteById(task.id)
            com.example.notifications.NotificationHelper(prefs.context).cancelTaskNotification(task.id)
            com.example.data.ActionLogger.log(prefs.context, "Deletou a tarefa '${task.title}'")
        }
    }
    
    fun syncWithCloud() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            repository.syncWithCloud()
            _uiState.update { it.copy(isSyncing = false) }
        }
    }
    
    fun setSyncError(message: String) {
        _uiState.update { it.copy(isSyncing = false, syncMessage = message, isSyncError = true) }
    }

    fun syncWithGoogleDrive(context: android.content.Context, account: com.google.android.gms.auth.api.signin.GoogleSignInAccount, syncMode: com.example.data.SyncMode = com.example.data.SyncMode.TWO_WAY) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncMessage = "Conectando e sincronizando com o Google Drive...", isSyncError = false) }
            val localData = com.example.data.PlannerDataBackup(
                tasks = allTasks.value,
                categories = categories.value,
                routines = routines.value,
                routineCounts = routineCounts.value,
                routineGoals = routineGoals.value,
                routineNegativeStatus = routineNegativeStatus.value,
                routineEligibleDays = routineEligibleDays.value.mapValues { it.value.toList() },
                routineHistory = routineHistory.value,
                actionLogs = com.example.data.ActionLogger.getLogs(context),
                routineCategories = routineCategories.value,
                routineCategoryMap = routineCategoryMap.value
            )
            val result = repository.syncWithGoogleDrive(context, account, localData, syncMode)
            if (result.isSuccess && result.data != null) {
                applyBackupData(result.data)
                
                val logAction = when (syncMode) {
                    com.example.data.SyncMode.OVERWRITE_CLOUD -> "Exportou os dados para a nuvem (Sobrescreveu a Nuvem)"
                    com.example.data.SyncMode.OVERWRITE_LOCAL -> "Importou os dados da nuvem (Sobrescreveu Local)"
                    com.example.data.SyncMode.TWO_WAY -> "Sincronizou os dados em mão dupla com a nuvem"
                    com.example.data.SyncMode.CALENDAR_SYNC -> "Sincronizou com calendário"
                }
                com.example.data.ActionLogger.log(prefs.context, logAction)
                
                _uiState.update { it.copy(isSyncing = false, syncMessage = result.message, isSyncError = false) }
            } else {
                _uiState.update { it.copy(isSyncing = false, syncMessage = result.message, isSyncError = true) }
            }
        }
    }

    fun syncWithGoogleCalendar(context: android.content.Context, accountName: String) {
        _uiState.update { it.copy(isSyncing = true, syncMessage = "Analisando calendário...") }
        viewModelScope.launch {
            val localTasks = allTasks.value
            val helper = com.example.data.CalendarSyncHelper()
            val analysis = helper.analyzeSync(context, accountName, localTasks)
            
            if (analysis.isSuccess) {
                if (analysis.conflicts.isEmpty() && analysis.tasksToCreateInCalendar.isEmpty() && analysis.tasksToDeleteInApp.isEmpty()) {
                    _uiState.update { it.copy(isSyncing = false, syncMessage = "Calendário já está atualizado.", isSyncError = false) }
                } else {
                    // Show dialog
                    _uiState.update { it.copy(isSyncing = false, syncMessage = null, calendarSyncAnalysis = analysis) }
                }
            } else {
                _uiState.update { it.copy(isSyncing = false, syncMessage = analysis.message, isSyncError = true) }
            }
        }
    }
    
    fun applyCalendarSync(context: android.content.Context, accountName: String, analysis: com.example.data.SyncAnalysisResult) {
        _uiState.update { it.copy(isSyncing = true, syncMessage = "Sincronizando com calendário...", calendarSyncAnalysis = null) }
        viewModelScope.launch {
            // Delete locally if needed
            analysis.tasksToDeleteInApp.forEach { taskId ->
                repository.deleteById(taskId)
            }
            
            val helper = com.example.data.CalendarSyncHelper()
            val tasksToUpdate = analysis.tasksToUpdateInCalendar + analysis.conflicts.map { it.localTask }
            
            val success = helper.applySync(context, accountName, analysis.tasksToCreateInCalendar, tasksToUpdate)
            
            if (success) {
                com.example.data.ActionLogger.log(context, "Sincronizou com o Google Calendar")
                _uiState.update { it.copy(isSyncing = false, syncMessage = "Sincronização com calendário concluída!", isSyncError = false) }
            } else {
                _uiState.update { it.copy(isSyncing = false, syncMessage = "Erro ao sincronizar com calendário.", isSyncError = true) }
            }
        }
    }
    
    fun cancelCalendarSync() {
        _uiState.update { it.copy(calendarSyncAnalysis = null) }
    }
}
