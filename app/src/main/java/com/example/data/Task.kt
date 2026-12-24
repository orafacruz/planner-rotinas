package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val dateMillis: Long,
    val hasTime: Boolean = true,
    val isCompleted: Boolean = false,
    val isSynced: Boolean = false,
    val recurrence: String = "NONE",
    val tag: String = "Geral",
    val isHighPriority: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)
