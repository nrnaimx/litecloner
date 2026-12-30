package com.litecloner.core.platform

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.UserManager

/**
 * Collects live device capability signals using public Android SDK APIs only.
 */
class AndroidDeviceEnvironmentInspector(context: Context) {
    private val appContext = context.applicationContext

    fun inspect(
        workProfileEngineImplemented: Boolean = false,
        repackageEngineImplemented: Boolean = false,
        virtualEngineImplemented: Boolean = false
    ): DeviceEnvironmentSnapshot {
        val pm = appContext.packageManager
        val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
        val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

        val supportsManagedUsers = pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val isRunningInsideManagedProfile = runCatching {
            userManager?.isManagedProfile == true
        }.getOrDefault(false)

        val profileCount = runCatching {
            userManager?.userProfiles?.size ?: 1
        }.getOrDefault(1)

        val isCurrentAppProfileOwner = runCatching {
            dpm?.isProfileOwnerApp(appContext.packageName) == true
        }.getOrDefault(false)

        val hasExistingWorkProfile = isCurrentAppProfileOwner ||
            isRunningInsideManagedProfile ||
            profileCount > 1

        val canResolveProvisioning = runCatching {
            val intent = Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0)) != null
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0) != null
            }
        }.getOrDefault(false)

        val availableBytes = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes
        }.getOrDefault(0L)

        return DeviceEnvironmentSnapshot(
            apiLevel = Build.VERSION.SDK_INT,
            supportsManagedUsersFeature = supportsManagedUsers,
            isRunningInsideManagedProfile = isRunningInsideManagedProfile,
            hasExistingWorkProfile = hasExistingWorkProfile,
            isCurrentAppProfileOwner = isCurrentAppProfileOwner,
            canResolveProvisioningIntent = canResolveProvisioning,
            availableStorageBytes = availableBytes,
            workProfileEngineImplemented = workProfileEngineImplemented,
            repackageEngineImplemented = repackageEngineImplemented,
            virtualEngineImplemented = virtualEngineImplemented
        )
    }
}
