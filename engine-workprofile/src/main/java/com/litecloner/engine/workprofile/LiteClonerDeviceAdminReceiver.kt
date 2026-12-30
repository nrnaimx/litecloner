package com.litecloner.engine.workprofile

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Receives Android Enterprise managed-profile provisioning callbacks.
 * Enables the newly created Work Profile so cloned apps can be installed and launched.
 */
class LiteClonerDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        val adminComponent = componentName(context)
        runCatching {
            dpm.setProfileName(adminComponent, context.getString(R.string.work_profile_name))
            dpm.setProfileEnabled(adminComponent)
        }
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, LiteClonerDeviceAdminReceiver::class.java)
    }
}
