package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class TaskRepository(
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao? = null
) {
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    val allCategoriesFromDb: Flow<List<CategoryEntity>>? = categoryDao?.getAllCategories()

    suspend fun saveCategoriesToRoom(categories: List<String>) {
        categoryDao?.let { dao ->
            dao.deleteAll()
            val entities = categories.mapIndexed { index, name ->
                CategoryEntity(name = name, position = index)
            }
            dao.insertAll(entities)
        }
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
        // Fallback or mock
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
            // When overwriting local or merging, we want to clear local data first if it's OVERWRITE_LOCAL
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
