package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class RemoteSnapshot<T>(
    val items: List<T>,
    val isFromCache: Boolean
)

class RoutineSyncRepository(context: Context) {
    private val appContext = context.applicationContext
    private val databaseId = appContext.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private val knownCategoryIds = mutableSetOf<String>()
    private val knownRoutineIds = mutableSetOf<String>()
    private val knownLogIds = mutableSetOf<String>()

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário não autenticado no Google.")
    }

    private fun categoriesRef(uid: String) =
        db.collection("users").document(uid).collection("routine_categories")

    private fun routinesRef(uid: String) =
        db.collection("users").document(uid).collection("routines")

    private fun logsRef(uid: String) =
        db.collection("users").document(uid).collection("routine_logs")

    fun observeCategories(uid: String): Flow<RemoteSnapshot<SyncedRoutineCategory>> {
        val path = "users/$uid/routine_categories"
        return categoriesRef(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot: QuerySnapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SyncedRoutineCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedBy { it.order }
                synchronized(knownCategoryIds) {
                    knownCategoryIds.clear()
                    list.forEach { if (it.id.isNotBlank()) knownCategoryIds.add(it.id) }
                }
                RemoteSnapshot(items = list, isFromCache = snapshot.metadata.isFromCache)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e.cause is CancellationException) throw e.cause as CancellationException
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
    }

    fun observeRoutines(uid: String): Flow<RemoteSnapshot<SyncedRoutine>> {
        val path = "users/$uid/routines"
        return routinesRef(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot: QuerySnapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SyncedRoutine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedBy { it.order }
                synchronized(knownRoutineIds) {
                    knownRoutineIds.clear()
                    list.forEach { if (it.id.isNotBlank()) knownRoutineIds.add(it.id) }
                }
                RemoteSnapshot(items = list, isFromCache = snapshot.metadata.isFromCache)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e.cause is CancellationException) throw e.cause as CancellationException
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
    }

    fun observeLogs(uid: String): Flow<RemoteSnapshot<SyncedRoutineLog>> {
        val path = "users/$uid/routine_logs"
        return logsRef(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot: QuerySnapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SyncedRoutineLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                synchronized(knownLogIds) {
                    knownLogIds.clear()
                    list.forEach { if (it.id.isNotBlank()) knownLogIds.add(it.id) }
                }
                RemoteSnapshot(items = list, isFromCache = snapshot.metadata.isFromCache)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e.cause is CancellationException) throw e.cause as CancellationException
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
                throw e
            }
    }

    suspend fun upsertCategory(category: RoutineCategory, order: Int): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = RoutineSyncIds.sanitizeCategoryId(category.id)
        val path = "users/$uid/routine_categories/$docId"
        val cleanName = category.name.trim().take(60).ifEmpty { "Categoria" }
        val cleanColor = RoutineSyncIds.sanitizeColorKey(category.colorKey)
        val cleanIcon = category.iconKey.trim().take(40).ifEmpty { "star" }
        val safeOrder = order.coerceIn(0, 10000)

        return try {
            val docRef = categoriesRef(uid).document(docId)
            val exists = synchronized(knownCategoryIds) { docId in knownCategoryIds }
            if (exists) {
                try {
                    docRef.update(
                        mapOf(
                            "name" to cleanName,
                            "colorKey" to cleanColor,
                            "iconKey" to cleanIcon,
                            "order" to safeOrder,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (updateErr: FirebaseFirestoreException) {
                    if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createCategoryPayload(uid, cleanName, cleanColor, cleanIcon, safeOrder)).await()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(createCategoryPayload(uid, cleanName, cleanColor, cleanIcon, safeOrder)).await()
                synchronized(knownCategoryIds) { knownCategoryIds.add(docId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    private fun createCategoryPayload(
        uid: String,
        name: String,
        colorKey: String,
        iconKey: String,
        order: Int
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name,
        "colorKey" to colorKey,
        "iconKey" to iconKey,
        "order" to order,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = RoutineSyncIds.sanitizeCategoryId(categoryId)
        val path = "users/$uid/routine_categories/$docId"
        return try {
            categoriesRef(uid).document(docId).delete().await()
            synchronized(knownCategoryIds) { knownCategoryIds.remove(docId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path))
        }
    }

    suspend fun upsertRoutine(
        routineId: String,
        name: String,
        dailyGoal: Int,
        weeklyGoal: Int,
        negative: Boolean,
        eligibleDays: Set<Int>,
        categoryId: String,
        order: Int
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docId = routineId.ifBlank { RoutineSyncIds.stableRoutineId(name) }
        val path = "users/$uid/routines/$docId"
        val cleanName = name.trim().take(120).ifEmpty { "Rotina" }
        val cleanDaily = dailyGoal.coerceIn(0, 999)
        val cleanWeekly = weeklyGoal.coerceIn(1, 7)
        val cleanDays = eligibleDays.filter { it in 1..7 }.sorted().ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
        val cleanCatId = RoutineSyncIds.sanitizeCategoryId(categoryId)
        val safeOrder = order.coerceIn(0, 10000)

        return try {
            val docRef = routinesRef(uid).document(docId)
            val exists = synchronized(knownRoutineIds) { docId in knownRoutineIds }
            if (exists) {
                try {
                    docRef.update(
                        mapOf(
                            "name" to cleanName,
                            "dailyGoal" to cleanDaily,
                            "weeklyGoal" to cleanWeekly,
                            "negative" to negative,
                            "eligibleDays" to cleanDays,
                            "categoryId" to cleanCatId,
                            "order" to safeOrder,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (updateErr: FirebaseFirestoreException) {
                    if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createRoutinePayload(uid, cleanName, cleanDaily, cleanWeekly, negative, cleanDays, cleanCatId, safeOrder)).await()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(createRoutinePayload(uid, cleanName, cleanDaily, cleanWeekly, negative, cleanDays, cleanCatId, safeOrder)).await()
                synchronized(knownRoutineIds) { knownRoutineIds.add(docId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    private fun createRoutinePayload(
        uid: String,
        name: String,
        dailyGoal: Int,
        weeklyGoal: Int,
        negative: Boolean,
        eligibleDays: List<Int>,
        categoryId: String,
        order: Int
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name,
        "dailyGoal" to dailyGoal,
        "weeklyGoal" to weeklyGoal,
        "negative" to negative,
        "eligibleDays" to eligibleDays,
        "categoryId" to categoryId,
        "order" to order,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun deleteRoutine(routineId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/routines/$routineId"
        return try {
            routinesRef(uid).document(routineId).delete().await()
            synchronized(knownRoutineIds) { knownRoutineIds.remove(routineId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path))
        }
    }

    suspend fun upsertLog(
        dateStr: String,
        routineId: String,
        routineName: String,
        count: Int,
        comment: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (!dateStr.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
            return Result.failure(IllegalArgumentException("Data inválida para sincronização: $dateStr"))
        }
        val docId = RoutineSyncIds.logDocId(dateStr, routineId)
        val path = "users/$uid/routine_logs/$docId"
        val cleanName = routineName.trim().take(120).ifEmpty { "Rotina" }
        val cleanCount = count.coerceIn(0, 9999)
        val cleanComment = comment.take(2000)

        return try {
            val docRef = logsRef(uid).document(docId)
            val exists = synchronized(knownLogIds) { docId in knownLogIds }
            if (exists) {
                try {
                    docRef.update(
                        mapOf(
                            "routineName" to cleanName,
                            "count" to cleanCount,
                            "comment" to cleanComment,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (updateErr: FirebaseFirestoreException) {
                    if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createLogPayload(uid, dateStr, routineId, cleanName, cleanCount, cleanComment)).await()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(createLogPayload(uid, dateStr, routineId, cleanName, cleanCount, cleanComment)).await()
                synchronized(knownLogIds) { knownLogIds.add(docId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    private fun createLogPayload(
        uid: String,
        dateStr: String,
        routineId: String,
        routineName: String,
        count: Int,
        comment: String
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "dateStr" to dateStr,
        "routineId" to routineId,
        "routineName" to routineName,
        "count" to count,
        "comment" to comment,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun seedCloudFromLocalIfEmpty(
        uid: String,
        categories: List<RoutineCategory>,
        routines: List<String>,
        routineIdResolver: (String) -> String,
        goals: Map<String, Int>,
        weeklyGoals: Map<String, Int>,
        negativeMap: Map<String, Boolean>,
        eligibleDaysMap: Map<String, Set<Int>>,
        categoryMap: Map<String, String>,
        todayStr: String,
        todayCounts: Map<String, Int>,
        historyEntries: Set<String>,
        comments: Map<String, String>
    ): Result<Boolean> {
        return try {
            val existingRoutines = routinesRef(uid).limit(1).get().await()
            val existingCategories = categoriesRef(uid).limit(1).get().await()
            if (!existingRoutines.isEmpty || !existingCategories.isEmpty) {
                return Result.success(false)
            }

            categories.forEachIndexed { index, cat ->
                upsertCategory(cat, index).getOrThrow()
            }
            val fallbackCatId = categories.firstOrNull()?.id ?: RoutineCategory.ID_HEALTH
            val idByName = mutableMapOf<String, String>()
            routines.forEachIndexed { index, routineName ->
                val rid = routineIdResolver(routineName)
                idByName[routineName] = rid
                upsertRoutine(
                    routineId = rid,
                    name = routineName,
                    dailyGoal = goals[routineName] ?: 1,
                    weeklyGoal = weeklyGoals[routineName] ?: 7,
                    negative = negativeMap[routineName] ?: false,
                    eligibleDays = eligibleDaysMap[routineName] ?: setOf(1, 2, 3, 4, 5, 6, 7),
                    categoryId = categoryMap[routineName] ?: fallbackCatId,
                    order = index
                ).getOrThrow()
            }

            // Collect all (dateStr, routineName) -> (count, comment) to avoid duplicate writes
            val logsToPush = linkedMapOf<Pair<String, String>, Pair<Int, String>>()
            historyEntries.forEach { entry ->
                val parts = entry.split("|")
                if (parts.size >= 3) {
                    val dateStr = parts[0].trim()
                    val rName = parts[1]
                    val count = parts[2].toIntOrNull() ?: 0
                    if (rName in idByName && dateStr.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
                        val existingComment = comments["$dateStr|$rName"] ?: ""
                        logsToPush[dateStr to rName] = count to existingComment
                    }
                }
            }
            comments.forEach { (key, comment) ->
                val parts = key.split("|")
                if (parts.size >= 2 && comment.isNotBlank()) {
                    val dateStr = parts[0].trim()
                    val rName = parts[1]
                    if (rName in idByName && dateStr.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
                        val prevCount = logsToPush[dateStr to rName]?.first ?: 0
                        logsToPush[dateStr to rName] = prevCount to comment
                    }
                }
            }
            todayCounts.forEach { (rName, count) ->
                if (rName in idByName && (count > 0 || !comments["$todayStr|$rName"].isNullOrBlank())) {
                    logsToPush[todayStr to rName] = count to (comments["$todayStr|$rName"] ?: "")
                }
            }

            // Upload logs in parallel-free safe batches (Firestore offline queue handles gracefully)
            logsToPush.forEach { (dateAndName, countAndComment) ->
                val (dateStr, rName) = dateAndName
                val (count, comment) = countAndComment
                val rid = idByName[rName] ?: return@forEach
                upsertLog(dateStr, rid, rName, count, comment).onFailure { err ->
                    Log.w("FirestoreSync", "Skipping log seed for $dateStr/$rName: ${err.message}")
                }
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid"))
        }
    }

    fun clearKnownIds() {
        synchronized(knownCategoryIds) { knownCategoryIds.clear() }
        synchronized(knownRoutineIds) { knownRoutineIds.clear() }
        synchronized(knownLogIds) { knownLogIds.clear() }
    }
}
