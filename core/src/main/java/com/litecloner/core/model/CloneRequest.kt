package com.litecloner.core.model

data class CloneRequest(
    val originalPackageName: String,
    val originalAppName: String,
    val desiredDisplayLabel: String,
    val instanceIndex: Int,
    val mode: CloneMode,
    val customPackageSuffix: String? = null,
    val sourceApkUri: String? = null
)
