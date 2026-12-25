package com.example.data

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "routine_history",
    primaryKeys = ["dateStr", "routineName"],
    indices = [
        Index(value = ["dateStr"]),
        Index(value = ["routineName"])
    ]
)
data class RoutineHistoryEntity(
    val dateStr: String,
    val routineName: String,
    val count: Int
)

@Entity(
    tableName = "routine_comments",
    primaryKeys = ["dateStr", "routineName"],
    indices = [
        Index(value = ["dateStr"]),
        Index(value = ["routineName"])
    ]
)
data class RoutineCommentEntity(
    val dateStr: String,
    val routineName: String,
    val comment: String
)
