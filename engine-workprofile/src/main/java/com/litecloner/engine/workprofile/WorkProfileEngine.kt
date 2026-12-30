package com.litecloner.engine.workprofile

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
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
import java.util.UUID

class WorkProfileEngine(
    context: Context,
    private val cloneDao: CloneDao,
    private val capabilityEngine: CapabilityEngine,
    private val environmentInspector: AndroidDeviceEnvironmentInspector
) : CloneEngine {
    private val appContext = context.applicationContext

    override val mode: CloneMode = CloneMode.WORK_PROFILE

    override suspend fun isSupported(targetPackageName: String?): CapabilityResult =
        withContext(Dispatchers.IO) {
            val existingInMode = if (targetPackageName != null) {
                cloneDao.countForPackageAndMode(targetPackageName, CloneMode.WORK_PROFILE)
            } else {
                0
            }
            val snapshot = environmentInspector.inspect(workProfileEngineImplemented = true)
            capabilityEngine.evaluate(
                mode = CloneMode.WORK_PROFILE,
                snapshot = snapshot,
                existingClonesInModeForPackage = existingInMode
            )
        }

    fun buildProvisioningIntent(): Intent {
        val admin = LiteClonerDeviceAdminReceiver.componentName(appContext)
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
        }
    }

    override fun create(request: CloneRequest): Flow<CloneOperationEvent> = flow {
        emit(CloneOperationEvent.Progress(10, "Checking Work Profile capability…"))
        val capability = isSupported(request.originalPackageName)

        when (capability.status) {
            CapabilityStatus.NOT_SUPPORTED,
            CapabilityStatus.REQUIRES_CONFIGURATION,
            CapabilityStatus.FAILED -> {
                val alternatives = if (capability.suggestedAlternatives.isNotEmpty()) {
                    " Try: ${capability.suggestedAlternatives.joinToString(", ") { it.displayName }}."
                } else {
                    ""
                }
                emit(CloneOperationEvent.Failed("${capability.summary}: ${capability.details}$alternatives"))
                return@flow
            }

            CapabilityStatus.SUPPORTED_WITH_USER_ACTION -> {
                emit(CloneOperationEvent.PendingUserAction(capability.details))
                return@flow
            }

            CapabilityStatus.SUPPORTED -> Unit
        }

        val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
        if (dpm == null || userManager == null) {
            emit(CloneOperationEvent.Failed("DevicePolicyManager or UserManager is unavailable on this device."))
            return@flow
        }

        emit(CloneOperationEvent.Progress(45, "Installing ${request.originalAppName} into Work Profile…"))
        val admin = LiteClonerDeviceAdminReceiver.componentName(appContext)
        val installOutcome = runCatching {
            dpm.installExistingPackage(admin, request.originalPackageName)
        }

        val installed = installOutcome.getOrDefault(false)
        if (!installed) {
            val message = WorkProfileErrorMapper.mapInstallFailure(
                request.originalPackageName,
                installOutcome.exceptionOrNull()
            )
            emit(CloneOperationEvent.Failed(message, installOutcome.exceptionOrNull()))
            return@flow
        }

        val now = System.currentTimeMillis()
        val workHandle = findManagedProfileHandle(userManager)
        val serial = workHandle?.let { userManager.getSerialNumberForUser(it) }
        val cloneId = UUID.randomUUID().toString()
        val record = CloneRecord(
            cloneId = cloneId,
            originalPackageName = request.originalPackageName,
            originalAppName = request.originalAppName,
            instanceIndex = request.instanceIndex,
            displayLabel = request.desiredDisplayLabel,
            mode = CloneMode.WORK_PROFILE,
            status = CloneStatus.INSTALLED,
            targetPackageName = request.originalPackageName,
            userProfileSerial = serial,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        cloneDao.upsert(record)
        emit(CloneOperationEvent.Progress(100, "Installed in Work Profile."))
        emit(
            CloneOperationEvent.Completed(
                cloneId = cloneId,
                message = "${request.desiredDisplayLabel} is installed in your Work Profile. System assigns a separate ANDROID_ID."
            )
        )
    }.flowOn(Dispatchers.IO)

    override suspend fun launch(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")

        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return@withContext AppResult.Error("LauncherApps service unavailable.")
        val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
            ?: return@withContext AppResult.Error("UserManager service unavailable.")

        val workHandle = findManagedProfileHandle(userManager)
            ?: return@withContext AppResult.Error(
                "Work Profile not found. Make sure it is enabled in Android Settings."
            )

        val activities = runCatching {
            launcherApps.getActivityList(record.originalPackageName, workHandle)
        }.getOrElse { error ->
            return@withContext AppResult.Error(
                "Unable to query Work Profile launcher: ${error.message ?: "unknown error"}",
                error
            )
        }

        val target = activities.firstOrNull()
            ?: return@withContext AppResult.Error(
                "${record.displayLabel} has no launchable activity in the Work Profile."
            )

        runCatching {
            launcherApps.startMainActivity(target.componentName, workHandle, null, null)
        }.fold(
            onSuccess = { AppResult.Success(Unit) },
            onFailure = { error ->
                AppResult.Error(
                    "Failed to launch ${record.displayLabel}: ${error.message ?: "unknown error"}",
                    error
                )
            }
        )
    }

    override suspend fun delete(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")

        // Never delete the original app or its data.
        // Removing the record only forgets it in LiteCloner; uninstalling the Work Profile copy
        // is performed explicitly by the user inside Android Work Profile app settings.
        cloneDao.deleteById(record.cloneId)
        AppResult.Success(Unit)
    }

    override fun list(): Flow<List<CloneRecord>> = cloneDao.observeByMode(CloneMode.WORK_PROFILE)

    private fun findManagedProfileHandle(userManager: UserManager): UserHandle? {
        return runCatching {
            userManager.userProfiles.firstOrNull { handle ->
                handle != android.os.Process.myUserHandle()
            }
        }.getOrNull()
    }
}
