package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class TaskRepository(
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao? = null,
    private val routineHistoryDao: RoutineHistoryDao? = null
) {
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    val allCategoriesFromDb: Flow<List<CategoryEntity>>? = categoryDao?.getAllCategories()
    val allRoutineHistory: Flow<List<RoutineHistoryEntity>> =
        routineHistoryDao?.observeAllHistory() ?: emptyFlow()
    val allRoutineComments: Flow<List<RoutineCommentEntity>> =
        routineHistoryDao?.observeAllComments() ?: emptyFlow()

    val hasRoutineRoomStorage: Boolean
        get() = routineHistoryDao != null

    suspend fun saveCategoriesToRoom(categories: List<String>) {
        categoryDao?.let { dao ->
            dao.deleteAll()
            val entities = categories.mapIndexed { index, name ->
                CategoryEntity(name = name, position = index)
            }
            dao.insertAll(entities)
        }
    }

    suspend fun upsertRoutineHistory(dateStr: String, routineName: String, count: Int) {
        val dao = routineHistoryDao ?: return
        if (count > 0) {
            dao.upsertHistory(RoutineHistoryEntity(dateStr, routineName, count))
        } else {
            dao.deleteHistory(dateStr, routineName)
        }
    }

    suspend fun upsertAllRoutineHistory(entries: List<RoutineHistoryEntity>) {
        val dao = routineHistoryDao ?: return
        if (entries.isNotEmpty()) {
            dao.upsertAllHistory(entries)
        }
    }

    suspend fun upsertRoutineComment(dateStr: String, routineName: String, comment: String) {
        val dao = routineHistoryDao ?: return
        if (comment.isBlank()) {
            dao.deleteComment(dateStr, routineName)
        } else {
            dao.upsertComment(RoutineCommentEntity(dateStr, routineName, comment))
        }
    }

    suspend fun upsertAllRoutineComments(entries: List<RoutineCommentEntity>) {
        val dao = routineHistoryDao ?: return
        if (entries.isNotEmpty()) {
            dao.upsertAllComments(entries)
        }
    }

    suspend fun renameRoutineInDb(oldName: String, newName: String) {
        val dao = routineHistoryDao ?: return
        dao.renameRoutineInHistory(oldName, newName)
        dao.renameRoutineInComments(oldName, newName)
    }

    suspend fun deleteRoutineFromDb(routineName: String) {
        val dao = routineHistoryDao ?: return
        dao.deleteHistoryForRoutine(routineName)
        dao.deleteCommentsForRoutine(routineName)
    }

    fun getTasksForDay(startOfDay: Long, endOfDay: Long): Flow<List<Task>> {
        return taskDao.getTasksForDay(startOfDay, endOfDay)
    }

    suspend fun insert(task: Task): Long {
        return taskDao.insertTask(task)
    }

    suspend fun update(task: Task) {
        taskDao.updateTask(task)
    }

    suspend fun deleteById(id: Int) {
        taskDao.deleteTaskById(id)
    }

    suspend fun syncWithCloud() {
        kotlinx.coroutines.delay(1500)
        taskDao.syncTasks()
    }

    suspend fun syncWithGoogleDrive(
        context: android.content.Context,
        account: com.google.android.gms.auth.api.signin.GoogleSignInAccount,
        localData: PlannerDataBackup,
        syncMode: SyncMode = SyncMode.TWO_WAY
    ): DriveSyncResult {
        val helper = DriveSyncHelper(context)
        val result = helper.syncData(account, localData, syncMode)
        if (result.isSuccess && result.data != null) {
            if (syncMode == SyncMode.OVERWRITE_LOCAL) {
                taskDao.deleteAllTasks()
            }
            result.data.tasks.forEach { taskDao.insertTask(it) }
            if (result.data.categories.isNotEmpty()) {
                saveCategoriesToRoom(result.data.categories)
            }
        }
        return result
    }
}
