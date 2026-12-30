package com.litecloner.engine.virtual

import android.content.Context
import com.litecloner.core.common.IdGenerator
import com.litecloner.core.database.CloneDao
import com.litecloner.core.engine.CloneEngine
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import com.litecloner.core.model.CloneRequest
import com.litecloner.core.model.CloneStatus
import com.litecloner.core.platform.AndroidDeviceEnvironmentInspector
import com.litecloner.core.platform.CapabilityEngine
import com.litecloner.core.result.AppResult
import com.litecloner.core.result.CapabilityResult
import com.litecloner.core.result.CapabilityStatus
import com.litecloner.core.result.CloneOperationEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration
import top.niunaijun.blackbox.fake.service.VirtualAndroidIdStore
import java.util.UUID

/**
 * Mode A (Virtual) engine backed by audited Apache 2.0 BlackBox core (:Bcore).
 * AntiDetection.cpp and VirtualSpoof.cpp were removed during audit.
 * Each clone gets its own isolated virtualUserId and random 16-hex ANDROID_ID.
 */
class VirtualEngine(
    context: Context,
    private val cloneDao: CloneDao,
    private val capabilityEngine: CapabilityEngine,
    private val environmentInspector: AndroidDeviceEnvironmentInspector
) : CloneEngine {
    private val appContext = context.applicationContext

    override val mode: CloneMode = CloneMode.VIRTUAL

    override suspend fun isSupported(targetPackageName: String?): CapabilityResult =
        withContext(Dispatchers.IO) {
            val snapshot = environmentInspector.inspect(virtualEngineImplemented = true)
            capabilityEngine.evaluate(
                mode = CloneMode.VIRTUAL,
                snapshot = snapshot,
                existingClonesInModeForPackage = if (targetPackageName != null) {
                    cloneDao.countForPackageAndMode(targetPackageName, CloneMode.VIRTUAL)
                } else {
                    0
                }
            )
        }

    override fun create(request: CloneRequest): Flow<CloneOperationEvent> = flow {
        emit(CloneOperationEvent.Progress(10, "Checking virtual runtime capability…"))
        val capability = isSupported(request.originalPackageName)
        if (capability.status == CapabilityStatus.NOT_SUPPORTED ||
            capability.status == CapabilityStatus.REQUIRES_CONFIGURATION ||
            capability.status == CapabilityStatus.FAILED
        ) {
            emit(CloneOperationEvent.Failed("${capability.summary}: ${capability.details}"))
            return@flow
        }

        val core = BlackBoxCore.get()
        val virtualUserId = allocateNextVirtualUserId(request.originalPackageName)
        val androidIdHex = IdGenerator.generateAndroidIdHex()

        emit(CloneOperationEvent.Progress(35, "Preparing virtual slot #$virtualUserId…"))
        VirtualAndroidIdStore.setAndroidId(virtualUserId, androidIdHex)

        emit(CloneOperationEvent.Progress(65, "Installing ${request.originalAppName} into virtual engine…"))
        val installResult = runCatching {
            core.installPackageAsUser(request.originalPackageName, virtualUserId)
        }.getOrElse { error ->
            emit(
                CloneOperationEvent.Failed(
                    "Virtual install failed for ${request.originalAppName}: ${error.message ?: "unknown error"}",
                    error
                )
            )
            return@flow
        }

        if (!installResult.success) {
            emit(
                CloneOperationEvent.Failed(
                    "Not supported: ${installResult.msg ?: "Virtual engine declined ${request.originalAppName}."}"
                )
            )
            return@flow
        }

        val now = System.currentTimeMillis()
        val cloneId = UUID.randomUUID().toString()
        val record = CloneRecord(
            cloneId = cloneId,
            originalPackageName = request.originalPackageName,
            originalAppName = request.originalAppName,
            instanceIndex = request.instanceIndex,
            displayLabel = request.desiredDisplayLabel,
            mode = CloneMode.VIRTUAL,
            status = CloneStatus.INSTALLED,
            targetPackageName = request.originalPackageName,
            virtualUserId = virtualUserId,
            androidId = androidIdHex,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        cloneDao.upsert(record)
        emit(CloneOperationEvent.Progress(100, "Installed in virtual slot #$virtualUserId."))
        emit(
            CloneOperationEvent.Completed(
                cloneId = cloneId,
                message = "${request.desiredDisplayLabel} is ready in Mode A (Virtual slot #$virtualUserId).\nANDROID_ID: $androidIdHex"
            )
        )
    }.flowOn(Dispatchers.IO)

    override suspend fun launch(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")
        val userId = record.virtualUserId
            ?: return@withContext AppResult.Error("Missing virtual user slot for ${record.displayLabel}.")

        record.androidId?.let { VirtualAndroidIdStore.setAndroidId(userId, it) }

        val core = BlackBoxCore.get()
        // Wait briefly for :blackbox service binder if LiteCloner was cold-started via Home shortcut
        var ready = false
        for (attempt in 0 until 20) {
            ready = runCatching { core.isInstalled(record.originalPackageName, userId) }.getOrDefault(false)
            if (ready) break
            kotlinx.coroutines.delay(150L)
        }
        if (!ready) {
            // One final attempt in case package metadata was still warming up
            kotlinx.coroutines.delay(250L)
        }

        val launched = runCatching {
            core.launchApk(record.originalPackageName, userId)
        }.getOrElse { error ->
            return@withContext AppResult.Error(
                "Virtual launch failed: ${error.message ?: "unknown error"}",
                error
            )
        }

        if (launched) {
            AppResult.Success(Unit)
        } else {
            AppResult.Error("Not supported: ${record.displayLabel} refused to start in Virtual mode.")
        }
    }

    override suspend fun delete(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")
        val userId = record.virtualUserId
        if (userId != null) {
            runCatching {
                BlackBoxCore.get().stopPackage(record.originalPackageName, userId)
                BlackBoxCore.get().uninstallPackageAsUser(record.originalPackageName, userId)
                VirtualAndroidIdStore.clear(userId)
            }
        }
        // Original host app and its data are never touched.
        cloneDao.deleteById(record.cloneId)
        AppResult.Success(Unit)
    }

    override fun list(): Flow<List<CloneRecord>> = cloneDao.observeByMode(CloneMode.VIRTUAL)

    /**
     * Generates a brand-new 16-hex ANDROID_ID for a virtual clone, persists it in Room,
     * and applies it to the virtual runtime immediately.
     */
    suspend fun regenerateAndroidId(cloneId: String): AppResult<String> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")
        val userId = record.virtualUserId
            ?: return@withContext AppResult.Error("Missing virtual user slot.")

        val newId = IdGenerator.generateAndroidIdHex()
        VirtualAndroidIdStore.setAndroidId(userId, newId)
        cloneDao.update(
            record.copy(
                androidId = newId,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        runCatching {
            BlackBoxCore.get().stopPackage(record.originalPackageName, userId)
        }
        AppResult.Success(newId)
    }

    private suspend fun allocateNextVirtualUserId(packageName: String): Int {
        val core = BlackBoxCore.get()
        var candidate = 1
        while (candidate < 100) {
            val installedInCore = runCatching { core.isInstalled(packageName, candidate) }
                .getOrDefault(false)
            if (!installedInCore) return candidate
            candidate++
        }
        return candidate
    }

    companion object {
        fun attachBaseContext(context: Context) {
            runCatching {
                BlackBoxCore.get().doAttachBaseContext(context, object : ClientConfiguration() {
                    override fun getHostPackageName(): String = context.packageName
                    override fun isEnableDaemonService(): Boolean = false
                })
            }
        }

        fun onApplicationCreate() {
            runCatching {
                BlackBoxCore.get().doCreate()
            }
        }
    }
}
