package com.litecloner.engine.repackage

import android.content.Context
import android.net.Uri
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
import java.io.File
import java.util.UUID

/**
 * Mode B (Repackage / Package Name Variant) engine for personal-use multi-cloning.
 * Copies base + split APKs (or SAF APK), edits binary manifest with ARSCLib,
 * signs with a unique per-clone Android Keystore key via apksig, and installs
 * via user-approved PackageInstaller sessions. Never overwrites the original app.
 */
class RepackageEngine(
    context: Context,
    private val cloneDao: CloneDao,
    private val capabilityEngine: CapabilityEngine,
    private val environmentInspector: AndroidDeviceEnvironmentInspector
) : CloneEngine {
    private val appContext = context.applicationContext

    override val mode: CloneMode = CloneMode.REPACKAGE

    override suspend fun isSupported(targetPackageName: String?): CapabilityResult =
        withContext(Dispatchers.IO) {
            val existingInMode = if (targetPackageName != null) {
                cloneDao.countForPackageAndMode(targetPackageName, CloneMode.REPACKAGE)
            } else {
                0
            }
            val snapshot = environmentInspector.inspect(repackageEngineImplemented = true)
            capabilityEngine.evaluate(
                mode = CloneMode.REPACKAGE,
                snapshot = snapshot,
                existingClonesInModeForPackage = existingInMode
            )
        }

    override fun create(request: CloneRequest): Flow<CloneOperationEvent> = flow {
        emit(CloneOperationEvent.Progress(5, "Checking storage and platform capability…"))
        val capability = isSupported(request.originalPackageName)
        if (capability.status == CapabilityStatus.NOT_SUPPORTED ||
            capability.status == CapabilityStatus.REQUIRES_CONFIGURATION ||
            capability.status == CapabilityStatus.FAILED
        ) {
            emit(CloneOperationEvent.Failed("${capability.summary}: ${capability.details}"))
            return@flow
        }

        val suffix = request.customPackageSuffix ?: IdGenerator.buildPackageSuffix(request.instanceIndex)
        val targetPackage = runCatching {
            PackageNameValidator.buildTargetPackageName(request.originalPackageName, suffix)
        }.getOrElse { error ->
            emit(CloneOperationEvent.Failed(error.message ?: "Invalid target package name.", error))
            return@flow
        }

        if (targetPackage == request.originalPackageName) {
            emit(CloneOperationEvent.Failed("Target package name must differ from original package."))
            return@flow
        }

        val cloneId = UUID.randomUUID().toString()
        val keyAlias = CloneKeyManager.aliasForClone(cloneId)
        val workDir = File(appContext.cacheDir, "repackage_$cloneId").apply { mkdirs() }

        try {
            emit(CloneOperationEvent.Progress(15, "Copying base and split APKs…"))
            val sourceApks = copySourceApks(request, workDir)
            if (sourceApks.isEmpty()) {
                emit(CloneOperationEvent.Failed("No APK files could be read for ${request.originalAppName}."))
                return@flow
            }

            emit(CloneOperationEvent.Progress(40, "Rewriting binary manifest…"))
            val rewrittenApks = sourceApks.mapIndexed { index, inputApk ->
                val outApk = File(workDir, "rewritten_${index}_${inputApk.name}")
                ManifestRewriter.rewriteApk(
                    inputApk = inputApk,
                    outputApk = outApk,
                    originalPackage = request.originalPackageName,
                    targetPackage = targetPackage,
                    displayLabel = if (index == 0) request.desiredDisplayLabel else null
                )
                outApk
            }

            emit(CloneOperationEvent.Progress(65, "Generating unique signing key and signing APKs…"))
            val signerConfig = CloneKeyManager.getOrCreateSignerConfig(keyAlias)
            val signedApks = rewrittenApks.mapIndexed { index, rewrittenApk ->
                val signedApk = File(workDir, "signed_${index}_${rewrittenApk.name}")
                ApkSignerHelper.signApk(
                    inputApk = rewrittenApk,
                    outputApk = signedApk,
                    signerConfig = signerConfig
                )
                signedApk
            }

            val now = System.currentTimeMillis()
            val record = CloneRecord(
                cloneId = cloneId,
                originalPackageName = request.originalPackageName,
                originalAppName = request.originalAppName,
                instanceIndex = request.instanceIndex,
                displayLabel = request.desiredDisplayLabel,
                mode = CloneMode.REPACKAGE,
                status = CloneStatus.PENDING_USER_ACTION,
                targetPackageName = targetPackage,
                signingKeyAlias = keyAlias,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            cloneDao.upsert(record)

            emit(CloneOperationEvent.Progress(85, "Starting PackageInstaller session…"))
            PackageInstallerHelper.installApks(
                context = appContext,
                cloneId = cloneId,
                targetPackageName = targetPackage,
                signedApks = signedApks
            )

            emit(
                CloneOperationEvent.PendingUserAction(
                    "Confirm installation of ${request.desiredDisplayLabel} ($targetPackage). " +
                        "Note: Independently signed clone — Google Sign-In, push, games, or banking may not work."
                )
            )
        } catch (error: Throwable) {
            emit(
                CloneOperationEvent.Failed(
                    "Repackage failed for ${request.originalAppName}: ${error.message ?: "unknown error"}",
                    error
                )
            )
        } finally {
            // Keep temporary cache clean after PackageInstaller has streamed the files
            runCatching { workDir.deleteRecursively() }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun launch(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")
        val pkg = record.targetPackageName
            ?: return@withContext AppResult.Error("Missing target package name for clone.")

        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(pkg)
            ?: return@withContext AppResult.Error(
                "${record.displayLabel} ($pkg) is not installed or has no launchable activity."
            )

        runCatching {
            appContext.startActivity(launchIntent)
        }.fold(
            onSuccess = { AppResult.Success(Unit) },
            onFailure = { error ->
                AppResult.Error("Failed to launch ${record.displayLabel}: ${error.message}", error)
            }
        )
    }

    override suspend fun delete(cloneId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val record = cloneDao.getById(cloneId)
            ?: return@withContext AppResult.Error("Clone record not found.")
        // Never touch the original app or its data.
        cloneDao.deleteById(record.cloneId)
        AppResult.Success(Unit)
    }

    override fun list(): Flow<List<CloneRecord>> = cloneDao.observeByMode(CloneMode.REPACKAGE)

    private fun copySourceApks(request: CloneRequest, workDir: File): List<File> {
        val safUriString = request.sourceApkUri
        if (!safUriString.isNullOrBlank()) {
            val uri = Uri.parse(safUriString)
            val dest = File(workDir, "base.apk")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected APK file.")
            return listOf(dest)
        }

        val appInfo = appContext.packageManager.getApplicationInfo(request.originalPackageName, 0)
        val result = mutableListOf<File>()

        val baseSrc = File(appInfo.sourceDir)
        val baseDest = File(workDir, "base.apk")
        baseSrc.copyTo(baseDest, overwrite = true)
        result.add(baseDest)

        appInfo.splitSourceDirs?.forEachIndexed { idx, splitPath ->
            val splitSrc = File(splitPath)
            if (splitSrc.exists()) {
                val splitDest = File(workDir, "split_${idx}_${splitSrc.name}")
                splitSrc.copyTo(splitDest, overwrite = true)
                result.add(splitDest)
            }
        }

        return result
    }
}
