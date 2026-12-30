package com.litecloner.core.result

import com.litecloner.core.model.CloneMode

enum class CapabilityStatus {
    SUPPORTED,
    SUPPORTED_WITH_USER_ACTION,
    NOT_SUPPORTED,
    REQUIRES_CONFIGURATION,
    FAILED
}

data class CapabilityResult(
    val status: CapabilityStatus,
    val mode: CloneMode,
    val summary: String,
    val details: String,
    val suggestedAlternatives: List<CloneMode> = emptyList()
)

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : AppResult<Nothing>
}

sealed interface CloneOperationEvent {
    data class Progress(val percent: Int, val message: String) : CloneOperationEvent
    data class PendingUserAction(val message: String) : CloneOperationEvent
    data class Completed(val cloneId: String, val message: String) : CloneOperationEvent
    data class Failed(val message: String, val cause: Throwable? = null) : CloneOperationEvent
}
