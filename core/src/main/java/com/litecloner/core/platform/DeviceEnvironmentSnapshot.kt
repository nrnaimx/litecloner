package com.litecloner.core.platform

/**
 * Pure Kotlin snapshot of platform capabilities so decision logic can be
 * thoroughly unit-tested without Robolectric or a physical device.
 */
data class DeviceEnvironmentSnapshot(
    val apiLevel: Int,
    val supportsManagedUsersFeature: Boolean,
    val isRunningInsideManagedProfile: Boolean,
    val hasExistingWorkProfile: Boolean,
    val isCurrentAppProfileOwner: Boolean,
    val canResolveProvisioningIntent: Boolean,
    val availableStorageBytes: Long,
    val workProfileEngineImplemented: Boolean = false,
    val repackageEngineImplemented: Boolean = false,
    val virtualEngineImplemented: Boolean = false
) {
    val availableStorageMb: Long
        get() = availableStorageBytes / (1024L * 1024L)
}
