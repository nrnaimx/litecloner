package com.litecloner.core.engine

import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import com.litecloner.core.model.CloneRequest
import com.litecloner.core.result.AppResult
import com.litecloner.core.result.CapabilityResult
import com.litecloner.core.result.CloneOperationEvent
import kotlinx.coroutines.flow.Flow

interface CloneEngine {
    val mode: CloneMode

    suspend fun isSupported(targetPackageName: String? = null): CapabilityResult

    fun create(request: CloneRequest): Flow<CloneOperationEvent>

    suspend fun launch(cloneId: String): AppResult<Unit>

    suspend fun delete(cloneId: String): AppResult<Unit>

    fun list(): Flow<List<CloneRecord>>
}
