package com.litecloner.core.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "activity_logs")
data class ActivityLogEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cloneId: String? = null,
    val mode: CloneMode? = null,
    val action: String,
    val outcome: String,
    val message: String,
    val timestampEpochMs: Long
)
