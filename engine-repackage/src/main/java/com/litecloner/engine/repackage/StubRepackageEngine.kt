package com.litecloner.engine.repackage

import com.litecloner.core.engine.CloneEngine
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import com.litecloner.core.model.CloneRequest
import com.litecloner.core.result.AppResult
import com.litecloner.core.result.CapabilityResult
import com.litecloner.core.result.CapabilityStatus
import com.litecloner.core.result.CloneOperationEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

class StubRepackageEngine : CloneEngine {
    override val mode: CloneMode = CloneMode.REPACKAGE

    override suspend fun isSupported(targetPackageName: String?): CapabilityResult {
        return CapabilityResult(
            status = CapabilityStatus.NOT_SUPPORTED,
            mode = mode,
            summary = "Not supported yet",
            details = "Repackage engine will be implemented in Phase 4."
        )
    }

    override fun create(request: CloneRequest): Flow<CloneOperationEvent> = flowOf(
        CloneOperationEvent.Failed("Not supported yet: Repackage engine is scheduled for Phase 4.")
    )

    override suspend fun launch(cloneId: String): AppResult<Unit> =
        AppResult.Error("Not supported yet: Repackage engine is scheduled for Phase 4.")

    override suspend fun delete(cloneId: String): AppResult<Unit> =
        AppResult.Error("Not supported yet: Repackage engine is scheduled for Phase 4.")

    override fun list(): Flow<List<CloneRecord>> = emptyFlow()
}
