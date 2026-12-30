package com.litecloner.engine.workprofile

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

class StubWorkProfileEngine : CloneEngine {
    override val mode: CloneMode = CloneMode.WORK_PROFILE

    override suspend fun isSupported(targetPackageName: String?): CapabilityResult {
        return CapabilityResult(
            status = CapabilityStatus.NOT_SUPPORTED,
            mode = mode,
            summary = "Not supported yet",
            details = "Work Profile engine will be implemented in Phase 3."
        )
    }

    override fun create(request: CloneRequest): Flow<CloneOperationEvent> = flowOf(
        CloneOperationEvent.Failed("Not supported yet: Work Profile engine is scheduled for Phase 3.")
    )

    override suspend fun launch(cloneId: String): AppResult<Unit> =
        AppResult.Error("Not supported yet: Work Profile engine is scheduled for Phase 3.")

    override suspend fun delete(cloneId: String): AppResult<Unit> =
        AppResult.Error("Not supported yet: Work Profile engine is scheduled for Phase 3.")

    override fun list(): Flow<List<CloneRecord>> = emptyFlow()
}
