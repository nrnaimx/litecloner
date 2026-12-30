package com.litecloner.core.platform

import com.litecloner.core.model.CloneMode
import com.litecloner.core.result.CapabilityResult
import com.litecloner.core.result.CapabilityStatus

/**
 * Evaluates whether a given clone mode is feasible on the current device
 * using public Android capability signals only. Never infers capability from
 * device brand alone, and never silently downgrades to another mode.
 */
class CapabilityEngine(
    private val minRepackageStorageMb: Long = DEFAULT_REPACKAGE_MIN_MB,
    private val minWorkProfileStorageMb: Long = DEFAULT_WORK_PROFILE_MIN_MB,
    private val minVirtualStorageMb: Long = DEFAULT_VIRTUAL_MIN_MB
) {
    fun evaluate(
        mode: CloneMode,
        snapshot: DeviceEnvironmentSnapshot,
        existingClonesInModeForPackage: Int = 0
    ): CapabilityResult {
        return when (mode) {
            CloneMode.WORK_PROFILE -> evaluateWorkProfile(snapshot, existingClonesInModeForPackage)
            CloneMode.REPACKAGE -> evaluateRepackage(snapshot)
            CloneMode.VIRTUAL -> evaluateVirtual(snapshot)
        }
    }

    private fun evaluateWorkProfile(
        snapshot: DeviceEnvironmentSnapshot,
        existingClonesInModeForPackage: Int
    ): CapabilityResult {
        if (!snapshot.supportsManagedUsersFeature) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.WORK_PROFILE,
                summary = "Managed profiles not supported",
                details = "This device does not report FEATURE_MANAGED_USERS support.",
                suggestedAlternatives = listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)
            )
        }

        if (snapshot.isRunningInsideManagedProfile) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.WORK_PROFILE,
                summary = "Already inside Work Profile",
                details = "LiteCloner is running inside a managed profile. Provisioning another profile from here is not supported.",
                suggestedAlternatives = listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)
            )
        }

        if (snapshot.hasExistingWorkProfile && !snapshot.isCurrentAppProfileOwner) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.WORK_PROFILE,
                summary = "Work Profile owned by another app",
                details = "Android usually allows only one Work Profile per device, and an existing profile is already managed by another app.",
                suggestedAlternatives = listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)
            )
        }

        if (existingClonesInModeForPackage >= 1) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.WORK_PROFILE,
                summary = "1-clone-per-profile limit reached",
                details = "Work Profile allows only 1 extra clone of the same app (Personal + Work Profile). Use Repackage or Virtual for additional clones.",
                suggestedAlternatives = listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)
            )
        }

        if (snapshot.availableStorageMb < minWorkProfileStorageMb) {
            return CapabilityResult(
                status = CapabilityStatus.REQUIRES_CONFIGURATION,
                mode = CloneMode.WORK_PROFILE,
                summary = "Low storage (${snapshot.availableStorageMb} MB free)",
                details = "Free at least $minWorkProfileStorageMb MB before setting up a Work Profile clone."
            )
        }

        if (!snapshot.workProfileEngineImplemented) {
            val readiness = if (snapshot.canResolveProvisioningIntent || snapshot.isCurrentAppProfileOwner) {
                "Device supports managed profiles, but the Work Profile engine will be wired in Phase 3."
            } else {
                "Managed profile provisioning intent could not be resolved on this device, and the Work Profile engine is scheduled for Phase 3."
            }
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.WORK_PROFILE,
                summary = "Not supported yet (Phase 3)",
                details = readiness
            )
        }

        if (!snapshot.isCurrentAppProfileOwner) {
            if (!snapshot.canResolveProvisioningIntent) {
                return CapabilityResult(
                    status = CapabilityStatus.NOT_SUPPORTED,
                    mode = CloneMode.WORK_PROFILE,
                    summary = "Provisioning unavailable",
                    details = "No handler for ACTION_PROVISION_MANAGED_PROFILE was found on this device.",
                    suggestedAlternatives = listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)
                )
            }
            return CapabilityResult(
                status = CapabilityStatus.SUPPORTED_WITH_USER_ACTION,
                mode = CloneMode.WORK_PROFILE,
                summary = "Requires Work Profile setup",
                details = "You will be asked to confirm creating a managed Work Profile. System assigns a separate ANDROID_ID."
            )
        }

        return CapabilityResult(
            status = CapabilityStatus.SUPPORTED,
            mode = CloneMode.WORK_PROFILE,
            summary = "Ready in Work Profile",
            details = "Work Profile is active. Supports 1 extra clone of this app with OS-enforced data isolation."
        )
    }

    private fun evaluateRepackage(snapshot: DeviceEnvironmentSnapshot): CapabilityResult {
        if (snapshot.apiLevel < 28) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.REPACKAGE,
                summary = "Android 9+ required",
                details = "Per-signing-key ANDROID_ID isolation requires Android 9 (API 28) or higher."
            )
        }

        if (snapshot.availableStorageMb < minRepackageStorageMb) {
            return CapabilityResult(
                status = CapabilityStatus.REQUIRES_CONFIGURATION,
                mode = CloneMode.REPACKAGE,
                summary = "Low storage (${snapshot.availableStorageMb} MB free)",
                details = "Repackaging needs at least $minRepackageStorageMb MB of free space for temporary APK copying and signing."
            )
        }

        if (!snapshot.repackageEngineImplemented) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.REPACKAGE,
                summary = "Not supported yet (Phase 4)",
                details = "Storage and API level look good (${snapshot.availableStorageMb} MB free). Multi-clone repackaging engine is scheduled for Phase 4."
            )
        }

        return CapabilityResult(
            status = CapabilityStatus.SUPPORTED_WITH_USER_ACTION,
            mode = CloneMode.REPACKAGE,
            summary = "Ready (requires install approval)",
            details = "Supports multiple clones of the same app with unique package suffixes and signing keys. Android will ask you to approve installation."
        )
    }

    private fun evaluateVirtual(snapshot: DeviceEnvironmentSnapshot): CapabilityResult {
        if (snapshot.availableStorageMb < minVirtualStorageMb) {
            return CapabilityResult(
                status = CapabilityStatus.REQUIRES_CONFIGURATION,
                mode = CloneMode.VIRTUAL,
                summary = "Low storage (${snapshot.availableStorageMb} MB free)",
                details = "Free at least $minVirtualStorageMb MB before creating a virtual clone."
            )
        }

        if (!snapshot.virtualEngineImplemented) {
            return CapabilityResult(
                status = CapabilityStatus.NOT_SUPPORTED,
                mode = CloneMode.VIRTUAL,
                summary = "Deferred in v0.1.0",
                details = "Mode A (Virtual) is deferred in v0.1.0 to keep LiteCloner lightweight and stable. Use Repackage (multi-clone) or Work Profile."
            )
        }

        return CapabilityResult(
            status = CapabilityStatus.SUPPORTED,
            mode = CloneMode.VIRTUAL,
            summary = "Ready (isolated runtime)",
            details = "Supports multiple clones of the same app with a custom 16-hex ANDROID_ID per instance. Shares host permissions; avoid banking apps."
        )
    }

    companion object {
        const val DEFAULT_REPACKAGE_MIN_MB = 150L
        const val DEFAULT_WORK_PROFILE_MIN_MB = 50L
        const val DEFAULT_VIRTUAL_MIN_MB = 100L
    }
}
