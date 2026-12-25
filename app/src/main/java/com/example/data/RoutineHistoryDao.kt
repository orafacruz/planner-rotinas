package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineHistoryDao {
    @Query("SELECT * FROM routine_history ORDER BY dateStr ASC")
    fun observeAllHistory(): Flow<List<RoutineHistoryEntity>>

    @Query("SELECT * FROM routine_history ORDER BY dateStr ASC")
    suspend fun getAllHistoryOnce(): List<RoutineHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: RoutineHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllHistory(entries: List<RoutineHistoryEntity>)

    @Query("DELETE FROM routine_history WHERE dateStr = :dateStr AND routineName = :routineName")
    suspend fun deleteHistory(dateStr: String, routineName: String)

    @Query("UPDATE OR REPLACE routine_history SET routineName = :newName WHERE routineName = :oldName")
    suspend fun renameRoutineInHistory(oldName: String, newName: String)

    @Query("DELETE FROM routine_history WHERE routineName = :routineName")
    suspend fun deleteHistoryForRoutine(routineName: String)

    @Query("SELECT * FROM routine_comments ORDER BY dateStr DESC")
    fun observeAllComments(): Flow<List<RoutineCommentEntity>>

    @Query("SELECT * FROM routine_comments ORDER BY dateStr DESC")
    suspend fun getAllCommentsOnce(): List<RoutineCommentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComment(entry: RoutineCommentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllComments(entries: List<RoutineCommentEntity>)

    @Query("DELETE FROM routine_comments WHERE dateStr = :dateStr AND routineName = :routineName")
    suspend fun deleteComment(dateStr: String, routineName: String)

    @Query("UPDATE OR REPLACE routine_comments SET routineName = :newName WHERE routineName = :oldName")
    suspend fun renameRoutineInComments(oldName: String, newName: String)

    @Query("DELETE FROM routine_comments WHERE routineName = :routineName")
    suspend fun deleteCommentsForRoutine(routineName: String)
}
