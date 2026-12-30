package com.litecloner.core.model

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val existingCloneCount: Int = 0
)
