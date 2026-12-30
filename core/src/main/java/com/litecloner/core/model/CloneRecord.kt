package com.litecloner.core.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clones",
    indices = [
        Index(value = ["originalPackageName"]),
        Index(value = ["mode"])
    ]
)
data class CloneRecord(
    @PrimaryKey
    val cloneId: String,
    val originalPackageName: String,
    val originalAppName: String,
    val instanceIndex: Int,
    val displayLabel: String,
    val mode: CloneMode,
    val status: CloneStatus,
    val targetPackageName: String? = null,
    val signingKeyAlias: String? = null,
    val virtualUserId: Int? = null,
    val androidId: String? = null,
    val userProfileSerial: Long? = null,
    val lastError: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
